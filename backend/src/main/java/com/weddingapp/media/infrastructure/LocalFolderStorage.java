package com.weddingapp.media.infrastructure;

import com.weddingapp.media.FileId;
import com.weddingapp.media.domain.FileStorage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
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

	@Override
	public List<FileId> list() {
		if (!Files.isDirectory(folder)) {
			return List.of(); // nothing was saved yet
		}
		try (Stream<Path> entries = Files.list(folder)) {
			return entries.flatMap(entry -> idFrom(entry.getFileName().toString()).stream()).toList();
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	private static Optional<FileId> idFrom(String name) {
		try {
			UUID id = UUID.fromString(name);
			// Java also reads short forms such as "1-1-1-1-1". We never write those.
			return id.version() == 7 && id.toString().equals(name) ? Optional.of(new FileId(id)) : Optional.empty();
		} catch (IllegalArgumentException ex) {
			return Optional.empty();
		}
	}

	private Path folderOf(FileId file) {
		return folder.resolve(file.value().toString());
	}
}
