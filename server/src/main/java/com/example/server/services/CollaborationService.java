package com.example.server.services;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import com.example.server.collaboration.CollaborationConnection;
import com.example.server.collaboration.CollaborationHub;
import com.example.server.collaboration.CollaborationTicket;
import com.example.server.collaboration.dto.CollaboratorResponse;
import com.example.server.collaboration.dto.JoinSessionRequest;
import com.example.server.collaboration.dto.JoinSessionResponse;
import com.example.server.entities.Branch;
import com.example.server.entities.EntityEnums.Permission;
import com.example.server.entities.User;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.RevokedAccessTokenRepository;
import com.example.server.repositories.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.CloseStatus;

/** FR-1.2 (Must): Decides who may co-edit a branch. The sessions themselves are run by {@link CollaborationHub}. */
@Service
public class CollaborationService {
	private static final Logger LOGGER = LoggerFactory.getLogger(CollaborationService.class);
	static final Duration TICKET_LIFETIME = Duration.ofSeconds(30);
	private static final long MAX_CLIENT_ID = 0xFFFF_FFFFL;

	private final BranchRepository branches;
	private final UserRepository users;
	private final RevokedAccessTokenRepository revokedTokens;
	private final AccessService accessService;
	private final JwtTokenService jwtTokenService;
	private final CollaborationHub hub;
	private final ConcurrentMap<String, CollaborationTicket> tickets = new ConcurrentHashMap<>();

	public CollaborationService(
			BranchRepository branches,
			UserRepository users,
			RevokedAccessTokenRepository revokedTokens,
			AccessService accessService,
			JwtTokenService jwtTokenService,
			CollaborationHub hub) {
		this.branches = branches;
		this.users = users;
		this.revokedTokens = revokedTokens;
		this.accessService = accessService;
		this.jwtTokenService = jwtTokenService;
		this.hub = hub;
	}

	/**
	 * FR-1.2 (Must): Join a real-time co-editing session. Needs EDIT. Returns a single-use ticket for the WebSocket,
	 * which browsers cannot send an access token to.
	 */
	public JoinSessionResponse joinCoEditingSession(UUID actorId, String accessToken, JoinSessionRequest request) {
		requireAuthenticated(actorId);
		if (request == null || request.documentId() == null || request.branchId() == null) {
			throw badRequest("Document ID and branch ID are required");
		}
		if (request.clientId() == null || request.clientId() <= 0 || request.clientId() > MAX_CLIENT_ID) {
			throw badRequest("A valid client ID is required");
		}
		accessService.requireDocumentPermission(actorId, request.documentId(), Permission.EDIT);
		requireActiveBranch(request.documentId(), request.branchId());
		User user = users.findById(actorId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required"));

		String ticketId = UUID.randomUUID().toString();
		Instant expiresAt = Instant.now().plus(TICKET_LIFETIME);
		tickets.put(ticketId, new CollaborationTicket(
				actorId,
				user.getDisplayName() == null || user.getDisplayName().isBlank() ? user.getEmail() : user.getDisplayName(),
				request.documentId(),
				request.branchId(),
				request.clientId(),
				request.baseCommitId(),
				request.sessionId(),
				jwtTokenService.hashToken(accessToken),
				jwtTokenService.getTokenExpiration(accessToken),
				expiresAt));
		return new JoinSessionResponse(ticketId, expiresAt);
	}

	/** Takes a ticket, which then cannot be used again. Empty when it is unknown, used or expired. */
	public Optional<CollaborationTicket> redeemTicket(String ticketId) {
		return Optional.ofNullable(ticketId)
				.map(tickets::remove)
				.filter(ticket -> ticket.ticketExpiresAt().isAfter(Instant.now()));
	}

	/** FR-1.2 (Must): Get collaborator presence: the editors open on a branch now. Needs VIEW. */
	public List<CollaboratorResponse> getPresence(UUID actorId, UUID documentId, UUID branchId) {
		requireAuthenticated(actorId);
		accessService.requireDocumentPermission(actorId, documentId, Permission.VIEW);
		requireActiveBranch(documentId, branchId);
		return hub.presence(branchId);
	}

	/**
	 * Disconnects editors who have signed out, whose access has ended or who have stopped answering. A connection
	 * outlives the request that opened it, so what was checked then has to be checked again.
	 */
	@Scheduled(fixedDelay = 15_000)
	public void checkConnections() {
		Instant now = Instant.now();
		tickets.values().removeIf(ticket -> !ticket.ticketExpiresAt().isAfter(now));
		for (CollaborationConnection connection : hub.connections()) {
			try {
				if (mayStay(connection.ticket(), now)) {
					hub.ping(connection);
				} else {
					hub.disconnect(connection, CloseStatus.POLICY_VIOLATION);
				}
			} catch (RuntimeException exception) {
				LOGGER.warn("Unable to check a co-editing connection; it is checked again shortly", exception);
			}
		}
	}

	private boolean mayStay(CollaborationTicket ticket, Instant now) {
		if (!ticket.tokenExpiresAt().isAfter(now)
				|| revokedTokens.existsById(ticket.tokenHash())
				|| !users.findById(ticket.userId()).map(User::isActive).orElse(false)) {
			return false;
		}
		try {
			accessService.requireDocumentPermission(ticket.userId(), ticket.documentId(), Permission.EDIT);
			requireActiveBranch(ticket.documentId(), ticket.branchId());
			return true;
		} catch (ResponseStatusException refused) {
			return false;
		}
	}

	private Branch requireActiveBranch(UUID documentId, UUID branchId) {
		return branches.findById(branchId)
				.filter(branch -> !branch.isDeleted() && documentId.equals(branch.getDocumentId()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active branch not found"));
	}

	private static void requireAuthenticated(UUID actorId) {
		if (actorId == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
		}
	}

	private static ResponseStatusException badRequest(String message) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
	}
}
