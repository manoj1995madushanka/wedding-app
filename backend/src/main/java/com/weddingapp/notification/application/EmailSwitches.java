package com.weddingapp.notification.application;

import com.weddingapp.notification.Template;
import com.weddingapp.notification.Template.Channel;
import com.weddingapp.notification.domain.Recipients;
import com.weddingapp.shared.AccountId;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Lets a person choose which emails they get. Every email is on until the person switches it off. */
@Component
public class EmailSwitches {

	private final Recipients recipients;

	EmailSwitches(Recipients recipients) {
		this.recipients = recipients;
	}

	public record EmailSwitch(Template template, boolean on) {
	}

	/** One for each message that goes out by email. */
	public List<EmailSwitch> list(AccountId account) {
		return Stream.of(Template.values()).filter(template -> template.uses(Channel.EMAIL))
			.map(template -> new EmailSwitch(template, recipients.wantsEmail(account, template)))
			.toList();
	}

	@Transactional
	public void turn(AccountId account, Template template, boolean on) {
		recipients.switchEmail(account, template, on);
	}
}
