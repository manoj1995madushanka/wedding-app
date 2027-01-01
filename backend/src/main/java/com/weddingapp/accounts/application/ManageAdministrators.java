package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.accounts.domain.ActionLog;
import com.weddingapp.accounts.domain.Devices;
import com.weddingapp.accounts.domain.LoggedAction;
import com.weddingapp.accounts.domain.LoggedAction.Action;
import com.weddingapp.accounts.domain.Role;
import com.weddingapp.accounts.domain.SecondFactor;
import com.weddingapp.accounts.domain.SecondFactors;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import com.weddingapp.shared.PhoneNumber;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.HashSet;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Makes administrators and takes the role away (ACC-16). Only for a command on the server: a controller must never call
 * this, so that nobody who steals a login can make more administrators.
 */
@Component
public class ManageAdministrators {

	private final Accounts accounts;
	private final SecondFactors factors;
	private final Devices devices;
	private final ActionLog log;
	private final Clock clock;
	private final SecureRandom random = new SecureRandom();

	ManageAdministrators(Accounts accounts, SecondFactors factors, Devices devices, ActionLog log, Clock clock) {
		this.accounts = accounts;
		this.factors = factors;
		this.devices = devices;
		this.log = log;
		this.clock = clock;
	}

	/** @return the key for the authenticator app, which cannot be read again */
	@Transactional
	public String add(PhoneNumber phone, String reason) {
		Account account = findAndLock(phone);
		if (account.isAdministrator()) {
			throw new DomainException(Kind.CONFLICT, "ALREADY_ADMINISTRATOR");
		}
		if (account.deletionRequestedAt() != null) {
			throw new DomainException(Kind.CONFLICT, "ACCOUNT_IS_BEING_DELETED");
		}
		Set<Role> roles = new HashSet<>(account.roles());
		roles.add(Role.ADMIN);
		accounts.saveRoles(account.withRoles(roles));
		log(Action.ROLE_GIVEN, account, reason);
		return newKey(account);
	}

	/** For a lost app. @return as {@link #add} */
	@Transactional
	public String replaceSecondFactor(PhoneNumber phone, String reason) {
		Account account = findAdministratorAndLock(phone);
		log(Action.SECOND_FACTOR_REPLACED, account, reason);
		return newKey(account);
	}

	@Transactional
	public void remove(PhoneNumber phone, String reason) {
		Account account = findAdministratorAndLock(phone);
		Set<Role> roles = new HashSet<>(account.roles());
		roles.remove(Role.ADMIN);
		accounts.saveRoles(account.withRoles(roles));
		factors.remove(account.id());
		devices.removeSecondFactors(account.id());
		log(Action.ROLE_TAKEN, account, reason);
	}

	private String newKey(Account account) {
		byte[] key = new byte[SecondFactor.KEY_BYTES];
		random.nextBytes(key);
		SecondFactor factor = SecondFactor.create(key);
		factors.save(account.id(), factor); // first, because somebody who is just entering a code waits for it
		devices.removeSecondFactors(account.id());
		return factor.keyAsText();
	}

	private Account findAndLock(PhoneNumber phone) {
		return accounts.find(phone).flatMap(found -> accounts.findAndLock(found.id())).orElseThrow(FindAccount::notFound);
	}

	private Account findAdministratorAndLock(PhoneNumber phone) {
		Account account = findAndLock(phone);
		if (!account.isAdministrator()) {
			throw new DomainException(Kind.CONFLICT, "NOT_AN_ADMINISTRATOR");
		}
		return account;
	}

	private void log(Action action, Account account, String reason) {
		log.add(new LoggedAction(action, null, account.id(), reason.strip(), clock.instant()));
	}
}
