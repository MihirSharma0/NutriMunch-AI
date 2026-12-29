package com.nutrition.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * HTTP transport client for OpenRouter chat-completion calls.
 * Handles dynamic settings resolution, configured HTTP-Referer, connection testing,
 * and prioritized model-chain fallback.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OpenRouterClient {

    @Value("${openrouter.api.url:https://openrouter.ai/api/v1}")
    private String openRouterBaseUrl;

    @Value("${openrouter.api.key:mock-key}")
    private String openRouterApiKey;

    @Value("${openrouter.api.model:google/gemini-2.5-flash}")
    private String openRouterModel;

    @Value("${app.frontend.origin:http://localhost:5173}")
    private String frontendOrigin;

    private final SystemSettingService systemSettingService;
    private final RestTemplate restTemplate;

    public String getEffectiveBaseUrl() {
        if (systemSettingService != null) {
            String dbVal = systemSettingService.getSetting("OPENROUTER_BASE_URL", null);
            if (dbVal != null && !dbVal.isBlank()) {
                return dbVal;
            }
        }
        return (openRouterBaseUrl != null && !openRouterBaseUrl.isBlank())
                ? openRouterBaseUrl : "https://openrouter.ai/api/v1";
    }

    public String getEffectiveApiKey() {
        if (systemSettingService != null) {
            String dbVal = systemSettingService.getSetting("OPENROUTER_API_KEY", null);
            if (dbVal != null && !dbVal.isBlank()) {
                return dbVal;
            }
        }
        return openRouterApiKey;
    }

    public String getEffectiveModel() {
        if (systemSettingService != null) {
            String dbVal = systemSettingService.getSetting("OPENROUTER_MODEL", null);
            if (dbVal != null && !dbVal.isBlank()) {
                return dbVal;
            }
        }
        return (openRouterModel != null && !openRouterModel.isBlank())
                ? openRouterModel : "google/gemini-2.5-flash";
    }

    public boolean isConfigured() {
        String key = getEffectiveApiKey();
        return key != null && !key.isBlank() && !"mock-key".equals(key);
    }

    public String resolveReferer() {
        if (frontendOrigin != null && !frontendOrigin.isBlank()) {
            String first = frontendOrigin.split(",")[0].trim();
            if (!first.isEmpty()) {
                return first;
            }
        }
        return "http://localhost:5173";
    }

    public HttpHeaders buildHeaders(String apiKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);
        headers.set("HTTP-Referer", resolveReferer());
        headers.set("X-Title", "Nutrition-AI");
        return headers;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> testConnection(String candidateKey, String candidateModel, String candidateBaseUrl) {
        String key = (candidateKey != null && !candidateKey.isBlank()) ? candidateKey.trim() : getEffectiveApiKey();
        String model = (candidateModel != null && !candidateModel.isBlank()) ? candidateModel.trim() : getEffectiveModel();
        String baseUrl = (candidateBaseUrl != null && !candidateBaseUrl.isBlank()) ? candidateBaseUrl.trim() : getEffectiveBaseUrl();

        if (key == null || key.isBlank() || "mock-key".equals(key)) {
            return Map.of("success", false, "message", "API key is missing or set to mock-key");
        }

        String url = baseUrl.replaceAll("/+$", "") + "/chat/completions";
        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("messages", List.of(Map.of("role", "user", "content", "Reply with 'OK' only")));
        body.put("max_tokens", 10);

        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(
                    url, new HttpEntity<>(body, buildHeaders(key)), Map.class);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                List<Map<String, Object>> choices = (List<Map<String, Object>>) response.getBody().get("choices");
                if (choices != null && !choices.isEmpty()) {
                    Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
                    String reply = message != null ? (String) message.get("content") : "Connected";
                    return Map.of("success", true, "message",
                            "Connection verified successfully: " + (reply != null ? reply.trim() : "OK"), "model", model);
                }
            }
            return Map.of("success", false, "message",
                    "Received HTTP " + response.getStatusCode().value() + " with empty choices");
        } catch (HttpStatusCodeException httpEx) {
            return Map.of("success", false, "message",
                    "HTTP " + httpEx.getStatusCode().value() + ": " + httpEx.getResponseBodyAsString());
        } catch (Exception ex) {
            return Map.of("success", false, "message", "Connection failed: " + ex.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    public String callTextWithFallback(String prompt, boolean jsonResponse, double temperature) {
        if (!isConfigured()) {
            return null;
        }
        String apiKey = getEffectiveApiKey();

        List<String> modelsToTry = new ArrayList<>();
        String currentModel = getEffectiveModel();
        if (currentModel != null && !currentModel.isBlank()) {
            modelsToTry.add(currentModel.trim());
        }
        modelsToTry.addAll(List.of(
                "google/gemini-2.5-flash",
                "google/gemini-2.0-flash-001",
                "meta-llama/llama-3.3-70b-instruct"));

        String url = getEffectiveBaseUrl().replaceAll("/+$", "") + "/chat/completions";
        HttpHeaders headers = buildHeaders(apiKey);

        for (String model : modelsToTry) {
            Map<String, Object> body = new HashMap<>();
            body.put("model", model);
            body.put("messages", List.of(Map.of("role", "user", "content", prompt)));
            body.put("temperature", temperature);
            if (jsonResponse) {
                body.put("response_format", Map.of("type", "json_object"));
            }

            try {
                ResponseEntity<Map> response = restTemplate.postForEntity(
                        url, new HttpEntity<>(body, headers), Map.class);
                if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                    List<Map<String, Object>> choices = (List<Map<String, Object>>) response.getBody().get("choices");
                    if (choices != null && !choices.isEmpty()) {
                        Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
                        if (message != null && message.containsKey("content")) {
                            String text = (String) message.get("content");
                            if (text != null && !text.isBlank()) {
                                return text.trim();
                            }
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("OpenRouter model {} failed: {}", model, e.getMessage());
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public String callMultimodalJson(List<Map<String, Object>> userContentList, double temperature) {
        String url = getEffectiveBaseUrl().replaceAll("/+$", "") + "/chat/completions";
        Map<String, Object> body = new HashMap<>();
        body.put("model", getEffectiveModel());
        body.put("messages", List.of(Map.of("role", "user", "content", userContentList)));
        body.put("response_format", Map.of("type", "json_object"));
        body.put("temperature", temperature);

        ResponseEntity<Map> response = restTemplate.postForEntity(
                url, new HttpEntity<>(body, buildHeaders(getEffectiveApiKey())), Map.class);

        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            throw new RuntimeException("OpenRouter API returned empty or unsuccessful response");
        }

        List<Map<String, Object>> choices = (List<Map<String, Object>>) response.getBody().get("choices");
        if (choices == null || choices.isEmpty()) {
            throw new RuntimeException("Empty response choices from OpenRouter API");
        }

        Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
        String content = message != null ? (String) message.get("content") : "";
        return extractJsonObject(content);
    }

    public static String extractJsonObject(String content) {
        String rawText = content != null ? content.trim() : "";
        rawText = rawText.replaceAll("```json", "").replaceAll("```", "").trim();
        int firstBrace = rawText.indexOf('{');
        int lastBrace = rawText.lastIndexOf('}');
        if (firstBrace != -1 && lastBrace > firstBrace) {
            return rawText.substring(firstBrace, lastBrace + 1);
        }
        return rawText;
    }

    public static String classifyFailure(Exception e) {
        if (e instanceof HttpStatusCodeException http) {
            int code = http.getStatusCode().value();
            if (code == 402)
                return "the AI vision account has insufficient credits or requires a credit top-up (HTTP 402)";
            if (code == 429)
                return "the AI vision service is rate-limiting requests (HTTP 429)";
            if (http.getStatusCode().is5xxServerError())
                return "the AI vision service returned a server error (HTTP " + code + ")";
            if (code == 401 || code == 403)
                return "the AI vision service rejected its API key (HTTP " + code + ")";
            if (code == 400)
                return "the AI vision service rejected the request (HTTP 400); the photo may be unreadable";
            return "the AI vision service returned HTTP " + code;
        }
        if (e instanceof ResourceAccessException)
            return "the AI vision service could not be reached or timed out";
        return "the AI vision service did not return a usable result";
    }
}
