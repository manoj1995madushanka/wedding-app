package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.accounts.domain.CodePurpose;
import com.weddingapp.accounts.domain.Destination;
import com.weddingapp.accounts.domain.Devices;
import com.weddingapp.accounts.domain.FailedLogins;
import com.weddingapp.shared.PhoneNumber;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Gives an account a new password, for somebody who confirmed its phone number with a code. */
@Component
public class ResetPassword {

	private final CheckCode checkCode;
	private final Accounts accounts;
	private final Devices devices;
	private final FailedLogins failures;
	private final PasswordEncoder passwords;
	private final TransactionTemplate transaction;

	ResetPassword(CheckCode checkCode, Accounts accounts, Devices devices, FailedLogins failures,
			PasswordEncoder passwords, TransactionTemplate transaction) {
		this.checkCode = checkCode;
		this.accounts = accounts;
		this.devices = devices;
		this.failures = failures;
		this.passwords = passwords;
		this.transaction = transaction;
	}

	/**
	 * Ends every session and forgets every device, because somebody else may know the old password (ACC-7). Opens a login
	 * that too many wrong passwords had closed. The caller checks the length of the password.
	 */
	public Account reset(PhoneNumber phone, String digits, String newPassword) {
		checkCode.check(Destination.of(phone), CodePurpose.PASSWORD_RESET, digits);
		String hash = passwords.encode(newPassword); // slow on purpose, so it is done before the transaction
		return transaction.execute(status -> {
			checkCode.use(Destination.of(phone), CodePurpose.PASSWORD_RESET, digits);
			// Nobody got a code for a number without an account, so only a lucky guess comes this far (ACC-5).
			Account account = accounts.find(phone).orElseThrow(CheckCode::notValid).withPassword(hash);
			accounts.savePassword(account); // first, because a login that is just starting waits for it
			devices.removeAll(account.id());
			failures.clear(phone);
			return account;
		});
	}
}
