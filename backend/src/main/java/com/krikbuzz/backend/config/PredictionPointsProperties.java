package com.krikbuzz.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configurable point values for all match, innings, over, and ball-by-ball prediction categories.
 */
@Component
@ConfigurationProperties(prefix = "app.predictions.points")
public class PredictionPointsProperties {

	private int matchWinner = 50;
	private int topBatsman = 40;
	private int highestWicketTaker = 40;
	private int totalMatchRunsExact = 60;
	private int totalMatchRunsClose10 = 35;
	private int totalMatchRunsClose25 = 15;

	private int nextBallRuns = 25;
	private int nextBallWicket = 30;
	private int nextBallBoundary = 20;
	private int nextBallSix = 30;

	private int nextOverRunsExact = 35;
	private int nextOverRunsRange = 20;
	private int nextOverSix = 20;
	private int nextOverFour = 15;
	private int nextOverWicket = 20;
	private int nextOverWicketCount = 25;
	private int nextOverExtrasExact = 25;
	private int nextOverExtrasRange = 15;

	private int inningsPowerplayRunsExact = 45;
	private int inningsPowerplayRunsClose = 25;
	private int inningsTotalRunsExact = 60;
	private int inningsTotalRunsClose = 30;
	private int inningsTotalWickets = 35;

	public int getMatchWinner() {
		return matchWinner;
	}

	public void setMatchWinner(int matchWinner) {
		this.matchWinner = matchWinner;
	}

	public int getTopBatsman() {
		return topBatsman;
	}

	public void setTopBatsman(int topBatsman) {
		this.topBatsman = topBatsman;
	}

	public int getHighestWicketTaker() {
		return highestWicketTaker;
	}

	public void setHighestWicketTaker(int highestWicketTaker) {
		this.highestWicketTaker = highestWicketTaker;
	}

	public int getTotalMatchRunsExact() {
		return totalMatchRunsExact;
	}

	public void setTotalMatchRunsExact(int totalMatchRunsExact) {
		this.totalMatchRunsExact = totalMatchRunsExact;
	}

	public int getTotalMatchRunsClose10() {
		return totalMatchRunsClose10;
	}

	public void setTotalMatchRunsClose10(int totalMatchRunsClose10) {
		this.totalMatchRunsClose10 = totalMatchRunsClose10;
	}

	public int getTotalMatchRunsClose25() {
		return totalMatchRunsClose25;
	}

	public void setTotalMatchRunsClose25(int totalMatchRunsClose25) {
		this.totalMatchRunsClose25 = totalMatchRunsClose25;
	}

	public int getNextBallRuns() {
		return nextBallRuns;
	}

	public void setNextBallRuns(int nextBallRuns) {
		this.nextBallRuns = nextBallRuns;
	}

	public int getNextBallWicket() {
		return nextBallWicket;
	}

	public void setNextBallWicket(int nextBallWicket) {
		this.nextBallWicket = nextBallWicket;
	}

	public int getNextBallBoundary() {
		return nextBallBoundary;
	}

	public void setNextBallBoundary(int nextBallBoundary) {
		this.nextBallBoundary = nextBallBoundary;
	}

	public int getNextBallSix() {
		return nextBallSix;
	}

	public void setNextBallSix(int nextBallSix) {
		this.nextBallSix = nextBallSix;
	}

	public int getNextOverRunsExact() {
		return nextOverRunsExact;
	}

	public void setNextOverRunsExact(int nextOverRunsExact) {
		this.nextOverRunsExact = nextOverRunsExact;
	}

	public int getNextOverRunsRange() {
		return nextOverRunsRange;
	}

	public void setNextOverRunsRange(int nextOverRunsRange) {
		this.nextOverRunsRange = nextOverRunsRange;
	}

	public int getNextOverSix() {
		return nextOverSix;
	}

	public void setNextOverSix(int nextOverSix) {
		this.nextOverSix = nextOverSix;
	}

	public int getNextOverFour() {
		return nextOverFour;
	}

	public void setNextOverFour(int nextOverFour) {
		this.nextOverFour = nextOverFour;
	}

	public int getNextOverWicket() {
		return nextOverWicket;
	}

	public void setNextOverWicket(int nextOverWicket) {
		this.nextOverWicket = nextOverWicket;
	}

	public int getNextOverWicketCount() {
		return nextOverWicketCount;
	}

	public void setNextOverWicketCount(int nextOverWicketCount) {
		this.nextOverWicketCount = nextOverWicketCount;
	}

	public int getNextOverExtrasExact() {
		return nextOverExtrasExact;
	}

	public void setNextOverExtrasExact(int nextOverExtrasExact) {
		this.nextOverExtrasExact = nextOverExtrasExact;
	}

	public int getNextOverExtrasRange() {
		return nextOverExtrasRange;
	}

	public void setNextOverExtrasRange(int nextOverExtrasRange) {
		this.nextOverExtrasRange = nextOverExtrasRange;
	}

	public int getInningsPowerplayRunsExact() {
		return inningsPowerplayRunsExact;
	}

	public void setInningsPowerplayRunsExact(int inningsPowerplayRunsExact) {
		this.inningsPowerplayRunsExact = inningsPowerplayRunsExact;
	}

	public int getInningsPowerplayRunsClose() {
		return inningsPowerplayRunsClose;
	}

	public void setInningsPowerplayRunsClose(int inningsPowerplayRunsClose) {
		this.inningsPowerplayRunsClose = inningsPowerplayRunsClose;
	}

	public int getInningsTotalRunsExact() {
		return inningsTotalRunsExact;
	}

	public void setInningsTotalRunsExact(int inningsTotalRunsExact) {
		this.inningsTotalRunsExact = inningsTotalRunsExact;
	}

	public int getInningsTotalRunsClose() {
		return inningsTotalRunsClose;
	}

	public void setInningsTotalRunsClose(int inningsTotalRunsClose) {
		this.inningsTotalRunsClose = inningsTotalRunsClose;
	}

	public int getInningsTotalWickets() {
		return inningsTotalWickets;
	}

	public void setInningsTotalWickets(int inningsTotalWickets) {
		this.inningsTotalWickets = inningsTotalWickets;
	}
}
