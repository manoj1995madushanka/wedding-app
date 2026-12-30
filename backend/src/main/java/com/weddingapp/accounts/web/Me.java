package com.weddingapp.accounts.web;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.util.Locale;

/** What people see of their own account. */
record Me(AccountId id, PhoneNumber phone, String displayName, Locale language) {

	static Me of(Account account) {
		return new Me(account.id(), account.phone(), account.displayName(), account.language());
	}
}
