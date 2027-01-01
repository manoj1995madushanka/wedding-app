package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.notification.NotificationApi;

final class Recipients {

	private Recipients() {
	}

	/** Call this in the transaction that created or changed the account, so that messages always go to the right place. */
	static void update(Account account, NotificationApi notifications) {
		notifications.saveRecipient(account.id(), account.phone(), account.email() == null ? null : account.email().value(),
				account.language());
	}
}
