package com.weddingapp.notification.domain;

import com.weddingapp.notification.Template;
import com.weddingapp.shared.AccountId;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

public interface SavedNotifications {

	/** @return false if the account was never saved as a recipient, or was erased */
	boolean add(NotificationId id, AccountId account, Template template, Map<String, String> values);

	Optional<Notification> find(NotificationId id);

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
