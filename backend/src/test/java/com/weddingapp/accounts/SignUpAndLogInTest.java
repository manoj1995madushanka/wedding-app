package com.weddingapp.accounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.weddingapp.IntegrationTest;
import com.weddingapp.ScheduledJobs;
import com.weddingapp.TestBrowser;
import com.weddingapp.TestBrowser.Answer;
import com.weddingapp.TestClock;
import com.weddingapp.TestSms;
import com.weddingapp.notification.NotificationApi;
import com.weddingapp.notification.Template;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.KeyedHash;
import com.weddingapp.shared.PhoneNumber;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.ResponseCookie;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.client.RestTestClient;

/** docs/specs/01-accounts.md, build step 1. Each name starts with the rule it shows. */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class SignUpAndLogInTest {

	private static final String PASSWORD = "long enough 1";
	private static final Pattern SIX_DIGITS = Pattern.compile("\\b[0-9]{6}\\b");

	@Autowired
	RestTestClient client;

	@Autowired
	TestSms sms;

	@Autowired
	TestClock clock;

	@Autowired
	ScheduledJobs jobs;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	NotificationApi notifications;

	@Autowired
	KeyedHash hashes;

	private final PhoneNumber phone = newPhone();
	private TestBrowser browser;

	/** All tests come from the same network address, so they would use up each other's limits. */
	@BeforeEach
	void setUp() {
		browser = new TestBrowser(client);
		sms.failNext(0);
		jdbc.sql("DELETE FROM accounts.one_time_code").update();
		jdbc.sql("DELETE FROM accounts.failed_login").update();
	}

	@Test
	void acc1_signsUpWithACodeAndIsLoggedIn() {
		assertThat(askForCode(phone).status()).isEqualTo(204);
		assertThat(check(phone, lastCode(phone)).status()).isEqualTo(204);

		Answer created = register(phone, lastCode(phone));

		assertThat(created.status()).isEqualTo(201);
		assertThat(created.json().propertyNames()).containsExactlyInAnyOrder("id", "phone", "displayName", "language");
		assertThat(created.json().get("phone").asString()).isEqualTo(phone.value());
		assertThat(created.json().get("displayName").asString()).isEqualTo("නිමාලි Perera");
		assertThat(created.json().get("language").asString()).isEqualTo("en");
		assertThat(browser.get("/api/v1/me")).isEqualTo(new Answer(200, created.json()));
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"adult       | \"adult\": true                | \"adult\": false",
			"adult       | , \"adult\": true              | ''",
			"password    | long enough 1                  | too short",
			"password    | long enough 1                  | '              '",
			"displayName | නිමාලි Perera                   | '  '",
			"phone       | \"phone\": \"+94               | \"phone\": \"+94000",
			"code        | \"code\": \"                   | \"code\": \"x"})
	void acc1_noAccountWithoutEveryDetail(String field, String right, String wrong) {
		askForCode(phone);
		check(phone, lastCode(phone));
		String complete = registration(phone, lastCode(phone));
		assertThat(complete).contains(right);

		Answer refused = browser.post("/api/v1/auth/register", complete.replace(right, wrong));

		assertThat(refused.status()).isEqualTo(400);
		assertThat(refused.code()).isEqualTo("VALIDATION_FAILED");
		assertThat(refused.json().get("errors").valueStream().map(error -> error.get("field").asString())).containsOnly(field);
		assertThat(accountsWith(phone)).isZero();
		assertThat(browser.get("/api/v1/me").status()).isEqualTo(401);
		assertThat(browser.post("/api/v1/auth/register", complete).status()).as("the code still works").isEqualTo(201);
	}

	@Test
	void acc1_noAccountWithoutACode() {
		assertThat(register(phone, "123456").code()).isEqualTo("CODE_NOT_VALID");
		assertThat(accountsWith(phone)).isZero();
	}

	@ParameterizedTest
	@ValueSource(strings = {"+44 7400 123456", "+61 412 345 678", "+971 50 123 4567"})
	void acc2_acceptsNumbersFromAbroad(String number) {
		PhoneNumber abroad = PhoneNumber.parse(number);

		assertThat(askForCode(abroad).status()).isEqualTo(204);

		assertThat(sms.sentTo(abroad).getLast()).containsPattern(SIX_DIGITS);
	}

	@Test
	void acc3_fiveWrongCodesCloseTheRightOne() {
		askForCode(phone);
		String code = lastCode(phone);
		for (int i = 0; i < 5; i++) {
			assertThat(check(phone, another(code)).code()).isEqualTo("CODE_NOT_VALID");
		}

		assertThat(check(phone, code).code()).isEqualTo("CODE_NOT_VALID");
		assertThat(register(phone, code).code()).isEqualTo("CODE_NOT_VALID");

		askForCode(phone);
		assertThat(check(phone, lastCode(phone)).status()).isEqualTo(204);
	}

	@Test
	void acc3_fourWrongCodesLeaveOneTry() {
		askForCode(phone);
		String code = lastCode(phone);
		for (int i = 0; i < 4; i++) {
			check(phone, another(code));
		}

		assertThat(check(phone, code).status()).isEqualTo(204);
		assertThat(register(phone, code).status()).isEqualTo(201);
	}

	@Test
	void acc3_lastsFiveMinutes() {
		askForCode(phone);

		clock.advance(Duration.ofMinutes(5));

		assertThat(check(phone, lastCode(phone)).code()).isEqualTo("CODE_NOT_VALID");
	}

	/** Some people need more than five minutes to fill in the last step. */
	@Test
	void acc3_confirmedNumberCanSignUpForHalfAnHour() {
		askForCode(phone);
		clock.advance(Duration.ofMinutes(4));
		check(phone, lastCode(phone));

		clock.advance(Duration.ofMinutes(26).minusSeconds(1));
		assertThat(check(phone, lastCode(phone)).status()).isEqualTo(204);
		clock.advance(Duration.ofSeconds(1));

		assertThat(register(phone, lastCode(phone)).code()).isEqualTo("CODE_NOT_VALID");
	}

	@Test
	void acc3_onlyTheNewestCodeWorksAndOnlyForItsNumber() {
		PhoneNumber other = newPhone();
		askForCode(phone);
		String first = lastCode(phone);
		askForCode(phone);
		String second = lastCode(phone);
		askForCode(other);

		if (!first.equals(second)) { // one time in a million they are the same
			assertThat(check(phone, first).code()).isEqualTo("CODE_NOT_VALID");
		}
		assertThat(check(other, second).code()).isEqualTo("CODE_NOT_VALID");
		assertThat(check(phone, second).status()).isEqualTo(204);
	}

	@Test
	void acc3_databaseHasOnlyHashes() {
		askForCode(phone);
		String code = lastCode(phone);
		register(phone, code);
		login(phone, "wrong password");

		String everything = String.join("\n", jdbc.sql("""
				SELECT row_to_json(a)::text FROM accounts.account a
				UNION ALL SELECT row_to_json(c)::text FROM accounts.one_time_code c
				UNION ALL SELECT row_to_json(f)::text FROM accounts.failed_login f""").query(String.class).list());

		assertThat(everything).contains("password_hash", "code_hash", "network_hash");
		assertThat(everything).doesNotContain(phone.value(), hex(phone.value()), "\"" + code + "\"", hex(code), PASSWORD,
				"127.0.0.1", hex("127.0.0.1"));
	}

	@Test
	void acc4_atMostThreeCodesAnHourForOneNumber() {
		for (int i = 0; i < 3; i++) {
			assertThat(askForCode(phone).status()).isEqualTo(204);
		}

		Answer fourth = askForCode(phone);

		assertThat(fourth.status()).isEqualTo(429);
		assertThat(fourth.code()).isEqualTo("TOO_MANY_CODES");
		assertThat(sms.sentTo(phone)).hasSize(3);
		clock.advance(Duration.ofHours(1));
		assertThat(askForCode(phone).status()).isEqualTo(204);
	}

	@Test
	void acc4_atMostTenCodesADayForOneNumber() {
		for (int i = 0; i < 10; i++) {
			assertThat(askForCode(phone).status()).isEqualTo(204);
			clock.advance(Duration.ofMinutes(30));
		}
		clock.advance(Duration.ofHours(1));

		assertThat(askForCode(phone).code()).isEqualTo("TOO_MANY_CODES");
		clock.advance(Duration.ofHours(18));
		assertThat(askForCode(phone).status()).isEqualTo(204);
	}

	@Test
	void acc4_atMostTwentyCodesAnHourFromOneNetworkAddress() {
		for (int i = 0; i < 20; i++) {
			assertThat(askForCode(newPhone()).status()).isEqualTo(204);
		}

		assertThat(askForCode(phone).code()).isEqualTo("TOO_MANY_CODES");
		assertThat(sms.sentTo(phone)).isEmpty();
	}

	@Test
	void acc4_manyRequestsAtTheSameMomentDoNotSlipThrough() throws Exception {
		List<Answer> answers = atOnce(10, () -> new TestBrowser(client).post("/api/v1/auth/codes", codeRequest(phone)));

		assertThat(answers).filteredOn(answer -> answer.status() == 204).hasSize(3);
		assertThat(answers).filteredOn(answer -> answer.status() == 429).hasSize(7);
		assertThat(sms.sentTo(phone)).hasSize(3);
	}

	/** Otherwise a problem at the SMS company would lock people out for an hour. */
	@Test
	void acc4_anSmsThatWasNotSentDoesNotCount() {
		sms.failNext(3);
		for (int i = 0; i < 3; i++) {
			Answer failed = askForCode(phone);
			assertThat(failed.status()).isEqualTo(503);
			assertThat(failed.code()).isEqualTo("SMS_NOT_SENT");
		}

		assertThat(askForCode(phone).status()).isEqualTo(204);
	}

	@Test
	void acc5_signUpLooksTheSameForANumberWithAnAccountAndItsOwnerIsTold() {
		signUp(phone);
		TestBrowser stranger = new TestBrowser(client);
		PhoneNumber unknown = newPhone();

		Answer forKnown = stranger.post("/api/v1/auth/codes", codeRequest(phone));
		Answer forUnknown = stranger.post("/api/v1/auth/codes", codeRequest(unknown));

		assertThat(forKnown).isEqualTo(forUnknown);
		assertThat(sms.sentTo(phone).getLast())
			.isEqualTo("You already have an account on Wedding App with this number. Log in: https://wedding.test/log-in");
		assertThat(stranger.post("/api/v1/auth/codes/check", typed(phone, "123456")))
			.isEqualTo(stranger.post("/api/v1/auth/codes/check", typed(unknown, another(lastCode(unknown)))));
		assertThat(accountsWith(phone)).isOne();
	}

	@Test
	void acc5_loginAnswersTheSameForAnUnknownNumberAndAWrongPassword() {
		signUp(phone);

		Answer wrongPassword = login(phone, "wrong password");
		Answer unknownNumber = login(newPhone(), "wrong password");

		assertThat(wrongPassword.status()).isEqualTo(422);
		assertThat(wrongPassword.code()).isEqualTo("LOGIN_NOT_CORRECT");
		assertThat(unknownNumber).isEqualTo(wrongPassword);
		assertThat(login(newPhone(), "").code()).isEqualTo("VALIDATION_FAILED");
	}

	@Test
	void acc5_twoRegistrationsWithTheSameCodeMakeOneAccount() throws Exception {
		askForCode(phone);
		String code = lastCode(phone);

		List<Answer> answers = atOnce(4, () -> new TestBrowser(client).post("/api/v1/auth/register", registration(phone, code)));

		assertThat(answers).filteredOn(answer -> answer.status() == 201).hasSize(1);
		assertThat(answers).filteredOn(answer -> answer.code().equals("CODE_NOT_VALID")).hasSize(3);
		assertThat(accountsWith(phone)).isOne();
	}

	@Test
	void acc14_tenWrongPasswordsCloseTheLoginForAnHour() {
		signUp(phone);
		for (int i = 0; i < 10; i++) {
			assertThat(login(phone, "wrong password").code()).isEqualTo("LOGIN_NOT_CORRECT");
		}

		Answer refused = login(phone, PASSWORD);

		assertThat(refused.status()).isEqualTo(429);
		assertThat(refused.code()).isEqualTo("TOO_MANY_LOGINS");
		clock.advance(Duration.ofHours(1));
		assertThat(login(phone, PASSWORD).status()).isEqualTo(200);
	}

	@Test
	void acc14_aRightPasswordStartsTheCountAgain() {
		signUp(phone);
		for (int round = 0; round < 2; round++) {
			for (int i = 0; i < 9; i++) {
				login(phone, "wrong password");
			}
			assertThat(login(phone, PASSWORD).status()).isEqualTo(200);
		}
	}

	@Test
	void acc14_atMostAHundredWrongPasswordsAnHourFromOneNetworkAddress() {
		signUp(phone);
		jdbc.sql("""
				INSERT INTO accounts.failed_login (id, phone_hash, network_hash, created_at, updated_at)
				SELECT gen_random_uuid(), sha256(n::text::bytea), network_hash, created_at, created_at
				FROM generate_series(1, 99) n, (SELECT network_hash, created_at FROM accounts.one_time_code LIMIT 1) here""")
			.update();
		assertThat(login(newPhone(), "wrong password").code()).isEqualTo("LOGIN_NOT_CORRECT");

		assertThat(login(phone, PASSWORD).code()).isEqualTo("TOO_MANY_LOGINS");
	}

	@Test
	void logsInAndOutOnAnotherDevice() {
		signUp(phone);
		browser = new TestBrowser(client);
		assertThat(browser.get("/api/v1/me").status()).isEqualTo(401);

		assertThat(login(phone, PASSWORD).json().get("phone").asString()).isEqualTo(phone.value());
		assertThat(browser.get("/api/v1/me").status()).isEqualTo(200);
		ResponseCookie session = browser.cookie("JSESSIONID");

		assertThat(browser.post("/api/v1/auth/logout", "").status()).isEqualTo(204);
		browser.setCookie(session);
		assertThat(browser.get("/api/v1/me").status()).as("the server forgot it too").isEqualTo(401);
		assertThat(browser.post("/api/v1/auth/logout", "").status()).isEqualTo(204);
	}

	@Test
	void eachPersonSeesOnlyTheirOwnAccount() {
		PhoneNumber other = newPhone();
		signUp(phone);
		TestBrowser first = browser;
		browser = new TestBrowser(client);
		signUp(other);

		assertThat(first.get("/api/v1/me").json().get("phone").asString()).isEqualTo(phone.value());
		assertThat(browser.get("/api/v1/me").json().get("phone").asString()).isEqualTo(other.value());
	}

	/** Otherwise somebody could plant a session on a shared computer and use it once the next person has logged in. */
	@Test
	void loginStartsANewSessionWithASafeCookie() {
		signUp(phone);
		ResponseCookie before = browser.cookie("JSESSIONID");

		login(phone, PASSWORD);

		ResponseCookie after = browser.cookie("JSESSIONID");
		assertThat(after.getValue()).isNotEqualTo(before.getValue());
		assertThat(after.isHttpOnly()).isTrue();
		assertThat(after.isSecure()).isTrue();
		assertThat(after.getSameSite()).isEqualToIgnoringCase("Lax");
		browser.setCookie(before);
		assertThat(browser.get("/api/v1/me").status()).isEqualTo(401);
	}

	@Test
	void messagesUseTheChosenLanguage() {
		browser.post("/api/v1/auth/codes", codeRequest(phone).replace("\"en\"", "\"si\""));
		assertThat(sms.sentTo(phone).getLast()).startsWith("ඔබේ විවාහ යෙදුම කේතය");
		browser.post("/api/v1/auth/register", registration(phone, lastCode(phone)).replace("\"en\"", "\"si\""));

		notifications.notify(new AccountId(UUID.fromString(browser.get("/api/v1/me").json().get("id").asString())),
				Template.NEW_ACCESS_REQUEST, Map.of());

		await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
				assertThat(sms.sentTo(phone).getLast()).startsWith("ඔබට නව ඉල්ලීමක් ඇත"));
	}

	@Test
	void languageWithoutTextsIsRefused() {
		assertThat(browser.post("/api/v1/auth/codes", codeRequest(phone).replace("\"en\"", "\"fr\"")).code())
			.isEqualTo("LANGUAGE_NOT_SUPPORTED");
		assertThat(sms.sentTo(phone)).isEmpty();
	}

	@Test
	void oldTriesAreDeletedAfterADay() {
		askForCode(phone);
		login(phone, "wrong password");

		clock.advance(Duration.ofDays(1));
		jobs.run("DeleteOldTries.run");
		assertThat(savedTries()).isEqualTo(2);

		clock.advance(Duration.ofSeconds(1));
		jobs.run("DeleteOldTries.run");
		assertThat(savedTries()).isZero();
	}

	/** 00-foundation.md, section 10. */
	@Test
	void logsContainNothingPersonal(CapturedOutput log) {
		askForCode(phone);
		String code = lastCode(phone);
		check(phone, another(code));
		register(phone, code);
		login(phone, "wrong password");
		sms.failNext(1);
		askForCode(phone);

		assertThat(log.getAll()).contains("The SMS with a code was not sent")
			.doesNotContain(phone.value(), phone.value().substring(3), code, PASSWORD, "Perera", "wrong password");
	}

	private void signUp(PhoneNumber number) {
		askForCode(number);
		assertThat(register(number, lastCode(number)).status()).isEqualTo(201);
	}

	private Answer askForCode(PhoneNumber number) {
		return browser.post("/api/v1/auth/codes", codeRequest(number));
	}

	private Answer check(PhoneNumber number, String code) {
		return browser.post("/api/v1/auth/codes/check", typed(number, code));
	}

	private Answer register(PhoneNumber number, String code) {
		return browser.post("/api/v1/auth/register", registration(number, code));
	}

	private Answer login(PhoneNumber number, String password) {
		return browser.post("/api/v1/auth/login", """
				{"phone": "%s", "password": "%s"}""".formatted(number.value(), password));
	}

	private static String codeRequest(PhoneNumber number) {
		return """
				{"destination": "%s", "purpose": "SIGN_UP", "language": "en"}""".formatted(number.value());
	}

	private static String typed(PhoneNumber number, String code) {
		return """
				{"destination": "%s", "purpose": "SIGN_UP", "code": "%s"}""".formatted(number.value(), code);
	}

	private static String registration(PhoneNumber number, String code) {
		return """
				{"phone": "%s", "code": "%s", "password": "%s", "displayName": "නිමාලි Perera", "language": "en", "adult": true}"""
			.formatted(number.value(), code, PASSWORD);
	}

	private String lastCode(PhoneNumber number) {
		Matcher code = SIX_DIGITS.matcher(sms.sentTo(number).getLast());
		assertThat(code.find()).isTrue();
		return code.group();
	}

	private static String another(String code) {
		return code.equals("000000") ? "000001" : "000000";
	}

	private int accountsWith(PhoneNumber number) {
		return jdbc.sql("SELECT count(*) FROM accounts.account WHERE phone_hash = ?").param(hashes.of("phone", number.value()))
			.query(Integer.class).single();
	}

	private static PhoneNumber newPhone() {
		return new PhoneNumber("+9477" + ThreadLocalRandom.current().nextInt(1_000_000, 10_000_000));
	}

	private static String hex(String text) {
		return HexFormat.of().formatHex(text.getBytes(StandardCharsets.UTF_8));
	}

	private static List<Answer> atOnce(int people, Callable<Answer> call) throws Exception {
		try (ExecutorService threads = Executors.newFixedThreadPool(people)) {
			List<Future<Answer>> calls = IntStream.range(0, people).mapToObj(i -> threads.submit(call)).toList();
			List<Answer> answers = new ArrayList<>();
			for (Future<Answer> one : calls) {
				answers.add(one.get());
			}
			return answers;
		}
	}

	private int savedTries() {
		return jdbc.sql("""
				SELECT (SELECT count(*) FROM accounts.one_time_code) + (SELECT count(*) FROM accounts.failed_login)""")
			.query(Integer.class).single();
	}
}
