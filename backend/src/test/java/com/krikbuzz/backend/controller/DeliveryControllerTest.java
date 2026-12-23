package com.krikbuzz.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.RecordDeliveryRequest;
import com.krikbuzz.backend.exception.GlobalExceptionHandler;
import com.krikbuzz.backend.exception.InvalidDeliveryException;
import com.krikbuzz.backend.exception.MatchCompletedException;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.service.ScoringService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Unit tests for {@link DeliveryController}.
 */
@ExtendWith(MockitoExtension.class)
class DeliveryControllerTest {

	@Mock
	private ScoringService scoringService;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.standaloneSetup(new DeliveryController(scoringService))
				.setControllerAdvice(new GlobalExceptionHandler())
				.build();
	}

	@Test
	void recordDeliveryReturnsCreated() throws Exception {
		BallResponse response = new BallResponse(
				"b-1", "m-1", 1, 0, 1, 1L, "Rohit", "Starc", 4, 0,
				ExtraType.NONE, false, null, "Four!", Instant.now());
		when(scoringService.recordDelivery(eq("m-1"), any(RecordDeliveryRequest.class))).thenReturn(response);

		String body = """
				{
				  "batsman": "Rohit",
				  "bowler": "Starc",
				  "runsScored": 4,
				  "extras": 0,
				  "extraType": "NONE",
				  "isWicket": false,
				  "commentary": "Four!"
				}
				""";

		mockMvc.perform(post("/api/matches/m-1/deliveries")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value("b-1"))
				.andExpect(jsonPath("$.sequenceNumber").value(1))
				.andExpect(jsonPath("$.runsScored").value(4));
	}

	@Test
	void recordDeliveryReturnsBadRequestForValidationFailure() throws Exception {
		String body = """
				{
				  "batsman": "",
				  "bowler": "A",
				  "runsScored": 9,
				  "extras": -1,
				  "extraType": null,
				  "isWicket": false
				}
				""";

		mockMvc.perform(post("/api/matches/m-1/deliveries")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors.batsman").isNotEmpty())
				.andExpect(jsonPath("$.fieldErrors.bowler").isNotEmpty());
	}

	@Test
	void recordDeliveryMapsCompletedAndNotFoundExceptions() throws Exception {
		when(scoringService.recordDelivery(eq("m-done"), any(RecordDeliveryRequest.class)))
				.thenThrow(new MatchCompletedException("Cannot record delivery for a completed match"));
		when(scoringService.recordDelivery(eq("m-missing"), any(RecordDeliveryRequest.class)))
				.thenThrow(new MatchNotFoundException("Match not found"));

		String body = """
				{
				  "batsman": "Rohit",
				  "bowler": "Starc",
				  "runsScored": 1,
				  "extras": 0,
				  "extraType": "NONE",
				  "isWicket": false
				}
				""";

		mockMvc.perform(post("/api/matches/m-done/deliveries")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isConflict());

		mockMvc.perform(post("/api/matches/m-missing/deliveries")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isNotFound());
	}

	@Test
	void getDeliveriesAndInningsDeliveriesDelegateToService() throws Exception {
		BallResponse ball = new BallResponse(
				"b-1", "m-1", 1, 0, 1, 1L, "Rohit", "Starc", 1, 0,
				ExtraType.NONE, false, null, null, Instant.now());
		when(scoringService.getDeliveriesByMatch("m-1")).thenReturn(List.of(ball));
		when(scoringService.getDeliveriesByMatchAndInnings("m-1", 1)).thenReturn(List.of(ball));
		when(scoringService.getDeliveriesByMatchAndInnings("m-1", 5))
				.thenThrow(new InvalidDeliveryException("Innings must be between 1 and 4"));

		mockMvc.perform(get("/api/matches/m-1/deliveries"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value("b-1"));

		mockMvc.perform(get("/api/matches/m-1/innings/1/deliveries"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].innings").value(1));

		mockMvc.perform(get("/api/matches/m-1/innings/5/deliveries"))
				.andExpect(status().isBadRequest());
	}
}
