package com.weddingapp.media.domain;

import com.weddingapp.media.FileId;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;

/** Knows which files exist. A file whose content is still in {@link FileStorage} but is not listed here is deleted. */
public interface StoredFiles {

	void add(FileId file, FileType type);

	Optional<FileType> typeOf(FileId file);

	/** @return those of the files that exist */
	Set<FileId> listed(Collection<FileId> files);

	/** @return false if the file did not exist */
	boolean remove(FileId file);
}
