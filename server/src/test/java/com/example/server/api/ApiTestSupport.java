package com.example.server.api;

import java.time.Instant;
import java.util.UUID;

import com.example.server.PostgresTestConfiguration;
import com.example.server.entities.User;
import com.example.server.repositories.UserRepository;
import com.example.server.services.JwtTokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sends requests through the whole application: security filters, controllers, services and a real PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PostgresTestConfiguration.class)
abstract class ApiTestSupport {
	static final String PASSWORD = "correct-password";
	static final JsonMapper JSON = JsonMapper.builder().build();

	@Autowired
	MockMvc mvc;
	@Autowired
	UserRepository users;
	@Autowired
	JwtTokenService jwtTokens;
	@Autowired
	PasswordEncoder passwordEncoder;

	User newUser() {
		User user = new User();
		user.setId(UUID.randomUUID());
		user.setEmail(user.getId() + "@example.com");
		user.setDisplayName("Test User");
		user.setPasswordHash(passwordEncoder.encode(PASSWORD));
		user.setActive(true);
		user.setCreatedAt(Instant.now());
		return users.save(user);
	}

	MockHttpServletRequestBuilder as(User user, MockHttpServletRequestBuilder request) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtTokens.issueToken(user.getId()));
	}

	static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
		return request.contentType(MediaType.APPLICATION_JSON).content(body);
	}

	JsonNode createDocument(User owner, String title) throws Exception {
		String response = mvc.perform(as(owner, json(post("/api/documents/create"), "{\"title\":\"" + title + "\"}")))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return JSON.readTree(response);
	}
}
