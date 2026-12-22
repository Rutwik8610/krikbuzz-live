package com.krikbuzz.backend.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Integration tests for {@code /api/health} and frontend CORS configuration.
 */
@SpringBootTest
@AutoConfigureMockMvc
class HealthControllerIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void healthEndpointReturnsUpAndKrikbuzzDatabase() throws Exception {
		mockMvc.perform(get("/api/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"))
				.andExpect(jsonPath("$.database").value("krikbuzz"))
				.andExpect(jsonPath("$.timestamp").isNotEmpty());
	}

	@Test
	void corsPreflightAllowsFrontendOrigin() throws Exception {
		mockMvc.perform(options("/api/health")
						.header("Origin", "http://localhost:5173")
						.header("Access-Control-Request-Method", "GET"))
				.andExpect(status().isOk())
				.andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
	}
}
