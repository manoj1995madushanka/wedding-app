package com.weddingapp.shared.infrastructure;

import com.weddingapp.shared.KeyedHash;
import jakarta.validation.constraints.NotNull;
import java.util.Base64;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.encrypt.AesBytesEncryptor;
import org.springframework.security.crypto.encrypt.AesBytesEncryptor.CipherAlgorithm;
import org.springframework.security.crypto.encrypt.BytesEncryptor;
import org.springframework.validation.annotation.Validated;

/**
 * For columns that hold contact details, birth times and birth places. Ask for a {@link BytesEncryptor}. To search for
 * such a value, save its {@link KeyedHash} in a second column.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(EncryptionConfiguration.Settings.class)
class EncryptionConfiguration {

	private static final int KEY_BYTES = 32;

	/** @param key 32 random bytes in Base64. Whoever loses it loses every encrypted column */
	@Validated
	@ConfigurationProperties("encryption")
	record Settings(@NotNull String key) {
	}

	/** AES-256 in GCM mode, which also notices when somebody changed the saved bytes. */
	@Bean
	BytesEncryptor bytesEncryptor(Settings settings) {
		return new AesBytesEncryptor(new SecretKeySpec(key(settings), "AES"), null, CipherAlgorithm.GCM);
	}

	/** Has its own key, made from the same setting. */
	@Bean
	KeyedHash keyedHash(Settings settings) {
		return new KeyedHash(new KeyedHash(key(settings)).of("key", "KeyedHash"));
	}

	private static byte[] key(Settings settings) {
		byte[] key = Base64.getDecoder().decode(settings.key());
		if (key.length != KEY_BYTES) {
			throw new IllegalStateException("encryption.key must be 32 bytes in Base64, but it has " + key.length);
		}
		return key;
	}
}
