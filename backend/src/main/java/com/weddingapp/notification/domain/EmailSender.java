package com.weddingapp.notification.domain;

public interface EmailSender {

	/** Waits for the mail server. Throws if it does not accept the email, without the address in the error. */
	void send(String to, String subject, String text);
}
