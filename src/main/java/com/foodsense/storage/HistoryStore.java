/*
 * Local scan/search history persistence for FoodSense.
 */

package com.foodsense.storage;

import com.foodsense.Product;
import com.foodsense.security.SecurityValidator;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Persists recent scanned/searched products in a bounded local JSON file.
 */
public class HistoryStore {

    public static final int MAX_ENTRIES = 50;
    private static final int MAX_TEXT_LENGTH = 200;
    private static final int MAX_SERIALIZED_BYTES = 1024 * 1024;
    private static final Type LIST_TYPE = new TypeToken<List<HistoryEntry>>() {}.getType();

    public record HistoryEntry(
            String barcode,
            String productName,
            String brands,
            String nutriScore,
            long timestampMs
    ) {
        public String displayLabel() {
            String name = (productName != null && !productName.isBlank()) ? productName : barcode;
            return (nutriScore != null && !nutriScore.isBlank())
                    ? "[" + nutriScore.toUpperCase() + "] " + name
                    : name;
        }
    }

    private final Path filePath;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final List<HistoryEntry> entries = new ArrayList<>();

    public HistoryStore() {
        this(SecureJsonStorage.defaultDataDir().resolve("history.json"));
    }

    public HistoryStore(Path filePath) {
        this.filePath = filePath;
        load();
    }

    public synchronized List<HistoryEntry> getEntries() {
        return Collections.unmodifiableList(new ArrayList<>(entries));
    }

    public synchronized boolean record(String barcode, Product product) {
        if (!SecurityValidator.isValidBarcode(barcode) || product == null) {
            return false;
        }
        String cleanBarcode = barcode.trim();
        entries.removeIf(e -> cleanBarcode.equals(e.barcode()));

        HistoryEntry entry = new HistoryEntry(
                cleanBarcode,
                truncate(product.getProduct_name(), MAX_TEXT_LENGTH),
                truncate(product.getBrands(), MAX_TEXT_LENGTH),
                truncate(product.getNutriscore_grade(), 16),
                System.currentTimeMillis()
        );
        entries.add(0, entry);
        while (entries.size() > MAX_ENTRIES) {
            entries.remove(entries.size() - 1);
        }
        return save();
    }

    public synchronized boolean clear() {
        entries.clear();
        try {
            Files.deleteIfExists(filePath);
            return true;
        } catch (IOException e) {
            System.err.println("Failed to clear history: " + e.getMessage());
            return false;
        }
    }

    private void load() {
        try {
            String raw = SecureJsonStorage.readBoundedUtf8(filePath);
            if (raw == null || raw.isBlank()) {
                return;
            }
            List<HistoryEntry> loaded = gson.fromJson(raw, LIST_TYPE);
            if (loaded == null) {
                return;
            }
            for (HistoryEntry entry : loaded) {
                if (entry != null && SecurityValidator.isValidBarcode(entry.barcode())) {
                    entries.add(entry);
                    if (entries.size() >= MAX_ENTRIES) {
                        break;
                    }
                }
            }
        } catch (Exception ignored) {
            // Corrupt JSON resets cleanly to empty history
            entries.clear();
        }
    }

    private boolean save() {
        try {
            String json = gson.toJson(entries);
            while (json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_SERIALIZED_BYTES && entries.size() > 1) {
                entries.remove(entries.size() - 1);
                json = gson.toJson(entries);
            }
            if (json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_SERIALIZED_BYTES) {
                return false;
            }
            SecureJsonStorage.writeAtomic(filePath, json);
            return true;
        } catch (IOException e) {
            System.err.println("Failed to save history: " + e.getMessage());
            return false;
        }
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
