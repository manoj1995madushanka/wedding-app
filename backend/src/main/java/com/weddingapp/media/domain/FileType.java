package com.weddingapp.media.domain;

import com.weddingapp.media.PhotoSize;
import java.util.Locale;

/** What a file is after it was saved. The database keeps the name, so do not rename these. */
public enum FileType {
	PHOTO("image/jpeg") {
		@Override
		public String partFor(PhotoSize size) {
			return size.name().toLowerCase(Locale.ROOT) + ".jpg";
		}
	},
	PDF("application/pdf") {
		@Override
		public String partFor(PhotoSize size) {
			return "document.pdf";
		}
	};

	private final String contentType;

	FileType(String contentType) {
		this.contentType = contentType;
	}

	public String contentType() {
		return contentType;
	}

	/** The part in {@link FileStorage} to open when somebody asks for this size. */
	public abstract String partFor(PhotoSize size);
}
