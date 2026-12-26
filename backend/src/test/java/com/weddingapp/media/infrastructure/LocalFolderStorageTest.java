package com.weddingapp.media.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.weddingapp.media.FileId;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalFolderStorageTest {

	@TempDir
	Path folder;

	@Test
	void listsEachFileOnce() {
		LocalFolderStorage storage = new LocalFolderStorage(folder);
		FileId photo = FileId.create();
		FileId document = FileId.create();
		storage.save(photo, "small.jpg", new byte[1]);
		storage.save(photo, "large.jpg", new byte[1]);
		storage.save(document, "document.pdf", new byte[1]);

		assertThat(storage.list()).containsExactlyInAnyOrder(photo, document);
	}

	/** Whatever this storage did not make, it must never offer for deletion. */
	@Test
	void ignoresWhatIsNotOurs() throws IOException {
		Files.createFile(folder.resolve(".DS_Store"));
		Files.createDirectory(folder.resolve("holiday"));
		Files.createDirectory(folder.resolve("1-1-7001-1-1"));
		Files.createDirectory(folder.resolve(UUID.randomUUID().toString())); // version 4, so it contains no time

		assertThat(new LocalFolderStorage(folder).list()).isEmpty();
	}

	@Test
	void isEmptyBeforeTheFirstUpload() {
		assertThat(new LocalFolderStorage(folder.resolve("missing")).list()).isEmpty();
	}
}
