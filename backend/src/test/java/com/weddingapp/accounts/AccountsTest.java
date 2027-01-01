package com.weddingapp.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import com.weddingapp.ScheduledJobs;
import com.weddingapp.TestBrowser;
import com.weddingapp.TestBrowser.Answer;
import com.weddingapp.TestClock;
import com.weddingapp.TestSms;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.KeyedHash;
import com.weddingapp.shared.PhoneNumber;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.client.RestTestClient;

/** What the tests of sign-up, login, devices and password reset have in common. */
abstract class AccountsTest {

	static final String PASSWORD = "long enough 1";
	static final Pattern SIX_DIGITS = Pattern.compile("\\b[0-9]{6}\\b");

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
	KeyedHash hashes;

	final PhoneNumber phone = newPhone();
	TestBrowser browser;

	/** All tests come from the same network address, so they would use up each other's limits. */
	@BeforeEach
	void setUp() {
		browser = new TestBrowser(client);
		sms.failNext(0);
		jdbc.sql("DELETE FROM accounts.one_time_code").update();
		jdbc.sql("DELETE FROM accounts.failed_login").update();
	}

	void signUp(PhoneNumber number) {
		askForCode(number);
		assertThat(register(number, lastCode(number)).status()).isEqualTo(201);
	}

	Answer askForCode(PhoneNumber number) {
		return browser.post("/api/v1/auth/codes", codeRequest(number));
	}

	Answer check(PhoneNumber number, String code) {
		return browser.post("/api/v1/auth/codes/check", typed(number, code));
	}

	Answer register(PhoneNumber number, String code) {
		return browser.post("/api/v1/auth/register", registration(number, code));
	}

	Answer login(PhoneNumber number, String password) {
		return browser.post("/api/v1/auth/login", """
				{"phone": "%s", "password": "%s"}""".formatted(number.value(), password));
	}

	Answer login(PhoneNumber number, String password, String code) {
		return browser.post("/api/v1/auth/login", """
				{"phone": "%s", "password": "%s", "code": "%s"}""".formatted(number.value(), password, code));
	}

	static String codeRequest(PhoneNumber number) {
		return """
				{"destination": "%s", "purpose": "SIGN_UP", "language": "en"}""".formatted(number.value());
	}

	static String typed(PhoneNumber number, String code) {
		return """
				{"destination": "%s", "purpose": "SIGN_UP", "code": "%s"}""".formatted(number.value(), code);
	}

	static String registration(PhoneNumber number, String code) {
		return """
				{"phone": "%s", "code": "%s", "password": "%s", "displayName": "නිමාලි Perera", "language": "en", "adult": true,
				"consents": [{"purpose": "TERMS", "textVersion": 1, "language": "en"},
				  {"purpose": "DATA_ABROAD", "textVersion": 1, "language": "en"}]}"""
			.formatted(number.value(), code, PASSWORD);
	}

	String lastCode(PhoneNumber number) {
		Matcher code = SIX_DIGITS.matcher(sms.sentTo(number).getLast());
		assertThat(code.find()).isTrue();
		return code.group();
	}

	static String another(String code) {
		return code.equals("000000") ? "000001" : "000000";
	}

	int accountsWith(PhoneNumber number) {
		return jdbc.sql("SELECT count(*) FROM accounts.account WHERE phone_hash = ?").param(hashes.of("phone", number.value()))
			.query(Integer.class).single();
	}

	/** Signs up a new person and makes their browser the current one. */
	PhoneNumber anotherPerson() {
		browser = new TestBrowser(client);
		PhoneNumber other = newPhone();
		signUp(other);
		return other;
	}

	AccountId accountId() {
		return AccountId.of(browser.get("/api/v1/me").json().get("id").asString());
	}

	static PhoneNumber newPhone() {
		return new PhoneNumber("+9477" + ThreadLocalRandom.current().nextInt(1_000_000, 10_000_000));
	}

	static List<Answer> atOnce(int people, Callable<Answer> call) throws Exception {
		try (ExecutorService threads = Executors.newFixedThreadPool(people)) {
			List<Future<Answer>> calls = IntStream.range(0, people).mapToObj(i -> threads.submit(call)).toList();
			List<Answer> answers = new ArrayList<>();
			for (Future<Answer> one : calls) {
				answers.add(one.get());
			}
			return answers;
		}
	}
}
