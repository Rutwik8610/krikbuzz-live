package com.krikbuzz.backend.service;

/**
 * Abstraction for invoking an external LLM provider with a grounded system prompt and user prompt.
 */
public interface LlmClient {

	String generateAnswer(String systemPrompt, String userPrompt);

	String getProviderName();

	String getModelName();
}
