package com.weddingapp.notification.domain;

import com.weddingapp.notification.Template;
import java.util.Locale;
import java.util.Map;

/**
 * The words of emails and SMS in every language. The only things ever filled in are a link and a one-time code, so
 * nothing about a partner can slip in.
 */
public final class MessageTexts {

	private final Map<Locale, Map<String, Map<String, String>>> languages;
	private final String site;

	/**
	 * @param languages for each language, the parts of each message, such as {@code NEW_ACCESS_REQUEST} and {@code sms}
	 * @param site address of the website, without a slash at the end
	 */
	public MessageTexts(Map<Locale, Map<String, Map<String, String>>> languages, String site) {
		this.languages = languages;
		this.site = site;
	}

	public record Email(String subject, String text) {
	}

	public boolean exist(Locale language) {
		return languages.containsKey(language);
	}

	public Email email(Template template, Locale language) {
		return new Email(text(template.name(), "subject", language),
				withLink(text(template.name(), "email", language), template.path()));
	}

	public String sms(Template template, Locale language) {
		return withLink(text(template.name(), "sms", language), template.path());
	}

	public String codeSms(String code, Locale language) {
		return text("ONE_TIME_CODE", "sms", language).replace("{{code}}", code);
	}

	public Email codeEmail(String code, Locale language) {
		return new Email(text("ONE_TIME_CODE", "subject", language),
				text("ONE_TIME_CODE", "email", language).replace("{{code}}", code));
	}

	public String alreadyRegisteredSms(Locale language) {
		return withLink(text("ALREADY_REGISTERED", "sms", language), "/log-in");
	}

	public String noAccountSms(Locale language) {
		return withLink(text("NO_ACCOUNT", "sms", language), "/sign-up");
	}

	public String candidateSms(String path, Locale language) {
		return withLink(text("CANDIDATE_CONFIRMATION", "sms", language), path);
	}

	private String text(String message, String part, Locale language) {
		if (!exist(language)) {
			throw new IllegalArgumentException("No texts in the language " + language.toLanguageTag());
		}
		return languages.get(language).get(message).get(part);
	}

	private String withLink(String text, String path) {
		return text.replace("{{link}}", site + path);
	}
}
