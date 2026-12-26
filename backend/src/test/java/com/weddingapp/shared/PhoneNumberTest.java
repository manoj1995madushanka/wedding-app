package com.weddingapp.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PhoneNumberTest {

	@ParameterizedTest // 00-foundation.md, section 5
	@ValueSource(strings = {"+94771234567", "077 123 4567", "0771234567", "077-1234567", "+94 77 123 4567",
			"+94 (0)77 123 4567", "0094 77 123 4567", "94771234567", "771234567", "  077 123 4567 "})
	void sriLankanNumberIsTheSameHoweverItIsWritten(String text) {
		assertThat(PhoneNumber.parse(text).value()).isEqualTo("+94771234567");
	}

	@ParameterizedTest // 01-accounts.md, ACC-2
	@CsvSource({"+44 7400 123456,+447400123456", "+61 412 345 678,+61412345678", "+1 (650) 253-0000,+16502530000",
			"+971 50 123 4567,+971501234567", "+39 06 1234 5678,+390612345678", "011 234 5678,+94112345678"})
	void acceptsLandlinesAndNumbersOfAnyCountry(String text, String expected) {
		assertThat(PhoneNumber.parse(text).value()).isEqualTo(expected);
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = {" ", "hello", "119", "077 123 456", "077 123 45678", "+94 77 123 456", "+999 123 456 789",
			"0800 FLOWERS", "077 123 4567 ext. 5", "077 123 4567 # 5", "077 123 4567 / 071 234 5678"})
	void refusesAnythingElse(String text) {
		assertThatIllegalArgumentException().isThrownBy(() -> PhoneNumber.parse(text));
	}

	/** The rules for real numbers change with each library version, and a saved number must stay readable. */
	@Test
	void savedNumberOnlyNeedsTheRightForm() {
		assertThat(new PhoneNumber("+94001234567").value()).isEqualTo("+94001234567");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = {"0771234567", "+94 77 123 4567", "+0771234567", "+94771234567\n", "+1234567890123456"})
	void savedNumberInAnotherFormIsRefused(String value) {
		assertThatIllegalArgumentException().isThrownBy(() -> new PhoneNumber(value));
	}

	@Test // 00-foundation.md, section 10: logs never contain phone numbers
	void staysOutOfLogs() {
		assertThat(PhoneNumber.parse("077 123 4567").toString()).doesNotContainPattern("\\d");
		assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> PhoneNumber.parse("077 123 456"))
			.satisfies(ex -> assertThat(ex).hasNoCause().message().doesNotContain("077", "123", "456"));
		assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> new PhoneNumber("077 123 456"))
			.satisfies(ex -> assertThat(ex).hasNoCause().message().doesNotContain("077", "123", "456"));
	}
}
