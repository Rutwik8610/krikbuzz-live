package com.krikbuzz.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

/**
 * MongoDB configuration for Krikbuzz Live.
 *
 * <p>Enables Spring Data MongoDB repositories under {@code com.krikbuzz.backend.repository}
 * while keeping connection settings externalized via Spring Boot properties.
 */
@Configuration
@EnableMongoRepositories(basePackages = "com.krikbuzz.backend.repository")
public class MongoConfig {
}
