package com.weddingapp.notification.domain;

import com.weddingapp.notification.Template;
import com.weddingapp.shared.AccountId;
import java.util.Optional;

public interface Recipients {

	/** Adds the account, or replaces what was saved. Emails that were switched off stay off. */
	void save(AccountId account, Recipient recipient);

	Optional<Recipient> find(AccountId account);

	boolean wantsEmail(AccountId account, Template template);

	void switchEmail(AccountId account, Template template, boolean on);

	/** Also removes the account's messages, and refuses new ones. */
	void remove(AccountId account);
}
