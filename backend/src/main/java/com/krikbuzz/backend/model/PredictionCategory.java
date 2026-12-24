package com.krikbuzz.backend.model;

/**
 * Supported fan prediction categories across match, innings, over, and ball scopes.
 */
public enum PredictionCategory {
	MATCH_WINNER,
	TOP_BATSMAN,
	HIGHEST_WICKET_TAKER,
	TOTAL_MATCH_RUNS,

	NEXT_BALL_RUNS,
	NEXT_BALL_WICKET,
	NEXT_BALL_BOUNDARY,
	NEXT_BALL_SIX,

	NEXT_OVER_RUNS,
	NEXT_OVER_SIX,
	NEXT_OVER_FOUR,
	NEXT_OVER_WICKET,
	NEXT_OVER_WICKET_COUNT,
	NEXT_OVER_EXTRAS,

	INNINGS_POWERPLAY_RUNS,
	INNINGS_TOTAL_RUNS,
	INNINGS_TOTAL_WICKETS;

	public boolean isMatchLevel() {
		return this == MATCH_WINNER
				|| this == TOP_BATSMAN
				|| this == HIGHEST_WICKET_TAKER
				|| this == TOTAL_MATCH_RUNS;
	}

	public boolean isNextBall() {
		return this == NEXT_BALL_RUNS
				|| this == NEXT_BALL_WICKET
				|| this == NEXT_BALL_BOUNDARY
				|| this == NEXT_BALL_SIX;
	}

	public boolean isNextOver() {
		return this == NEXT_OVER_RUNS
				|| this == NEXT_OVER_SIX
				|| this == NEXT_OVER_FOUR
				|| this == NEXT_OVER_WICKET
				|| this == NEXT_OVER_WICKET_COUNT
				|| this == NEXT_OVER_EXTRAS;
	}

	public boolean isInningsLevel() {
		return this == INNINGS_POWERPLAY_RUNS
				|| this == INNINGS_TOTAL_RUNS
				|| this == INNINGS_TOTAL_WICKETS;
	}
}
