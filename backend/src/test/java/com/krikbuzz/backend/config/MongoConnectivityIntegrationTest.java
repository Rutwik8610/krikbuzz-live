package com.krikbuzz.backend.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * Integration test verifying Spring Data MongoDB configuration and server connectivity
 * without creating collections or inserting sample data.
 */
@SpringBootTest
class MongoConnectivityIntegrationTest {

	@Autowired
	private MongoTemplate mongoTemplate;

	@Test
	void connectsToConfiguredKrikbuzzDatabase() {
		assertNotNull(mongoTemplate, "MongoTemplate should be configured");
		assertEquals("krikbuzz", mongoTemplate.getDb().getName());

		Document pingResult = mongoTemplate.executeCommand(new Document("ping", 1));
		assertNotNull(pingResult, "Ping command should return a response");
		Number ok = pingResult.get("ok", Number.class);
		assertNotNull(ok, "Ping response should include 'ok' status");
		assertEquals(1.0, ok.doubleValue(), 0.0001);
	}

}
