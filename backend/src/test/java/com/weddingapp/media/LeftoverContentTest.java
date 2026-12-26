package com.weddingapp.media;

import static org.assertj.core.api.Assertions.assertThat;

import com.weddingapp.IntegrationTest;
import com.weddingapp.ScheduledJobs;
import com.weddingapp.TestClock;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/** Content without a row in {@code media.file} is private data that nobody could find or delete. */
@IntegrationTest
class LeftoverContentTest {

	private static final String JOB = "DeleteLeftoverContent.run";

	@Autowired
	MediaApi media;

	@Autowired
	ScheduledJobs jobs;

	@Autowired
	TestClock clock;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	TransactionTemplate transaction;

	@Value("${media.folder}")
	Path folder;

	/** A file id contains the real time it was made. */
	@BeforeEach
	void setClock() {
		clock.set(Instant.now());
	}

	@Test
	void leftoverIsDeletedAfterADay() {
		FileId leftover = save();
		jdbc.sql("DELETE FROM media.file WHERE id = ?").param(leftover.value()).update();

		clock.advance(Duration.ofHours(23));
		jobs.run(JOB);
		assertThat(folderOf(leftover)).exists();

		clock.advance(Duration.ofHours(2));
		jobs.run(JOB);
		assertThat(folderOf(leftover)).doesNotExist();
	}

	@Test
	void listedFileIsKept() {
		FileId file = save();

		clock.advance(Duration.ofDays(400));
		jobs.run(JOB);

		assertThat(folderOf(file)).isNotEmptyDirectory();
	}

	@Test
	void fileThatIsStillBeingSavedIsKept() {
		FileId file = transaction.execute(status -> {
			FileId saved = save();
			CompletableFuture.runAsync(() -> jobs.run(JOB)).join(); // from outside, where the row is not visible yet
			return saved;
		});

		assertThat(folderOf(file)).isNotEmptyDirectory();
	}

	private FileId save() {
		return media.save(media.prepareDocument(Samples.read("document.pdf")));
	}

	private Path folderOf(FileId file) {
		return folder.resolve(file.value().toString());
	}
}
