package com.weddingapp.accounts.domain;

import com.weddingapp.shared.AccountId;
import java.util.List;

/** The database refuses to change or delete what is in here. It empties the ids of an account that is erased. */
public interface ActionLog {

	/** Call this in the transaction that does the action, so that neither happens without the other. */
	void add(LoggedAction action);

	/** What was done with the data of this person, newest first. */
	List<LoggedAction> about(AccountId subject);
}
