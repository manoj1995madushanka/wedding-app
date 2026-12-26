package com.weddingapp.shared;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

/**
 * Creates version 7 UUIDs (RFC 9562, section 5.7). They start with the time, so new rows go to the end of a database
 * index. Java 21 cannot create them by itself.
 */
public final class UuidV7 {

	private static final SecureRandom RANDOM = new SecureRandom();

	private UuidV7() {
	}

	public static UUID create() {
		long timeAndVersion = System.currentTimeMillis() << 16 | 0x7000 | RANDOM.nextInt(0x1000);
		long variant = 0x8000_0000_0000_0000L | RANDOM.nextLong() >>> 2;
		return new UUID(timeAndVersion, variant);
	}

	/** When the id was created. */
	public static Instant timeOf(UUID id) {
		if (id.version() != 7) {
			throw new IllegalArgumentException("Not a version 7 UUID: " + id);
		}
		return Instant.ofEpochMilli(id.getMostSignificantBits() >>> 16);
	}
}
