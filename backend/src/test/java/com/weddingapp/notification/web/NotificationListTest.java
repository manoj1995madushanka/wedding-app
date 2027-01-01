package com.weddingapp.notification.web;

import static com.weddingapp.notification.Template.NEW_ACCESS_REQUEST;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.weddingapp.IntegrationTest;
import com.weddingapp.TestClock;
import com.weddingapp.notification.NotificationApi;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 00-foundation.md, section 8: the messages in the app, and the switches for emails. */
@IntegrationTest
@AutoConfigureMockMvc
class NotificationListTest {

	@Autowired
	MockMvcTester mvc;

	@Autowired
	NotificationApi notifications;

	@Autowired
	TestClock clock;

	private final AccountId account = AccountId.create();
	private final AccountId other = AccountId.create();

	@BeforeEach
	void setUp() {
		for (AccountId id : List.of(account, other)) {
			notifications.saveRecipient(id, new PhoneNumber("+94771234567"), null, Locale.ENGLISH);
		}
	}

	@Test
	void showsAMessageWithItsValues() {
		notifications.notify(account, NEW_ACCESS_REQUEST, Map.of("request", "0197f3a2"));

		JsonNode list = list(account, "");

		assertThat(list.get("nextCursor").isNull()).isTrue();
		assertThat(list.get("items")).singleElement().satisfies(message -> {
			assertThat(message.get("template").asString()).isEqualTo("NEW_ACCESS_REQUEST");
			assertThat(message.at("/values/request").asString()).isEqualTo("0197f3a2");
			assertThat(message.get("createdAt").asString()).isEqualTo(clock.instant().toString());
		});
	}

	@Test
	void everyPageGoesOnWhereTheLastOneEnded() {
		for (int i = 0; i < 5; i++) {
			clock.advance(Duration.ofMinutes(i % 2)); // some share the same moment
			notifications.notify(account, NEW_ACCESS_REQUEST, Map.of("number", String.valueOf(i)));
		}

		List<JsonNode> all = new ArrayList<>();
		JsonNode page = list(account, "?limit=2");
		List<Integer> sizes = new ArrayList<>(List.of(page.get("items").size()));
		all.addAll(page.get("items").valueStream().toList());
		while (!page.get("nextCursor").isNull()) {
			notifications.notify(account, NEW_ACCESS_REQUEST, Map.of("number", "a newer one moves nothing"));
			page = list(account, "?limit=2&cursor=" + page.get("nextCursor").asString());
			sizes.add(page.get("items").size());
			all.addAll(page.get("items").valueStream().toList());
		}

		assertThat(sizes).containsExactly(2, 2, 1);
		assertThat(all.stream().map(message -> message.at("/values/number").asString()))
			.containsExactlyInAnyOrder("0", "1", "2", "3", "4");
		assertThat(all.stream().map(message -> message.get("createdAt").asString()).toList())
			.isSortedAccordingTo((a, b) -> b.compareTo(a));
	}

	@Test
	void givesTwentyUnlessAskedForUpToFifty() {
		for (int i = 0; i < 21; i++) {
			notifications.notify(account, NEW_ACCESS_REQUEST, Map.of());
		}

		assertThat(list(account, "").get("items")).hasSize(20);
		assertThat(list(account, "?limit=50").get("items")).hasSize(21);
		for (String wrong : List.of("0", "51", "x")) {
			assertThat(mvc.get().uri("/api/v1/notifications?limit=" + wrong).with(as(account))).hasStatus(400);
		}
		assertThat(mvc.get().uri("/api/v1/notifications?cursor=x").with(as(account))).hasStatus(400);
	}

	@Test
	void anotherAccountSeesNothing() {
		notifications.notify(account, NEW_ACCESS_REQUEST, Map.of());
		String mine = list(account, "").at("/items/0/id").asString();
		notifications.notify(other, NEW_ACCESS_REQUEST, Map.of());

		assertThat(list(other, "").get("items")).hasSize(1);
		assertThat(list(other, "?cursor=" + mine).get("items")).isEmpty();
		assertThat(mvc.get().uri("/api/v1/notifications")).hasStatus(401);
	}

	@Test
	void switchesAnEmailOffAndOnOnlyForThisPerson() {
		assertThat(newRequestsByEmail(account)).isTrue();

		turn(account, "{\"on\": false}", 204);
		assertThat(newRequestsByEmail(account)).isFalse();
		assertThat(newRequestsByEmail(other)).isTrue();

		turn(account, "{\"on\": true}", 204);
		assertThat(newRequestsByEmail(account)).isTrue();
		turn(account, "{}", 400);
		assertThat(mvc.get().uri("/api/v1/notifications/emails")).hasStatus(401);
	}

	private boolean newRequestsByEmail(AccountId id) {
		JsonNode switches = json("/api/v1/notifications/emails", id);
		assertThat(switches.valueStream().map(one -> one.get("template").asString()))
			.containsExactly("NEW_ACCESS_REQUEST", "DATA_EXPORT_READY", "ACCOUNT_DELETION_REQUESTED");
		assertThat(switches.valueStream().skip(1)).allSatisfy(one -> assertThat(one.get("on").asBoolean()).isTrue());
		return switches.at("/0/on").asBoolean();
	}

	private void turn(AccountId id, String body, int status) {
		assertThat(mvc.put().uri("/api/v1/notifications/emails/NEW_ACCESS_REQUEST").with(as(id)).with(csrf())
			.contentType("application/json").content(body)).hasStatus(status);
	}

	private JsonNode list(AccountId id, String query) {
		return json("/api/v1/notifications" + query, id);
	}

	private JsonNode json(String uri, AccountId id) {
		return JsonMapper.shared().readTree(mvc.get().uri(uri).with(as(id)).exchange().getResponse().getContentAsByteArray());
	}

	private static RequestPostProcessor as(AccountId id) {
		return authentication(UsernamePasswordAuthenticationToken.authenticated(id, null, List.of()));
	}
}
