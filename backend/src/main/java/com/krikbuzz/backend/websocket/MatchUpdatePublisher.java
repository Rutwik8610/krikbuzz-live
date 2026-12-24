package com.krikbuzz.backend.websocket;

import com.krikbuzz.backend.dto.ChatMessageResponse;
import com.krikbuzz.backend.dto.CommentaryResponse;
import com.krikbuzz.backend.dto.InningsSummaryResponse;
import com.krikbuzz.backend.dto.MatchUpdateEvent;

/**
 * Publishes real-time match score, commentary, innings summary, and fan chat updates.
 */
public interface MatchUpdatePublisher {

	void publishMatchUpdate(MatchUpdateEvent event);

	void publishChatMessage(String matchId, ChatMessageResponse message);

	void publishCommentary(String matchId, CommentaryResponse commentary);

	void publishInningsSummary(String matchId, InningsSummaryResponse summary);
}
