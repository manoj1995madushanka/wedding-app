package com.weddingapp.notification.application;

import com.weddingapp.notification.NotificationApi;
import com.weddingapp.notification.Template;
import com.weddingapp.notification.domain.EmailSender;
import com.weddingapp.notification.domain.MessageTexts;
import com.weddingapp.notification.domain.NotificationId;
import com.weddingapp.notification.domain.Recipient;
import com.weddingapp.notification.domain.Recipients;
import com.weddingapp.notification.domain.SavedNotifications;
import com.weddingapp.notification.domain.SmsSender;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class Notifications implements NotificationApi {

	private static final Logger log = LoggerFactory.getLogger(Notifications.class);

	private final SavedNotifications notifications;
	private final Recipients recipients;
	private final MessageTexts texts;
	private final SmsSender sms;
	private final EmailSender emails;
	private final ApplicationEventPublisher events;

	Notifications(SavedNotifications notifications, Recipients recipients, MessageTexts texts, SmsSender sms,
			EmailSender emails, ApplicationEventPublisher events) {
		this.notifications = notifications;
		this.recipients = recipients;
		this.texts = texts;
		this.sms = sms;
		this.emails = emails;
		this.events = events;
	}

	@Override
	@Transactional
	public void notify(AccountId account, Template template, Map<String, String> values) {
		NotificationId id = NotificationId.create();
		if (notifications.add(id, account, template, values)) {
			events.publishEvent(new NotificationSaved(id));
		} else {
			log.warn("No {} for account {}, which was erased or never saved", template, account.value());
		}
	}

	@Override
	public boolean speaks(Locale language) {
		return texts.exist(language);
	}

	@Override
	public void sendCode(PhoneNumber phone, String code, Locale language) {
		sms.send(phone, texts.codeSms(code, language));
	}

	@Override
	public void sendEmailCode(String email, String code, Locale language) {
		MessageTexts.Email message = texts.codeEmail(code, language);
		emails.send(email, message.subject(), message.text());
	}

	@Override
	public void sendAlreadyRegistered(PhoneNumber phone, Locale language) {
		sms.send(phone, texts.alreadyRegisteredSms(language));
	}

	@Override
	public void sendNoAccount(PhoneNumber phone, Locale language) {
		sms.send(phone, texts.noAccountSms(language));
	}

	@Override
	public void askCandidate(PhoneNumber phone, String path, Locale language) {
		sms.send(phone, texts.candidateSms(path, language));
	}

	@Override
	public void saveRecipient(AccountId account, PhoneNumber phone, @Nullable String email, Locale language) {
		if (!texts.exist(language)) {
			throw new IllegalArgumentException("No texts in the language " + language.toLanguageTag());
		}
		recipients.save(account, new Recipient(phone, email, language));
	}

	@Override
	public SavedData dataOf(AccountId account) {
		return new SavedData(
				notifications.list(account, null, Integer.MAX_VALUE).stream()
					.map(message -> new SavedMessage(message.template(), message.values(), message.createdAt())).toList(),
				Stream.of(Template.values()).filter(template -> !recipients.wantsEmail(account, template)).toList());
	}

	@Override
	public void forget(AccountId account) {
		recipients.remove(account);
	}
}
