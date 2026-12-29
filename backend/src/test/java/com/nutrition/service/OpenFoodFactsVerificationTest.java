package com.nutrition.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Payload-level verification tests for Open Food Facts barcode lookups. */
class OpenFoodFactsVerificationTest {

    @Test
    void invalidBarcodeIsRejectedWithoutNetworkCall() {
        RestTemplate restTemplate = new RestTemplate();
        OpenFoodFactsClient client = new OpenFoodFactsClient(restTemplate);

        OpenFoodFactsClient.BarcodeLookup result = client.lookupProduct("abc-123");
        assertNull(result.product);
        assertEquals("INVALID_BARCODE", result.outcome);
    }

    @Test
    void statusZeroWithHttp200ReportsNotFound() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(restTemplate);
        for (int i = 0; i < 3; i++) {
            server.expect(requestTo(containsString("8901234567890.json")))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withSuccess("{\"status\":0}", MediaType.APPLICATION_JSON));
        }

        OpenFoodFactsClient client = new OpenFoodFactsClient(restTemplate);
        OpenFoodFactsClient.BarcodeLookup result = client.lookupProduct("8901234567890");
        assertNull(result.product);
        assertEquals("NOT_FOUND", result.outcome);
        server.verify();
    }

    @Test
    void statusOneWithoutIngredientsOrNutritionReportsIncompleteData() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(restTemplate);
        for (int i = 0; i < 3; i++) {
            server.expect(requestTo(containsString("8901234567890.json")))
                    .andRespond(withSuccess("{\"status\":1,\"product\":{\"product_name\":\"Sample Snack\"}}",
                            MediaType.APPLICATION_JSON));
        }

        OpenFoodFactsClient client = new OpenFoodFactsClient(restTemplate);
        OpenFoodFactsClient.BarcodeLookup result = client.lookupProduct("8901234567890");
        assertNull(result.product);
        assertEquals("INCOMPLETE_DATA", result.outcome);
    }

    @Test
    void rateLimitedEndpointsReportSourceUnavailableInsteadOfNotFound() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(restTemplate);
        for (int i = 0; i < 3; i++) {
            server.expect(requestTo(containsString("8901234567890.json")))
                    .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        }

        OpenFoodFactsClient client = new OpenFoodFactsClient(restTemplate);
        OpenFoodFactsClient.BarcodeLookup result = client.lookupProduct("8901234567890");
        assertNull(result.product);
        assertEquals("SOURCE_UNAVAILABLE", result.outcome);
    }

    @Test
    void validProductRecordReturnsOk() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(restTemplate);
        server.expect(requestTo(containsString("world.openfoodfacts.org/api/v2/product/8901234567890.json")))
                .andRespond(withSuccess(
                        "{\"status\":1,\"product\":{\"product_name\":\"Oats\",\"nutriments\":{\"energy-kcal_100g\":380}}}",
                        MediaType.APPLICATION_JSON));

        OpenFoodFactsClient client = new OpenFoodFactsClient(restTemplate);
        OpenFoodFactsClient.BarcodeLookup result = client.lookupProduct("8901234567890");
        assertNotNull(result.product);
        assertEquals("OK", result.outcome);
    }
}
