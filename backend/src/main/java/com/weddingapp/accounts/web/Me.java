package com.weddingapp.accounts.web;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.EmailAddress;
import com.weddingapp.accounts.domain.Role;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * What people see of their own account.
 *
 * @param deletionAt until when the person can undo the deletion of the account, or null
 * @param roles what the person may do besides what every member may
 */
record Me(AccountId id, PhoneNumber phone, String displayName, Locale language, @Nullable EmailAddress email,
		@Nullable Instant deletionAt, Set<Role> roles) {

	static Me of(Account account) {
		return new Me(account.id(), account.phone(), account.displayName(), account.language(), account.email(),
				account.deletionAt(), account.roles());
	}
}
