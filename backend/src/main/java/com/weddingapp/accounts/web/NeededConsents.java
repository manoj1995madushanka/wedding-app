package com.weddingapp.accounts.web;

import com.weddingapp.accounts.domain.ConsentPurpose;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** The list contains every consent without which nobody can have an account. */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = NeededConsents.Validator.class)
@interface NeededConsents {

	String message() default "A consent is missing";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

	class Validator implements ConstraintValidator<NeededConsents, List<AuthController.Consent>> {

		@Override
		public boolean isValid(List<AuthController.Consent> consents, ConstraintValidatorContext context) {
			if (consents == null) {
				return true; // @NotNull reports that
			}
			Set<ConsentPurpose> given = consents.stream().filter(Objects::nonNull).map(AuthController.Consent::purpose)
				.collect(Collectors.toSet());
			return Arrays.stream(ConsentPurpose.values()).filter(ConsentPurpose::isNeededForAccount).allMatch(given::contains);
		}
	}
}
