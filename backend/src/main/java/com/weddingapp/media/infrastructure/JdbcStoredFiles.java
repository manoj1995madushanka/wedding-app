package com.weddingapp.media.infrastructure;

import com.weddingapp.media.FileId;
import com.weddingapp.media.domain.FileType;
import com.weddingapp.media.domain.StoredFiles;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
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

	@Override
	public boolean remove(FileId file) {
		return jdbc.sql("DELETE FROM media.file WHERE id = :id").param("id", file.value()).update() == 1;
	}
}
