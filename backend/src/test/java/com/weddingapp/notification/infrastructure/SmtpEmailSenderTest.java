package com.weddingapp.notification.infrastructure;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import jakarta.mail.SendFailedException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import java.util.Map;
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;

/** NotificationApiTest sends real emails. This is about the one thing that its mail server cannot do. */
class SmtpEmailSenderTest {

	/** The answer is in the words of Postfix, a common mail server. Errors end up in the log. */
	@Test
	void errorSaysWhyButNotWhoWhenTheServerRepeatsTheAddress() throws AddressException {
		MailSender server = mock();
		SMTPAddressFailedException answer = new SMTPAddressFailedException(new InternetAddress("nimali@example.com"), "RCPT TO",
				550, "550 5.1.1 <nimali@example.com>: Recipient address rejected: User unknown");
		doThrow(new MailSendException(Map.of(new SimpleMailMessage(), new SendFailedException("Invalid Addresses", answer))))
			.when(server).send(any(SimpleMailMessage.class));

		assertThatIllegalStateException()
			.isThrownBy(() -> new SmtpEmailSender(server, "no-reply@wedding.test").send("nimali@example.com", "Hello", "Text"))
			.withMessageContaining("User unknown")
			.withMessageNotContaining("nimali")
			.withNoCause();
	}
}
