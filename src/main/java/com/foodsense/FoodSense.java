/*
 * Application entry point for FoodSense.
 * Supports both CLI barcode lookup mode (--barcode <code> / -b <code>) and GUI launch mode.
 */

package com.foodsense;

/**
 * Main springboard for FoodSense: CLI barcode search or GUI launch.
 */
public class FoodSense {

    /**
     * Entry point. If arguments specify a barcode lookup ({@code --barcode <code>} or {@code -b <code>}),
     * executes a headless CLI lookup and prints nutrition data to standard output. Otherwise, launches
     * the Swing desktop GUI.
     *
     * @param args command-line arguments
     * @example
     * <pre>{@code
     * // Headless CLI search:
     * FoodSense.main(new String[]{"--barcode", "0049000006346"});
     * // GUI launch:
     * FoodSense.main(new String[0]);
     * }</pre>
     */
    public static void main(String[] args) {
        String barcode = null;
        boolean jsonOutput = false;
        if (args != null) {
            for (int i = 0; i < args.length; i++) {
                if (("--barcode".equals(args[i]) || "-b".equals(args[i])) && i + 1 < args.length) {
                    barcode = args[++i];
                } else if ("--json".equals(args[i])) {
                    jsonOutput = true;
                }
            }
        }

        if (barcode != null) {
            if (!com.foodsense.security.SecurityValidator.isValidBarcode(barcode)) {
                System.err.println("Invalid barcode: " + com.foodsense.security.SecurityValidator.sanitizeForConsole(barcode));
                return;
            }
            ProductApiClient client = new ProductApiClient();
            Product product = client.fetchProduct(barcode);
            if (jsonOutput) {
                com.google.gson.Gson gson = new com.google.gson.GsonBuilder().setPrettyPrinting().create();
                System.out.println(product != null ? gson.toJson(product) : "null");
                return;
            }
            if (product != null) {
                System.out.println("Product: " + (product.getProduct_name() != null ? product.getProduct_name() : "N/A"));
                System.out.println("Brand: " + (product.getBrands() != null ? product.getBrands() : "N/A"));
                System.out.println("Nutri-Score: " + (product.getNutriscore_grade() != null ? product.getNutriscore_grade().toUpperCase() : "N/A"));
                if (product.getNutriments() != null) {
                    System.out.println("Calories: " + com.foodsense.ui.NutritionLabelPanel.resolveKcalText(product.getNutriments()));
                }
            } else {
                System.out.println("Product not found for barcode: " + com.foodsense.security.SecurityValidator.sanitizeForConsole(barcode));
            }
            return;
        }

        javax.swing.SwingUtilities.invokeLater(() -> {
            com.foodsense.ui.FoodSenseTheme.initialize();
            FoodSenseGUI foodSenseGUI = new FoodSenseGUI();
            foodSenseGUI.start();
        });
    }
}
