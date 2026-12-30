package com.weddingapp.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class KeyedHashTest {

	private final KeyedHash hashes = new KeyedHash("one key".getBytes(StandardCharsets.UTF_8));

	@Test
	void sameValueHasTheSameHash() {
		assertThat(hashes.of("phone", "+94771234567")).hasSize(32).isEqualTo(hashes.of("phone", "+94771234567"));
	}

	@Test
	void dependsOnTheValueTheUseAndTheKey() {
		KeyedHash other = new KeyedHash("another key".getBytes(StandardCharsets.UTF_8));

		assertThat(hashes.of("phone", "+94771234567"))
			.isNotEqualTo(hashes.of("phone", "+94771234568"))
			.isNotEqualTo(hashes.of("network", "+94771234567"))
			.isNotEqualTo(other.of("phone", "+94771234567"));
		assertThat(hashes.of("a", "bc")).isNotEqualTo(hashes.of("ab", "c"));
	}
}
