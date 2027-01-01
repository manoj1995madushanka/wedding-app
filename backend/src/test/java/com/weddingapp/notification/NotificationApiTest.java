package com.weddingapp.notification;

import static com.weddingapp.notification.Template.NEW_ACCESS_REQUEST;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.awaitility.Awaitility.await;

import com.weddingapp.IntegrationTest;
import com.weddingapp.ScheduledJobs;
import com.weddingapp.TestClock;
import com.weddingapp.TestMail;
import com.weddingapp.TestMail.Email;
import com.weddingapp.TestSms;
import com.weddingapp.notification.application.EmailSwitches;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/** 00-foundation.md, section 8, through the calls that other modules make. */
@IntegrationTest
class NotificationApiTest {

	private static final Locale SINHALA = Locale.of("si");
	private static final Instant TEN_IN_THE_MORNING_IN_COLOMBO = Instant.parse("2027-01-15T04:30:00Z");
	private static final Map<String, String> NO_VALUES = Map.of();

	@Autowired
	NotificationApi notifications;

	@Autowired
	EmailSwitches emails;

	@Autowired
	TestMail mail;

	@Autowired
	TestSms sms;

	@Autowired
	TestClock clock;

	@Autowired
	ScheduledJobs jobs;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	TransactionTemplate transaction;

	private final AccountId account = AccountId.create();
	private final PhoneNumber phone = newPhone();
	private final String email = account.value() + "@example.com";

	@BeforeEach
	void setUp() {
		clock.set(TEN_IN_THE_MORNING_IN_COLOMBO);
		notifications.saveRecipient(account, phone, email, Locale.ENGLISH);
	}

	@AfterEach
	void cleanUp() {
		mail.accept();
		sms.failNext(0);
		jdbc.sql("DELETE FROM events.event_publication").update();
	}

	@Test
	void sendsAnEmailAndAnSmsWithALink() {
		notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);

		awaitAllSent();
		assertThat(mail.sentTo(email)).singleElement().satisfies(sent -> {
			assertThat(sent.from()).isEqualTo("no-reply@wedding.test");
			assertThat(sent.subject()).isEqualTo("You have a new request");
			assertThat(sent.text()).contains("https://wedding.test/requests");
		});
		assertThat(sms.sentTo(phone))
			.containsExactly("You have a new request on Wedding App: https://wedding.test/requests");
	}

	@Test
	void writesInTheLanguageOfTheAccount() {
		notifications.saveRecipient(account, phone, email, SINHALA);

		notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);

		awaitAllSent();
		assertThat(mail.sentTo(email)).extracting(Email::subject).containsExactly("ඔබට නව ඉල්ලීමක් ඇත");
		assertThat(sms.sentTo(phone)).containsExactly("ඔබට නව ඉල්ලීමක් ඇත: https://wedding.test/requests");
	}

	@Test
	void languageWithoutTextsIsRefusedAtOnce() {
		assertThatIllegalArgumentException()
			.isThrownBy(() -> notifications.saveRecipient(account, phone, email, Locale.of("fr")));
	}

	@Test
	void appGetsTheValuesButEmailAndSmsNeverDo() {
		Map<String, String> values = Map.of("name", "Nimali Perera", "religion", "BUDDHIST", "photo", "/api/v1/files/7");

		notifications.notify(account, NEW_ACCESS_REQUEST, values);

		awaitAllSent();
		assertThat(jdbc.sql("SELECT template_values ->> 'name' FROM notification.notification WHERE account_id = ?")
			.param(account.value()).query(String.class).list()).containsExactly("Nimali Perera");
		assertThat(mail.sentTo(email).toString() + sms.sentTo(phone))
			.contains("You have a new request")
			.doesNotContainIgnoringCase("Nimali", "Perera", "Buddhist", "files/7");
	}

	@Test
	void sendsNothingWhenTheCallersChangeFails() {
		transaction.executeWithoutResult(status -> {
			notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);
			status.setRollbackOnly();
		});

		await().during(Duration.ofMillis(300)).atMost(Duration.ofSeconds(2)).untilAsserted(() -> {
			assertThat(savedFor(account)).isZero();
			assertThat(mail.sentTo(email)).isEmpty();
			assertThat(sms.sentTo(phone)).isEmpty();
		});
	}

	@Test
	void accountWithoutAnEmailAddressStillGetsTheRest() {
		notifications.saveRecipient(account, phone, null, Locale.ENGLISH);

		notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);

		awaitAllSent();
		assertThat(savedFor(account)).isOne();
		assertThat(mail.sentTo(email)).isEmpty();
		assertThat(sms.sentTo(phone)).hasSize(1);
	}

	@Test
	void emailCanBeSwitchedOffAndOnAgain() {
		emails.turn(account, NEW_ACCESS_REQUEST, false);
		emails.turn(account, NEW_ACCESS_REQUEST, false);
		notifications.saveRecipient(account, phone, email, Locale.ENGLISH); // changes nothing about the switch
		notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);
		awaitAllSent();
		assertThat(mail.sentTo(email)).isEmpty();
		assertThat(savedFor(account)).isOne();
		assertThat(sms.sentTo(phone)).hasSize(1);

		emails.turn(account, NEW_ACCESS_REQUEST, true);
		notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);
		awaitAllSent();
		assertThat(mail.sentTo(email)).hasSize(1);
	}

	@Test
	void sendsAtMostOneSmsADayInColomboTime() {
		notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);
		awaitAllSent();

		clock.set(Instant.parse("2027-01-15T18:29:59Z")); // one second before midnight
		notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);
		awaitAllSent();
		assertThat(sms.sentTo(phone)).hasSize(1);
		assertThat(mail.sentTo(email)).hasSize(2);

		clock.advance(Duration.ofSeconds(1));
		notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);
		awaitAllSent();
		assertThat(sms.sentTo(phone)).hasSize(2);
	}

	@Test
	void sendsOneSmsWhenManyRequestsArriveTogether() {
		transaction.executeWithoutResult(status -> {
			for (int i = 0; i < 8; i++) {
				notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);
			}
		});

		awaitAllSent();
		assertThat(sms.sentTo(phone)).hasSize(1);
		assertThat(mail.sentTo(email)).hasSize(8);
	}

	@Test
	void smsThatFailedIsTriedAgainAndDoesNotUseUpTheDay() {
		sms.failNext(1);
		notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);
		awaitFailed(1);

		clock.advance(Duration.ofMinutes(1));
		jobs.run("EventRetries.retry");

		awaitAllSent();
		assertThat(sms.sentTo(phone)).hasSize(1);
		assertThat(mail.sentTo(email)).hasSize(1);
	}

	@Test
	void emailThatFailedIsTriedAgainWithoutASecondSms() {
		mail.refuse();
		notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);
		awaitFailed(1);
		mail.accept();

		clock.advance(Duration.ofMinutes(1));
		jobs.run("EventRetries.retry");

		awaitAllSent();
		assertThat(mail.sentTo(email)).hasSize(1);
		assertThat(sms.sentTo(phone)).hasSize(1);
	}

	/** An event can arrive twice, for example when the application stops right after sending. */
	@Test
	void sameEventTwiceSendsOneEmailAndOneSms() {
		mail.refuse();
		sms.failNext(1);
		notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);
		awaitFailed(2);
		mail.accept();
		jdbc.sql("""
				INSERT INTO events.event_publication
				SELECT gen_random_uuid(), listener_id, event_type, serialized_event, publication_date, completion_date, status,
				  completion_attempts, last_resubmission_date + INTERVAL '1 minute'
				FROM events.event_publication""").update();

		clock.advance(Duration.ofMinutes(1));
		jobs.run("EventRetries.retry");
		awaitFailed(2);
		clock.advance(Duration.ofMinutes(1));
		jobs.run("EventRetries.retry");

		awaitAllSent();
		assertThat(mail.sentTo(email)).hasSize(1);
		assertThat(sms.sentTo(phone)).hasSize(1);
	}

	@Test
	void givesUpAfterThreeDays() {
		mail.refuse();
		sms.failNext(1);
		notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);
		awaitFailed(2);
		mail.accept();

		clock.advance(Duration.ofDays(3));
		jobs.run("EventRetries.retry");

		awaitAllSent();
		assertThat(mail.sentTo(email)).isEmpty();
		assertThat(sms.sentTo(phone)).isEmpty();
		assertThat(savedFor(account)).isOne();
	}

	@Test
	void contactDetailsAreEncryptedInTheDatabase() {
		notifications.saveRecipient(AccountId.create(), phone, email, Locale.ENGLISH);

		List<byte[]> phones = saved("phone");
		List<byte[]> emails = saved("email");

		assertThat(phones).isNotEmpty().allSatisfy(bytes -> assertThat(text(bytes)).doesNotContain("771", phone.value()));
		assertThat(emails).isNotEmpty().allSatisfy(bytes -> assertThat(text(bytes)).doesNotContain("example"));
		// The same number looks different each time, so nobody can see which accounts share one.
		assertThat(phones.stream().map(NotificationApiTest::text)).doesNotHaveDuplicates();
	}

	@Test
	void forgottenAccountLeavesNothingBehindAndGetsNothingMore() {
		emails.turn(account, NEW_ACCESS_REQUEST, false);
		sms.failNext(1);
		notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);
		awaitFailed(1);

		notifications.forget(account);
		clock.advance(Duration.ofMinutes(1));
		jobs.run("EventRetries.retry");

		awaitAllSent();
		assertThat(sms.sentTo(phone)).isEmpty();
		assertThat(jdbc.sql("""
				SELECT (SELECT count(*) FROM notification.notification WHERE account_id = :id)
				  + (SELECT count(*) FROM notification.recipient WHERE account_id = :id)
				  + (SELECT count(*) FROM notification.email_switched_off WHERE account_id = :id)""")
			.param("id", account.value()).query(Integer.class).single()).isZero();
	}

	/** Another module may try a failed event again after the account was erased. */
	@Test
	void nothingIsSavedForAnErasedAccount() {
		notifications.forget(account);

		notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);

		awaitAllSent();
		assertThat(savedFor(account)).isZero();
		assertThat(sms.sentTo(phone)).isEmpty();
	}

	/** The day is reserved before sending, so that two messages cannot both send one. A stop in between must not lose it. */
	@Test
	void smsIsStillSentWhenTheApplicationStoppedJustBefore() {
		sms.failNext(1);
		notifications.notify(account, NEW_ACCESS_REQUEST, NO_VALUES);
		awaitFailed(1);
		jdbc.sql("UPDATE notification.notification SET sms_on = '2027-01-15' WHERE account_id = ?")
			.param(account.value()).update();

		clock.advance(Duration.ofMinutes(1));
		jobs.run("EventRetries.retry");

		awaitAllSent();
		assertThat(sms.sentTo(phone)).hasSize(1);
	}

	@Test
	void sendsACodeToAPersonWithoutAnAccount() {
		PhoneNumber stranger = newPhone();

		notifications.sendCode(stranger, "123456", Locale.ENGLISH);
		notifications.sendCode(stranger, "654321", SINHALA);

		assertThat(sms.sentTo(stranger)).containsExactly(
				"Your Wedding App code is 123456. Never give it to anybody.",
				"ඔබේ විවාහ යෙදුම කේතය 654321. එය කිසිවකුට නොදෙන්න.");
	}

	@Test
	void sendsACodeToAnEmailAddressThatIsNotSavedYet() {
		String unknown = AccountId.create().value() + "@example.com";

		notifications.sendEmailCode(unknown, "123456", Locale.ENGLISH);

		assertThat(mail.sentTo(unknown)).singleElement().satisfies(sent -> {
			assertThat(sent.subject()).isEqualTo("Confirm your email address");
			assertThat(sent.text()).contains("Your Wedding App code is 123456.");
		});
	}

	@Test
	void asksACandidateWithALink() {
		PhoneNumber candidate = newPhone();

		notifications.askCandidate(candidate, "/candidate-confirmations/abc", Locale.ENGLISH);

		assertThat(sms.sentTo(candidate)).containsExactly("Somebody made a profile for you on Wedding App. "
				+ "Agree or refuse: https://wedding.test/candidate-confirmations/abc");
	}

	@Test
	void callerIsToldWhenACodeCannotBeSent() {
		sms.failNext(1);

		assertThatIllegalStateException().isThrownBy(() -> notifications.sendCode(phone, "123456", Locale.ENGLISH));
	}

	private static PhoneNumber newPhone() {
		return new PhoneNumber("+94771" + ThreadLocalRandom.current().nextInt(100_000, 1_000_000));
	}

	private int savedFor(AccountId account) {
		return jdbc.sql("SELECT count(*) FROM notification.notification WHERE account_id = ?")
			.param(account.value()).query(Integer.class).single();
	}

	private List<byte[]> saved(String column) {
		return jdbc.sql("SELECT " + column + " FROM notification.recipient WHERE " + column + " IS NOT NULL")
			.query((row, number) -> row.getBytes(1)).list();
	}

	private static String text(byte[] bytes) {
		return new String(bytes, StandardCharsets.ISO_8859_1);
	}

	/** No event is left, so every email and SMS was sent or skipped. */
	private void awaitAllSent() {
		await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(eventsWithStatus("%")).isZero());
	}

	private void awaitFailed(int count) {
		await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
			assertThat(eventsWithStatus("FAILED")).isEqualTo(count);
			assertThat(eventsWithStatus("%")).isEqualTo(count);
		});
	}

	private int eventsWithStatus(String status) {
		return jdbc.sql("SELECT count(*) FROM events.event_publication WHERE status LIKE ?")
			.param(status).query(Integer.class).single();
	}
}
