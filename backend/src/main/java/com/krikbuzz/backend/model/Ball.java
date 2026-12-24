package com.krikbuzz.backend.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
 * MongoDB document representing a single ball-by-ball delivery in a match.
 */
@Document(collection = "balls")
@CompoundIndex(
		name = "match_sequence_unique_idx",
		def = "{'matchId': 1, 'sequenceNumber': 1}",
		unique = true)
public class Ball {

	@Id
	private String id;

	@NotBlank(message = "Match ID is required")
	@Indexed
	private String matchId;

	@Min(value = 1, message = "Innings must be at least 1")
	@Max(value = 4, message = "Innings cannot exceed 4")
	private int innings;

	@Min(value = 0, message = "Over number cannot be negative")
	private int overNumber;

	@Min(value = 1, message = "Ball number must be between 1 and 6")
	@Max(value = 6, message = "Ball number must be between 1 and 6")
	private int ballNumber;

	@Min(value = 1, message = "Sequence number must be at least 1")
	private long sequenceNumber;

	@NotBlank(message = "Batsman is required")
	@Size(min = 2, max = 100, message = "Batsman name must be between 2 and 100 characters")
	private String batsman;

	@Size(max = 100, message = "Non-striker name must not exceed 100 characters")
	private String nonStriker;

	@NotBlank(message = "Bowler is required")
	@Size(min = 2, max = 100, message = "Bowler name must be between 2 and 100 characters")
	private String bowler;

	@Min(value = 0, message = "Runs scored cannot be negative")
	@Max(value = 6, message = "Runs scored cannot exceed 6")
	private int runsScored;

	@Min(value = 0, message = "Extras cannot be negative")
	private int extras;

	@NotNull(message = "Extra type is required")
	private ExtraType extraType;

	private boolean isWicket;

	@Size(max = 50, message = "Wicket type must not exceed 50 characters")
	private String wicketType;

	@Size(max = 100, message = "Dismissed batsman must not exceed 100 characters")
	private String dismissedBatsman;

	@Size(max = 500, message = "Commentary must not exceed 500 characters")
	private String commentary;

	@NotNull(message = "Created timestamp is required")
	private Instant createdAt;

	public Ball() {
		this.innings = 1;
		this.overNumber = 0;
		this.ballNumber = 1;
		this.sequenceNumber = 1L;
		this.runsScored = 0;
		this.extras = 0;
		this.extraType = ExtraType.NONE;
		this.isWicket = false;
		this.createdAt = Instant.now();
	}

	/**
	 * Creates a new {@link Ball} with sensible defaults for runs, extras, wicket, and timestamp.
	 *
	 * @param matchId match identifier
	 * @param innings innings number (1-4)
	 * @param overNumber zero-based over number
	 * @param ballNumber delivery number within the over (1-6)
	 * @param sequenceNumber unique monotonically increasing sequence number within the match
	 * @param batsman striker batsman name
	 * @param bowler bowler name
	 */
	public Ball(
			String matchId,
			int innings,
			int overNumber,
			int ballNumber,
			long sequenceNumber,
			String batsman,
			String bowler) {
		this();
		this.matchId = trimOrNull(matchId);
		this.innings = innings;
		this.overNumber = overNumber;
		this.ballNumber = ballNumber;
		this.sequenceNumber = sequenceNumber;
		this.batsman = trimOrNull(batsman);
		this.bowler = trimOrNull(bowler);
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
		this.matchId = trimOrNull(matchId);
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

	public long getSequenceNumber() {
		return sequenceNumber;
	}

	public void setSequenceNumber(long sequenceNumber) {
		this.sequenceNumber = sequenceNumber;
	}

	public String getBatsman() {
		return batsman;
	}

	public void setBatsman(String batsman) {
		this.batsman = trimOrNull(batsman);
	}

	public String getNonStriker() {
		return nonStriker;
	}

	public void setNonStriker(String nonStriker) {
		this.nonStriker = trimOrNull(nonStriker);
	}

	public String getBowler() {
		return bowler;
	}

	public void setBowler(String bowler) {
		this.bowler = trimOrNull(bowler);
	}

	public int getRunsScored() {
		return runsScored;
	}

	public void setRunsScored(int runsScored) {
		this.runsScored = runsScored;
	}

	public int getExtras() {
		return extras;
	}

	public void setExtras(int extras) {
		this.extras = extras;
	}

	public ExtraType getExtraType() {
		return extraType;
	}

	public void setExtraType(ExtraType extraType) {
		this.extraType = extraType;
	}

	public boolean isWicket() {
		return isWicket;
	}

	public void setWicket(boolean wicket) {
		isWicket = wicket;
	}

	public String getWicketType() {
		return wicketType;
	}

	public void setWicketType(String wicketType) {
		this.wicketType = trimOrNull(wicketType);
	}

	public String getDismissedBatsman() {
		return dismissedBatsman;
	}

	public void setDismissedBatsman(String dismissedBatsman) {
		this.dismissedBatsman = trimOrNull(dismissedBatsman);
	}

	public String getCommentary() {
		return commentary;
	}

	public void setCommentary(String commentary) {
		this.commentary = trimOrNull(commentary);
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	private static String trimOrNull(String value) {
		return value == null ? null : value.trim();
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof Ball other)) {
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
		return "Ball{"
				+ "id='" + id + '\''
				+ ", matchId='" + matchId + '\''
				+ ", innings=" + innings
				+ ", overNumber=" + overNumber
				+ ", ballNumber=" + ballNumber
				+ ", sequenceNumber=" + sequenceNumber
				+ ", runsScored=" + runsScored
				+ ", extras=" + extras
				+ ", extraType=" + extraType
				+ ", isWicket=" + isWicket
				+ '}';
	}
}
