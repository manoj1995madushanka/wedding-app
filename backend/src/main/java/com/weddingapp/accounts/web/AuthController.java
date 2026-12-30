package com.weddingapp.accounts.web;

import com.weddingapp.accounts.application.CheckCode;
import com.weddingapp.accounts.application.LogIn;
import com.weddingapp.accounts.application.RegisterAccount;
import com.weddingapp.accounts.application.SendCode;
import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.CodePurpose;
import com.weddingapp.shared.PhoneNumber;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Sign-up and login. These addresses are open to visitors, see {@link SecurityConfiguration}. */
@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

	private static final String SIX_DIGITS = "[0-9]{6}";

	private final SendCode sendCode;
	private final CheckCode checkCode;
	private final RegisterAccount registerAccount;
	private final LogIn logIn;
	private final LoginSession session;

	AuthController(SendCode sendCode, CheckCode checkCode, RegisterAccount registerAccount, LogIn logIn,
			LoginSession session) {
		this.sendCode = sendCode;
		this.checkCode = checkCode;
		this.registerAccount = registerAccount;
		this.logIn = logIn;
		this.session = session;
	}

	record NewCode(@NotNull PhoneNumber destination, @NotNull CodePurpose purpose, @NotNull Locale language) {
	}

	record TypedCode(@NotNull PhoneNumber destination, @NotNull CodePurpose purpose,
			@NotNull @Pattern(regexp = SIX_DIGITS) String code) {
	}

	/** Longer passwords than 200 characters only cost time. */
	record NewAccount(@NotNull PhoneNumber phone, @NotNull @Pattern(regexp = SIX_DIGITS) String code,
			@NotBlank @Size(min = 10, max = 200) String password, @NotBlank @Size(max = 100) String displayName,
			@NotNull Locale language, @AssertTrue boolean adult) {
	}

	record Login(@NotNull PhoneNumber phone, @NotBlank @Size(max = 200) String password) {
	}

	@PostMapping("/codes")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void sendCode(@Valid @RequestBody NewCode body, HttpServletRequest request) {
		sendCode.send(body.destination(), body.purpose(), body.language(), NetworkAddress.of(request));
	}

	@PostMapping("/codes/check")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void checkCode(@Valid @RequestBody TypedCode body) {
		checkCode.check(body.destination(), body.purpose(), body.code());
	}

	/** Also logs the person in. */
	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	Me register(@Valid @RequestBody NewAccount body, HttpServletRequest request, HttpServletResponse response) {
		Account account = registerAccount.register(body.phone(), body.code(), body.password(), body.displayName(),
				body.language());
		session.start(account.id(), request, response);
		return Me.of(account);
	}

	@PostMapping("/login")
	Me logIn(@Valid @RequestBody Login body, HttpServletRequest request, HttpServletResponse response) {
		Account account = logIn.logIn(body.phone(), body.password(), NetworkAddress.of(request));
		session.start(account.id(), request, response);
		return Me.of(account);
	}

	/** Also works when the session has already ended. */
	@PostMapping("/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void logOut(HttpServletRequest request, HttpServletResponse response) {
		session.end(request, response);
	}
}
