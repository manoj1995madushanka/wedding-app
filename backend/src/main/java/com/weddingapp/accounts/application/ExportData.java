package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.DataExport;
import com.weddingapp.accounts.domain.DataExports;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import com.weddingapp.shared.UuidV7;
import java.time.Clock;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** "Download my data" (ACC-10). {@link BuildDataExport} makes the ZIP. */
@Component
public class ExportData {

	private final DataExports exports;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	ExportData(DataExports exports, ApplicationEventPublisher events, Clock clock) {
		this.exports = exports;
		this.events = events;
		this.clock = clock;
	}

	/** Does nothing while one is already being made. */
	@Transactional
	public DataExport request(AccountId account) {
		DataExport export = new DataExport(UuidV7.create(), clock.instant(), null);
		if (exports.add(account, export)) {
			events.publishEvent(new DataExportRequested(account, export.id()));
		}
		return export;
	}

	public Optional<DataExport> find(AccountId account) {
		return exports.find(account, clock.instant());
	}

	/** The ZIP. */
	public byte[] download(AccountId account) {
		return exports.findContent(account, clock.instant())
			.orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "NOT_FOUND"));
	}

	@Scheduled(cron = "0 50 * * * *")
	void deleteOld() {
		exports.removeReadyBefore(clock.instant().minus(DataExport.KEPT));
	}
}
