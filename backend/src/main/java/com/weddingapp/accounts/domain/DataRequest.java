package com.weddingapp.accounts.domain;

import com.fasterxml.jackson.annotation.JsonValue;
import com.weddingapp.shared.AccountId;
import java.time.Duration;
import java.time.Instant;

/** Something about their own data that a person asked for and that has not happened yet (ACC-19). */
public record DataRequest(Kind kind, AccountId account, Instant requestedAt) {

	public enum Kind {
		DELETION(Account.TIME_TO_UNDO_DELETION.plusDays(1)), // accounts are erased once a night
		DOWNLOAD(Duration.ofHours(24));

		private final Duration time;

		Kind(Duration time) {
			this.time = time;
		}

		/** How long it may take. The law gives a month, and we promise less. */
		public Duration time() {
			return time;
		}
	}

	public Instant dueAt() {
		return requestedAt.plus(kind.time());
	}

	public boolean isLate(Instant now) {
		return now.isAfter(dueAt());
	}

	public Position position() {
		return new Position(dueAt(), kind, account);
	}

	/**
	 * Where a request stands in the list, also after it was done. Requests come and go quickly, so the id of one is not
	 * enough to find the next page.
	 */
	public record Position(Instant dueAt, Kind kind, AccountId account) {

		/** Spring calls this for a cursor in an address. */
		public static Position of(String text) {
			String[] parts = text.split("_");
			if (parts.length != 3) {
				throw new IllegalArgumentException("Not a position");
			}
			return new Position(Instant.parse(parts[0]), Kind.valueOf(parts[1]), AccountId.of(parts[2]));
		}

		@JsonValue
		@Override
		public String toString() {
			return dueAt + "_" + kind + "_" + account.value();
		}
	}
}
