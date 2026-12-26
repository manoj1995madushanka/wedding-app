package com.weddingapp.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.weddingapp.shared.Money.Currency;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Expected amounts come from the specs named beside them. */
class MoneyTest {

	@Test
	void isInRupees() {
		assertThat(Money.lkr("100")).isEqualTo(new Money(new BigDecimal("100"), Currency.LKR));
	}

	@Test
	void sameAmountIsEqualHoweverItIsWritten() {
		assertThat(Money.lkr("100")).isEqualTo(Money.lkr("100.0")).hasSameHashCodeAs(Money.lkr("1E+2"));
		assertThat(Money.lkr("100").amount()).isEqualTo("100.00");
	}

	@Test // 00-foundation.md: NUMERIC(14,2)
	void holdsWhatTheDatabaseHolds() {
		assertThat(Money.lkr("999999999999.99").amount()).isEqualTo("999999999999.99");
		assertThat(Money.lkr("-999999999999.99").amount()).isEqualTo("-999999999999.99");
		assertThat(Money.lkr("0").amount()).isEqualTo("0.00");
	}

	@ParameterizedTest
	@ValueSource(strings = {"100.001", "0.005", "1000000000000", "-1000000000000", "999999999999.991"})
	void refusesWhatTheDatabaseWouldRoundOrRefuse(String amount) {
		assertThatIllegalArgumentException().isThrownBy(() -> Money.lkr(amount));
	}

	/** Seven typed characters must not make the server write out a billion digits. */
	@ParameterizedTest
	@ValueSource(strings = {"1e999999999", "1e2147483647", "1e-999999999", "-1e999999999"})
	void refusesHugeExponentsAtOnce(String amount) {
		Assertions.assertTimeoutPreemptively(Duration.ofSeconds(2),
				() -> assertThatIllegalArgumentException().isThrownBy(() -> Money.lkr(amount)));
	}

	@Test // 05-wedding-budget.md: worked example
	void addsAndSubtracts() {
		Money expected = Stream.of("1650000", "250000", "180000").map(Money::lkr).reduce(Money.lkr("0"), Money::plus);

		assertThat(expected).isEqualTo(Money.lkr("2080000"));
		assertThat(expected.minus(Money.lkr("580000"))).isEqualTo(Money.lkr("1500000"));
	}

	@Test // 05-wedding-budget.md: "Negative means over budget"
	void mayBecomeNegative() {
		assertThat(Money.lkr("100").minus(Money.lkr("100.01"))).isEqualTo(Money.lkr("-0.01"));
	}

	@Test // 05-wedding-budget.md: Rounding
	void sharesOfAnOddCentAddUp() {
		Money expected = Money.lkr("100.01");
		Money bride = expected.percent(50);

		assertThat(bride).isEqualTo(Money.lkr("50.01"));
		assertThat(expected.minus(bride)).isEqualTo(Money.lkr("50.00"));
	}

	@ParameterizedTest // 05-wedding-budget.md: worked example and share from 0 to 100; 09-event-coordinators.md: COO-2
	@CsvSource({"1650000,50,825000", "180000,100,180000", "180000,0,0", "3000000,8,240000", "0.01,49,0.00", "-0.01,50,-0.01"})
	void takesAPercentage(String amount, int percent, String share) {
		assertThat(Money.lkr(amount).percent(percent)).isEqualTo(Money.lkr(share));
	}

	@Test // 07-hotels.md: HOT-4
	void multiplies() {
		assertThat(Money.lkr("6500").times(200)).isEqualTo(Money.lkr("1300000"));
	}

	@Test // 09-event-coordinators.md: COO-2, the larger of 8% of Rs. 1,000,000 and Rs. 150,000
	void compares() {
		assertThat(Money.lkr("150000")).isGreaterThan(Money.lkr("1000000").percent(8));
		assertThat(Money.lkr("150000")).isEqualByComparingTo(Money.lkr("150000.00"));
	}
}
