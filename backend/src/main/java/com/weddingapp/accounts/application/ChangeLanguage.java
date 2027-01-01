package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.notification.NotificationApi;
import com.weddingapp.shared.AccountId;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Chooses the language of SMS and emails. */
@Component
public class ChangeLanguage {

	private final Accounts accounts;
	private final NotificationApi notifications;

	ChangeLanguage(Accounts accounts, NotificationApi notifications) {
		this.accounts = accounts;
		this.notifications = notifications;
	}

	@Transactional
	public Account change(AccountId id, Locale language) {
		Languages.require(language, notifications);
		Account account = accounts.findAndLock(id).orElseThrow(FindAccount::notFound).withLanguage(language);
		accounts.saveLanguage(account);
		Recipients.update(account, notifications);
		return account;
	}
}
