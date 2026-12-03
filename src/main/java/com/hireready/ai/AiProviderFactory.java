package com.hireready.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Lazily builds (and caches) the configured provider. Lazy so the app can start
 * without an API key and only complain when AI is actually needed.
 * Switch vendors with AI_PROVIDER=openai|gemini.
 */
@Component
public class AiProviderFactory {
    @Value("${ai.provider}") private String provider;

    @Value("${ai.openai.api-key}") private String openaiKey;
    @Value("${ai.openai.base-url}") private String openaiBaseUrl;
    @Value("${ai.openai.chat-model}") private String openaiChatModel;
    @Value("${ai.openai.embed-model}") private String openaiEmbedModel;

    @Value("${ai.gemini.api-key}") private String geminiKey;
    @Value("${ai.gemini.chat-model}") private String geminiChatModel;
    @Value("${ai.gemini.embed-model}") private String geminiEmbedModel;

    @Value("${app.allowed-origin}") private String allowedOrigin;

    private AiProvider instance;

    public synchronized AiProvider get() {
        if (instance == null) {
            if ("gemini".equalsIgnoreCase(provider)) {
                instance = new GeminiProvider(geminiKey, geminiChatModel, geminiEmbedModel);
            } else {
                instance = new OpenAiProvider(openaiKey, openaiBaseUrl, openaiChatModel,
                        openaiEmbedModel, allowedOrigin);
            }
        }
        return instance;
    }
}
