package com.weddingapp.media.domain;

import com.weddingapp.media.FileId;
import java.util.Optional;

/** Knows which files exist. A file whose content is still in {@link FileStorage} but is not listed here is deleted. */
public interface StoredFiles {

	void add(FileId file, FileType type);

	Optional<FileType> typeOf(FileId file);

	/** @return false if the file did not exist */
	boolean remove(FileId file);
}
