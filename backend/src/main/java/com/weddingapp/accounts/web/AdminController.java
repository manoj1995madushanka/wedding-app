package com.weddingapp.accounts.web;

import com.weddingapp.accounts.application.ConfirmSecondFactor;
import com.weddingapp.accounts.application.HandleDataRequests;
import com.weddingapp.accounts.domain.Account;
import com.weddingapp.accounts.domain.DataRequest;
import com.weddingapp.accounts.domain.Device;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.PhoneNumber;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Only for administrators, see {@link AdministratorCheck}. */
@RestController
@RequestMapping("/api/v1/admin")
class AdminController {

	private final ConfirmSecondFactor confirmSecondFactor;
	private final HandleDataRequests dataRequests;
	private final LoginSession session;

	AdminController(ConfirmSecondFactor confirmSecondFactor, HandleDataRequests dataRequests, LoginSession session) {
		this.confirmSecondFactor = confirmSecondFactor;
		this.dataRequests = dataRequests;
		this.session = session;
	}

	record AppCode(@NotNull @Pattern(regexp = AuthController.SIX_DIGITS) String code) {
	}

	/** @param late whether it is past its date */
	record OpenDataRequest(DataRequest.Kind kind, AccountId account, Instant requestedAt, Instant dueAt, boolean late) {
	}

	/** @param nextCursor for the next call, or null if there are no more */
	record DataRequestList(List<OpenDataRequest> items, DataRequest.@Nullable Position nextCursor) {
	}

	record Reason(@NotBlank @Size(max = 500) String reason) {
	}

	record AccountHolder(String displayName, PhoneNumber phone) {
	}

	/** Opens the other administrator calls in this session. */
	@PostMapping("/second-factor")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void confirmSecondFactor(@Valid @RequestBody AppCode body, HttpServletRequest request) {
		Device device = session.device(request).orElseThrow();
		confirmSecondFactor.confirm(device, body.code());
	}

	/** The one that is due first comes first. */
	@GetMapping("/data-requests")
	DataRequestList dataRequests(@AuthenticationPrincipal AccountId administrator,
			@RequestParam(required = false) DataRequest.@Nullable Position cursor,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int limit) {
		HandleDataRequests.Page page = dataRequests.list(administrator, cursor, limit);
		return new DataRequestList(page.requests().stream().map(request -> new OpenDataRequest(request.kind(),
				request.account(), request.requestedAt(), request.dueAt(), request.isLate(page.time()))).toList(), page.next());
	}

	/** A POST, because it is logged with the reason. */
	@PostMapping("/data-requests/{account}/holder")
	AccountHolder showAccountHolder(@AuthenticationPrincipal AccountId administrator, @PathVariable AccountId account,
			@Valid @RequestBody Reason body) {
		Account holder = dataRequests.showAccountHolder(administrator, account, body.reason());
		return new AccountHolder(holder.displayName(), holder.phone());
	}
}
