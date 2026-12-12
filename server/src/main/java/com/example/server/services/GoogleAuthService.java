package com.example.server.services;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.example.server.audit.AuditEvent;
import com.example.server.audit.AuditLog;
import com.example.server.auth.dto.AuthResponse;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.entities.User;
import com.example.server.repositories.UserRepository;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GoogleAuthService {
	private final UserRepository users;
	private final JwtTokenService jwtTokenService;
	private final AuditLog auditLog;
	private final GoogleIdTokenVerifier verifier;

	public GoogleAuthService(
			UserRepository users,
			JwtTokenService jwtTokenService,
			AuditLog auditLog,
			@Value("${GOOGLE_CLIENT_ID:}") String googleClientId) {
		this.users = users;
		this.jwtTokenService = jwtTokenService;
		this.auditLog = auditLog;
		this.verifier = googleClientId.isBlank()
				? null
				: new GoogleIdTokenVerifier.Builder(
						new NetHttpTransport(), GsonFactory.getDefaultInstance())
						.setAudience(List.of(googleClientId))
						.build();
	}

	public AuthResponse authenticate(String credential) {
		if (verifier == null) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
					"Google sign-in is not configured");
		}
		if (credential == null || credential.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Google credential is required");
		}

		GoogleIdToken.Payload payload;
		try {
			GoogleIdToken idToken = verifier.verify(credential);
			if (idToken == null) {
				throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Google credential");
			}
			payload = idToken.getPayload();
		} catch (GeneralSecurityException exception) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Google credential", exception);
		} catch (IOException exception) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
					"Unable to verify Google credential", exception);
		}

		String email = payload.getEmail();
		Object emailVerified = payload.get("email_verified");
		if (email == null || !Boolean.TRUE.equals(emailVerified)
				|| !email.toLowerCase(Locale.ROOT).endsWith("@gmail.com")) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only verified Gmail accounts are allowed");
		}

		email = email.toLowerCase(Locale.ROOT);

		String subject = payload.getSubject();
		if (subject == null || subject.isBlank()) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Google credential");
		}

		User user = users.findByGoogleSubjectId(subject).orElse(null);
		if (user == null) {
			user = users.findByEmail(email).orElse(null);
			if (user != null && user.getGoogleSubjectId() != null
					&& !user.getGoogleSubjectId().equals(subject)) {
				throw new ResponseStatusException(HttpStatus.CONFLICT,
						"An account already exists for this email");
			}
		}

		Instant now = Instant.now();
		if (user == null) {
			user = new User();
			user.setId(UUID.randomUUID());
			user.setCreatedAt(now);
			user.setActive(true);
		} else if (!user.isActive()) {
			auditLog.recordNow(AuditEvent.of(user.getId(), AuditAction.SIGN_IN, null, "Google sign-in refused")
					.result(AuditEvent.DENIED));
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account is inactive");
		}

		user.setGoogleSubjectId(subject);
		user.setEmail(email);
		user.setDisplayName(stringClaim(payload, "name"));
		user.setAvatarUrl(stringClaim(payload, "picture"));
		user.setLastLoginAt(now);
		User savedUser = users.save(user);
		auditLog.record(AuditEvent.of(savedUser.getId(), AuditAction.SIGN_IN, null, "Signed in with Google"));

		return new AuthResponse(
				jwtTokenService.issueToken(savedUser.getId()),
				new AuthResponse.UserInfo(
						savedUser.getId(), savedUser.getEmail(), savedUser.getDisplayName(),
						savedUser.getPasswordHash() != null));
	}

	private static String stringClaim(GoogleIdToken.Payload payload, String name) {
		Object value = payload.get(name);
		return value instanceof String stringValue ? stringValue : null;
	}
}
