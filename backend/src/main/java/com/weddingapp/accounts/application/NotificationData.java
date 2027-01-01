package com.weddingapp.accounts.application;

import com.weddingapp.accounts.PersonalData;
import com.weddingapp.notification.NotificationApi;
import com.weddingapp.shared.AccountId;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Adds the notifications to "Download my data", because {@code notification} may not depend on this module. */
@Component
class NotificationData implements PersonalData {

	private final NotificationApi notifications;

	NotificationData(NotificationApi notifications) {
		this.notifications = notifications;
	}

	@Override
	public String module() {
		return "notifications";
	}

	@Override
	public Optional<Part> find(AccountId account) {
		return Optional.of(new Part(notifications.dataOf(account), List.of()));
	}
}
