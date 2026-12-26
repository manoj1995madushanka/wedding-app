package com.weddingapp.shared;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import com.weddingapp.shared.DomainException.Kind;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DomainExceptionTest {

	@ParameterizedTest
	@ValueSource(strings = {"SLOT_TAKEN", "EXPIRED", "PLAN_2_ENDED"})
	void acceptsStableCodes(String code) {
		assertThatNoException().isThrownBy(() -> new DomainException(Kind.CONFLICT, code));
	}

	@ParameterizedTest
	@ValueSource(strings = {"", "slot_taken", "Slot taken", "SLOT-TAKEN", "SLOT_", "_SLOT"})
	void refusesTextMeantForPeople(String code) {
		assertThatIllegalArgumentException().isThrownBy(() -> new DomainException(Kind.CONFLICT, code));
	}
}
