package com.weddingapp;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.web.context.WebApplicationContext;

/** ACC-16 in docs/specs/01-accounts.md. What the command itself does is in {@code AdministratorsTest}. */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class AdministratorCommandStartTest {

	@Autowired
	Environment settings;

	@Test
	void acc16_theCommandRunsBesideTheWebsiteAndLeavesItsJobsAlone(CapturedOutput output) {
		String[] database = Stream.of("url", "username", "password")
			.map(name -> "--spring.datasource." + name + "=" + settings.getProperty("spring.datasource." + name))
			.toArray(String[]::new);

		ConfigurableApplicationContext command = WeddingApplication.runCommand(Stream.concat(Stream.of(database),
				Stream.of("--spring.profiles.active=local", "--administrator=add", "--phone=+94770000000", "--reason=A test"))
			.toArray(String[]::new));

		assertThat(output).contains("No account has this phone number");
		assertThat(command).isNotInstanceOf(WebApplicationContext.class);
		assertThat(command.getBeansOfType(ScheduledTaskHolder.class)).isEmpty();
		assertThat(SpringApplication.exit(command)).isOne();
	}
}
