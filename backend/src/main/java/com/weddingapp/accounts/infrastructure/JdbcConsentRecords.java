package com.weddingapp.accounts.infrastructure;

import com.weddingapp.accounts.domain.ConsentPurpose;
import com.weddingapp.accounts.domain.ConsentRecord;
import com.weddingapp.accounts.domain.ConsentRecords;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.UuidV7;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcConsentRecords implements ConsentRecords {

	private final JdbcClient jdbc;

	JdbcConsentRecords(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public void add(AccountId account, ConsentRecord consent) {
		jdbc.sql("""
				INSERT INTO accounts.consent
				  (id, account_id, purpose, text_version, language, given_at, created_at, updated_at)
				VALUES (:id, :account, :purpose, :textVersion, :language, :given, :given, :given)
				ON CONFLICT (account_id, purpose, text_version) WHERE withdrawn_at IS NULL DO NOTHING""")
			.param("id", UuidV7.create())
			.param("account", account.value())
			.param("purpose", consent.purpose().name())
			.param("textVersion", consent.textVersion())
			.param("language", consent.language().toLanguageTag())
			.param("given", Tries.utc(consent.givenAt()))
			.update();
	}

	@Override
	public void withdraw(AccountId account, ConsentPurpose purpose, Instant time) {
		jdbc.sql("""
				UPDATE accounts.consent SET withdrawn_at = :now, updated_at = :now
				WHERE account_id = :account AND purpose = :purpose AND withdrawn_at IS NULL""")
			.param("account", account.value())
			.param("purpose", purpose.name())
			.param("now", Tries.utc(time))
			.update();
	}

	@Override
	public List<ConsentRecord> list(AccountId account) {
		return jdbc.sql("""
				SELECT purpose, text_version, language, given_at, withdrawn_at FROM accounts.consent
				WHERE account_id = :account ORDER BY given_at DESC, id DESC""")
			.param("account", account.value())
			.query((row, number) -> {
				OffsetDateTime withdrawn = row.getObject("withdrawn_at", OffsetDateTime.class);
				return new ConsentRecord(ConsentPurpose.valueOf(row.getString("purpose")), row.getInt("text_version"),
						Locale.forLanguageTag(row.getString("language")),
						row.getObject("given_at", OffsetDateTime.class).toInstant(),
						withdrawn == null ? null : withdrawn.toInstant());
			})
			.list();
	}
}
