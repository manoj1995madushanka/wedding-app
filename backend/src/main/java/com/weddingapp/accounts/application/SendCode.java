package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.accounts.domain.CodePurpose;
import com.weddingapp.accounts.domain.Destination;
import com.weddingapp.accounts.domain.EmailAddress;
import com.weddingapp.accounts.domain.OneTimeCode;
import com.weddingapp.accounts.domain.OneTimeCodes;
import com.weddingapp.notification.NotificationApi;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import com.weddingapp.shared.KeyedHash;
import com.weddingapp.shared.PhoneNumber;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Sends a one-time code by SMS or email, but not too many (ACC-4). An SMS costs money. */
@Component
public class SendCode {

	private static final int MOST_PER_DESTINATION_AND_HOUR = 3;
	private static final int MOST_PER_DESTINATION_AND_DAY = 10;
	private static final int MOST_PER_NETWORK_AND_HOUR = 20;
	private static final Logger log = LoggerFactory.getLogger(SendCode.class);

	private final OneTimeCodes codes;
	private final Accounts accounts;
	private final NotificationApi notifications;
	private final KeyedHash hashes;
	private final TransactionTemplate transaction;
	private final Clock clock;
	private final SecureRandom random = new SecureRandom();

	SendCode(OneTimeCodes codes, Accounts accounts, NotificationApi notifications, KeyedHash hashes,
			TransactionTemplate transaction, Clock clock) {
		this.codes = codes;
		this.accounts = accounts;
		this.notifications = notifications;
		this.hashes = hashes;
		this.transaction = transaction;
		this.clock = clock;
	}

	/**
	 * Does the same whether or not the number has an account (ACC-5). Only the SMS differs, and only its owner reads it.
	 *
	 * @param language for a number without an account. An account has its own
	 * @param network where the request came from
	 */
	public void send(PhoneNumber phone, CodePurpose purpose, Locale language, String network) {
		Languages.require(language, notifications);
		send(Destination.of(phone), purpose, network, digits -> sendSms(phone, purpose, digits, language), "SMS_NOT_SENT");
	}

	/** @param network where the request came from */
	void sendByEmail(EmailAddress email, Locale language, String network) {
		send(Destination.of(email), CodePurpose.EMAIL_ADDRESS, network,
				digits -> notifications.sendEmailCode(email.value(), digits, language), "EMAIL_NOT_SENT");
	}

	private void send(Destination destination, CodePurpose purpose, String network, Consumer<String> message,
			String failure) {
		String digits = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
		OneTimeCode code = OneTimeCode.create(digits, hashes, clock.instant());
		transaction.executeWithoutResult(status -> {
			refuseTooMany(destination, network);
			codes.add(code, destination, purpose, network);
		});
		try {
			message.accept(digits);
		} catch (RuntimeException ex) {
			log.error("A code was not sent: {}", failure, ex);
			transaction.executeWithoutResult(status -> codes.remove(code));
			throw new DomainException(Kind.UNAVAILABLE, failure);
		}
	}

	/** A code goes to a new number for a sign-up, and to a number with an account for anything else. */
	private void sendSms(PhoneNumber phone, CodePurpose purpose, String digits, Locale language) {
		Account owner = accounts.find(phone).orElse(null);
		Locale spoken = owner == null ? language : owner.language();
		if ((owner == null) == (purpose == CodePurpose.SIGN_UP)) {
			notifications.sendCode(phone, digits, spoken);
		} else if (owner != null) {
			notifications.sendAlreadyRegistered(phone, spoken);
		} else {
			notifications.sendNoAccount(phone, spoken);
		}
	}

	private void refuseTooMany(Destination destination, String network) {
		Instant hourAgo = clock.instant().minus(Duration.ofHours(1));
		Instant dayAgo = clock.instant().minus(Duration.ofDays(1));
		if (codes.countFor(destination, hourAgo) >= MOST_PER_DESTINATION_AND_HOUR
				|| codes.countFor(destination, dayAgo) >= MOST_PER_DESTINATION_AND_DAY
				|| codes.countFrom(network, hourAgo) >= MOST_PER_NETWORK_AND_HOUR) {
			throw new DomainException(Kind.TOO_MANY, "TOO_MANY_CODES");
		}
	}
}
