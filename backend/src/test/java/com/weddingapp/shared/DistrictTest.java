package com.weddingapp.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** The fixed list from docs/specs/00-foundation.md, section 5. */
class DistrictTest {

	private static final Path LANGUAGES = Path.of("../frontend/src/i18n");

	/** Names from ISO 3166-2:LK. */
	@Test
	void hasThe25DistrictsOfSriLanka() {
		assertThat(District.values()).extracting(District::name).containsExactlyInAnyOrder(
				"COLOMBO", "GAMPAHA", "KALUTARA", // Western
				"KANDY", "MATALE", "NUWARA_ELIYA", // Central
				"GALLE", "MATARA", "HAMBANTOTA", // Southern
				"JAFFNA", "KILINOCHCHI", "MANNAR", "VAVUNIYA", "MULLAITIVU", // Northern
				"BATTICALOA", "AMPARA", "TRINCOMALEE", // Eastern
				"KURUNEGALA", "PUTTALAM", // North Western
				"ANURADHAPURA", "POLONNARUWA", // North Central
				"BADULLA", "MONARAGALA", // Uva
				"RATNAPURA", "KEGALLE"); // Sabaragamuwa
	}

	/** People read the names from the frontend's texts, so a new language needs only a new folder there. */
	@Test
	void everyLanguageNamesEveryDistrict() throws IOException {
		List<String> codes = Stream.of(District.values()).map(District::name).toList();
		List<Path> languages;
		try (Stream<Path> entries = Files.list(LANGUAGES)) {
			languages = entries.filter(Files::isDirectory).toList();
		}

		assertThat(languages).isNotEmpty().allSatisfy(language -> {
			Path names = language.resolve("districts.json");
			assertThat(names).exists();
			assertThat(JsonMapper.shared().readTree(names).propertyNames()).containsExactlyInAnyOrderElementsOf(codes);
		});
	}
}
