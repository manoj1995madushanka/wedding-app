package com.weddingapp.shared.infrastructure;

import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.Money;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.UUID;

/**
 * Lets the entities of every module use {@link AccountId} and {@link Money} as columns. Hibernate finds these by itself.
 *
 * <p>There is none for {@code PhoneNumber} on purpose. Contact details must be encrypted, so each entity has to choose
 * how it saves a phone number.
 */
final class ColumnConverters {

	private ColumnConverters() {
	}

	@Converter(autoApply = true)
	static class AccountIds implements AttributeConverter<AccountId, UUID> {

		@Override
		public UUID convertToDatabaseColumn(AccountId id) {
			return id == null ? null : id.value();
		}

		@Override
		public AccountId convertToEntityAttribute(UUID column) {
			return column == null ? null : new AccountId(column);
		}
	}

	/** Without this, Hibernate would save the position in the list instead of the code. */
	@Converter(autoApply = true)
	static class Currencies implements AttributeConverter<Money.Currency, String> {

		@Override
		public String convertToDatabaseColumn(Money.Currency currency) {
			return currency == null ? null : currency.name();
		}

		@Override
		public Money.Currency convertToEntityAttribute(String column) {
			return column == null ? null : Money.Currency.valueOf(column);
		}
	}
}
