package com.weddingapp.notification.infrastructure;

import com.weddingapp.notification.domain.EmailSender;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;

/** Sends plain text through the mail server from application.yaml. */
class SmtpEmailSender implements EmailSender {

	private final MailSender mail;
	private final String from;

	SmtpEmailSender(MailSender mail, String from) {
		this.mail = mail;
		this.from = from;
	}

	@Override
	public void send(String to, String subject, String text) {
		SimpleMailMessage message = new SimpleMailMessage();
		message.setFrom(from);
		message.setTo(to);
		message.setSubject(subject);
		message.setText(text);
		try {
			mail.send(message);
		} catch (MailException ex) {
			// The cause is left out, because mail servers repeat the address in their answer and errors end up in the log.
			throw new IllegalStateException("Email not sent: " + String.valueOf(ex.getMessage()).replaceAll("\\S+@\\S+", "[hidden]"));
		}
	}
}
