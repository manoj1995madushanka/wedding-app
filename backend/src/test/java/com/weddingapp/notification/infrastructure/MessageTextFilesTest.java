package com.weddingapp.notification.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.weddingapp.notification.Template;
import com.weddingapp.notification.Template.Channel;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 00-foundation.md, sections 6 and 8. A new language is checked without changing this file. */
class MessageTextFilesTest {

	private static final Pattern FILLED_IN = Pattern.compile("\\{\\{.*?}}");

	/** For each language, every text with its place, such as {@code NEW_ACCESS_REQUEST.sms}. */
	private final Map<String, Map<String, String>> languages = read();

	@Test
	void englishAndSinhalaExist() {
		assertThat(languages.keySet()).contains("en", "si");
	}

	@Test
	void everyLanguageHasTheSameTextsWithTheSamePlaceholders() {
		Map<String, Set<String>> english = placeholders(languages.get("en"));

		assertThat(languages).allSatisfy((language, texts) -> assertThat(placeholders(texts)).isEqualTo(english));
	}

	@Test
	void noTextIsEmpty() {
		assertThat(languages).allSatisfy((language, texts) -> assertThat(texts.values()).noneMatch(String::isBlank));
	}

	@Test
	void everyTemplateHasTextsForItsChannels() {
		Set<String> texts = languages.get("en").keySet();

		assertThat(Template.values()).allSatisfy(template -> {
			assertThat(texts.contains(template + ".subject")).isEqualTo(template.uses(Channel.EMAIL));
			assertThat(texts.contains(template + ".email")).isEqualTo(template.uses(Channel.EMAIL));
			assertThat(texts.contains(template + ".sms")).isEqualTo(template.uses(Channel.SMS));
		});
	}

	/** Anything else, such as a name, could tell a stranger about a partner. */
	@Test
	void onlyALinkAndACodeAreEverFilledIn() {
		assertThat(languages.values()).allSatisfy(texts -> placeholders(texts).forEach((place, found) ->
				assertThat(found).as(place).isEqualTo(Set.of(place.startsWith("ONE_TIME_CODE") ? "{{code}}" : "{{link}}"))
		));
	}

	/** An SMS costs money. Change this list only together with the specification. */
	@Test
	void onlyTheseMessagesUseSms() {
		assertThat(languages.get("en").keySet()).filteredOn(place -> place.endsWith(".sms"))
			.containsExactlyInAnyOrder("NEW_ACCESS_REQUEST.sms", "ONE_TIME_CODE.sms", "ALREADY_REGISTERED.sms",
					"NO_ACCOUNT.sms", "CANDIDATE_CONFIRMATION.sms");
	}

	private static Map<String, Set<String>> placeholders(Map<String, String> texts) {
		Map<String, Set<String>> found = new TreeMap<>();
		texts.forEach((place, text) -> {
			if (!place.endsWith(".subject")) {
				found.put(place, new TreeSet<>(FILLED_IN.matcher(text).results().map(MatchResult::group).toList()));
			}
		});
		return found;
	}

	private static Map<String, Map<String, String>> read() {
		try {
			Map<String, Map<String, String>> languages = new TreeMap<>();
			for (Resource file : new PathMatchingResourcePatternResolver().getResources("classpath:i18n/*/notification.json")) {
				Map<String, String> texts = new TreeMap<>();
				try (InputStream content = file.getInputStream()) {
					for (Map.Entry<String, JsonNode> message : JsonMapper.shared().readTree(content).properties()) {
						message.getValue().properties()
							.forEach(part -> texts.put(message.getKey() + "." + part.getKey(), part.getValue().asString()));
					}
				}
				languages.put(file.getFile().getParentFile().getName(), texts);
			}
			return languages;
		} catch (IOException ex) {
			throw new AssertionError(ex);
		}
	}
}
