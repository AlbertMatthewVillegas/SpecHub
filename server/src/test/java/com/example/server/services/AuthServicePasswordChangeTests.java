package com.example.server.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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

import com.example.server.audit.AuditLog;
import com.example.server.entities.RevokedAccessToken;
import com.example.server.entities.User;
import com.example.server.repositories.RevokedAccessTokenRepository;
import com.example.server.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AuthServicePasswordChangeTests {
	@Mock
	private AuditLog auditLog;
	@Mock
	private UserRepository users;
	@Mock
	private RevokedAccessTokenRepository revokedTokens;
	@Mock
	private PasswordEncoder passwordEncoder;
	@Mock
	private JwtTokenService jwtTokenService;
	@Mock
	private PasswordResetService passwordResetService;

	private AuthService authService;
	private User user;

	@BeforeEach
	void setUp() {
		authService = new AuthService(
				users, revokedTokens, passwordEncoder, jwtTokenService, passwordResetService, auditLog);
		user = new User();
		user.setId(UUID.randomUUID());
		user.setPasswordHash("old-hash");
	}

	@Test
	void changePasswordRequiresCurrentPasswordAndStoresEncodedNewPassword() {
		when(users.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));
		when(passwordEncoder.matches("current-password", "old-hash")).thenReturn(true);
		when(passwordEncoder.matches("new-password", "old-hash")).thenReturn(false);
		when(passwordEncoder.encode("new-password")).thenReturn("new-hash");

		authService.changePassword(user.getId(), "current-password", "new-password", "new-password");

		assertEquals("new-hash", user.getPasswordHash());
		verify(users).save(user);
	}

	@Test
	void incorrectCurrentPasswordDoesNotChangeStoredPassword() {
		when(users.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));
		when(passwordEncoder.matches("wrong-password", "old-hash")).thenReturn(false);

		assertThrows(ResponseStatusException.class, () -> authService.changePassword(
				user.getId(), "wrong-password", "new-password", "new-password"));

		assertEquals("old-hash", user.getPasswordHash());
		verify(users, never()).save(user);
		verify(passwordEncoder, never()).encode("new-password");
	}

	@Test
	void mismatchedConfirmationDoesNotChangeStoredPassword() {
		assertThrows(ResponseStatusException.class, () -> authService.changePassword(
				user.getId(), "current-password", "new-password", "different-password"));

		assertEquals("old-hash", user.getPasswordHash());
		verify(users, never()).save(user);
	}

	@Test
	void googleAccountCanSetItsFirstPasswordAndThenLogIn() {
		user.setPasswordHash(null);
		user.setEmail("person@gmail.com");
		user.setActive(true);
		when(users.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));
		when(users.findByEmail("person@gmail.com")).thenReturn(Optional.of(user));
		when(users.save(user)).thenReturn(user);
		when(passwordEncoder.encode("new-password")).thenReturn("new-hash");
		when(passwordEncoder.matches("new-password", "new-hash")).thenReturn(true);
		when(jwtTokenService.issueToken(user.getId())).thenReturn("token");

		authService.changePassword(user.getId(), null, "new-password", "new-password");

		assertEquals("new-hash", user.getPasswordHash());
		assertTrue(authService.login("Person@gmail.com", "new-password").user().hasPassword());
	}

	@Test
	void registeringGoogleAccountEmailsLinkWithoutStoringThePassword() {
		user.setPasswordHash(null);
		user.setActive(true);
		when(users.findByEmail("person@gmail.com")).thenReturn(Optional.of(user));

		assertTrue(authService.register("Person", "Person@gmail.com", "new-password").isEmpty());

		verify(passwordResetService).requestReset("person@gmail.com");
		assertNull(user.getPasswordHash());
		verify(users, never()).save(any(User.class));
	}

	@Test
	void registeringAccountThatHasPasswordIsRejected() {
		user.setActive(true);
		when(users.findByEmail("person@gmail.com")).thenReturn(Optional.of(user));

		assertThrows(ResponseStatusException.class,
				() -> authService.register("Person", "person@gmail.com", "new-password"));

		verify(passwordResetService, never()).requestReset(anyString());
	}

	@Test
	void logoutRevokesTheProvidedTokenUntilItExpires() {
		Instant expiresAt = Instant.now().plusSeconds(60);
		when(jwtTokenService.hashToken("access-token")).thenReturn("hashed-token");
		when(jwtTokenService.getTokenExpiration("access-token")).thenReturn(expiresAt);

		authService.logout("access-token");

		verify(revokedTokens).deleteByExpiresAtBefore(org.mockito.ArgumentMatchers.any(Instant.class));
		verify(revokedTokens).save(org.mockito.ArgumentMatchers.argThat((RevokedAccessToken token) ->
				token.getTokenHash().equals("hashed-token") && token.getExpiresAt().equals(expiresAt)));
	}
}
