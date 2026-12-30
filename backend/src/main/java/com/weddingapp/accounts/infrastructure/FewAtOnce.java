package com.weddingapp.accounts.infrastructure;

import java.util.concurrent.Semaphore;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Lets only a few passwords be hashed at once, and the others wait. Otherwise many logins together use up all memory. */
class FewAtOnce implements PasswordEncoder {

	private final PasswordEncoder encoder;
	private final Semaphore places;

	FewAtOnce(PasswordEncoder encoder, int most) {
		this.encoder = encoder;
		this.places = new Semaphore(most, true);
	}

	@Override
	public @Nullable String encode(@Nullable CharSequence password) {
		return inTurn(() -> encoder.encode(password));
	}

	@Override
	public boolean matches(@Nullable CharSequence password, @Nullable String hash) {
		return inTurn(() -> encoder.matches(password, hash));
	}

	private <T> T inTurn(Supplier<T> work) {
		places.acquireUninterruptibly();
		try {
			return work.get();
		} finally {
			places.release();
		}
	}
}
