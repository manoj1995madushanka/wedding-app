package com.weddingapp.accounts.domain;

import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * One person's login. Its phone number was confirmed with a code.
 *
 * @param email confirmed with a code too, or null
 * @param adultConfirmedAt when the person confirmed to be 18 or older
 * @param deletionRequestedAt when the person asked to delete the account, or null
 * @param roles what the person may do besides what every member may
 */
public record Account(AccountId id, PhoneNumber phone, String passwordHash, String displayName, Locale language,
		@Nullable EmailAddress email, Instant adultConfirmedAt,
		@Nullable Instant deletionRequestedAt, Set<Role> roles) {

	public static final Duration TIME_TO_UNDO_DELETION = Duration.ofDays(14);

	/** From then on the account can be erased. Null if the person did not ask for that. */
	public @Nullable Instant deletionAt() {
		return deletionRequestedAt == null ? null : deletionRequestedAt.plus(TIME_TO_UNDO_DELETION);
	}

	public Account withPassword(String newHash) {
		return new Account(id, phone, newHash, displayName, language, email, adultConfirmedAt, deletionRequestedAt,
				roles);
	}

	public Account withLanguage(Locale newLanguage) {
		return new Account(id, phone, passwordHash, displayName, newLanguage, email, adultConfirmedAt,
				deletionRequestedAt, roles);
	}

	public Account withEmail(@Nullable EmailAddress newEmail) {
		return new Account(id, phone, passwordHash, displayName, language, newEmail, adultConfirmedAt, deletionRequestedAt,
				roles);
	}

	public Account withDeletionRequestedAt(@Nullable Instant time) {
		return new Account(id, phone, passwordHash, displayName, language, email, adultConfirmedAt, time, roles);
	}

	public Account withRoles(Set<Role> newRoles) {
		return new Account(id, phone, passwordHash, displayName, language, email, adultConfirmedAt, deletionRequestedAt,
				Set.copyOf(newRoles));
	}

	public boolean isAdministrator() {
		return roles.contains(Role.ADMIN);
	}

	/** Logs must not contain the rest. */
	@Override
	public String toString() {
		return "Account[" + id.value() + "]";
	}
}
