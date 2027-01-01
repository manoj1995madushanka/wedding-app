package com.weddingapp.accounts.domain;

import com.fasterxml.jackson.annotation.JsonValue;
import com.weddingapp.shared.UuidV7;
import java.util.Objects;
import java.util.UUID;

public record DeviceId(@JsonValue UUID value) {

	public DeviceId {
		Objects.requireNonNull(value);
	}

	public static DeviceId create() {
		return new DeviceId(UuidV7.create());
	}

	/** Spring calls this for an id in an address, such as {@code /me/devices/{id}}. */
	public static DeviceId of(String text) {
		return new DeviceId(UUID.fromString(text));
	}
}
