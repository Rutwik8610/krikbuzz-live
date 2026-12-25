package com.krikbuzz.backend.service;

import com.krikbuzz.backend.exception.AiProviderException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * HTTP client supporting Gemini and OpenAI-compatible (Groq / OpenRouter) LLM APIs.
 */
@Component
public class HttpLlmClient implements LlmClient {

	private static final Logger log = LoggerFactory.getLogger(HttpLlmClient.class);

	private final ObjectMapper objectMapper;
	private final HttpClient httpClient;
	private final String provider;
	private final String apiKey;
	private final String model;
	private final String baseUrl;
	private final long timeoutMs;

	public HttpLlmClient(
			ObjectMapper objectMapper,
			@Value("${app.ai.provider:gemini}") String provider,
			@Value("${app.ai.api-key:}") String apiKey,
			@Value("${app.ai.model:gemini-3.5-flash-lite}") String model,
			@Value("${app.ai.base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl,
			@Value("${app.ai.timeout-ms:10000}") long timeoutMs) {
		this.objectMapper = objectMapper;
		this.provider = provider == null ? "gemini" : provider.trim().toLowerCase();
		this.apiKey = apiKey == null ? "" : apiKey.trim();
		this.model = model;
		this.baseUrl = baseUrl.replaceAll("/+$", "");
		this.timeoutMs = timeoutMs;
		this.httpClient = HttpClient.newBuilder()
				.connectTimeout(Duration.ofMillis(timeoutMs))
				.build();
	}

	@Override
	public String generateAnswer(String systemPrompt, String userPrompt) {
		return generateAnswerWithKey(systemPrompt, userPrompt, this.apiKey);
	}

	public String generateAnswerWithKey(String systemPrompt, String userPrompt, String apiKeyOverride) {
		String effectiveKey = (apiKeyOverride != null && !apiKeyOverride.isBlank())
				? apiKeyOverride.trim()
				: this.apiKey;
		if (effectiveKey.isEmpty()) {
			throw new AiProviderException("AI provider is not configured (API key is missing)");
		}

		HttpRequest request = "gemini".equals(provider)
				? buildGeminiRequest(systemPrompt, userPrompt, effectiveKey)
				: buildOpenAiCompatibleRequest(systemPrompt, userPrompt, effectiveKey);

		try {
			HttpResponse<String> response =
					httpClient.send(request, HttpResponse.BodyHandlers.ofString());

			if (response.statusCode() < 200 || response.statusCode() >= 300) {
				log.warn("AI provider {} returned status {}: {}", provider, response.statusCode(), response.body());
				throw new AiProviderException(
						"AI provider returned error status " + response.statusCode());
			}

			String text = extractAnswerText(response.body());
			if (text == null || text.isBlank()) {
				throw new AiProviderException("AI provider returned an empty response");
			}
			return text.trim();
		} catch (HttpTimeoutException ex) {
			throw new AiProviderException("AI provider request timed out", ex);
		} catch (IOException ex) {
			throw new AiProviderException("Failed to communicate with AI provider", ex);
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new AiProviderException("AI provider request was interrupted", ex);
		}
	}

	@Override
	public String getProviderName() {
		return provider;
	}

	@Override
	public String getModelName() {
		return model;
	}

	private HttpRequest buildGeminiRequest(
			String systemPrompt, String userPrompt, String effectiveKey) {
		Map<String, Object> body = Map.of(
				"systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))),
				"contents", List.of(Map.of("parts", List.of(Map.of("text", userPrompt)))),
				"generationConfig", Map.of("temperature", 0.2, "maxOutputTokens", 300));

		String url = baseUrl + "/models/" + model + ":generateContent?key=" + effectiveKey;
		return HttpRequest.newBuilder()
				.uri(URI.create(url))
				.timeout(Duration.ofMillis(timeoutMs))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
				.build();
	}

	private HttpRequest buildOpenAiCompatibleRequest(
			String systemPrompt, String userPrompt, String effectiveKey) {
		Map<String, Object> body = Map.of(
				"model", model,
				"temperature", 0.2,
				"max_tokens", 300,
				"messages", List.of(
						Map.of("role", "system", "content", systemPrompt),
						Map.of("role", "user", "content", userPrompt)));

		String url = baseUrl + "/chat/completions";
		return HttpRequest.newBuilder()
				.uri(URI.create(url))
				.timeout(Duration.ofMillis(timeoutMs))
				.header("Content-Type", "application/json")
				.header("Authorization", "Bearer " + effectiveKey)
				.POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
				.build();
	}

	private String extractAnswerText(String responseBody) {
		JsonNode root = objectMapper.readTree(responseBody);
		if ("gemini".equals(provider)) {
			JsonNode textNode = root.path("candidates").path(0)
					.path("content").path("parts").path(0).path("text");
			return textNode.isMissingNode() ? null : textNode.asString();
		}
		JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
		return contentNode.isMissingNode() ? null : contentNode.asString();
	}
}
