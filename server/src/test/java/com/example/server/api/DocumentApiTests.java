package com.example.server.api;

import java.time.Instant;
import java.util.UUID;

import com.example.server.entities.DocumentRoleAssignment;
import com.example.server.entities.EntityEnums.Role;
import com.example.server.entities.User;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.CommitRepository;
import com.example.server.repositories.DocumentRepository;
import com.example.server.repositories.DocumentRoleAssignmentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The core feature, creating, listing and editing documents, through HTTP. */
class DocumentApiTests extends ApiTestSupport {
	@Autowired
	private DocumentRepository documents;
	@Autowired
	private BranchRepository branches;
	@Autowired
	private CommitRepository commits;
	@Autowired
	private DocumentRoleAssignmentRepository roleAssignments;
	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void createDocument_validRequest_returns201AndSavesDocumentBranchAndCommit() throws Exception {
		User owner = newUser();

		mvc.perform(as(owner, json(post("/api/documents/create"),
						"{\"title\":\"  Safety plan  \",\"description\":\"First draft\"}")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.title").value("Safety plan"))
				.andExpect(jsonPath("$.ownerId").value(owner.getId().toString()));

		UUID documentId = jdbc.queryForObject("select id from documents where owner_id = ?", UUID.class, owner.getId());
		assertEquals(1, branches.findAllByDocumentId(documentId).size());
		assertEquals(1, commits.findAllByDocumentId(documentId).size());
	}

	@Test
	void createDocument_blankTitle_returns400WithTheFieldAndSavesNothing() throws Exception {
		User owner = newUser();

		mvc.perform(as(owner, json(post("/api/documents/create"), "{\"title\":\"   \"}")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.error").value("Bad Request"))
				.andExpect(jsonPath("$.message").value("Document title is required"))
				.andExpect(jsonPath("$.path").value("/api/documents/create"))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("title"));

		assertEquals(0, countDocuments(owner));
	}

	@Test
	void createDocument_titleTooLong_returns400() throws Exception {
		mvc.perform(as(newUser(), json(post("/api/documents/create"), "{\"title\":\"" + "a".repeat(121) + "\"}")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Document title must be no more than 120 characters"));
	}

	@Test
	void createDocument_malformedJson_returns400WithoutParserDetails() throws Exception {
		mvc.perform(as(newUser(), json(post("/api/documents/create"), "{\"title\":")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors", hasSize(0)))
				.andExpect(content().string(not(containsString("tools.jackson"))));
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"GET /api/documents",
			"POST /api/documents/create",
			"DELETE /api/documents/00000000-0000-0000-0000-000000000001",
			"GET /api/documents/00000000-0000-0000-0000-000000000001/content",
			"PUT /api/documents/00000000-0000-0000-0000-000000000001/blocks",
			"GET /api/version-control/branches",
			"GET /api/change-requests",
			"GET /api/compliance/managed-documents",
			"GET /api/merge-gates",
			"GET /api/access/documents/00000000-0000-0000-0000-000000000001/users",
			"GET /api/audit/documents/00000000-0000-0000-0000-000000000001",
			"GET /api/collaboration/presence",
			"POST /api/account/password"})
	void everyFeatureEndpoint_noToken_returns401(String endpoint) throws Exception {
		String[] parts = endpoint.split(" ");
		mvc.perform(request(HttpMethod.valueOf(parts[0]), parts[1]))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("Authentication required"));
	}

	@Test
	void getDocuments_invalidToken_returns401AsJson() throws Exception {
		mvc.perform(get("/api/documents").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-token"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.path").value("/api/documents"));
	}

	@Test
	void getDocumentContent_otherUsersDocument_returns403() throws Exception {
		JsonNode document = createDocument(newUser(), "Private plan");

		mvc.perform(as(newUser(), get("/api/documents/{id}/content", document.get("id").asString())))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.status").value(403))
				.andExpect(content().string(not(containsString("Private plan"))));
	}

	@Test
	void getDocuments_doesNotListOtherUsersDocuments() throws Exception {
		createDocument(newUser(), "Somebody else's plan");

		mvc.perform(as(newUser(), get("/api/documents")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalItems").value(0));
	}

	@Test
	void updateDocumentBlocks_reviewerRole_returns403() throws Exception {
		JsonNode document = createDocument(newUser(), "Reviewed plan");
		User reviewer = newUser();
		String id = document.get("id").asString();
		assignRole(UUID.fromString(id), reviewer, Role.REVIEWER);

		mvc.perform(as(reviewer, get("/api/documents/{id}/content", id))).andExpect(status().isOk());
		mvc.perform(as(reviewer, json(put("/api/documents/{id}/blocks", id), "{\"rationale\":\"Sneak in\",\"blocks\":[]}")))
				.andExpect(status().isForbidden());
	}

	@Test
	void getDocumentContent_unknownDocument_returns404() throws Exception {
		mvc.perform(as(newUser(), get("/api/documents/{id}/content", UUID.randomUUID())))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("Document not found"));
	}

	@Test
	void getDocumentContent_malformedId_returns400() throws Exception {
		mvc.perform(as(newUser(), get("/api/documents/not-an-id/content")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("The value of \"documentId\" is invalid"));
	}

	@Test
	void unknownPath_returns404AsJson() throws Exception {
		mvc.perform(as(newUser(), get("/api/nothing-here")))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));
	}

	@Test
	void updateDocumentBlocks_branchHasMovedOn_returns409() throws Exception {
		User owner = newUser();
		String id = createDocument(owner, "Shared plan").get("id").asString();
		String head = head(owner, id);
		String body = "{\"baseCommitId\":\"" + head + "\",\"rationale\":\"Add scope\","
				+ "\"blocks\":[{\"type\":\"PARAGRAPH\",\"text\":\"Scope\"}]}";

		mvc.perform(as(owner, json(put("/api/documents/{id}/blocks", id), body))).andExpect(status().isOk());
		mvc.perform(as(owner, json(put("/api/documents/{id}/blocks", id), body)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("The branch has changed since this content was loaded"));
	}

	/** The column used to hold 255 characters although 500 are allowed, so this ended in a 500. */
	@Test
	void updateDocumentBlocks_longestAllowedRationale_isSaved() throws Exception {
		User owner = newUser();
		String id = createDocument(owner, "Explained plan").get("id").asString();

		mvc.perform(as(owner, json(put("/api/documents/{id}/blocks", id),
						"{\"rationale\":\"" + "r".repeat(500) + "\",\"blocks\":[]}")))
				.andExpect(status().isOk());
	}

	@Test
	void getDocuments_returnsOnePageNewestFirst() throws Exception {
		User owner = newUser();
		for (String title : new String[] {"First", "Second", "Third"}) {
			createDocument(owner, title);
		}

		mvc.perform(as(owner, get("/api/documents?page=0&size=2")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items", hasSize(2)))
				.andExpect(jsonPath("$.items[0].title").value("Third"))
				.andExpect(jsonPath("$.totalItems").value(3))
				.andExpect(jsonPath("$.totalPages").value(2));
		mvc.perform(as(owner, get("/api/documents?page=1&size=2")))
				.andExpect(jsonPath("$.items", hasSize(1)))
				.andExpect(jsonPath("$.items[0].title").value("First"));
		mvc.perform(as(owner, get("/api/documents?size=1000"))).andExpect(status().isBadRequest());
	}

	@Test
	void cors_allowsOnlyTheClientOrigin() throws Exception {
		mvc.perform(options("/api/documents")
						.header(HttpHeaders.ORIGIN, "http://localhost:5173")
						.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
		mvc.perform(options("/api/documents")
						.header(HttpHeaders.ORIGIN, "https://evil.example")
						.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
				.andExpect(status().isForbidden())
				.andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
	}

	@Test
	void deleteDocument_owner_returns204AndDeletesWhatBelongsToItButNotItsAuditEntries() throws Exception {
		User owner = newUser();
		UUID id = UUID.fromString(createDocument(owner, "Short-lived plan").get("id").asString());
		UUID otherId = UUID.fromString(createDocument(owner, "Lasting plan").get("id").asString());
		mvc.perform(as(owner, json(put("/api/documents/{id}/blocks", id),
						"{\"rationale\":\"Add scope\",\"blocks\":[{\"type\":\"PARAGRAPH\",\"text\":\"Scope\"}]}")))
				.andExpect(status().isOk());
		mvc.perform(as(owner, json(post("/api/documents/{id}/comments", id), "{\"body\":\"Too short\"}")))
				.andExpect(status().isCreated());
		mvc.perform(as(owner, json(put("/api/documents/{id}/drafts", id), "{\"state\":\"{}\"}")))
				.andExpect(status().isOk());
		assignRole(id, newUser(), Role.EDITOR);

		mvc.perform(as(owner, delete("/api/documents/{id}", id))).andExpect(status().isNoContent());

		assertFalse(documents.existsById(id));
		for (String table : new String[] {
				"branches", "commits", "comments", "draft_snapshots", "document_role_assignments"}) {
			assertEquals(0, jdbc.queryForObject(
					"select count(*) from " + table + " where document_id = ?", Integer.class, id), table);
		}
		assertEquals(1, countDeletions(id, "SUCCESS"));
		assertTrue(documents.existsById(otherId));
		assertEquals(1, branches.findAllByDocumentId(otherId).size());
		mvc.perform(as(owner, get("/api/documents/{id}/content", id))).andExpect(status().isNotFound());
		mvc.perform(as(owner, delete("/api/documents/{id}", id))).andExpect(status().isNotFound());
	}

	@Test
	void deleteDocument_administratorWhoIsNotTheOwner_returns403AndIsRecorded() throws Exception {
		UUID id = UUID.fromString(createDocument(newUser(), "Protected plan").get("id").asString());
		User administrator = newUser();
		assignRole(id, administrator, Role.ADMINISTRATOR);

		mvc.perform(as(administrator, delete("/api/documents/{id}", id)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.message").value("Only the document's owner can delete it"));

		assertTrue(documents.existsById(id));
		assertEquals(1, countDeletions(id, "DENIED"));
	}

	@Test
	void deleteDocument_unrelatedUser_returns403() throws Exception {
		UUID id = UUID.fromString(createDocument(newUser(), "Private plan").get("id").asString());

		mvc.perform(as(newUser(), delete("/api/documents/{id}", id))).andExpect(status().isForbidden());

		assertTrue(documents.existsById(id));
	}

	private int countDeletions(UUID documentId, String result) {
		return jdbc.queryForObject(
				"select count(*) from audit_entries where document_id = ? and action = 'DOCUMENT_DELETE' and result = ?",
				Integer.class, documentId, result);
	}

	private void assignRole(UUID documentId, User user, Role role) {
		DocumentRoleAssignment assignment = new DocumentRoleAssignment();
		assignment.setId(UUID.randomUUID());
		assignment.setDocumentId(documentId);
		assignment.setUserId(user.getId());
		assignment.setRole(role);
		assignment.setGrantedAt(Instant.now());
		roleAssignments.save(assignment);
	}

	private int countDocuments(User owner) {
		return jdbc.queryForObject("select count(*) from documents where owner_id = ?", Integer.class, owner.getId());
	}

	private String head(User user, String documentId) throws Exception {
		return JSON.readTree(mvc.perform(as(user, get("/api/documents/{id}/content", documentId)))
				.andReturn().getResponse().getContentAsString()).get("headCommitId").asString();
	}
}
