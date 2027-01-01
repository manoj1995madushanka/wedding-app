package com.weddingapp.accounts.web;

import com.weddingapp.accounts.application.DeviceSessions;
import com.weddingapp.accounts.application.FindAccount;
import com.weddingapp.accounts.domain.Device;
import com.weddingapp.accounts.domain.DeviceId;
import com.weddingapp.shared.AccountId;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
class MeController {

	private final FindAccount findAccount;
	private final DeviceSessions sessions;
	private final LoginSession session;

	MeController(FindAccount findAccount, DeviceSessions sessions, LoginSession session) {
		this.findAccount = findAccount;
		this.sessions = sessions;
		this.session = session;
	}

	@GetMapping
	Me me(@AuthenticationPrincipal AccountId account) {
		return Me.of(findAccount.find(account));
	}

	/** Where this person is logged in, newest first. */
	@GetMapping("/devices")
	List<MyDevice> devices(@AuthenticationPrincipal AccountId account, HttpServletRequest request) {
		DeviceId current = session.device(request).map(Device::id).orElse(null);
		return sessions.list(account).stream().map(device -> MyDevice.of(device, current)).toList();
	}

	/** Ends the session there. */
	@DeleteMapping("/devices/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void endDevice(@AuthenticationPrincipal AccountId account, @PathVariable DeviceId id) {
		sessions.end(account, id);
	}
}
