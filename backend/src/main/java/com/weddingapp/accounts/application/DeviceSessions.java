package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.Accounts;
import com.weddingapp.accounts.domain.Device;
import com.weddingapp.accounts.domain.DeviceId;
import com.weddingapp.accounts.domain.Devices;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Who is logged in where (ACC-7), and which devices need no code any more (ACC-6). */
@Component
public class DeviceSessions {

	private static final int TOKEN_BYTES = 32;

	private final Devices devices;
	private final Accounts accounts;
	private final Clock clock;
	private final SecureRandom random = new SecureRandom();

	DeviceSessions(Devices devices, Accounts accounts, Clock clock) {
		this.devices = devices;
		this.accounts = accounts;
		this.clock = clock;
	}

	/** The secrets that the browser must keep, and nobody else may see. */
	public record Tokens(String session, String device) {

		@Override
		public String toString() {
			return "Tokens[]";
		}
	}

	/**
	 * Logs somebody in on a device that is known from now on. Call it only after the person confirmed a code there, now or
	 * earlier.
	 *
	 * @param checked the account as it was when the password was checked
	 * @throws DomainException if the account got another password since then, which must end every older login
	 */
	@Transactional
	public Tokens start(Account checked, Browser browser) {
		Account current = accounts.findAndLock(checked.id()).orElse(null);
		if (current == null || !current.passwordHash().equals(checked.passwordHash())) {
			throw LogIn.notCorrect();
		}
		if (browser.sessionToken() != null) {
			devices.endSession(browser.sessionToken());
		}
		// Both are new each time. Somebody could have planted the old ones, or copied them.
		Tokens tokens = new Tokens(newToken(), newToken());
		DeviceId id = DeviceId.create();
		if (browser.deviceToken() != null) {
			id = devices.find(checked.id(), browser.deviceToken()).map(Device::id).orElse(id);
			devices.replaceToken(browser.deviceToken(), tokens.device());
		}
		devices.saveLoggedIn(new Device(id, checked.id(), browser.name(), browser.system(), clock.instant(), null),
				tokens.device(), tokens.session());
		return tokens;
	}

	public Optional<Device> find(String sessionToken) {
		return devices.findLoggedIn(sessionToken, clock.instant());
	}

	public void end(String sessionToken) {
		devices.endSession(sessionToken);
	}

	public List<Device> list(AccountId account) {
		return devices.listLoggedIn(account, clock.instant());
	}

	/** The device needs a code again the next time. */
	public void end(AccountId account, DeviceId device) {
		if (!devices.remove(account, device)) {
			throw new DomainException(Kind.NOT_FOUND, "NOT_FOUND");
		}
	}

	private String newToken() {
		byte[] token = new byte[TOKEN_BYTES];
		random.nextBytes(token);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(token);
	}
}
