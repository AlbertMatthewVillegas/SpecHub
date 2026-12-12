package com.example.server.errors;

import java.sql.SQLException;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestValueException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

/** Turns every exception into an {@link ApiError}. Details of unexpected ones are logged, never sent. */
@RestControllerAdvice
public class GlobalExceptionHandler {
	private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);
	private static final String UNEXPECTED = "Something went wrong on our side. Please try again later.";
	private static final String CONFLICT =
			"This conflicts with something that already exists or has just changed. Reload and try again.";

	@ExceptionHandler
	ResponseEntity<ApiError> handleInvalidBody(MethodArgumentNotValidException exception, HttpServletRequest request) {
		List<ApiError.FieldError> fieldErrors = exception.getBindingResult().getFieldErrors().stream()
				.map(error -> new ApiError.FieldError(error.getField(), error.getDefaultMessage()))
				.sorted(Comparator.comparing(ApiError.FieldError::field))
				.toList();
		String message = fieldErrors.stream()
				.map(ApiError.FieldError::message)
				.distinct()
				.collect(Collectors.joining(". "));
		return ResponseEntity.badRequest().body(ApiError.of(HttpStatus.BAD_REQUEST,
				message.isEmpty() ? "The request is invalid" : message, request.getRequestURI(), fieldErrors));
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException exception, HttpServletRequest request) {
		return respond(HttpStatus.BAD_REQUEST, "The request body is missing or is not valid JSON for this request", request);
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handleInvalidParameter(
			MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
		return respond(HttpStatus.BAD_REQUEST, "The value of \"" + exception.getName() + "\" is invalid", request);
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handleMissingValue(MissingRequestValueException exception, HttpServletRequest request) {
		return respond(HttpStatus.BAD_REQUEST, exception instanceof MissingServletRequestParameterException missing
				? "\"" + missing.getParameterName() + "\" is required"
				: "A required value is missing from the request", request);
	}

	/** Refusals by the services: their reasons are written for the user, except those of internal errors. */
	@ExceptionHandler
	ResponseEntity<ApiError> handleRefusal(ResponseStatusException exception, HttpServletRequest request) {
		HttpStatusCode status = exception.getStatusCode();
		if (status.value() == HttpStatus.INTERNAL_SERVER_ERROR.value()) {
			return handleUnexpected(exception, request);
		}
		return respond(status, exception.getReason() == null ? standardMessage(status) : exception.getReason(), request);
	}

	/** Two requests changed the same thing at once, and the database's constraints refused the second. */
	@ExceptionHandler
	ResponseEntity<ApiError> handleConstraintViolation(
			DataIntegrityViolationException exception, HttpServletRequest request) {
		String state = sqlState(exception);
		if ("23505".equals(state) || "23503".equals(state)) {
			LOGGER.warn("{} {} broke a database constraint: {}", request.getMethod(), request.getRequestURI(),
					exception.getMostSpecificCause().getMessage());
			return respond(HttpStatus.CONFLICT, CONFLICT, request);
		}
		return handleUnexpected(exception, request);
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handleConcurrentChange(ConcurrencyFailureException exception, HttpServletRequest request) {
		LOGGER.warn("{} {} lost to a concurrent change", request.getMethod(), request.getRequestURI(), exception);
		return respond(HttpStatus.CONFLICT, CONFLICT, request);
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handleUnexpected(Exception exception, HttpServletRequest request) {
		// Spring's own exceptions say which status they stand for: unknown paths, unsupported methods and so on.
		if (exception instanceof ErrorResponse known && known.getStatusCode().is4xxClientError()) {
			HttpHeaders headers = new HttpHeaders();
			headers.putAll(known.getHeaders());
			return ResponseEntity.status(known.getStatusCode()).headers(headers).body(ApiError.of(
					known.getStatusCode(), standardMessage(known.getStatusCode()), request.getRequestURI()));
		}
		LOGGER.error("{} {} failed", request.getMethod(), request.getRequestURI(), exception);
		return respond(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED, request);
	}

	private static ResponseEntity<ApiError> respond(HttpStatusCode status, String message, HttpServletRequest request) {
		return ResponseEntity.status(status).body(ApiError.of(status, message, request.getRequestURI()));
	}

	private static String standardMessage(HttpStatusCode status) {
		return switch (status.value()) {
			case 401 -> "Authentication required";
			case 403 -> "You do not have permission to do this";
			case 404 -> "The requested resource was not found";
			case 405 -> "This method is not supported here";
			case 415 -> "This content type is not supported; send JSON";
			default -> status.is4xxClientError() ? "The request is invalid" : UNEXPECTED;
		};
	}

	private static String sqlState(Throwable exception) {
		for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
			if (cause instanceof SQLException sql) {
				return sql.getSQLState();
			}
		}
		return null;
	}
}
