package com.weddingapp.accounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.weddingapp.IntegrationTest;
import com.weddingapp.TestBrowser;
import com.weddingapp.TestBrowser.Answer;
import com.weddingapp.TestMail;
import com.weddingapp.accounts.events.AccountDeleted;
import com.weddingapp.media.FileId;
import com.weddingapp.media.MediaApi;
import com.weddingapp.media.Samples;
import com.weddingapp.notification.NotificationApi;
import com.weddingapp.notification.Template;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.modulith.events.ApplicationModuleListener;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** docs/specs/01-accounts.md, build step 4. Each name starts with the rule it shows. */
@IntegrationTest
@Import(DataDownloadAndDeletionTest.LaterModule.class)
@ExtendWith(OutputCaptureExtension.class)
class DataDownloadAndDeletionTest extends AccountsTest {

	private static final String EXPORT = "/api/v1/me/data-export";
	private static final String FILE = EXPORT + "/file";
	private static final String DELETION = "/api/v1/me/deletion";

	/** Does what every later module must do: adds its data to the download, and hears that an account was erased. */
	@TestConfiguration
	static class LaterModule implements PersonalData {

		private final Map<AccountId, List<FileId>> photos = new ConcurrentHashMap<>();
		private final Set<AccountId> failing = ConcurrentHashMap.newKeySet();
		private final Set<AccountId> deleted = ConcurrentHashMap.newKeySet();
		private final Map<AccountId, Runnable> meanwhile = new ConcurrentHashMap<>();

		@Override
		public String module() {
			return "later";
		}

		@Override
		public Optional<Part> find(AccountId account) {
			if (failing.contains(account)) {
				throw new IllegalStateException("The later module failed on purpose");
			}
			return Optional.ofNullable(photos.get(account)).map(files -> new Part(Map.of("photos", files), files));
		}

		@ApplicationModuleListener
		void on(AccountDeleted event) {
			deleted.add(event.account());
		}

		@EventListener
		void duringTheErasure(AccountDeleted event) {
			meanwhile.getOrDefault(event.account(), () -> { }).run();
			if (failing.contains(event.account())) {
				throw new IllegalStateException("The erasure failed on purpose");
			}
		}

		/** Methods, because Spring wraps this class and fields of the wrapper are empty. */
		Map<AccountId, List<FileId>> photos() {
			return photos;
		}

		Set<AccountId> failing() {
			return failing;
		}

		Set<AccountId> deleted() {
			return deleted;
		}

		/** What happens at the moment in which this account is erased. */
		Map<AccountId, Runnable> meanwhile() {
			return meanwhile;
		}
	}

	@Autowired
	LaterModule later;

	@Autowired
	MediaApi media;

	@Autowired
	TestMail mail;

	@Autowired
	NotificationApi notifications;

	private final String email = UUID.randomUUID() + "@example.com";

	@AfterEach
	void clear() {
		later.failing().clear();
		later.photos().clear();
		later.meanwhile().clear();
		jdbc.sql("DELETE FROM events.event_publication").update();
	}

	@Test
	void acc10_theZipHoldsWhatEveryModuleSavedAboutThePerson() {
		signUp(phone);
		saveEmail();
		AccountId id = accountId();
		FileId photo = media.save(media.preparePhoto(Samples.read("gps.jpg")));
		later.photos().put(id, List.of(photo, FileId.create())); // the second was deleted a moment ago
		notifications.notify(id, Template.NEW_ACCESS_REQUEST, Map.of("request", "0197f3a2"));
		browser.put("/api/v1/notifications/emails/NEW_ACCESS_REQUEST", "{\"on\": false}");

		Map<String, byte[]> files = exported();

		String photoName = "later/" + photo.value() + ".jpg";
		assertThat(files.keySet()).containsExactlyInAnyOrder("account.json", "notifications.json", "later.json", photoName);
		JsonNode account = JsonMapper.shared().readTree(files.get("account.json"));
		assertThat(account.get("id").asString()).isEqualTo(id.value().toString());
		assertThat(account.get("phone").asString()).isEqualTo(phone.value());
		assertThat(account.get("name").asString()).isEqualTo("නිමාලි Perera");
		assertThat(account.get("language").asString()).isEqualTo("en");
		assertThat(account.get("email").asString()).isEqualTo(email);
		assertThat(Instant.parse(account.get("adultConfirmedAt").asString())).isEqualTo(clock.instant());
		assertThat(account.get("consents").valueStream().map(consent -> consent.get("purpose").asString()))
			.containsExactlyInAnyOrder("TERMS", "DATA_ABROAD");
		assertThat(account.get("loggedInOn")).hasSize(1);
		JsonNode messages = JsonMapper.shared().readTree(files.get("notifications.json"));
		assertThat(messages.at("/messages/0/template").asString()).isEqualTo("NEW_ACCESS_REQUEST");
		assertThat(messages.at("/messages/0/values/request").asString()).isEqualTo("0197f3a2");
		assertThat(messages.get("emailsSwitchedOff").valueStream().map(JsonNode::asString))
			.containsExactly("NEW_ACCESS_REQUEST");
		assertThat(files.get(photoName)).isEqualTo(media.read(photo).orElseThrow().bytes());
	}

	@Test
	void acc10_theZipHoldsNoSecretsAndNothingOfOthers() {
		PhoneNumber other = anotherPerson();
		anotherPerson();

		String account = new String(exported().get("account.json"), StandardCharsets.UTF_8);

		assertThat(account).doesNotContain(other.value(), "{bcrypt}", "assword", "oken",
				browser.cookie("SESSION").getValue(), browser.cookie("DEVICE").getValue());
	}

	@Test
	void acc10_tellsThePersonWhenItIsReady() {
		signUp(phone);
		saveEmail();
		assertThat(state()).isEqualTo("NONE");

		Answer asked = browser.post(EXPORT, "");

		assertThat(asked.status()).isEqualTo(202);
		assertThat(asked.json().get("state").asString()).isEqualTo("PREPARING");
		awaitReady();
		assertThat(newestNotification()).isEqualTo("DATA_EXPORT_READY");
		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(mail.sentTo(email))
			.anySatisfy(sent -> {
				assertThat(sent.subject()).isEqualTo("Your data is ready");
				assertThat(sent.text()).contains("https://wedding.test/settings");
			}));
	}

	@Test
	void acc10_canBeDownloadedForSevenDays() {
		signUp(phone);
		browser.post(EXPORT, "");
		awaitReady();
		Instant end = clock.instant().plus(Duration.ofDays(7));
		assertThat(browser.get(EXPORT).json().get("availableUntil").asString()).isEqualTo(end.toString());

		clock.set(end.minusSeconds(1));
		jobs.run("ExportData.deleteOld");
		assertThat(browser.download(FILE)).isNotEmpty();

		clock.set(end);
		assertThat(browser.get(FILE).status()).isEqualTo(404);
		assertThat(browser.get(FILE).code()).isEqualTo("NOT_FOUND");
		assertThat(state()).isEqualTo("NONE");
		assertThat(exportsOf(accountId())).as("not deleted yet").isOne();
		jobs.run("ExportData.deleteOld");
		assertThat(exportsOf(accountId())).isZero();
	}

	@Test
	void acc10_isTriedAgainAndAskingMeanwhileChangesNothing() {
		signUp(phone);
		AccountId id = accountId();
		later.failing().add(id);
		browser.post(EXPORT, "");
		awaitFailedEvent();

		Answer again = browser.post(EXPORT, "");

		assertThat(again.json().get("state").asString()).isEqualTo("PREPARING");
		assertThat(browser.get(FILE).status()).isEqualTo(404);
		assertThat(jdbc.sql("SELECT count(*) FROM events.event_publication").query(Integer.class).single()).isOne();
		later.failing().clear();
		clock.advance(Duration.ofMinutes(1));
		jobs.run("EventRetries.retry");
		awaitReady();
		assertThat(browser.download(FILE)).isNotEmpty();
	}

	@Test
	void acc10_aNewDownloadReplacesTheOneBefore() {
		signUp(phone);
		exported();
		browser.patch("/api/v1/me", "{\"language\": \"si\"}");

		JsonNode account = JsonMapper.shared().readTree(exported().get("account.json"));

		assertThat(account.get("language").asString()).isEqualTo("si");
		assertThat(exportsOf(accountId())).isOne();
	}

	@Test
	void acc10_onlyTheOwnerCanDownloadIt() {
		signUp(phone);
		exported();

		anotherPerson();

		assertThat(state()).isEqualTo("NONE");
		assertThat(browser.get(FILE).status()).isEqualTo(404);
	}

	@Test
	void acc10_theDatabaseDoesNotShowWhatIsInside() {
		signUp(phone);
		exported();

		byte[] saved = jdbc.sql("SELECT content FROM accounts.data_export WHERE account_id = ?").param(accountId().value())
			.query(byte[].class).single();

		assertThat(new String(saved, StandardCharsets.ISO_8859_1)).doesNotContain("account.json").doesNotStartWith("PK");
	}

	@Test
	void acc11_afterFifteenDaysNoTableHoldsTheAccountIdNameOrPhoneNumber(CapturedOutput log) {
		signUp(phone);
		saveEmail();
		AccountId id = accountId();
		jdbc.sql("UPDATE accounts.account SET display_name = ? WHERE id = ?").param("Unmistakable " + email).param(id.value())
			.update();
		browser.put("/api/v1/notifications/emails/NEW_ACCESS_REQUEST", "{\"on\": false}");
		exported();
		jdbc.sql("""
				INSERT INTO accounts.action_log (id, action, subject_id, reason, created_at, updated_at)
				VALUES (?, 'ACCOUNT_HOLDER_SEEN', ?, 'Call Unmistakable', now(), now())""")
			.param(UUID.randomUUID()).param(id.value()).update();
		login(phone, "wrong password");
		assertThat(requestDeletion(PASSWORD).status()).isEqualTo(200);
		// Otherwise this test would also pass if the search found nothing at all.
		assertThat(tablesWithTraces(id)).contains("accounts.account", "accounts.device", "accounts.consent",
				"accounts.data_export", "accounts.one_time_code", "accounts.action_log", "notification.recipient",
				"notification.notification", "notification.email_switched_off");

		clock.advance(Duration.ofDays(15));
		jobs.run("DeleteOldTries");
		jobs.run("EraseAccounts");

		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(later.deleted()).contains(id));
		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(tablesWithTraces(id)).isEmpty());
		assertThat(log.getAll()).doesNotContain("Unmistakable", phone.value());
	}

	@Test
	void acc11_canBeUndoneForFourteenDays() {
		signUp(phone);
		AccountId id = accountId();
		Instant end = clock.instant().plus(Duration.ofDays(14));
		Answer requested = requestDeletion(PASSWORD);
		assertThat(requested.json().get("deletionAt").asString()).isEqualTo(end.toString());
		assertThat(browser.get("/api/v1/me")).isEqualTo(requested);

		clock.set(end.minusSeconds(1));
		jobs.run("EraseAccounts");
		Answer undone = browser.delete(DELETION);

		assertThat(undone.status()).isEqualTo(200);
		assertThat(undone.json().get("deletionAt").isNull()).isTrue();
		assertThat(browser.get("/api/v1/me")).isEqualTo(undone);
		clock.advance(Duration.ofDays(2));
		jobs.run("EraseAccounts");
		assertThat(accountsWith(phone)).isOne();
		assertThat(later.deleted()).doesNotContain(id);
	}

	@Test
	void acc11_afterFourteenDaysItIsGoneAndTheNumberIsFree() {
		signUp(phone);
		requestDeletion(PASSWORD);

		clock.advance(Duration.ofDays(14));
		jobs.run("EraseAccounts");

		assertThat(browser.get("/api/v1/me").status()).isEqualTo(401);
		assertThat(login(phone, PASSWORD).code()).isEqualTo("LOGIN_NOT_CORRECT");
		signUp(phone);
		assertThat(browser.get("/api/v1/me").json().get("deletionAt").isNull()).isTrue();
	}

	/** Somebody who changes their mind may be logged out by then. */
	@Test
	void acc11_canBeUndoneAfterANewLogin() {
		signUp(phone);
		requestDeletion(PASSWORD);
		browser.post("/api/v1/auth/logout", "");
		clock.advance(Duration.ofDays(3));

		Answer login = login(phone, PASSWORD);

		assertThat(login.json().get("deletionAt").isNull()).isFalse();
		assertThat(browser.delete(DELETION).json().get("deletionAt").isNull()).isTrue();
	}

	@Test
	void acc11_askingAgainDoesNotMoveTheDateAndUndoingTwiceIsHarmless() {
		signUp(phone);
		Answer first = requestDeletion(PASSWORD);
		clock.advance(Duration.ofDays(5));

		assertThat(requestDeletion(PASSWORD)).isEqualTo(first);

		assertThat(browser.delete(DELETION)).isEqualTo(browser.delete(DELETION));
	}

	@Test
	void acc11_needsThePassword() {
		signUp(phone);

		Answer refused = requestDeletion("not my password");

		assertThat(refused.status()).isEqualTo(422);
		assertThat(refused.code()).isEqualTo("PASSWORD_NOT_CORRECT");
		assertThat(browser.post(DELETION, "{}").code()).isEqualTo("VALIDATION_FAILED");
		assertThat(browser.get("/api/v1/me").json().get("deletionAt").isNull()).isTrue();
	}

	/** Otherwise somebody who finds an unlocked phone could try passwords here without an end. */
	@Test
	void acc14_wrongPasswordsCountHereToo() {
		signUp(phone);
		for (int i = 0; i < 10; i++) {
			assertThat(requestDeletion("not my password").code()).isEqualTo("PASSWORD_NOT_CORRECT");
		}

		Answer refused = requestDeletion(PASSWORD);

		assertThat(refused.status()).isEqualTo(429);
		assertThat(refused.code()).isEqualTo("TOO_MANY_LOGINS");
	}

	@Test
	void acc11_warnsTheOwnerByEmail() {
		signUp(phone);
		saveEmail();

		requestDeletion(PASSWORD);

		assertThat(newestNotification()).isEqualTo("ACCOUNT_DELETION_REQUESTED");
		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(mail.sentTo(email))
			.anySatisfy(sent -> {
				assertThat(sent.subject()).isEqualTo("Your account will be deleted");
				assertThat(sent.text()).contains("https://wedding.test/log-in");
			}));
	}

	@Test
	void acc11_othersAreNotTouched() {
		signUp(phone);
		TestBrowser first = browser;
		anotherPerson();
		requestDeletion(PASSWORD);
		assertThat(first.get("/api/v1/me").json().get("deletionAt").isNull()).isTrue();

		clock.advance(Duration.ofDays(15));
		jobs.run("EraseAccounts");

		assertThat(first.get("/api/v1/me").status()).isEqualTo(200);
		assertThat(browser.get("/api/v1/me").status()).isEqualTo(401);
	}

	@Test
	void acc11_oneAccountThatFailsDoesNotStopTheOthersAndIsTriedTheNextNight() {
		signUp(phone);
		requestDeletion(PASSWORD);
		AccountId failing = accountId();
		later.failing().add(failing);
		PhoneNumber other = anotherPerson();
		requestDeletion(PASSWORD);
		clock.advance(Duration.ofDays(15));

		jobs.run("EraseAccounts");
		assertThat(accountsWith(other)).isZero();
		assertThat(accountsWith(phone)).isOne();
		assertThat(tablesWithTraces(failing)).as("nothing is half erased").contains("notification.recipient");

		later.failing().clear();
		jobs.run("EraseAccounts");
		assertThat(accountsWith(phone)).isZero();
	}

	@Test
	void acc11_undoingWhileTheJobRunsStillWorks() {
		signUp(phone);
		requestDeletion(PASSWORD);
		TestBrowser first = browser;
		AccountId firstId = accountId();
		PhoneNumber other = anotherPerson();
		requestDeletion(PASSWORD);
		TestBrowser second = browser;
		clock.advance(Duration.ofDays(15));
		// Whoever is erased first, the other one changes their mind at that moment.
		later.meanwhile().put(firstId, () -> second.delete(DELETION));
		later.meanwhile().put(accountId(), () -> first.delete(DELETION));

		jobs.run("EraseAccounts");

		assertThat(accountsWith(phone) + accountsWith(other)).isOne();
	}

	@Test
	void visitorsCanNeitherDownloadNorDelete() {
		for (Answer refused : List.of(browser.get(EXPORT), browser.post(EXPORT, ""), browser.get(FILE),
				requestDeletion(PASSWORD), browser.delete(DELETION))) {
			assertThat(refused.status()).isEqualTo(401);
		}
	}

	private Answer requestDeletion(String password) {
		return browser.post(DELETION, "{\"password\": \"%s\"}".formatted(password));
	}

	private void saveEmail() {
		browser.post("/api/v1/me/email/code", "{\"email\": \"%s\"}".formatted(email));
		Matcher code = SIX_DIGITS.matcher(mail.sentTo(email).getFirst().text());
		assertThat(code.find()).isTrue();
		assertThat(browser.put("/api/v1/me/email", "{\"email\": \"%s\", \"code\": \"%s\"}".formatted(email, code.group()))
			.status()).isEqualTo(200);
	}

	private String state() {
		return browser.get(EXPORT).json().get("state").asString();
	}

	private void awaitReady() {
		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(state()).isEqualTo("READY"));
	}

	private void awaitFailedEvent() {
		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(
				jdbc.sql("SELECT status FROM events.event_publication").query(String.class).list()).containsExactly("FAILED"));
	}

	private String newestNotification() {
		return browser.get("/api/v1/notifications").json().at("/items/0/template").asString();
	}

	private int exportsOf(AccountId id) {
		return jdbc.sql("SELECT count(*) FROM accounts.data_export WHERE account_id = ?").param(id.value())
			.query(Integer.class).single();
	}

	/** Asks for a download and waits for it. @return the content of each file in the ZIP */
	private Map<String, byte[]> exported() {
		browser.post(EXPORT, "");
		awaitReady();
		Map<String, byte[]> files = new TreeMap<>();
		try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(browser.download(FILE)))) {
			for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
				files.put(entry.getName(), zip.readAllBytes());
			}
		} catch (IOException ex) {
			throw new AssertionError(ex);
		}
		return files;
	}

	/** Every table of every module except {@code membership} that mentions this person. New tables are searched too. */
	private List<String> tablesWithTraces(AccountId id) {
		List<String> traces = Stream.concat(Stream.of(id.value().toString(), phone.value(), "Unmistakable", email),
				Stream.of(hashes.of("phone", phone.value()), hashes.of("destination", phone.value()),
					hashes.of("email", email), hashes.of("destination", email)).map(HexFormat.of()::formatHex)).toList();
		return jdbc.sql("""
				SELECT table_schema || '.' || table_name FROM information_schema.tables
				WHERE table_type = 'BASE TABLE' AND table_schema NOT IN ('pg_catalog', 'information_schema', 'membership')""")
			.query(String.class).list().stream()
			.filter(table -> traces.stream().anyMatch(trace ->
					jdbc.sql("SELECT EXISTS (SELECT FROM " + table + " AS saved WHERE saved::text LIKE ?)")
						.param("%" + trace + "%").query(Boolean.class).single()))
			.toList();
	}
}
