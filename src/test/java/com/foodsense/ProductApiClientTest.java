package com.foodsense;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

class ProductApiClientTest {

    private String originalSysProp;

    @BeforeEach
    void setUp() {
        originalSysProp = System.getProperty("foodsense.host");
        System.clearProperty("foodsense.host");
    }

    @AfterEach
    void tearDown() {
        if (originalSysProp != null) {
            System.setProperty("foodsense.host", originalSysProp);
        } else {
            System.clearProperty("foodsense.host");
        }
    }

    @Test
    void testResolveDefaultHostWithNoOverrides() {
        assertEquals(ProductApiClient.DEFAULT_HOST, ProductApiClient.resolveHost(null, null));
    }

    @Test
    void testResolveHostPrefersSystemProperty() {
        assertEquals("staging.openfoodfacts.org", ProductApiClient.resolveHost("staging.openfoodfacts.org", null));
    }

    @Test
    void testResolveHostFallsBackToEnvVar() {
        assertEquals("staging.openfoodfacts.org", ProductApiClient.resolveHost(null, "staging.openfoodfacts.org"));
    }

    @Test
    void testResolveHostSystemPropertyTakesPrecedenceOverEnvVar() {
        assertEquals("staging.openfoodfacts.org", ProductApiClient.resolveHost("staging.openfoodfacts.org", "env.openfoodfacts.org"));
    }

    @Test
    void testDefaultHostResolution() {
        ProductApiClient client = new ProductApiClient();
        assertEquals(ProductApiClient.DEFAULT_HOST, client.getHost());
        assertEquals("world.openfoodfacts.org", client.getHost());
    }

    @Test
    void testSystemPropertyHostOverride() {
        System.setProperty("foodsense.host", "staging.openfoodfacts.org");
        ProductApiClient client = new ProductApiClient();
        assertEquals("staging.openfoodfacts.org", client.getHost());
    }

    @Test
    void testExplicitHostConstructor() {
        ProductApiClient client = new ProductApiClient("custom.openfoodfacts.net", req -> null);
        assertEquals("custom.openfoodfacts.net", client.getHost());
    }

    @Test
    void testBuildUri() {
        ProductApiClient client = new ProductApiClient("world.openfoodfacts.org", req -> null);
        URI uri = client.buildUri("0049000006346");
        assertEquals("https://world.openfoodfacts.org/api/v2/product/0049000006346", uri.toString());
    }

    @Test
    void testFetchProductSuccess() {
        String jsonPayload = """
                {
                  "status": 1,
                  "product": {
                    "product_name": "Coca-Cola",
                    "brands": "Coca-Cola",
                    "nutriscore_grade": "e"
                  }
                }
                """;

        ProductApiClient client = new ProductApiClient("world.openfoodfacts.org", req ->
                new SimpleHttpResponse(200, jsonPayload));

        Product product = client.fetchProduct("0049000006346");

        assertNotNull(product);
        assertEquals("Coca-Cola", product.getProduct_name());
        assertEquals("Coca-Cola", product.getBrands());
        assertEquals("e", product.getNutriscore_grade());
    }

    @Test
    void testFetchProductNotFoundStatusZero() {
        String jsonPayload = """
                {
                  "status": 0,
                  "product": null
                }
                """;

        ProductApiClient client = new ProductApiClient("world.openfoodfacts.org", req ->
                new SimpleHttpResponse(200, jsonPayload));

        Product product = client.fetchProduct("9999999999999");

        assertNull(product);
    }

    @Test
    void testFetchProductHttp404() {
        ProductApiClient client = new ProductApiClient("world.openfoodfacts.org", req ->
                new SimpleHttpResponse(404, "Not Found"));

        Product product = client.fetchProduct("invalid");

        assertNull(product);
    }

    @Test
    void testFetchProductNullOrBlankBarcode() {
        ProductApiClient client = new ProductApiClient();
        assertNull(client.fetchProduct(null));
        assertNull(client.fetchProduct("  "));
    }

    @Test
    void testFetchProductRejectsMaliciousBarcodes() {
        ProductApiClient client = new ProductApiClient("world.openfoodfacts.org", req ->
                new SimpleHttpResponse(200, "{\"status\": 1, \"product\": {}}"));

        assertNull(client.fetchProduct("../traversal"));
        assertNull(client.fetchProduct("code with spaces"));
        assertNull(client.fetchProduct("code?with=query"));
    }

    @Test
    void testFetchProductCachesValidResponses() {
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger(0);
        String jsonPayload = "{\"status\":1,\"product\":{\"product_name\":\"Cached Oats\"}}";
        ProductApiClient client = new ProductApiClient("world.openfoodfacts.org", req -> {
            calls.incrementAndGet();
            return new SimpleHttpResponse(200, jsonPayload);
        });

        Product first = client.fetchProduct("0049000006346");
        Product second = client.fetchProduct("0049000006346");

        assertNotNull(first);
        assertSame(first, second);
        assertEquals(1, calls.get());
    }

    @Test
    void testRejectsUntrustedOrInjectedHost() {
        assertThrows(IllegalArgumentException.class,
                () -> new ProductApiClient("evil.com", req -> null));
        assertThrows(IllegalArgumentException.class,
                () -> new ProductApiClient("world.openfoodfacts.org/evil?", req -> null));

        System.setProperty("foodsense.host", "evil.com");
        ProductApiClient fallbackClient = new ProductApiClient();
        assertEquals(ProductApiClient.DEFAULT_HOST, fallbackClient.getHost());
    }

    @Test
    void testFetchProductRejectsOversizedPayload() {
        String huge = "{\"status\":1,\"product\":{\"product_name\":\""
                + "a".repeat(ProductApiClient.MAX_RESPONSE_BYTES + 100)
                + "\"}}";
        ProductApiClient client = new ProductApiClient("world.openfoodfacts.org", req ->
                new SimpleHttpResponse(200, huge));

        assertNull(client.fetchProduct("0049000006346"));
    }

    @Test
    void testFetchProductRejectsNonJsonContentType() {
        HttpHeaders htmlHeaders = HttpHeaders.of(
                java.util.Map.of("Content-Type", java.util.List.of("text/html; profile=\"application/json\"")),
                (k, v) -> true);
        ProductApiClient htmlClient = new ProductApiClient("world.openfoodfacts.org", req ->
                new SimpleHttpResponseWithHeaders(200, "{\"status\":1,\"product\":{}}", htmlHeaders));
        assertNull(htmlClient.fetchProduct("0049000006346"));

        HttpHeaders problemJsonHeaders = HttpHeaders.of(
                java.util.Map.of("Content-Type", java.util.List.of("application/problem+json; charset=utf-8")),
                (k, v) -> true);
        ProductApiClient jsonClient = new ProductApiClient("world.openfoodfacts.org", req ->
                new SimpleHttpResponseWithHeaders(200, "{\"status\":1,\"product\":{\"product_name\":\"Soup\"}}", problemJsonHeaders));
        Product product = jsonClient.fetchProduct("0049000006346");
        assertNotNull(product);
        assertEquals("Soup", product.getProduct_name());
    }

    @Test
    @SuppressWarnings("unchecked")
    void testHttpClientConstructorEnforcesStreamingResponseCap() {
        byte[] oversized = new byte[ProductApiClient.MAX_RESPONSE_BYTES + 100];
        java.util.Arrays.fill(oversized, (byte) 'a');

        HttpClient stubClient = new HttpClient() {
            @Override public java.util.Optional<java.net.CookieHandler> cookieHandler() { return java.util.Optional.empty(); }
            @Override public java.util.Optional<java.time.Duration> connectTimeout() { return java.util.Optional.empty(); }
            @Override public Redirect followRedirects() { return Redirect.NEVER; }
            @Override public java.util.Optional<java.net.ProxySelector> proxy() { return java.util.Optional.empty(); }
            @Override public javax.net.ssl.SSLContext sslContext() { return null; }
            @Override public javax.net.ssl.SSLParameters sslParameters() { return null; }
            @Override public java.util.Optional<java.net.Authenticator> authenticator() { return java.util.Optional.empty(); }
            @Override public Version version() { return Version.HTTP_1_1; }
            @Override public java.util.Optional<java.util.concurrent.Executor> executor() { return java.util.Optional.empty(); }
            @Override public <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> responseBodyHandler) {
                return (HttpResponse<T>) new SimpleStreamHttpResponse(200, new java.io.ByteArrayInputStream(oversized));
            }
            @Override public <T> java.util.concurrent.CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, HttpResponse.BodyHandler<T> responseBodyHandler) { return null; }
            @Override public <T> java.util.concurrent.CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, HttpResponse.BodyHandler<T> responseBodyHandler, HttpResponse.PushPromiseHandler<T> pushPromiseHandler) { return null; }
        };

        ProductApiClient client = new ProductApiClient("world.openfoodfacts.org", stubClient);
        assertNull(client.fetchProduct("0049000006346"));
    }

    private record SimpleStreamHttpResponse(int statusCode, java.io.InputStream body)
            implements HttpResponse<java.io.InputStream> {
        @Override public HttpRequest request() { return null; }
        @Override public java.util.Optional<HttpResponse<java.io.InputStream>> previousResponse() { return java.util.Optional.empty(); }
        @Override public HttpHeaders headers() { return HttpHeaders.of(java.util.Map.of(), (k, v) -> true); }
        @Override public URI uri() { return null; }
        @Override public java.util.Optional<javax.net.ssl.SSLSession> sslSession() { return java.util.Optional.empty(); }
        @Override public HttpClient.Version version() { return HttpClient.Version.HTTP_1_1; }
    }

    private record SimpleHttpResponseWithHeaders(int statusCode, String body, HttpHeaders headers)
            implements HttpResponse<String> {
        @Override
        public HttpRequest request() { return null; }
        @Override
        public java.util.Optional<HttpResponse<String>> previousResponse() { return java.util.Optional.empty(); }
        @Override
        public URI uri() { return null; }
        @Override
        public java.util.Optional<javax.net.ssl.SSLSession> sslSession() { return java.util.Optional.empty(); }
        @Override
        public HttpClient.Version version() { return HttpClient.Version.HTTP_1_1; }
    }

    /** Helper stub for HttpResponse<String> without bytecode instrumentation. */
    private record SimpleHttpResponse(int statusCode, String body) implements HttpResponse<String> {
        @Override
        public HttpRequest request() { return null; }
        @Override
        public java.util.Optional<HttpResponse<String>> previousResponse() { return java.util.Optional.empty(); }
        @Override
        public HttpHeaders headers() { return null; }
        @Override
        public URI uri() { return null; }
        @Override
        public java.util.Optional<javax.net.ssl.SSLSession> sslSession() { return java.util.Optional.empty(); }
        @Override
        public HttpClient.Version version() { return HttpClient.Version.HTTP_1_1; }
    }
}
