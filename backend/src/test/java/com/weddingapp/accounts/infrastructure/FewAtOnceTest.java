package com.weddingapp.accounts.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class FewAtOnceTest {

	@Test
	void neverHashesMoreAtOnceThanAllowed() {
		AtomicInteger running = new AtomicInteger();
		AtomicInteger most = new AtomicInteger();
		AtomicInteger done = new AtomicInteger();
		PasswordEncoder encoder = new FewAtOnce(new PasswordEncoder() {
			@Override
			public String encode(CharSequence password) {
				most.accumulateAndGet(running.incrementAndGet(), Math::max);
				try {
					Thread.sleep(20);
				} catch (InterruptedException ex) {
					throw new AssertionError(ex);
				}
				running.decrementAndGet();
				done.incrementAndGet();
				return "hash";
			}

			@Override
			public boolean matches(CharSequence password, String hash) {
				return true;
			}
		}, 2);

		try (ExecutorService people = Executors.newFixedThreadPool(10)) {
			for (int i = 0; i < 10; i++) {
				people.submit(() -> encoder.encode("password"));
			}
		}

		assertThat(done).hasValue(10);
		assertThat(most).hasValue(2);
	}
}
