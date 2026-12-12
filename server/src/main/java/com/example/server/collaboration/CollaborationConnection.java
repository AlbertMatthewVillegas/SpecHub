package com.example.server.collaboration;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.Executor;

import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;

/**
 * One editor's connection. Messages are queued and sent in order on the executor, so an editor on a slow network
 * never holds up the others; one that falls too far behind is disconnected and catches up when it reconnects.
 */
public class CollaborationConnection {
	static final long MAX_QUEUED_BYTES = 64L * 1024 * 1024;

	private final WebSocketSession socket;
	private final CollaborationTicket ticket;
	private final Executor executor;
	private final Deque<WebSocketMessage<?>> queue = new ArrayDeque<>();
	private long queuedBytes;
	private boolean sending;
	private CloseStatus closeStatus;
	private volatile Instant lastSeenAt = Instant.now();

	/** Updates received from this editor, acknowledged so it knows what has been shared. Guarded by the room. */
	long receivedUpdates;
	/** Distinct among the editors in the room. Guarded by the room. */
	int color;

	public CollaborationConnection(WebSocketSession socket, CollaborationTicket ticket, Executor executor) {
		this.socket = socket;
		this.ticket = ticket;
		this.executor = executor;
	}

	public CollaborationTicket ticket() {
		return ticket;
	}

	Instant lastSeenAt() {
		return lastSeenAt;
	}

	void seen() {
		lastSeenAt = Instant.now();
	}

	void sendText(String text) {
		enqueue(new TextMessage(text));
	}

	void sendBinary(byte[] frame) {
		enqueue(new BinaryMessage(frame));
	}

	/** Closes the connection after everything already queued has been sent. */
	void close(CloseStatus status) {
		synchronized (queue) {
			if (closeStatus != null) {
				return;
			}
			closeStatus = status;
			startSending();
		}
	}

	private void enqueue(WebSocketMessage<?> message) {
		synchronized (queue) {
			if (closeStatus != null) {
				return;
			}
			if (queuedBytes + message.getPayloadLength() > MAX_QUEUED_BYTES) {
				queue.clear();
				queuedBytes = 0;
				closeStatus = CloseStatus.SESSION_NOT_RELIABLE;
			} else {
				queue.add(message);
				queuedBytes += message.getPayloadLength();
			}
			startSending();
		}
	}

	private void startSending() {
		if (!sending) {
			sending = true;
			executor.execute(this::drain);
		}
	}

	private void drain() {
		while (true) {
			WebSocketMessage<?> message;
			CloseStatus status;
			synchronized (queue) {
				message = queue.poll();
				status = closeStatus;
				if (message == null) {
					sending = false;
				} else {
					queuedBytes -= message.getPayloadLength();
				}
			}
			try {
				if (message != null) {
					socket.sendMessage(message);
					continue;
				}
				if (status != null) {
					socket.close(status);
				}
			} catch (IOException | IllegalStateException exception) {
				abandon();
			}
			return;
		}
	}

	/** The socket is broken: drops what is queued. The container reports the close, which removes the editor. */
	private void abandon() {
		synchronized (queue) {
			queue.clear();
			queuedBytes = 0;
			closeStatus = CloseStatus.SESSION_NOT_RELIABLE;
			sending = false;
		}
		try {
			socket.close(CloseStatus.SESSION_NOT_RELIABLE);
		} catch (IOException | IllegalStateException ignored) {
			// Already closed.
		}
	}
}
