package com.weddingapp.notification.domain;

import com.weddingapp.shared.PhoneNumber;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/** How to reach an account outside the app. */
public record Recipient(PhoneNumber phone, @Nullable String email, Locale language) {

	/** Logs must never contain contact details. */
	@Override
	public String toString() {
		return "Recipient[hidden]";
	}
}
