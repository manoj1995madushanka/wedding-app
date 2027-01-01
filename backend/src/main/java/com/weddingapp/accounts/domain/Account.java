package com.weddingapp.accounts.domain;

import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.time.Instant;
import java.util.Locale;

/**
 * One person's login. Its phone number was confirmed with a code.
 *
 * @param adultConfirmedAt when the person confirmed to be 18 or older
 */
public record Account(AccountId id, PhoneNumber phone, String passwordHash, String displayName, Locale language,
		Instant adultConfirmedAt) {

	public Account withPassword(String newHash) {
		return new Account(id, phone, newHash, displayName, language, adultConfirmedAt);
	}

	/** Logs must not contain the rest. */
	@Override
	public String toString() {
		return "Account[" + id.value() + "]";
	}
}
