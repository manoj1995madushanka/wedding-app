package com.weddingapp.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Instant;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The layout is from RFC 9562, section 5.7. */
class UuidV7Test {

	@Test
	void isVersion7() {
		assertThat(Stream.generate(UuidV7::create).limit(1000))
			.allMatch(id -> id.version() == 7)
			.allMatch(id -> id.variant() == 2);
	}

	@Test
	void startsWithTheTimeInMilliseconds() {
		long before = System.currentTimeMillis();
		UUID id = UuidV7.create();
		long after = System.currentTimeMillis();

		long time = Long.parseLong(id.toString().replace("-", "").substring(0, 12), 16);

		assertThat(time).isBetween(before, after);
	}

	/** The example is from RFC 9562, appendix A.6. */
	@Test
	void tellsWhenAnIdWasCreated() {
		UUID example = UUID.fromString("017f22e2-79b0-7cc3-98c4-dc0c0c07398f");

		assertThat(UuidV7.timeOf(example)).isEqualTo(Instant.parse("2022-02-22T19:22:22Z"));
	}

	@Test
	void otherIdsHaveNoTime() {
		assertThatIllegalArgumentException().isThrownBy(() -> UuidV7.timeOf(UUID.randomUUID()));
	}

	@Test
	void neverRepeats() {
		assertThat(Stream.generate(UuidV7::create).limit(100_000)).doesNotHaveDuplicates();
	}
}
