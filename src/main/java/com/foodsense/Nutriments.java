/*
 * Gson DTO for Open Food Facts nutriment values (typically per 100g).
 * Uses {@link com.google.gson.annotations.SerializedName} for {@code energy} and {@code saturated-fat}.
 */

package com.foodsense;

import com.google.gson.annotations.SerializedName;

/**
 * Nutrition facts fields shown in the Nutrition Facts grid.
 * Values are stored as strings to match the API's mixed numeric/string JSON.
 */
public class Nutriments {
    @SerializedName("energy")
    private String calories;

    @SerializedName("energy-kcal")
    private String energyKcal;

    @SerializedName("energy-kj")
    private String energyKj;

    private String sugars;
    private String fat;

    @SerializedName("saturated-fat")
    private String saturated_fat;

    private String carbohydrates;
    private String proteins;
    private String salt;
    private String sodium;

    /** @return carbohydrates amount string, or {@code null} */
    public String getCarbohydrates() {
        return carbohydrates;
    }

    /** @param carbohydrates carbohydrates amount from the API */
    public void setCarbohydrates(String carbohydrates) {
        this.carbohydrates = carbohydrates;
    }

    /**
     * Energy mapped from JSON key {@code energy} onto the internal {@code calories} field.
     * Per the Open Food Facts schema, unsuffixed {@code energy} is reported in <b>kilojoules (kJ)</b>, not kcal.
     * Convert to kcal with {@code com.foodsense.ui.NutritionLabelPanel#resolveKcalText(Nutriments)}.
     *
     * @return energy amount string in kJ, or {@code null}
     * @example
     * <pre>{@code
     * // after Gson maps {"energy":"2000"} → getEnergy() == "2000" (kJ)
     * String energyKj = nutriments.getEnergy();
     * }</pre>
     */
    public String getEnergy() {
        return calories;
    }

    /**
     * Stores energy in kJ under the internal {@code calories} field (JSON key {@code energy}).
     *
     * @param energy energy amount in kJ from the API
     * @example
     * <pre>{@code
     * nutriments.setEnergy("2000");
     * // getEnergy() returns "2000" (kJ)
     * }</pre>
     */
    public void setEnergy(String energy) {
        this.calories = energy;
    }

    /**
     * Explicit energy in kcal (JSON key {@code energy-kcal}).
     *
     * @return energy in kcal string, or {@code null}
     */
    public String getEnergyKcal() {
        return energyKcal;
    }

    /**
     * @param energyKcal explicit energy in kcal from the API
     */
    public void setEnergyKcal(String energyKcal) {
        this.energyKcal = energyKcal;
    }

    /**
     * Explicit energy in kJ (JSON key {@code energy-kj}).
     *
     * @return energy in kJ string, or {@code null}
     */
    public String getEnergyKj() {
        return energyKj;
    }

    /**
     * @param energyKj explicit energy in kJ from the API
     */
    public void setEnergyKj(String energyKj) {
        this.energyKj = energyKj;
    }

    /** @return fat amount string, or {@code null} */
    public String getFat() {
        return fat;
    }

    /** @param fat fat amount from the API */
    public void setFat(String fat) {
        this.fat = fat;
    }

    /** @return proteins amount string, or {@code null} */
    public String getProteins() {
        return proteins;
    }

    /** @param proteins proteins amount from the API */
    public void setProteins(String proteins) {
        this.proteins = proteins;
    }

    /** @return salt amount string, or {@code null} */
    public String getSalt() {
        return salt;
    }

    /** @param salt salt amount from the API */
    public void setSalt(String salt) {
        this.salt = salt;
    }

    /**
     * Saturated fat mapped from JSON key {@code saturated-fat}.
     *
     * @return saturated fat amount string, or {@code null}
     * @example
     * <pre>{@code
     * // after Gson maps {"saturated-fat":"20"} → getSaturated_fat() == "20"
     * }</pre>
     */
    public String getSaturated_fat() {
        return saturated_fat;
    }

    /**
     * Stores saturated fat (JSON key {@code saturated-fat}).
     *
     * @param saturated_fat saturated fat amount from the API
     * @example
     * <pre>{@code
     * nutriments.setSaturated_fat("20");
     * // getSaturated_fat() returns "20"
     * }</pre>
     */
    public void setSaturated_fat(String saturated_fat) {
        this.saturated_fat = saturated_fat;
    }

    /** @return sodium amount string, or {@code null} */
    public String getSodium() {
        return sodium;
    }

    /** @param sodium sodium amount from the API */
    public void setSodium(String sodium) {
        this.sodium = sodium;
    }

    /** @return sugars amount string, or {@code null} */
    public String getSugars() {
        return sugars;
    }

    /** @param sugars sugars amount from the API */
    public void setSugars(String sugars) {
        this.sugars = sugars;
    }

    /**
     * Human-readable dump of all nutriment fields (debug / logging aid).
     *
     * @return multi-line summary; missing fields appear as {@code null} in the text
     * @example
     * <pre>{@code
     * System.out.println(nutriments); // "Carbohydrates: …\nEnergy: …\n…"
     * }</pre>
     */
    @Override
    public String toString() {
        return (
                "Carbohydrates: " + carbohydrates
                + "\nEnergy: " + calories
                + "\nFat: " + fat
                + "\nProteins: " + proteins
                + "\nSalt: " + salt
                + "\nSaturated Fat: " + saturated_fat
                + "\nSodium: " + sodium
                + "\nSugars: " + sugars
        );
    }
}
