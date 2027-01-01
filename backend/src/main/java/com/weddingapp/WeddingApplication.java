package com.weddingapp;

import java.util.stream.Stream;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.boot.Banner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.modulith.Modulithic;
import org.springframework.scheduling.config.TaskManagementConfigUtils;

/**
 * Excludes the default user because Spring Boot would otherwise create one and print its password in the log.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@Modulithic(systemName = "Wedding Platform", sharedModules = "shared")
public class WeddingApplication {

	public static void main(String[] args) {
		if (new DefaultApplicationArguments(args).containsOption("administrator")) {
			System.exit(SpringApplication.exit(runCommand(args)));
		}
		SpringApplication.run(WeddingApplication.class, args);
	}

	/**
	 * Runs {@code AdministratorCommand} and nothing else. The website usually runs beside it, so this opens no port and
	 * leaves the scheduled jobs and unfinished events alone. Lazy means that it creates only what the command needs.
	 */
	static ConfigurableApplicationContext runCommand(String... args) {
		SpringApplication command = new SpringApplication(WeddingApplication.class);
		command.setWebApplicationType(WebApplicationType.NONE);
		command.setBannerMode(Banner.Mode.OFF);
		command.setLazyInitialization(true);
		// Without this one, nobody reads @Scheduled.
		command.addInitializers(context -> context.addBeanFactoryPostProcessor(beans -> ((BeanDefinitionRegistry) beans)
			.removeBeanDefinition(TaskManagementConfigUtils.SCHEDULED_ANNOTATION_PROCESSOR_BEAN_NAME)));
		String[] settings = {"--spring.modulith.events.republish-outstanding-events-on-restart=false",
				"--logging.level.root=warn"};
		return command.run(Stream.concat(Stream.of(args), Stream.of(settings)).toArray(String[]::new));
	}
}
