package com.krikbuzz.backend.controller;

import java.time.Instant;
import java.util.Map;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Health-check endpoint reporting API and MongoDB connectivity status.
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

	private final MongoTemplate mongoTemplate;

	public HealthController(MongoTemplate mongoTemplate) {
		this.mongoTemplate = mongoTemplate;
	}

	@GetMapping
	public ResponseEntity<Map<String, Object>> health() {
		try {
			Document ping = mongoTemplate.executeCommand(new Document("ping", 1));
			Number ok = ping.get("ok", Number.class);
			boolean isUp = ok != null && ok.doubleValue() == 1.0;

			if (!isUp) {
				return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
						.body(Map.of(
								"status", "DOWN",
								"database", mongoTemplate.getDb().getName(),
								"timestamp", Instant.now().toString()));
			}

			return ResponseEntity.ok(Map.of(
					"status", "UP",
					"database", mongoTemplate.getDb().getName(),
					"timestamp", Instant.now().toString()));
		} catch (Exception ex) {
			return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
					.body(Map.of(
							"status", "DOWN",
							"timestamp", Instant.now().toString()));
		}
	}
}
