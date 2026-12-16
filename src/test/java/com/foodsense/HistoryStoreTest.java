package com.foodsense;

import com.foodsense.storage.HistoryStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class HistoryStoreTest {

    @TempDir
    Path tempDir;

    @Test
    void recordsDeduplicatesAndPersistsHistory() {
        Path file = tempDir.resolve("history.json");
        HistoryStore store = new HistoryStore(file);

        Product p1 = new Product();
        p1.setProduct_name("Oat Milk");
        p1.setBrands("Oatly");
        p1.setNutriscore_grade("b");

        Product p2 = new Product();
        p2.setProduct_name("Granola");
        p2.setBrands("Kind");
        p2.setNutriscore_grade("c");

        store.record("111111", p1);
        store.record("222222", p2);
        store.record("111111", p1); // Move to top without duplicating

        assertEquals(2, store.getEntries().size());
        assertEquals("111111", store.getEntries().get(0).barcode());
        assertEquals("[B] Oat Milk", store.getEntries().get(0).displayLabel());

        // Reload from disk
        HistoryStore reloaded = new HistoryStore(file);
        assertEquals(2, reloaded.getEntries().size());
        assertEquals("111111", reloaded.getEntries().get(0).barcode());
    }

    @Test
    void enforcesMaxEntriesAndRecoversFromCorruptJson() throws Exception {
        Path file = tempDir.resolve("history.json");
        Files.writeString(file, "{not-valid-json");

        HistoryStore store = new HistoryStore(file);
        assertTrue(store.getEntries().isEmpty());

        for (int i = 0; i < HistoryStore.MAX_ENTRIES + 10; i++) {
            Product p = new Product();
            p.setProduct_name("Item " + i);
            store.record("1000" + i, p);
        }
        assertEquals(HistoryStore.MAX_ENTRIES, store.getEntries().size());

        store.clear();
        assertTrue(store.getEntries().isEmpty());
        assertFalse(Files.exists(file));
    }
}
