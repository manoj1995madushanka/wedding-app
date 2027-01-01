package com.weddingapp.accounts.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The texts are in the frontend, and the server only accepts the newest. If the two differ, nobody can sign up. */
class ConsentPurposeTest {

	@Test
	void acc8_everyPurposeHasEveryTextUpToItsNumber() throws IOException {
		JsonNode texts = JsonMapper.shared().readTree(Files.readString(Path.of("../frontend/src/i18n/en/consents.json")));

		assertThat(texts.propertyNames()).containsExactlyInAnyOrderElementsOf(
				Stream.of(ConsentPurpose.values()).map(Enum::name).toList());
		assertThat(ConsentPurpose.values()).allSatisfy(purpose -> {
			List<String> numbers = IntStream.rangeClosed(1, purpose.textVersion()).mapToObj(String::valueOf).toList();
			assertThat(texts.get(purpose.name()).propertyNames()).containsExactlyInAnyOrderElementsOf(numbers);
		});
	}
}
