package com.weddingapp.accounts.infrastructure;

import com.weddingapp.accounts.domain.Destination;
import com.weddingapp.shared.KeyedHash;
import com.weddingapp.shared.PhoneNumber;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** What the tables of codes and failed logins have in common: they count rows by the hash of who tried. */
@Component
class Tries {

	private final JdbcClient jdbc;
	private final KeyedHash hashes;

	Tries(JdbcClient jdbc, KeyedHash hashes) {
		this.jdbc = jdbc;
		this.hashes = hashes;
	}

	byte[] hash(PhoneNumber phone) {
		return hashes.of("phone", phone.value());
	}

	byte[] hash(Destination destination) {
		return hashes.of("destination", destination.value());
	}

	/** An address says where somebody is, so it is not saved as it is. */
	byte[] hash(String network) {
		return hashes.of("network", network);
	}

	/**
	 * @param table and {@code column} are written into the SQL, so they must never come from a request
	 */
	int count(String table, String column, byte[] hash, Instant since) {
		// Ends with the transaction. Two different values share a lock only by chance, and then one just waits a moment.
		jdbc.sql("SELECT 1 FROM pg_advisory_xact_lock(:lock)").param("lock", ByteBuffer.wrap(hash).getLong())
			.query(Integer.class).single();
		return jdbc.sql("SELECT count(*) FROM " + table + " WHERE " + column + " = :hash AND created_at > :since")
			.param("hash", hash)
			.param("since", utc(since))
			.query(Integer.class)
			.single();
	}

	void removeOlderThan(String table, Instant time) {
		jdbc.sql("DELETE FROM " + table + " WHERE created_at < :time").param("time", utc(time)).update();
	}

	static OffsetDateTime utc(Instant time) {
		return time.atOffset(ZoneOffset.UTC);
	}
}
