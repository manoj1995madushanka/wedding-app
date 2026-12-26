package com.weddingapp.media.infrastructure;

import com.weddingapp.media.FileId;
import com.weddingapp.media.domain.FileType;
import com.weddingapp.media.domain.StoredFiles;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;

/** Uses plain SQL, because a row is only added, read and removed. */
@Repository
class JdbcStoredFiles implements StoredFiles {

	private final JdbcClient jdbc;
	private final Clock clock;

	JdbcStoredFiles(JdbcClient jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Override
	public void add(FileId file, FileType type) {
		jdbc.sql("INSERT INTO media.file (id, type, created_at, updated_at) VALUES (:id, :type, :now, :now)")
			.param("id", file.value())
			.param("type", type.name())
			.param("now", OffsetDateTime.now(clock))
			.update();
	}

	@Override
	public Optional<FileType> typeOf(FileId file) {
		return jdbc.sql("SELECT type FROM media.file WHERE id = :id")
			.param("id", file.value())
			.query(FileType.class)
			.optional();
	}

	/** One array, because PostgreSQL allows only 65,535 parameters. */
	@Override
	public Set<FileId> listed(Collection<FileId> files) {
		return jdbc.sql("SELECT id FROM media.file WHERE id = ANY(:ids)")
			.param("ids", new SqlArrayValue("uuid", files.stream().map(FileId::value).toArray()))
			.query(UUID.class)
			.stream()
			.map(FileId::new)
			.collect(Collectors.toSet());
	}

	@Override
	public boolean remove(FileId file) {
		return jdbc.sql("DELETE FROM media.file WHERE id = :id").param("id", file.value()).update() == 1;
	}
}
