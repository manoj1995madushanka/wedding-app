package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.ConsentPurpose;
import com.weddingapp.accounts.domain.ConsentRecord;
import com.weddingapp.accounts.domain.ConsentRecords;
import com.weddingapp.notification.NotificationApi;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Records what people agree to, and lets them withdraw it (ACC-8). */
@Component
public class Consents {

	private final ConsentRecords records;
	private final NotificationApi notifications;
	private final Clock clock;

	Consents(ConsentRecords records, NotificationApi notifications, Clock clock) {
		this.records = records;
		this.notifications = notifications;
		this.clock = clock;
	}

	public List<ConsentRecord> list(AccountId account) {
		return records.list(account);
	}

	/** Changes nothing if the person already agrees to the same text. */
	@Transactional
	public void give(AccountId account, GivenConsent consent) {
		requireNewestText(consent);
		records.add(account, new ConsentRecord(consent.purpose(), consent.textVersion(), consent.language(),
				clock.instant(), null));
	}

	@Transactional
	public void withdraw(AccountId account, ConsentPurpose purpose) {
		if (purpose.isNeededForAccount()) {
			throw new DomainException(Kind.INVALID, "CONSENT_NEEDED");
		}
		records.withdraw(account, purpose, clock.instant());
	}

	/** A page that was opened before the text changed would otherwise record something the person never read. */
	void requireNewestText(GivenConsent consent) {
		Languages.require(consent.language(), notifications);
		if (consent.textVersion() != consent.purpose().textVersion()) {
			throw new DomainException(Kind.CONFLICT, "CONSENT_TEXT_OUTDATED");
		}
	}
}
