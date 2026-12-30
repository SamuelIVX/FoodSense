package com.foodsense;

import com.foodsense.storage.PreferencesStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PreferencesStoreTest {

    @TempDir
    Path tempDir;

    @Test
    void persistsWatchlistAndFindsMatchesCaseInsensitively() {
        Path file = tempDir.resolve("watchlist.json");
        PreferencesStore store = new PreferencesStore(file);
        store.setWatchlistFromCsv("Peanut, Soy , , peanut, Palm Oil");

        assertEquals(List.of("Peanut", "Soy", "peanut", "Palm Oil"), store.getWatchlist());

        PreferencesStore reloaded = new PreferencesStore(file);
        assertEquals(store.getWatchlist(), reloaded.getWatchlist());

        Product product = new Product();
        product.setIngredients_text("Roasted PEANUTS, sugar, palm oil");
        product.setAllergens_from_ingredients("en:peanuts");

        List<String> matches = reloaded.findMatches(product);
        assertTrue(matches.contains("Peanut"));
        assertTrue(matches.contains("Palm Oil"));
        assertFalse(matches.contains("Soy"));
    }

    @Test
    void avoidsSubstringFalsePositivesForAllergenWatchlist() {
        Path file = tempDir.resolve("false-pos-watchlist.json");
        PreferencesStore store = new PreferencesStore(file);
        store.setWatchlistFromCsv("egg, nut, peanut, Soy, en:peanuts");

        Product product = new Product();
        product.setIngredients_text("eggplant, coconut oil, soybeans, wheat");
        product.setAllergens_from_ingredients("en:peanuts");

        List<String> matches = store.findMatches(product);
        assertFalse(matches.contains("egg"));
        assertFalse(matches.contains("nut"));
        assertTrue(matches.contains("peanut"));
        assertTrue(matches.contains("Soy"));
        assertTrue(matches.contains("en:peanuts"));
    }

    @Test
    void returnsSaveOutcomeWhenPersistingWatchlist() {
        Path validFile = tempDir.resolve("ok-watchlist.json");
        PreferencesStore okStore = new PreferencesStore(validFile);
        assertTrue(okStore.setWatchlistFromCsv("gluten"));

        PreferencesStore failingStore = new PreferencesStore(tempDir);
        assertFalse(failingStore.setWatchlistFromCsv("gluten"));
    }
}
