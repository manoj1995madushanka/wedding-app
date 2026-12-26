package com.weddingapp.shared;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * A business rule refused the request. The web layer turns it into an error response.
 *
 * @see Kind
 */
public class DomainException extends RuntimeException {

	private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9]*(_[A-Z0-9]+)*");

	private final Kind kind;
	private final String code;
	private final Map<String, Object> properties;

	public DomainException(Kind kind, String code) {
		this(kind, code, Map.of());
	}

	/**
	 * @param code stable text the frontend translates, for example {@code MEMBERSHIP_REQUIRED}
	 * @param properties extra fields for the response, such as the current record after a version conflict
	 */
	public DomainException(Kind kind, String code, Map<String, ?> properties) {
		super(code);
		if (!CODE.matcher(code).matches()) {
			throw new IllegalArgumentException("Error code must be UPPER_SNAKE_CASE: " + code);
		}
		this.kind = kind;
		this.code = code;
		this.properties = Map.copyOf(properties);
	}

	public Kind kind() {
		return kind;
	}

	public String code() {
		return code;
	}

	public Map<String, Object> properties() {
		return properties;
	}

	public enum Kind {
		/** The request breaks a rule and must be changed before trying again. */
		INVALID,
		/** The caller knows the record exists but may not do this. */
		FORBIDDEN,
		/** The record does not exist, or the caller may not know that it does. */
		NOT_FOUND,
		/** The request clashes with the current state, such as an old version or a taken date. */
		CONFLICT,
		/** The caller reached a limit and may try again later. */
		TOO_MANY,
		/** The feature is switched off or not ready. */
		UNAVAILABLE
	}
}
