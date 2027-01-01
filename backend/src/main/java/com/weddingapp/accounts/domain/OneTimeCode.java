package com.weddingapp.accounts.domain;

import com.weddingapp.shared.KeyedHash;
import com.weddingapp.shared.UuidV7;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Six digits, which show that a person can read messages to a phone number or email address (ACC-3). Only the hash is
 * kept.
 */
public record OneTimeCode(UUID id, byte[] hash, Instant createdAt, Instant expiresAt, int wrongTries) {

	private static final Duration LIFETIME = Duration.ofMinutes(5);
	private static final int MOST_WRONG_TRIES = 5;

	/** Time to fill in the rest of a form after the code was right. */
	private static final Duration LIFETIME_ONCE_CONFIRMED = Duration.ofMinutes(30);

	public static OneTimeCode create(String digits, KeyedHash hashes, Instant now) {
		UUID id = UuidV7.create();
		return new OneTimeCode(id, hash(id, digits, hashes), now, now.plus(LIFETIME), 0);
	}

	public boolean isOpen(Instant now) {
		return now.isBefore(expiresAt) && wrongTries < MOST_WRONG_TRIES;
	}

	public boolean matches(String digits, KeyedHash hashes) {
		return MessageDigest.isEqual(hash, hash(id, digits, hashes));
	}

	public OneTimeCode afterWrongTry() {
		return new OneTimeCode(id, hash, createdAt, expiresAt, wrongTries + 1);
	}

	/** Counted from when it was sent, so confirming it again and again does not keep it open. */
	public OneTimeCode confirmed() {
		return new OneTimeCode(id, hash, createdAt, createdAt.plus(LIFETIME_ONCE_CONFIRMED), wrongTries);
	}

	public OneTimeCode used(Instant now) {
		return new OneTimeCode(id, hash, createdAt, now, wrongTries);
	}

	/** The id makes the hash of the same digits different each time. */
	private static byte[] hash(UUID id, String digits, KeyedHash hashes) {
		return hashes.of("one-time code " + id, digits);
	}
}
