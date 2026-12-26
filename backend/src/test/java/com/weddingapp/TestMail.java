package com.weddingapp;

import java.util.List;
import java.util.Map;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import tools.jackson.databind.JsonNode;

/** A real mail server that catches every email of the test run. See {@link TestDatabase} for why it is not a bean. */
@TestConfiguration(proxyBeanMethods = false)
public class TestMail {

	private static final int SMTP = 1025;
	private static final int WEB = 8025;
	private static final GenericContainer<?> MAILPIT = new GenericContainer<>("axllent/mailpit:v1.35.1") // as in compose.yaml
		.withExposedPorts(SMTP, WEB)
		.withEnv("MP_ENABLE_CHAOS", "true")
		.waitingFor(Wait.forHttp("/readyz").forPort(WEB));

	public record Email(String from, String subject, String text) {
	}

	@Bean
	DynamicPropertyRegistrar mailAddress() {
		MAILPIT.start();
		return registry -> {
			registry.add("spring.mail.host", MAILPIT::getHost);
			registry.add("spring.mail.port", () -> MAILPIT.getMappedPort(SMTP));
		};
	}

	public List<Email> sentTo(String address) {
		JsonNode found = web().get().uri("/search?query={query}", "to:\"" + address + "\"").retrieve().body(JsonNode.class);
		return found.get("messages").valueStream()
			.map(message -> web().get().uri("/message/{id}", message.get("ID").asString()).retrieve().body(JsonNode.class))
			.map(message -> new Email(message.at("/From/Address").asString(), message.get("Subject").asString(),
					message.get("Text").asString()))
			.toList();
	}

	/** From now on the server refuses every email, until {@link #accept}. */
	public void refuse() {
		chaos(Map.of("Recipient", Map.of("ErrorCode", 451, "Probability", 100)));
	}

	public void accept() {
		chaos(Map.of());
	}

	private static void chaos(Map<String, ?> errors) {
		web().put().uri("/chaos").contentType(MediaType.APPLICATION_JSON).body(errors).retrieve().toBodilessEntity();
	}

	private static RestClient web() {
		return RestClient.create("http://" + MAILPIT.getHost() + ":" + MAILPIT.getMappedPort(WEB) + "/api/v1");
	}
}
