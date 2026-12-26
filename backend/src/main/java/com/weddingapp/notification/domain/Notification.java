package com.weddingapp.notification.domain;

import com.weddingapp.notification.Template;
import com.weddingapp.shared.AccountId;
import java.time.Duration;
import java.time.Instant;

/**
 * What the senders of email and SMS know about a saved message. The values are missing on purpose. They are only for the
 * app, so nothing in them can reach an email or SMS.
 */
public record Notification(NotificationId id, AccountId account, Template template, Instant createdAt,
		boolean emailed) {

	private static final Duration WORTH_SENDING = Duration.ofDays(3);

	/** An address can stop working for good, and old news by SMS only confuses. The app still shows the message. */
	public boolean isTooOldToSend(Instant now) {
		return !now.isBefore(createdAt.plus(WORTH_SENDING));
	}
}
