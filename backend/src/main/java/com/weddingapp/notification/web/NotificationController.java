package com.weddingapp.notification.web;

import com.weddingapp.notification.Template;
import com.weddingapp.notification.application.EmailSwitches;
import com.weddingapp.notification.application.EmailSwitches.EmailSwitch;
import com.weddingapp.notification.application.Inbox;
import com.weddingapp.notification.domain.InboxMessage;
import com.weddingapp.notification.domain.NotificationId;
import com.weddingapp.shared.AccountId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What the person who is logged in gets in the app, and which emails they want. */
@RestController
@RequestMapping("/api/v1/notifications")
class NotificationController {

	private final Inbox inbox;
	private final EmailSwitches emails;

	NotificationController(Inbox inbox, EmailSwitches emails) {
		this.inbox = inbox;
		this.emails = emails;
	}

	/** @param nextCursor for the next call, or null if there are no more */
	record NotificationList(List<InboxMessage> items, @Nullable NotificationId nextCursor) {
	}

	record SwitchPosition(@NotNull Boolean on) {
	}

	/** Newest first. */
	@GetMapping
	NotificationList notifications(@AuthenticationPrincipal AccountId account,
			@RequestParam(required = false) @Nullable NotificationId cursor,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int limit) {
		Inbox.Page page = inbox.read(account, cursor, limit);
		return new NotificationList(page.messages(), page.next());
	}

	@GetMapping("/emails")
	List<EmailSwitch> emailSwitches(@AuthenticationPrincipal AccountId account) {
		return emails.list(account);
	}

	@PutMapping("/emails/{template}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void switchEmail(@AuthenticationPrincipal AccountId account, @PathVariable Template template,
			@Valid @RequestBody SwitchPosition body) {
		emails.turn(account, template, body.on());
	}
}
