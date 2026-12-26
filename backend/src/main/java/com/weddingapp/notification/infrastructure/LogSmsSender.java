package com.weddingapp.notification.infrastructure;

import com.weddingapp.notification.domain.SmsSender;
import com.weddingapp.shared.PhoneNumber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Writes each SMS to the log, with its number and code, so that a developer can read them. A real log must never contain
 * those, so this exists only in the "local" profile.
 */
class LogSmsSender implements SmsSender {

	private static final Logger log = LoggerFactory.getLogger(LogSmsSender.class);

	@Override
	public void send(PhoneNumber to, String text) {
		log.info("SMS to {}: {}", to.value(), text);
	}
}
