package com.krikbuzz.backend.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.UserRepository;
import com.krikbuzz.backend.security.JwtService;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Integration tests for ADMIN-only dashboard overview, match management, and user role endpoints.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AdminAndMatchManagementIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MatchRepository matchRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JwtService jwtService;

	private final List<String> createdMatchIds = new ArrayList<>();
	private final List<String> createdUserIds = new ArrayList<>();

	private String fanToken;
	private String adminToken;

	@BeforeEach
	void setUpUsers() {
		User fan = userRepository.save(new User(
				"fan_dash", "fan-" + UUID.randomUUID() + "@krikbuzz.local",
				passwordEncoder.encode("Pass1234!"), UserRole.FAN));
		User admin = userRepository.save(new User(
				"admin_dash", "admin-" + UUID.randomUUID() + "@krikbuzz.local",
				passwordEncoder.encode("Pass1234!"), UserRole.ADMIN));
		createdUserIds.add(fan.getId());
		createdUserIds.add(admin.getId());

		fanToken = jwtService.generateToken(fan);
		adminToken = jwtService.generateToken(admin);
	}

	@AfterEach
	void cleanUp() {
		if (!createdMatchIds.isEmpty()) {
			matchRepository.deleteAllById(createdMatchIds);
			createdMatchIds.clear();
		}
		if (!createdUserIds.isEmpty()) {
			userRepository.deleteAllById(createdUserIds);
			createdUserIds.clear();
		}
	}

	@Test
	void fanCannotAccessAdminOverviewUsersOrMatchMutations() throws Exception {
		Match match = matchRepository.save(new Match("India", "Australia", "Wankhede", MatchType.T20));
		createdMatchIds.add(match.getId());

		mockMvc.perform(get("/api/admin/overview")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken))
				.andExpect(status().isForbidden());

		mockMvc.perform(get("/api/admin/users")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken))
				.andExpect(status().isForbidden());

		mockMvc.perform(patch("/api/matches/{id}/start", match.getId())
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken))
				.andExpect(status().isForbidden());

		mockMvc.perform(patch("/api/matches/{id}/cancel", match.getId())
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken))
				.andExpect(status().isForbidden());
	}

	@Test
	void adminCanViewOverviewManageUsersAndEditStartOrCancelMatches() throws Exception {
		Match upcoming1 = matchRepository.save(new Match("India", "Australia", "Wankhede", MatchType.T20));
		Match upcoming2 = matchRepository.save(new Match("England", "New Zealand", "Lord's", MatchType.ODI));
		createdMatchIds.add(upcoming1.getId());
		createdMatchIds.add(upcoming2.getId());

		mockMvc.perform(get("/api/admin/overview")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalMatches").isNumber())
				.andExpect(jsonPath("$.totalUsers").isNumber())
				.andExpect(jsonPath("$.recentMatches").isArray());

		// Users list never returns password
		mockMvc.perform(get("/api/admin/users")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].id", hasItem(createdUserIds.get(0))))
				.andExpect(jsonPath("$[0].password").doesNotExist());

		// Promote fan to ADMIN
		mockMvc.perform(patch("/api/admin/users/{id}/role", createdUserIds.get(0))
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"role\": \"ADMIN\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.role").value("ADMIN"));

		// Edit upcoming1
		String updateBody = """
				{
				  "teamA": "India",
				  "teamB": "South Africa",
				  "venue": "Eden Gardens",
				  "matchType": "ODI",
				  "tossWinner": "India",
				  "tossDecision": "BAT"
				}
				""";
		mockMvc.perform(put("/api/matches/{id}", upcoming1.getId())
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(updateBody))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.teamB").value("South Africa"))
				.andExpect(jsonPath("$.venue").value("Eden Gardens"));

		// Start upcoming1 -> LIVE, then editing fails with 409
		mockMvc.perform(patch("/api/matches/{id}/start", upcoming1.getId())
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value(MatchStatus.LIVE.name()));

		mockMvc.perform(put("/api/matches/{id}", upcoming1.getId())
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(updateBody))
				.andExpect(status().isConflict());

		// Cancel upcoming2 -> CANCELLED
		mockMvc.perform(patch("/api/matches/{id}/cancel", upcoming2.getId())
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value(MatchStatus.CANCELLED.name()))
				.andExpect(jsonPath("$.result").value("Match cancelled"));
	}
}
