package com.example.server.ai;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Asks Google's Gemini for JSON answers. Every failure becomes a 503 that says what the user can do. */
@Component
public class GeminiClient {
	private static final Logger LOGGER = LoggerFactory.getLogger(GeminiClient.class);
	private static final JsonMapper JSON = JsonMapper.builder().build();
	private static final Duration RETRY_DELAY = Duration.ofSeconds(1);

	private final HttpClient http;
	private final String apiKey;
	private final String model;
	private final URI endpoint;
	private final Duration readTimeout;

	public GeminiClient(
			@Value("${app.gemini-api-key:}") String apiKey,
			@Value("${app.gemini-model}") String model,
			@Value("${app.gemini-base-url}") String baseUrl,
			@Value("${app.gemini-connect-timeout-ms}") int connectTimeoutMillis,
			@Value("${app.gemini-read-timeout-ms}") int readTimeoutMillis) {
		this.apiKey = apiKey.trim();
		this.model = model;
		this.endpoint = URI.create(baseUrl + "/models/" + model + ":generateContent");
		this.readTimeout = Duration.ofMillis(readTimeoutMillis);
		this.http = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(connectTimeoutMillis)).build();
	}

	public boolean isConfigured() {
		return !apiKey.isEmpty();
	}

	public String model() {
		return model;
	}

	/**
	 * @param instructions what to do, kept apart from the input so that text in a document is not taken as instructions
	 * @param input the data to work on, sent as JSON
	 * @param schema the shape of the answer, as a Gemini response schema
	 */
	public JsonNode generate(String instructions, Object input, Map<String, Object> schema) {
		if (!isConfigured()) {
			throw unavailable("AI features are not set up on this server");
		}
		String body = JSON.writeValueAsString(Map.of(
				"systemInstruction", Map.of("parts", List.of(Map.of("text", instructions))),
				"contents", List.of(Map.of("role", "user",
						"parts", List.of(Map.of("text", JSON.writeValueAsString(input))))),
				"generationConfig", Map.of("responseMimeType", "application/json", "responseSchema", schema)));
		HttpResponse<String> response;
		try {
			long startedAt = System.nanoTime();
			response = send(body, readTimeout);
			Duration left = readTimeout.minusNanos(System.nanoTime() - startedAt).minus(RETRY_DELAY);
			// Gemini is often overloaded for just a moment. Both attempts together keep to the timeout.
			if (response.statusCode() == 503 && !left.isNegative() && !left.isZero()) {
				Thread.sleep(RETRY_DELAY.toMillis());
				response = send(body, left);
			}
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			throw unavailable("The AI service is temporarily unavailable. Try again shortly");
		} catch (IOException exception) {
			LOGGER.error("Gemini could not be reached", exception);
			throw unavailable("The AI service is temporarily unavailable. Try again shortly");
		}
		if (response.statusCode() != 200) {
			LOGGER.error("Gemini answered {}: {}", response.statusCode(), errorMessage(response.body()));
			throw unavailable(response.statusCode() == 429
					? "The AI service's usage limit has been reached. Try again later"
					: "The AI service is temporarily unavailable. Try again shortly");
		}
		return answer(response.body());
	}

	private HttpResponse<String> send(String body, Duration timeout) throws IOException, InterruptedException {
		// The key goes in a header, not the URL, so that it never ends up in logs.
		HttpRequest request = HttpRequest.newBuilder(endpoint)
				.timeout(timeout)
				.header("Content-Type", "application/json")
				.header("X-goog-api-key", apiKey)
				.POST(HttpRequest.BodyPublishers.ofString(body))
				.build();
		return http.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private static JsonNode answer(String body) {
		String finishReason = "";
		try {
			JsonNode candidate = JSON.readTree(body).path("candidates").path(0);
			finishReason = candidate.path("finishReason").asString("");
			StringBuilder text = new StringBuilder();
			for (JsonNode part : candidate.path("content").path("parts")) {
				if (!part.path("thought").asBoolean(false)) {
					text.append(part.path("text").asString(""));
				}
			}
			JsonNode answer = JSON.readTree(text.toString());
			if (answer.isObject()) {
				return answer;
			}
		} catch (JacksonException exception) {
			// Refused and cut-off answers are not complete JSON; they are handled below.
		}
		LOGGER.warn("Gemini gave no usable answer; finish reason: {}", finishReason);
		throw unavailable("The AI could not answer this request. Try again with different or less text");
	}

	private static String errorMessage(String body) {
		try {
			return JSON.readTree(body).path("error").path("message").asString("no details");
		} catch (JacksonException exception) {
			return "no details";
		}
	}

	private static ResponseStatusException unavailable(String message) {
		return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, message);
	}
}
