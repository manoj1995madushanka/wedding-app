package com.weddingapp.accounts.domain;

import com.weddingapp.shared.AccountId;
import java.util.Optional;

/** At most one for each account. Call these in a transaction. */
public interface SecondFactors {

	/** Others who ask for it wait until the transaction ends. */
	Optional<SecondFactor> findAndLock(AccountId account);

	/** Takes the place of the one before. */
	void save(AccountId account, SecondFactor factor);

	void remove(AccountId account);
}
