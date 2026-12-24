package com.krikbuzz.backend.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.security.JwtService;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Integration tests for {@code /api/matches} endpoints.
 */
@SpringBootTest
@AutoConfigureMockMvc
class MatchControllerIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MatchRepository matchRepository;

	@Autowired
	private JwtService jwtService;

	private final List<String> createdMatchIds = new ArrayList<>();
	private String adminToken;

	@BeforeEach
	void setUpAdminToken() {
		User admin = new User("admin", "admin@krikbuzz.local", "$2a$10$hash", UserRole.ADMIN);
		admin.setId("admin-1");
		adminToken = jwtService.generateToken(admin);
	}

	@AfterEach
	void cleanUp() {
		if (!createdMatchIds.isEmpty()) {
			matchRepository.deleteAllById(createdMatchIds);
			createdMatchIds.clear();
		}
	}

	@Test
	void createMatchGetAllGetByIdAndFilterByStatusWorkEndToEnd() throws Exception {
		String body = """
				{
				  "teamA": "India",
				  "teamB": "Australia",
				  "venue": "Wankhede Stadium",
				  "matchType": "T20"
				}
				""";

		MvcResult createResult = mockMvc.perform(post("/api/matches")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.teamA").value("India"))
				.andExpect(jsonPath("$.teamB").value("Australia"))
				.andExpect(jsonPath("$.venue").value("Wankhede Stadium"))
				.andExpect(jsonPath("$.matchType").value("T20"))
				.andExpect(jsonPath("$.status").value("UPCOMING"))
				.andExpect(jsonPath("$.currentInnings").value(1))
				.andReturn();

		String responseJson = createResult.getResponse().getContentAsString();
		String createdId = responseJson.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");
		createdMatchIds.add(createdId);

		mockMvc.perform(get("/api/matches"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].id", hasItem(createdId)));

		mockMvc.perform(get("/api/matches/{id}", createdId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(createdId))
				.andExpect(jsonPath("$.teamA").value("India"));

		Match liveMatch = new Match("England", "New Zealand", "Lord's", MatchType.ODI);
		liveMatch.setStatus(MatchStatus.LIVE);
		String liveId = matchRepository.save(liveMatch).getId();
		createdMatchIds.add(liveId);

		mockMvc.perform(get("/api/matches/status/LIVE"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].id", hasItem(liveId)));
	}

	@Test
	void createMatchReturnsBadRequestForSameTeam() throws Exception {
		String body = """
				{
				  "teamA": "India",
				  "teamB": "india",
				  "venue": "MCG",
				  "matchType": "ODI"
				}
				""";

		mockMvc.perform(post("/api/matches")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("Team A and Team B must be different"));
	}

	@Test
	void createMatchReturnsBadRequestForInvalidInput() throws Exception {
		String body = """
				{
				  "teamA": "",
				  "teamB": "A",
				  "venue": " ",
				  "matchType": null
				}
				""";

		mockMvc.perform(post("/api/matches")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors.teamA").isNotEmpty())
				.andExpect(jsonPath("$.fieldErrors.teamB").isNotEmpty())
				.andExpect(jsonPath("$.fieldErrors.venue").isNotEmpty())
				.andExpect(jsonPath("$.fieldErrors.matchType").isNotEmpty());
	}

	@Test
	void getMatchByIdReturnsNotFoundWhenMissing() throws Exception {
		mockMvc.perform(get("/api/matches/{id}", "non-existent-id"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));
	}

	@Test
	void getMatchesByStatusReturnsBadRequestForInvalidStatus() throws Exception {
		mockMvc.perform(get("/api/matches/status/INVALID_STATUS"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));
	}
}
