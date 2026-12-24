package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.ChatMessageResponse;
import com.krikbuzz.backend.dto.SendChatMessageRequest;
import com.krikbuzz.backend.service.ChatService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for retrieving and posting match fan chat messages.
 */
@RestController
@RequestMapping("/api/matches/{matchId}/chat")
public class ChatController {

	private final ChatService chatService;

	public ChatController(ChatService chatService) {
		this.chatService = chatService;
	}

	@GetMapping
	public ResponseEntity<List<ChatMessageResponse>> getChatHistory(@PathVariable String matchId) {
		return ResponseEntity.ok(chatService.getChatHistory(matchId));
	}

	@PostMapping
	public ResponseEntity<ChatMessageResponse> sendMessage(
			@PathVariable String matchId,
			@Valid @RequestBody SendChatMessageRequest request,
			Authentication authentication) {
		ChatMessageResponse created = chatService.sendMessage(matchId, authentication.getName(), request);
		return ResponseEntity.status(HttpStatus.CREATED).body(created);
	}
}
