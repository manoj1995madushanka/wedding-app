package com.weddingapp.media.application;

import com.weddingapp.media.FileId;
import com.weddingapp.media.domain.FileStorage;
import com.weddingapp.media.domain.StoredFiles;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Deletes content that no row lists. It is left behind when the application stops while it saves a file, because the
 * storage does not take part in the transaction.
 */
@Component
class DeleteLeftoverContent {

	/** Much longer than any upload takes. Younger content may belong to one whose row is not visible yet. */
	private static final Duration KEPT = Duration.ofDays(1);
	private static final Logger log = LoggerFactory.getLogger(DeleteLeftoverContent.class);

	private final FileStorage storage;
	private final StoredFiles files;
	private final Clock clock;

	DeleteLeftoverContent(FileStorage storage, StoredFiles files, Clock clock) {
		this.storage = storage;
		this.files = files;
		this.clock = clock;
	}

	/** Once a night, because it looks at every file. */
	@Scheduled(cron = "0 0 3 * * *", zone = "Asia/Colombo")
	void run() {
		Instant limit = clock.instant().minus(KEPT);
		List<FileId> old = storage.list().stream().filter(file -> file.createdAt().isBefore(limit)).toList();
		Set<FileId> listed = files.listed(old);
		old.stream().filter(file -> !listed.contains(file)).forEach(this::delete);
	}

	private void delete(FileId file) {
		try {
			storage.delete(file);
			log.info("Deleted leftover content {}", file.value());
		} catch (RuntimeException ex) {
			log.error("Leftover content {} was not deleted. The next run tries again", file.value(), ex);
		}
	}
}
