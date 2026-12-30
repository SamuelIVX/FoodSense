/*
 * Unit tests for NutritionLabelPanel.
 * Tests hero calorie resolution, null-aware macro formatting, and benchmark rendering.
 */

package com.foodsense;

import com.foodsense.ui.NutritionLabelPanel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@DisplayName("NutritionLabelPanel Tests")
class NutritionLabelPanelTest {

    @Test
    @DisplayName("Should resolve null nutriments safely")
    void testNullNutriments() {
        assertEquals(new NutritionLabelPanel.EnergyValues("N/A", ""), NutritionLabelPanel.resolveEnergy(null));
        assertEquals("N/A", NutritionLabelPanel.resolveKcalText(null));
        assertNotNull(new NutritionLabelPanel(null));
    }

    @Test
    @DisplayName("Should prefer explicit energy-kcal and preserve explicit energy-kj")
    void testExplicitKcalAndKj() {
        Nutriments n = new Nutriments();
        n.setEnergyKcal("140");
        n.setEnergyKj("586");
        n.setCarbohydrates("36");
        n.setSugars("35");
        n.setFat("0");
        n.setSaturated_fat("0");
        n.setProteins("0");
        n.setSodium("0.015");

        assertEquals(new NutritionLabelPanel.EnergyValues("140 kcal", "586 kJ"), NutritionLabelPanel.resolveEnergy(n));
        assertEquals("140 kcal", NutritionLabelPanel.resolveKcalText(n));
        assertNotNull(new NutritionLabelPanel(n, "100ml"));
    }

    @Test
    @DisplayName("Should convert fallback energy field from kJ to kcal")
    void testFallbackEnergy() {
        Nutriments n = new Nutriments();
        n.setEnergy("2000"); // Open Food Facts standard kJ
        n.setCarbohydrates("50");
        n.setFat("20");
        n.setProteins("10");

        assertEquals(new NutritionLabelPanel.EnergyValues("478 kcal", "2000 kJ"), NutritionLabelPanel.resolveEnergy(n));
        assertEquals("478 kcal", NutritionLabelPanel.resolveKcalText(n));
        assertNotNull(new NutritionLabelPanel(n));
    }

    @Test
    @DisplayName("Should handle malformed energy values consistently")
    void testMalformedEnergy() {
        Nutriments badKcal = new Nutriments();
        badKcal.setEnergyKcal("approx");
        assertEquals(new NutritionLabelPanel.EnergyValues("approx kcal", ""), NutritionLabelPanel.resolveEnergy(badKcal));

        Nutriments validKcalBadKj = new Nutriments();
        validKcalBadKj.setEnergyKcal("140.6");
        validKcalBadKj.setEnergyKj("unknown");
        assertEquals(new NutritionLabelPanel.EnergyValues("141 kcal", "588 kJ"), NutritionLabelPanel.resolveEnergy(validKcalBadKj));

        Nutriments badKj = new Nutriments();
        badKj.setEnergy("unknown");
        assertEquals(new NutritionLabelPanel.EnergyValues("N/A", "unknown kJ"), NutritionLabelPanel.resolveEnergy(badKj));
    }

    @Test
    @DisplayName("Should format nutrition basis subtitle from nutrition_data_per")
    void testResolveBasisSubtitle() {
        assertEquals("Reference amounts per serving", NutritionLabelPanel.resolveBasisSubtitle("serving"));
        assertEquals("Reference amounts per 100ml", NutritionLabelPanel.resolveBasisSubtitle("100ml"));
        assertEquals("Reference amounts per 100g", NutritionLabelPanel.resolveBasisSubtitle("100g"));
        assertEquals("Reference amounts per 100g / 100ml", NutritionLabelPanel.resolveBasisSubtitle(null));
    }
}
