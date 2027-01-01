package com.weddingapp.accounts.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** ACC-17 in docs/specs/01-accounts.md. */
class SecondFactorTest {

	/** From RFC 6238, appendix B. It has eight digits, of which ours are the last six. */
	private final SecondFactor factor = SecondFactor.create("12345678901234567890".getBytes(StandardCharsets.US_ASCII));
	private final Instant now = Instant.ofEpochSecond(1111111109);

	@ParameterizedTest
	@CsvSource({"59, 287082", "1111111109, 081804", "1111111111, 050471", "1234567890, 005924", "2000000000, 279037",
			"20000000000, 353130"})
	void acc17_acceptsTheCodesOfEveryAuthenticatorApp(long time, String code) {
		assertThat(factor.use(code, Instant.ofEpochSecond(time))).isPresent();
	}

	@Test
	void acc17_acceptsTheCodeBeforeAndAfterButNoOther() {
		Instant start = Instant.ofEpochSecond(1111111110); // the first second of 050471

		assertThat(factor.use("050471", start.minusSeconds(31))).isEmpty();
		assertThat(factor.use("050471", start.minusSeconds(30))).isPresent();
		assertThat(factor.use("050471", start.plusSeconds(59))).isPresent();
		assertThat(factor.use("050471", start.plusSeconds(60))).isEmpty();
	}

	@Test
	void acc17_noCodeWorksTwiceAndNoOlderOneAfterIt() {
		Instant later = Instant.ofEpochSecond(1111111111);
		SecondFactor used = factor.use("050471", later).orElseThrow();

		assertThat(used.use("050471", later)).isEmpty();
		assertThat(used.use("081804", later)).as("the one before").isEmpty();
	}

	@Test
	void acc17_closesForAnHourAfterFiveWrongCodesInARow() {
		SecondFactor tried = factor;
		for (int i = 0; i < 5; i++) {
			assertThat(tried.isClosed(now)).isFalse();
			tried = tried.afterWrongTry(now);
		}

		assertThat(tried.isClosed(now)).isTrue();
		assertThat(tried.isClosed(now.plus(Duration.ofHours(1)).minusSeconds(1))).isTrue();
		assertThat(tried.isClosed(now.plus(Duration.ofHours(1)))).isFalse();
		Instant next = now.plus(Duration.ofHours(1));
		assertThat(tried.afterWrongTry(next).isClosed(next)).as("one more wrong code closes it again").isTrue();
	}

	@Test
	void acc17_aRightCodeStartsTheCountAgain() {
		SecondFactor used = factor.afterWrongTry(now).afterWrongTry(now).use("081804", now).orElseThrow();

		assertThat(used.wrongTries()).isZero();
	}

	/** The same key in Base32, as in the test data of other implementations. */
	@Test
	void showsTheKeyAsAppsExpectIt() {
		assertThat(factor.keyAsText()).isEqualTo("GEZD GNBV GY3T QOJQ GEZD GNBV GY3T QOJQ");
		assertThat(factor).hasToString("SecondFactor[hidden]");
	}
}
