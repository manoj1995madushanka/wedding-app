package com.weddingapp.accounts.domain;

import com.weddingapp.shared.AccountId;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * One line of the Action Log (ACC-18).
 *
 * @param administrator who did it. Null for a command on the server, and once that account was erased
 * @param subject whose data it was about. Null if it was not about one person, and once that account was erased
 * @param reason null if the action needs none, and once the account of the subject was erased
 */
public record LoggedAction(Action action, @Nullable AccountId administrator, @Nullable AccountId subject,
		@Nullable String reason, Instant time) {

	/** The database keeps the name, so do not rename these. */
	public enum Action {
		/** These three are commands on the server. The subject is the administrator. */
		ROLE_GIVEN, ROLE_TAKEN, SECOND_FACTOR_REPLACED,
		/** One page of the list, which names nobody. */
		DATA_REQUESTS_SEEN,
		/** The name and phone number of the subject. */
		ACCOUNT_HOLDER_SEEN
	}

	/** Logs of the application must not contain the reason. */
	@Override
	public String toString() {
		return "LoggedAction[" + action + "]";
	}
}
