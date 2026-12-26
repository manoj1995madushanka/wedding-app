package com.weddingapp.shared.web;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

final class Problems {

	private Problems() {
	}

	/** Uses the HTTP status name, such as {@code NOT_FOUND}, unless a more specific code is already set. */
	static void addDefaultCode(ProblemDetail problem) {
		Map<String, Object> properties = problem.getProperties();
		if (properties != null && properties.containsKey("code")) {
			return;
		}
		HttpStatus status = HttpStatus.resolve(problem.getStatus());
		problem.setProperty("code", status == null ? "UNKNOWN" : status.name());
	}
}
