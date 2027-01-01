package com.weddingapp.accounts.domain;

/** What a one-time code allows. It works for nothing else. The database keeps the name, so do not rename these. */
public enum CodePurpose {
	SIGN_UP, PASSWORD_RESET,
	/** Only {@code LogIn} sends and checks these, after the password. */
	NEW_DEVICE,
	/** Goes to an email address. All others go to a phone number. */
	EMAIL_ADDRESS
}
