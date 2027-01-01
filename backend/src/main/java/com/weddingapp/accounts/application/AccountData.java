package com.weddingapp.accounts.application;

import com.weddingapp.accounts.PersonalData;
import com.weddingapp.accounts.domain.ActionLog;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.accounts.domain.ConsentRecord;
import com.weddingapp.accounts.domain.ConsentRecords;
import com.weddingapp.accounts.domain.EmailAddress;
import com.weddingapp.accounts.domain.Devices;
import com.weddingapp.accounts.domain.LoggedAction;
import com.weddingapp.accounts.domain.Role;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** What this module adds to "Download my data". The password hash and the login tokens are secrets, so they stay out. */
@Component
class AccountData implements PersonalData {

	private final Accounts accounts;
	private final ConsentRecords consents;
	private final Devices devices;
	private final ActionLog log;
	private final Clock clock;

	AccountData(Accounts accounts, ConsentRecords consents, Devices devices, ActionLog log, Clock clock) {
		this.accounts = accounts;
		this.consents = consents;
		this.devices = devices;
		this.log = log;
		this.clock = clock;
	}

	record Data(AccountId id, PhoneNumber phone, String name, Locale language, @Nullable EmailAddress email,
			Instant adultConfirmedAt, List<ConsentRecord> consents, List<Login> loggedInOn, Set<Role> roles,
			List<AdministratorAction> administratorActions) {
	}

	record Login(@Nullable String browser, @Nullable String system, Instant since) {
	}

	/** Without who did it, because that is somebody else's data (ACC-18). */
	record AdministratorAction(LoggedAction.Action action, @Nullable String reason, Instant time) {
	}

	@Override
	public String module() {
		return "account";
	}

	@Override
	public Optional<Part> find(AccountId id) {
		return accounts.find(id).map(account -> new Part(new Data(id, account.phone(), account.displayName(),
				account.language(), account.email(), account.adultConfirmedAt(), consents.list(id),
				devices.listLoggedIn(id, clock.instant()).stream()
					.map(device -> new Login(device.browser(), device.system(), device.loggedInAt())).toList(),
				account.roles(), log.about(id).stream()
					.map(done -> new AdministratorAction(done.action(), done.reason(), done.time())).toList()),
				List.of()));
	}
}
