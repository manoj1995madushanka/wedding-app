package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.accounts.domain.FailedLogins;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import com.weddingapp.shared.PhoneNumber;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Checks a phone number and password, but not too often (ACC-14). */
@Component
public class LogIn {

	private static final int MOST_PER_PHONE_AND_HOUR = 10;
	private static final int MOST_PER_NETWORK_AND_HOUR = 100;

	private final Accounts accounts;
	private final FailedLogins failures;
	private final PasswordEncoder passwords;
	private final TransactionTemplate transaction;
	private final Clock clock;
	private final String hashOfNoPassword;

	LogIn(Accounts accounts, FailedLogins failures, PasswordEncoder passwords, TransactionTemplate transaction,
			Clock clock) {
		this.accounts = accounts;
		this.failures = failures;
		this.passwords = passwords;
		this.transaction = transaction;
		this.clock = clock;
		this.hashOfNoPassword = passwords.encode("");
	}

	/**
	 * Gives the same answer, after the same time, for a wrong password and for a number without an account (ACC-5).
	 *
	 * @param network where the request came from
	 */
	public Account logIn(PhoneNumber phone, String password, String network) {
		// Counts as failed until the password turns out to be right, so many tries at the same moment do not slip through.
		transaction.executeWithoutResult(status -> {
			refuseTooMany(phone, network);
			failures.add(phone, network);
		});
		Account account = accounts.find(phone).orElse(null);
		boolean right = passwords.matches(password, account == null ? hashOfNoPassword : account.passwordHash());
		if (account == null || !right) {
			throw new DomainException(Kind.INVALID, "LOGIN_NOT_CORRECT");
		}
		transaction.executeWithoutResult(status -> failures.clear(phone));
		return account;
	}

	private void refuseTooMany(PhoneNumber phone, String network) {
		Instant hourAgo = clock.instant().minus(Duration.ofHours(1));
		if (failures.countFor(phone, hourAgo) >= MOST_PER_PHONE_AND_HOUR
				|| failures.countFrom(network, hourAgo) >= MOST_PER_NETWORK_AND_HOUR) {
			throw new DomainException(Kind.TOO_MANY, "TOO_MANY_LOGINS");
		}
	}
}
