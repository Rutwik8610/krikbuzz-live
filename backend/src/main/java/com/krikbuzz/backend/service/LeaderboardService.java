package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.LeaderboardEntryResponse;
import com.krikbuzz.backend.dto.LeaderboardPageResponse;
import com.krikbuzz.backend.exception.InvalidMatchConfigurationException;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.model.Prediction;
import com.krikbuzz.backend.model.PredictionStatus;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.PredictionRepository;
import com.krikbuzz.backend.repository.UserRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

/**
 * Service providing paginated global and match-specific fan prediction leaderboards.
 */
@Service
public class LeaderboardService {

	private final UserRepository userRepository;
	private final PredictionRepository predictionRepository;
	private final MatchRepository matchRepository;

	public LeaderboardService(
			UserRepository userRepository,
			PredictionRepository predictionRepository,
			MatchRepository matchRepository) {
		this.userRepository = userRepository;
		this.predictionRepository = predictionRepository;
		this.matchRepository = matchRepository;
	}

	/**
	 * Returns the paginated global fan leaderboard ranked by total prediction points.
	 */
	public LeaderboardPageResponse getGlobalLeaderboard(int page, int size) {
		validatePagination(page, size);
		Page<User> userPage = userRepository
				.findByRoleOrderByPredictionPointsDescCorrectPredictionsDescUsernameAsc(
						UserRole.FAN, PageRequest.of(page, size));

		List<User> users = userPage.getContent();
		List<LeaderboardEntryResponse> entries = new ArrayList<>(users.size());
		for (int i = 0; i < users.size(); i++) {
			User user = users.get(i);
			int rank = (page * size) + i + 1;
			entries.add(new LeaderboardEntryResponse(
					rank,
					user.getId(),
					user.getUsername(),
					user.getPredictionPoints(),
					user.getCorrectPredictions(),
					user.getTotalPredictions()));
		}

		return new LeaderboardPageResponse(
				"GLOBAL",
				null,
				entries,
				userPage.getNumber(),
				userPage.getSize(),
				userPage.getTotalElements(),
				userPage.getTotalPages());
	}

	/**
	 * Returns the paginated match-specific fan leaderboard ranked by points earned in that match.
	 */
	public LeaderboardPageResponse getMatchLeaderboard(String matchId, int page, int size) {
		validatePagination(page, size);
		if (!matchRepository.existsById(matchId)) {
			throw new MatchNotFoundException("Match not found with id: " + matchId);
		}

		List<Prediction> predictions = predictionRepository.findByMatchId(matchId);
		Map<String, MatchUserAggregate> aggregates = new LinkedHashMap<>();
		for (Prediction prediction : predictions) {
			MatchUserAggregate agg = aggregates.computeIfAbsent(
					prediction.getUserId(),
					id -> new MatchUserAggregate(id, prediction.getUsername()));
			agg.totalPredictions++;
			agg.points += prediction.getPointsAwarded();
			if (prediction.getStatus() == PredictionStatus.WON
					|| prediction.getStatus() == PredictionStatus.PARTIAL) {
				agg.correctPredictions++;
			}
		}

		List<MatchUserAggregate> sorted = aggregates.values().stream()
				.sorted(Comparator.comparingInt(MatchUserAggregate::points).reversed()
						.thenComparing(Comparator.comparingInt(MatchUserAggregate::correctPredictions).reversed())
						.thenComparing(MatchUserAggregate::username, String.CASE_INSENSITIVE_ORDER))
				.toList();

		long totalElements = sorted.size();
		int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
		int fromIndex = Math.min(page * size, sorted.size());
		int toIndex = Math.min(fromIndex + size, sorted.size());

		List<LeaderboardEntryResponse> entries = new ArrayList<>();
		for (int i = fromIndex; i < toIndex; i++) {
			MatchUserAggregate agg = sorted.get(i);
			entries.add(new LeaderboardEntryResponse(
					i + 1,
					agg.userId,
					agg.username,
					agg.points,
					agg.correctPredictions,
					agg.totalPredictions));
		}

		return new LeaderboardPageResponse(
				"MATCH",
				matchId,
				entries,
				page,
				size,
				totalElements,
				totalPages);
	}

	private static void validatePagination(int page, int size) {
		if (page < 0) {
			throw new InvalidMatchConfigurationException("Page index must be 0 or greater");
		}
		if (size < 1 || size > 100) {
			throw new InvalidMatchConfigurationException("Page size must be between 1 and 100");
		}
	}

	private static final class MatchUserAggregate {
		private final String userId;
		private final String username;
		private int points;
		private int correctPredictions;
		private int totalPredictions;

		private MatchUserAggregate(String userId, String username) {
			this.userId = userId;
			this.username = username;
		}

		private int points() {
			return points;
		}

		private int correctPredictions() {
			return correctPredictions;
		}

		private String username() {
			return username;
		}
	}
}
