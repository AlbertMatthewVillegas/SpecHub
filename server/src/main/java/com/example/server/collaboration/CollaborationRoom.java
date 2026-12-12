package com.example.server.collaboration;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The editors working on one branch, and the Yjs updates that make up its shared, unsaved content. The server
 * never reads the updates: editors merge them, in any order, to the same content. All access is synchronized on
 * the room.
 */
class CollaborationRoom {
	final UUID branchId;
	final Instant startedAt = Instant.now();
	/** Editors with the shared content, in the order they joined. */
	final Set<CollaborationConnection> members = new LinkedHashSet<>();
	/** Editors waiting for {@link #seeder} to share the content. */
	final Set<CollaborationConnection> waiting = new LinkedHashSet<>();
	/** Users who have had the shared content, including those who have left. */
	final Set<UUID> participants = new HashSet<>();

	UUID sessionId;
	UUID headCommitId;
	/** The editor asked to provide the first content; null once it has. */
	CollaborationConnection seeder;
	boolean closed;

	private List<byte[]> updates = new ArrayList<>();
	private long updateBytes;
	/** The editor asked to replace the updates so far with one equivalent update, and how many it replaces. */
	private CollaborationConnection compactor;
	private int compactCount;
	private long compactedBytes;

	CollaborationRoom(UUID branchId) {
		this.branchId = branchId;
	}

	boolean isLive() {
		return !updates.isEmpty();
	}

	boolean isEmpty() {
		return members.isEmpty() && waiting.isEmpty() && seeder == null;
	}

	List<byte[]> updates() {
		return updates;
	}

	long updateBytes() {
		return updateBytes;
	}

	void addUpdate(byte[] update) {
		updates.add(update);
		updateBytes += update.length;
	}

	/** Every connection in the room, whether or not it has the content yet. */
	List<CollaborationConnection> connections() {
		List<CollaborationConnection> all = new ArrayList<>(members);
		if (seeder != null) {
			all.add(seeder);
		}
		all.addAll(waiting);
		return all;
	}

	void remove(CollaborationConnection connection) {
		members.remove(connection);
		waiting.remove(connection);
		if (connection == seeder) {
			seeder = null;
		}
		if (connection == compactor) {
			compactor = null;
		}
	}

	int nextColor() {
		Set<Integer> used = new HashSet<>();
		connections().forEach(connection -> used.add(connection.color));
		int color = 0;
		while (used.contains(color)) {
			color++;
		}
		return color;
	}

	/** Marks the editor to compact the updates so far, if they have grown enough since the last time. */
	boolean startCompaction(CollaborationConnection connection, int maxUpdates, long maxBytes) {
		if (compactor != null || (updates.size() < maxUpdates && updateBytes - compactedBytes < maxBytes)) {
			return false;
		}
		compactor = connection;
		compactCount = updates.size();
		return true;
	}

	/** Replaces the updates the editor was asked to compact; later ones are kept. */
	void finishCompaction(CollaborationConnection connection, byte[] state) {
		if (connection != compactor) {
			return;
		}
		List<byte[]> compacted = new ArrayList<>();
		compacted.add(state);
		compacted.addAll(updates.subList(compactCount, updates.size()));
		updates = compacted;
		updateBytes = updates.stream().mapToLong(update -> update.length).sum();
		compactedBytes = updateBytes;
		compactor = null;
	}
}
