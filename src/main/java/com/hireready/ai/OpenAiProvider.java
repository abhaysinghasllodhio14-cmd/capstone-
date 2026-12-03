package com.hireready.ai;

import java.util.HashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hireready.web.ApiException;

/** Works with OpenAI and any OpenAI-compatible endpoint (Gemini compat layer, OpenRouter, ...). */
public class OpenAiProvider implements AiProvider {
    private final String apiKey;
    private final String baseUrl;
    private final String chatModel;
    private final String embedModel;
    private final String allowedOrigin;

    public OpenAiProvider(String apiKey, String baseUrl, String chatModel, String embedModel, String allowedOrigin) {
        if (apiKey == null || apiKey.isBlank()
                || apiKey.equals("your_openai_api_key_here") || apiKey.equals("your_api_key_here")) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "OPENAI_API_KEY is not set. Add it to env.env.");
        }
        this.apiKey = apiKey;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.chatModel = chatModel;
        this.embedModel = embedModel;
        this.allowedOrigin = allowedOrigin;
    }

    private Map<String, String> headers() {
        Map<String, String> h = new HashMap<>();
        h.put("Authorization", "Bearer " + apiKey);
        // OpenRouter requires extra headers for identification
        if (baseUrl.contains("openrouter")) {
            h.put("HTTP-Referer", allowedOrigin);
            h.put("X-Title", "HireReady AI Interview Prep");
        }
        return h;
    }

    @Override
    public String chat(String systemPrompt, String userPrompt, boolean jsonMode) {
        ObjectNode body = HttpJson.MAPPER.createObjectNode();
        body.put("model", chatModel);
        ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "system").put("content", systemPrompt);
        messages.addObject().put("role", "user").put("content", userPrompt);
        body.put("temperature", 0.4);
        if (jsonMode) body.putObject("response_format").put("type", "json_object");

        JsonNode response = HttpJson.post(baseUrl + "/chat/completions", headers(), body);
        return response.path("choices").path(0).path("message").path("content").asText("");
    }

    @Override
    public float[] embed(String text) {
        ObjectNode body = HttpJson.MAPPER.createObjectNode();
        body.put("model", embedModel);
        body.put("input", HttpJson.truncate(text, 8000));

        JsonNode response = HttpJson.post(baseUrl + "/embeddings", headers(), body);
        return HttpJson.toFloatArray(response.path("data").path(0).path("embedding"));
    }
}
