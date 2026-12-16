/*
 * Personal allergen and dietary watchlist persistence for FoodSense.
 */

package com.foodsense.storage;

import com.foodsense.Product;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Persists user-defined allergen/ingredient watchlist terms and checks products against them.
 */
public class PreferencesStore {

    public static final int MAX_TERMS = 50;
    public static final int MAX_TERM_LENGTH = 64;
    private static final Type LIST_TYPE = new TypeToken<List<String>>() {}.getType();

    private final Path filePath;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final List<String> watchlist = new ArrayList<>();

    public PreferencesStore() {
        this(SecureJsonStorage.defaultDataDir().resolve("watchlist.json"));
    }

    public PreferencesStore(Path filePath) {
        this.filePath = filePath;
        load();
    }

    public synchronized List<String> getWatchlist() {
        return Collections.unmodifiableList(new ArrayList<>(watchlist));
    }

    public synchronized boolean setWatchlistFromCsv(String csv) {
        Set<String> cleaned = new LinkedHashSet<>();
        if (csv != null && !csv.isBlank()) {
            for (String raw : csv.split(",")) {
                String term = raw.trim();
                if (!term.isEmpty() && term.length() <= MAX_TERM_LENGTH) {
                    cleaned.add(term);
                    if (cleaned.size() >= MAX_TERMS) {
                        break;
                    }
                }
            }
        }
        watchlist.clear();
        watchlist.addAll(cleaned);
        return save();
    }

    public synchronized String getWatchlistAsCsv() {
        return String.join(", ", watchlist);
    }

    /**
     * Returns any configured watchlist terms found in the product's ingredients or allergen fields.
     *
     * @param product product to inspect
     * @return list of matched watchlist terms (case-insensitive)
     */
    public synchronized List<String> findMatches(Product product) {
        if (product == null || watchlist.isEmpty()) {
            return List.of();
        }
        String ingredients = product.getIngredients_text() != null
                ? product.getIngredients_text().toLowerCase(Locale.ROOT)
                : "";
        String allergens = product.getAllergens_from_ingredients() != null
                ? product.getAllergens_from_ingredients().toLowerCase(Locale.ROOT)
                : "";

        List<String> matches = new ArrayList<>();
        for (String term : watchlist) {
            String lower = term.toLowerCase(Locale.ROOT);
            if (ingredients.contains(lower) || allergens.contains(lower)) {
                matches.add(term);
            }
        }
        return matches;
    }

    private void load() {
        try {
            String raw = SecureJsonStorage.readBoundedUtf8(filePath);
            if (raw == null || raw.isBlank()) {
                return;
            }
            List<String> loaded = gson.fromJson(raw, LIST_TYPE);
            if (loaded == null) {
                return;
            }
            for (String item : loaded) {
                if (item != null) {
                    String trimmed = item.trim();
                    if (!trimmed.isEmpty() && trimmed.length() <= MAX_TERM_LENGTH && !watchlist.contains(trimmed)) {
                        watchlist.add(trimmed);
                        if (watchlist.size() >= MAX_TERMS) {
                            break;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
            watchlist.clear();
        }
    }

    private boolean save() {
        try {
            SecureJsonStorage.writeAtomic(filePath, gson.toJson(watchlist));
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
