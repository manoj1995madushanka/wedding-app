package com.weddingapp.media.application;

import com.weddingapp.media.domain.FileStorage;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Deletes the content once the deletion is certain. The event stays in the database until this succeeds, so a private
 * photo is not forgotten when the storage fails.
 */
@Component
class DeleteContent {

	private final FileStorage storage;

	DeleteContent(FileStorage storage) {
		this.storage = storage;
	}

	@ApplicationModuleListener
	void on(FileDeleted event) {
		storage.delete(event.file());
	}
}
