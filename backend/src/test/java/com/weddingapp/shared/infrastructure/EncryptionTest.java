package com.weddingapp.shared.infrastructure;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatException;

import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.crypto.encrypt.BytesEncryptor;

/** 00-foundation.md, section 10. */
class EncryptionTest {

	private static final byte[] PHONE = "+94771234567".getBytes(UTF_8);

	private final ApplicationContextRunner application = new ApplicationContextRunner()
		.withUserConfiguration(EncryptionConfiguration.class);

	@Test
	void onlyTheSameKeyReadsItAgain() {
		byte[] saved = encryptor(1).encrypt(PHONE);

		assertThat(encryptor(1).decrypt(saved)).isEqualTo(PHONE);
		assertThatException().isThrownBy(() -> encryptor(2).decrypt(saved));
	}

	@Test
	void changedBytesAreRefused() {
		byte[] saved = encryptor(1).encrypt(PHONE);
		saved[saved.length - 1]++;

		assertThatException().isThrownBy(() -> encryptor(1).decrypt(saved));
	}

	@Test
	void sameTextLooksDifferentEachTime() {
		assertThat(encryptor(1).encrypt(PHONE)).isNotEqualTo(encryptor(1).encrypt(PHONE));
	}

	@Test
	void doesNotStartWithoutAKey() {
		application.run(context -> assertThat(context).hasFailed());
	}

	@ParameterizedTest // 16 bytes would work, but give weaker encryption than promised
	@ValueSource(ints = {16, 31, 33})
	void doesNotStartWithAKeyOfAnotherLength(int length) {
		application.withPropertyValues("encryption.key=" + Base64.getEncoder().encodeToString(new byte[length]))
			.run(context -> assertThat(context).getFailure().rootCause()
				.hasMessage("encryption.key must be 32 bytes in Base64, but it has " + length));
	}

	private static BytesEncryptor encryptor(int seed) {
		byte[] key = new byte[32];
		key[0] = (byte) seed;
		return new EncryptionConfiguration().bytesEncryptor(
				new EncryptionConfiguration.Settings(Base64.getEncoder().encodeToString(key)));
	}
}
