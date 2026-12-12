package com.example.server.config;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import com.example.server.entities.User;
import com.example.server.errors.ApiErrorWriter;
import com.example.server.repositories.RevokedAccessTokenRepository;
import com.example.server.repositories.UserRepository;
import com.example.server.services.JwtTokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
	private static final String INVALID_TOKEN = "Your session is invalid or has expired. Please log in again.";

	private final JwtTokenService jwtTokenService;
	private final RevokedAccessTokenRepository revokedTokens;
	private final UserRepository users;

	public JwtAuthenticationFilter(
			JwtTokenService jwtTokenService,
			RevokedAccessTokenRepository revokedTokens,
			UserRepository users) {
		this.jwtTokenService = jwtTokenService;
		this.revokedTokens = revokedTokens;
		this.users = users;
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (authorization == null) {
			filterChain.doFilter(request, response);
			return;
		}

		if (!authorization.startsWith("Bearer ")) {
			ApiErrorWriter.write(request, response, HttpStatus.UNAUTHORIZED, INVALID_TOKEN);
			return;
		}

		try {
			String token = authorization.substring("Bearer ".length());
			UUID userId = jwtTokenService.verifyToken(token);
			if (revokedTokens.existsById(jwtTokenService.hashToken(token))) {
				throw new JwtTokenService.InvalidTokenException();
			}
			User user = users.findById(userId)
					.filter(User::isActive)
					.orElseThrow(JwtTokenService.InvalidTokenException::new);

			UsernamePasswordAuthenticationToken authentication =
					new UsernamePasswordAuthenticationToken(
							userId,
							null,
							List.of(new SimpleGrantedAuthority("ROLE_USER")));
			authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
			SecurityContext context = SecurityContextHolder.createEmptyContext();
			context.setAuthentication(authentication);
			SecurityContextHolder.setContext(context);
		} catch (JwtTokenService.InvalidTokenException exception) {
			SecurityContextHolder.clearContext();
			ApiErrorWriter.write(request, response, HttpStatus.UNAUTHORIZED, INVALID_TOKEN);
			return;
		}

		filterChain.doFilter(request, response);
	}
}
