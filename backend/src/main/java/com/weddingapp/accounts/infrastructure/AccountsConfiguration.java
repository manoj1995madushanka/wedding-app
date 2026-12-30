package com.weddingapp.accounts.infrastructure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration(proxyBeanMethods = false)
class AccountsConfiguration {

	/**
	 * Argon2id with 19 MB of memory and two passes, as OWASP advises. Unlike bcrypt it reads the whole password: bcrypt
	 * stops after 72 bytes, which are only 24 Sinhala letters.
	 */
	@Bean
	PasswordEncoder passwordEncoder() {
		return new FewAtOnce(new Argon2PasswordEncoder(16, 32, 1, 19 * 1024, 2), 8);
	}
}
