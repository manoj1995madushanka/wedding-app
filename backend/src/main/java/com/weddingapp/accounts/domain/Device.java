package com.weddingapp.accounts.domain;

import com.weddingapp.shared.AccountId;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * A browser in which a person confirmed a one-time code for their account (ACC-6). It has at most one session, and stays
 * known after that ends.
 *
 * @param browser such as {@code Chrome}, or null if nobody knows
 * @param system such as {@code Android}, or null if nobody knows
 * @param secondFactorAt when an administrator entered the code of their app in this session, or null
 */
public record Device(DeviceId id, AccountId account, @Nullable String browser, @Nullable String system,
		Instant loggedInAt, @Nullable Instant secondFactorAt) {

	/** Counted from the login, however often the person comes back (ACC-7). */
	public static final Duration SESSION_LIFETIME = Duration.ofDays(30);

	/** Counted from the last login. After that the device is new again. */
	public static final Duration KNOWN_FOR = Duration.ofDays(365);

	/** Counted from the code, also while the administrator is working (ACC-17). */
	public static final Duration SECOND_FACTOR_LASTS = Duration.ofHours(12);

	public boolean hasSecondFactor(Instant now) {
		return secondFactorAt != null && now.isBefore(secondFactorAt.plus(SECOND_FACTOR_LASTS));
	}

	public boolean isKnown(Instant now) {
		return now.isBefore(loggedInAt.plus(KNOWN_FOR));
	}
}
