package com.example.server.services;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {
	private static final String HEADER = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
	private static final String ISSUER = "spechub";
	private static final String AUDIENCE = "spechub-api";
	private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
	private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

	private final byte[] secret;
	private final long ttlSeconds;

	public JwtTokenService(
			@Value("${app.jwt-secret}") String secret,
			@Value("${app.jwt-ttl-minutes}") long ttlMinutes) {
		this.secret = secret.getBytes(StandardCharsets.UTF_8);
		if (this.secret.length < 32) {
			throw new IllegalArgumentException("app.jwt-secret must be at least 32 bytes");
		}
		if (ttlMinutes <= 0) {
			throw new IllegalArgumentException("app.jwt-ttl-minutes must be positive");
		}
		this.ttlSeconds = Math.multiplyExact(ttlMinutes, 60);
	}

	public String issueToken(UUID userId) {
		long issuedAt = java.time.Instant.now().getEpochSecond();
		long expiresAt = Math.addExact(issuedAt, ttlSeconds);
		String payload = "{\"iss\":\"" + ISSUER + "\",\"aud\":\"" + AUDIENCE
				+ "\",\"sub\":\"" + userId + "\",\"iat\":" + issuedAt
				+ ",\"exp\":" + expiresAt + "}";
		String signingInput = ENCODER.encodeToString(HEADER.getBytes(StandardCharsets.UTF_8))
				+ "." + ENCODER.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
		return signingInput + "." + ENCODER.encodeToString(sign(signingInput));
	}

	public UUID verifyToken(String token) {
		if (token == null || token.length() > 4096) {
			throw new InvalidTokenException();
		}

		String[] parts = token.split("\\.", -1);
		if (parts.length != 3) {
			throw new InvalidTokenException();
		}

		try {
			String header = new String(DECODER.decode(parts[0]), StandardCharsets.UTF_8);
			if (!HEADER.equals(header)) {
				throw new InvalidTokenException();
			}

			String signingInput = parts[0] + "." + parts[1];
			if (!MessageDigest.isEqual(sign(signingInput), DECODER.decode(parts[2]))) {
				throw new InvalidTokenException();
			}

			JsonElement parsedClaims = JsonParser.parseString(
					new String(DECODER.decode(parts[1]), StandardCharsets.UTF_8));
			if (!parsedClaims.isJsonObject()) {
				throw new InvalidTokenException();
			}
			JsonObject claims = parsedClaims.getAsJsonObject();
			if (!ISSUER.equals(stringClaim(claims, "iss"))
					|| !AUDIENCE.equals(stringClaim(claims, "aud"))) {
				throw new InvalidTokenException();
			}

			long issuedAt = numberClaim(claims, "iat");
			long expiresAt = numberClaim(claims, "exp");
			long now = java.time.Instant.now().getEpochSecond();
			if (issuedAt > now + 60 || expiresAt <= now || expiresAt <= issuedAt
					|| expiresAt - issuedAt > ttlSeconds + 60) {
				throw new InvalidTokenException();
			}
			return UUID.fromString(stringClaim(claims, "sub"));
		} catch (IllegalArgumentException | IllegalStateException | JsonParseException exception) {
			throw new InvalidTokenException();
		}
	}

	private byte[] sign(String input) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(secret, "HmacSHA256"));
			return mac.doFinal(input.getBytes(StandardCharsets.US_ASCII));
		} catch (GeneralSecurityException exception) {
			throw new IllegalStateException("Unable to sign access token", exception);
		}
	}

	private static String stringClaim(JsonObject claims, String name) {
		JsonElement value = claims.get(name);
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
			throw new InvalidTokenException();
		}
		return value.getAsString();
	}

	private static long numberClaim(JsonObject claims, String name) {
		JsonElement value = claims.get(name);
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
			throw new InvalidTokenException();
		}
		return value.getAsLong();
	}

	public static final class InvalidTokenException extends RuntimeException {
		public InvalidTokenException() {
			super("Invalid access token");
		}
	}
}
