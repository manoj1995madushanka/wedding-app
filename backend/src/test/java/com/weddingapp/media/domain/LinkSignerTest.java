package com.weddingapp.media.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.weddingapp.TestClock;
import com.weddingapp.media.FileId;
import com.weddingapp.media.PhotoSize;
import com.weddingapp.media.domain.LinkSigner.Signature;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 00-foundation.md, section 7: "a signed link that lasts five minutes". */
class LinkSignerTest {

	private static final String KEY = "a-key-for-this-test-of-32-letters";
	private static final FileId FILE = FileId.of("0197f3a2-6c1e-7b3a-9d52-1f0e8a7c4b21");

	private final TestClock clock = new TestClock();
	private final LinkSigner signer = new LinkSigner(KEY, clock);
	private final Signature signature = signer.sign(FILE, PhotoSize.SMALL);

	@Test
	void lastsFiveMinutes() {
		clock.advance(Duration.ofMinutes(5).minusSeconds(1));
		assertThat(signer.isValid(FILE, PhotoSize.SMALL, signature)).isTrue();

		clock.advance(Duration.ofSeconds(1));
		assertThat(signer.isValid(FILE, PhotoSize.SMALL, signature)).isFalse();
	}

	/** Worked out with: printf '%s' "$FILE/SMALL/1799987700" | openssl dgst -sha256 -hmac "$KEY" -binary | base64 */
	@Test
	void isHmacSha256() {
		assertThat(signature).isEqualTo(new Signature(1799987700, "oulSZ_AjCWHu1DTL887FO658XHqusGdR8MBE8rPbEyQ"));
	}

	@Test
	void opensOnlyTheFileAndSizeItWasMadeFor() {
		assertThat(signer.isValid(FileId.create(), PhotoSize.SMALL, signature)).isFalse();
		assertThat(signer.isValid(FILE, PhotoSize.LARGE, signature)).isFalse();
	}

	@Test
	void cannotBeMadeToLastLonger() {
		Signature longer = new Signature(signature.expires() + 1, signature.value());

		assertThat(signer.isValid(FILE, PhotoSize.SMALL, longer)).isFalse();
	}

	@ParameterizedTest
	@ValueSource(strings = {"", "x", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"})
	void cannotBeGuessed(String value) {
		assertThat(signer.isValid(FILE, PhotoSize.SMALL, new Signature(signature.expires(), value))).isFalse();
	}

	@Test
	void anotherKeyMakesOtherLinks() {
		LinkSigner other = new LinkSigner(KEY.toUpperCase(), clock);

		assertThat(other.isValid(FILE, PhotoSize.SMALL, signature)).isFalse();
	}
}
