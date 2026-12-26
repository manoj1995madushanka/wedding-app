package com.weddingapp.notification.application;

import com.weddingapp.notification.Template.Channel;
import com.weddingapp.notification.domain.EmailSender;
import com.weddingapp.notification.domain.MessageTexts;
import com.weddingapp.notification.domain.Notification;
import com.weddingapp.notification.domain.Recipient;
import com.weddingapp.notification.domain.Recipients;
import com.weddingapp.notification.domain.SavedNotifications;
import com.weddingapp.notification.domain.SmsSender;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends a saved message by email and SMS. These are two listeners, so that a failed email does not send the SMS again.
 * If the application stops between sending and remembering that, the person gets the same message twice. The other order
 * would lose it.
 *
 * <p>They are not an {@code @ApplicationModuleListener}, because that keeps a transaction open, and with it one of the
 * few database connections, while an outside service takes its time.
 */
@Component
class SendOutsideTheApp {

	private static final ZoneId COLOMBO = ZoneId.of("Asia/Colombo");
	private static final Logger log = LoggerFactory.getLogger(SendOutsideTheApp.class);

	private final SavedNotifications notifications;
	private final Recipients recipients;
	private final MessageTexts texts;
	private final EmailSender emails;
	private final SmsSender sms;
	private final Clock clock;

	SendOutsideTheApp(SavedNotifications notifications, Recipients recipients, MessageTexts texts, EmailSender emails,
			SmsSender sms, Clock clock) {
		this.notifications = notifications;
		this.recipients = recipients;
		this.texts = texts;
		this.emails = emails;
		this.sms = sms;
		this.clock = clock;
	}

	@Async
	@TransactionalEventListener
	void sendEmail(NotificationSaved event) {
		Notification notification = find(event, Channel.EMAIL).orElse(null);
		if (notification == null || notification.emailed()
				|| !recipients.wantsEmail(notification.account(), notification.template())) {
			return;
		}
		Recipient recipient = recipients.find(notification.account()).orElse(null);
		if (recipient == null || recipient.email() == null) {
			return;
		}
		MessageTexts.Email email = texts.email(notification.template(), recipient.language());
		emails.send(recipient.email(), email.subject(), email.text());
		notifications.markEmailed(notification.id());
	}

	@Async
	@TransactionalEventListener
	void sendSms(NotificationSaved event) {
		Notification notification = find(event, Channel.SMS).orElse(null);
		if (notification == null) {
			return;
		}
		Recipient recipient = recipients.find(notification.account()).orElse(null);
		// Reserved before sending, so that two messages at the same moment cannot both send one.
		if (recipient == null || !notifications.claimSms(notification.id(), LocalDate.ofInstant(clock.instant(), COLOMBO))) {
			return;
		}
		sms.send(recipient.phone(), texts.sms(notification.template(), recipient.language()));
		notifications.markSmsSent(notification.id());
	}

	/** Empty also when the account was erased meanwhile. */
	private Optional<Notification> find(NotificationSaved event, Channel channel) {
		Optional<Notification> found = notifications.find(event.id())
			.filter(notification -> notification.template().uses(channel));
		if (found.isPresent() && found.get().isTooOldToSend(clock.instant())) {
			log.warn("Gave up sending notification {} by {}", event.id().value(), channel);
			return Optional.empty();
		}
		return found;
	}
}
