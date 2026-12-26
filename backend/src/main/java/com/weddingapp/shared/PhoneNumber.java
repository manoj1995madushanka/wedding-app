package com.weddingapp.shared;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat;
import com.google.i18n.phonenumbers.Phonenumber;
import java.util.regex.Pattern;

/**
 * A phone number of any country in E.164 form, such as {@code +94771234567}.
 *
 * <p>Logs must never contain phone numbers, so {@link #toString} and the error messages hide it. Use {@link #value}
 * where the number itself is needed.
 */
public record PhoneNumber(@JsonValue String value) {

	private static final Pattern E164 = Pattern.compile("\\+[1-9][0-9]{6,14}");
	private static final PhoneNumberUtil NUMBERS = PhoneNumberUtil.getInstance();

	/** For a number that was saved before. Use {@link #parse} for what a person typed. */
	public PhoneNumber {
		if (value == null || !E164.matcher(value).matches()) {
			throw new IllegalArgumentException("Not in E.164 form");
		}
	}

	/**
	 * Reads a number the way people write it. Without a country code it is Sri Lankan: {@code 077 123 4567}.
	 *
	 * @throws IllegalArgumentException if no country has such a number
	 */
	@JsonCreator
	public static PhoneNumber parse(String text) {
		// The library reads letters as an extension, or as the digits on old keypads. Neither is one plain number.
		if (text == null || text.chars().anyMatch(Character::isLetter)) {
			throw notANumber();
		}
		try {
			Phonenumber.PhoneNumber number = NUMBERS.parse(text, "LK");
			if (number.hasExtension() || !NUMBERS.isValidNumber(number)) {
				throw notANumber();
			}
			return new PhoneNumber(NUMBERS.format(number, PhoneNumberFormat.E164));
		} catch (NumberParseException ex) {
			throw notANumber();
		}
	}

	private static IllegalArgumentException notANumber() {
		return new IllegalArgumentException("Not a phone number");
	}

	@Override
	public String toString() {
		return "PhoneNumber[hidden]";
	}
}
