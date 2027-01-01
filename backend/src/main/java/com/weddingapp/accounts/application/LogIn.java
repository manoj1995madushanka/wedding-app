package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.accounts.domain.CodePurpose;
import com.weddingapp.accounts.domain.Destination;
import com.weddingapp.accounts.domain.Devices;
import com.weddingapp.accounts.domain.FailedLogins;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import com.weddingapp.shared.PhoneNumber;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Checks a phone number and password, but not too often (ACC-14), and a one-time code on a new device (ACC-6). */
@Component
public class LogIn {

	private static final int MOST_PER_PHONE_AND_HOUR = 10;
	private static final int MOST_PER_NETWORK_AND_HOUR = 100;

	private final Accounts accounts;
	private final FailedLogins failures;
	private final PasswordEncoder passwords;
	private final Devices devices;
	private final SendCode sendCode;
	private final CheckCode checkCode;
	private final TransactionTemplate transaction;
	private final Clock clock;
	private final String hashOfNoPassword;

	LogIn(Accounts accounts, FailedLogins failures, PasswordEncoder passwords, Devices devices, SendCode sendCode,
			CheckCode checkCode, TransactionTemplate transaction, Clock clock) {
		this.accounts = accounts;
		this.failures = failures;
		this.passwords = passwords;
		this.devices = devices;
		this.sendCode = sendCode;
		this.checkCode = checkCode;
		this.transaction = transaction;
		this.clock = clock;
		this.hashOfNoPassword = passwords.encode("");
	}

	/**
	 * Gives the same answer, after the same time, for a wrong password and for a number without an account (ACC-5).
	 *
	 * <p>On a new device the first call sends a code and throws {@code CODE_REQUIRED}. The person then sends everything
	 * again together with the code. Without it, another code is sent.
	 *
	 * @param code from the SMS, or null
	 * @param deviceToken what the browser kept from the last login, or null
	 * @param network where the request came from
	 */
	public Account logIn(PhoneNumber phone, String password, @Nullable String code, @Nullable String deviceToken,
			String network) {
		Account account = findByPassword(phone, password, network).orElseThrow(LogIn::notCorrect);
		if (!isKnown(account, deviceToken)) {
			confirmDevice(account, code, network);
		}
		return account;
	}

	/**
	 * Counts every wrong password, and takes equally long for a number without an account.
	 *
	 * @return empty if the number has no account or the password is wrong
	 */
	Optional<Account> findByPassword(PhoneNumber phone, String password, String network) {
		// Counts as failed until the password turns out to be right, so many tries at the same moment do not slip through.
		transaction.executeWithoutResult(status -> {
			refuseTooMany(phone, network);
			failures.add(phone, network);
		});
		Account account = accounts.find(phone).orElse(null);
		boolean right = passwords.matches(password, account == null ? hashOfNoPassword : account.passwordHash());
		if (account == null || !right) {
			return Optional.empty();
		}
		transaction.executeWithoutResult(status -> failures.clear(phone));
		return Optional.of(account);
	}

	static DomainException notCorrect() {
		return new DomainException(Kind.INVALID, "LOGIN_NOT_CORRECT");
	}

	private boolean isKnown(Account account, @Nullable String deviceToken) {
		return deviceToken != null && devices.find(account.id(), deviceToken)
			.filter(device -> device.isKnown(clock.instant())).isPresent();
	}

	private void confirmDevice(Account account, @Nullable String code, String network) {
		if (code == null) {
			sendCode.send(account.phone(), CodePurpose.NEW_DEVICE, account.language(), network);
			throw new DomainException(Kind.FORBIDDEN, "CODE_REQUIRED");
		}
		Destination phone = Destination.of(account.phone());
		checkCode.check(phone, CodePurpose.NEW_DEVICE, code);
		transaction.executeWithoutResult(status -> checkCode.use(phone, CodePurpose.NEW_DEVICE, code));
	}

	private void refuseTooMany(PhoneNumber phone, String network) {
		Instant hourAgo = clock.instant().minus(Duration.ofHours(1));
		if (failures.countFor(phone, hourAgo) >= MOST_PER_PHONE_AND_HOUR
				|| failures.countFrom(network, hourAgo) >= MOST_PER_NETWORK_AND_HOUR) {
			throw new DomainException(Kind.TOO_MANY, "TOO_MANY_LOGINS");
		}
	}
}
