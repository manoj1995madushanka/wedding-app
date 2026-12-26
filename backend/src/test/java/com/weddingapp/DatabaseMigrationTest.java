package com.weddingapp;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.core.ApplicationModules;

@IntegrationTest
class DatabaseMigrationTest {

	@Autowired
	JdbcClient jdbc;

	@Test
	void everyModuleHasItsOwnSchema() {
		List<String> modules = ApplicationModules.of(WeddingApplication.class).stream()
			.map(module -> module.getIdentifier().toString())
			.filter(name -> !name.equals("shared"))
			.toList();

		List<String> schemas = jdbc.sql("SELECT nspname FROM pg_namespace").query(String.class).list();

		assertThat(schemas).containsAll(modules);
	}
}
