package com.weddingapp.notification.infrastructure;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param site address of the website for links in emails and SMS, such as {@code https://example.com}
 * @param emailFrom address that emails come from
 */
@Validated
@ConfigurationProperties("notification")
record NotificationProperties(@NotNull @Pattern(regexp = "https?://[^/]+") String site,
		@NotNull @Email String emailFrom) {
}
