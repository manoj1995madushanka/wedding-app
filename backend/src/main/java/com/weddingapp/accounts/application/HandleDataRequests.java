package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.accounts.domain.ActionLog;
import com.weddingapp.accounts.domain.DataRequest;
import com.weddingapp.accounts.domain.DataRequests;
import com.weddingapp.accounts.domain.LoggedAction;
import com.weddingapp.accounts.domain.LoggedAction.Action;
import com.weddingapp.shared.AccountId;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** What administrators see of the open Data Requests. Everything is logged (ACC-19, ACC-20). */
@Component
public class HandleDataRequests {

	private final DataRequests requests;
	private final Accounts accounts;
	private final ActionLog log;
	private final Clock clock;

	HandleDataRequests(DataRequests requests, Accounts accounts, ActionLog log, Clock clock) {
		this.requests = requests;
		this.accounts = accounts;
		this.log = log;
		this.clock = clock;
	}

	/**
	 * @param next where the next page starts, or null if there are no more
	 * @param time when the list was read
	 */
	public record Page(List<DataRequest> requests, DataRequest.@Nullable Position next, Instant time) {
	}

	/** @param from where to start, from the page before, or null for the first page */
	@Transactional
	public Page list(AccountId administrator, DataRequest.@Nullable Position from, int limit) {
		Instant now = clock.instant();
		log.add(new LoggedAction(Action.DATA_REQUESTS_SEEN, administrator, null, null, now));
		// One more than asked for shows whether there is another page.
		List<DataRequest> found = requests.list(from, limit + 1);
		return found.size() > limit ? new Page(found.subList(0, limit), found.get(limit).position(), now)
				: new Page(found, null, now);
	}

	/** Only while this person has an open request, so that nobody can look up just any account. */
	@Transactional
	public Account showAccountHolder(AccountId administrator, AccountId subject, String reason) {
		Account holder = accounts.find(subject).filter(account -> requests.hasOpen(subject))
			.orElseThrow(FindAccount::notFound);
		log.add(new LoggedAction(Action.ACCOUNT_HOLDER_SEEN, administrator, subject, reason.strip(), clock.instant()));
		return holder;
	}
}
