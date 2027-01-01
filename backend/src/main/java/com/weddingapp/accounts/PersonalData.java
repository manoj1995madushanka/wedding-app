package com.weddingapp.accounts;

import com.weddingapp.media.FileId;
import com.weddingapp.shared.AccountId;
import java.util.List;
import java.util.Optional;

/**
 * One module's part of "Download my data" (ACC-10). Every module that saves anything about people has a Spring bean of
 * this type.
 */
public interface PersonalData {

	/** Names the files of this part in the download, such as {@code matrimony}. */
	String module();

	/**
	 * Everything that the module saved about this person, but nothing about anybody else. Empty if there is nothing. It is
	 * called outside a transaction.
	 */
	Optional<Part> find(AccountId account);

	/**
	 * @param data is written as JSON. Leave out secrets, such as a password hash
	 * @param files photos and documents, which the JSON can name by their ids
	 */
	record Part(Object data, List<FileId> files) {
	}
}
