package com.weddingapp.accounts.domain;

import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.util.Optional;

public interface Accounts {

	/** @return false if the phone number already has an account. Safe when two people try at the same moment */
	boolean add(Account account);

	Optional<Account> find(AccountId id);

	Optional<Account> find(PhoneNumber phone);
}
