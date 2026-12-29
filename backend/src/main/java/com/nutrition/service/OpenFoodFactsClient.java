package com.nutrition.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Open Food Facts REST client with payload-level verification.
 * Inspects the JSON {@code status} field and product completeness instead of trusting HTTP codes alone.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OpenFoodFactsClient {

    private static final int MIN_BARCODE_DIGITS = 8;
    private static final int MAX_BARCODE_DIGITS = 14;

    private final RestTemplate restTemplate;

    public static final class BarcodeLookup {
        public final Map<String, Object> product;
        public final String outcome;
        public final String message;

        public BarcodeLookup(Map<String, Object> product, String outcome, String message) {
            this.product = product;
            this.outcome = outcome;
            this.message = message;
        }
    }

    public String normaliseBarcode(String raw) {
        return raw == null ? "" : raw.replaceAll("[\\s\\-]", "");
    }

    public String barcodeValidationError(String raw) {
        String clean = normaliseBarcode(raw);
        if (clean.isEmpty()) {
            return "No barcode was provided. Enter the 8 to 14 digits printed beneath the barcode on the package.";
        }
        if (!clean.matches("\\d+")) {
            return "'" + (raw == null ? "" : raw.trim())
                    + "' is not a valid barcode: it contains letters or symbols. Barcodes contain digits only.";
        }
        if (clean.length() < MIN_BARCODE_DIGITS || clean.length() > MAX_BARCODE_DIGITS) {
            return "'" + clean + "' has " + clean.length()
                    + " digits. A valid barcode has 8 to 14 digits (EAN-8, UPC-A, EAN-13 or GTIN-14). "
                    + "Check that the whole number was entered or scanned.";
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public BarcodeLookup lookupProduct(String barcode) {
        String cleanBarcode = normaliseBarcode(barcode);
        String validationError = barcodeValidationError(cleanBarcode);
        if (validationError != null) {
            return new BarcodeLookup(null, "INVALID_BARCODE", validationError);
        }

        List<String> urls = List.of(
                "https://world.openfoodfacts.org/api/v2/product/" + cleanBarcode + ".json",
                "https://in.openfoodfacts.org/api/v2/product/" + cleanBarcode + ".json",
                "https://world.openfoodfacts.org/api/v0/product/" + cleanBarcode + ".json");

        HttpHeaders headers = new HttpHeaders();
        headers.set("User-Agent", "NutritionAIApp/1.0 (contact@nutritionai.com)");
        HttpEntity<Void> entity = new HttpEntity<>(headers);

        boolean answered = false;
        boolean incomplete = false;
        Set<String> failures = new LinkedHashSet<>();

        for (String url : urls) {
            try {
                ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);
                Map body = response.getBody();
                if (body == null || body.get("status") == null) {
                    failures.add("an unrecognised response");
                    continue;
                }
                answered = true;
                Object statusObj = body.get("status");
                if (statusObj.equals(1) || "1".equals(statusObj.toString())) {
                    Map<String, Object> product = (Map<String, Object>) body.get("product");
                    if (hasUsableProductData(product)) {
                        return new BarcodeLookup(product, "OK", null);
                    }
                    incomplete = true;
                }
            } catch (HttpStatusCodeException httpError) {
                String responseBody = httpError.getResponseBodyAsString();
                int statusCode = httpError.getStatusCode().value();
                if (responseBody != null && responseBody.contains("\"status\"")) {
                    answered = true;
                } else if (statusCode == 429) {
                    failures.add("the database rate-limited this request (HTTP 429)");
                } else if (httpError.getStatusCode().is5xxServerError()) {
                    failures.add("the database returned a server error (HTTP " + statusCode + ")");
                } else {
                    failures.add("the database returned HTTP " + statusCode);
                }
                log.warn("OpenFoodFacts lookup {} -> HTTP {}", url, statusCode);
            } catch (ResourceAccessException networkError) {
                failures.add("the database could not be reached or timed out");
                log.warn("OpenFoodFacts lookup {} failed: {}", url, networkError.getMessage());
            } catch (Exception e) {
                failures.add("an unexpected error (" + e.getClass().getSimpleName() + ")");
                log.warn("OpenFoodFacts lookup {} failed: {}", url, e.getMessage());
            }
        }

        String label = "barcode " + cleanBarcode;
        if (incomplete) {
            return new BarcodeLookup(null, "INCOMPLETE_DATA",
                    "We found " + label
                            + " in the product database, but its record has no usable ingredient list or nutrition "
                            + "values, so an analysis would be guesswork. Scan the product's ingredient or "
                            + "nutrition label with image analysis instead.");
        }
        if (answered) {
            return new BarcodeLookup(null, "NOT_FOUND", notFoundMessage(cleanBarcode));
        }
        String reason = failures.isEmpty() ? "the sources returned no product record"
                : String.join("; ", failures);
        return new BarcodeLookup(null, "SOURCE_UNAVAILABLE",
                "We couldn't check " + label + " just now: " + reason
                        + ". This is a temporary lookup problem, not a 'product not found' result. "
                        + "Please try again in a moment.");
    }

    public boolean hasUsableProductData(Map<String, Object> product) {
        if (product == null || product.isEmpty())
            return false;
        if (firstNonBlank(product.get("product_name"), product.get("product_name_en")) == null)
            return false;
        boolean hasIngredients = firstNonBlank(product.get("ingredients_text"),
                product.get("ingredients_text_en")) != null;
        boolean hasNutrition = product.get("nutriments") instanceof Map && !((Map<?, ?>) product.get("nutriments")).isEmpty();
        return hasIngredients || hasNutrition;
    }

    public String firstNonBlank(Object... values) {
        for (Object value : values) {
            if (value != null && !value.toString().trim().isEmpty())
                return value.toString().trim();
        }
        return null;
    }

    public String notFoundMessage(String barcode) {
        String label = barcode == null || barcode.isBlank() ? "this barcode" : "barcode " + barcode.trim();
        return "We couldn't find " + label
                + " in our food product databases. You can scan the product's ingredient or nutrition label with the image analysis feature instead.";
    }
}
