package com.weddingapp.shared;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Objects;
import java.util.UUID;

/**
 * Identifies one Account.
 *
 * <p>Each aggregate gets its own id type like this one, so that ids cannot be mixed up. An id type belongs to the module
 * that owns the aggregate. This one is here because {@code notification} needs it and may not depend on
 * {@code accounts}.
 */
public record AccountId(@JsonValue UUID value) {

	public AccountId {
		Objects.requireNonNull(value);
	}

	public static AccountId create() {
		return new AccountId(UuidV7.create());
	}

	/** Spring calls this for an id in an address, such as {@code /accounts/{id}}. */
	public static AccountId of(String text) {
		return new AccountId(UUID.fromString(text));
	}
}
