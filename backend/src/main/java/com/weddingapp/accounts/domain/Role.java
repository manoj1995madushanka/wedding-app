package com.weddingapp.accounts.domain;

/** What an account may do besides what every member may. The database keeps the name, so do not rename these. */
public enum Role {
	/** An Administrator. Only a command on the server gives or takes it (ACC-16). */
	ADMIN
}
