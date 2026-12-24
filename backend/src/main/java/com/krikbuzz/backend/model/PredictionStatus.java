package com.krikbuzz.backend.model;

/**
 * Lifecycle evaluation status of a fan prediction.
 */
public enum PredictionStatus {
	PENDING,
	WON,
	PARTIAL,
	LOST,
	VOID
}
