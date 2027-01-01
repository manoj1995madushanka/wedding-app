package com.weddingapp.accounts.domain;

import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface Accounts {

	/** @return false if the phone number already has an account. Safe when two people try at the same moment */
	boolean add(Account account);

	Optional<Account> find(AccountId id);

	Optional<Account> find(PhoneNumber phone);

	/** Others who lock or change this account wait until the transaction ends. */
	Optional<Account> findAndLock(AccountId id);

	void savePassword(Account account);

	void saveLanguage(Account account);

	/** @return false if another account has this email address. Safe when two people try at the same moment */
	boolean saveEmail(Account account);

	void saveDeletion(Account account);

	void saveRoles(Account account);

	/** Accounts whose owners asked for the deletion at this time or earlier. */
	List<AccountId> findDeletionRequestedUntil(Instant time);

	/** Also removes its consents, devices, data download and second factor, and its id from the action log. */
	void remove(AccountId id);
}
