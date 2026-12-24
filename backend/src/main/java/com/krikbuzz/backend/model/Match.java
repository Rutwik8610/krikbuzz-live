package com.krikbuzz.backend.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * MongoDB document representing a cricket match in Krikbuzz Live.
 */
@Document(collection = "matches")
public class Match {

	@Id
	private String id;

	@NotBlank(message = "Team A is required")
	@Size(min = 2, max = 100, message = "Team A must be between 2 and 100 characters")
	private String teamA;

	@NotBlank(message = "Team B is required")
	@Size(min = 2, max = 100, message = "Team B must be between 2 and 100 characters")
	private String teamB;

	@NotBlank(message = "Venue is required")
	@Size(min = 2, max = 150, message = "Venue must be between 2 and 150 characters")
	private String venue;

	@NotNull(message = "Match type is required")
	private MatchType matchType;

	@NotNull(message = "Match status is required")
	private MatchStatus status;

	@Min(value = 0, message = "Team A score cannot be negative")
	private int teamAScore;

	@Min(value = 0, message = "Team A wickets cannot be negative")
	@Max(value = 10, message = "Team A wickets cannot exceed 10")
	private int teamAWickets;

	@DecimalMin(value = "0.0", message = "Team A overs cannot be negative")
	private double teamAOvers;

	@Min(value = 0, message = "Team B score cannot be negative")
	private int teamBScore;

	@Min(value = 0, message = "Team B wickets cannot be negative")
	@Max(value = 10, message = "Team B wickets cannot exceed 10")
	private int teamBWickets;

	@DecimalMin(value = "0.0", message = "Team B overs cannot be negative")
	private double teamBOvers;

	@Min(value = 1, message = "Current innings must be at least 1")
	@Max(value = 4, message = "Current innings cannot exceed 4")
	private int currentInnings;

	@Size(max = 100, message = "Toss winner must not exceed 100 characters")
	private String tossWinner;

	private TossDecision tossDecision;

	@Size(max = 100, message = "Current striker must not exceed 100 characters")
	private String currentStriker;

	@Size(max = 100, message = "Current non-striker must not exceed 100 characters")
	private String currentNonStriker;

	@Size(max = 100, message = "Current bowler must not exceed 100 characters")
	private String currentBowler;

	@Size(max = 100, message = "Last completed over bowler must not exceed 100 characters")
	private String lastCompletedOverBowler;

	private Integer targetScore;

	@Size(max = 200, message = "Match result must not exceed 200 characters")
	private String result;

	private Instant predictionDeadline;

	private List<String> teamAPlayers = new ArrayList<>();

	private List<String> teamBPlayers = new ArrayList<>();

	@NotNull(message = "Created timestamp is required")
	private Instant createdAt;

	public Match() {
		this.status = MatchStatus.UPCOMING;
		this.teamAScore = 0;
		this.teamAWickets = 0;
		this.teamAOvers = 0.0;
		this.teamBScore = 0;
		this.teamBWickets = 0;
		this.teamBOvers = 0.0;
		this.currentInnings = 1;
		this.createdAt = Instant.now();
	}

	/**
	 * Creates a new {@link Match} with sensible default scores, wickets, overs, and innings.
	 *
	 * @param teamA first team name
	 * @param teamB second team name
	 * @param venue match venue
	 * @param matchType cricket format
	 */
	public Match(String teamA, String teamB, String venue, MatchType matchType) {
		this();
		this.teamA = trimOrNull(teamA);
		this.teamB = trimOrNull(teamB);
		this.venue = trimOrNull(venue);
		this.matchType = matchType;
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getTeamA() {
		return teamA;
	}

	public void setTeamA(String teamA) {
		this.teamA = trimOrNull(teamA);
	}

	public String getTeamB() {
		return teamB;
	}

	public void setTeamB(String teamB) {
		this.teamB = trimOrNull(teamB);
	}

	public String getVenue() {
		return venue;
	}

	public void setVenue(String venue) {
		this.venue = trimOrNull(venue);
	}

	public MatchType getMatchType() {
		return matchType;
	}

	public void setMatchType(MatchType matchType) {
		this.matchType = matchType;
	}

	public MatchStatus getStatus() {
		return status;
	}

	public void setStatus(MatchStatus status) {
		this.status = status;
	}

	public int getTeamAScore() {
		return teamAScore;
	}

	public void setTeamAScore(int teamAScore) {
		this.teamAScore = teamAScore;
	}

	public int getTeamAWickets() {
		return teamAWickets;
	}

	public void setTeamAWickets(int teamAWickets) {
		this.teamAWickets = teamAWickets;
	}

	public double getTeamAOvers() {
		return teamAOvers;
	}

	public void setTeamAOvers(double teamAOvers) {
		this.teamAOvers = teamAOvers;
	}

	public int getTeamBScore() {
		return teamBScore;
	}

	public void setTeamBScore(int teamBScore) {
		this.teamBScore = teamBScore;
	}

	public int getTeamBWickets() {
		return teamBWickets;
	}

	public void setTeamBWickets(int teamBWickets) {
		this.teamBWickets = teamBWickets;
	}

	public double getTeamBOvers() {
		return teamBOvers;
	}

	public void setTeamBOvers(double teamBOvers) {
		this.teamBOvers = teamBOvers;
	}

	public int getCurrentInnings() {
		return currentInnings;
	}

	public void setCurrentInnings(int currentInnings) {
		this.currentInnings = currentInnings;
	}

	public String getTossWinner() {
		return tossWinner;
	}

	public void setTossWinner(String tossWinner) {
		this.tossWinner = trimOrNull(tossWinner);
	}

	public TossDecision getTossDecision() {
		return tossDecision;
	}

	public void setTossDecision(TossDecision tossDecision) {
		this.tossDecision = tossDecision;
	}

	public String getCurrentStriker() {
		return currentStriker;
	}

	public void setCurrentStriker(String currentStriker) {
		this.currentStriker = trimOrNull(currentStriker);
	}

	public String getCurrentNonStriker() {
		return currentNonStriker;
	}

	public void setCurrentNonStriker(String currentNonStriker) {
		this.currentNonStriker = trimOrNull(currentNonStriker);
	}

	public String getCurrentBowler() {
		return currentBowler;
	}

	public void setCurrentBowler(String currentBowler) {
		this.currentBowler = trimOrNull(currentBowler);
	}

	public String getLastCompletedOverBowler() {
		return lastCompletedOverBowler;
	}

	public void setLastCompletedOverBowler(String lastCompletedOverBowler) {
		this.lastCompletedOverBowler = trimOrNull(lastCompletedOverBowler);
	}

	public Integer getTargetScore() {
		return targetScore;
	}

	public void setTargetScore(Integer targetScore) {
		this.targetScore = targetScore;
	}

	public String getResult() {
		return result;
	}

	public void setResult(String result) {
		this.result = trimOrNull(result);
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Instant getPredictionDeadline() {
		return predictionDeadline;
	}

	public void setPredictionDeadline(Instant predictionDeadline) {
		this.predictionDeadline = predictionDeadline;
	}

	public List<String> getTeamAPlayers() {
		return teamAPlayers;
	}

	public void setTeamAPlayers(List<String> teamAPlayers) {
		this.teamAPlayers = teamAPlayers == null ? new ArrayList<>() : new ArrayList<>(teamAPlayers);
	}

	public List<String> getTeamBPlayers() {
		return teamBPlayers;
	}

	public void setTeamBPlayers(List<String> teamBPlayers) {
		this.teamBPlayers = teamBPlayers == null ? new ArrayList<>() : new ArrayList<>(teamBPlayers);
	}

	private static String trimOrNull(String value) {
		return value == null ? null : value.trim();
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof Match other)) {
			return false;
		}
		return Objects.equals(id, other.id);
	}

	@Override
	public int hashCode() {
		return Objects.hash(id);
	}

	@Override
	public String toString() {
		return "Match{"
				+ "id='" + id + '\''
				+ ", teamA='" + teamA + '\''
				+ ", teamB='" + teamB + '\''
				+ ", venue='" + venue + '\''
				+ ", matchType=" + matchType
				+ ", status=" + status
				+ ", currentInnings=" + currentInnings
				+ '}';
	}
}
