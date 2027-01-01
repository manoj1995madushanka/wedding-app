package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.accounts.events.AccountDeleted;
import com.weddingapp.notification.NotificationApi;
import com.weddingapp.shared.AccountId;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Erases accounts once their owners can no longer undo the deletion (ACC-11). */
@Component
class EraseAccounts {

	private static final Logger log = LoggerFactory.getLogger(EraseAccounts.class);

	private final Accounts accounts;
	private final NotificationApi notifications;
	private final ApplicationEventPublisher events;
	private final TransactionTemplate transaction;
	private final Clock clock;

	EraseAccounts(Accounts accounts, NotificationApi notifications, ApplicationEventPublisher events,
			TransactionTemplate transaction, Clock clock) {
		this.accounts = accounts;
		this.notifications = notifications;
		this.events = events;
		this.transaction = transaction;
		this.clock = clock;
	}

	@Scheduled(cron = "0 30 3 * * *", zone = "Asia/Colombo")
	void run() {
		for (AccountId account : accounts.findDeletionRequestedUntil(lastRequest())) {
			try {
				transaction.executeWithoutResult(status -> erase(account));
			} catch (RuntimeException ex) {
				log.error("Account {} was not erased. The next run tries again", account.value(), ex);
			}
		}
	}

	/** Looks again after locking the account, because its owner may have undone the deletion at this moment. */
	private void erase(AccountId id) {
		Instant requestedAt = accounts.findAndLock(id).map(Account::deletionRequestedAt).orElse(null);
		if (requestedAt == null || requestedAt.isAfter(lastRequest())) {
			return;
		}
		accounts.remove(id);
		notifications.forget(id); // that module may not listen to events of this one
		events.publishEvent(new AccountDeleted(id));
	}

	private Instant lastRequest() {
		return clock.instant().minus(Account.TIME_TO_UNDO_DELETION);
	}
}
