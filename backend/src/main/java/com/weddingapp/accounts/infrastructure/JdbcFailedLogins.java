package com.weddingapp.accounts.infrastructure;

import com.weddingapp.accounts.domain.FailedLogins;
import com.weddingapp.shared.PhoneNumber;
import com.weddingapp.shared.UuidV7;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcFailedLogins implements FailedLogins {

	private static final String TABLE = "accounts.failed_login";

	private final JdbcClient jdbc;
	private final Tries tries;
	private final Clock clock;

	JdbcFailedLogins(JdbcClient jdbc, Tries tries, Clock clock) {
		this.jdbc = jdbc;
		this.tries = tries;
		this.clock = clock;
	}

	@Override
	public int countFor(PhoneNumber phone, Instant since) {
		return tries.count(TABLE, "phone_hash", tries.hash(phone), since);
	}

	@Override
	public int countFrom(String network, Instant since) {
		return tries.count(TABLE, "network_hash", tries.hash(network), since);
	}

	@Override
	public void add(PhoneNumber phone, String network) {
		jdbc.sql("""
				INSERT INTO accounts.failed_login (id, phone_hash, network_hash, created_at, updated_at)
				VALUES (:id, :phone, :network, :now, :now)""")
			.param("id", UuidV7.create())
			.param("phone", tries.hash(phone))
			.param("network", tries.hash(network))
			.param("now", OffsetDateTime.now(clock))
			.update();
	}

	@Override
	public void clear(PhoneNumber phone) {
		jdbc.sql("DELETE FROM accounts.failed_login WHERE phone_hash = :phone").param("phone", tries.hash(phone)).update();
	}

	@Override
	public void removeOlderThan(Instant time) {
		tries.removeOlderThan(TABLE, time);
	}
}
