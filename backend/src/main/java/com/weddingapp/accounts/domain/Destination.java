package com.weddingapp.accounts.domain;

import com.weddingapp.shared.PhoneNumber;

/**
 * Where a one-time code goes. A phone number starts with + and an email address contains @, so they are never equal.
 */
public record Destination(String value) {

	public static Destination of(PhoneNumber phone) {
		return new Destination(phone.value());
	}

	public static Destination of(EmailAddress email) {
		return new Destination(email.comparable());
	}

	/** Logs must never contain contact details. */
	@Override
	public String toString() {
		return "Destination[hidden]";
	}
}
