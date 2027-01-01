package com.weddingapp.accounts.application;

import com.weddingapp.accounts.PersonalData;
import com.weddingapp.accounts.domain.DataExports;
import com.weddingapp.media.FileId;
import com.weddingapp.media.MediaApi;
import com.weddingapp.notification.NotificationApi;
import com.weddingapp.notification.Template;
import com.weddingapp.shared.AccountId;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Makes the ZIP after the request was saved, and tries again if that fails, like every event. It is not an
 * {@code @ApplicationModuleListener}, because reading the photos takes time and that would keep a transaction open.
 */
@Component
class BuildDataExport {

	private final List<PersonalData> modules;
	private final DataExports exports;
	private final MediaApi media;
	private final NotificationApi notifications;
	private final JsonMapper json;
	private final TransactionTemplate transaction;
	private final Clock clock;

	BuildDataExport(List<PersonalData> modules, DataExports exports, MediaApi media, NotificationApi notifications,
			JsonMapper json, TransactionTemplate transaction, Clock clock) {
		this.modules = modules;
		this.exports = exports;
		this.media = media;
		this.notifications = notifications;
		this.json = json;
		this.transaction = transaction;
		this.clock = clock;
	}

	@Async
	@TransactionalEventListener
	void on(DataExportRequested event) {
		byte[] zip = zip(event.account());
		transaction.executeWithoutResult(status -> {
			// False for an event that arrives a second time, and for an account that was erased meanwhile.
			if (exports.saveContent(event.export(), zip, clock.instant())) {
				notifications.notify(event.account(), Template.DATA_EXPORT_READY, Map.of());
			}
		});
	}

	private byte[] zip(AccountId account) {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
			for (PersonalData module : modules) {
				PersonalData.Part part = module.find(account).orElse(null);
				if (part != null) {
					add(zip, module.module() + ".json", json.writerWithDefaultPrettyPrinter().writeValueAsBytes(part.data()));
					for (FileId file : part.files()) {
						addFile(zip, module.module(), file);
					}
				}
			}
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		return bytes.toByteArray();
	}

	private void addFile(ZipOutputStream zip, String folder, FileId file) throws IOException {
		MediaApi.Content content = media.read(file).orElse(null);
		if (content != null) { // or it was deleted a moment ago
			add(zip, "%s/%s.%s".formatted(folder, file.value(), content.extension()), content.bytes());
		}
	}

	private static void add(ZipOutputStream zip, String name, byte[] content) throws IOException {
		zip.putNextEntry(new ZipEntry(name));
		zip.write(content);
		zip.closeEntry();
	}
}
