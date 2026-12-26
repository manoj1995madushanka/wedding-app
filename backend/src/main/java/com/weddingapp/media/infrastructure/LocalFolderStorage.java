package com.weddingapp.media.infrastructure;

import com.weddingapp.media.FileId;
import com.weddingapp.media.domain.FileStorage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Optional;
import org.springframework.util.FileSystemUtils;

/** For development. Production needs a second version for S3-compatible storage. */
class LocalFolderStorage implements FileStorage {

	private final Path folder;

	LocalFolderStorage(Path folder) {
		this.folder = folder;
	}

	@Override
	public void save(FileId file, String part, byte[] content) {
		try {
			Files.write(Files.createDirectories(folderOf(file)).resolve(part), content);
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	@Override
	public Optional<byte[]> read(FileId file, String part) {
		try {
			return Optional.of(Files.readAllBytes(folderOf(file).resolve(part)));
		} catch (NoSuchFileException ex) {
			return Optional.empty();
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	@Override
	public void delete(FileId file) {
		try {
			FileSystemUtils.deleteRecursively(folderOf(file));
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	private Path folderOf(FileId file) {
		return folder.resolve(file.value().toString());
	}
}
