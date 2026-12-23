package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.RecordDeliveryRequest;
import com.krikbuzz.backend.service.ScoringService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for recording and retrieving ball-by-ball deliveries for a match.
 */
@RestController
@RequestMapping("/api/matches/{matchId}")
public class DeliveryController {

	private final ScoringService scoringService;

	public DeliveryController(ScoringService scoringService) {
		this.scoringService = scoringService;
	}

	@PostMapping("/deliveries")
	public ResponseEntity<BallResponse> recordDelivery(
			@PathVariable String matchId,
			@Valid @RequestBody RecordDeliveryRequest request) {
		BallResponse recorded = scoringService.recordDelivery(matchId, request);
		return ResponseEntity.status(HttpStatus.CREATED).body(recorded);
	}

	@GetMapping("/deliveries")
	public ResponseEntity<List<BallResponse>> getDeliveries(@PathVariable String matchId) {
		return ResponseEntity.ok(scoringService.getDeliveriesByMatch(matchId));
	}

	@GetMapping("/innings/{innings}/deliveries")
	public ResponseEntity<List<BallResponse>> getDeliveriesByInnings(
			@PathVariable String matchId,
			@PathVariable int innings) {
		return ResponseEntity.ok(scoringService.getDeliveriesByMatchAndInnings(matchId, innings));
	}
}
