package com.weddingapp.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.weddingapp.IntegrationTest;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Every error is {@code application/problem+json} with a stable code (docs/specs/00-foundation.md, section 4). */
@IntegrationTest
@Import({ProblemResponseTest.OpenAddresses.class, ProblemResponseTest.Samples.class})
class ProblemResponseTest {

	@Autowired
	RestTestClient client;

	@ParameterizedTest
	@CsvSource({"INVALID,422", "FORBIDDEN,403", "NOT_FOUND,404", "CONFLICT,409", "TOO_MANY,429", "UNAVAILABLE,503"})
	void businessRuleKeepsItsOwnCode(Kind kind, int status) {
		expectProblem(get("/samples/rule?kind=" + kind), status, "SAMPLE_RULE").jsonPath("$.current.version").isEqualTo(7);
	}

	@Test
	void invalidBodyNamesEachField() {
		expectProblem(post("{\"name\": \" \", \"address\": {\"city\": \"Kandy and more\"}}"), 400, "VALIDATION_FAILED")
			.jsonPath("$.errors.length()").isEqualTo(2)
			.jsonPath("$.errors[?(@.field == 'name')].code").isEqualTo("NOT_BLANK")
			.jsonPath("$.errors[?(@.field == 'address.city')].code").isEqualTo("SIZE");
	}

	@Test
	void invalidParameterIsNamed() {
		expectProblem(get("/samples/list?limit=51"), 400, "VALIDATION_FAILED")
			.jsonPath("$.errors[0].field").isEqualTo("limit")
			.jsonPath("$.errors[0].code").isEqualTo("MAX");
	}

	@Test
	void unreadableRequests() {
		expectProblem(post("{not json"), 400, "BAD_REQUEST");
		expectProblem(get("/samples/list?limit=many"), 400, "BAD_REQUEST");
		expectProblem(get("/samples/list"), 400, "BAD_REQUEST");
	}

	@Test
	void unknownAddressAndWrongMethod() {
		expectProblem(get("/samples/nothing-here"), 404, "NOT_FOUND");
		expectProblem(get("/samples/body"), 405, "METHOD_NOT_ALLOWED");
	}

	@Test
	void unexpectedFailureRevealsNothing() {
		RestTestClient.ResponseSpec response = get("/samples/crash");

		expectProblem(response, 500, "INTERNAL_SERVER_ERROR").jsonPath("$.detail").doesNotExist();
		assertThat(new String(response.expectBody().returnResult().getResponseBodyContent())).doesNotContain("secret");
	}

	@Test
	void failureInAFilterHasTheSameFormat() {
		expectProblem(get("/samples/filter"), 418, "I_AM_A_TEAPOT").jsonPath("$.instance").isEqualTo("/samples/filter");
	}

	@Test
	void errorsStayJsonForABrowser() {
		expectProblem(client.get().uri("/samples/nothing-here").accept(MediaType.TEXT_HTML).exchange(), 404, "NOT_FOUND");
	}

	@Test
	void visitorIsAskedToLogIn() {
		expectProblem(get("/anything"), 401, "UNAUTHORIZED");
		expectProblem(get("/samples/denied"), 401, "UNAUTHORIZED");
	}

	@Test
	void refusedVisitorGetsNoSession() {
		assertThat(get("/anything").returnResult().getResponseCookies()).doesNotContainKey("JSESSIONID");
	}

	@Test
	void changeWithoutCsrfTokenIsRefusedAndGetsOne() {
		RestTestClient.ResponseSpec response = client.post().uri("/anything").exchange();

		// The frontend repeats the change with this token.
		response.expectCookie().exists("XSRF-TOKEN");
		expectProblem(response, 403, "CSRF_INVALID");
	}

	@Test
	void healthIsOpen() {
		get("/actuator/health").expectStatus().isOk().expectBody().jsonPath("$.status").isEqualTo("UP");
	}

	@Test
	void otherManagementAddressesAreClosed() {
		expectProblem(get("/actuator"), 401, "UNAUTHORIZED");
	}

	private RestTestClient.ResponseSpec get(String uri) {
		return client.get().uri(uri).exchange();
	}

	private RestTestClient.ResponseSpec post(String json) {
		return client.post().uri("/samples/body").contentType(MediaType.APPLICATION_JSON).body(json).exchange();
	}

	private RestTestClient.BodyContentSpec expectProblem(RestTestClient.ResponseSpec response, int status, String code) {
		return response.expectStatus().isEqualTo(status)
			.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
			.expectBody()
			.jsonPath("$.status").isEqualTo(status)
			.jsonPath("$.code").isEqualTo(code);
	}

	/** Lets the tests reach {@link Samples} without logging in. Everything else keeps the real rules. */
	@TestConfiguration(proxyBeanMethods = false)
	static class OpenAddresses {

		@Bean
		@Order(1)
		SecurityFilterChain samples(HttpSecurity http) {
			return http.securityMatcher("/samples/**")
				.authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
				.csrf(CsrfConfigurer::disable)
				.build();
		}

		@Bean
		FilterRegistrationBean<Filter> failingFilter() {
			Filter filter = (request, response, chain) -> ((HttpServletResponse) response)
				.sendError(HttpStatus.I_AM_A_TEAPOT.value());
			FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>(filter);
			registration.addUrlPatterns("/samples/filter");
			return registration;
		}
	}

	@RestController
	@RequestMapping("/samples")
	static class Samples {

		record Address(@Size(max = 5) String city) {
		}

		record Body(@NotBlank String name, @Valid Address address) {
		}

		@GetMapping("/rule")
		void rule(@RequestParam Kind kind) {
			throw new DomainException(kind, "SAMPLE_RULE", Map.of("current", Map.of("version", 7)));
		}

		@PostMapping("/body")
		void body(@Valid @RequestBody Body body) {
		}

		@GetMapping("/list")
		void list(@RequestParam @Max(50) int limit) {
		}

		@GetMapping("/crash")
		void crash() {
			throw new IllegalStateException("secret");
		}

		@GetMapping("/denied")
		void denied() {
			throw new AccessDeniedException("No");
		}
	}
}
