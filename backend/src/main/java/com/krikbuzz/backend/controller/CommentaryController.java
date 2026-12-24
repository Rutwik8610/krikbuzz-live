package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.CommentaryResponse;
import com.krikbuzz.backend.service.LiveCommentaryService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for retrieving persisted live delivery commentary for a match.
 */
@RestController
@RequestMapping("/api/matches/{matchId}/commentary")
public class CommentaryController {

	private final LiveCommentaryService liveCommentaryService;

	public CommentaryController(LiveCommentaryService liveCommentaryService) {
		this.liveCommentaryService = liveCommentaryService;
	}

	@GetMapping
	public ResponseEntity<List<CommentaryResponse>> getMatchCommentary(@PathVariable String matchId) {
		return ResponseEntity.ok(liveCommentaryService.getCommentaryForMatch(matchId));
	}
}
