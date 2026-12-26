package com.weddingapp.notification.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.weddingapp.notification.domain.SmsSender;
import com.weddingapp.shared.PhoneNumber;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.MailSender;
import tools.jackson.databind.json.JsonMapper;

/** 00-foundation.md, sections 8 and 10. */
@ExtendWith(OutputCaptureExtension.class)
class SmsSenderTest {

	private final ApplicationContextRunner application = new ApplicationContextRunner()
		.withUserConfiguration(NotificationConfiguration.class)
		.withBean(JsonMapper.class, JsonMapper::shared)
		.withBean(MailSender.class, () -> mock(MailSender.class))
		.withPropertyValues("notification.site=https://wedding.test", "notification.email-from=no-reply@wedding.test");

	@Test
	void developerReadsEachSmsInTheLog(CapturedOutput log) {
		application.withPropertyValues("spring.profiles.active=local").run(context ->
				context.getBean(SmsSender.class).send(new PhoneNumber("+94771234567"), "Your code is 123456"));

		assertThat(log).contains("SMS to +94771234567: Your code is 123456");
	}

	/** Real phone numbers and codes must never be in a log. */
	@Test
	void logOnlySenderExistsOnlyForDevelopers() {
		application.run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(SmsSender.class));
	}
}
