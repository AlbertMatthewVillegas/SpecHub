package com.example.server.collaboration;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import com.example.server.collaboration.dto.CollaboratorResponse;
import com.example.server.entities.Branch;
import com.example.server.repositories.BranchRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;
import tools.jackson.databind.json.JsonMapper;

/**
 * FR-1.2 (Must): The open co-editing sessions, one per branch, kept in this server's memory. A session starts when
 * an editor opens the branch and ends when the last one leaves; what was not saved as a version stays in the
 * editors' drafts (FR-1.4).
 *
 * <p>Binary frames start with a type byte, followed by a payload the server does not interpret. Text frames are
 * JSON control messages.
 */
@Component
public class CollaborationHub {
	/** A change to the content. Kept for editors who join later, and passed on to the others. */
	static final byte FRAME_UPDATE = 0;
	/** A cursor or selection. Passed on, not kept. */
	static final byte FRAME_AWARENESS = 1;
	/** The whole content, replacing the updates the editor was asked to compact. */
	static final byte FRAME_COMPACTED = 2;

	static final int COMPACT_AFTER_UPDATES = 500;
	static final long COMPACT_AFTER_BYTES = 4L * 1024 * 1024;
	static final long MAX_SESSION_BYTES = 48L * 1024 * 1024;
	static final Duration SILENCE_LIMIT = Duration.ofSeconds(60);

	private final BranchRepository branches;
	private final JsonMapper json;
	private final ConcurrentMap<UUID, CollaborationRoom> rooms = new ConcurrentHashMap<>();

	public CollaborationHub(BranchRepository branches, JsonMapper json) {
		this.branches = branches;
		this.json = json;
	}

	/**
	 * Adds an editor to its branch's session. The first is asked for the content it loaded; later ones are sent the
	 * shared content. An editor whose content cannot be merged with the session's is told to reload.
	 */
	public void open(CollaborationConnection connection) {
		CollaborationTicket ticket = connection.ticket();
		while (true) {
			CollaborationRoom room = rooms.computeIfAbsent(ticket.branchId(), CollaborationRoom::new);
			synchronized (room) {
				if (room.closed) {
					continue;
				}
				addTo(room, connection);
				closeIfEmpty(room);
				return;
			}
		}
	}

	private void addTo(CollaborationRoom room, CollaborationConnection connection) {
		CollaborationTicket ticket = connection.ticket();
		// The same editor reconnecting before its old connection was noticed to be gone.
		for (CollaborationConnection other : room.connections()) {
			if (other.ticket().clientId() == ticket.clientId()) {
				if (!other.ticket().userId().equals(ticket.userId())) {
					connection.close(CloseStatus.POLICY_VIOLATION);
					return;
				}
				room.remove(other);
				other.close(CloseStatus.NORMAL);
			}
		}

		// Read with the room locked, so a commit made from now on is always announced to this connection.
		UUID headCommitId = branches.findById(ticket.branchId())
				.filter(branch -> !branch.isDeleted())
				.map(Branch::getHeadCommitId)
				.orElse(null);
		if (headCommitId == null) {
			connection.close(CloseStatus.POLICY_VIOLATION);
			return;
		}
		boolean sameSession = ticket.sessionId() != null && ticket.sessionId().equals(room.sessionId);
		boolean sessionExists = room.isLive() || room.seeder != null;
		boolean isOtherSession = ticket.sessionId() != null && sessionExists && !sameSession;
		boolean isOutdated = !headCommitId.equals(ticket.baseCommitId()) && !(sameSession && room.isLive());
		if (isOtherSession || isOutdated) {
			reset(connection);
			promoteSeeder(room);
			return;
		}

		room.headCommitId = headCommitId;
		connection.color = room.nextColor();
		if (room.isLive()) {
			join(room, connection);
		} else {
			room.waiting.add(connection);
			promoteSeeder(room);
		}
		announcePeers(room);
	}

	/** Sends the shared content. Everything shared after this reaches the editor as it is made. */
	private void join(CollaborationRoom room, CollaborationConnection connection) {
		sendInit(room, connection, "join", room.updates().size());
		room.updates().forEach(connection::sendBinary);
		room.members.add(connection);
		room.participants.add(connection.ticket().userId());
	}

	/** Asks the editor waiting longest for the content, if nobody has provided it or been asked. */
	private void promoteSeeder(CollaborationRoom room) {
		if (room.isLive() || room.seeder != null || room.waiting.isEmpty()) {
			return;
		}
		CollaborationConnection next = room.waiting.iterator().next();
		room.waiting.remove(next);
		room.seeder = next;
		// After a server restart, an editor still holding the session's content carries the session on.
		room.sessionId = next.ticket().sessionId() == null ? UUID.randomUUID() : next.ticket().sessionId();
		sendInit(room, next, "seed", 0);
	}

	private void sendInit(CollaborationRoom room, CollaborationConnection connection, String mode, int updates) {
		Map<String, Object> message = message("init");
		message.put("mode", mode);
		message.put("sessionId", room.sessionId);
		message.put("headCommitId", room.headCommitId);
		message.put("startedAt", room.startedAt.toString());
		message.put("returning", room.participants.contains(connection.ticket().userId()));
		message.put("updates", updates);
		connection.sendText(json.writeValueAsString(message));
	}

	/** Handles a binary frame from an editor. */
	public void receive(CollaborationConnection connection, byte[] frame) {
		connection.seen();
		CollaborationRoom room = rooms.get(connection.ticket().branchId());
		if (room == null || frame.length < 2) {
			return;
		}
		synchronized (room) {
			boolean isSeeder = connection == room.seeder;
			if (!isSeeder && !room.members.contains(connection)) {
				return;
			}
			switch (frame[0]) {
				case FRAME_UPDATE -> receiveUpdate(room, connection, frame, isSeeder);
				case FRAME_AWARENESS -> relay(room, connection, frame);
				case FRAME_COMPACTED -> {
					frame[0] = FRAME_UPDATE;
					room.finishCompaction(connection, frame);
				}
				default -> connection.close(CloseStatus.BAD_DATA);
			}
		}
	}

	private void receiveUpdate(
			CollaborationRoom room, CollaborationConnection connection, byte[] frame, boolean isSeeder) {
		if (room.updateBytes() + frame.length > MAX_SESSION_BYTES) {
			room.remove(connection);
			connection.close(CloseStatus.TOO_BIG_TO_PROCESS);
			announcePeers(room);
			closeIfEmpty(room);
			return;
		}
		room.addUpdate(frame);
		connection.receivedUpdates++;
		Map<String, Object> ack = message("ack");
		ack.put("count", connection.receivedUpdates);
		connection.sendText(json.writeValueAsString(ack));

		if (isSeeder) {
			room.seeder = null;
			room.members.add(connection);
			room.participants.add(connection.ticket().userId());
			admitWaiting(room);
			return;
		}
		relay(room, connection, frame);
		if (room.startCompaction(connection, COMPACT_AFTER_UPDATES, COMPACT_AFTER_BYTES)) {
			connection.sendText(json.writeValueAsString(message("compact")));
		}
	}

	private void admitWaiting(CollaborationRoom room) {
		for (CollaborationConnection waiting : new ArrayList<>(room.waiting)) {
			room.waiting.remove(waiting);
			UUID held = waiting.ticket().sessionId();
			if (held != null && !held.equals(room.sessionId)) {
				reset(waiting);
			} else {
				join(room, waiting);
			}
		}
		announcePeers(room);
	}

	private static void relay(CollaborationRoom room, CollaborationConnection from, byte[] frame) {
		for (CollaborationConnection member : room.members) {
			if (member != from) {
				member.sendBinary(frame);
			}
		}
	}

	/** Removes an editor whose connection has closed. */
	public void leave(CollaborationConnection connection) {
		CollaborationRoom room = rooms.get(connection.ticket().branchId());
		if (room == null) {
			return;
		}
		synchronized (room) {
			if (!room.connections().contains(connection)) {
				return;
			}
			room.remove(connection);
			promoteSeeder(room);
			announcePeers(room);
			closeIfEmpty(room);
		}
	}

	/** The editors present on a branch, in the order they joined. */
	public List<CollaboratorResponse> presence(UUID branchId) {
		CollaborationRoom room = rooms.get(branchId);
		if (room == null) {
			return List.of();
		}
		synchronized (room) {
			return collaborators(room);
		}
	}

	private static List<CollaboratorResponse> collaborators(CollaborationRoom room) {
		return room.connections().stream()
				.map(connection -> new CollaboratorResponse(
						connection.ticket().clientId(),
						connection.ticket().userId(),
						connection.ticket().userName(),
						connection.color))
				.toList();
	}

	private void announcePeers(CollaborationRoom room) {
		Map<String, Object> message = message("peers");
		message.put("peers", collaborators(room));
		String text = json.writeValueAsString(message);
		room.members.forEach(member -> member.sendText(text));
		if (room.seeder != null) {
			room.seeder.sendText(text);
		}
	}

	/**
	 * Keeps the branch's session in step with its versions. A version saved from the session becomes what its
	 * editors' changes are based on. Any other new version replaces the content, so the session ends and its
	 * editors reload; their unsaved work stays in their drafts.
	 */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onBranchCommitted(BranchCommitted event) {
		CollaborationRoom room = rooms.get(event.branchId());
		if (room == null) {
			return;
		}
		synchronized (room) {
			if (room.closed || Objects.equals(room.headCommitId, event.commitId())) {
				return;
			}
			if (room.isLive() && Objects.equals(room.sessionId, event.collaborationSessionId())) {
				room.headCommitId = event.commitId();
				Map<String, Object> message = message("head");
				message.put("commitId", event.commitId());
				message.put("actorId", event.actorId());
				message.put("actorName", room.connections().stream()
						.map(CollaborationConnection::ticket)
						.filter(ticket -> ticket.userId().equals(event.actorId()))
						.map(CollaborationTicket::userName)
						.findFirst()
						.orElse(null));
				String text = json.writeValueAsString(message);
				room.members.forEach(member -> member.sendText(text));
				return;
			}
			for (CollaborationConnection connection : room.connections()) {
				room.remove(connection);
				reset(connection);
			}
			closeIfEmpty(room);
		}
	}

	private void reset(CollaborationConnection connection) {
		connection.sendText(json.writeValueAsString(message("reset")));
		connection.close(CloseStatus.NORMAL);
	}

	/** Every open connection, for checking that each may still be here. */
	public List<CollaborationConnection> connections() {
		List<CollaborationConnection> all = new ArrayList<>();
		for (CollaborationRoom room : rooms.values()) {
			synchronized (room) {
				all.addAll(room.connections());
			}
		}
		return all;
	}

	/** Checks that the editor is still there: one that has stopped answering is disconnected. */
	public void ping(CollaborationConnection connection) {
		if (connection.lastSeenAt().isBefore(Instant.now().minus(SILENCE_LIMIT))) {
			disconnect(connection, CloseStatus.SESSION_NOT_RELIABLE);
			return;
		}
		connection.sendText(json.writeValueAsString(message("ping")));
	}

	public void disconnect(CollaborationConnection connection, CloseStatus status) {
		leave(connection);
		connection.close(status);
	}

	private void closeIfEmpty(CollaborationRoom room) {
		if (room.isEmpty()) {
			room.closed = true;
			rooms.remove(room.branchId, room);
		}
	}

	private static Map<String, Object> message(String type) {
		Map<String, Object> message = new LinkedHashMap<>();
		message.put("type", type);
		return message;
	}
}
