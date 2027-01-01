package com.weddingapp.accounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.weddingapp.IntegrationTest;
import com.weddingapp.TestBrowser;
import com.weddingapp.TestBrowser.Answer;
import com.weddingapp.accounts.domain.SecondFactor;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipInputStream;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessException;
import org.springframework.security.crypto.encrypt.BytesEncryptor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** docs/specs/01-accounts.md, build step 5. Each name starts with the rule it shows. */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class AdministratorsTest extends AccountsTest {

	private static final String SECOND_FACTOR = "/api/v1/admin/second-factor";
	private static final String DATA_REQUESTS = "/api/v1/admin/data-requests";
	private static final String DELETION = "/api/v1/me/deletion";

	@Autowired
	List<ApplicationRunner> runners;

	@Autowired
	BytesEncryptor encryptor;

	CapturedOutput output;

	/** Requests of other tests would be in the list too. */
	@BeforeEach
	void startWithoutRequests(CapturedOutput output) {
		this.output = output;
		jdbc.sql("UPDATE accounts.account SET deletion_requested_at = NULL").update();
		jdbc.sql("DELETE FROM accounts.data_export").update();
	}

	@AfterEach
	void clear() {
		jdbc.sql("DELETE FROM events.event_publication").update();
	}

	@Test
	void acc16_onlyTheCommandMakesAnAdministratorAndTakesTheRoleAwayAtOnce() {
		signUp(phone);
		assertThat(browser.get("/api/v1/me").json().get("roles")).isEmpty();
		assertThat(browser.get(DATA_REQUESTS).status()).isEqualTo(404);

		assertThat(command("add", phone, "Runs the website")).isZero();

		assertThat(browser.get("/api/v1/me").json().get("roles").valueStream().map(JsonNode::asString))
			.containsExactly("ADMIN");
		assertThat(enterCode(phone).status()).isEqualTo(204);
		assertThat(browser.get(DATA_REQUESTS).status()).isEqualTo(200);

		assertThat(command("remove", phone, "Left the team")).isZero();

		assertThat(browser.get("/api/v1/me").json().get("roles")).isEmpty();
		assertThat(browser.get(DATA_REQUESTS).status()).isEqualTo(404);
		assertThat(jdbc.sql("SELECT count(*) FROM accounts.second_factor WHERE account_id = ?").param(accountId().value())
			.query(Integer.class).single()).isZero();
	}

	@Test
	void acc16_forMembersEveryAdministratorAddressLooksLikeOneThatDoesNotExist() {
		signUp(phone);
		Answer unknown = browser.get("/api/v1/nothing-here");

		for (Answer refused : List.of(browser.get(DATA_REQUESTS), browser.get("/api/v1/admin/nothing-here"),
				browser.post(SECOND_FACTOR, "{\"code\": \"123456\"}"), showHolder(accountId(), "Curious"))) {
			assertThat(refused.status()).isEqualTo(404);
			assertThat(refused.code()).isEqualTo(unknown.code()).isEqualTo("NOT_FOUND");
		}
	}

	@Test
	void acc16_visitorsHaveToLogInFirst() {
		for (Answer refused : List.of(browser.get(DATA_REQUESTS), browser.post(SECOND_FACTOR, "{\"code\": \"123456\"}"),
				showHolder(AccountId.create(), "Curious"))) {
			assertThat(refused.status()).isEqualTo(401);
		}
	}

	@Test
	void acc16_theCommandRefusesWhatMakesNoSenseAndSaysWhy() {
		PhoneNumber stranger = newPhone();
		assertThat(command("add", stranger, "Runs the website")).isOne();
		assertThat(output).contains("No account has this phone number");

		signUp(phone);
		assertThat(command("remove", phone, "Left the team")).isOne();
		assertThat(command("new-key", phone, "Lost the phone")).isOne();
		assertThat(output).contains("This account is not an administrator.");
		assertThat(command("destroy", phone, "Why not")).isOne();
		assertThat(run("--administrator=add", "--phone=" + phone.value())).isOne();
		assertThat(run("--administrator=add", "--phone=" + phone.value(), "--reason= ")).isOne();
		assertThat(output).contains("--reason is missing");
		assertThat(run("--administrator=add", "--phone=12", "--reason=Runs the website")).isOne();
		assertThat(output).contains("No such phone number exists");
		assertThat(actionsAbout(accountId())).isEmpty();
		assertThat(browser.get(DATA_REQUESTS).status()).isEqualTo(404);

		command("add", phone, "Runs the website");
		assertThat(command("add", phone, "Runs the website")).isOne();
		assertThat(output).contains("This account is an administrator already");
		assertThat(actionsAbout(accountId())).containsExactly("ROLE_GIVEN");
		assertThat(output).as("a log may not contain it").doesNotContain(phone.value());
	}

	@Test
	void acc16_aNormalStartRunsNoCommand() {
		assertThat(run()).isZero();

		assertThat(output).doesNotContain("Nothing was changed", "an administrator");
	}

	@Test
	void acc16_anAdministratorCannotDeleteTheAccountUntilTheRoleIsTakenAway() {
		signUp(phone);
		command("add", phone, "Runs the website");

		Answer refused = requestDeletion();

		assertThat(refused.status()).isEqualTo(409);
		assertThat(refused.code()).isEqualTo("ADMINISTRATOR_CANNOT_LEAVE");
		assertThat(browser.get("/api/v1/me").json().get("deletionAt").isNull()).isTrue();
		command("remove", phone, "Left the team");
		assertThat(requestDeletion().status()).isEqualTo(200);
		assertThat(command("add", phone, "Came back")).isOne();
		assertThat(output).contains("This account will be deleted");
	}

	@Test
	void acc17_theLoginAloneOpensNothing() {
		signUp(phone);
		command("add", phone, "Runs the website");

		for (Answer refused : List.of(browser.get(DATA_REQUESTS), showHolder(accountId(), "Curious"),
				browser.get("/api/v1/admin/nothing-here"))) {
			assertThat(refused.status()).isEqualTo(403);
			assertThat(refused.code()).isEqualTo("SECOND_FACTOR_REQUIRED");
		}
		assertThat(browser.get("/api/v1/me").status()).as("what every member sees").isEqualTo(200);
		assertThat(actionsBy(accountId())).isEmpty();
	}

	@Test
	void acc17_theCodeOpensThePagesForTwelveHours() {
		signUp(phone);
		command("add", phone, "Runs the website");
		Instant start = clock.instant();
		enterCode(phone);

		clock.set(start.plus(Duration.ofHours(12)).minusSeconds(1));
		assertThat(browser.get(DATA_REQUESTS).status()).isEqualTo(200);
		clock.set(start.plus(Duration.ofHours(12)));
		assertThat(browser.get(DATA_REQUESTS).code()).isEqualTo("SECOND_FACTOR_REQUIRED");

		enterCode(phone);
		assertThat(browser.get(DATA_REQUESTS).status()).isEqualTo(200);
	}

	@Test
	void acc17_theCodeCountsOnlyInTheSessionInWhichItWasEntered() {
		signUp(phone);
		command("add", phone, "Runs the website");
		enterCode(phone);
		TestBrowser first = browser;

		browser = new TestBrowser(client);
		login(phone, PASSWORD);
		assertThat(login(phone, PASSWORD, lastCode(phone)).status()).isEqualTo(200);
		assertThat(browser.get(DATA_REQUESTS).code()).isEqualTo("SECOND_FACTOR_REQUIRED");
		assertThat(first.get(DATA_REQUESTS).status()).isEqualTo(200);

		first.post("/api/v1/auth/logout", "");
		browser = first;
		assertThat(login(phone, PASSWORD).status()).isEqualTo(200);
		assertThat(first.get(DATA_REQUESTS).code()).as("the same device after a new login")
			.isEqualTo("SECOND_FACTOR_REQUIRED");
	}

	@Test
	void acc17_eachCodeWorksOnce() {
		signUp(phone);
		command("add", phone, "Runs the website");
		String code = appCode(accountId());
		assertThat(enter(code).status()).isEqualTo(204);

		Answer again = enter(code);

		assertThat(again.status()).isEqualTo(422);
		assertThat(again.code()).isEqualTo("SECOND_FACTOR_NOT_CORRECT");
	}

	@Test
	void acc17_eachCodeWorksOnceAlsoForManyAtTheSameMoment() throws Exception {
		signUp(phone);
		command("add", phone, "Runs the website");
		String code = appCode(accountId());
		browser.get(DATA_REQUESTS); // brings the CSRF token, which the calls below share

		List<Answer> answers = atOnce(4, () -> enter(code));

		assertThat(answers).filteredOn(answer -> answer.status() == 204).hasSize(1);
	}

	@Test
	void acc17_afterFiveWrongCodesEveryCodeIsRefusedForAnHour() {
		signUp(phone);
		command("add", phone, "Runs the website");
		for (int i = 0; i < 5; i++) {
			assertThat(enter(another(appCode(accountId()))).code()).isEqualTo("SECOND_FACTOR_NOT_CORRECT");
		}

		Answer refused = enterCode(phone);

		assertThat(refused.status()).isEqualTo(429);
		assertThat(refused.code()).isEqualTo("TOO_MANY_WRONG_CODES");
		clock.advance(Duration.ofHours(1));
		assertThat(enterCode(phone).status()).isEqualTo(204);
		assertThat(browser.post(SECOND_FACTOR, "{\"code\": \"12 456\"}").code()).isEqualTo("VALIDATION_FAILED");
	}

	@Test
	void acc17_aNewKeyEndsTheOldOneAtOnce() {
		signUp(phone);
		command("add", phone, "Runs the website");
		enterCode(phone);
		clock.advance(Duration.ofMinutes(1));
		String oldCode = appCode(accountId());

		assertThat(command("new-key", phone, "Lost the phone")).isZero();

		assertThat(browser.get(DATA_REQUESTS).code()).isEqualTo("SECOND_FACTOR_REQUIRED");
		assertThat(enter(oldCode).code()).isEqualTo("SECOND_FACTOR_NOT_CORRECT");
		assertThat(enterCode(phone).status()).isEqualTo(204);
		assertThat(actionsAbout(accountId())).containsExactlyInAnyOrder("ROLE_GIVEN", "SECOND_FACTOR_REPLACED");
	}

	@Test
	void acc17_theCommandShowsTheKeyThatTheDatabaseHides() {
		signUp(phone);

		command("add", phone, "Runs the website");

		SecondFactor saved = savedFactor(accountId());
		Matcher shown = Pattern.compile("app: +((?:[A-Z2-7]{4} ?){8})").matcher(output.getAll());
		assertThat(shown.find()).isTrue();
		assertThat(shown.group(1).strip()).isEqualTo(saved.keyAsText());
		byte[] column = jdbc.sql("SELECT key FROM accounts.second_factor WHERE account_id = ?").param(accountId().value())
			.query(byte[].class).single();
		assertThat(HexFormat.of().formatHex(column)).doesNotContain(HexFormat.of().formatHex(saved.key()));
	}

	@Test
	void acc18_logsWhoDidWhatAboutWhomWhenAndWhy() {
		AccountId member = leavingPerson();
		AccountId administrator = administrator();
		clock.advance(Duration.ofMinutes(5));

		browser.get(DATA_REQUESTS);
		showHolder(member, " She asked us to call ");

		assertThat(jdbc.sql("SELECT * FROM accounts.action_log WHERE administrator_id = ? ORDER BY id")
			.param(administrator.value()).query().listOfRows()).satisfiesExactly(
					seen -> assertThat(seen).containsEntry("action", "DATA_REQUESTS_SEEN").containsEntry("subject_id", null)
						.containsEntry("reason", null),
					shown -> assertThat(shown).containsEntry("action", "ACCOUNT_HOLDER_SEEN")
						.containsEntry("subject_id", member.value()).containsEntry("reason", "She asked us to call"));
		assertThat(jdbc.sql("SELECT created_at FROM accounts.action_log WHERE subject_id = ?").param(member.value())
			.query(OffsetDateTime.class).single().toInstant()).isEqualTo(clock.instant());
		assertThat(jdbc.sql("SELECT reason FROM accounts.action_log WHERE subject_id = ? AND administrator_id IS NULL")
			.param(administrator.value()).query(String.class).single()).isEqualTo("Runs the website");
	}

	@Test
	void acc18_nobodyCanChangeOrDeleteAnEntry() {
		AccountId member = leavingPerson();
		AccountId administrator = administrator();
		showHolder(member, "She asked us to call");
		Map<String, Object> before = entryAbout(member);

		for (String change : List.of("UPDATE accounts.action_log SET reason = 'Nothing'",
				"UPDATE accounts.action_log SET administrator_id = NULL", "UPDATE accounts.action_log SET subject_id = NULL",
				"UPDATE accounts.action_log SET administrator_id = subject_id",
				"UPDATE accounts.action_log SET created_at = now()", "DELETE FROM accounts.action_log",
				"TRUNCATE accounts.action_log")) {
			assertThatThrownBy(() -> jdbc.sql(change).update()).as(change).isInstanceOf(DataAccessException.class)
				.hasMessageContaining("The action log cannot be changed");
		}

		assertThat(entryAbout(member)).isEqualTo(before).containsEntry("administrator_id", administrator.value());
	}

	/** If the entry cannot be saved, the administrator sees nothing. */
	@Test
	void acc18_withoutAnEntryNothingIsShown() {
		AccountId member = leavingPerson();
		administrator();
		jdbc.sql("ALTER TABLE accounts.action_log ADD CONSTRAINT broken_on_purpose CHECK (false) NOT VALID").update();
		try {
			for (Answer failed : List.of(browser.get(DATA_REQUESTS), showHolder(member, "She asked us to call"))) {
				assertThat(failed.status()).isEqualTo(500);
				assertThat(failed.json().has("items") || failed.json().has("phone")).isFalse();
			}
		} finally {
			jdbc.sql("ALTER TABLE accounts.action_log DROP CONSTRAINT broken_on_purpose").update();
		}
	}

	@Test
	void acc18_myDownloadShowsWhatWasDoneWithMyDataButNotByWhom() {
		AccountId member = leavingPerson();
		TestBrowser membersBrowser = browser;
		PhoneNumber administratorsPhone = newPhone();
		AccountId administrator = administrator(administratorsPhone);
		showHolder(member, "She asked us to call");

		browser = membersBrowser;
		String account = exportedAccount();

		assertThat(JsonMapper.shared().readTree(account).get("administratorActions")).singleElement().satisfies(action -> {
			assertThat(action.get("action").asString()).isEqualTo("ACCOUNT_HOLDER_SEEN");
			assertThat(action.get("reason").asString()).isEqualTo("She asked us to call");
			assertThat(action.get("time").asString()).isEqualTo(clock.instant().toString());
		});
		assertThat(account).doesNotContain(administrator.value().toString(), administratorsPhone.value());
	}

	@Test
	void acc18_afterTheErasureTheEntryStaysWithoutTheIdAndTheReason() {
		AccountId member = leavingPerson();
		PhoneNumber administratorsPhone = newPhone();
		AccountId administrator = administrator(administratorsPhone);
		showHolder(member, "Call Nimali on 077 123 4567");
		UUID entry = (UUID) entryAbout(member).get("id");

		clock.advance(Duration.ofDays(15));
		jobs.run("EraseAccounts");

		assertThat(entry(entry)).containsEntry("action", "ACCOUNT_HOLDER_SEEN").containsEntry("subject_id", null)
			.containsEntry("reason", null).containsEntry("administrator_id", administrator.value());

		AccountId other = leavingPerson();
		browser = new TestBrowser(client);
		login(administratorsPhone, PASSWORD);
		login(administratorsPhone, PASSWORD, lastCode(administratorsPhone));
		enterCode(administratorsPhone);
		showHolder(other, "Asked for help");
		UUID second = (UUID) entryAbout(other).get("id");
		command("remove", administratorsPhone, "Left the team");
		assertThat(requestDeletion().status()).isEqualTo(200);
		jdbc.sql("UPDATE accounts.account SET deletion_requested_at = NULL WHERE id = ?").param(other.value()).update();
		clock.advance(Duration.ofDays(15));
		jobs.run("EraseAccounts");

		assertThat(accountsWith(administratorsPhone)).isZero();
		assertThat(entry(second)).containsEntry("administrator_id", null).containsEntry("subject_id", other.value())
			.containsEntry("reason", "Asked for help");
	}

	@Test
	void acc19_showsWhatIsOpenWithItsDateAndWithoutNames() {
		AccountId leaving = leavingPerson();
		Instant asked = clock.instant();
		PhoneNumber waitingPhone = anotherPerson();
		AccountId waiting = accountId();
		prepareDownload(waiting, asked);
		administrator();

		Answer list = browser.get(DATA_REQUESTS);

		assertThat(list.json()).isEqualTo(JsonMapper.shared().readTree("""
				{"items": [
				  {"kind": "DOWNLOAD", "account": "%s", "requestedAt": "%s", "dueAt": "%s", "late": false},
				  {"kind": "DELETION", "account": "%s", "requestedAt": "%s", "dueAt": "%s", "late": false}],
				"nextCursor": null}""".formatted(waiting.value(), asked, asked.plus(Duration.ofHours(24)), leaving.value(),
				asked, asked.plus(Duration.ofDays(15)))));
		assertThat(list.json().toString()).doesNotContain(waitingPhone.value(), "Perera");
	}

	@Test
	void acc19_marksWhatIsPastItsDateAndPutsItFirst() {
		leavingPerson();
		clock.advance(Duration.ofDays(16));
		AccountId late = accountId();
		leavingPerson();
		administrator();

		JsonNode items = browser.get(DATA_REQUESTS).json().get("items");

		assertThat(items.valueStream().map(item -> item.get("late").asBoolean())).containsExactly(true, false);
		assertThat(items.at("/0/account").asString()).isEqualTo(late.value().toString());
	}

	@Test
	void acc19_isLateOnlyAfterTheDate() {
		leavingPerson();
		Instant due = clock.instant().plus(Duration.ofDays(15));
		clock.set(due);
		administrator();

		assertThat(browser.get(DATA_REQUESTS).json().at("/items/0/late").asBoolean()).isFalse();
		clock.advance(Duration.ofSeconds(1));
		assertThat(browser.get(DATA_REQUESTS).json().at("/items/0/late").asBoolean()).isTrue();
	}

	@Test
	void acc19_leavesOutWhatIsDoneOrUndone() {
		leavingPerson();
		browser.delete(DELETION);
		anotherPerson();
		exportedAccount();
		administrator();

		assertThat(browser.get(DATA_REQUESTS).json().get("items")).isEmpty();
	}

	@Test
	void acc19_everyPageGoesOnWhereTheLastOneEndedAlsoIfThatRequestIsDone() {
		List<AccountId> people = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			clock.advance(Duration.ofSeconds(i % 2)); // some share the same moment
			people.add(leavingPerson());
		}
		administrator();

		JsonNode first = browser.get(DATA_REQUESTS + "?limit=2").json();
		String cursor = first.get("nextCursor").asString();
		UUID next = UUID.fromString(cursor.substring(cursor.lastIndexOf('_') + 1));
		jdbc.sql("UPDATE accounts.account SET deletion_requested_at = NULL WHERE id = ?").param(next).update();
		JsonNode second = browser.get(DATA_REQUESTS + "?limit=2&cursor=" + cursor).json();

		List<String> seen = new ArrayList<>(accounts(first));
		seen.addAll(accounts(second));
		assertThat(seen).hasSize(4).doesNotHaveDuplicates().doesNotContain(next.toString());
		assertThat(people.stream().map(person -> person.value().toString())).containsAll(seen);
		assertThat(second.get("nextCursor").isNull()).isTrue();
		for (String wrong : List.of("limit=0", "limit=51", "cursor=x", "cursor=a_b_c")) {
			assertThat(browser.get(DATA_REQUESTS + "?" + wrong).status()).isEqualTo(400);
		}
	}

	@Test
	void acc20_showsTheNameAndPhoneNumberOnlyWithAReason() {
		signUp(phone);
		requestDeletion();
		AccountId member = accountId();
		AccountId administrator = administrator();

		for (String reason : List.of("", "  ", "x".repeat(501))) {
			assertThat(showHolder(member, reason).code()).isEqualTo("VALIDATION_FAILED");
		}
		assertThat(browser.post(DATA_REQUESTS + "/" + member.value() + "/holder", "{}").status()).isEqualTo(400);
		assertThat(actionsBy(administrator)).isEmpty();

		Answer shown = showHolder(member, "She asked us to call");

		assertThat(shown.status()).isEqualTo(200);
		assertThat(shown.json().get("displayName").asString()).isEqualTo("නිමාලි Perera");
		assertThat(shown.json().get("phone").asString()).isEqualTo(phone.value());
		assertThat(shown.json().size()).isEqualTo(2);
		assertThat(actionsBy(administrator)).containsExactly("ACCOUNT_HOLDER_SEEN");
	}

	@Test
	void acc20_worksOnlyForSomebodyWithAnOpenRequest() {
		signUp(phone);
		AccountId member = accountId();
		TestBrowser membersBrowser = browser;
		AccountId administrator = administrator();
		assertThat(showHolder(member, "Curious").status()).isEqualTo(404);
		assertThat(showHolder(AccountId.create(), "Curious").status()).isEqualTo(404);

		prepareDownload(member, clock.instant());
		assertThat(showHolder(member, "It takes too long").status()).isEqualTo(200);
		jdbc.sql("DELETE FROM accounts.data_export").update();

		assertThat(showHolder(member, "Curious").status()).isEqualTo(404);
		assertThat(actionsBy(administrator)).containsExactly("ACCOUNT_HOLDER_SEEN");
		assertThat(membersBrowser.get(DATA_REQUESTS).status()).isEqualTo(404);
	}

	/** Runs it as the server does, and returns what the shell gets: 0 if it worked. */
	private int command(String name, PhoneNumber number, String reason) {
		return run("--administrator=" + name, "--phone=" + number.value(), "--reason=" + reason);
	}

	private int run(String... arguments) {
		try {
			ApplicationRunner command = runners.stream().filter(ExitCodeGenerator.class::isInstance).findFirst().orElseThrow();
			command.run(new DefaultApplicationArguments(arguments));
			return ((ExitCodeGenerator) command).getExitCode();
		} catch (Exception ex) {
			throw new AssertionError(ex);
		}
	}

	private AccountId administrator() {
		return administrator(newPhone());
	}

	/** Signs up an administrator, enters the code, and makes their browser the current one. */
	private AccountId administrator(PhoneNumber number) {
		forgetCodes();
		browser = new TestBrowser(client);
		signUp(number);
		command("add", number, "Runs the website");
		assertThat(enterCode(number).status()).isEqualTo(204);
		return accountId();
	}

	/** Signs up somebody who asks for the deletion, and makes their browser the current one. */
	private AccountId leavingPerson() {
		forgetCodes();
		anotherPerson();
		assertThat(requestDeletion().status()).isEqualTo(200);
		return accountId();
	}

	private void forgetCodes() {
		jdbc.sql("DELETE FROM accounts.one_time_code").update();
	}

	private Answer requestDeletion() {
		return browser.post(DELETION, "{\"password\": \"%s\"}".formatted(PASSWORD));
	}

	/** As it is for a moment after somebody asked for it. */
	private void prepareDownload(AccountId account, Instant asked) {
		OffsetDateTime time = asked.atOffset(ZoneOffset.UTC);
		jdbc.sql("""
				INSERT INTO accounts.data_export (account_id, id, requested_at, created_at, updated_at)
				VALUES (?, ?, ?, ?, ?)""")
			.params(account.value(), UUID.randomUUID(), time, time, time).update();
	}

	private Answer showHolder(AccountId account, String reason) {
		return browser.post(DATA_REQUESTS + "/" + account.value() + "/holder", "{\"reason\": \"%s\"}".formatted(reason));
	}

	private Answer enter(String code) {
		return browser.post(SECOND_FACTOR, "{\"code\": \"%s\"}".formatted(code));
	}

	/** Enters what the app of this administrator shows now. */
	private Answer enterCode(PhoneNumber number) {
		return enter(appCode(new AccountId(jdbc.sql("SELECT id FROM accounts.account WHERE phone_hash = ?")
			.param(hashes.of("phone", number.value())).query(UUID.class).single())));
	}

	/** An authenticator app, as RFC 6238 describes it. It shares no code with {@link SecondFactor} on purpose. */
	private String appCode(AccountId account) {
		try {
			Mac mac = Mac.getInstance("HmacSHA1");
			mac.init(new SecretKeySpec(savedFactor(account).key(), "RAW"));
			byte[] hash = mac.doFinal(HexFormat.of().parseHex("%016x".formatted(clock.instant().getEpochSecond() / 30)));
			int start = 2 * (hash[19] & 15);
			String digits = String.valueOf(Long.parseLong(HexFormat.of().formatHex(hash).substring(start, start + 8), 16)
					% 0x80000000L % 1_000_000);
			return "0".repeat(6 - digits.length()) + digits;
		} catch (GeneralSecurityException ex) {
			throw new AssertionError(ex);
		}
	}

	private SecondFactor savedFactor(AccountId account) {
		return SecondFactor.create(encryptor.decrypt(jdbc.sql("SELECT key FROM accounts.second_factor WHERE account_id = ?")
			.param(account.value()).query(byte[].class).single()));
	}

	private String exportedAccount() {
		browser.post("/api/v1/me/data-export", "");
		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(
				browser.get("/api/v1/me/data-export").json().get("state").asString()).isEqualTo("READY"));
		try (ZipInputStream zip = new ZipInputStream(
				new ByteArrayInputStream(browser.download("/api/v1/me/data-export/file")))) {
			assertThat(zip.getNextEntry().getName()).isIn("account.json", "notifications.json");
			String content = new String(zip.readAllBytes());
			if (!content.contains("adultConfirmedAt")) {
				zip.getNextEntry();
				content = new String(zip.readAllBytes());
			}
			return content;
		} catch (IOException ex) {
			throw new AssertionError(ex);
		}
	}

	private static List<String> accounts(JsonNode list) {
		return list.get("items").valueStream().map(item -> item.get("account").asString()).toList();
	}

	private List<String> actionsAbout(AccountId subject) {
		return jdbc.sql("SELECT action FROM accounts.action_log WHERE subject_id = ? ORDER BY id").param(subject.value())
			.query(String.class).list();
	}

	private List<String> actionsBy(AccountId administrator) {
		return jdbc.sql("SELECT action FROM accounts.action_log WHERE administrator_id = ? ORDER BY id")
			.param(administrator.value()).query(String.class).list();
	}

	private Map<String, Object> entryAbout(AccountId subject) {
		return jdbc.sql("SELECT * FROM accounts.action_log WHERE subject_id = ?").param(subject.value()).query().singleRow();
	}

	private Map<String, Object> entry(UUID id) {
		return jdbc.sql("SELECT * FROM accounts.action_log WHERE id = ?").param(id).query().singleRow();
	}
}
