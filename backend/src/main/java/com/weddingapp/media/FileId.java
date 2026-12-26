package com.weddingapp.media;

import com.fasterxml.jackson.annotation.JsonValue;
import com.weddingapp.shared.UuidV7;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Identifies one saved photo or document. Other modules keep only this. */
public record FileId(@JsonValue UUID value) {

	public FileId {
		Objects.requireNonNull(value);
	}

	public static FileId create() {
		return new FileId(UuidV7.create());
	}

	public Instant createdAt() {
		return UuidV7.timeOf(value);
	}

	/** Spring calls this for an id in an address, such as {@code /files/{id}}. */
	public static FileId of(String text) {
		return new FileId(UUID.fromString(text));
	}
}
