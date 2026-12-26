package com.weddingapp.media.application;

import com.weddingapp.media.FileId;
import com.weddingapp.media.PhotoSize;
import com.weddingapp.media.domain.FileStorage;
import com.weddingapp.media.domain.LinkSigner;
import com.weddingapp.media.domain.LinkSigner.Signature;
import com.weddingapp.media.domain.StoredFiles;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import org.springframework.stereotype.Component;

/** Gives the content to anybody with a valid link. The module that asked for the link decided who gets it. */
@Component
public class OpenLink {

	private final LinkSigner links;
	private final StoredFiles files;
	private final FileStorage storage;

	OpenLink(LinkSigner links, StoredFiles files, FileStorage storage) {
		this.links = links;
		this.files = files;
		this.storage = storage;
	}

	public record Content(String type, byte[] bytes) {
	}

	public Content open(FileId file, PhotoSize size, Signature signature) {
		if (!links.isValid(file, size, signature)) {
			throw new DomainException(Kind.FORBIDDEN, "LINK_NOT_VALID");
		}
		// The content can be missing although the file was still listed, when somebody deletes it at this moment.
		return files.typeOf(file)
			.flatMap(type -> storage.read(file, type.partFor(size)).map(bytes -> new Content(type.contentType(), bytes)))
			.orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "NOT_FOUND"));
	}
}
