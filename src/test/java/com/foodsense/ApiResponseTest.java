/*
 * Unit tests for ApiResponse JSON deserialization and status/code/product accessors.
 */
package com.foodsense;

import com.google.gson.Gson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ApiResponse Model Tests")
class ApiResponseTest {

    private final Gson gson = new Gson();

    @Test
    @DisplayName("Should deserialize status, code, and product from API JSON")
    void testFoundResponseDeserialization() {
        String json = """
                {
                  "status": 1,
                  "code": "0049000006346",
                  "product": {
                    "product_name": "Classic Cola",
                    "brands": "Acme"
                  }
                }
                """;
        ApiResponse response = gson.fromJson(json, ApiResponse.class);
        assertEquals(1, response.getStatus());
        assertEquals("0049000006346", response.getCode());
        assertNotNull(response.getProduct());
        assertEquals("Classic Cola", response.getProduct().getProduct_name());
        assertEquals("Acme", response.getProduct().getBrands());
    }

    @Test
    @DisplayName("Should deserialize not-found status with null product")
    void testNotFoundResponseDeserialization() {
        String json = """
                {
                  "status": 0,
                  "code": "0000000000000"
                }
                """;
        ApiResponse response = gson.fromJson(json, ApiResponse.class);
        assertEquals(0, response.getStatus());
        assertEquals("0000000000000", response.getCode());
        assertNull(response.getProduct());
    }

    @Test
    @DisplayName("Should handle default null product")
    void testNullProductHandling() {
        ApiResponse response = new ApiResponse();
        assertEquals(0, response.getStatus());
        assertNull(response.getCode());
        assertNull(response.getProduct());
    }
}
