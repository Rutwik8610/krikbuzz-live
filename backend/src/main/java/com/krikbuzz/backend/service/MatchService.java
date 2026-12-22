package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.CreateMatchRequest;
import com.krikbuzz.backend.dto.MatchResponse;
import com.krikbuzz.backend.exception.InvalidMatchConfigurationException;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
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

	public MatchService(MatchRepository matchRepository) {
		this.matchRepository = matchRepository;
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

		if (teamA.equalsIgnoreCase(teamB)) {
			throw new InvalidMatchConfigurationException("Team A and Team B must be different");
		}

		Match match = new Match(teamA, teamB, venue, request.matchType());

		if (request.tossWinner() != null && !request.tossWinner().isBlank()) {
			String tossWinner = request.tossWinner().trim();
			if (!tossWinner.equalsIgnoreCase(teamA) && !tossWinner.equalsIgnoreCase(teamB)) {
				throw new InvalidMatchConfigurationException(
						"Toss winner must be either Team A or Team B");
			}
			match.setTossWinner(tossWinner);
		}

		if (request.tossDecision() != null) {
			if (match.getTossWinner() == null) {
				throw new InvalidMatchConfigurationException(
						"Toss winner is required when toss decision is provided");
			}
			match.setTossDecision(request.tossDecision());
		}

		Match saved = matchRepository.save(match);
		return MatchResponse.from(saved);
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
