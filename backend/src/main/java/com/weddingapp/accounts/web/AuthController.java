package com.weddingapp.accounts.web;

import com.weddingapp.accounts.application.CheckCode;
import com.weddingapp.accounts.application.GivenConsent;
import com.weddingapp.accounts.application.LogIn;
import com.weddingapp.accounts.application.RegisterAccount;
import com.weddingapp.accounts.application.ResetPassword;
import com.weddingapp.accounts.application.SendCode;
import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.CodePurpose;
import com.weddingapp.accounts.domain.ConsentPurpose;
import com.weddingapp.accounts.domain.Destination;
import com.weddingapp.shared.PhoneNumber;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Sign-up, login and password reset. These addresses are open to visitors, see {@link SecurityConfiguration}. */
@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

	static final String SIX_DIGITS = "[0-9]{6}";

	private final SendCode sendCode;
	private final CheckCode checkCode;
	private final RegisterAccount registerAccount;
	private final LogIn logIn;
	private final ResetPassword resetPassword;
	private final LoginSession session;

	AuthController(SendCode sendCode, CheckCode checkCode, RegisterAccount registerAccount, LogIn logIn,
			ResetPassword resetPassword, LoginSession session) {
		this.sendCode = sendCode;
		this.checkCode = checkCode;
		this.registerAccount = registerAccount;
		this.logIn = logIn;
		this.resetPassword = resetPassword;
		this.session = session;
	}

	/** A code for a new device is not here, because it needs the password. The login sends and checks it. */
	enum Purpose {
		SIGN_UP, PASSWORD_RESET;

		CodePurpose toDomain() {
			return CodePurpose.valueOf(name());
		}
	}

	record NewCode(@NotNull PhoneNumber destination, @NotNull Purpose purpose, @NotNull Locale language) {
	}

	record TypedCode(@NotNull PhoneNumber destination, @NotNull Purpose purpose,
			@NotNull @Pattern(regexp = SIX_DIGITS) String code) {
	}

	/**
	 * A box that the person ticked.
	 *
	 * @param textVersion the number of the text beside the box, which the person read in this language
	 */
	record Consent(@NotNull ConsentPurpose purpose, int textVersion, @NotNull Locale language) {

		GivenConsent toApplication() {
			return new GivenConsent(purpose, textVersion, language);
		}
	}

	/** Longer passwords than 200 characters only cost time. */
	record NewAccount(@NotNull PhoneNumber phone, @NotNull @Pattern(regexp = SIX_DIGITS) String code,
			@NotBlank @Size(min = 10, max = 200) String password, @NotBlank @Size(max = 100) String displayName,
			@NotNull Locale language, @AssertTrue boolean adult,
			@NotNull @Size(max = 10) @NeededConsents List<@NotNull @Valid Consent> consents) {
	}

	/** @param code only for a new device, after the answer {@code CODE_REQUIRED} */
	record Login(@NotNull PhoneNumber phone, @NotBlank @Size(max = 200) String password,
			@Nullable @Pattern(regexp = SIX_DIGITS) String code) {
	}

	record NewPassword(@NotNull PhoneNumber phone, @NotNull @Pattern(regexp = SIX_DIGITS) String code,
			@NotBlank @Size(min = 10, max = 200) String newPassword) {
	}

	@PostMapping("/codes")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void sendCode(@Valid @RequestBody NewCode body, HttpServletRequest request) {
		sendCode.send(body.destination(), body.purpose().toDomain(), body.language(), NetworkAddress.of(request));
	}

	@PostMapping("/codes/check")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void checkCode(@Valid @RequestBody TypedCode body) {
		checkCode.check(Destination.of(body.destination()), body.purpose().toDomain(), body.code());
	}

	/** Also logs the person in. */
	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	Me register(@Valid @RequestBody NewAccount body, HttpServletRequest request, HttpServletResponse response) {
		Account account = registerAccount.register(body.phone(), body.code(), body.password(), body.displayName(),
				body.language(), body.consents().stream().map(Consent::toApplication).toList());
		session.start(account, request, response);
		return Me.of(account);
	}

	@PostMapping("/login")
	Me logIn(@Valid @RequestBody Login body, HttpServletRequest request, HttpServletResponse response) {
		Account account = logIn.logIn(body.phone(), body.password(), body.code(), LoginSession.deviceToken(request),
				NetworkAddress.of(request));
		session.start(account, request, response);
		return Me.of(account);
	}

	/** Also logs the person in, and logs out every other device. */
	@PostMapping("/password-reset")
	Me resetPassword(@Valid @RequestBody NewPassword body, HttpServletRequest request, HttpServletResponse response) {
		Account account = resetPassword.reset(body.phone(), body.code(), body.newPassword());
		session.start(account, request, response);
		return Me.of(account);
	}

	/** Also works when the session has already ended. */
	@PostMapping("/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void logOut(HttpServletRequest request, HttpServletResponse response) {
		session.end(request, response);
	}
}
