package com.hireready.ai;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

import org.springframework.http.HttpStatus;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireready.web.ApiException;

/** Tiny JSON-over-HTTP helper shared by the AI providers. */
final class HttpJson {
    static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build();

    private HttpJson() {
    }

    static JsonNode post(String url, Map<String, String> headers, JsonNode body) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(120))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(MAPPER.writeValueAsString(body)));
            headers.forEach(builder::header);

            HttpResponse<String> response = CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                String text = response.body() == null ? "" : response.body();
                if (text.length() > 500) text = text.substring(0, 500) + "...";
                throw new ApiException(HttpStatus.BAD_GATEWAY,
                        "AI provider returned HTTP " + response.statusCode() + ": " + text);
            }
            return MAPPER.readTree(response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI request was interrupted.");
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Could not reach the AI provider: " + e.getMessage());
        }
    }

    static float[] toFloatArray(JsonNode arrayNode) {
        if (arrayNode == null || !arrayNode.isArray()) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI provider returned no embedding.");
        }
        float[] out = new float[arrayNode.size()];
        for (int i = 0; i < out.length; i++) out[i] = (float) arrayNode.get(i).asDouble();
        return out;
    }

    static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max);
    }
}
