package com.krikbuzz.backend.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.security.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Integration tests for {@code /api/matches/{matchId}/deliveries} endpoints.
 */
@SpringBootTest
@AutoConfigureMockMvc
class DeliveryControllerIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MatchRepository matchRepository;

	@Autowired
	private BallRepository ballRepository;

	@Autowired
	private JwtService jwtService;

	private String createdMatchId;
	private String adminToken;

	@BeforeEach
	void setUpAdminToken() {
		User admin = new User("admin", "admin@krikbuzz.local", "$2a$10$hash", UserRole.ADMIN);
		admin.setId("admin-1");
		adminToken = jwtService.generateToken(admin);
	}

	@AfterEach
	void cleanUp() {
		if (createdMatchId != null) {
			ballRepository.deleteAll(ballRepository.findByMatchIdOrderBySequenceNumberAsc(createdMatchId));
			matchRepository.deleteById(createdMatchId);
			createdMatchId = null;
		}
	}

	@Test
	void recordAndFetchDeliveriesAcrossInningsEndToEnd() throws Exception {
		Match match = matchRepository.save(new Match("India", "Australia", "Wankhede", MatchType.T20));
		createdMatchId = match.getId();

		String firstDelivery = """
				{
				  "batsman": "Rohit Sharma",
				  "bowler": "Mitchell Starc",
				  "runsScored": 6,
				  "extras": 0,
				  "extraType": "NONE",
				  "isWicket": false,
				  "commentary": "Pulled over deep square leg!"
				}
				""";

		mockMvc.perform(post("/api/matches/{matchId}/deliveries", createdMatchId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(firstDelivery))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.matchId").value(createdMatchId))
				.andExpect(jsonPath("$.innings").value(1))
				.andExpect(jsonPath("$.sequenceNumber").value(1))
				.andExpect(jsonPath("$.runsScored").value(6));

		Match updated = matchRepository.findById(createdMatchId).orElseThrow();
		updated.setCurrentInnings(2);
		matchRepository.save(updated);

		String secondInningsDelivery = """
				{
				  "batsman": "Travis Head",
				  "bowler": "Jasprit Bumrah",
				  "runsScored": 0,
				  "extras": 1,
				  "extraType": "WIDE",
				  "isWicket": false,
				  "commentary": "Down the leg side"
				}
				""";

		mockMvc.perform(post("/api/matches/{matchId}/deliveries", createdMatchId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(secondInningsDelivery))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.innings").value(2))
				.andExpect(jsonPath("$.sequenceNumber").value(2))
				.andExpect(jsonPath("$.extraType").value("WIDE"));

		mockMvc.perform(get("/api/matches/{matchId}/deliveries", createdMatchId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].sequenceNumber").value(1))
				.andExpect(jsonPath("$[1].sequenceNumber").value(2));

		mockMvc.perform(get("/api/matches/{matchId}/innings/1/deliveries", createdMatchId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].innings").value(1));

		mockMvc.perform(get("/api/matches/{matchId}/innings/2/deliveries", createdMatchId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].innings").value(2));
	}

	@Test
	void returnsNotFoundForUnknownMatchAndBadRequestForInvalidInnings() throws Exception {
		mockMvc.perform(get("/api/matches/unknown-match/deliveries"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));

		Match match = matchRepository.save(new Match("England", "New Zealand", "Lord's", MatchType.ODI));
		createdMatchId = match.getId();

		mockMvc.perform(get("/api/matches/{matchId}/innings/0/deliveries", createdMatchId))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));

		match.setStatus(MatchStatus.COMPLETED);
		matchRepository.save(match);

		String delivery = """
				{
				  "batsman": "Joe Root",
				  "bowler": "Trent Boult",
				  "runsScored": 1,
				  "extras": 0,
				  "extraType": "NONE",
				  "isWicket": false
				}
				""";

		mockMvc.perform(post("/api/matches/{matchId}/deliveries", createdMatchId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(delivery))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));
	}
}
