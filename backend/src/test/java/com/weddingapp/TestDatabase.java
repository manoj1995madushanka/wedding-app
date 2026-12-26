package com.weddingapp;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * One real PostgreSQL for the whole test run.
 *
 * <p>The container is not a Spring bean on purpose. Spring would stop it when the first test context closes, while
 * other contexts still use it. Testcontainers removes it after the run.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestDatabase {

	private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7") // as in compose.yaml
		.withDatabaseName("wedding")
		.withUsername("wedding"); // also the name of a schema, which changes where PostgreSQL looks first

	@Bean
	DynamicPropertyRegistrar databaseAddress() {
		POSTGRES.start();
		return registry -> {
			registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
			registry.add("spring.datasource.username", POSTGRES::getUsername);
			registry.add("spring.datasource.password", POSTGRES::getPassword);
		};
	}
}
