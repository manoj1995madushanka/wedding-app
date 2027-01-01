package com.weddingapp.notification;

import static com.weddingapp.notification.Template.Channel.EMAIL;
import static com.weddingapp.notification.Template.Channel.SMS;

import java.util.Set;

/**
 * Every message an account can get. The app always shows it, and translates the name and values itself. Texts for email
 * and SMS are in {@code resources/i18n}, under the same name.
 *
 * <p>The database keeps the name, so do not rename these.
 */
public enum Template {

	/** Somebody asks for Contact Details, photos or the Horoscope. */
	NEW_ACCESS_REQUEST("/requests", EMAIL, SMS),

	/** The ZIP that somebody asked for with "Download my data" can be opened. */
	DATA_EXPORT_READY("/settings", EMAIL),

	/** Warns the owner, in case somebody else did it. */
	ACCOUNT_DELETION_REQUESTED("/log-in", EMAIL);

	private final String path;
	private final Set<Channel> channels;

	/** @param path the page that the link in an email or SMS opens */
	Template(String path, Channel... channels) {
		this.path = path;
		this.channels = Set.of(channels);
	}

	public String path() {
		return path;
	}

	public boolean uses(Channel channel) {
		return channels.contains(channel);
	}

	/** An SMS costs money, so think twice. Each account gets at most one a day for each template. */
	public enum Channel {
		EMAIL, SMS
	}
}
