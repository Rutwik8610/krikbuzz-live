package com.krikbuzz.backend.config;

import com.krikbuzz.backend.websocket.MatchWebSocketHandler;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * Configures WebSocket endpoints for real-time match score and delivery updates.
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

	private final MatchWebSocketHandler matchWebSocketHandler;

	@Value("${app.cors.allowed-origins:http://localhost:5173}")
	private List<String> allowedOrigins;

	public WebSocketConfig(MatchWebSocketHandler matchWebSocketHandler) {
		this.matchWebSocketHandler = matchWebSocketHandler;
	}

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(matchWebSocketHandler, "/ws/matches/*")
				.setAllowedOrigins(allowedOrigins.toArray(String[]::new));
	}
}
