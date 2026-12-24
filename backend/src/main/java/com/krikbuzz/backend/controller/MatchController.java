package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.CreateMatchRequest;
import com.krikbuzz.backend.dto.MatchResponse;
import com.krikbuzz.backend.dto.UpdateMatchRequest;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.service.MatchService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for match creation and lookup endpoints.
 */
@RestController
@RequestMapping("/api/matches")
public class MatchController {

	private final MatchService matchService;

	public MatchController(MatchService matchService) {
		this.matchService = matchService;
	}

	@PostMapping
	public ResponseEntity<MatchResponse> createMatch(@Valid @RequestBody CreateMatchRequest request) {
		MatchResponse created = matchService.createMatch(request);
		return ResponseEntity.status(HttpStatus.CREATED).body(created);
	}

	@GetMapping
	public ResponseEntity<List<MatchResponse>> getAllMatches() {
		return ResponseEntity.ok(matchService.getAllMatches());
	}

	@GetMapping("/{id}")
	public ResponseEntity<MatchResponse> getMatchById(@PathVariable String id) {
		return ResponseEntity.ok(matchService.getMatchById(id));
	}

	@GetMapping("/status/{status}")
	public ResponseEntity<List<MatchResponse>> getMatchesByStatus(@PathVariable MatchStatus status) {
		return ResponseEntity.ok(matchService.getMatchesByStatus(status));
	}

	@PutMapping("/{id}")
	public ResponseEntity<MatchResponse> updateUpcomingMatch(
			@PathVariable String id,
			@Valid @RequestBody UpdateMatchRequest request) {
		return ResponseEntity.ok(matchService.updateUpcomingMatch(id, request));
	}

	@PatchMapping("/{id}/start")
	public ResponseEntity<MatchResponse> startMatch(@PathVariable String id) {
		return ResponseEntity.ok(matchService.startMatch(id));
	}

	@PatchMapping("/{id}/cancel")
	public ResponseEntity<MatchResponse> cancelMatch(@PathVariable String id) {
		return ResponseEntity.ok(matchService.cancelMatch(id));
	}
}
