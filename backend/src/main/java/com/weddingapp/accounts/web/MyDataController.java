package com.weddingapp.accounts.web;

import com.weddingapp.accounts.application.DeleteAccount;
import com.weddingapp.accounts.application.ExportData;
import com.weddingapp.accounts.domain.DataExport;
import com.weddingapp.shared.AccountId;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** "Download my data" (ACC-10) and "Delete my account" (ACC-11). */
@RestController
@RequestMapping("/api/v1/me")
class MyDataController {

	private final ExportData exportData;
	private final DeleteAccount deleteAccount;

	MyDataController(ExportData exportData, DeleteAccount deleteAccount) {
		this.exportData = exportData;
		this.deleteAccount = deleteAccount;
	}

	enum ExportState {
		NONE, PREPARING, READY
	}

	/** @param availableUntil only when it is ready */
	record MyDataExport(ExportState state, @Nullable Instant availableUntil) {

		static MyDataExport of(DataExport export) {
			return new MyDataExport(export.isPreparing() ? ExportState.PREPARING : ExportState.READY, export.availableUntil());
		}
	}

	record Password(@NotBlank @Size(max = 200) String password) {
	}

	@GetMapping("/data-export")
	MyDataExport dataExport(@AuthenticationPrincipal AccountId account) {
		return exportData.find(account).map(MyDataExport::of).orElse(new MyDataExport(ExportState.NONE, null));
	}

	/** Takes the place of the one before, unless that is still being made. */
	@PostMapping("/data-export")
	@ResponseStatus(HttpStatus.ACCEPTED)
	MyDataExport requestDataExport(@AuthenticationPrincipal AccountId account) {
		return MyDataExport.of(exportData.request(account));
	}

	@GetMapping(path = "/data-export/file", produces = "application/zip")
	ResponseEntity<byte[]> downloadDataExport(@AuthenticationPrincipal AccountId account) {
		return ResponseEntity.ok()
			.header(HttpHeaders.CONTENT_DISPOSITION,
					ContentDisposition.attachment().filename("wedding-app-data.zip").build().toString())
			.body(exportData.download(account));
	}

	@PostMapping("/deletion")
	Me requestDeletion(@AuthenticationPrincipal AccountId account, @Valid @RequestBody Password body,
			HttpServletRequest request) {
		return Me.of(deleteAccount.request(account, body.password(), NetworkAddress.of(request)));
	}

	@DeleteMapping("/deletion")
	Me undoDeletion(@AuthenticationPrincipal AccountId account) {
		return Me.of(deleteAccount.undo(account));
	}
}
