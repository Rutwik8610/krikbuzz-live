package com.krikbuzz.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Enables asynchronous execution for non-blocking live commentary generation.
 */
@Configuration
@EnableAsync
public class AsyncConfig {
}
