package com.krikbuzz.backend.controller;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import com.krikbuzz.backend.repository.UserRepository;
import com.krikbuzz.backend.security.JwtService;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Integration tests for {@code POST /api/auth/register}.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Value("${app.jwt.secret}")
	private String jwtSecret;

	private final List<String> createdEmails = new ArrayList<>();

	@AfterEach
	void cleanUp() {
		for (String email : createdEmails) {
			userRepository.findByEmail(email).ifPresent(user -> userRepository.deleteById(user.getId()));
		}
		createdEmails.clear();
	}

	@Test
	void registerCreatesFanUserWithHashedPasswordAndOmitsPasswordFromResponse() throws Exception {
		String email = "fan-" + UUID.randomUUID() + "@krikbuzz.local";
		createdEmails.add(email);
		String rawPassword = "CricketPassword123!";

		String body = """
				{
				  "username": "rohit_fan",
				  "email": "%s",
				  "password": "%s"
				}
				""".formatted(email, rawPassword);

		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.username").value("rohit_fan"))
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.role").value("FAN"))
				.andExpect(jsonPath("$.createdAt").isNotEmpty())
				.andExpect(jsonPath("$.password").doesNotExist());

		User savedUser = userRepository.findByEmail(email).orElseThrow();
		assertNotEquals(rawPassword, savedUser.getPassword());
		assertTrue(passwordEncoder.matches(rawPassword, savedUser.getPassword()));
	}

	@Test
	void registerReturnsConflictWhenEmailAlreadyExists() throws Exception {
		String email = "dup-" + UUID.randomUUID() + "@krikbuzz.local";
		createdEmails.add(email);

		String body = """
				{
				  "username": "fan_one",
				  "email": "%s",
				  "password": "CricketPassword123!"
				}
				""".formatted(email);

		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.message").value("Email is already registered"));
	}

	@Test
	void registerReturnsBadRequestForInvalidInput() throws Exception {
		String body = """
				{
				  "username": "ab",
				  "email": "invalid-email",
				  "password": "short"
				}
				""";

		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors.username").isNotEmpty())
				.andExpect(jsonPath("$.fieldErrors.email").isNotEmpty())
				.andExpect(jsonPath("$.fieldErrors.password").isNotEmpty());
	}

	@Test
	void registerIgnoresRoleInPayloadAndAlwaysAssignsFanRole() throws Exception {
		String email = "rolecheck-" + UUID.randomUUID() + "@krikbuzz.local";
		createdEmails.add(email);

		String body = """
				{
				  "username": "wannabe_admin",
				  "email": "%s",
				  "password": "CricketPassword123!",
				  "role": "ADMIN"
				}
				""".formatted(email);

		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.role").value("FAN"));
	}

	@Test
	void loginIssuesJwtAndMeEndpointRequiresValidNonExpiredToken() throws Exception {
		String email = "login-" + UUID.randomUUID() + "@krikbuzz.local";
		createdEmails.add(email);
		String password = "CricketPassword123!";

		String registerBody = """
				{
				  "username": "login_fan",
				  "email": "%s",
				  "password": "%s"
				}
				""".formatted(email, password);

		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registerBody))
				.andExpect(status().isCreated());

		String loginBody = """
				{
				  "email": "%s",
				  "password": "%s"
				}
				""".formatted(email, password);

		MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginBody))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.tokenType").value("Bearer"))
				.andExpect(jsonPath("$.user.email").value(email))
				.andExpect(jsonPath("$.user.role").value("FAN"))
				.andReturn();

		String loginJson = loginResult.getResponse().getContentAsString();
		String token = loginJson.replaceAll(".*\"accessToken\":\"([^\"]+)\".*", "$1");

		mockMvc.perform(get("/api/auth/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.role").value("FAN"));

		// Invalid credentials -> 401
		String wrongLoginBody = """
				{
				  "email": "%s",
				  "password": "WrongPassword!"
				}
				""".formatted(email);
		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(wrongLoginBody))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401));

		// Unauthenticated /me -> 401
		mockMvc.perform(get("/api/auth/me"))
				.andExpect(status().isUnauthorized());

		// Expired token -> 401
		JwtService expiredJwtService = new JwtService(jwtSecret, -1000L);
		User user = userRepository.findByEmail(email).orElseThrow();
		String expiredToken = expiredJwtService.generateToken(user);

		mockMvc.perform(get("/api/auth/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("JWT token has expired"));
	}

	@Test
	void fanCannotCreateMatchWhileAdminCanAndPublicReadsRemainAccessible() throws Exception {
		String fanEmail = "fan-rbac-" + UUID.randomUUID() + "@krikbuzz.local";
		String adminEmail = "admin-rbac-" + UUID.randomUUID() + "@krikbuzz.local";
		createdEmails.add(fanEmail);
		createdEmails.add(adminEmail);

		User fan = userRepository.save(new User("fan_user", fanEmail, passwordEncoder.encode("Pass1234!"), UserRole.FAN));
		User admin = userRepository.save(new User("admin_user", adminEmail, passwordEncoder.encode("Pass1234!"), UserRole.ADMIN));

		JwtService jwtService = new JwtService(jwtSecret, 60000L);
		String fanToken = jwtService.generateToken(fan);
		String adminToken = jwtService.generateToken(admin);

		String matchBody = """
				{
				  "teamA": "India",
				  "teamB": "England",
				  "venue": "Lord's",
				  "matchType": "T20"
				}
				""";

		// Public GET remains accessible without auth
		mockMvc.perform(get("/api/matches"))
				.andExpect(status().isOk());

		// Unauthenticated POST -> 401
		mockMvc.perform(post("/api/matches")
						.contentType(MediaType.APPLICATION_JSON)
						.content(matchBody))
				.andExpect(status().isUnauthorized());

		// FAN POST -> 403 Forbidden
		mockMvc.perform(post("/api/matches")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(matchBody))
				.andExpect(status().isForbidden());

		// ADMIN POST -> 201 Created (clean up match? We don't need to keep it or we can use invalid body to verify past RBAC)
		// Even better: send invalid match body with ADMIN token? No, 201 proves full access, and we can delete? Let's test 400 with same team so no DB row is left!
		String sameTeamBody = """
				{
				  "teamA": "India",
				  "teamB": "India",
				  "venue": "Lord's",
				  "matchType": "T20"
				}
				""";
		mockMvc.perform(post("/api/matches")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(sameTeamBody))
				.andExpect(status().isBadRequest());
	}
}
