package com.weddingapp.accounts.domain;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.LongStream;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.jspecify.annotations.Nullable;

/**
 * Checks the codes of an authenticator app (ACC-17). The app makes a new one every 30 seconds from the key and the time,
 * as RFC 6238 says. Every app knows six digits and SHA-1, and not every app knows more.
 *
 * @param lastStep the half minute of the last code that was used, counted from 1970. Only later ones work
 * @param wrongTries in a row
 */
public record SecondFactor(byte[] key, long lastStep, int wrongTries, @Nullable Instant lastWrongAt) {

	/** As long as the hash, which RFC 4226 recommends. */
	public static final int KEY_BYTES = 20;

	private static final int SECONDS_PER_STEP = 30;
	private static final int MOST_WRONG_TRIES = 5;
	private static final Duration CLOSED_FOR = Duration.ofHours(1);
	private static final String LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

	public static SecondFactor create(byte[] key) {
		return new SecondFactor(key, 0, 0, null);
	}

	/** After too many wrong codes not even the right one works for a while. */
	public boolean isClosed(Instant now) {
		return wrongTries >= MOST_WRONG_TRIES && lastWrongAt != null && now.isBefore(lastWrongAt.plus(CLOSED_FOR));
	}

	/**
	 * Also takes the code before and after the current one, because few clocks are exact and typing takes time.
	 *
	 * @return how to save it once the code is used, or empty if the code is wrong or was used before
	 */
	public Optional<SecondFactor> use(String digits, Instant now) {
		long current = now.getEpochSecond() / SECONDS_PER_STEP;
		return LongStream.rangeClosed(current - 1, current + 1)
			.filter(step -> step > lastStep && MessageDigest.isEqual(code(step).getBytes(), digits.getBytes()))
			.mapToObj(step -> new SecondFactor(key, step, 0, null))
			.findFirst();
	}

	public SecondFactor afterWrongTry(Instant now) {
		return new SecondFactor(key, lastStep, wrongTries + 1, now);
	}

	/** What a person types into the app: Base32 (RFC 4648), in groups of four. */
	public String keyAsText() {
		StringBuilder text = new StringBuilder();
		int waiting = 0;
		int bits = 0;
		for (byte next : key) {
			waiting = waiting << 8 | next & 0xff;
			for (bits += 8; bits >= 5; bits -= 5) {
				text.append(LETTERS.charAt(waiting >> bits - 5 & 31));
			}
			waiting &= (1 << bits) - 1;
		}
		return text.toString().replaceAll("(.{4})(?=.)", "$1 ");
	}

	private String code(long step) {
		try {
			Mac mac = Mac.getInstance("HmacSHA1");
			mac.init(new SecretKeySpec(key, "HmacSHA1"));
			byte[] hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(step).array());
			int number = ByteBuffer.wrap(hash).getInt(hash[hash.length - 1] & 0xf) & Integer.MAX_VALUE;
			return String.format(Locale.ROOT, "%06d", number % 1_000_000);
		} catch (GeneralSecurityException ex) {
			throw new IllegalStateException("Every Java has HmacSHA1", ex);
		}
	}

	/** Logs must not contain the key. */
	@Override
	public String toString() {
		return "SecondFactor[hidden]";
	}
}
