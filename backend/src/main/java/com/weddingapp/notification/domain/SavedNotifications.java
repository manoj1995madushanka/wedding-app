package com.weddingapp.notification.domain;

import com.weddingapp.notification.Template;
import com.weddingapp.shared.AccountId;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface SavedNotifications {

	/** @return false if the account was never saved as a recipient, or was erased */
	boolean add(NotificationId id, AccountId account, Template template, Map<String, String> values);

	Optional<Notification> find(NotificationId id);

	/**
	 * The account's messages, newest first.
	 *
	 * @param from the message to start with, or null for the newest. Nothing is found if it belongs to somebody else
	 */
	List<InboxMessage> list(AccountId account, @Nullable NotificationId from, int limit);

	void markEmailed(NotificationId id);

	/**
	 * Reserves the account's one SMS of the day for this message, before it is sent. Safe when several messages try at the
	 * same moment. A message whose SMS failed may reserve again.
	 *
	 * @return false if this message was already sent by SMS, or the day belongs to another one with the same template
	 */
	boolean claimSms(NotificationId id, LocalDate day);

	void markSmsSent(NotificationId id);
}
