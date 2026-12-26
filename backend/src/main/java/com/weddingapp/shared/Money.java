package com.weddingapp.shared;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonFormat.Shape;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * An amount with exactly two decimals, as in {@code NUMERIC(14,2)}. It may be negative, for example when a budget is
 * overspent. A limit such as "zero or more" belongs to the module that has the rule.
 *
 * <p>In JSON the amount is text, because JavaScript would read a number as a {@code double}.
 */
public record Money(@JsonFormat(shape = Shape.STRING) BigDecimal amount, Currency currency)
		implements Comparable<Money> {

	private static final int DECIMALS = 2;
	private static final int WHOLE_DIGITS = 12;

	/**
	 * @throws IllegalArgumentException if the amount does not fit. It is never rounded silently.
	 */
	public Money {
		if (amount == null || currency == null) {
			throw new IllegalArgumentException("Money needs an amount and a currency");
		}
		// Look at the size before setScale, which would write out every digit of an amount such as 1e999999999.
		BigDecimal shortest = amount.stripTrailingZeros();
		if (shortest.scale() > DECIMALS || (long) shortest.precision() - shortest.scale() > WHOLE_DIGITS) {
			throw new IllegalArgumentException(
					"Money has at most " + WHOLE_DIGITS + " whole digits and " + DECIMALS + " decimals");
		}
		amount = shortest.setScale(DECIMALS);
	}

	public static Money lkr(String amount) {
		return new Money(new BigDecimal(amount), Currency.LKR);
	}

	public Money plus(Money other) {
		return new Money(amount.add(other.amount), currency);
	}

	public Money minus(Money other) {
		return new Money(amount.subtract(other.amount), currency);
	}

	public Money times(int factor) {
		return new Money(amount.multiply(BigDecimal.valueOf(factor)), currency);
	}

	/**
	 * Rounds half a cent away from zero: 50.005 becomes 50.01. To split an amount in two, take the second part with
	 * {@link #minus}, so that both parts always add up.
	 */
	public Money percent(int percent) {
		BigDecimal share = amount.multiply(BigDecimal.valueOf(percent)).movePointLeft(2);
		return new Money(share.setScale(DECIMALS, RoundingMode.HALF_UP), currency);
	}

	@Override
	public int compareTo(Money other) {
		return amount.compareTo(other.amount);
	}

	/** Before adding a second one, make {@link Money} refuse to add or compare different currencies. */
	public enum Currency {
		LKR
	}
}
