package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.AskMatchRequest;
import com.krikbuzz.backend.dto.AskMatchResponse;
import com.krikbuzz.backend.service.MatchAiService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for AI-powered "Ask the Match" queries.
 */
@RestController
@RequestMapping("/api/matches/{matchId}")
public class MatchAiController {

	private final MatchAiService matchAiService;

	public MatchAiController(MatchAiService matchAiService) {
		this.matchAiService = matchAiService;
	}

	@PostMapping("/ask")
	public ResponseEntity<AskMatchResponse> askMatch(
			@PathVariable String matchId,
			@Valid @RequestBody AskMatchRequest request,
			Authentication authentication,
			HttpServletRequest httpRequest) {
		String callerKey = authentication != null
				&& authentication.isAuthenticated()
				&& !(authentication instanceof AnonymousAuthenticationToken)
				? authentication.getName()
				: httpRequest.getRemoteAddr();
		return ResponseEntity.ok(matchAiService.askMatch(matchId, callerKey, request));
	}
}
