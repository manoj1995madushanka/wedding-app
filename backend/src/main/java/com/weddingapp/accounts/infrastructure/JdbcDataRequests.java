package com.weddingapp.accounts.infrastructure;

import com.weddingapp.accounts.domain.DataRequest;
import com.weddingapp.accounts.domain.DataRequest.Kind;
import com.weddingapp.accounts.domain.DataRequests;
import com.weddingapp.shared.AccountId;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcDataRequests implements DataRequests {

	private static final String OPEN = """
			SELECT 'DOWNLOAD' AS kind, account_id, requested_at FROM accounts.data_export WHERE ready_at IS NULL
			UNION ALL
			SELECT 'DELETION', id, deletion_requested_at FROM accounts.account WHERE deletion_requested_at IS NOT NULL""";

	private final JdbcClient jdbc;

	JdbcDataRequests(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public List<DataRequest> list(DataRequest.@Nullable Position from, int limit) {
		return jdbc.sql("""
				SELECT kind, account_id, requested_at
				FROM (SELECT *, requested_at + make_interval(secs =>
				    CASE kind WHEN 'DOWNLOAD' THEN :downloadSeconds ELSE :deletionSeconds END) AS due_at
				  FROM (%s) AS request) AS open
				WHERE CAST(:due AS timestamptz) IS NULL
				  OR (due_at, kind, account_id) >= (CAST(:due AS timestamptz), :kind, CAST(:account AS uuid))
				ORDER BY due_at, kind, account_id LIMIT :limit""".formatted(OPEN))
			.param("downloadSeconds", Kind.DOWNLOAD.time().toSeconds())
			.param("deletionSeconds", Kind.DELETION.time().toSeconds())
			.param("due", from == null ? null : Tries.utc(from.dueAt()))
			.param("kind", from == null ? null : from.kind().name())
			.param("account", from == null ? null : from.account().value())
			.param("limit", limit)
			.query((row, number) -> new DataRequest(Kind.valueOf(row.getString("kind")),
					new AccountId(row.getObject("account_id", UUID.class)),
					row.getObject("requested_at", OffsetDateTime.class).toInstant()))
			.list();
	}

	@Override
	public boolean hasOpen(AccountId account) {
		return jdbc.sql("SELECT EXISTS (SELECT FROM (" + OPEN + ") AS open WHERE account_id = :account)")
			.param("account", account.value())
			.query(Boolean.class)
			.single();
	}
}
