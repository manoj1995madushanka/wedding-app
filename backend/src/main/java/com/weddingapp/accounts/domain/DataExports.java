package com.weddingapp.accounts.domain;

import com.weddingapp.shared.AccountId;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Keeps at most one export for each account. */
public interface DataExports {

	/**
	 * Takes the place of an export that is ready. Safe when two calls come at the same moment.
	 *
	 * @return false if one is already being made, which then stays
	 */
	boolean add(AccountId account, DataExport export);

	/** Finds nothing once the seven days are over. */
	Optional<DataExport> find(AccountId account, Instant now);

	/** @return false if the export is gone, because the account was erased */
	boolean saveContent(UUID export, byte[] zip, Instant now);

	/** Finds nothing until the ZIP is ready, and once the seven days are over. */
	Optional<byte[]> findContent(AccountId account, Instant now);

	void removeReadyBefore(Instant time);
}
