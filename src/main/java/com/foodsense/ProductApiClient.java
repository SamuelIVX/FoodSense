/*
 * Open Food Facts API client for FoodSense.
 * Handles HTTP requests, host resolution (.org default with -Dfoodsense.host and FOODSENSE_HOST overrides),
 * and JSON deserialization into Product domain objects.
 */

package com.foodsense;

import com.foodsense.security.SecurityValidator;
import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Client for fetching product nutrition data from the Open Food Facts API.
 */
public class ProductApiClient {

    /** Maximum API response payload size (2 MB) to prevent memory exhaustion. */
    public static final int MAX_RESPONSE_BYTES = 2 * 1024 * 1024;

    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);
    private static final HttpClient DEFAULT_HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(DEFAULT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    /** Functional interface abstraction for sending HTTP requests. */
    @FunctionalInterface
    public interface HttpSender {
        HttpResponse<String> send(HttpRequest request) throws Exception;
    }

    public static final String DEFAULT_HOST = "world.openfoodfacts.org";

    private static final int MAX_CACHE_ENTRIES = 100;
    private static final long CACHE_TTL_MS = Duration.ofMinutes(15).toMillis();

    private record CachedProduct(Product product, long expiresAtMs) {}

    private final String host;
    private final HttpSender httpSender;
    private final Gson gson;
    private final Map<String, CachedProduct> cache = Collections.synchronizedMap(
            new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CachedProduct> eldest) {
                    return size() > MAX_CACHE_ENTRIES;
                }
            });

    /**
     * Constructs a client using default host resolution and standard HttpClient.
     */
    public ProductApiClient() {
        this(resolveDefaultHost());
    }

    /**
     * Constructs a client with explicit host and default HttpClient.
     *
     * @param host API host domain
     */
    public ProductApiClient(String host) {
        this(host, DEFAULT_HTTP_CLIENT);
    }

    /**
     * Constructs a client with explicit host and configured HttpClient.
     *
     * @param host       API host domain
     * @param httpClient shared HttpClient instance
     */
    public ProductApiClient(String host, HttpClient httpClient) {
        this(host, request -> sendBounded(httpClient, request));
    }

    /**
     * Constructs a client with explicit host and custom HTTP sender.
     *
     * @param host       API host domain (e.g. {@code "world.openfoodfacts.org"})
     * @param httpSender sender function for executing HTTP requests
     */
    public ProductApiClient(String host, HttpSender httpSender) {
        boolean allowCustomHost = Boolean.getBoolean("foodsense.allowCustomHost");
        if (host != null && !host.isBlank()) {
            String trimmedHost = host.trim();
            if (!SecurityValidator.isValidApiHost(trimmedHost, allowCustomHost)) {
                throw new IllegalArgumentException("Untrusted or invalid API host: " + trimmedHost);
            }
            this.host = trimmedHost;
        } else {
            this.host = resolveDefaultHost();
        }
        this.httpSender = httpSender != null ? httpSender : request -> sendBounded(DEFAULT_HTTP_CLIENT, request);
        this.gson = new Gson();
    }

    /**
     * Resolves the target host. Checks system property {@code foodsense.host}, then
     * env var {@code FOODSENSE_HOST}, defaulting to {@link #DEFAULT_HOST}.
     *
     * @return host string
     */
    static String resolveDefaultHost() {
        return resolveHost(System.getProperty("foodsense.host"), System.getenv("FOODSENSE_HOST"));
    }

    /**
     * Resolves host from explicit system property and environment variable inputs.
     *
     * @param sysProp system property value (may be null)
     * @param envVar  environment variable value (may be null)
     * @return resolved host string
     */
    static String resolveHost(String sysProp, String envVar) {
        boolean allowCustomHost = Boolean.getBoolean("foodsense.allowCustomHost");
        if (sysProp != null && !sysProp.isBlank()) {
            String candidate = sysProp.trim();
            if (SecurityValidator.isValidApiHost(candidate, allowCustomHost)) {
                return candidate;
            }
            System.err.println("Warning: ignoring untrusted foodsense.host override.");
        }
        if (envVar != null && !envVar.isBlank()) {
            String candidate = envVar.trim();
            if (SecurityValidator.isValidApiHost(candidate, allowCustomHost)) {
                return candidate;
            }
            System.err.println("Warning: ignoring untrusted FOODSENSE_HOST override.");
        }
        return DEFAULT_HOST;
    }

    /**
     * Gets the configured host for this client.
     *
     * @return host string
     */
    public String getHost() {
        return host;
    }

    /**
     * Constructs the full request URI for a given barcode.
     * Encodes the barcode path segment to avoid injection or illegal character exceptions.
     *
     * @param barcode barcode string
     * @return request URI
     */
    public URI buildUri(String barcode) {
        String encoded = barcode != null ? URLEncoder.encode(barcode.trim(), StandardCharsets.UTF_8) : "";
        return URI.create("https://" + host + "/api/v2/product/" + encoded);
    }

    /**
     * GETs product details from Open Food Facts API and deserializes with Gson.
     * Network I/O — call off the EDT.
     * Validates barcode format with {@link SecurityValidator#isValidBarcode(String)} before sending.
     *
     * @param barcode product barcode
     * @return {@link Product} when found (status != 0); {@code null} on failure or status == 0
     */
    public Product fetchProduct(String barcode) {
        if (!SecurityValidator.isValidBarcode(barcode)) {
            return null;
        }
        String cleanBarcode = barcode.trim();
        CachedProduct cached = cache.get(cleanBarcode);
        if (cached != null && System.currentTimeMillis() < cached.expiresAtMs()) {
            return cached.product();
        }
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(buildUri(cleanBarcode))
                    .header("Accept", "application/json")
                    .timeout(DEFAULT_TIMEOUT)
                    .GET()
                    .build();
            HttpResponse<String> resp = httpSender.send(request);

            if (resp == null || resp.statusCode() != 200) {
                return null;
            }

            if (resp.headers() != null) {
                String contentType = resp.headers().firstValue("Content-Type").orElse("");
                if (!contentType.isBlank()) {
                    String mediaType = contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
                    if (!mediaType.equals("application/json") && !mediaType.endsWith("+json")) {
                        return null;
                    }
                }
            }

            String body = resp.body();
            if (body == null || body.getBytes(StandardCharsets.UTF_8).length > MAX_RESPONSE_BYTES) {
                return null;
            }

            ApiResponse api = gson.fromJson(body, ApiResponse.class);
            Product product = (api == null || api.getStatus() == 0) ? null : api.getProduct();
            if (product != null) {
                cache.put(cleanBarcode, new CachedProduct(product, System.currentTimeMillis() + CACHE_TTL_MS));
            }
            return product;
        } catch (Exception e) {
            System.err.println("API Error: " + SecurityValidator.sanitizeForConsole(e.getMessage()));
            return null;
        }
    }

    private static HttpResponse<String> sendBounded(HttpClient client, HttpRequest request) throws IOException, InterruptedException {
        HttpResponse<InputStream> streamResp = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        byte[] bytes;
        try (InputStream in = streamResp.body()) {
            if (in == null) {
                bytes = new byte[0];
            } else {
                bytes = in.readNBytes(MAX_RESPONSE_BYTES + 1);
            }
        }
        if (bytes.length > MAX_RESPONSE_BYTES) {
            throw new IOException("API response exceeded maximum size of " + MAX_RESPONSE_BYTES + " bytes");
        }
        String body = new String(bytes, StandardCharsets.UTF_8);
        return new HttpResponse<>() {
            @Override public int statusCode() { return streamResp.statusCode(); }
            @Override public HttpRequest request() { return streamResp.request(); }
            @Override public java.util.Optional<HttpResponse<String>> previousResponse() { return java.util.Optional.empty(); }
            @Override public java.net.http.HttpHeaders headers() { return streamResp.headers(); }
            @Override public String body() { return body; }
            @Override public java.util.Optional<javax.net.ssl.SSLSession> sslSession() { return streamResp.sslSession(); }
            @Override public URI uri() { return streamResp.uri(); }
            @Override public HttpClient.Version version() { return streamResp.version(); }
        };
    }
}
