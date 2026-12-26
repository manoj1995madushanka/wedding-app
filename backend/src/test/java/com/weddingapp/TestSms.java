package com.weddingapp;

import com.weddingapp.notification.domain.SmsSender;
import com.weddingapp.shared.PhoneNumber;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/** Takes the place of the SMS company, and keeps what would have been sent. */
public class TestSms implements SmsSender {

	private record Sms(PhoneNumber to, String text) {
	}

	private final List<Sms> sent = new CopyOnWriteArrayList<>();
	private final AtomicInteger failures = new AtomicInteger();

	@Override
	public void send(PhoneNumber to, String text) {
		if (failures.getAndUpdate(left -> Math.max(0, left - 1)) > 0) {
			throw new IllegalStateException("SMS failed on purpose");
		}
		sent.add(new Sms(to, text));
	}

	public List<String> sentTo(PhoneNumber phone) {
		return sent.stream().filter(sms -> sms.to().equals(phone)).map(Sms::text).toList();
	}

	public void failNext(int count) {
		failures.set(count);
	}
}
