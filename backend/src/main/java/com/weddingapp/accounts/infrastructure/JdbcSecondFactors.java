package com.weddingapp.accounts.infrastructure;

import com.weddingapp.accounts.domain.SecondFactor;
import com.weddingapp.accounts.domain.SecondFactors;
import com.weddingapp.shared.AccountId;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.encrypt.BytesEncryptor;
import org.springframework.stereotype.Repository;

/** Encrypts the key, because whoever has it can make every code. */
@Repository
class JdbcSecondFactors implements SecondFactors {

	private final JdbcClient jdbc;
	private final BytesEncryptor encryptor;
	private final Clock clock;

	JdbcSecondFactors(JdbcClient jdbc, BytesEncryptor encryptor, Clock clock) {
		this.jdbc = jdbc;
		this.encryptor = encryptor;
		this.clock = clock;
	}

	@Override
	public Optional<SecondFactor> findAndLock(AccountId account) {
		return jdbc.sql("""
				SELECT key, last_step, wrong_tries, last_wrong_at FROM accounts.second_factor
				WHERE account_id = :account FOR UPDATE""")
			.param("account", account.value())
			.query((row, number) -> {
				OffsetDateTime lastWrong = row.getObject("last_wrong_at", OffsetDateTime.class);
				return new SecondFactor(encryptor.decrypt(row.getBytes("key")), row.getLong("last_step"),
						row.getInt("wrong_tries"), lastWrong == null ? null : lastWrong.toInstant());
			})
			.optional();
	}

	@Override
	public void save(AccountId account, SecondFactor factor) {
		Instant lastWrong = factor.lastWrongAt();
		jdbc.sql("""
				INSERT INTO accounts.second_factor
				  (account_id, key, last_step, wrong_tries, last_wrong_at, created_at, updated_at)
				VALUES (:account, :key, :lastStep, :wrongTries, CAST(:lastWrong AS timestamptz), :now, :now)
				ON CONFLICT (account_id) DO UPDATE SET key = excluded.key, last_step = excluded.last_step,
				  wrong_tries = excluded.wrong_tries, last_wrong_at = excluded.last_wrong_at, updated_at = excluded.updated_at""")
			.param("account", account.value())
			.param("key", encryptor.encrypt(factor.key()))
			.param("lastStep", factor.lastStep())
			.param("wrongTries", factor.wrongTries())
			.param("lastWrong", lastWrong == null ? null : Tries.utc(lastWrong))
			.param("now", OffsetDateTime.now(clock))
			.update();
	}

	@Override
	public void remove(AccountId account) {
		jdbc.sql("DELETE FROM accounts.second_factor WHERE account_id = :account").param("account", account.value()).update();
	}
}
