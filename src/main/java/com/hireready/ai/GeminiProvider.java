package com.hireready.ai;

import java.util.Map;

import org.springframework.http.HttpStatus;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hireready.web.ApiException;

/** Native Google Gemini REST API (generateContent / embedContent). */
public class GeminiProvider implements AiProvider {
    private static final String BASE = "https://generativelanguage.googleapis.com/v1beta/";

    private final String apiKey;
    private final String chatModel;
    private final String embedModel; // e.g. "models/gemini-embedding-001"

    public GeminiProvider(String apiKey, String chatModel, String embedModel) {
        if (apiKey == null || apiKey.isBlank() || apiKey.equals("your_gemini_api_key_here")) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "GEMINI_API_KEY is not set. Add it to env.env.");
        }
        this.apiKey = apiKey;
        this.chatModel = chatModel;
        this.embedModel = embedModel.startsWith("models/") ? embedModel : "models/" + embedModel;
    }

    private Map<String, String> headers() {
        return Map.of("x-goog-api-key", apiKey);
    }

    @Override
    public String chat(String systemPrompt, String userPrompt, boolean jsonMode) {
        ObjectNode body = HttpJson.MAPPER.createObjectNode();
        body.putObject("system_instruction").putArray("parts").addObject().put("text", systemPrompt);
        ObjectNode content = body.putArray("contents").addObject();
        content.put("role", "user");
        content.putArray("parts").addObject().put("text", userPrompt);
        ObjectNode config = body.putObject("generationConfig");
        config.put("temperature", 0.4);
        if (jsonMode) config.put("responseMimeType", "application/json");

        JsonNode response = HttpJson.post(BASE + "models/" + chatModel + ":generateContent", headers(), body);
        return response.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText("");
    }

    @Override
    public float[] embed(String text) {
        ObjectNode body = HttpJson.MAPPER.createObjectNode();
        body.put("model", embedModel);
        body.putObject("content").putArray("parts").addObject().put("text", HttpJson.truncate(text, 8000));

        JsonNode response = HttpJson.post(BASE + embedModel + ":embedContent", headers(), body);
        return HttpJson.toFloatArray(response.path("embedding").path("values"));
    }
}
