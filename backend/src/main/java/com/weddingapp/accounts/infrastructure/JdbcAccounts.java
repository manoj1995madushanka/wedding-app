package com.weddingapp.accounts.infrastructure;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.accounts.domain.EmailAddress;
import com.weddingapp.accounts.domain.Role;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.KeyedHash;
import com.weddingapp.shared.PhoneNumber;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.encrypt.BytesEncryptor;
import org.springframework.stereotype.Repository;

/** Encrypts the phone number and email address, and compares them by their hashes. */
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
			.param("phone", encrypt(account.phone().value()))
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

	@Override
	public void saveLanguage(Account account) {
		jdbc.sql("""
				UPDATE accounts.account SET language = :language, version = version + 1, updated_at = :now
				WHERE id = :id""")
			.param("id", account.id().value())
			.param("language", account.language().toLanguageTag())
			.param("now", OffsetDateTime.now(clock))
			.update();
	}

	/** The unique constraint decides who is first. */
	@Override
	public boolean saveEmail(Account account) {
		EmailAddress email = account.email();
		try {
			jdbc.sql("""
					UPDATE accounts.account SET email = CAST(:email AS bytea), email_hash = CAST(:emailHash AS bytea),
					  version = version + 1, updated_at = :now
					WHERE id = :id""")
				.param("id", account.id().value())
				.param("email", email == null ? null : encrypt(email.value()))
				.param("emailHash", email == null ? null : hashes.of("email", email.comparable()))
				.param("now", OffsetDateTime.now(clock))
				.update();
			return true;
		} catch (DuplicateKeyException ex) {
			return false;
		}
	}

	@Override
	public void saveDeletion(Account account) {
		Instant requestedAt = account.deletionRequestedAt();
		jdbc.sql("""
				UPDATE accounts.account SET deletion_requested_at = CAST(:requestedAt AS timestamptz), version = version + 1,
				  updated_at = :now
				WHERE id = :id""")
			.param("id", account.id().value())
			.param("requestedAt", requestedAt == null ? null : Tries.utc(requestedAt))
			.param("now", OffsetDateTime.now(clock))
			.update();
	}

	@Override
	public void saveRoles(Account account) {
		jdbc.sql("UPDATE accounts.account SET roles = :roles, version = version + 1, updated_at = :now WHERE id = :id")
			.param("id", account.id().value())
			.param("roles", account.roles().stream().map(Role::name).toArray(String[]::new))
			.param("now", OffsetDateTime.now(clock))
			.update();
	}

	@Override
	public List<AccountId> findDeletionRequestedUntil(Instant time) {
		return jdbc.sql("SELECT id FROM accounts.account WHERE deletion_requested_at <= :time")
			.param("time", Tries.utc(time))
			.query((row, number) -> new AccountId(row.getObject("id", UUID.class)))
			.list();
	}

	@Override
	public void remove(AccountId id) {
		jdbc.sql("DELETE FROM accounts.account WHERE id = :id").param("id", id.value()).update();
	}

	private Account read(ResultSet row, int number) throws SQLException {
		OffsetDateTime deletion = row.getObject("deletion_requested_at", OffsetDateTime.class);
		String email = decrypt(row.getBytes("email"));
		return new Account(new AccountId(row.getObject("id", UUID.class)),
				new PhoneNumber(decrypt(row.getBytes("phone"))),
				row.getString("password_hash"), row.getString("display_name"),
				Locale.forLanguageTag(row.getString("language")),
				email == null ? null : new EmailAddress(email),
				row.getObject("adult_confirmed_at", OffsetDateTime.class).toInstant(),
				deletion == null ? null : deletion.toInstant(),
				Arrays.stream((String[]) row.getArray("roles").getArray()).map(Role::valueOf)
					.collect(Collectors.toUnmodifiableSet()));
	}

	private byte[] encrypt(String text) {
		return encryptor.encrypt(text.getBytes(StandardCharsets.UTF_8));
	}

	private @Nullable String decrypt(byte @Nullable [] saved) {
		return saved == null ? null : new String(encryptor.decrypt(saved), StandardCharsets.UTF_8);
	}

	private byte[] hash(PhoneNumber phone) {
		return hashes.of("phone", phone.value());
	}
}
