package com.weddingapp.accounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.weddingapp.IntegrationTest;
import com.weddingapp.TestBrowser;
import com.weddingapp.TestBrowser.Answer;
import com.weddingapp.accounts.application.Browser;
import com.weddingapp.accounts.application.DeviceSessions;
import com.weddingapp.accounts.application.LogIn;
import com.weddingapp.accounts.domain.Account;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.PhoneNumber;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.ResponseCookie;
import tools.jackson.databind.JsonNode;

/** docs/specs/01-accounts.md, build step 2. Each name starts with the rule it shows. */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class DevicesAndPasswordResetTest extends AccountsTest {

	private static final String NEW_PASSWORD = "another long one 2";
	private static final String CHROME_ON_ANDROID = "Mozilla/5.0 (Linux; Android 16; K) AppleWebKit/537.36 (KHTML, like Gecko) "
			+ "Chrome/143.0.0.0 Mobile Safari/537.36";

	@Autowired
	LogIn logIn;

	@Autowired
	DeviceSessions sessions;

	@Test
	void acc6_aNewDeviceNeedsACodeAfterThePassword() {
		signUp(phone);
		browser = new TestBrowser(client);

		Answer first = login(phone, PASSWORD);

		assertThat(first.status()).isEqualTo(403);
		assertThat(first.code()).isEqualTo("CODE_REQUIRED");
		assertThat(browser.get("/api/v1/me").status()).as("not logged in yet").isEqualTo(401);
		String code = lastCode(phone);
		assertThat(sms.sentTo(phone)).hasSize(2);
		assertThat(login(phone, PASSWORD, another(code)).code()).isEqualTo("CODE_NOT_VALID");
		assertThat(browser.get("/api/v1/me").status()).isEqualTo(401);
		assertThat(login(phone, PASSWORD, code).status()).isEqualTo(200);
		assertThat(browser.get("/api/v1/me").json().get("phone").asString()).isEqualTo(phone.value());
	}

	/** Otherwise a stranger could make us send SMS, and would learn when a password is right. */
	@Test
	void acc6_aWrongPasswordSendsNoCodeAndACodeDoesNotReplaceThePassword() {
		signUp(phone);
		browser = new TestBrowser(client);

		assertThat(login(phone, "wrong password").code()).isEqualTo("LOGIN_NOT_CORRECT");
		assertThat(sms.sentTo(phone)).hasSize(1);

		login(phone, PASSWORD);
		assertThat(login(phone, "wrong password", lastCode(phone)).code()).isEqualTo("LOGIN_NOT_CORRECT");
		assertThat(login(newPhone(), "wrong password", "123456").code()).isEqualTo("LOGIN_NOT_CORRECT");
	}

	@Test
	void acc6_aCodeWorksOnlyOnceAndOnlyForThis() {
		signUp(phone);
		browser = new TestBrowser(client);
		login(phone, PASSWORD);
		String code = lastCode(phone);

		assertThat(reset(phone, code, NEW_PASSWORD).code()).as("not for a new password").isEqualTo("CODE_NOT_VALID");
		assertThat(login(phone, PASSWORD, code).status()).isEqualTo(200);

		browser = new TestBrowser(client);
		assertThat(login(phone, PASSWORD, code).code()).as("not twice").isEqualTo("CODE_NOT_VALID");
		askForResetCode(phone);
		assertThat(login(phone, PASSWORD, lastCode(phone)).code()).as("not one for a new password").isEqualTo("CODE_NOT_VALID");
	}

	@Test
	void acc6_aConfirmedDeviceNeedsNoCodeUntilAYearAfterTheLastLogin() {
		signUp(phone);
		browser.post("/api/v1/auth/logout", "");
		clock.advance(Duration.ofDays(365).minusSeconds(1));
		assertThat(login(phone, PASSWORD).status()).isEqualTo(200);

		clock.advance(Duration.ofDays(365).minusSeconds(1));
		assertThat(login(phone, PASSWORD).status()).isEqualTo(200);

		clock.advance(Duration.ofDays(365));
		assertThat(login(phone, PASSWORD).code()).isEqualTo("CODE_REQUIRED");
		assertThat(login(phone, PASSWORD, lastCode(phone)).status()).isEqualTo(200);
	}

	/** Families share computers. */
	@Test
	void acc6_eachPersonConfirmsASharedDeviceOnce() {
		PhoneNumber other = newPhone();
		signUp(other);
		browser = new TestBrowser(client);
		signUp(phone);

		assertThat(login(other, PASSWORD).code()).isEqualTo("CODE_REQUIRED");
		assertThat(login(other, PASSWORD, lastCode(other)).status()).isEqualTo(200);

		assertThat(login(phone, PASSWORD).status()).isEqualTo(200);
		assertThat(login(other, PASSWORD).status()).isEqualTo(200);
		assertThat(browser.get("/api/v1/me").json().get("phone").asString()).isEqualTo(other.value());
	}

	/** Otherwise somebody could plant their own cookie on a shared computer, and later need only the password. */
	@Test
	void acc6_aCopyOfTheDeviceCookieEndsWithTheNextLogin() {
		signUp(phone);
		ResponseCookie copy = browser.cookie("DEVICE");
		login(phone, PASSWORD);

		browser = new TestBrowser(client);
		browser.setCookie(copy);

		assertThat(login(phone, PASSWORD).code()).isEqualTo("CODE_REQUIRED");
	}

	@Test
	void acc6_codesForNewDevicesCountForTheLimits() {
		signUp(phone);
		browser = new TestBrowser(client);
		login(phone, PASSWORD);
		login(phone, PASSWORD);

		Answer fourth = login(phone, PASSWORD);

		assertThat(fourth.status()).isEqualTo(429);
		assertThat(fourth.code()).isEqualTo("TOO_MANY_CODES");
		assertThat(sms.sentTo(phone)).hasSize(3);
	}

	@Test
	void acc6_nobodyCanAskForOrTryACodeWithoutThePassword() {
		signUp(phone);

		assertThat(browser.post("/api/v1/auth/codes", codeRequest(phone).replace("SIGN_UP", "NEW_DEVICE")).status()).isEqualTo(400);
		assertThat(browser.post("/api/v1/auth/codes/check", typed(phone, "123456").replace("SIGN_UP", "NEW_DEVICE")).status())
			.isEqualTo(400);
		assertThat(sms.sentTo(phone)).hasSize(1);
	}

	@Test
	void acc7_aSessionEndsThirtyDaysAfterTheLogin() {
		signUp(phone);

		clock.advance(Duration.ofDays(30).minusSeconds(1));
		assertThat(browser.get("/api/v1/me").status()).isEqualTo(200);
		clock.advance(Duration.ofSeconds(1));

		assertThat(browser.get("/api/v1/me").status()).isEqualTo(401);
		assertThat(browser.get("/api/v1/me/devices").status()).isEqualTo(401);
	}

	@Test
	void acc7_aLoginEndsTheSessionOfThePersonBefore() {
		signUp(phone);
		ResponseCookie before = browser.cookie("SESSION");
		signUp(newPhone());

		browser.setCookie(before);

		assertThat(browser.get("/api/v1/me").status()).isEqualTo(401);
	}

	@Test
	void acc7_cookiesAreSafeAndStayWhenTheBrowserIsClosed() {
		signUp(phone);

		assertThat(List.of(browser.cookie("SESSION"), browser.cookie("DEVICE"))).allSatisfy(cookie -> {
			assertThat(cookie.isHttpOnly()).isTrue();
			assertThat(cookie.isSecure()).isTrue();
			assertThat(cookie.getSameSite()).isEqualTo("Lax");
		});
		assertThat(browser.cookie("SESSION").getMaxAge()).isEqualTo(Duration.ofDays(30));
		assertThat(browser.cookie("DEVICE").getMaxAge()).isEqualTo(Duration.ofDays(365));
		assertThat(browser.cookie("JSESSIONID")).isNull();
	}

	@Test
	void acc7_listsTheDevicesThatAreLoggedInNewestFirst() {
		PhoneNumber other = newPhone();
		signUp(other);
		browser = new TestBrowser(client);
		signUp(phone);
		TestBrowser computer = browser;
		clock.advance(Duration.ofMinutes(1));
		browser = new TestBrowser(client, CHROME_ON_ANDROID);
		loginWithCode(phone);

		Answer answer = computer.get("/api/v1/me/devices");

		assertThat(answer.status()).isEqualTo(200);
		List<JsonNode> devices = answer.json().valueStream().toList();
		assertThat(devices).hasSize(2);
		assertThat(devices.getFirst().propertyNames())
			.containsExactlyInAnyOrder("id", "browser", "system", "loggedInAt", "current");
		assertThat(devices.getFirst().get("browser").asString()).isEqualTo("Chrome");
		assertThat(devices.getFirst().get("system").asString()).isEqualTo("Android");
		assertThat(devices.getFirst().get("loggedInAt").asString()).isEqualTo(clock.instant().toString());
		assertThat(devices).extracting(device -> device.get("current").asBoolean()).containsExactly(false, true);
		assertThat(devices.getLast().get("browser").isNull()).as("unknown").isTrue();

		browser.post("/api/v1/auth/logout", "");
		assertThat(computer.get("/api/v1/me/devices").json().size()).isEqualTo(1);
	}

	@Test
	void acc7_endsAnotherDeviceWhichThenNeedsACodeAgain() {
		signUp(phone);
		TestBrowser computer = browser;
		browser = new TestBrowser(client);
		loginWithCode(phone);

		assertThat(computer.delete("/api/v1/me/devices/" + idOfOtherDevice(computer)).status()).isEqualTo(204);

		assertThat(browser.get("/api/v1/me").status()).isEqualTo(401);
		assertThat(login(phone, PASSWORD).code()).isEqualTo("CODE_REQUIRED");
		assertThat(computer.get("/api/v1/me/devices").json().size()).isEqualTo(1);
	}

	@Test
	void acc7_anotherAccountCannotSeeOrEndADevice() {
		signUp(phone);
		TestBrowser owner = browser;
		String device = owner.get("/api/v1/me/devices").json().get(0).get("id").asString();
		browser = new TestBrowser(client);
		assertThat(browser.delete("/api/v1/me/devices/" + device).status()).as("visitor").isEqualTo(401);
		signUp(newPhone());

		Answer refused = browser.delete("/api/v1/me/devices/" + device);

		assertThat(refused.status()).isEqualTo(404);
		assertThat(refused.code()).isEqualTo("NOT_FOUND");
		assertThat(browser.get("/api/v1/me/devices").json().toString()).doesNotContain(device);
		assertThat(owner.get("/api/v1/me").status()).isEqualTo(200);
	}

	@Test
	void acc7_aNewPasswordEndsEverySessionAndForgetsEveryDevice() {
		signUp(phone);
		TestBrowser computer = browser;
		browser = new TestBrowser(client);
		askForResetCode(phone);
		String code = lastCode(phone);
		assertThat(checkResetCode(phone, code).status()).isEqualTo(204);

		Answer done = reset(phone, code, NEW_PASSWORD);

		assertThat(done.status()).isEqualTo(200);
		assertThat(done.json().get("phone").asString()).isEqualTo(phone.value());
		assertThat(browser.get("/api/v1/me")).as("logged in").isEqualTo(done);
		assertThat(login(phone, NEW_PASSWORD).status()).as("the code confirmed this device").isEqualTo(200);
		assertThat(computer.get("/api/v1/me").status()).isEqualTo(401);
		browser = computer;
		assertThat(login(phone, PASSWORD).code()).isEqualTo("LOGIN_NOT_CORRECT");
		assertThat(login(phone, NEW_PASSWORD).code()).isEqualTo("CODE_REQUIRED");
	}

	/** Checking a password is slow, so a new one can be saved meanwhile. */
	@Test
	void acc7_aLoginWithTheOldPasswordDoesNotSurviveANewOne() {
		signUp(phone);
		Account checked = logIn.logIn(phone, PASSWORD, null, browser.cookie("DEVICE").getValue(), "network");
		askForResetCode(phone);
		assertThat(reset(phone, lastCode(phone), NEW_PASSWORD).status()).isEqualTo(200);

		assertThatExceptionOfType(DomainException.class)
			.isThrownBy(() -> sessions.start(checked, new Browser(null, null, null, null)))
			.satisfies(refused -> assertThat(refused.code()).isEqualTo("LOGIN_NOT_CORRECT"));
	}

	@Test
	void acc5_resetLooksTheSameForANumberWithoutAnAccountAndItsOwnerIsTold() {
		signUp(phone);
		browser = new TestBrowser(client);
		PhoneNumber unknown = newPhone();

		Answer forKnown = askForResetCode(phone);
		Answer forUnknown = askForResetCode(unknown);

		assertThat(forKnown.status()).isEqualTo(204);
		assertThat(forUnknown).isEqualTo(forKnown);
		assertThat(sms.sentTo(unknown))
			.containsExactly("There is no account on Wedding App with this number. Sign up: https://wedding.test/sign-up");
		String wrong = another(lastCode(phone));
		assertThat(checkResetCode(unknown, wrong)).isEqualTo(checkResetCode(phone, wrong));
		assertThat(reset(unknown, wrong, NEW_PASSWORD)).isEqualTo(reset(phone, wrong, NEW_PASSWORD));
		assertThat(accountsWith(unknown)).isZero();
	}

	@Test
	void acc5_resetSendsTheCodeInTheLanguageOfTheAccount() {
		askForCode(phone);
		browser.post("/api/v1/auth/register", registration(phone, lastCode(phone)).replace("\"en\"", "\"si\""));

		askForResetCode(phone);

		assertThat(sms.sentTo(phone).getLast()).startsWith("ඔබේ විවාහ යෙදුම කේතය");
	}

	@Test
	void acc1_aNewPasswordAlsoNeedsTenCharacters() {
		signUp(phone);
		askForResetCode(phone);

		Answer refused = reset(phone, lastCode(phone), "too short");

		assertThat(refused.status()).isEqualTo(400);
		assertThat(refused.json().at("/errors/0/field").asString()).isEqualTo("newPassword");
		assertThat(reset(phone, lastCode(phone), NEW_PASSWORD).status()).as("the code still works").isEqualTo(200);
	}

	@Test
	void acc3_aResetCodeWorksOnce() throws Exception {
		signUp(phone);
		askForResetCode(phone);
		String code = lastCode(phone);

		List<Answer> answers = atOnce(4, () -> new TestBrowser(client).post("/api/v1/auth/password-reset",
				resetRequest(phone, code, NEW_PASSWORD)));

		assertThat(answers).filteredOn(answer -> answer.status() == 200).hasSize(1);
		assertThat(answers).filteredOn(answer -> answer.code().equals("CODE_NOT_VALID")).hasSize(3);
	}

	@Test
	void acc3_fiveWrongCodesCloseTheReset() {
		signUp(phone);
		askForResetCode(phone);
		String code = lastCode(phone);
		for (int i = 0; i < 5; i++) {
			assertThat(reset(phone, another(code), NEW_PASSWORD).code()).isEqualTo("CODE_NOT_VALID");
		}

		assertThat(reset(phone, code, NEW_PASSWORD).code()).isEqualTo("CODE_NOT_VALID");
		assertThat(login(phone, PASSWORD).status()).as("the old password stays").isEqualTo(200);
	}

	@Test
	void acc14_aNewPasswordOpensTheLoginAgain() {
		signUp(phone);
		for (int i = 0; i < 10; i++) {
			login(phone, "wrong password");
		}
		assertThat(login(phone, PASSWORD).code()).isEqualTo("TOO_MANY_LOGINS");
		askForResetCode(phone);

		reset(phone, lastCode(phone), NEW_PASSWORD);

		assertThat(login(phone, NEW_PASSWORD).status()).isEqualTo(200);
	}

	@Test
	void databaseHasOnlyHashesOfTheCookies() {
		signUp(phone);

		String devices = String.join("\n", jdbc.sql("SELECT row_to_json(d)::text FROM accounts.device d").query(String.class).list());

		assertThat(devices).contains("session_hash", "token_hash")
			.doesNotContain(browser.cookie("SESSION").getValue(), browser.cookie("DEVICE").getValue());
	}

	@Test
	void devicesAreDeletedAYearAfterTheLastLogin() {
		jdbc.sql("DELETE FROM accounts.device").update();
		signUp(phone);

		clock.advance(Duration.ofDays(365));
		jobs.run("DeleteOldDevices.run");
		assertThat(savedDevices()).isOne();

		clock.advance(Duration.ofSeconds(1));
		jobs.run("DeleteOldDevices.run");
		assertThat(savedDevices()).isZero();
	}

	/** 00-foundation.md, section 10. */
	@Test
	void logsContainNothingPersonal(CapturedOutput log) {
		signUp(phone);
		browser = new TestBrowser(client);
		loginWithCode(phone);
		askForResetCode(phone);
		reset(phone, lastCode(phone), NEW_PASSWORD);

		assertThat(log.getAll()).doesNotContain(phone.value(), phone.value().substring(3), lastCode(phone), PASSWORD,
				NEW_PASSWORD, browser.cookie("SESSION").getValue(), browser.cookie("DEVICE").getValue());
	}

	private void loginWithCode(PhoneNumber number) {
		login(number, PASSWORD);
		assertThat(login(number, PASSWORD, lastCode(number)).status()).isEqualTo(200);
	}

	private Answer askForResetCode(PhoneNumber number) {
		return browser.post("/api/v1/auth/codes", codeRequest(number).replace("SIGN_UP", "PASSWORD_RESET"));
	}

	private Answer checkResetCode(PhoneNumber number, String code) {
		return browser.post("/api/v1/auth/codes/check", typed(number, code).replace("SIGN_UP", "PASSWORD_RESET"));
	}

	private Answer reset(PhoneNumber number, String code, String newPassword) {
		return browser.post("/api/v1/auth/password-reset", resetRequest(number, code, newPassword));
	}

	private static String resetRequest(PhoneNumber number, String code, String newPassword) {
		return """
				{"phone": "%s", "code": "%s", "newPassword": "%s"}""".formatted(number.value(), code, newPassword);
	}

	private static String idOfOtherDevice(TestBrowser browser) {
		return browser.get("/api/v1/me/devices").json().valueStream().filter(device -> !device.get("current").asBoolean())
			.findFirst().orElseThrow().get("id").asString();
	}

	private int savedDevices() {
		return jdbc.sql("SELECT count(*) FROM accounts.device").query(Integer.class).single();
	}
}
