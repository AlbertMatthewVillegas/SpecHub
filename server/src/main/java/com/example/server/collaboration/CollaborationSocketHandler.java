package com.example.server.collaboration;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.ByteBuffer;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.example.server.services.CollaborationService;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

/** FR-1.2 (Must): The co-editing WebSocket. Opened with {@code ?ticket=...} from {@link CollaborationService}. */
@Component
public class CollaborationSocketHandler extends AbstractWebSocketHandler {
	/** A frame can hold a whole document, so frames are received in parts instead of reserving this much per editor. */
	static final int MAX_FRAME_BYTES = 16 * 1024 * 1024;

	private final CollaborationService collaborationService;
	private final CollaborationHub hub;
	private final ExecutorService senders = Executors.newCachedThreadPool(task -> {
		Thread thread = new Thread(task, "collaboration-sender");
		thread.setDaemon(true);
		return thread;
	});
	private final Map<String, OpenSocket> sockets = new ConcurrentHashMap<>();

	private record OpenSocket(CollaborationConnection connection, ByteArrayOutputStream partialFrame) {
	}

	public CollaborationSocketHandler(CollaborationService collaborationService, CollaborationHub hub) {
		this.collaborationService = collaborationService;
		this.hub = hub;
	}

	@Override
	public boolean supportsPartialMessages() {
		return true;
	}

	@Override
	public void afterConnectionEstablished(WebSocketSession socket) throws Exception {
		CollaborationTicket ticket = collaborationService.redeemTicket(ticketId(socket.getUri())).orElse(null);
		if (ticket == null) {
			socket.close(CloseStatus.POLICY_VIOLATION);
			return;
		}
		CollaborationConnection connection = new CollaborationConnection(socket, ticket, senders);
		sockets.put(socket.getId(), new OpenSocket(connection, new ByteArrayOutputStream()));
		hub.open(connection);
	}

	private static String ticketId(URI uri) {
		return uri == null ? null : UriComponentsBuilder.fromUri(uri).build().getQueryParams().getFirst("ticket");
	}

	@Override
	protected void handleBinaryMessage(WebSocketSession socket, BinaryMessage message) {
		OpenSocket open = sockets.get(socket.getId());
		if (open == null) {
			return;
		}
		ByteBuffer payload = message.getPayload();
		byte[] part = new byte[payload.remaining()];
		payload.get(part);
		ByteArrayOutputStream frame = open.partialFrame();
		if (frame.size() + part.length > MAX_FRAME_BYTES) {
			frame.reset();
			hub.disconnect(open.connection(), CloseStatus.TOO_BIG_TO_PROCESS);
			return;
		}
		frame.writeBytes(part);
		if (message.isLast()) {
			byte[] complete = frame.toByteArray();
			frame.reset();
			hub.receive(open.connection(), complete);
		}
	}

	/** Editors only send text to answer a ping. */
	@Override
	protected void handleTextMessage(WebSocketSession socket, TextMessage message) {
		OpenSocket open = sockets.get(socket.getId());
		if (open != null) {
			open.connection().seen();
		}
	}

	@Override
	public void afterConnectionClosed(WebSocketSession socket, CloseStatus status) {
		OpenSocket open = sockets.remove(socket.getId());
		if (open != null) {
			hub.leave(open.connection());
		}
	}

	@PreDestroy
	void stop() {
		senders.shutdownNow();
	}
}
