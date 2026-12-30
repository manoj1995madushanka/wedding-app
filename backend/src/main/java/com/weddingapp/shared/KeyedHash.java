package com.weddingapp.shared;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Makes a hash that nobody can make without the application's key (HMAC-SHA-256).
 *
 * <p>Use it to find a row by a value that is saved encrypted, such as a phone number, and for short secrets, such as a
 * one-time code. There are so few of those that a plain hash could be reversed by trying them all.
 */
public final class KeyedHash {

	private static final String ALGORITHM = "HmacSHA256";

	private final SecretKeySpec key;

	public KeyedHash(byte[] key) {
		this.key = new SecretKeySpec(key, ALGORITHM);
	}

	/** @param use what the value is, such as {@code phone}. The same value has another hash for another use */
	public byte[] of(String use, String value) {
		try {
			Mac mac = Mac.getInstance(ALGORITHM);
			mac.init(key);
			mac.update(use.getBytes(StandardCharsets.UTF_8));
			mac.update((byte) 0);
			return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
		} catch (GeneralSecurityException ex) {
			throw new IllegalStateException("Every Java has " + ALGORITHM, ex);
		}
	}
}
