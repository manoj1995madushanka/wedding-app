package com.weddingapp.accounts.web;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.EmailAddress;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.time.Instant;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * What people see of their own account.
 *
 * @param deletionAt until when the person can undo the deletion of the account, or null
 */
record Me(AccountId id, PhoneNumber phone, String displayName, Locale language, @Nullable EmailAddress email,
		@Nullable Instant deletionAt) {

	static Me of(Account account) {
		return new Me(account.id(), account.phone(), account.displayName(), account.language(), account.email(),
				account.deletionAt());
	}
}
