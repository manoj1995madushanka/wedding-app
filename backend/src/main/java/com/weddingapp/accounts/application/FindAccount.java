package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import org.springframework.stereotype.Component;

@Component
public class FindAccount {

	private final Accounts accounts;

	FindAccount(Accounts accounts) {
		this.accounts = accounts;
	}

	public Account find(AccountId id) {
		return accounts.find(id).orElseThrow(FindAccount::notFound);
	}

	static DomainException notFound() {
		return new DomainException(Kind.NOT_FOUND, "NOT_FOUND");
	}
}
