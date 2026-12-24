package com.krikbuzz.backend.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Objects;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * MongoDB document representing a fan chat message associated with a match.
 */
@Document(collection = "chat_messages")
@CompoundIndex(name = "match_created_at_idx", def = "{'matchId': 1, 'createdAt': 1}")
public class ChatMessage {

	@Id
	private String id;

	@NotBlank(message = "Match ID is required")
	@Indexed
	private String matchId;

	@NotBlank(message = "Sender ID is required")
	private String senderId;

	@NotBlank(message = "Username is required")
	@Size(min = 2, max = 50, message = "Username must be between 2 and 50 characters")
	private String username;

	@NotBlank(message = "Message content is required")
	@Size(min = 1, max = 300, message = "Message must be between 1 and 300 characters")
	private String content;

	@NotNull(message = "Timestamp is required")
	private Instant createdAt;

	public ChatMessage() {
		this.createdAt = Instant.now();
	}

	public ChatMessage(String matchId, String senderId, String username, String content) {
		this.matchId = matchId == null ? null : matchId.trim();
		this.senderId = senderId;
		this.username = username;
		this.content = content == null ? null : content.trim();
		this.createdAt = Instant.now();
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getMatchId() {
		return matchId;
	}

	public void setMatchId(String matchId) {
		this.matchId = matchId;
	}

	public String getSenderId() {
		return senderId;
	}

	public void setSenderId(String senderId) {
		this.senderId = senderId;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = content;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof ChatMessage other)) {
			return false;
		}
		return Objects.equals(id, other.id);
	}

	@Override
	public int hashCode() {
		return Objects.hash(id);
	}
}
