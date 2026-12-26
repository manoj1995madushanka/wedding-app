package com.weddingapp.notification.infrastructure;

import com.weddingapp.notification.Template;
import com.weddingapp.notification.domain.Recipient;
import com.weddingapp.notification.domain.Recipients;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.encrypt.BytesEncryptor;
import org.springframework.stereotype.Repository;

/** Encrypts the phone number and email address. */
@Repository
class JdbcRecipients implements Recipients {

	private final JdbcClient jdbc;
	private final BytesEncryptor encryptor;
	private final Clock clock;

	JdbcRecipients(JdbcClient jdbc, BytesEncryptor encryptor, Clock clock) {
		this.jdbc = jdbc;
		this.encryptor = encryptor;
		this.clock = clock;
	}

	@Override
	public void save(AccountId account, Recipient recipient) {
		jdbc.sql("""
				INSERT INTO notification.recipient (account_id, phone, email, language, created_at, updated_at)
				VALUES (:account, :phone, CAST(:email AS bytea), :language, :now, :now)
				ON CONFLICT (account_id) DO UPDATE SET phone = excluded.phone, email = excluded.email,
				  language = excluded.language, updated_at = excluded.updated_at""")
			.param("account", account.value())
			.param("phone", encrypt(recipient.phone().value()))
			.param("email", encrypt(recipient.email()))
			.param("language", recipient.language().toLanguageTag())
			.param("now", OffsetDateTime.now(clock))
			.update();
	}

	@Override
	public Optional<Recipient> find(AccountId account) {
		return jdbc.sql("SELECT phone, email, language FROM notification.recipient WHERE account_id = :account")
			.param("account", account.value())
			.query((row, number) -> new Recipient(new PhoneNumber(decrypt(row.getBytes("phone"))),
					decrypt(row.getBytes("email")), Locale.forLanguageTag(row.getString("language"))))
			.optional();
	}

	@Override
	public boolean wantsEmail(AccountId account, Template template) {
		return jdbc.sql("""
				SELECT NOT EXISTS (SELECT 1 FROM notification.email_switched_off
				WHERE account_id = :account AND template = :template)""")
			.param("account", account.value())
			.param("template", template.name())
			.query(Boolean.class)
			.single();
	}

	@Override
	public void switchEmail(AccountId account, Template template, boolean on) {
		jdbc.sql(on
				? "DELETE FROM notification.email_switched_off WHERE account_id = :account AND template = :template"
				: """
						INSERT INTO notification.email_switched_off (account_id, template, created_at, updated_at)
						VALUES (:account, :template, :now, :now) ON CONFLICT DO NOTHING""")
			.param("account", account.value())
			.param("template", template.name())
			.param("now", OffsetDateTime.now(clock))
			.update();
	}

	/** The database deletes the account's messages and choices with it. */
	@Override
	public void remove(AccountId account) {
		jdbc.sql("DELETE FROM notification.recipient WHERE account_id = :account")
			.param("account", account.value())
			.update();
	}

	private byte @Nullable [] encrypt(@Nullable String text) {
		return text == null ? null : encryptor.encrypt(text.getBytes(StandardCharsets.UTF_8));
	}

	private @Nullable String decrypt(byte @Nullable [] saved) {
		return saved == null ? null : new String(encryptor.decrypt(saved), StandardCharsets.UTF_8);
	}
}
