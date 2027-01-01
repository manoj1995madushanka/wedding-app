package com.weddingapp.accounts.application;

import org.jspecify.annotations.Nullable;

/**
 * What a browser tells about itself when somebody logs in. Everything can be missing.
 *
 * @param sessionToken from an earlier login, which the new one ends
 * @param deviceToken from the last login of any account
 * @param name such as {@code Chrome}
 * @param system such as {@code Android}
 */
public record Browser(@Nullable String sessionToken, @Nullable String deviceToken, @Nullable String name,
		@Nullable String system) {

	/** Logs must not contain the tokens. */
	@Override
	public String toString() {
		return "Browser[" + name + ", " + system + "]";
	}
}
