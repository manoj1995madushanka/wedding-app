package com.weddingapp.accounts.web;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.EmailAddress;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/** What people see of their own account. */
record Me(AccountId id, PhoneNumber phone, String displayName, Locale language, @Nullable EmailAddress email) {

	static Me of(Account account) {
		return new Me(account.id(), account.phone(), account.displayName(), account.language(), account.email());
	}
}
