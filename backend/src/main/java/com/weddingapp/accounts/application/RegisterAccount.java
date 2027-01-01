package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.accounts.domain.CodePurpose;
import com.weddingapp.accounts.domain.Destination;
import com.weddingapp.notification.NotificationApi;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Creates an account for a phone number that was confirmed with a code (ACC-1). */
@Component
public class RegisterAccount {

	private final CheckCode checkCode;
	private final Accounts accounts;
	private final Consents consents;
	private final NotificationApi notifications;
	private final PasswordEncoder passwords;
	private final TransactionTemplate transaction;
	private final Clock clock;

	RegisterAccount(CheckCode checkCode, Accounts accounts, Consents consents, NotificationApi notifications,
			PasswordEncoder passwords, TransactionTemplate transaction, Clock clock) {
		this.checkCode = checkCode;
		this.accounts = accounts;
		this.consents = consents;
		this.notifications = notifications;
		this.passwords = passwords;
		this.transaction = transaction;
		this.clock = clock;
	}

	/**
	 * Only for a person who confirmed to be 18 or older, and who agreed to everything that is needed. The caller checks
	 * that and the length of the password.
	 */
	public Account register(PhoneNumber phone, String digits, String password, String displayName, Locale language,
			List<GivenConsent> given) {
		Languages.require(language, notifications);
		given.forEach(consents::requireNewestText); // before the slow part
		checkCode.check(Destination.of(phone), CodePurpose.SIGN_UP, digits);
		// Slow on purpose, so it is done before the transaction.
		Account account = new Account(AccountId.create(), phone, passwords.encode(password), displayName.strip(), language,
				null, clock.instant(), null, Set.of());
		transaction.executeWithoutResult(status -> {
			checkCode.use(Destination.of(phone), CodePurpose.SIGN_UP, digits);
			if (!accounts.add(account)) {
				throw CheckCode.notValid(); // the number already has an account. The answer must not say that (ACC-5)
			}
			given.forEach(consent -> consents.give(account.id(), consent));
			Recipients.update(account, notifications);
		});
		return account;
	}
}
