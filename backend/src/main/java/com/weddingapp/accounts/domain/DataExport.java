package com.weddingapp.accounts.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One request for "Download my data" (ACC-10).
 *
 * @param readyAt null while the ZIP is still being made
 */
public record DataExport(UUID id, Instant requestedAt, @Nullable Instant readyAt) {

	/** How long the ZIP can be downloaded. */
	public static final Duration KEPT = Duration.ofDays(7);

	public boolean isPreparing() {
		return readyAt == null;
	}

	/** @return null while the ZIP is still being made */
	public @Nullable Instant availableUntil() {
		return readyAt == null ? null : readyAt.plus(KEPT);
	}
}
