package com.weddingapp.accounts.web;

import com.weddingapp.accounts.application.Browser;
import com.weddingapp.accounts.application.DeviceSessions;
import com.weddingapp.accounts.application.DeviceSessions.Tokens;
import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Device;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpRequestResponseHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

/**
 * Keeps a login in two cookies. {@code SESSION} says who is logged in, and {@code DEVICE} that a code was confirmed here,
 * also after the logout. A controller of any module gets the account with {@code @AuthenticationPrincipal AccountId}.
 */
@Component
class LoginSession implements SecurityContextRepository {

	private static final String SESSION = "SESSION";
	private static final String DEVICE = "DEVICE";

	private final DeviceSessions sessions;
	private final boolean secureCookies;
	private final CsrfTokenRepository csrfTokens = CookieCsrfTokenRepository.withHttpOnlyFalse(); // as in CsrfConfigurer::spa

	LoginSession(DeviceSessions sessions, @Value("${accounts.secure-cookies}") boolean secureCookies) {
		this.sessions = sessions;
		this.secureCookies = secureCookies;
	}

	/** @param account as it was when the password was checked */
	void start(Account account, HttpServletRequest request, HttpServletResponse response) {
		BrowserName name = BrowserName.of(request.getHeader(HttpHeaders.USER_AGENT));
		Tokens tokens = sessions.start(account,
				new Browser(cookie(request, SESSION), deviceToken(request), name.browser(), name.system()));
		setCookie(response, SESSION, tokens.session(), Device.SESSION_LIFETIME);
		setCookie(response, DEVICE, tokens.device(), Device.KNOWN_FOR);
		csrfTokens.saveToken(null, request, response);
	}

	/** The next change gets a new CSRF token, and the frontend repeats it with that. */
	void end(HttpServletRequest request, HttpServletResponse response) {
		String token = cookie(request, SESSION);
		if (token != null) {
			sessions.end(token);
			setCookie(response, SESSION, "", Duration.ZERO);
		}
		csrfTokens.saveToken(null, request, response);
	}

	/** The device from which this request comes, if somebody is logged in there. */
	Optional<Device> device(HttpServletRequest request) {
		return Optional.ofNullable(cookie(request, SESSION)).flatMap(sessions::find);
	}

	static @Nullable String deviceToken(HttpServletRequest request) {
		return cookie(request, DEVICE);
	}

	/** Spring Security asks this only for addresses that need a login. */
	@Override
	public SecurityContext loadContext(HttpRequestResponseHolder exchange) {
		return device(exchange.getRequest())
			.map(device -> new SecurityContextImpl(
					UsernamePasswordAuthenticationToken.authenticated(device.account(), null, List.of())))
			.orElseGet(SecurityContextImpl::new);
	}

	/** Nothing to do, because {@link #start} saves the login. */
	@Override
	public void saveContext(SecurityContext context, HttpServletRequest request, HttpServletResponse response) {
	}

	@Override
	public boolean containsContext(HttpServletRequest request) {
		return device(request).isPresent();
	}

	private static @Nullable String cookie(HttpServletRequest request, String name) {
		Cookie cookie = WebUtils.getCookie(request, name);
		return cookie == null ? null : cookie.getValue();
	}

	private void setCookie(HttpServletResponse response, String name, String value, Duration lifetime) {
		response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(name, value).path("/").maxAge(lifetime)
			.httpOnly(true).secure(secureCookies).sameSite("Lax").build().toString());
	}
}
