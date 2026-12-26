package com.weddingapp.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonFormat.Shape;
import com.weddingapp.IntegrationTest;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.District;
import com.weddingapp.shared.Money;
import com.weddingapp.shared.PhoneNumber;
import com.weddingapp.shared.web.ProblemHandler.InputError;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.servers.Server;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springdoc.core.customizers.PropertyCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps {@code backend/openapi.json} equal to the real API. The frontend's types are generated from that file
 * (docs/specs/00-foundation.md, section 4).
 *
 * <p>To save a new version, run {@code npm run api:update} in {@code frontend}.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Import({ApiDocumentTest.Documents.class, ApiDocumentTest.Samples.class})
@TestPropertySource(properties = {
		"springdoc.default-produces-media-type=application/json",
		"springdoc.model-converters.java-nullable-property-customizer.enabled=true",
		"springdoc.writer-with-default-pretty-printer=true",
		"springdoc.writer-with-order-by-keys=true"})
class ApiDocumentTest {

	private static final Path SAVED = Path.of("openapi.json");

	@Autowired
	MockMvcTester mvc;

	@Test
	void savedDocumentIsUpToDate() throws IOException {
		String current = document("api") + "\n";

		if (Boolean.getBoolean("openapi.save")) {
			Files.writeString(SAVED, current);
		}

		assertThat(SAVED).as("Out of date. Run \"npm run api:update\" in frontend").exists().hasContent(current);
	}

	@Test
	void everyCallDocumentsTheErrorFormat() {
		JsonNode responses = json(document("samples")).at("/paths/~1samples/post/responses");

		assertThat(responses.at("/default/content/application~1problem+json/schema/$ref").asString())
			.isEqualTo("#/components/schemas/Problem");
	}

	@Test
	void documentedErrorMatchesARealOne() {
		JsonNode problem = json(document("samples")).at("/components/schemas/Problem");
		JsonNode error = json(text(mvc.post().uri("/samples").with(user("someone")).with(csrf())
			.contentType("application/json").content("{\"name\": \" \"}")));

		assertThat(error.at("/errors/0/code").asString()).isEqualTo("NOT_BLANK");
		assertThat(problem.get("properties").propertyNames()).containsAll(error.propertyNames());
		assertThat(error.propertyNames()).containsAll(texts(problem.get("required")));
	}

	@Test
	void fieldIsRequiredUnlessMarkedNullable() {
		JsonNode item = json(document("samples")).at("/components/schemas/Item");

		assertThat(texts(item.get("required"))).containsExactlyInAnyOrder("name", "count", "parts");
		assertThat(texts(item.at("/properties/note/type"))).containsExactlyInAnyOrder("string", "null");
	}

	@Test
	void sharedTypesMatchTheirJson() {
		JsonNode document = json(document("samples"));
		JsonNode fields = document.at("/components/schemas/Values/properties");
		JsonNode money = document.at("/components/schemas/Money/properties");
		String id = "0197f3a2-6c1e-7b3a-9d52-1f0e8a7c4b21";

		JsonNode answer = json(text(mvc.put().uri("/samples/" + id).with(user("someone")).with(csrf())
			.contentType("application/json").content("""
					{"accountId": "0197f3a2-0000-7000-8000-000000000000", "phone": "077 123 4567", "district": "KANDY",
					"price": {"amount": "1650000", "currency": "LKR"}}""")));

		assertThat(answer).isEqualTo(json("""
				{"accountId": "%s", "phone": "+94771234567", "district": "KANDY",
				"price": {"amount": "1650000.00", "currency": "LKR"}}""".formatted(id)));
		assertThat(document.at("/paths/~1samples~1{id}/put/parameters/0/schema/type").asString()).isEqualTo("string");
		assertThat(fields.at("/accountId/type").asString()).isEqualTo("string");
		assertThat(fields.at("/phone/type").asString()).isEqualTo("string");
		assertThat(texts(fields.at("/district/enum"))).hasSize(25).contains("KANDY");
		assertThat(fields.at("/price/$ref").asString()).isEqualTo("#/components/schemas/Money");
		assertThat(money.at("/amount/type").asString()).isEqualTo("string");
		assertThat(texts(money.at("/currency/enum"))).containsExactly("LKR");
	}

	private String document(String group) {
		return text(mvc.get().uri("/v3/api-docs/" + group).with(user("someone")));
	}

	private static String text(MockMvcTester.MockMvcRequestBuilder request) {
		return new String(request.exchange().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
	}

	private static JsonNode json(String text) {
		return JsonMapper.shared().readTree(text);
	}

	private static List<String> texts(JsonNode array) {
		return array.valueStream().map(JsonNode::asString).toList();
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class Documents {

		/** The fields every error has. {@link ProblemHandler} may add more for one code, such as the current record. */
		record Problem(@Nullable String type, @Nullable String title, int status, @Nullable String detail,
				@Nullable String instance, String code, @Nullable List<InputError> errors) {
		}

		@Bean
		GroupedOpenApi api() {
			return GroupedOpenApi.builder().group("api").pathsToMatch("/api/**").build();
		}

		@Bean
		GroupedOpenApi samples() {
			return GroupedOpenApi.builder().group("samples").pathsToMatch("/samples/**").build();
		}

		@Bean
		GlobalOpenApiCustomizer commonRules() {
			return document -> {
				document.info(new Info().title("Wedding Platform").version("v1"));
				document.servers(List.of(new Server().url("/"))); // or springdoc writes the test's own address
				addErrorFormat(document);
				document.getComponents().getSchemas().values().forEach(Documents::requireFields);
			};
		}

		/** Springdoc describes these by their Java type, so {@link Money} would be documented as a number. */
		@Bean
		PropertyCustomizer numbersSentAsText() {
			return (field, type) -> {
				if (type.getCtxAnnotations() != null && Stream.of(type.getCtxAnnotations())
					.anyMatch(mark -> mark instanceof JsonFormat format && format.shape() == Shape.STRING)) {
					field.setTypes(Set.of("string"));
				}
				return field;
			};
		}

		private static void addErrorFormat(OpenAPI document) {
			ModelConverters.getInstance(true).readAll(Problem.class).forEach(document::schema);
			ApiResponse error = new ApiResponse().description("Any error")
				.content(new Content().addMediaType("application/problem+json",
						new MediaType().schema(new Schema<>().$ref("#/components/schemas/Problem"))));
			document.getPaths().values().stream()
				.flatMap(path -> path.readOperations().stream())
				.forEach(operation -> operation.getResponses().setDefault(error));
		}

		@SuppressWarnings("rawtypes")
		private static void requireFields(Schema<?> schema) {
			Map<String, Schema> fields = schema.getProperties();
			if (fields != null) {
				schema.setRequired(fields.entrySet().stream()
					.filter(field -> !allowsNull(field.getValue()))
					.map(Map.Entry::getKey)
					.sorted()
					.toList());
			}
		}

		private static boolean allowsNull(Schema<?> field) {
			return field.getTypes() != null && field.getTypes().contains("null")
					|| Stream.of(field.getAnyOf(), field.getOneOf())
						.anyMatch(choices -> choices != null && choices.stream().anyMatch(Documents::allowsNull));
		}
	}

	@RestController
	@RequestMapping("/samples")
	static class Samples {

		record NewItem(@NotBlank String name) {
		}

		record Part(String name) {
		}

		record Item(String name, int count, List<Part> parts, @Nullable String note, @Nullable Part mainPart) {
		}

		record Values(AccountId accountId, PhoneNumber phone, District district, Money price) {
		}

		@PostMapping
		Item create(@Valid @RequestBody NewItem item) {
			return new Item(item.name(), 1, List.of(), null, null);
		}

		@PutMapping("/{id}")
		Values replace(@PathVariable AccountId id, @RequestBody Values values) {
			return new Values(id, values.phone(), values.district(), values.price());
		}
	}
}
