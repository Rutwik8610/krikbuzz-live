package com.krikbuzz.backend.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.krikbuzz.backend.config.PredictionPointsProperties;
import com.krikbuzz.backend.dto.RecordDeliveryRequest;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.model.PredictionCategory;
import com.krikbuzz.backend.model.PredictionStatus;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.PredictionRepository;
import com.krikbuzz.backend.repository.UserRepository;
import com.krikbuzz.backend.security.JwtService;
import com.krikbuzz.backend.service.PredictionService;
import com.krikbuzz.backend.service.ScoringService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Integration tests for fan predictions, evaluation, permissions, and leaderboards.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PredictionAndLeaderboardIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MatchRepository matchRepository;

	@Autowired
	private BallRepository ballRepository;

	@Autowired
	private PredictionRepository predictionRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JwtService jwtService;

	@Autowired
	private PredictionService predictionService;

	@Autowired
	private ScoringService scoringService;

	@Autowired
	private PredictionPointsProperties pointsConfig;

	private final List<String> createdMatchIds = new ArrayList<>();
	private final List<String> createdUserIds = new ArrayList<>();

	@AfterEach
	void cleanUp() {
		for (String matchId : createdMatchIds) {
			predictionRepository.deleteAll(predictionRepository.findByMatchId(matchId));
			ballRepository.deleteAll(ballRepository.findByMatchIdOrderBySequenceNumberAsc(matchId));
			matchRepository.deleteById(matchId);
		}
		createdMatchIds.clear();
		for (String userId : createdUserIds) {
			userRepository.deleteById(userId);
		}
		createdUserIds.clear();
	}

	@Test
	void fanCanSubmitPredictionWhileAdminAndAnonymousAreRejected() throws Exception {
		Match match = saveMatch(MatchStatus.UPCOMING, null);
		User fan = saveUser("fan_alpha", UserRole.FAN);
		User admin = saveUser("admin_alpha", UserRole.ADMIN);

		String body = """
				{
				  "category": "MATCH_WINNER",
				  "predictedValue": "India"
				}
				""";

		// Unauthenticated -> 401
		mockMvc.perform(post("/api/matches/{id}/predictions", match.getId())
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
				.andExpect(status().isUnauthorized());

		// ADMIN -> 403
		mockMvc.perform(post("/api/matches/{id}/predictions", match.getId())
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
				.andExpect(status().isForbidden());

		// FAN -> 201
		mockMvc.perform(post("/api/matches/{id}/predictions", match.getId())
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(fan))
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.predictedValue").value("India"))
				.andExpect(jsonPath("$.status").value("PENDING"));

		// Duplicate category -> 409
		mockMvc.perform(post("/api/matches/{id}/predictions", match.getId())
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(fan))
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
				.andExpect(status().isConflict());
	}

	@Test
	void lockedOrPastDeadlineMatchRejectsPrediction() throws Exception {
		Match liveMatch = saveMatch(MatchStatus.LIVE, null);
		Match expiredMatch = saveMatch(MatchStatus.UPCOMING, Instant.now().minusSeconds(120));
		User fan = saveUser("fan_lock", UserRole.FAN);
		String token = "Bearer " + jwtService.generateToken(fan);

		String body = """
				{
				  "category": "MATCH_WINNER",
				  "predictedValue": "Australia"
				}
				""";

		mockMvc.perform(post("/api/matches/{id}/predictions", liveMatch.getId())
				.header(HttpHeaders.AUTHORIZATION, token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
				.andExpect(status().isConflict());

		mockMvc.perform(post("/api/matches/{id}/predictions", expiredMatch.getId())
				.header(HttpHeaders.AUTHORIZATION, token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
				.andExpect(status().isConflict());
	}

	@Test
	void evaluationUpdatesPointsAndLeaderboardsSupportPagination() throws Exception {
		Match match = saveMatch(MatchStatus.UPCOMING, null);
		User fanOne = saveUser("fan_one", UserRole.FAN);
		User fanTwo = saveUser("fan_two", UserRole.FAN);

		mockMvc.perform(post("/api/matches/{id}/predictions", match.getId())
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(fanOne))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"category":"MATCH_WINNER","predictedValue":"India"}
						"""))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/matches/{id}/predictions", match.getId())
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(fanTwo))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"category":"MATCH_WINNER","predictedValue":"Australia"}
						"""))
				.andExpect(status().isCreated());

		match.setStatus(MatchStatus.COMPLETED);
		match.setTeamAScore(175);
		match.setTeamBScore(160);
		matchRepository.save(match);

		predictionService.evaluateMatchPredictions(match);
		// Second invocation must not award duplicate points
		predictionService.evaluateMatchPredictions(match);

		User updatedFanOne = userRepository.findById(fanOne.getId()).orElseThrow();
		assertEquals(pointsConfig.getMatchWinner(), updatedFanOne.getPredictionPoints());
		assertEquals(1, updatedFanOne.getCorrectPredictions());

		var myPreds = predictionRepository.findByMatchIdAndUserIdOrderByCreatedAtAsc(
				match.getId(), fanOne.getId());
		assertEquals(1, myPreds.size());
		assertEquals(PredictionCategory.MATCH_WINNER, myPreds.get(0).getCategory());
		assertEquals(PredictionStatus.WON, myPreds.get(0).getStatus());

		// Match leaderboard page 0 size 1
		mockMvc.perform(get("/api/matches/{id}/leaderboard?page=0&size=1", match.getId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.scope").value("MATCH"))
				.andExpect(jsonPath("$.content", hasSize(1)))
				.andExpect(jsonPath("$.content[0].username").value("fan_one"))
				.andExpect(jsonPath("$.content[0].points").value(pointsConfig.getMatchWinner()))
				.andExpect(jsonPath("$.content[0].rank").value(1))
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.totalPages").value(2));

		// Global leaderboard
		mockMvc.perform(get("/api/leaderboard?page=0&size=10"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.scope").value("GLOBAL"))
				.andExpect(jsonPath("$.content[0].points").isNumber());
	}

	@Test
	void liveBallOverAndInningsPredictionsLifecycleAndSettlement() throws Exception {
		Match match = saveMatch(MatchStatus.LIVE, null);
		User fan = saveUser("fan_live", UserRole.FAN);
		String token = "Bearer " + jwtService.generateToken(fan);

		// Predict Ball #1 runs = 1 (wide), Next Over 1 extras = 1, Next Over 1 runs = 6-10, Innings 1 powerplay = 7
		mockMvc.perform(post("/api/matches/{id}/predictions", match.getId())
				.header(HttpHeaders.AUTHORIZATION, token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"category":"NEXT_BALL_RUNS","predictedValue":"1","targetSequenceNumber":1}
						"""))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/matches/{id}/predictions", match.getId())
				.header(HttpHeaders.AUTHORIZATION, token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"category":"NEXT_OVER_EXTRAS","predictedValue":"1","targetInnings":1,"targetOverNumber":0}
						"""))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/matches/{id}/predictions", match.getId())
				.header(HttpHeaders.AUTHORIZATION, token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"category":"NEXT_OVER_RUNS","predictedValue":"6-10","targetInnings":1,"targetOverNumber":0}
						"""))
				.andExpect(status().isCreated());

		// Record first delivery as a WIDE -> settles Ball #1 and locks Over 1!
		scoringService.recordDelivery(match.getId(), new RecordDeliveryRequest(
				"Rohit Sharma", "Shubman Gill", "Mitchell Starc", 0, 1,
				ExtraType.WIDE, false, null, null, "Wide down leg"));

		// Attempting to predict Over 1 after its first delivery (wide) must fail with 409
		mockMvc.perform(post("/api/matches/{id}/predictions", match.getId())
				.header(HttpHeaders.AUTHORIZATION, token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"category":"NEXT_OVER_SIX","predictedValue":"NO","targetInnings":1,"targetOverNumber":0}
						"""))
				.andExpect(status().isConflict());

		// Record 6 legal balls to complete Over 1 (4 + 1 + 0 + 0 + 2 + 0 = 7 + 1 wide = 8 runs)
		scoringService.recordDelivery(match.getId(), new RecordDeliveryRequest(
				"Rohit Sharma", "Shubman Gill", "Mitchell Starc", 4, 0,
				ExtraType.NONE, false, null, null, "Four"));
		scoringService.recordDelivery(match.getId(), new RecordDeliveryRequest(
				"Rohit Sharma", "Shubman Gill", "Mitchell Starc", 1, 0,
				ExtraType.NONE, false, null, null, "Single"));
		scoringService.recordDelivery(match.getId(), new RecordDeliveryRequest(
				"Shubman Gill", "Rohit Sharma", "Mitchell Starc", 0, 0,
				ExtraType.NONE, false, null, null, "Dot"));
		scoringService.recordDelivery(match.getId(), new RecordDeliveryRequest(
				"Shubman Gill", "Rohit Sharma", "Mitchell Starc", 0, 0,
				ExtraType.NONE, false, null, null, "Dot"));
		scoringService.recordDelivery(match.getId(), new RecordDeliveryRequest(
				"Shubman Gill", "Rohit Sharma", "Mitchell Starc", 2, 0,
				ExtraType.NONE, false, null, null, "Two"));
		scoringService.recordDelivery(match.getId(), new RecordDeliveryRequest(
				"Shubman Gill", "Rohit Sharma", "Mitchell Starc", 0, 0,
				ExtraType.NONE, false, null, null, "Dot"));

		User updatedFan = userRepository.findById(fan.getId()).orElseThrow();
		int expectedPoints = pointsConfig.getNextBallRuns()
				+ pointsConfig.getNextOverExtrasExact()
				+ pointsConfig.getNextOverRunsRange();
		assertEquals(expectedPoints, updatedFan.getPredictionPoints());
		assertEquals(3, updatedFan.getCorrectPredictions());
	}

	private Match saveMatch(MatchStatus status, Instant deadline) {
		Match match = new Match("India", "Australia", "Wankhede", MatchType.T20);
		match.setStatus(status);
		match.setPredictionDeadline(deadline);
		Match saved = matchRepository.save(match);
		createdMatchIds.add(saved.getId());
		return saved;
	}

	private User saveUser(String prefix, UserRole role) {
		String suffix = UUID.randomUUID().toString().substring(0, 6);
		User user = new User(
				prefix + "_" + suffix,
				prefix + "_" + suffix + "@krikbuzz.com",
				passwordEncoder.encode("Password123!"),
				role);
		if ("fan_one".equals(prefix)) {
			user.setUsername("fan_one");
		}
		User saved = userRepository.save(user);
		createdUserIds.add(saved.getId());
		return saved;
	}
}
