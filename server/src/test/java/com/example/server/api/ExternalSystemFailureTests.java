package com.example.server.api;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import com.example.server.entities.User;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Google accepts connections but never answers, and the mail server is down. */
class ExternalSystemFailureTests extends ApiTestSupport {
	private static final ServerSocket SILENT_SERVER = silentServer();

	@DynamicPropertySource
	static void useSilentGoogle(DynamicPropertyRegistry registry) {
		registry.add("app.google-certs-url", () -> "http://localhost:" + SILENT_SERVER.getLocalPort() + "/certs");
		registry.add("app.google-read-timeout-ms", () -> 300);
	}

	@AfterAll
	static void closeServer() throws IOException {
		SILENT_SERVER.close();
	}

	@Test
	void googleSignIn_googleTimesOut_returns503WithAnAlternative() {
		assertTimeout(Duration.ofSeconds(5), () -> mvc.perform(json(post("/api/auth/google"),
						"{\"credential\":\"" + credential() + "\"}"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.message", containsString("log in with your email and password")))
				.andExpect(content().string(not(containsString("SocketTimeoutException")))));
	}

	@Test
	void googleSignIn_notACredential_returns401() throws Exception {
		mvc.perform(json(post("/api/auth/google"), "{\"credential\":\"rubbish\"}"))
				.andExpect(status().isUnauthorized());
	}

	/** The answer is the same for both, so it does not reveal who has an account. */
	@Test
	void passwordReset_mailServerDown_returns503WhetherOrNotTheAccountExists() throws Exception {
		for (String email : new String[] {newUser().getEmail(), "nobody@example.com"}) {
			mvc.perform(json(post("/api/auth/password-reset/request"), "{\"email\":\"" + email + "\"}"))
					.andExpect(status().isServiceUnavailable())
					.andExpect(jsonPath("$.message", containsString("cannot send email right now")));
		}
	}

	@Test
	void otherFeatures_keepWorkingWhileExternalSystemsAreDown() throws Exception {
		User user = newUser();
		mvc.perform(json(post("/api/auth/login"),
						"{\"email\":\"" + user.getEmail() + "\",\"password\":\"" + PASSWORD + "\"}"))
				.andExpect(status().isOk());
		createDocument(user, "Offline plan");
		mvc.perform(as(user, get("/api/documents"))).andExpect(jsonPath("$.totalItems").value(1));
	}

	private static ServerSocket silentServer() {
		try {
			return new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
		} catch (IOException exception) {
			throw new IllegalStateException(exception);
		}
	}

	/** Well formed and addressed to this application, so only Google's keys can tell that the signature is wrong. */
	private static String credential() {
		long now = Instant.now().getEpochSecond();
		return encode("{\"alg\":\"RS256\",\"kid\":\"key\",\"typ\":\"JWT\"}") + "."
				+ encode("{\"iss\":\"https://accounts.google.com\",\"aud\":\"test-client.apps.googleusercontent.com\","
						+ "\"sub\":\"1\",\"iat\":" + now + ",\"exp\":" + (now + 600) + "}")
				+ "." + encode("signature");
	}

	private static String encode(String value) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(UTF_8));
	}
}
