package com.krikbuzz.backend.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * MongoDB document storing live AI or fallback commentary for a recorded delivery.
 */
@Document(collection = "commentaries")
@CompoundIndex(name = "match_seq_idx", def = "{'matchId': 1, 'sequenceNumber': 1}")
public class CommentaryEntry {

	@Id
	private String id;

	@NotBlank
	@Indexed
	private String matchId;

	@NotBlank
	@Indexed(unique = true)
	private String deliveryId;

	private long sequenceNumber;
	private int innings;
	private int overNumber;
	private int ballNumber;

	@NotBlank
	private String commentaryText;

	private boolean aiGenerated;

	@NotNull
	private Instant createdAt;

	public CommentaryEntry() {
		this.createdAt = Instant.now();
	}

	public CommentaryEntry(
			String matchId,
			String deliveryId,
			long sequenceNumber,
			int innings,
			int overNumber,
			int ballNumber,
			String commentaryText,
			boolean aiGenerated) {
		this.matchId = matchId;
		this.deliveryId = deliveryId;
		this.sequenceNumber = sequenceNumber;
		this.innings = innings;
		this.overNumber = overNumber;
		this.ballNumber = ballNumber;
		this.commentaryText = commentaryText;
		this.aiGenerated = aiGenerated;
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

	public String getDeliveryId() {
		return deliveryId;
	}

	public void setDeliveryId(String deliveryId) {
		this.deliveryId = deliveryId;
	}

	public long getSequenceNumber() {
		return sequenceNumber;
	}

	public void setSequenceNumber(long sequenceNumber) {
		this.sequenceNumber = sequenceNumber;
	}

	public int getInnings() {
		return innings;
	}

	public void setInnings(int innings) {
		this.innings = innings;
	}

	public int getOverNumber() {
		return overNumber;
	}

	public void setOverNumber(int overNumber) {
		this.overNumber = overNumber;
	}

	public int getBallNumber() {
		return ballNumber;
	}

	public void setBallNumber(int ballNumber) {
		this.ballNumber = ballNumber;
	}

	public String getCommentaryText() {
		return commentaryText;
	}

	public void setCommentaryText(String commentaryText) {
		this.commentaryText = commentaryText;
	}

	public boolean isAiGenerated() {
		return aiGenerated;
	}

	public void setAiGenerated(boolean aiGenerated) {
		this.aiGenerated = aiGenerated;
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
		if (!(o instanceof CommentaryEntry other)) {
			return false;
		}
		return Objects.equals(id, other.id);
	}

	@Override
	public int hashCode() {
		return Objects.hash(id);
	}
}
