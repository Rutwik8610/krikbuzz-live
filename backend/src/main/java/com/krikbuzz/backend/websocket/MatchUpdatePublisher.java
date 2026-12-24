package com.krikbuzz.backend.websocket;

import com.krikbuzz.backend.dto.MatchUpdateEvent;

/**
 * Publishes real-time match score and delivery updates to connected subscribers.
 */
public interface MatchUpdatePublisher {

	void publishMatchUpdate(MatchUpdateEvent event);
}
