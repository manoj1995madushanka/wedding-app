package com.weddingapp.notification.infrastructure;

import com.weddingapp.notification.domain.EmailSender;
import com.weddingapp.notification.domain.MessageTexts;
import com.weddingapp.notification.domain.SmsSender;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.mail.MailSender;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(NotificationProperties.class)
class NotificationConfiguration {

	/** Each folder in {@code resources/i18n} is a language. To add one, add a folder: nothing else lists them. */
	@Bean
	MessageTexts messageTexts(NotificationProperties settings, ResourcePatternResolver files, JsonMapper json)
			throws IOException {
		Map<Locale, Map<String, Map<String, String>>> languages = new HashMap<>();
		for (Resource file : files.getResources("classpath:i18n/*/notification.json")) {
			String[] path = file.getURL().getPath().split("/");
			try (InputStream content = file.getInputStream()) {
				languages.put(Locale.forLanguageTag(path[path.length - 2]), json.readValue(content, new TypeReference<>() {
				}));
			}
		}
		return new MessageTexts(languages, settings.site());
	}

	@Bean
	EmailSender emailSender(NotificationProperties settings, MailSender mail) {
		return new SmtpEmailSender(mail, settings.emailFrom());
	}

	/** Without the "local" profile there is no sender, and the application does not start until one is built. */
	@Bean
	@Profile("local")
	SmsSender smsSender() {
		return new LogSmsSender();
	}
}
