package com.hireready.ai;

/** One interface for chat + embeddings, regardless of which AI vendor is configured. */
public interface AiProvider {

    /** Sends a chat completion request and returns the raw text response. */
    String chat(String systemPrompt, String userPrompt, boolean jsonMode);

    /** Returns an embedding vector for the given text. */
    float[] embed(String text);
}
