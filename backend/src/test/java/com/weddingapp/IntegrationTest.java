package com.weddingapp;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;

/** Starts the whole application on a free port with a real database and mail server. Time and scheduled jobs wait for the test. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
		properties = {
				"encryption.key=b25seS1mb3ItdGVzdHMtb25seS1mb3ItdGVzdHMtMzI=",
				"media.folder=target/test-files", "media.link-key=only-for-tests-only-for-tests-only",
				"notification.site=https://wedding.test", "notification.email-from=no-reply@wedding.test",
				"spring.mail.host=replaced-by-TestMail", // Spring Boot looks for it before TestMail starts
				"spring.mail.properties[mail.smtp.starttls.required]=false"})
@AutoConfigureRestTestClient
@Import({TestDatabase.class, TestMail.class, TestSms.class, TestClock.class, ScheduledJobs.class})
public @interface IntegrationTest {
}
