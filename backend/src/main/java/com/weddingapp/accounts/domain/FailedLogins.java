package com.weddingapp.accounts.domain;

import com.weddingapp.shared.PhoneNumber;
import java.time.Instant;

/** Call these in a transaction. Counting makes others wait, as in {@link OneTimeCodes}. */
public interface FailedLogins {

	int countFor(PhoneNumber phone, Instant since);

	int countFrom(String network, Instant since);

	void add(PhoneNumber phone, String network);

	void clear(PhoneNumber phone);

	void removeOlderThan(Instant time);
}
