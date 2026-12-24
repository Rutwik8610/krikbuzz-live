package com.krikbuzz.backend.model;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * MongoDB document storing an AI-generated innings summary and 3 highlights when an innings ends.
 */
@Document(collection = "innings_summaries")
@CompoundIndex(
		name = "match_innings_unique_idx",
		def = "{'matchId': 1, 'innings': 1}",
		unique = true)
public class InningsSummary {

	@Id
	private String id;

	@NotBlank
	@Indexed
	private String matchId;

	@Min(1)
	private int innings;

	@NotBlank
	private String battingTeam;

	@NotBlank
	private String summaryText;

	@NotNull
	private List<String> highlights = new ArrayList<>();

	private boolean aiGenerated;

	@NotNull
	private Instant createdAt;

	public InningsSummary() {
		this.createdAt = Instant.now();
	}

	public InningsSummary(
			String matchId,
			int innings,
			String battingTeam,
			String summaryText,
			List<String> highlights,
			boolean aiGenerated) {
		this();
		this.matchId = matchId;
		this.innings = innings;
		this.battingTeam = battingTeam;
		this.summaryText = summaryText;
		this.highlights = highlights == null ? new ArrayList<>() : new ArrayList<>(highlights);
		this.aiGenerated = aiGenerated;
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

	public int getInnings() {
		return innings;
	}

	public void setInnings(int innings) {
		this.innings = innings;
	}

	public String getBattingTeam() {
		return battingTeam;
	}

	public void setBattingTeam(String battingTeam) {
		this.battingTeam = battingTeam;
	}

	public String getSummaryText() {
		return summaryText;
	}

	public void setSummaryText(String summaryText) {
		this.summaryText = summaryText;
	}

	public List<String> getHighlights() {
		return highlights;
	}

	public void setHighlights(List<String> highlights) {
		this.highlights = highlights == null ? new ArrayList<>() : new ArrayList<>(highlights);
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
}
