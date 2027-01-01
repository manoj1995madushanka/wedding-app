package com.weddingapp.accounts.infrastructure;

import com.weddingapp.accounts.domain.CodePurpose;
import com.weddingapp.accounts.domain.Destination;
import com.weddingapp.accounts.domain.OneTimeCode;
import com.weddingapp.accounts.domain.OneTimeCodes;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcOneTimeCodes implements OneTimeCodes {

	private static final String TABLE = "accounts.one_time_code";

	private final JdbcClient jdbc;
	private final Tries tries;
	private final Clock clock;

	JdbcOneTimeCodes(JdbcClient jdbc, Tries tries, Clock clock) {
		this.jdbc = jdbc;
		this.tries = tries;
		this.clock = clock;
	}

	@Override
	public int countFor(Destination destination, Instant since) {
		return tries.count(TABLE, "destination_hash", tries.hash(destination), since);
	}

	@Override
	public int countFrom(String network, Instant since) {
		return tries.count(TABLE, "network_hash", tries.hash(network), since);
	}

	@Override
	public void add(OneTimeCode code, Destination destination, CodePurpose purpose, String network) {
		jdbc.sql("""
				INSERT INTO accounts.one_time_code
				  (id, destination_hash, network_hash, purpose, code_hash, expires_at, wrong_tries, created_at, updated_at)
				VALUES (:id, :destination, :network, :purpose, :hash, :expires, :wrongTries, :created, :created)""")
			.param("id", code.id())
			.param("destination", tries.hash(destination))
			.param("network", tries.hash(network))
			.param("purpose", purpose.name())
			.param("hash", code.hash())
			.param("expires", Tries.utc(code.expiresAt()))
			.param("wrongTries", code.wrongTries())
			.param("created", Tries.utc(code.createdAt()))
			.update();
	}

	@Override
	public Optional<OneTimeCode> newest(Destination destination, CodePurpose purpose) {
		return jdbc.sql("""
				SELECT id, code_hash, created_at, expires_at, wrong_tries FROM accounts.one_time_code
				WHERE destination_hash = :destination AND purpose = :purpose
				ORDER BY created_at DESC, id DESC LIMIT 1 FOR UPDATE""")
			.param("destination", tries.hash(destination))
			.param("purpose", purpose.name())
			.query((row, number) -> new OneTimeCode(row.getObject("id", UUID.class), row.getBytes("code_hash"),
					row.getObject("created_at", OffsetDateTime.class).toInstant(),
					row.getObject("expires_at", OffsetDateTime.class).toInstant(), row.getInt("wrong_tries")))
			.optional();
	}

	@Override
	public void save(OneTimeCode code) {
		jdbc.sql("""
				UPDATE accounts.one_time_code SET expires_at = :expires, wrong_tries = :wrongTries, updated_at = :now
				WHERE id = :id""")
			.param("id", code.id())
			.param("expires", Tries.utc(code.expiresAt()))
			.param("wrongTries", code.wrongTries())
			.param("now", OffsetDateTime.now(clock))
			.update();
	}

	@Override
	public void remove(OneTimeCode code) {
		jdbc.sql("DELETE FROM accounts.one_time_code WHERE id = :id").param("id", code.id()).update();
	}

	@Override
	public void removeOlderThan(Instant time) {
		tries.removeOlderThan(TABLE, time);
	}
}
