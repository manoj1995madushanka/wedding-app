package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.FailedLogins;
import com.weddingapp.accounts.domain.OneTimeCodes;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Deletes codes and failed logins that no limit counts any more. They say who tried what, so they must not pile up. */
@Component
class DeleteOldTries {

	private static final Duration LONGEST_LIMIT = Duration.ofDays(1);

	private final OneTimeCodes codes;
	private final FailedLogins failures;
	private final Clock clock;

	DeleteOldTries(OneTimeCodes codes, FailedLogins failures, Clock clock) {
		this.codes = codes;
		this.failures = failures;
		this.clock = clock;
	}

	@Scheduled(cron = "0 30 * * * *")
	@Transactional
	void run() {
		Instant limit = clock.instant().minus(LONGEST_LIMIT);
		codes.removeOlderThan(limit);
		failures.removeOlderThan(limit);
	}
}
