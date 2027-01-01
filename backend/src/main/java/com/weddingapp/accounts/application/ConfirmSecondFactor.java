package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Device;
import com.weddingapp.accounts.domain.Devices;
import com.weddingapp.accounts.domain.SecondFactor;
import com.weddingapp.accounts.domain.SecondFactors;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Opens the administrator pages for somebody who enters the code of their authenticator app (ACC-17). */
@Component
public class ConfirmSecondFactor {

	private final SecondFactors factors;
	private final Devices devices;
	private final TransactionTemplate transaction;
	private final Clock clock;

	ConfirmSecondFactor(SecondFactors factors, Devices devices, TransactionTemplate transaction, Clock clock) {
		this.factors = factors;
		this.devices = devices;
		this.transaction = transaction;
		this.clock = clock;
	}

	/** @param device on which the administrator is logged in */
	public void confirm(Device device, String digits) {
		// Thrown after the transaction, because a wrong try has to be saved.
		if (!Boolean.TRUE.equals(transaction.execute(status -> isRight(device, digits)))) {
			throw new DomainException(Kind.INVALID, "SECOND_FACTOR_NOT_CORRECT");
		}
	}

	/** The lock makes others wait, so many tries at the same moment do not slip through, and no code works twice. */
	private boolean isRight(Device device, String digits) {
		Instant now = clock.instant();
		SecondFactor factor = factors.findAndLock(device.account()).orElseThrow(FindAccount::notFound);
		if (factor.isClosed(now)) {
			throw new DomainException(Kind.TOO_MANY, "TOO_MANY_WRONG_CODES");
		}
		SecondFactor used = factor.use(digits, now).orElse(null);
		factors.save(device.account(), used == null ? factor.afterWrongTry(now) : used);
		if (used == null) {
			return false;
		}
		devices.saveSecondFactor(device.id(), now);
		return true;
	}
}
