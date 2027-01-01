package com.weddingapp.notification.application;

import com.weddingapp.notification.domain.InboxMessage;
import com.weddingapp.notification.domain.NotificationId;
import com.weddingapp.notification.domain.SavedNotifications;
import com.weddingapp.shared.AccountId;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** The messages that an account sees in the app. */
@Component
public class Inbox {

	private final SavedNotifications notifications;

	Inbox(SavedNotifications notifications) {
		this.notifications = notifications;
	}

	/** @param next the message to start the next page with, or null if there are no more */
	public record Page(List<InboxMessage> messages, @Nullable NotificationId next) {
	}

	/**
	 * Newest first.
	 *
	 * @param from the message to start with, from the page before, or null for the newest
	 */
	public Page read(AccountId account, @Nullable NotificationId from, int limit) {
		// One more than asked for shows whether there is another page.
		List<InboxMessage> found = notifications.list(account, from, limit + 1);
		return found.size() > limit ? new Page(found.subList(0, limit), found.get(limit).id()) : new Page(found, null);
	}
}
