package com.weddingapp;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/** Rules from docs/specs/00-foundation.md, sections 1 and 3. */
class ModuleStructureTest {

	private final ApplicationModules modules = ApplicationModules.of(WeddingApplication.class);

	@Test
	void everyModuleFromTheSpecExists() {
		assertThat(modules.stream().map(module -> module.getIdentifier().toString())).containsExactlyInAnyOrder(
				"accounts", "matrimony", "membership", "horoscope", "wedding", "marketplace", "notification", "media",
				"shared");
	}

	@Test
	void modulesUseOnlyWhatTheyMay() {
		modules.verify();
	}

	@Test
	void domainCodeKnowsNothingAboutFrameworks() {
		noClasses().that().resideInAPackage("com.weddingapp.*.domain..")
			.should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "org.hibernate..",
					"jakarta.persistence..", "jakarta.servlet..", "java.net.http..")
			.allowEmptyShould(true)
			.check(new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests())
				.importPackages("com.weddingapp"));
	}
}
