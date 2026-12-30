package com.weddingapp.accounts.application;

import com.weddingapp.notification.NotificationApi;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import java.util.Locale;

final class Languages {

	private Languages() {
	}

	/** Checked first, because nothing could be sent to an account in any other language. */
	static void require(Locale language, NotificationApi notifications) {
		if (!notifications.speaks(language)) {
			throw new DomainException(Kind.INVALID, "LANGUAGE_NOT_SUPPORTED");
		}
	}
}
