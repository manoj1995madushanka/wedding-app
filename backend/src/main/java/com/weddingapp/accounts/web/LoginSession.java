package com.weddingapp.accounts.web;

import com.weddingapp.shared.AccountId;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

/**
 * Starts and ends a login. Afterwards a controller of any module gets the account with
 * {@code @AuthenticationPrincipal AccountId}.
 */
@Component
class LoginSession {

	private final SecurityContextRepository contexts = new HttpSessionSecurityContextRepository();
	private final CsrfTokenRepository csrfTokens = CookieCsrfTokenRepository.withHttpOnlyFalse(); // as in CsrfConfigurer::spa

	void start(AccountId account, HttpServletRequest request, HttpServletResponse response) {
		end(request, response); // somebody could have planted the old session and its id
		contexts.saveContext(new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated(account, null, List.of())),
				request, response);
	}

	/** The next change gets a new CSRF token, and the frontend repeats it with that. */
	void end(HttpServletRequest request, HttpServletResponse response) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		csrfTokens.saveToken(null, request, response);
	}
}
