package com.example.server.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.example.server.entities.PasswordResetToken;
import com.example.server.entities.User;
import com.example.server.repositories.PasswordResetTokenRepository;
import com.example.server.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTests {
	@Mock
	private UserRepository users;
	@Mock
	private PasswordResetTokenRepository tokens;
	@Mock
	private PasswordEncoder passwordEncoder;
	@Mock
	private JavaMailSender mailSender;

	private PasswordResetService service;

	@BeforeEach
	void setUp() {
		service = new PasswordResetService(
				users, tokens, passwordEncoder, mailSender,
				"http://localhost:5173/", "no-reply@example.com");
	}

	@Test
	void requestResetEmailsRawTokenButOnlyStoresItsHash() {
		User user = activeUser();
		when(users.findByEmailForUpdate(user.getEmail())).thenReturn(Optional.of(user));
		when(tokens.findFirstByUser_IdOrderByCreatedAtDesc(user.getId())).thenReturn(Optional.empty());

		service.requestReset("  PERSON@example.com ");

		ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
		verify(tokens).save(tokenCaptor.capture());
		ArgumentCaptor<SimpleMailMessage> messageCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mailSender).send(messageCaptor.capture());

		String body = messageCaptor.getValue().getText();
		Matcher matcher = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(body);
		assertTrue(matcher.find());
		String rawToken = matcher.group(1);
		assertEquals(64, tokenCaptor.getValue().getTokenHash().length());
		assertNotEquals(rawToken, tokenCaptor.getValue().getTokenHash());
		assertTrue(body.contains("http://localhost:5173/reset-password?token="));
		assertTrue(tokenCaptor.getValue().getExpiresAt().isAfter(Instant.now()));
	}

	@Test
	void resetPasswordConsumesTokenAndPreventsReuse() {
		User user = activeUser();
		PasswordResetToken resetToken = new PasswordResetToken();
		resetToken.setUser(user);
		resetToken.setExpiresAt(Instant.now().plusSeconds(60));
		AtomicBoolean firstLookup = new AtomicBoolean(true);
		when(tokens.findByTokenHashForUpdate(anyString()))
				.thenAnswer(invocation -> firstLookup.getAndSet(false)
						? Optional.of(resetToken)
						: Optional.empty());
		when(passwordEncoder.encode("new-password")).thenReturn("bcrypt-hash");

		service.resetPassword("single-use-token", "new-password");

		assertEquals("bcrypt-hash", user.getPasswordHash());
		verify(users).save(user);
		verify(tokens).deleteByUser_Id(user.getId());
		assertThrows(ResponseStatusException.class,
				() -> service.resetPassword("single-use-token", "new-password"));
		verify(passwordEncoder).encode("new-password");
	}

	@Test
	void expiredTokenCannotChangePassword() {
		PasswordResetToken resetToken = new PasswordResetToken();
		resetToken.setExpiresAt(Instant.now().minusSeconds(1));
		when(tokens.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(resetToken));

		assertThrows(ResponseStatusException.class,
				() -> service.resetPassword("expired-token", "new-password"));

		verify(passwordEncoder, never()).encode(anyString());
		verify(users, never()).save(any(User.class));
	}

	private static User activeUser() {
		User user = new User();
		user.setId(UUID.randomUUID());
		user.setEmail("person@example.com");
		user.setActive(true);
		return user;
	}
}
