package com.example.server.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.example.server.collaboration.CollaborationConnection;
import com.example.server.collaboration.CollaborationHub;
import com.example.server.collaboration.CollaborationTicket;
import com.example.server.collaboration.dto.JoinSessionRequest;
import com.example.server.entities.Branch;
import com.example.server.entities.EntityEnums.Permission;
import com.example.server.entities.User;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.RevokedAccessTokenRepository;
import com.example.server.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.CloseStatus;

class CollaborationServiceTests {
	private final BranchRepository branches = mock(BranchRepository.class);
	private final UserRepository users = mock(UserRepository.class);
	private final RevokedAccessTokenRepository revokedTokens = mock(RevokedAccessTokenRepository.class);
	private final AccessService accessService = mock(AccessService.class);
	private final JwtTokenService jwt = mock(JwtTokenService.class);
	private final CollaborationHub hub = mock(CollaborationHub.class);
	private final CollaborationService service =
			new CollaborationService(branches, users, revokedTokens, accessService, jwt, hub);

	private final UUID userId = UUID.randomUUID();
	private final UUID documentId = UUID.randomUUID();
	private final UUID branchId = UUID.randomUUID();
	private final Branch branch = new Branch();

	@BeforeEach
	void setUp() {
		branch.setId(branchId);
		branch.setDocumentId(documentId);
		User user = new User();
		user.setId(userId);
		user.setEmail("editor@example.com");
		user.setActive(true);
		when(users.findById(userId)).thenReturn(Optional.of(user));
		when(branches.findById(branchId)).thenReturn(Optional.of(branch));
		when(jwt.hashToken("token")).thenReturn("hash");
		when(jwt.getTokenExpiration("token")).thenReturn(Instant.now().plusSeconds(600));
	}

	private JoinSessionRequest request() {
		return new JoinSessionRequest(documentId, branchId, 7L, UUID.randomUUID(), null);
	}

	private CollaborationTicket join() {
		return service.redeemTicket(service.joinCoEditingSession(userId, "token", request()).ticket()).orElseThrow();
	}

	private void refuseEditing() {
		doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
				.when(accessService).requireDocumentPermission(userId, documentId, Permission.EDIT);
	}

	@Test
	void aTicketWorksOnce() {
		String ticket = service.joinCoEditingSession(userId, "token", request()).ticket();
		assertEquals("editor@example.com", service.redeemTicket(ticket).orElseThrow().userName());
		assertTrue(service.redeemTicket(ticket).isEmpty());
		assertTrue(service.redeemTicket(null).isEmpty());
	}

	@Test
	void joiningNeedsEditPermission() {
		refuseEditing();
		ResponseStatusException refused = assertThrows(ResponseStatusException.class,
				() -> service.joinCoEditingSession(userId, "token", request()));
		assertEquals(HttpStatus.FORBIDDEN, refused.getStatusCode());
	}

	@Test
	void theBranchMustBelongToTheDocument() {
		branch.setDocumentId(UUID.randomUUID());
		ResponseStatusException refused = assertThrows(ResponseStatusException.class,
				() -> service.joinCoEditingSession(userId, "token", request()));
		assertEquals(HttpStatus.NOT_FOUND, refused.getStatusCode());
	}

	private CollaborationConnection connect() {
		CollaborationTicket ticket = join();
		CollaborationConnection connection = mock(CollaborationConnection.class);
		when(connection.ticket()).thenReturn(ticket);
		when(hub.connections()).thenReturn(List.of(connection));
		return connection;
	}

	@Test
	void editorsWhoMayStillEditStayConnected() {
		CollaborationConnection connection = connect();
		service.checkConnections();
		verify(hub).ping(connection);
		verify(hub, never()).disconnect(any(), any());
	}

	@Test
	void losingEditPermissionDisconnects() {
		CollaborationConnection connection = connect();
		refuseEditing();
		service.checkConnections();
		verify(hub).disconnect(eq(connection), eq(CloseStatus.POLICY_VIOLATION));
	}

	@Test
	void signingOutDisconnects() {
		CollaborationConnection connection = connect();
		when(revokedTokens.existsById("hash")).thenReturn(true);
		service.checkConnections();
		verify(hub).disconnect(eq(connection), eq(CloseStatus.POLICY_VIOLATION));
	}

	@Test
	void deletingTheBranchDisconnects() {
		CollaborationConnection connection = connect();
		branch.setDeleted(true);
		service.checkConnections();
		verify(hub).disconnect(eq(connection), eq(CloseStatus.POLICY_VIOLATION));
	}
}
