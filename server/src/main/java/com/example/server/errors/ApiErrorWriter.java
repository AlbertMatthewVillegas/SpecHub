package com.example.server.errors;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import tools.jackson.databind.json.JsonMapper;

/** Writes an {@link ApiError} from a servlet filter, where {@link GlobalExceptionHandler} does not apply. */
public final class ApiErrorWriter {
	private static final JsonMapper JSON = JsonMapper.builder().build();

	private ApiErrorWriter() {
	}

	public static void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String message)
			throws IOException {
		response.setStatus(status.value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write(JSON.writeValueAsString(ApiError.of(status, message, request.getRequestURI())));
	}
}
