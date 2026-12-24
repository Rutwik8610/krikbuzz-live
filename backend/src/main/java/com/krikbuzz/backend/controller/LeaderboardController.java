package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.LeaderboardPageResponse;
import com.krikbuzz.backend.service.LeaderboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for global and match-specific fan prediction leaderboards.
 */
@RestController
public class LeaderboardController {

	private final LeaderboardService leaderboardService;

	public LeaderboardController(LeaderboardService leaderboardService) {
		this.leaderboardService = leaderboardService;
	}

	@GetMapping("/api/leaderboard")
	public ResponseEntity<LeaderboardPageResponse> getGlobalLeaderboard(
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size) {
		return ResponseEntity.ok(leaderboardService.getGlobalLeaderboard(page, size));
	}

	@GetMapping("/api/matches/{matchId}/leaderboard")
	public ResponseEntity<LeaderboardPageResponse> getMatchLeaderboard(
			@PathVariable String matchId,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size) {
		return ResponseEntity.ok(leaderboardService.getMatchLeaderboard(matchId, page, size));
	}
}
