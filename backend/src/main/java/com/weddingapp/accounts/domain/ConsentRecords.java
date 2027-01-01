package com.weddingapp.accounts.domain;

import com.weddingapp.shared.AccountId;
import java.time.Instant;
import java.util.List;

/** Nothing is ever deleted here, except together with the account. */
public interface ConsentRecords {

	/** Does nothing if the person already agrees to this text. Safe when two calls come at the same moment. */
	void add(AccountId account, ConsentRecord consent);

	/** Ends every open consent for this purpose, whatever its text. Does nothing if there is none. */
	void withdraw(AccountId account, ConsentPurpose purpose, Instant time);

	/** Everything that the person ever agreed to, newest first. */
	List<ConsentRecord> list(AccountId account);
}
