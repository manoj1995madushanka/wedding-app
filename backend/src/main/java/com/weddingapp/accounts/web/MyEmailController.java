package com.weddingapp.accounts.web;

import com.weddingapp.accounts.application.ChangeEmail;
import com.weddingapp.accounts.domain.EmailAddress;
import com.weddingapp.shared.AccountId;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The email address of the person who is logged in (ACC-15). */
@RestController
@RequestMapping("/api/v1/me/email")
class MyEmailController {

	private final ChangeEmail changeEmail;

	MyEmailController(ChangeEmail changeEmail) {
		this.changeEmail = changeEmail;
	}

	record NewEmail(@NotNull EmailAddress email) {
	}

	record ConfirmedEmail(@NotNull EmailAddress email, @NotNull @Pattern(regexp = AuthController.SIX_DIGITS) String code) {
	}

	@PostMapping("/code")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void sendEmailCode(@AuthenticationPrincipal AccountId account, @Valid @RequestBody NewEmail body,
			HttpServletRequest request) {
		changeEmail.sendCode(account, body.email(), NetworkAddress.of(request));
	}

	@PutMapping
	Me saveEmail(@AuthenticationPrincipal AccountId account, @Valid @RequestBody ConfirmedEmail body) {
		return Me.of(changeEmail.confirm(account, body.email(), body.code()));
	}

	@DeleteMapping
	Me removeEmail(@AuthenticationPrincipal AccountId account) {
		return Me.of(changeEmail.remove(account));
	}
}
