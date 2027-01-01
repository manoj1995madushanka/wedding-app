package com.weddingapp.accounts.web;

import com.weddingapp.accounts.application.FindAccount;
import com.weddingapp.accounts.domain.Device;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import java.time.Clock;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;

/**
 * Guards every address under {@code /api/v1/admin/}, of all modules. It reads the role again for each request, so taking
 * it away works at once (ACC-16).
 */
@Component
class AdministratorCheck {

	/** The only administrator address that is open before the second factor. */
	static final String SECOND_FACTOR = "/api/v1/admin/second-factor";

	private final LoginSession session;
	private final FindAccount findAccount;
	private final Clock clock;

	AdministratorCheck(LoginSession session, FindAccount findAccount, Clock clock) {
		this.session = session;
		this.findAccount = findAccount;
		this.clock = clock;
	}

	AuthorizationDecision hasRole(Supplier<? extends Authentication> login, RequestAuthorizationContext context) {
		return new AuthorizationDecision(administratorDevice(context) != null);
	}

	AuthorizationDecision hasRoleAndSecondFactor(Supplier<? extends Authentication> login,
			RequestAuthorizationContext context) {
		Device device = administratorDevice(context);
		if (device != null && !device.hasSecondFactor(clock.instant())) {
			throw refused(new DomainException(Kind.FORBIDDEN, "SECOND_FACTOR_REQUIRED"));
		}
		return new AuthorizationDecision(device != null);
	}

	/** @return null for a visitor, who is asked to log in. Others learn only that there is nothing here */
	private @Nullable Device administratorDevice(RequestAuthorizationContext context) {
		Device device = session.device(context.getRequest()).orElse(null);
		if (device != null && !findAccount.find(device.account()).isAdministrator()) {
			throw refused(new DomainException(Kind.NOT_FOUND, "NOT_FOUND"));
		}
		return device;
	}

	private static AccessDeniedException refused(DomainException reason) {
		return new AccessDeniedException(reason.code(), reason);
	}
}
