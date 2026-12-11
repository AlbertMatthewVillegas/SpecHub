package com.example.server.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.UUID;

import com.example.server.repositories.RevokedAccessTokenRepository;
import com.example.server.repositories.UserRepository;
import com.example.server.services.JwtTokenService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTests {
	@Mock
	private JwtTokenService jwtTokenService;
	@Mock
	private RevokedAccessTokenRepository revokedTokens;
	@Mock
	private UserRepository users;

	@InjectMocks
	private JwtAuthenticationFilter filter;

	@Test
	void revokedTokenIsRejectedBeforeLoadingTheUser() throws ServletException, IOException {
		String token = "valid-access-token";
		UUID userId = UUID.randomUUID();
		when(jwtTokenService.verifyToken(token)).thenReturn(userId);
		when(jwtTokenService.hashToken(token)).thenReturn("hashed-token");
		when(revokedTokens.existsById("hashed-token")).thenReturn(true);

		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
		MockHttpServletResponse response = new MockHttpServletResponse();
		MockFilterChain chain = new MockFilterChain();

		filter.doFilterInternal(request, response, chain);

		assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
		verify(users, never()).findById(userId);
	}
}
