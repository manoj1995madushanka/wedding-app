package com.weddingapp.accounts.domain;

import java.time.Instant;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * Proof that a person agreed to something, and to which text.
 *
 * @param language in which the person read the text
 */
public record ConsentRecord(ConsentPurpose purpose, int textVersion, Locale language, Instant givenAt,
		@Nullable Instant withdrawnAt) {
}
