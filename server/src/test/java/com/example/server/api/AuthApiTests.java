package com.example.server.api;

import com.example.server.entities.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthApiTests extends ApiTestSupport {

	@Test
	void register_validRequest_storesABcryptHashAndReturnsNoPassword() throws Exception {
		String email = "register-" + System.nanoTime() + "@example.com";

		mvc.perform(json(post("/api/auth/register"),
						"{\"name\":\"New User\",\"email\":\"" + email + "\",\"password\":\"plain-password\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.user.email").value(email))
				.andExpect(content().string(not(containsString("passwordHash"))));

		String hash = users.findByEmail(email).orElseThrow().getPasswordHash();
		assertNotEquals("plain-password", hash);
		assertTrue(hash.startsWith("$2"));
	}

	@Test
	void register_invalidFields_returns400NamingEachField() throws Exception {
		mvc.perform(json(post("/api/auth/register"), "{\"name\":\"\",\"email\":\"not-an-email\",\"password\":\"short\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[*].field", hasItems("name", "email", "password")));
	}

	@Test
	void register_existingEmail_returns409() throws Exception {
		mvc.perform(json(post("/api/auth/register"),
						"{\"name\":\"Copy\",\"email\":\"" + newUser().getEmail() + "\",\"password\":\"plain-password\"}"))
				.andExpect(status().isConflict());
	}

	@Test
	void login_wrongPassword_returns401() throws Exception {
		mvc.perform(json(post("/api/auth/login"), "{\"email\":\"" + newUser().getEmail() + "\",\"password\":\"wrong\"}"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("Invalid email or password"));
	}

	@Test
	void logout_endsTheSession() throws Exception {
		User user = newUser();
		String authorization = "Bearer " + jwtTokens.issueToken(user.getId());

		mvc.perform(get("/api/documents").header(HttpHeaders.AUTHORIZATION, authorization)).andExpect(status().isOk());
		mvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, authorization)).andExpect(status().isOk());
		mvc.perform(get("/api/documents").header(HttpHeaders.AUTHORIZATION, authorization))
				.andExpect(status().isUnauthorized());
	}
}
