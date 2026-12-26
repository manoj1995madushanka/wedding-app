package com.weddingapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.transaction.support.TransactionTemplate;

/** Events are saved with the change that caused them, and stay saved until a listener succeeds. */
@IntegrationTest
@Import(EventDeliveryTest.Listener.class)
class EventDeliveryTest {

	record SomethingHappened(UUID id, int failures) {
	}

	@TestConfiguration
	static class Listener {

		private final BlockingQueue<UUID> received = new LinkedBlockingQueue<>();

		@ApplicationModuleListener
		void on(SomethingHappened event) {
			received.add(event.id());
			if (received.size() <= event.failures()) {
				throw new IllegalStateException("Listener failed on purpose");
			}
		}

		/** A method, because Spring wraps this class and fields of the wrapper are empty. */
		BlockingQueue<UUID> received() {
			return received;
		}
	}

	@Autowired
	Listener listener;

	@Autowired
	ApplicationEventPublisher events;

	@Autowired
	TransactionTemplate transaction;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	TestClock clock;

	@Autowired
	ScheduledJobs jobs;

	@AfterEach
	void clear() {
		listener.received().clear();
		jdbc.sql("DELETE FROM events.event_publication").update();
	}

	@Test
	void handledEventIsDeletedFromTheDatabase() {
		UUID id = publish(0);

		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
			assertThat(listener.received()).containsExactly(id);
			assertThat(savedEvents(id)).isZero();
		});
	}

	@Test
	void failedEventStaysInTheDatabase() {
		UUID id = publish(1);

		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
			assertThat(listener.received()).containsExactly(id);
			assertThat(savedEvents(id)).isOne();
			assertThat(status()).isEqualTo("FAILED");
		});
	}

	@Test
	void rolledBackChangeSendsNoEvent() {
		transaction.executeWithoutResult(status -> {
			events.publishEvent(new SomethingHappened(UUID.randomUUID(), 0));
			status.setRollbackOnly();
		});

		await().during(Duration.ofMillis(300)).atMost(Duration.ofSeconds(2)).untilAsserted(() -> {
			assertThat(listener.received()).isEmpty();
			assertThat(jdbc.sql("SELECT count(*) FROM events.event_publication").query(Integer.class).single()).isZero();
		});
	}

	@Test
	void failedEventIsTriedAgainWithoutARestart() {
		UUID id = publish(1);
		awaitStatus("FAILED");

		clock.advance(Duration.ofMinutes(1));
		jobs.run("EventRetries.retry");

		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
			assertThat(listener.received()).containsExactly(id, id);
			assertThat(savedEvents(id)).isZero();
		});
	}

	/** Otherwise a listener that can never succeed would fill the log, and annoy whoever it calls. */
	@Test
	void everyFailureDoublesTheWaitUpToAnHour() {
		publish(Integer.MAX_VALUE);
		int calls = 1;
		for (int minutes : new int[]{1, 2, 4, 8, 16, 32, 60, 60}) {
			awaitCalls(calls);

			clock.advance(Duration.ofMinutes(minutes).minusSeconds(1));
			jobs.run("EventRetries.retry");
			assertThat(status()).isEqualTo("FAILED"); // a retry would have changed it before the job ended

			clock.advance(Duration.ofSeconds(1));
			jobs.run("EventRetries.retry");
			calls++;
		}
		awaitCalls(calls);
	}

	/** The status stays when the application or the database stops at a bad moment. Nothing else would try these again. */
	@ParameterizedTest
	@ValueSource(strings = {"PUBLISHED", "PROCESSING", "RESUBMITTED"})
	void eventThatNobodyFinishesIsTriedAgain(String status) {
		UUID id = publish(1);
		awaitStatus("FAILED");
		jdbc.sql("UPDATE events.event_publication SET status = ?").param(status).update();

		clock.advance(Duration.ofMinutes(15));
		jobs.run("StalenessMonitor");
		jobs.run("EventRetries.retry");
		assertThat(listener.received()).containsExactly(id);

		clock.advance(Duration.ofSeconds(1));
		jobs.run("StalenessMonitor");
		jobs.run("EventRetries.retry");
		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
			assertThat(listener.received()).containsExactly(id, id);
			assertThat(savedEvents(id)).isZero();
		});
	}

	private void awaitCalls(int count) {
		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
			assertThat(listener.received()).hasSize(count);
			assertThat(status()).isEqualTo("FAILED");
		});
	}

	private void awaitStatus(String status) {
		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(status()).isEqualTo(status));
	}

	private String status() {
		return jdbc.sql("SELECT status FROM events.event_publication").query(String.class).single();
	}

	private UUID publish(int failures) {
		UUID id = UUID.randomUUID();
		transaction.executeWithoutResult(status -> events.publishEvent(new SomethingHappened(id, failures)));
		return id;
	}

	private int savedEvents(UUID id) {
		return jdbc.sql("SELECT count(*) FROM events.event_publication WHERE serialized_event LIKE ?")
			.param("%" + id + "%")
			.query(Integer.class)
			.single();
	}
}
