package com.weddingapp.accounts.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * An email address as the person typed it. Logs must never contain one, so {@link #toString} hides it.
 *
 * <p>Only the code that is sent there shows whether it exists. This just refuses what cannot be one address, such as two
 * of them or a line break. Addresses with letters outside ASCII are refused too, because few mail servers accept them.
 */
public record EmailAddress(@JsonValue String value) {

	private static final int LONGEST = 254;
	private static final Pattern ADDRESS =
			Pattern.compile("[A-Za-z0-9!#$%&'*+/=?^_`{|}~.-]{1,64}@([A-Za-z0-9-]{1,63}\\.)+[A-Za-z0-9-]{2,63}");

	public EmailAddress {
		if (value == null || value.length() > LONGEST || !ADDRESS.matcher(value).matches()) {
			throw new IllegalArgumentException("Not an email address");
		}
	}

	/** Phones like to add a space after a suggested word. */
	@JsonCreator
	public static EmailAddress parse(String text) {
		return new EmailAddress(text == null ? "" : text.strip());
	}

	/** The same for two ways to write one address. Every large provider ignores capital letters. */
	public String comparable() {
		return value.toLowerCase(Locale.ROOT);
	}

	@Override
	public String toString() {
		return "EmailAddress[hidden]";
	}
}
