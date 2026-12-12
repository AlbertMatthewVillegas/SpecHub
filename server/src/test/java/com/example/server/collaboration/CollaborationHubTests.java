package com.example.server.collaboration;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.example.server.collaboration.dto.CollaboratorResponse;
import com.example.server.entities.Branch;
import com.example.server.repositories.BranchRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class CollaborationHubTests {
	private final JsonMapper json = JsonMapper.builder().build();
	private final BranchRepository branches = mock(BranchRepository.class);
	private final CollaborationHub hub = new CollaborationHub(branches, json);
	private final UUID branchId = UUID.randomUUID();
	private final UUID head = UUID.randomUUID();
	private final Branch branch = new Branch();

	@BeforeEach
	void setUp() {
		branch.setId(branchId);
		branch.setHeadCommitId(head);
		when(branches.findById(branchId)).thenReturn(Optional.of(branch));
	}

	/** An editor's connection, keeping what it was sent. */
	private final class Editor {
		final UUID userId = UUID.randomUUID();
		final List<JsonNode> texts = new ArrayList<>();
		final List<byte[]> frames = new ArrayList<>();
		final CollaborationConnection connection;
		CloseStatus closed;

		Editor(long clientId, UUID baseCommitId, UUID sessionId) {
			WebSocketSession socket = mock(WebSocketSession.class);
			try {
				doAnswer(call -> {
					if (call.getArgument(0) instanceof TextMessage text) {
						texts.add(json.readTree(text.getPayload()));
					} else if (call.getArgument(0) instanceof BinaryMessage binary) {
						frames.add(binary.getPayload().array());
					}
					return null;
				}).when(socket).sendMessage(any());
				doAnswer(call -> {
					closed = call.getArgument(0);
					return null;
				}).when(socket).close(any());
			} catch (java.io.IOException exception) {
				throw new AssertionError(exception);
			}
			connection = new CollaborationConnection(socket, new CollaborationTicket(userId, "User " + clientId,
					UUID.randomUUID(), branchId, clientId, baseCommitId, sessionId, "hash",
					Instant.MAX, Instant.MAX), Runnable::run);
		}

		Editor open() {
			hub.open(connection);
			return this;
		}

		void send(int... frame) {
			byte[] bytes = new byte[frame.length];
			for (int index = 0; index < frame.length; index++) {
				bytes[index] = (byte) frame[index];
			}
			hub.receive(connection, bytes);
		}

		List<JsonNode> received(String type) {
			return texts.stream().filter(text -> type.equals(text.get("type").asString())).toList();
		}

		JsonNode init() {
			assertEquals(1, received("init").size());
			return received("init").get(0);
		}

		UUID sessionId() {
			return UUID.fromString(init().get("sessionId").asString());
		}
	}

	private static <T> T last(List<T> values) {
		return values.get(values.size() - 1);
	}

	private Editor editor(long clientId) {
		return new Editor(clientId, head, null);
	}

	@Test
	void firstEditorSeedsTheSessionAndLaterOnesReceiveItsContent() {
		Editor first = editor(1).open();
		Editor second = editor(2).open();
		assertEquals("seed", first.init().get("mode").asString());
		assertTrue(second.received("init").isEmpty(), "waits for the content");

		first.send(0, 42);

		assertEquals("join", second.init().get("mode").asString());
		assertEquals(first.sessionId(), second.sessionId());
		assertArrayEquals(new byte[] {0, 42}, second.frames.get(0));
		assertEquals(1, first.received("ack").get(0).get("count").asInt());
	}

	@Test
	void editsAndCursorsGoToTheOtherEditorsOnlyAndOnlyEditsAreKept() {
		Editor first = editor(1).open();
		first.send(0, 1);
		Editor second = editor(2).open();
		second.frames.clear();

		first.send(0, 2);
		first.send(1, 3);
		assertEquals(2, second.frames.size());
		assertTrue(first.frames.isEmpty());

		Editor third = editor(3).open();
		assertEquals(2, third.init().get("updates").asInt());
		assertEquals(2, third.frames.size());
	}

	@Test
	void presenceListsEditorsWithDistinctColoursUntilTheyLeave() {
		Editor first = editor(1).open();
		first.send(0, 1);
		Editor second = editor(2).open();
		List<CollaboratorResponse> present = hub.presence(branchId);
		assertEquals(List.of(1L, 2L), present.stream().map(CollaboratorResponse::clientId).toList());
		assertNotEquals(present.get(0).color(), present.get(1).color());

		hub.leave(second.connection);
		JsonNode lastPeers = last(first.received("peers"));
		assertEquals(1, lastPeers.get("peers").size());

		hub.leave(first.connection);
		assertTrue(hub.presence(branchId).isEmpty());
		assertEquals("seed", editor(4).open().init().get("mode").asString(), "the session ended with its last editor");
	}

	@Test
	void anotherEditorIsAskedToSeedWhenTheFirstLeavesBeforeDoingSo() {
		Editor first = editor(1).open();
		Editor second = editor(2).open();
		hub.leave(first.connection);
		assertEquals("seed", second.init().get("mode").asString());
	}

	@Test
	void savingFromTheSessionTellsItsEditorsTheNewVersion() {
		Editor first = editor(1).open();
		first.send(0, 1);
		Editor second = editor(2).open();
		UUID saved = UUID.randomUUID();

		branch.setHeadCommitId(saved);
		hub.onBranchCommitted(new BranchCommitted(branchId, saved, first.userId, first.sessionId()));

		JsonNode message = second.received("head").get(0);
		assertEquals(saved.toString(), message.get("commitId").asString());
		assertEquals("User 1", message.get("actorName").asString());
		assertTrue(second.received("reset").isEmpty());
	}

	@Test
	void aVersionFromElsewhereEndsTheSession() {
		Editor first = editor(1).open();
		first.send(0, 1);
		hub.onBranchCommitted(new BranchCommitted(branchId, UUID.randomUUID(), UUID.randomUUID(), null));
		assertEquals(1, first.received("reset").size());
		assertEquals(CloseStatus.NORMAL, first.closed);
		assertTrue(hub.presence(branchId).isEmpty());
	}

	@Test
	void anEditorOfAnOutdatedVersionMustReload() {
		Editor outdated = new Editor(1, UUID.randomUUID(), null).open();
		assertEquals(1, outdated.received("reset").size());
		assertTrue(hub.presence(branchId).isEmpty());
	}

	@Test
	void aReconnectingEditorRejoinsItsSessionEvenIfOthersHaveSavedSince() {
		Editor first = editor(1).open();
		first.send(0, 1);
		Editor second = editor(2).open();
		hub.leave(second.connection);
		UUID saved = UUID.randomUUID();
		branch.setHeadCommitId(saved);
		hub.onBranchCommitted(new BranchCommitted(branchId, saved, first.userId, first.sessionId()));

		Editor again = new Editor(2, head, first.sessionId()).open();
		assertEquals("join", again.init().get("mode").asString());
		assertEquals(saved.toString(), again.init().get("headCommitId").asString());
	}

	@Test
	void aSessionIsCarriedOnByAnEditorThatStillHasItAfterARestart() {
		UUID sessionId = UUID.randomUUID();
		Editor first = new Editor(1, head, sessionId).open();
		assertEquals("seed", first.init().get("mode").asString());
		assertEquals(sessionId, first.sessionId());
		first.send(0, 1);
		assertEquals("join", new Editor(2, head, sessionId).open().init().get("mode").asString());

		Editor other = new Editor(3, head, UUID.randomUUID()).open();
		assertEquals(1, other.received("reset").size(), "content from a different session cannot be merged");
	}

	@Test
	void reconnectingReplacesTheEditorsOldConnection() {
		Editor first = editor(1).open();
		first.send(0, 1);
		CollaborationTicket old = first.connection.ticket();
		WebSocketSession socket = mock(WebSocketSession.class);
		hub.open(new CollaborationConnection(socket, new CollaborationTicket(old.userId(), old.userName(),
				old.documentId(), branchId, 1, head, first.sessionId(), "hash", Instant.MAX, Instant.MAX), Runnable::run));
		assertEquals(CloseStatus.NORMAL, first.closed);
		assertEquals(1, hub.presence(branchId).size());
	}

	@Test
	void manyUpdatesAreCompactedWithoutLosingLaterOnes() {
		Editor first = editor(1).open();
		for (int count = 0; count <= CollaborationHub.COMPACT_AFTER_UPDATES; count++) {
			first.send(0, 1);
		}
		assertEquals(1, first.received("compact").size());
		first.send(0, 7);
		first.send(2, 9);

		Editor second = editor(2).open();
		assertArrayEquals(new byte[] {0, 9}, second.frames.get(0));
		assertArrayEquals(new byte[] {0, 7}, last(second.frames));
		assertTrue(second.frames.size() < 5);
	}
}
