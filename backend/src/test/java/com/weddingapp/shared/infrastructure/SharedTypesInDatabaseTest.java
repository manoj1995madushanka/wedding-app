package com.weddingapp.shared.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.weddingapp.IntegrationTest;
import com.weddingapp.WeddingApplication;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.District;
import com.weddingapp.shared.Money;
import com.weddingapp.shared.PhoneNumber;
import com.weddingapp.shared.UuidV7;
import jakarta.persistence.EntityManager;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.events.core.EventSerializer;
import org.springframework.transaction.support.TransactionTemplate;
import samples.SampleRow;

/** Columns have the types from docs/specs/00-foundation.md, section 5. Hibernate checks them when the test starts. */
@IntegrationTest
@Import(SharedTypesInDatabaseTest.SampleTable.class)
class SharedTypesInDatabaseTest {

	@TestConfiguration(proxyBeanMethods = false)
	@EntityScan(basePackageClasses = {WeddingApplication.class, SampleRow.class})
	static class SampleTable {

		@Bean
		FlywayMigrationStrategy migrateAndAddTheSampleTable(DataSource database) {
			return flyway -> {
				flyway.migrate();
				JdbcClient.create(database).sql("""
						CREATE TABLE public.sample_row (
						  id UUID PRIMARY KEY,
						  account_id UUID NOT NULL,
						  district TEXT NOT NULL,
						  planned_amount NUMERIC(14,2) NOT NULL,
						  planned_currency TEXT NOT NULL,
						  agreed_amount NUMERIC(14,2),
						  agreed_currency TEXT)""").update();
			};
		}
	}

	record Columns(UUID accountId, String district, String plannedAmount, String plannedCurrency,
			String agreedAmount, String agreedCurrency) {
	}

	record SomethingAgreed(AccountId accountId, PhoneNumber phone, District district, Money amount) {
	}

	@Autowired
	EventSerializer serializer;

	@Autowired
	EntityManager database;

	@Autowired
	TransactionTemplate transaction;

	@Autowired
	JdbcClient jdbc;

	@Test
	void savesAndReadsEveryType() {
		SampleRow row = new SampleRow();
		row.id = UuidV7.create();
		row.accountId = AccountId.create();
		row.district = District.NUWARA_ELIYA;
		row.planned = Money.lkr("999999999999.99");
		transaction.executeWithoutResult(status -> database.persist(row));

		Columns saved = jdbc.sql("SELECT *, planned_amount::text FROM public.sample_row WHERE id = ?").param(row.id)
			.query(Columns.class).single();
		SampleRow read = database.createQuery("FROM SampleRow WHERE accountId = :accountId", SampleRow.class)
			.setParameter("accountId", row.accountId)
			.getSingleResult();

		assertThat(saved).isEqualTo(new Columns(row.accountId.value(), "NUWARA_ELIYA",
				"999999999999.99", "LKR", null, null));
		assertThat(read).isNotSameAs(row).usingRecursiveComparison().isEqualTo(row);
	}

	/** An event that failed is read from the database again before the next try. */
	@Test
	void savedEventKeepsEveryType() {
		SomethingAgreed event = new SomethingAgreed(AccountId.create(), PhoneNumber.parse("077 123 4567"), District.KANDY,
				Money.lkr("1650000"));

		Object saved = serializer.serialize(event);

		assertThat(serializer.deserialize(saved, SomethingAgreed.class)).isEqualTo(event);
	}
}
