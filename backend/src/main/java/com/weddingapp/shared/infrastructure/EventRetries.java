package com.weddingapp.shared.infrastructure;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.springframework.context.annotation.Configuration;
import org.springframework.modulith.events.EventPublication;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Tries failed events again, for as long as they fail. After each failure it waits twice as long, up to an hour.
 *
 * <p>An event that nobody finished, because the application or the database stopped at a bad moment, counts as failed
 * after the time in application.yaml. A listener that is still running then runs a second time beside the first.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class EventRetries {

	private static final long LONGEST_WAIT_IN_MINUTES = 60;

	private final FailedEventPublications failedEvents;
	private final Clock clock;

	EventRetries(FailedEventPublications failedEvents, Clock clock) {
		this.failedEvents = failedEvents;
		this.clock = clock;
	}

	/** Reads all of them, because old events that have to wait would otherwise fill the batch and block newer ones. */
	@Scheduled(fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
	void retry() {
		failedEvents.resubmit(ResubmissionOptions.defaults().withBatchSize(Integer.MAX_VALUE).withFilter(this::isDue));
	}

	private boolean isDue(EventPublication event) {
		int doublings = Math.min(event.getCompletionAttempts() - 1, 6);
		Duration wait = Duration.ofMinutes(Math.min(1L << doublings, LONGEST_WAIT_IN_MINUTES));
		return !event.getLastPublicationDate().plus(wait).isAfter(clock.instant());
	}
}
