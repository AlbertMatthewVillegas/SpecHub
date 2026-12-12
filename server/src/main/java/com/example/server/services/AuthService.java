package com.example.server.services;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import com.example.server.audit.AuditEvent;
import com.example.server.audit.AuditLog;
import com.example.server.auth.dto.AuthResponse;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.entities.RevokedAccessToken;
import com.example.server.entities.User;
import com.example.server.repositories.RevokedAccessTokenRepository;
import com.example.server.repositories.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
	private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
	private static final int MAX_PASSWORD_BYTES = 72;

	private final UserRepository users;
	private final RevokedAccessTokenRepository revokedTokens;
	private final PasswordEncoder passwordEncoder;
	private final JwtTokenService jwtTokenService;
	private final PasswordResetService passwordResetService;
	private final AuditLog auditLog;

	public AuthService(
			UserRepository users,
			RevokedAccessTokenRepository revokedTokens,
			PasswordEncoder passwordEncoder,
			JwtTokenService jwtTokenService,
			PasswordResetService passwordResetService,
			AuditLog auditLog) {
		this.users = users;
		this.revokedTokens = revokedTokens;
		this.passwordEncoder = passwordEncoder;
		this.jwtTokenService = jwtTokenService;
		this.passwordResetService = passwordResetService;
		this.auditLog = auditLog;
	}

	public AuthResponse login(String email, String password) {
		String normalizedEmail = normalizeEmail(email);
		User user = users.findByEmail(normalizedEmail)
				.orElseThrow(AuthService::invalidCredentials);
		if (!user.isActive() || user.getPasswordHash() == null
				|| password == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
			auditLog.recordNow(AuditEvent.of(user.getId(), AuditAction.SIGN_IN, null, "Password sign-in refused")
					.result(AuditEvent.FAILED));
			throw invalidCredentials();
		}

		user.setLastLoginAt(Instant.now());
		User savedUser = users.save(user);
		auditLog.record(AuditEvent.of(savedUser.getId(), AuditAction.SIGN_IN, null, "Signed in with a password"));
		return createAuthResponse(savedUser);
	}

	/**
	 * Creates a password account. If the email belongs to an account that has no password yet
	 * (created through Google), a set-password link is emailed to its owner and the result is empty:
	 * the caller has not proven they own the address, so the submitted password must not be stored.
	 */
	public Optional<AuthResponse> register(String name, String email, String password) {
		String normalizedName = name == null ? "" : name.trim();
		String normalizedEmail = normalizeEmail(email);
		validateRegistration(normalizedName, normalizedEmail, password);
		User existingUser = users.findByEmail(normalizedEmail).orElse(null);
		if (existingUser != null) {
			if (existingUser.isActive() && existingUser.getPasswordHash() == null) {
				passwordResetService.requireMailServer();
				passwordResetService.requestReset(normalizedEmail);
				return Optional.empty();
			}
			throw new ResponseStatusException(HttpStatus.CONFLICT, "An account already exists for this email");
		}

		Instant now = Instant.now();
		User user = new User();
		user.setId(UUID.randomUUID());
		user.setEmail(normalizedEmail);
		user.setPasswordHash(passwordEncoder.encode(password));
		user.setDisplayName(normalizedName);
		user.setActive(true);
		user.setCreatedAt(now);
		user.setLastLoginAt(now);

		try {
			User savedUser = users.save(user);
			auditLog.record(AuditEvent.of(savedUser.getId(), AuditAction.SIGN_IN, null, "Created an account and signed in"));
			return Optional.of(createAuthResponse(savedUser));
		} catch (DataIntegrityViolationException exception) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"An account already exists for this email", exception);
		}
	}

	@Transactional
	public void changePassword(UUID userId, String currentPassword, String newPassword, String confirmation) {
		validatePassword(newPassword);
		if (!newPassword.equals(confirmation)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New passwords do not match");
		}

		User user = users.findByIdForUpdate(userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required"));
		// Accounts created through Google have no password yet, so there is nothing to verify.
		if (user.getPasswordHash() != null) {
			if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
			}
			if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"New password must be different from your current password");
			}
		}

		user.setPasswordHash(passwordEncoder.encode(newPassword));
		users.save(user);
	}

	@Transactional
	public void logout(String token) {
		RevokedAccessToken revokedToken = new RevokedAccessToken();
		revokedToken.setTokenHash(jwtTokenService.hashToken(token));
		revokedToken.setExpiresAt(jwtTokenService.getTokenExpiration(token));

		revokedTokens.deleteByExpiresAtBefore(Instant.now());
		revokedTokens.save(revokedToken);
	}

	private AuthResponse createAuthResponse(User user) {
		return new AuthResponse(
				jwtTokenService.issueToken(user.getId()),
				new AuthResponse.UserInfo(
						user.getId(), user.getEmail(), user.getDisplayName(), user.getPasswordHash() != null));
	}

	private static void validateRegistration(String name, String email, String password) {
		if (name.isBlank() || name.length() > 100) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name must be between 1 and 100 characters");
		}
		if (email.length() > 254 || !EMAIL_PATTERN.matcher(email).matches()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid email address is required");
		}
		if (password == null || password.length() < 8
				|| password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Password must be at least 8 characters and no more than 72 UTF-8 bytes");
		}
	}

	private static void validatePassword(String password) {
		if (password == null || password.length() < 8
				|| password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Password must be at least 8 characters and no more than 72 UTF-8 bytes");
		}
	}

	private static String normalizeEmail(String email) {
		return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
	}

	private static ResponseStatusException invalidCredentials() {
		return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
	}
}
