package com.weddingapp.accounts.domain;

/**
 * What a person can agree to. Each one has its own box and text (ACC-8). A feature that needs another consent adds it
 * here. The database keeps the name, so do not rename these.
 *
 * <p>The texts are in the frontend, in {@code consents.json}. After a change in meaning, add the new text there under the
 * next number and raise the number here. Never change or delete a text that somebody may have agreed to.
 */
public enum ConsentPurpose {

	/** The terms and the privacy notice. */
	TERMS(1, true),
	/** Saving data outside Sri Lanka. */
	DATA_ABROAD(1, true),
	/** News and offers by email. */
	MARKETING(1, false);

	private final int textVersion;
	private final boolean neededForAccount;

	ConsentPurpose(int textVersion, boolean neededForAccount) {
		this.textVersion = textVersion;
		this.neededForAccount = neededForAccount;
	}

	/** The newest text, which is the only one that people can agree to now. */
	public int textVersion() {
		return textVersion;
	}

	/** Nobody can have an account without it, so the only way to withdraw it is to delete the account. */
	public boolean isNeededForAccount() {
		return neededForAccount;
	}
}
