package com.example.server.api;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import com.example.server.entities.DocumentRoleAssignment;
import com.example.server.entities.EntityEnums.Role;
import com.example.server.entities.User;
import com.example.server.repositories.ComplianceCheckRunRepository;
import com.example.server.repositories.DocumentRoleAssignmentRepository;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** AI features, with a stand-in for Gemini that keeps what it was sent. */
class AiApiTests extends ApiTestSupport {
	private static final String EDIT = "{\"text\":\" The pump must of been off. \",\"instruction\":\"Fix the grammar\"}";
	private static final String CHECK = """
			{"focus":"Vague duties","blocks":[
			  {"type":"HEADING","text":"Scope","clauseNumber":null},
			  {"type":"PARAGRAPH","text":"","clauseNumber":null},
			  {"type":"PARAGRAPH","text":"Staff should check it regularly.","clauseNumber":null}]}""";

	private static volatile int geminiStatus;
	/** How many requests to refuse as overloaded before answering. */
	private static volatile int overloads;
	private static volatile String geminiAnswer;
	private static volatile String sentBody;
	private static volatile String sentKey;
	private static final HttpServer GEMINI = startGemini();

	@Autowired
	private DocumentRoleAssignmentRepository roleAssignments;
	@Autowired
	private JdbcTemplate jdbc;
	@Autowired
	private ComplianceCheckRunRepository checkRuns;

	@DynamicPropertySource
	static void useStandIn(DynamicPropertyRegistry registry) {
		registry.add("app.gemini-base-url", () -> "http://localhost:" + GEMINI.getAddress().getPort());
	}

	@AfterAll
	static void stopGemini() {
		GEMINI.stop(0);
	}

	@BeforeEach
	void reset() {
		geminiStatus = 200;
		overloads = 0;
		geminiAnswer = "{}";
		sentBody = null;
		sentKey = null;
	}

	@Test
	void edit_returnsASuggestionAndSendsOnlyTheSelection() throws Exception {
		User owner = newUser();
		String id = createDocument(owner, "Confidential title").path("id").asString();
		geminiAnswer = "{\"text\":\"The pump must have been off.\"}";

		mvc.perform(as(owner, json(post("/api/documents/{id}/ai/edit", id), EDIT)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.text").value(" The pump must have been off. "));

		assertEquals("test-key", sentKey);
		assertTrue(sentBody.contains("must of been off"));
		assertFalse(sentBody.contains("Confidential title"));
		assertEquals(1, jdbc.queryForObject("""
				select count(*) from audit_entries
				where document_id = ? and action = 'EDIT' and cast(details as text) like '%charactersSent%'""",
				Integer.class, UUID.fromString(id)));
	}

	@Test
	void edit_withoutEditPermission_isRefusedAndSendsNothing() throws Exception {
		String id = createDocument(newUser(), "Plan").path("id").asString();
		mvc.perform(as(withRole(id, Role.COMPLIANCE_OFFICER), json(post("/api/documents/{id}/ai/edit", id), EDIT)))
				.andExpect(status().isForbidden());
		mvc.perform(as(newUser(), json(post("/api/documents/{id}/ai/edit", id), EDIT)))
				.andExpect(status().isForbidden());
		assertNull(sentBody);
	}

	@Test
	void edit_blankText_isRefused() throws Exception {
		User owner = newUser();
		String id = createDocument(owner, "Plan").path("id").asString();
		mvc.perform(as(owner, json(post("/api/documents/{id}/ai/edit", id), "{\"text\":\" \",\"instruction\":\"Fix\"}")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Select the text to edit"));
	}

	@Test
	void check_complianceOfficer_getsLocatedFindingsWithoutARecordedRun() throws Exception {
		User owner = newUser();
		String id = createDocument(owner, "Plan").path("id").asString();
		geminiAnswer = """
				{"findings":[
				  {"block":2,"quote":"regularly","explanation":"No interval is given.","suggestion":"Say how often."},
				  {"block":2,"quote":"not in the text","explanation":"Wrong quote.","suggestion":""},
				  {"block":99,"quote":"x","explanation":"Wrong block.","suggestion":""},
				  {"block":null,"explanation":"No responsibilities section.","suggestion":"Add one."}]}""";

		long runsBefore = checkRuns.count();
		mvc.perform(as(withRole(id, Role.COMPLIANCE_OFFICER), json(post("/api/documents/{id}/ai/compliance-check", id), CHECK)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.blockCount").value(3))
				.andExpect(jsonPath("$.findings", hasSize(4)))
				.andExpect(jsonPath("$.findings[0].blockIndex").value(2))
				.andExpect(jsonPath("$.findings[0].locationStart").value(22))
				.andExpect(jsonPath("$.findings[0].locationEnd").value(31))
				.andExpect(jsonPath("$.findings[1].blockIndex").value(2))
				.andExpect(jsonPath("$.findings[1].locationStart").value(nullValue()))
				.andExpect(jsonPath("$.findings[2].blockIndex").value(nullValue()))
				.andExpect(jsonPath("$.findings[3].blockIndex").value(nullValue()));
		assertTrue(sentBody.contains("Vague duties"));
		assertEquals(runsBefore, checkRuns.count());
	}

	@Test
	void check_author_isRefused() throws Exception {
		String id = createDocument(newUser(), "Plan").path("id").asString();
		mvc.perform(as(withRole(id, Role.AUTHOR), json(post("/api/documents/{id}/ai/compliance-check", id), CHECK)))
				.andExpect(status().isForbidden());
		assertNull(sentBody);
	}

	@Test
	void turnedOff_byAnAdministratorOnly_stopsBothFeatures() throws Exception {
		User owner = newUser();
		String id = createDocument(owner, "Plan").path("id").asString();
		mvc.perform(as(owner, get("/api/documents/{id}/ai", id)))
				.andExpect(jsonPath("$.configured").value(true))
				.andExpect(jsonPath("$.enabled").value(true));
		mvc.perform(as(withRole(id, Role.COMPLIANCE_OFFICER),
						json(put("/api/documents/{id}/ai/enabled", id), "{\"enabled\":false}")))
				.andExpect(status().isForbidden());

		mvc.perform(as(owner, json(put("/api/documents/{id}/ai/enabled", id), "{\"enabled\":false}")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.enabled").value(false));
		mvc.perform(as(owner, json(post("/api/documents/{id}/ai/edit", id), EDIT)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.message", containsString("turned AI features off")));
		mvc.perform(as(owner, json(post("/api/documents/{id}/ai/compliance-check", id), CHECK)))
				.andExpect(status().isForbidden());
		assertNull(sentBody);
	}

	@Test
	void geminiFailures_return503WithoutItsDetails() throws Exception {
		User owner = newUser();
		String id = createDocument(owner, "Plan").path("id").asString();
		for (int failure : new int[] {400, 429, 500}) {
			geminiStatus = failure;
			mvc.perform(as(owner, json(post("/api/documents/{id}/ai/edit", id), EDIT)))
					.andExpect(status().isServiceUnavailable())
					.andExpect(jsonPath("$.message", containsString(failure == 429 ? "usage limit" : "temporarily unavailable")))
					.andExpect(content().string(not(containsString("secret detail"))));
		}
		geminiStatus = 200;
		geminiAnswer = "{\"text\":\"cut of";
		mvc.perform(as(owner, json(post("/api/documents/{id}/ai/edit", id), EDIT)))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.message", containsString("could not answer")));
	}

	@Test
	void geminiOverloaded_isAskedOnceMore() throws Exception {
		User owner = newUser();
		String id = createDocument(owner, "Plan").path("id").asString();
		geminiAnswer = "{\"text\":\"Fixed\"}";
		overloads = 1;
		mvc.perform(as(owner, json(post("/api/documents/{id}/ai/edit", id), EDIT))).andExpect(status().isOk());
		overloads = 2;
		mvc.perform(as(owner, json(post("/api/documents/{id}/ai/edit", id), EDIT)))
				.andExpect(status().isServiceUnavailable());
	}

	private User withRole(String documentId, Role role) {
		User user = newUser();
		DocumentRoleAssignment assignment = new DocumentRoleAssignment();
		assignment.setId(UUID.randomUUID());
		assignment.setDocumentId(UUID.fromString(documentId));
		assignment.setUserId(user.getId());
		assignment.setRole(role);
		assignment.setGrantedAt(Instant.now());
		roleAssignments.save(assignment);
		return user;
	}

	private static HttpServer startGemini() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
			server.createContext("/models/test-model:generateContent", exchange -> {
				sentBody = new String(exchange.getRequestBody().readAllBytes(), UTF_8);
				sentKey = exchange.getRequestHeaders().getFirst("X-goog-api-key");
				int answerStatus = overloads > 0 ? 503 : geminiStatus;
				overloads--;
				JsonNode answer = JSON.valueToTree(answerStatus == 200
						? Map.of("candidates", new Object[] {Map.of("finishReason", "STOP",
								"content", Map.of("parts", new Object[] {Map.of("text", geminiAnswer)}))})
						: Map.of("error", Map.of("message", "secret detail")));
				byte[] body = JSON.writeValueAsBytes(answer);
				exchange.sendResponseHeaders(answerStatus, body.length);
				exchange.getResponseBody().write(body);
				exchange.close();
			});
			server.start();
			return server;
		} catch (IOException exception) {
			throw new IllegalStateException(exception);
		}
	}
}
