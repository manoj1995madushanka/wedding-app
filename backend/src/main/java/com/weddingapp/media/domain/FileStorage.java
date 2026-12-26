package com.weddingapp.media.domain;

import com.weddingapp.media.FileId;
import java.util.List;
import java.util.Optional;

/** Where the content of files is kept. One file can have several parts, such as the sizes of a photo. */
public interface FileStorage {

	void save(FileId file, String part, byte[] content);

	Optional<byte[]> read(FileId file, String part);

	/** Removes every part. Does nothing if there is none. */
	void delete(FileId file);

	/** Every file that has at least one part. Leaves out anything that this storage did not make. */
	List<FileId> list();
}
