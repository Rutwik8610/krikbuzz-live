package com.krikbuzz.backend.controller;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.repository.UserRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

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
}
