package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.accounts.domain.CodePurpose;
import com.weddingapp.accounts.domain.OneTimeCodes;
import com.weddingapp.notification.NotificationApi;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.time.Clock;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Creates an account for a phone number that was confirmed with a code (ACC-1). */
@Component
public class RegisterAccount {

	private final CheckCode checkCode;
	private final OneTimeCodes codes;
	private final Accounts accounts;
	private final NotificationApi notifications;
	private final PasswordEncoder passwords;
	private final TransactionTemplate transaction;
	private final Clock clock;

	RegisterAccount(CheckCode checkCode, OneTimeCodes codes, Accounts accounts, NotificationApi notifications,
			PasswordEncoder passwords, TransactionTemplate transaction, Clock clock) {
		this.checkCode = checkCode;
		this.codes = codes;
		this.accounts = accounts;
		this.notifications = notifications;
		this.passwords = passwords;
		this.transaction = transaction;
		this.clock = clock;
	}

	/** Only for a person who confirmed to be 18 or older. The caller checks that and the length of the password. */
	public Account register(PhoneNumber phone, String digits, String password, String displayName, Locale language) {
		Languages.require(language, notifications);
		checkCode.check(phone, CodePurpose.SIGN_UP, digits);
		// Slow on purpose, so it is done before the transaction.
		Account account = new Account(AccountId.create(), phone, passwords.encode(password), displayName.strip(), language,
				clock.instant());
		transaction.executeWithoutResult(status -> {
			if (!accounts.add(account)) {
				throw CheckCode.notValid(); // somebody was faster with the same code. The answer must not say that (ACC-5)
			}
			codes.newest(phone, CodePurpose.SIGN_UP).ifPresent(code -> codes.save(code.used(clock.instant())));
			notifications.saveRecipient(account.id(), phone, null, language);
		});
		return account;
	}
}
