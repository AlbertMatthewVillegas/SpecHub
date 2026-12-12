package com.example.server.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

import com.example.server.entities.PasswordResetToken;
import com.example.server.entities.User;
import com.example.server.repositories.PasswordResetTokenRepository;
import com.example.server.repositories.UserRepository;
import jakarta.mail.MessagingException;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class PasswordResetService {
	private static final Logger LOGGER = LoggerFactory.getLogger(PasswordResetService.class);
	private static final SecureRandom SECURE_RANDOM = new SecureRandom();
	private static final Base64.Encoder TOKEN_ENCODER = Base64.getUrlEncoder().withoutPadding();
	private static final int PASSWORD_RESET_TOKEN_BYTES = 32;
	private static final int MAX_PASSWORD_BYTES = 72;
	private static final long TOKEN_LIFETIME_MINUTES = 30;
	private static final long REQUEST_COOLDOWN_MINUTES = 1;
	private static final long MAIL_CHECK_LIFETIME_SECONDS = 60;

	private final UserRepository users;
	private final PasswordResetTokenRepository tokens;
	private final PasswordEncoder passwordEncoder;
	private final JavaMailSender mailSender;
	private final String clientOrigin;
	private final String mailFrom;
	private volatile Instant mailServerCheckedAt = Instant.EPOCH;

	public PasswordResetService(
			UserRepository users,
			PasswordResetTokenRepository tokens,
			PasswordEncoder passwordEncoder,
			JavaMailSender mailSender,
			@Value("${app.client-origin:http://localhost:5173}") String clientOrigin,
			@Value("${MAIL_FROM:no-reply@localhost}") String mailFrom) {
		this.users = users;
		this.tokens = tokens;
		this.passwordEncoder = passwordEncoder;
		this.mailSender = mailSender;
		this.clientOrigin = clientOrigin.replaceAll("/+$", "");
		this.mailFrom = mailFrom;
	}

	/**
	 * Refuses with 503 when the mail server is not set up, is down or rejects the sign-in, so the user is told instead of
	 * waiting for an email that never comes. Call it before {@link #requestReset}, and whether or not the account exists:
	 * a failure seen only for existing accounts would reveal them. Not transactional, so that no database connection is
	 * held while the mail server is slow.
	 */
	public void requireMailServer() {
		if (!(mailSender instanceof JavaMailSenderImpl sender)
				|| mailServerCheckedAt.isAfter(Instant.now().minusSeconds(MAIL_CHECK_LIFETIME_SECONDS))) {
			return;
		}
		if (sender.getHost() == null || sender.getHost().isBlank()) {
			LOGGER.error("A password email was requested, but MAIL_HOST is not set");
			throw mailUnavailable(null);
		}
		try {
			sender.testConnection();
			mailServerCheckedAt = Instant.now();
		} catch (MessagingException exception) {
			LOGGER.error("The mail server {} is unavailable", sender.getHost(), exception);
			throw mailUnavailable(exception);
		}
	}

	private static ResponseStatusException mailUnavailable(Exception cause) {
		return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
				"We cannot send email right now, so no link was sent. Please try again later", cause);
	}

	@Transactional
	public void requestReset(String email) {
		String normalizedEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
		if (normalizedEmail.isBlank() || normalizedEmail.length() > 254) {
			return;
		}

		users.findByEmailForUpdate(normalizedEmail)
				.filter(User::isActive)
				.ifPresent(user -> sendResetEmailIfAllowed(user));
	}

	@Transactional
	public void resetPassword(String token, String newPassword) {
		validatePassword(newPassword);
		if (token == null || token.isBlank()) {
			throw invalidResetToken();
		}

		PasswordResetToken resetToken = tokens.findByTokenHashForUpdate(hashToken(token))
				.filter(value -> value.getExpiresAt().isAfter(Instant.now()))
				.orElseThrow(PasswordResetService::invalidResetToken);

		User user = resetToken.getUser();
		user.setPasswordHash(passwordEncoder.encode(newPassword));
		users.save(user);
		tokens.deleteByUser_Id(user.getId());
	}

	private void sendResetEmailIfAllowed(User user) {
		Instant now = Instant.now();
		boolean recentlyRequested = tokens.findFirstByUser_IdOrderByCreatedAtDesc(user.getId())
				.map(previous -> previous.getCreatedAt().isAfter(now.minus(REQUEST_COOLDOWN_MINUTES, ChronoUnit.MINUTES)))
				.orElse(false);
		if (recentlyRequested) {
			return;
		}

		tokens.deleteByUser_Id(user.getId());
		String rawToken = generateToken();
		PasswordResetToken resetToken = new PasswordResetToken();
		resetToken.setId(UUID.randomUUID());
		resetToken.setTokenHash(hashToken(rawToken));
		resetToken.setUser(user);
		resetToken.setCreatedAt(now);
		resetToken.setExpiresAt(now.plus(TOKEN_LIFETIME_MINUTES, ChronoUnit.MINUTES));
		tokens.save(resetToken);

		String action = user.getPasswordHash() == null ? "set" : "reset";
		SimpleMailMessage message = new SimpleMailMessage();
		message.setFrom(mailFrom);
		message.setTo(user.getEmail());
		message.setSubject((user.getPasswordHash() == null ? "Set" : "Reset") + " your Spechub password");
		message.setText("We received a request to " + action + " your Spechub password.\n\n"
				+ "Use this link within 30 minutes to choose a new password:\n"
				+ clientOrigin + "/reset-password?token=" + rawToken
				+ "\n\nIf you did not request this, you can ignore this email.");
		try {
			mailSender.send(message);
		} catch (MailException exception) {
			// Not reported to the caller, who would learn that the account exists. The next request checks the server again.
			tokens.delete(resetToken);
			mailServerCheckedAt = Instant.EPOCH;
			LOGGER.error("Unable to send password reset email", exception);
		}
	}

	private static String generateToken() {
		byte[] bytes = new byte[PASSWORD_RESET_TOKEN_BYTES];
		SECURE_RANDOM.nextBytes(bytes);
		return TOKEN_ENCODER.encodeToString(bytes);
	}

	private static String hashToken(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256")
					.digest(token.getBytes(StandardCharsets.UTF_8));
			return java.util.HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is not available", exception);
		}
	}

	private static void validatePassword(String password) {
		if (password == null || password.length() < 8
				|| password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Password must be at least 8 characters and no more than 72 UTF-8 bytes");
		}
	}

	private static ResponseStatusException invalidResetToken() {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired reset link");
	}

	public record Request(
			@NotBlank(message = "Email is required")
			@Email(message = "A valid email address is required")
			@Size(max = 254, message = "Email must be no more than 254 characters") String email) {
	}

	public record Confirmation(
			@NotBlank(message = "Reset token is required") String token,
			@NotNull(message = "New password is required")
			@Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters") String newPassword) {
	}
}
