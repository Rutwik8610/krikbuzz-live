package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.CreateMatchRequest;
import com.krikbuzz.backend.dto.MatchResponse;
import com.krikbuzz.backend.dto.UpdateMatchRequest;
import com.krikbuzz.backend.exception.InvalidMatchConfigurationException;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.exception.ResourceConflictException;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.model.TossDecision;
import com.krikbuzz.backend.repository.MatchRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Application service for managing cricket matches.
 */
@Service
public class MatchService {

	private final MatchRepository matchRepository;
	private final PredictionService predictionService;

	public MatchService(MatchRepository matchRepository, PredictionService predictionService) {
		this.matchRepository = matchRepository;
		this.predictionService = predictionService;
	}

	/**
	 * Creates a new match after validating team configuration and optional toss details.
	 *
	 * @param request validated match creation payload
	 * @return created match DTO
	 */
	public MatchResponse createMatch(CreateMatchRequest request) {
		String teamA = request.teamA().trim();
		String teamB = request.teamB().trim();
		String venue = request.venue().trim();

		validateDistinctTeams(teamA, teamB);

		Match match = new Match(teamA, teamB, venue, request.matchType());
		applyTossDetails(match, teamA, teamB, request.tossWinner(), request.tossDecision());
		match.setPredictionDeadline(request.predictionDeadline());
		match.setTeamAPlayers(request.teamAPlayers());
		match.setTeamBPlayers(request.teamBPlayers());

		Match saved = matchRepository.save(match);
		return MatchResponse.from(saved);
	}

	/**
	 * Updates an {@link MatchStatus#UPCOMING} match's teams, venue, format, and toss details.
	 *
	 * @param id match identifier
	 * @param request validated update payload
	 * @return updated match DTO
	 */
	public MatchResponse updateUpcomingMatch(String id, UpdateMatchRequest request) {
		Match match = findMatchOrThrow(id);
		if (match.getStatus() != MatchStatus.UPCOMING) {
			throw new ResourceConflictException("Only UPCOMING matches can be edited");
		}

		String teamA = request.teamA().trim();
		String teamB = request.teamB().trim();
		String venue = request.venue().trim();
		validateDistinctTeams(teamA, teamB);

		match.setTeamA(teamA);
		match.setTeamB(teamB);
		match.setVenue(venue);
		match.setMatchType(request.matchType());
		match.setTossWinner(null);
		match.setTossDecision(null);
		applyTossDetails(match, teamA, teamB, request.tossWinner(), request.tossDecision());
		match.setPredictionDeadline(request.predictionDeadline());
		if (request.teamAPlayers() != null) {
			match.setTeamAPlayers(request.teamAPlayers());
		}
		if (request.teamBPlayers() != null) {
			match.setTeamBPlayers(request.teamBPlayers());
		}

		Match saved = matchRepository.save(match);
		return MatchResponse.from(saved);
	}

	/**
	 * Transitions an {@link MatchStatus#UPCOMING} match to {@link MatchStatus#LIVE}.
	 *
	 * @param id match identifier
	 * @return updated match DTO
	 */
	public MatchResponse startMatch(String id) {
		Match match = findMatchOrThrow(id);
		if (match.getStatus() != MatchStatus.UPCOMING) {
			throw new ResourceConflictException("Only UPCOMING matches can be started");
		}
		match.setStatus(MatchStatus.LIVE);
		return MatchResponse.from(matchRepository.save(match));
	}

	/**
	 * Cancels an {@link MatchStatus#UPCOMING} match.
	 *
	 * @param id match identifier
	 * @return updated match DTO
	 */
	public MatchResponse cancelMatch(String id) {
		Match match = findMatchOrThrow(id);
		if (match.getStatus() != MatchStatus.UPCOMING) {
			throw new ResourceConflictException("Only UPCOMING matches can be cancelled");
		}
		match.setStatus(MatchStatus.CANCELLED);
		match.setResult("Match cancelled");
		Match saved = matchRepository.save(match);
		predictionService.voidMatchPredictions(saved);
		return MatchResponse.from(saved);
	}

	private Match findMatchOrThrow(String id) {
		return matchRepository.findById(id)
				.orElseThrow(() -> new MatchNotFoundException("Match not found with id: " + id));
	}

	private static void validateDistinctTeams(String teamA, String teamB) {
		if (teamA.equalsIgnoreCase(teamB)) {
			throw new InvalidMatchConfigurationException("Team A and Team B must be different");
		}
	}

	private static void applyTossDetails(
			Match match,
			String teamA,
			String teamB,
			String rawTossWinner,
			TossDecision tossDecision) {
		if (rawTossWinner != null && !rawTossWinner.isBlank()) {
			String tossWinner = rawTossWinner.trim();
			if (!tossWinner.equalsIgnoreCase(teamA) && !tossWinner.equalsIgnoreCase(teamB)) {
				throw new InvalidMatchConfigurationException(
						"Toss winner must be either Team A or Team B");
			}
			match.setTossWinner(tossWinner);
		}

		if (tossDecision != null) {
			if (match.getTossWinner() == null) {
				throw new InvalidMatchConfigurationException(
						"Toss winner is required when toss decision is provided");
			}
			match.setTossDecision(tossDecision);
		}
	}

	/**
	 * Retrieves all matches ordered newest first.
	 *
	 * @return list of match DTOs
	 */
	public List<MatchResponse> getAllMatches() {
		return matchRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"))
				.stream()
				.map(MatchResponse::from)
				.toList();
	}

	/**
	 * Retrieves a single match by its identifier.
	 *
	 * @param id match identifier
	 * @return matching match DTO
	 * @throws MatchNotFoundException if no match exists with the given ID
	 */
	public MatchResponse getMatchById(String id) {
		Match match = matchRepository.findById(id)
				.orElseThrow(() -> new MatchNotFoundException("Match not found with id: " + id));
		return MatchResponse.from(match);
	}

	/**
	 * Retrieves matches filtered by lifecycle status, ordered newest first.
	 *
	 * @param status match lifecycle status
	 * @return matching match DTOs
	 */
	public List<MatchResponse> getMatchesByStatus(MatchStatus status) {
		return matchRepository.findByStatusOrderByCreatedAtDesc(status)
				.stream()
				.map(MatchResponse::from)
				.toList();
	}
}
