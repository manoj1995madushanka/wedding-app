package com.weddingapp.accounts.web;

import com.weddingapp.accounts.application.FindAccount;
import com.weddingapp.shared.AccountId;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MeController {

	private final FindAccount findAccount;

	MeController(FindAccount findAccount) {
		this.findAccount = findAccount;
	}

	@GetMapping("/api/v1/me")
	Me me(@AuthenticationPrincipal AccountId account) {
		return Me.of(findAccount.find(account));
	}
}
