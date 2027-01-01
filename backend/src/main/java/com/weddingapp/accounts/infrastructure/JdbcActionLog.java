package com.weddingapp.accounts.infrastructure;

import com.weddingapp.accounts.domain.ActionLog;
import com.weddingapp.accounts.domain.LoggedAction;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.UuidV7;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcActionLog implements ActionLog {

	private final JdbcClient jdbc;

	JdbcActionLog(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public void add(LoggedAction action) {
		jdbc.sql("""
				INSERT INTO accounts.action_log (id, action, administrator_id, subject_id, reason, created_at, updated_at)
				VALUES (:id, :action, CAST(:administrator AS uuid), CAST(:subject AS uuid), :reason, :now, :now)""")
			.param("id", UuidV7.create())
			.param("action", action.action().name())
			.param("administrator", uuid(action.administrator()))
			.param("subject", uuid(action.subject()))
			.param("reason", action.reason())
			.param("now", Tries.utc(action.time()))
			.update();
	}

	@Override
	public List<LoggedAction> about(AccountId subject) {
		return jdbc.sql("""
				SELECT action, administrator_id, reason, created_at FROM accounts.action_log
				WHERE subject_id = :subject ORDER BY created_at DESC, id DESC""")
			.param("subject", subject.value())
			.query((row, number) -> {
				UUID administrator = row.getObject("administrator_id", UUID.class);
				return new LoggedAction(LoggedAction.Action.valueOf(row.getString("action")),
						administrator == null ? null : new AccountId(administrator), subject, row.getString("reason"),
						row.getObject("created_at", OffsetDateTime.class).toInstant());
			})
			.list();
	}

	private static @Nullable UUID uuid(@Nullable AccountId account) {
		return account == null ? null : account.value();
	}
}
