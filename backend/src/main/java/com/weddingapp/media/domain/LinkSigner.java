package com.weddingapp.media.domain;

import com.weddingapp.media.FileId;
import com.weddingapp.media.PhotoSize;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Makes links that open one size of one file until they end. Nobody without the key can make or change one. */
public final class LinkSigner {

	private static final Duration LIFETIME = Duration.ofMinutes(5);
	private static final String ALGORITHM = "HmacSHA256";

	private final SecretKeySpec key;
	private final Clock clock;

	public LinkSigner(String key, Clock clock) {
		this.key = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), ALGORITHM);
		this.clock = clock;
	}

	/** @param expires seconds since 1970 */
	public record Signature(long expires, String value) {
	}

	public Signature sign(FileId file, PhotoSize size) {
		long expires = clock.instant().plus(LIFETIME).getEpochSecond();
		return new Signature(expires, valueFor(file, size, expires));
	}

	public boolean isValid(FileId file, PhotoSize size, Signature signature) {
		byte[] expected = valueFor(file, size, signature.expires()).getBytes(StandardCharsets.UTF_8);
		// Takes equally long for every wrong value, so its duration does not help to guess the right one.
		boolean ours = MessageDigest.isEqual(expected, signature.value().getBytes(StandardCharsets.UTF_8));
		return ours && clock.instant().getEpochSecond() < signature.expires();
	}

	private String valueFor(FileId file, PhotoSize size, long expires) {
		try {
			Mac mac = Mac.getInstance(ALGORITHM);
			mac.init(key);
			String link = file.value() + "/" + size + "/" + expires;
			return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(link.getBytes(StandardCharsets.UTF_8)));
		} catch (GeneralSecurityException ex) {
			throw new IllegalStateException(ex);
		}
	}
}
