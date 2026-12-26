package com.weddingapp.notification.domain;

import com.weddingapp.shared.PhoneNumber;

public interface SmsSender {

	/** Waits for the SMS company. Throws if it does not accept the SMS, without the number or text in the error. */
	void send(PhoneNumber to, String text);
}
