package com.weddingapp.accounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.weddingapp.IntegrationTest;
import com.weddingapp.TestBrowser;
import com.weddingapp.TestBrowser.Answer;
import com.weddingapp.TestMail;
import com.weddingapp.notification.NotificationApi;
import com.weddingapp.notification.Template;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;

/** docs/specs/01-accounts.md, build step 3. Each name starts with the rule it shows. */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class ConsentsAndSettingsTest extends AccountsTest {

	private static final String TERMS = "{\"purpose\": \"TERMS\", \"textVersion\": 1, \"language\": \"en\"}";
	private static final String ENGLISH_TEXT = "{\"textVersion\": 1, \"language\": \"en\"}";

	@Autowired
	TestMail mail;

	@Autowired
	NotificationApi notifications;

	private final String email = UUID.randomUUID() + "@example.com";

	@AfterEach
	void mailWorksAgain() {
		mail.accept();
	}

	@Test
	void acc8_signUpRecordsWhatThePersonAgreedToAndInWhichWords() {
		askForCode(phone);
		registerWith(registration(phone, lastCode(phone)).replace(TERMS, TERMS.replace("en", "si")));

		JsonNode consents = browser.get("/api/v1/me/consents").json();

		assertThat(purposes(consents)).containsExactlyInAnyOrder("TERMS", "DATA_ABROAD");
		assertThat(consents).allSatisfy(consent -> {
			assertThat(consent.get("textVersion").asInt()).isOne();
			assertThat(consent.get("givenAt").asString()).isEqualTo(clock.instant().toString());
			assertThat(consent.get("withdrawnAt").isNull()).isTrue();
			assertThat(consent.get("language").asString())
				.isEqualTo(consent.get("purpose").asString().equals("TERMS") ? "si" : "en");
		});
	}

	@ParameterizedTest
	@ValueSource(strings = {"TERMS", "DATA_ABROAD"})
	void acc8_noAccountWithoutANeededConsent(String missing) {
		askForCode(phone);
		String complete = registration(phone, lastCode(phone));

		Answer refused = registerWith(complete.replace(missing, "MARKETING"));

		assertThat(refused.status()).isEqualTo(400);
		assertThat(refused.json().get("errors").valueStream().map(error -> error.get("field").asString()))
			.containsExactly("consents");
		assertThat(accountsWith(phone)).isZero();
		assertThat(registerWith(complete).status()).as("the code still works").isEqualTo(201);
	}

	@Test
	void acc8_signUpWithoutAnyConsentsIsRefused() {
		askForCode(phone);
		String complete = registration(phone, lastCode(phone));

		for (String list : List.of("[]", "null", "[null]", "[{}]")) {
			assertThat(registerWith(complete.replaceAll("(?s)\\[.*]", list)).code()).as(list)
				.isEqualTo("VALIDATION_FAILED");
		}
		assertThat(accountsWith(phone)).isZero();
	}

	/** Marketing is a choice: nobody needs it, and it can be given and withdrawn at any time. */
	@Test
	void acc8_marketingIsNeverRequiredAndCanBeWithdrawn() {
		signUp(phone);
		assertThat(purposes(browser.get("/api/v1/me/consents").json())).doesNotContain("MARKETING");

		clock.advance(Duration.ofHours(1));
		String given = clock.instant().toString();
		assertThat(browser.put("/api/v1/me/consents/MARKETING", ENGLISH_TEXT).status()).isEqualTo(204);
		clock.advance(Duration.ofHours(1));
		String withdrawn = clock.instant().toString();
		assertThat(browser.delete("/api/v1/me/consents/MARKETING").status()).isEqualTo(204);

		JsonNode newest = browser.get("/api/v1/me/consents").json().get(0);
		assertThat(newest.get("purpose").asString()).isEqualTo("MARKETING");
		assertThat(newest.get("givenAt").asString()).isEqualTo(given);
		assertThat(newest.get("withdrawnAt").asString()).isEqualTo(withdrawn);
	}

	@Test
	void acc8_keepsTheHistoryWhenAConsentIsGivenAgain() {
		signUp(phone);
		for (int i = 0; i < 2; i++) {
			clock.advance(Duration.ofHours(1));
			browser.put("/api/v1/me/consents/MARKETING", ENGLISH_TEXT);
			browser.put("/api/v1/me/consents/MARKETING", ENGLISH_TEXT); // twice changes nothing
			clock.advance(Duration.ofHours(1));
			browser.delete("/api/v1/me/consents/MARKETING");
			String withdrawn = clock.instant().toString();
			clock.advance(Duration.ofHours(1));
			browser.delete("/api/v1/me/consents/MARKETING");
			assertThat(browser.get("/api/v1/me/consents").json().get(0).get("withdrawnAt").asString()).isEqualTo(withdrawn);
		}

		List<JsonNode> marketing = browser.get("/api/v1/me/consents").json().valueStream()
			.filter(consent -> consent.get("purpose").asString().equals("MARKETING")).toList();
		assertThat(marketing).hasSize(2);
		assertThat(marketing.get(0).get("givenAt").asString()).isGreaterThan(marketing.get(1).get("givenAt").asString());
	}

	@Test
	void acc8_twoCallsAtTheSameMomentRecordOneConsent() throws Exception {
		signUp(phone);
		browser.delete("/api/v1/me/consents/MARKETING"); // brings the CSRF token that all of them share

		List<Answer> answers = atOnce(6, () -> browser.put("/api/v1/me/consents/MARKETING", ENGLISH_TEXT));

		assertThat(answers).allSatisfy(answer -> assertThat(answer.status()).isEqualTo(204));
		assertThat(purposes(browser.get("/api/v1/me/consents").json())).containsOnlyOnce("MARKETING");
	}

	@ParameterizedTest
	@ValueSource(strings = {"TERMS", "DATA_ABROAD"})
	void acc8_aNeededConsentCannotBeWithdrawnAlone(String purpose) {
		signUp(phone);

		Answer refused = browser.delete("/api/v1/me/consents/" + purpose);

		assertThat(refused.status()).isEqualTo(422);
		assertThat(refused.code()).isEqualTo("CONSENT_NEEDED");
		assertThat(browser.get("/api/v1/me/consents").json())
			.allSatisfy(consent -> assertThat(consent.get("withdrawnAt").isNull()).isTrue());
	}

	/** Otherwise the record would say that the person agreed to words they never saw. */
	@Test
	void acc8_onlyTheNewestTextCanBeAgreedTo() {
		askForCode(phone);
		String complete = registration(phone, lastCode(phone));
		for (String version : List.of("0", "2")) {
			Answer refused = registerWith(
					complete.replace("\"TERMS\", \"textVersion\": 1", "\"TERMS\", \"textVersion\": " + version));
			assertThat(refused.status()).isEqualTo(409);
			assertThat(refused.code()).isEqualTo("CONSENT_TEXT_OUTDATED");
		}
		assertThat(accountsWith(phone)).isZero();

		registerWith(complete);
		assertThat(browser.put("/api/v1/me/consents/MARKETING", ENGLISH_TEXT.replace("1", "2")).code())
			.isEqualTo("CONSENT_TEXT_OUTDATED");
		assertThat(browser.put("/api/v1/me/consents/MARKETING", ENGLISH_TEXT.replace("en", "fr")).code())
			.isEqualTo("LANGUAGE_NOT_SUPPORTED");
		assertThat(purposes(browser.get("/api/v1/me/consents").json())).doesNotContain("MARKETING");
	}

	@Test
	void acc8_eachPersonSeesAndChangesOnlyTheirOwnConsents() {
		signUp(phone);
		TestBrowser first = browser;
		first.put("/api/v1/me/consents/MARKETING", ENGLISH_TEXT);
		anotherPerson();

		browser.delete("/api/v1/me/consents/MARKETING");

		assertThat(purposes(browser.get("/api/v1/me/consents").json())).doesNotContain("MARKETING");
		assertThat(first.get("/api/v1/me/consents").json().get(0).get("withdrawnAt").isNull()).isTrue();
	}

	@Test
	void visitorsCannotUseTheSettings() {
		for (Answer refused : List.of(browser.get("/api/v1/me/consents"), browser.put("/api/v1/me/consents/MARKETING", ENGLISH_TEXT),
				browser.delete("/api/v1/me/consents/MARKETING"), browser.patch("/api/v1/me", "{\"language\": \"si\"}"),
				sendEmailCode(email), confirmEmail(email, "123456"), browser.delete("/api/v1/me/email"))) {
			assertThat(refused.status()).isEqualTo(401);
		}
		assertThat(mail.sentTo(email)).isEmpty();
	}

	@Test
	void changesTheLanguageOfSmsAndEmails() {
		signUp(phone);

		Answer changed = browser.patch("/api/v1/me", "{\"language\": \"si\"}");

		assertThat(changed.json().get("language").asString()).isEqualTo("si");
		assertThat(browser.get("/api/v1/me")).isEqualTo(changed);
		notifications.notify(accountId(), Template.NEW_ACCESS_REQUEST, Map.of());
		await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
				assertThat(sms.sentTo(phone).getLast()).startsWith("ඔබට නව ඉල්ලීමක් ඇත"));
		assertThat(browser.patch("/api/v1/me", "{\"language\": \"fr\"}").code()).isEqualTo("LANGUAGE_NOT_SUPPORTED");
		assertThat(browser.patch("/api/v1/me", "{}").code()).isEqualTo("VALIDATION_FAILED");
	}

	@Test
	void acc15_anEmailAddressIsSavedOnceItsCodeIsRight() {
		signUp(phone);
		assertThat(browser.get("/api/v1/me").json().get("email").isNull()).isTrue();

		assertThat(sendEmailCode(email).status()).isEqualTo(204);
		assertThat(confirmEmail(email, another(emailedCode(email))).code()).isEqualTo("CODE_NOT_VALID");
		assertThat(browser.get("/api/v1/me").json().get("email").isNull()).isTrue();

		Answer confirmed = confirmEmail(email, emailedCode(email));
		assertThat(confirmed.json().get("email").asString()).isEqualTo(email);
		assertThat(browser.get("/api/v1/me")).isEqualTo(confirmed);
		notifications.notify(accountId(), Template.NEW_ACCESS_REQUEST, Map.of());
		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(mail.sentTo(email)).hasSize(2));
	}

	@Test
	void acc15_changingTheLanguageKeepsTheEmailAddressAndTheOtherWayRound() {
		signUp(phone);
		browser.patch("/api/v1/me", "{\"language\": \"si\"}");
		sendEmailCode(email);
		assertThat(mail.sentTo(email).getFirst().text()).startsWith("ඔබේ විවාහ යෙදුම කේතය");
		assertThat(confirmEmail(email, emailedCode(email)).json().get("language").asString()).isEqualTo("si");

		assertThat(browser.patch("/api/v1/me", "{\"language\": \"en\"}").json().get("email").asString()).isEqualTo(email);

		notifications.notify(accountId(), Template.NEW_ACCESS_REQUEST, Map.of());
		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(mail.sentTo(email))
			.anySatisfy(sent -> assertThat(sent.subject()).isEqualTo("You have a new request")));
	}

	@Test
	void acc15_aRemovedEmailAddressGetsNothingMore() {
		signUp(phone);
		sendEmailCode(email);
		confirmEmail(email, emailedCode(email));

		assertThat(browser.delete("/api/v1/me/email").json().get("email").isNull()).isTrue();

		notifications.notify(accountId(), Template.NEW_ACCESS_REQUEST, Map.of());
		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(sms.sentTo(phone).getLast()).contains("new request"));
		await().during(Duration.ofMillis(300)).atMost(Duration.ofSeconds(2))
			.untilAsserted(() -> assertThat(mail.sentTo(email)).hasSize(1));
	}

	@Test
	void acc15_anAddressBelongsToOneAccountAndOnlyItsReaderLearnsThat() {
		signUp(phone);
		sendEmailCode(email);
		confirmEmail(email, emailedCode(email));
		TestBrowser first = browser;
		anotherPerson();
		String sameAddress = email.toUpperCase();

		assertThat(sendEmailCode(sameAddress)).as("the same answer as for any address").isEqualTo(sendEmailCode(UUID.randomUUID() + "@example.com"));
		String code = emailedCode(email);
		assertThat(confirmEmail(sameAddress, another(code)).code()).isEqualTo("CODE_NOT_VALID");
		Answer taken = confirmEmail(sameAddress, code);

		assertThat(taken.status()).isEqualTo(409);
		assertThat(taken.code()).isEqualTo("EMAIL_TAKEN");
		assertThat(browser.get("/api/v1/me").json().get("email").isNull()).isTrue();
		first.delete("/api/v1/me/email");
		assertThat(confirmEmail(sameAddress, code).status()).as("free again").isEqualTo(200);
	}

	@Test
	void acc15_aCodeWorksOnceAndOnlyForItsAddress() {
		signUp(phone);
		sendEmailCode(email);
		String code = emailedCode(email);

		assertThat(confirmEmail("other" + email, code).code()).isEqualTo("CODE_NOT_VALID");
		assertThat(confirmEmail(email, code).status()).isEqualTo(200);
		assertThat(confirmEmail(email, code).code()).isEqualTo("CODE_NOT_VALID");
	}

	@Test
	void acc3_fiveWrongCodesCloseTheRightOneForAnEmailAddressToo() {
		signUp(phone);
		sendEmailCode(email);
		String code = emailedCode(email);
		for (int i = 0; i < 5; i++) {
			assertThat(confirmEmail(email, another(code)).code()).isEqualTo("CODE_NOT_VALID");
		}

		assertThat(confirmEmail(email, code).code()).isEqualTo("CODE_NOT_VALID");
	}

	@ParameterizedTest
	@ValueSource(strings = {"", "nimali", "nimali@", "@example.com", "a@b", "a b@example.com", "a@example.com, b@example.com",
			"a@example.com\\nBcc: b@example.com", "නිමාලි@example.com"})
	void acc15_refusesWhatIsNotOneAddress(String wrong) {
		signUp(phone);

		Answer refused = sendEmailCode(wrong);

		assertThat(refused.code()).isEqualTo("VALIDATION_FAILED");
		assertThat(refused.json().at("/errors/0/field").asString()).isEqualTo("email");
	}

	@Test
	void acc4_codesByEmailHaveTheSameLimits() {
		signUp(phone);
		for (int i = 0; i < 3; i++) {
			assertThat(sendEmailCode(email).status()).isEqualTo(204);
		}

		assertThat(sendEmailCode(email.toUpperCase()).code()).isEqualTo("TOO_MANY_CODES");
		assertThat(mail.sentTo(email)).hasSize(3);
	}

	@Test
	void acc4_anEmailThatWasNotSentDoesNotCount() {
		signUp(phone);
		mail.refuse();
		for (int i = 0; i < 3; i++) {
			assertThat(sendEmailCode(email).code()).isEqualTo("EMAIL_NOT_SENT");
		}
		mail.accept();

		assertThat(sendEmailCode(email).status()).isEqualTo(204);
	}

	/** 00-foundation.md, section 10. */
	@Test
	void logsAndDatabaseDoNotShowTheEmailAddress(CapturedOutput log) {
		signUp(phone);
		mail.refuse();
		sendEmailCode(email);
		mail.accept();
		sendEmailCode(email);
		String code = emailedCode(email);
		confirmEmail(email, code);

		assertThat(log.getAll()).contains("EMAIL_NOT_SENT").doesNotContain(email, code);
		byte[] saved = jdbc.sql("SELECT email FROM accounts.account WHERE phone_hash = ?")
			.param(hashes.of("phone", phone.value())).query(byte[].class).single();
		assertThat(new String(saved, StandardCharsets.ISO_8859_1)).doesNotContain("example");
	}

	private Answer registerWith(String body) {
		return browser.post("/api/v1/auth/register", body);
	}

	private Answer sendEmailCode(String address) {
		return browser.post("/api/v1/me/email/code", "{\"email\": \"%s\"}".formatted(address));
	}

	private Answer confirmEmail(String address, String code) {
		return browser.put("/api/v1/me/email", "{\"email\": \"%s\", \"code\": \"%s\"}".formatted(address, code));
	}

	private String emailedCode(String address) {
		Matcher code = SIX_DIGITS.matcher(mail.sentTo(address).getFirst().text()); // the newest comes first
		assertThat(code.find()).isTrue();
		return code.group();
	}

	private static List<String> purposes(JsonNode consents) {
		return consents.valueStream().map(consent -> consent.get("purpose").asString()).toList();
	}
}
