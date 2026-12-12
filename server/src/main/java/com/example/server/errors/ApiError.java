package com.example.server.errors;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/**
 * The body of every error response.
 *
 * @param error the status's standard name, such as "Not Found"
 * @param message safe to show to the user
 * @param fieldErrors what is wrong with each request field; empty unless validation failed
 */
public record ApiError(
		Instant timestamp, int status, String error, String message, String path, List<FieldError> fieldErrors) {

	public record FieldError(String field, String message) {
	}

	public static ApiError of(HttpStatusCode status, String message, String path) {
		return of(status, message, path, List.of());
	}

	public static ApiError of(HttpStatusCode status, String message, String path, List<FieldError> fieldErrors) {
		HttpStatus known = HttpStatus.resolve(status.value());
		return new ApiError(Instant.now(), status.value(), known == null ? "Error" : known.getReasonPhrase(),
				message, path, fieldErrors);
	}
}
