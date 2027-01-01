package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.accounts.domain.CodePurpose;
import com.weddingapp.accounts.domain.Destination;
import com.weddingapp.accounts.domain.EmailAddress;
import com.weddingapp.notification.NotificationApi;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Adds an email address that was confirmed with a code, or removes it (ACC-15). */
@Component
public class ChangeEmail {

	private final Accounts accounts;
	private final SendCode sendCode;
	private final CheckCode checkCode;
	private final NotificationApi notifications;
	private final TransactionTemplate transaction;

	ChangeEmail(Accounts accounts, SendCode sendCode, CheckCode checkCode, NotificationApi notifications,
			TransactionTemplate transaction) {
		this.accounts = accounts;
		this.sendCode = sendCode;
		this.checkCode = checkCode;
		this.notifications = notifications;
		this.transaction = transaction;
	}

	/**
	 * Says nothing about whether another account has the address. Only somebody who reads its emails learns that, from
	 * {@link #confirm}.
	 *
	 * @param network where the request came from
	 */
	public void sendCode(AccountId id, EmailAddress email, String network) {
		Account account = accounts.find(id).orElseThrow(FindAccount::notFound);
		sendCode.sendByEmail(email, account.language(), network);
	}

	/** Replaces the address from before, if there is one. */
	public Account confirm(AccountId id, EmailAddress email, String digits) {
		Destination destination = Destination.of(email);
		checkCode.check(destination, CodePurpose.EMAIL_ADDRESS, digits);
		return transaction.execute(status -> {
			checkCode.use(destination, CodePurpose.EMAIL_ADDRESS, digits);
			return save(id, email);
		});
	}

	public Account remove(AccountId id) {
		return transaction.execute(status -> save(id, null));
	}

	private Account save(AccountId id, @Nullable EmailAddress email) {
		Account account = accounts.findAndLock(id).orElseThrow(FindAccount::notFound).withEmail(email);
		if (!accounts.saveEmail(account)) {
			throw new DomainException(Kind.CONFLICT, "EMAIL_TAKEN");
		}
		Recipients.update(account, notifications);
		return account;
	}
}
