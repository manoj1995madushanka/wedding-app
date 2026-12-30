package com.weddingapp.accounts.domain;

import com.weddingapp.shared.PhoneNumber;
import java.time.Instant;
import java.util.Optional;

/** Call these in a transaction. */
public interface OneTimeCodes {

	/**
	 * Counts the codes for a phone number, whatever their purpose. Until the transaction ends, others who count for the
	 * same number wait, so two requests at the same moment cannot both be the last one allowed.
	 */
	int countFor(PhoneNumber phone, Instant since);

	/** Like {@link #countFor}, for everything that came from one network address. */
	int countFrom(String network, Instant since);

	void add(OneTimeCode code, PhoneNumber phone, CodePurpose purpose, String network);

	/** Only the newest code works. Others who ask for it wait until the transaction ends. */
	Optional<OneTimeCode> newest(PhoneNumber phone, CodePurpose purpose);

	void save(OneTimeCode code);

	/** Forgets a code that was never sent. The one before it, if there is one, works again. */
	void remove(OneTimeCode code);

	void removeOlderThan(Instant time);
}
