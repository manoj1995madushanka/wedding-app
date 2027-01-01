package com.weddingapp.accounts.infrastructure;

import com.weddingapp.accounts.domain.DataExport;
import com.weddingapp.accounts.domain.DataExports;
import com.weddingapp.shared.AccountId;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.encrypt.BytesEncryptor;
import org.springframework.stereotype.Repository;

/** Encrypts the ZIP, because it holds the phone number and email address. */
@Repository
class JdbcDataExports implements DataExports {

	private final JdbcClient jdbc;
	private final BytesEncryptor encryptor;

	JdbcDataExports(JdbcClient jdbc, BytesEncryptor encryptor) {
		this.jdbc = jdbc;
		this.encryptor = encryptor;
	}

	@Override
	public boolean add(AccountId account, DataExport export) {
		return jdbc.sql("""
				INSERT INTO accounts.data_export AS old (account_id, id, requested_at, created_at, updated_at)
				VALUES (:account, :id, :now, :now, :now)
				ON CONFLICT (account_id) DO UPDATE SET id = excluded.id, requested_at = excluded.requested_at,
				  ready_at = NULL, content = NULL, updated_at = excluded.updated_at
				WHERE old.ready_at IS NOT NULL""")
			.param("account", account.value())
			.param("id", export.id())
			.param("now", Tries.utc(export.requestedAt()))
			.update() == 1;
	}

	@Override
	public Optional<DataExport> find(AccountId account, Instant now) {
		return jdbc.sql("""
				SELECT id, requested_at, ready_at FROM accounts.data_export
				WHERE account_id = :account AND (ready_at IS NULL OR ready_at > :oldest)""")
			.param("account", account.value())
			.param("oldest", Tries.utc(now.minus(DataExport.KEPT)))
			.query((row, number) -> {
				OffsetDateTime ready = row.getObject("ready_at", OffsetDateTime.class);
				return new DataExport(row.getObject("id", UUID.class),
						row.getObject("requested_at", OffsetDateTime.class).toInstant(), ready == null ? null : ready.toInstant());
			})
			.optional();
	}

	@Override
	public boolean saveContent(UUID export, byte[] zip, Instant now) {
		return jdbc.sql("""
				UPDATE accounts.data_export SET content = :content, ready_at = :now, updated_at = :now
				WHERE id = :id AND ready_at IS NULL""")
			.param("id", export)
			.param("content", encryptor.encrypt(zip))
			.param("now", Tries.utc(now))
			.update() == 1;
	}

	@Override
	public Optional<byte[]> findContent(AccountId account, Instant now) {
		return jdbc.sql("SELECT content FROM accounts.data_export WHERE account_id = :account AND ready_at > :oldest")
			.param("account", account.value())
			.param("oldest", Tries.utc(now.minus(DataExport.KEPT)))
			.query((row, number) -> encryptor.decrypt(row.getBytes("content")))
			.optional();
	}

	@Override
	public void removeReadyBefore(Instant time) {
		jdbc.sql("DELETE FROM accounts.data_export WHERE ready_at <= :time").param("time", Tries.utc(time)).update();
	}
}
