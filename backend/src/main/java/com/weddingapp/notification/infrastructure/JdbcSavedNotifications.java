package com.weddingapp.notification.infrastructure;

import com.weddingapp.notification.Template;
import com.weddingapp.notification.domain.InboxMessage;
import com.weddingapp.notification.domain.Notification;
import com.weddingapp.notification.domain.NotificationId;
import com.weddingapp.notification.domain.SavedNotifications;
import com.weddingapp.shared.AccountId;
import java.sql.Types;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
class JdbcSavedNotifications implements SavedNotifications {

	private final JdbcClient jdbc;
	private final JsonMapper json;
	private final Clock clock;

	JdbcSavedNotifications(JdbcClient jdbc, JsonMapper json, Clock clock) {
		this.jdbc = jdbc;
		this.json = json;
		this.clock = clock;
	}

	@Override
	public boolean add(NotificationId id, AccountId account, Template template, Map<String, String> values) {
		return jdbc.sql("""
				INSERT INTO notification.notification (id, account_id, template, template_values, created_at, updated_at)
				SELECT :id, account_id, :template, CAST(:values AS jsonb), CAST(:now AS timestamptz), CAST(:now AS timestamptz)
				FROM notification.recipient WHERE account_id = :account""")
			.param("id", id.value())
			.param("account", account.value())
			.param("template", template.name())
			.param("values", json.writeValueAsString(values))
			.param("now", now())
			.update() == 1;
	}

	@Override
	public Optional<Notification> find(NotificationId id) {
		return jdbc.sql("""
				SELECT account_id, template, created_at, emailed_at IS NOT NULL AS emailed
				FROM notification.notification WHERE id = :id""")
			.param("id", id.value())
			.query((row, number) -> new Notification(id, new AccountId(row.getObject("account_id", UUID.class)),
					Template.valueOf(row.getString("template")),
					row.getObject("created_at", OffsetDateTime.class).toInstant(), row.getBoolean("emailed")))
			.optional();
	}

	@Override
	public List<InboxMessage> list(AccountId account, @Nullable NotificationId from, int limit) {
		return jdbc.sql("""
				SELECT id, template, template_values, created_at FROM notification.notification
				WHERE account_id = :account AND (CAST(:from AS uuid) IS NULL OR (created_at, id) <=
				  (SELECT created_at, id FROM notification.notification WHERE id = :from AND account_id = :account))
				ORDER BY created_at DESC, id DESC LIMIT :limit""")
			.param("account", account.value())
			.param("from", from == null ? null : from.value(), Types.OTHER)
			.param("limit", limit)
			.query((row, number) -> new InboxMessage(new NotificationId(row.getObject("id", UUID.class)),
					Template.valueOf(row.getString("template")),
					json.readValue(row.getString("template_values"), new TypeReference<Map<String, String>>() {
					}), row.getObject("created_at", OffsetDateTime.class).toInstant()))
			.list();
	}

	@Override
	public void markEmailed(NotificationId id) {
		jdbc.sql("UPDATE notification.notification SET emailed_at = :now, updated_at = :now WHERE id = :id")
			.param("id", id.value())
			.param("now", now())
			.update();
	}

	/** The unique constraint decides who is first. */
	@Override
	public boolean claimSms(NotificationId id, LocalDate day) {
		try {
			return jdbc.sql("""
					UPDATE notification.notification SET sms_on = :day, updated_at = :now
					WHERE id = :id AND sms_sent_at IS NULL""")
				.param("id", id.value())
				.param("day", day)
				.param("now", now())
				.update() == 1;
		} catch (DuplicateKeyException ex) {
			return false;
		}
	}

	@Override
	public void markSmsSent(NotificationId id) {
		jdbc.sql("UPDATE notification.notification SET sms_sent_at = :now, updated_at = :now WHERE id = :id")
			.param("id", id.value())
			.param("now", now())
			.update();
	}

	private OffsetDateTime now() {
		return OffsetDateTime.now(clock);
	}
}
