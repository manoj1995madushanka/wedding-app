package com.weddingapp.media.application;

import com.weddingapp.media.FileId;
import com.weddingapp.media.MediaApi;
import com.weddingapp.media.PhotoSize;
import com.weddingapp.media.PreparedFile;
import com.weddingapp.media.domain.FileStorage;
import com.weddingapp.media.domain.FileType;
import com.weddingapp.media.domain.LinkSigner;
import com.weddingapp.media.domain.PhotoProcessor;
import com.weddingapp.media.domain.StoredFiles;
import com.weddingapp.media.domain.UploadFormat;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
class MediaFiles implements MediaApi {

	/** application.yaml stops larger uploads earlier, before they are read completely. */
	private static final int MOST_BYTES = 10 * 1024 * 1024;
	private static final Set<UploadFormat> PHOTOS = EnumSet.complementOf(EnumSet.of(UploadFormat.PDF));
	private static final Set<UploadFormat> DOCUMENTS = EnumSet.allOf(UploadFormat.class);

	private final PhotoProcessor photos;
	private final FileStorage storage;
	private final StoredFiles files;
	private final LinkSigner links;
	private final TransactionTemplate transaction;
	private final ApplicationEventPublisher events;

	MediaFiles(PhotoProcessor photos, FileStorage storage, StoredFiles files, LinkSigner links,
			TransactionTemplate transaction, ApplicationEventPublisher events) {
		this.photos = photos;
		this.storage = storage;
		this.files = files;
		this.links = links;
		this.transaction = transaction;
		this.events = events;
	}

	private record Prepared(FileType type, Map<PhotoSize, byte[]> parts) implements PreparedFile {
	}

	@Override
	public PreparedFile preparePhoto(byte[] upload) {
		return prepare(upload, PHOTOS);
	}

	@Override
	public PreparedFile prepareDocument(byte[] upload) {
		return prepare(upload, DOCUMENTS);
	}

	@Override
	public FileId save(PreparedFile prepared) {
		Prepared content = (Prepared) prepared;
		return transaction.execute(status -> {
			FileId file = FileId.create();
			deleteContentAfterRollback(file);
			content.parts().forEach((size, bytes) -> storage.save(file, content.type().partFor(size), bytes));
			files.add(file, content.type());
			return file;
		});
	}

	@Override
	public String link(FileId file, PhotoSize size) {
		LinkSigner.Signature signature = links.sign(file, size);
		return "/api/v1/files/%s/%s?expires=%d&signature=%s"
			.formatted(file.value(), size, signature.expires(), signature.value());
	}

	@Override
	public Optional<Content> read(FileId file) {
		return files.typeOf(file).map(type -> type.partFor(PhotoSize.LARGE))
			.flatMap(part -> storage.read(file, part)
				.map(bytes -> new Content(part.substring(part.lastIndexOf('.') + 1), bytes)));
	}

	@Override
	public void delete(FileId file) {
		transaction.executeWithoutResult(status -> {
			if (files.remove(file)) {
				events.publishEvent(new FileDeleted(file));
			}
		});
	}

	private PreparedFile prepare(byte[] upload, Set<UploadFormat> accepted) {
		if (upload.length > MOST_BYTES) {
			throw new DomainException(Kind.INVALID, "FILE_TOO_LARGE");
		}
		UploadFormat format = UploadFormat.of(upload).filter(accepted::contains)
			.orElseThrow(() -> new DomainException(Kind.INVALID, "FILE_TYPE_NOT_ACCEPTED"));
		if (format == UploadFormat.PDF) {
			return new Prepared(FileType.PDF, Map.of(PhotoSize.LARGE, upload));
		}
		return new Prepared(FileType.PHOTO, photos.process(upload, format));
	}

	/** The storage does not take part in the transaction, so a rollback leaves the content behind. */
	private void deleteContentAfterRollback(FileId file) {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int status) {
				if (status == STATUS_ROLLED_BACK) {
					storage.delete(file);
				}
			}
		});
	}
}
