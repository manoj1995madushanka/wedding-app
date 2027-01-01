package com.weddingapp.accounts.domain;

import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.time.Instant;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * One person's login. Its phone number was confirmed with a code.
 *
 * @param email confirmed with a code too, or null
 * @param adultConfirmedAt when the person confirmed to be 18 or older
 */
public record Account(AccountId id, PhoneNumber phone, String passwordHash, String displayName, Locale language,
		@Nullable EmailAddress email, Instant adultConfirmedAt) {

	public Account withPassword(String newHash) {
		return new Account(id, phone, newHash, displayName, language, email, adultConfirmedAt);
	}

	public Account withLanguage(Locale newLanguage) {
		return new Account(id, phone, passwordHash, displayName, newLanguage, email, adultConfirmedAt);
	}

	public Account withEmail(@Nullable EmailAddress newEmail) {
		return new Account(id, phone, passwordHash, displayName, language, newEmail, adultConfirmedAt);
	}

	/** Logs must not contain the rest. */
	@Override
	public String toString() {
		return "Account[" + id.value() + "]";
	}
}
