package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.InningsSummaryResponse;
import com.krikbuzz.backend.service.InningsSummaryService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing AI-generated innings summaries and highlights for a match.
 */
@RestController
@RequestMapping("/api/matches/{matchId}/summaries")
public class InningsSummaryController {

	private final InningsSummaryService inningsSummaryService;

	public InningsSummaryController(InningsSummaryService inningsSummaryService) {
		this.inningsSummaryService = inningsSummaryService;
	}

	@GetMapping
	public ResponseEntity<List<InningsSummaryResponse>> getInningsSummaries(
			@PathVariable String matchId) {
		return ResponseEntity.ok(inningsSummaryService.getSummariesForMatch(matchId));
	}
}
