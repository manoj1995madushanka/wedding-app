package com.weddingapp.accounts.domain;

import com.weddingapp.shared.AccountId;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Reads the open requests of all people. */
public interface DataRequests {

	/**
	 * The one that is due first comes first.
	 *
	 * @param from the position to start at, or null for the first
	 */
	List<DataRequest> list(DataRequest.@Nullable Position from, int limit);

	boolean hasOpen(AccountId account);
}
