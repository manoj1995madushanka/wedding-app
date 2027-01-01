package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.CodePurpose;
import com.weddingapp.accounts.domain.Destination;
import com.weddingapp.accounts.domain.OneTimeCode;
import com.weddingapp.accounts.domain.OneTimeCodes;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import com.weddingapp.shared.KeyedHash;
import java.time.Clock;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Compares what a person typed with the newest code for their phone number or email address (ACC-3). */
@Component
public class CheckCode {

	private final OneTimeCodes codes;
	private final KeyedHash hashes;
	private final TransactionTemplate transaction;
	private final Clock clock;

	CheckCode(OneTimeCodes codes, KeyedHash hashes, TransactionTemplate transaction, Clock clock) {
		this.codes = codes;
		this.hashes = hashes;
		this.transaction = transaction;
		this.clock = clock;
	}

	/**
	 * After this the code stays open until 30 minutes after it was sent, so that there is time to fill in the rest.
	 *
	 * @throws DomainException with the same code for every reason, so nobody learns which numbers got a code
	 */
	public void check(Destination destination, CodePurpose purpose, String digits) {
		// Thrown after the transaction, because a wrong try has to be saved.
		if (!Boolean.TRUE.equals(transaction.execute(status -> isRight(destination, purpose, digits)))) {
			throw notValid();
		}
	}

	/**
	 * Checks again and closes the code, so that it works only once. Call this after {@link #check}, in the transaction that
	 * does what the code allows: if that fails, the code stays open.
	 */
	void use(Destination destination, CodePurpose purpose, String digits) {
		OneTimeCode code = codes.newest(destination, purpose)
			.filter(newest -> newest.isOpen(clock.instant()) && newest.matches(digits, hashes))
			.orElseThrow(CheckCode::notValid);
		codes.save(code.used(clock.instant()));
	}

	static DomainException notValid() {
		return new DomainException(Kind.INVALID, "CODE_NOT_VALID");
	}

	private boolean isRight(Destination destination, CodePurpose purpose, String digits) {
		OneTimeCode code = codes.newest(destination, purpose).filter(newest -> newest.isOpen(clock.instant())).orElse(null);
		if (code == null) {
			return false;
		}
		boolean right = code.matches(digits, hashes);
		codes.save(right ? code.confirmed() : code.afterWrongTry());
		return right;
	}
}
