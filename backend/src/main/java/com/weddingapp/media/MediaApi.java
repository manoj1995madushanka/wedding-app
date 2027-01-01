package com.weddingapp.media;

import com.weddingapp.shared.DomainException;
import java.util.Optional;

/**
 * Keeps private photos and documents for other modules, which hold only the {@link FileId}.
 *
 * <p>This module does not know whose a file is. Check that the viewer may see it before asking for a link, and delete it
 * when the record it belongs to is erased.
 */
public interface MediaApi {

	/**
	 * Checks a photo, removes its metadata and makes every {@link PhotoSize}. The original is not kept. Takes about a
	 * second for a photo from a phone, so call it before your transaction starts: a transaction that waits keeps one of
	 * the few database connections.
	 *
	 * @param upload JPEG, PNG, WebP or HEIC
	 * @throws DomainException {@code FILE_TOO_LARGE}, {@code FILE_TYPE_NOT_ACCEPTED}, {@code PHOTO_TOO_LARGE},
	 * {@code PHOTO_NOT_READABLE}, or {@code SERVICE_UNAVAILABLE} when too many photos arrive at once
	 */
	PreparedFile preparePhoto(byte[] upload);

	/** Like {@link #preparePhoto}, but also accepts a PDF, which stays as it is. */
	PreparedFile prepareDocument(byte[] upload);

	/** Call this in the transaction that saves the id in your own record. If that fails, the file is not kept either. */
	FileId save(PreparedFile file);

	/**
	 * An address on this site that opens the file for the next five minutes. Whoever has it needs no login, so give it
	 * only to a person who may see the file.
	 *
	 * @param size a PDF has only one form, so any size opens it
	 */
	String link(FileId file, PhotoSize size);

	/**
	 * The file in its largest form, for "Download my data". Takes time, so call it outside your transaction. Empty if the
	 * file was deleted.
	 */
	Optional<Content> read(FileId file);

	/** @param extension for a file name, such as {@code jpg} */
	record Content(String extension, byte[] bytes) {
	}

	/**
	 * Links to the file stop working at once. Does nothing if the file is already gone. Call this in the transaction that
	 * changes your own record. If that fails, the file is kept.
	 */
	void delete(FileId file);
}
