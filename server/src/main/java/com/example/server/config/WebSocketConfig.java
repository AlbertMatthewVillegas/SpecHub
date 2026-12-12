package com.example.server.config;

import com.example.server.collaboration.CollaborationSocketHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
@EnableScheduling
public class WebSocketConfig implements WebSocketConfigurer {
	public static final String COLLABORATION_SOCKET_PATH = "/api/collaboration/socket";

	private final CollaborationSocketHandler collaborationHandler;
	private final String clientOrigin;

	public WebSocketConfig(
			CollaborationSocketHandler collaborationHandler,
			@Value("${CLIENT_ORIGIN:http://localhost:5173}") String clientOrigin) {
		this.collaborationHandler = collaborationHandler;
		this.clientOrigin = clientOrigin;
	}

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(collaborationHandler, COLLABORATION_SOCKET_PATH).setAllowedOrigins(clientOrigin);
	}
}
