package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.PredictionOptionsResponse;
import com.krikbuzz.backend.dto.PredictionResponse;
import com.krikbuzz.backend.dto.SubmitPredictionRequest;
import com.krikbuzz.backend.service.PredictionService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for fan match predictions and prediction options.
 */
@RestController
@RequestMapping("/api/matches/{matchId}/predictions")
public class PredictionController {

	private final PredictionService predictionService;

	public PredictionController(PredictionService predictionService) {
		this.predictionService = predictionService;
	}

	@GetMapping("/options")
	public ResponseEntity<PredictionOptionsResponse> getPredictionOptions(
			@PathVariable String matchId) {
		return ResponseEntity.ok(predictionService.getPredictionOptions(matchId));
	}

	@PostMapping
	@PreAuthorize("hasRole('FAN')")
	public ResponseEntity<PredictionResponse> submitPrediction(
			@PathVariable String matchId,
			@Valid @RequestBody SubmitPredictionRequest request,
			Authentication authentication) {
		PredictionResponse created = predictionService.submitPrediction(
				matchId, authentication.getName(), request);
		return ResponseEntity.status(HttpStatus.CREATED).body(created);
	}

	@GetMapping("/me")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<List<PredictionResponse>> getMyPredictions(
			@PathVariable String matchId,
			Authentication authentication) {
		return ResponseEntity.ok(
				predictionService.getUserPredictionsForMatch(matchId, authentication.getName()));
	}
}
