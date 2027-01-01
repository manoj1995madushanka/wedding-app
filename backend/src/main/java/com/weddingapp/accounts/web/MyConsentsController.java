package com.weddingapp.accounts.web;

import com.weddingapp.accounts.application.Consents;
import com.weddingapp.accounts.application.GivenConsent;
import com.weddingapp.accounts.domain.ConsentPurpose;
import com.weddingapp.accounts.domain.ConsentRecord;
import com.weddingapp.shared.AccountId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What the person who is logged in agreed to (ACC-8). */
@RestController
@RequestMapping("/api/v1/me/consents")
class MyConsentsController {

	private final Consents consents;

	MyConsentsController(Consents consents) {
		this.consents = consents;
	}

	record MyConsent(ConsentPurpose purpose, int textVersion, Locale language, Instant givenAt,
			@Nullable Instant withdrawnAt) {

		static MyConsent of(ConsentRecord record) {
			return new MyConsent(record.purpose(), record.textVersion(), record.language(), record.givenAt(),
					record.withdrawnAt());
		}
	}

	/** The text that the person read. */
	record ConsentText(int textVersion, @NotNull Locale language) {
	}

	/** Everything that the person ever agreed to, newest first. */
	@GetMapping
	List<MyConsent> consents(@AuthenticationPrincipal AccountId account) {
		return consents.list(account).stream().map(MyConsent::of).toList();
	}

	@PutMapping("/{purpose}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void giveConsent(@AuthenticationPrincipal AccountId account, @PathVariable ConsentPurpose purpose,
			@Valid @RequestBody ConsentText body) {
		consents.give(account, new GivenConsent(purpose, body.textVersion(), body.language()));
	}

	@DeleteMapping("/{purpose}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void withdrawConsent(@AuthenticationPrincipal AccountId account, @PathVariable ConsentPurpose purpose) {
		consents.withdraw(account, purpose);
	}
}
