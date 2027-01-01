package com.weddingapp.notification.domain;

import com.fasterxml.jackson.annotation.JsonValue;
import com.weddingapp.shared.UuidV7;
import java.util.Objects;
import java.util.UUID;

public record NotificationId(@JsonValue UUID value) {

	public NotificationId {
		Objects.requireNonNull(value);
	}

	public static NotificationId create() {
		return new NotificationId(UuidV7.create());
	}

	/** Spring calls this for an id in an address. */
	public static NotificationId of(String text) {
		return new NotificationId(UUID.fromString(text));
	}
}
