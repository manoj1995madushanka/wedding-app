package com.weddingapp.accounts.infrastructure;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.KeyedHash;
import com.weddingapp.shared.PhoneNumber;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.encrypt.BytesEncryptor;
import org.springframework.stereotype.Repository;

/** Encrypts the phone number, and finds an account by the hash of it. */
@Repository
class JdbcAccounts implements Accounts {

	private final JdbcClient jdbc;
	private final BytesEncryptor encryptor;
	private final KeyedHash hashes;
	private final Clock clock;

	JdbcAccounts(JdbcClient jdbc, BytesEncryptor encryptor, KeyedHash hashes, Clock clock) {
		this.jdbc = jdbc;
		this.encryptor = encryptor;
		this.hashes = hashes;
		this.clock = clock;
	}

	/** The unique constraint decides who is first. */
	@Override
	public boolean add(Account account) {
		return jdbc.sql("""
				INSERT INTO accounts.account (id, phone, phone_hash, password_hash, display_name, language,
				  adult_confirmed_at, version, created_at, updated_at)
				VALUES (:id, :phone, :phoneHash, :passwordHash, :displayName, :language, :adult, 0, :now, :now)
				ON CONFLICT (phone_hash) DO NOTHING""")
			.param("id", account.id().value())
			.param("phone", encryptor.encrypt(account.phone().value().getBytes(StandardCharsets.UTF_8)))
			.param("phoneHash", hash(account.phone()))
			.param("passwordHash", account.passwordHash())
			.param("displayName", account.displayName())
			.param("language", account.language().toLanguageTag())
			.param("adult", Tries.utc(account.adultConfirmedAt()))
			.param("now", OffsetDateTime.now(clock))
			.update() == 1;
	}

	@Override
	public Optional<Account> find(AccountId id) {
		return jdbc.sql("SELECT * FROM accounts.account WHERE id = :id").param("id", id.value()).query(this::read).optional();
	}

	@Override
	public Optional<Account> find(PhoneNumber phone) {
		return jdbc.sql("SELECT * FROM accounts.account WHERE phone_hash = :hash").param("hash", hash(phone))
			.query(this::read).optional();
	}

	@Override
	public Optional<Account> findAndLock(AccountId id) {
		return jdbc.sql("SELECT * FROM accounts.account WHERE id = :id FOR UPDATE").param("id", id.value())
			.query(this::read).optional();
	}

	@Override
	public void savePassword(Account account) {
		jdbc.sql("""
				UPDATE accounts.account SET password_hash = :passwordHash, version = version + 1, updated_at = :now
				WHERE id = :id""")
			.param("id", account.id().value())
			.param("passwordHash", account.passwordHash())
			.param("now", OffsetDateTime.now(clock))
			.update();
	}

	private Account read(ResultSet row, int number) throws SQLException {
		return new Account(new AccountId(row.getObject("id", UUID.class)),
				new PhoneNumber(new String(encryptor.decrypt(row.getBytes("phone")), StandardCharsets.UTF_8)),
				row.getString("password_hash"), row.getString("display_name"),
				Locale.forLanguageTag(row.getString("language")),
				row.getObject("adult_confirmed_at", OffsetDateTime.class).toInstant());
	}

	private byte[] hash(PhoneNumber phone) {
		return hashes.of("phone", phone.value());
	}
}
