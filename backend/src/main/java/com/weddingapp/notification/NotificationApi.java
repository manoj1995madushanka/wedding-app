package com.weddingapp.notification;

import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Sends messages to people: in the app, by email and by SMS. */
public interface NotificationApi {

	/**
	 * Saves a message for the app, and also sends it by email and SMS if the template says so.
	 *
	 * <p>Call this in the transaction that changes your own record. If that fails, nothing is sent. Email and SMS go out
	 * afterwards without making you wait, and are tried again for three days if they fail. Does nothing for an account that
	 * was erased.
	 *
	 * @param values facts for the app, such as an amount, a date, or the id of the record to open. They never reach an email
	 * or SMS. Never pass a name or anything else about another person: it would stay here after that person's account is
	 * erased. Pass an id, and let the app ask what this account may see
	 */
	void notify(AccountId account, Template template, Map<String, String> values);

	/** Whether emails and SMS exist in this language. */
	boolean speaks(Locale language);

	/**
	 * Sends a one-time code to somebody who may not have an account yet.
	 *
	 * <p>Waits for the SMS company, so call it outside your transaction. It throws if the SMS cannot be sent, and does not
	 * try again. The caller limits how often a number gets a code. Never put the code in an event, because events are
	 * saved.
	 */
	void sendCode(PhoneNumber phone, String code, Locale language);

	/** Sends a one-time code to an email address that nobody has confirmed yet. Waits and throws like {@link #sendCode}. */
	void sendEmailCode(String email, String code, Locale language);

	/**
	 * Tells the owner of a phone number that it already has an account. Takes the place of a code when somebody signs up
	 * with it again. Waits and throws like {@link #sendCode}.
	 */
	void sendAlreadyRegistered(PhoneNumber phone, Locale language);

	/**
	 * Tells the owner of a phone number that it has no account. Takes the place of a code when somebody forgot the password
	 * of an account that does not exist. Waits and throws like {@link #sendCode}.
	 */
	void sendNoAccount(PhoneNumber phone, Locale language);

	/**
	 * Asks a Candidate, who may not have an account, to agree to their Partner Profile. Waits and throws like
	 * {@link #sendCode}, so call it from a listener for your own event, which is then tried again.
	 *
	 * @param path the page with the question, starting with a slash
	 */
	void askCandidate(PhoneNumber phone, String path, Locale language);

	/**
	 * Only for {@code accounts}, which calls this when an account is created and whenever one of these changes.
	 *
	 * @param email only an address that the person confirmed
	 * @throws IllegalArgumentException if there are no texts in this language
	 */
	void saveRecipient(AccountId account, PhoneNumber phone, @Nullable String email, Locale language);

	/** Everything saved about an account except its contact details, which {@code accounts} has too. */
	SavedData dataOf(AccountId account);

	/** @param emailsSwitchedOff kinds of message that the person does not want by email */
	record SavedData(List<SavedMessage> messages, List<Template> emailsSwitchedOff) {
	}

	record SavedMessage(Template template, Map<String, String> values, Instant createdAt) {
	}

	/** Deletes the messages, contact details and choices of an account that is erased. */
	void forget(AccountId account);
}
