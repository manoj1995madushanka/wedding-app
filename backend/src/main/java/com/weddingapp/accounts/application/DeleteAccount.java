package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.notification.NotificationApi;
import com.weddingapp.notification.Template;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import java.time.Clock;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** "Delete my account", which can be undone until {@link EraseAccounts} erases it (ACC-11). */
@Component
public class DeleteAccount {

	private final Accounts accounts;
	private final LogIn logIn;
	private final NotificationApi notifications;
	private final TransactionTemplate transaction;
	private final Clock clock;

	DeleteAccount(Accounts accounts, LogIn logIn, NotificationApi notifications, TransactionTemplate transaction,
			Clock clock) {
		this.accounts = accounts;
		this.logIn = logIn;
		this.notifications = notifications;
		this.transaction = transaction;
		this.clock = clock;
	}

	/**
	 * Asks for the password, because somebody else may hold the phone. Asking again does not change the date. Refuses an
	 * administrator, so that whoever runs the server knows that one is leaving (ACC-16).
	 *
	 * @param network where the request came from
	 */
	public Account request(AccountId id, String password, String network) {
		Account checked = accounts.find(id).orElseThrow(FindAccount::notFound);
		if (logIn.findByPassword(checked.phone(), password, network).isEmpty()) {
			throw new DomainException(Kind.INVALID, "PASSWORD_NOT_CORRECT");
		}
		return transaction.execute(status -> {
			Account account = accounts.findAndLock(id).orElseThrow(FindAccount::notFound);
			if (account.isAdministrator()) {
				throw new DomainException(Kind.CONFLICT, "ADMINISTRATOR_CANNOT_LEAVE");
			}
			if (account.deletionRequestedAt() != null) {
				return account;
			}
			Account leaving = account.withDeletionRequestedAt(clock.instant());
			accounts.saveDeletion(leaving);
			notifications.notify(id, Template.ACCOUNT_DELETION_REQUESTED, Map.of());
			return leaving;
		});
	}

	/** Changes nothing if the account was not about to be deleted. */
	public Account undo(AccountId id) {
		return transaction.execute(status -> {
			Account account = accounts.findAndLock(id).orElseThrow(FindAccount::notFound).withDeletionRequestedAt(null);
			accounts.saveDeletion(account);
			return account;
		});
	}
}
