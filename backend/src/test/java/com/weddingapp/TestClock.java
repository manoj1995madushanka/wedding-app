package com.weddingapp;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.springframework.context.annotation.Primary;

/** Takes the place of the real clock, and stands still until a test moves it. */
@Primary
public class TestClock extends Clock {

	private volatile Instant now = Instant.parse("2027-01-15T04:30:00Z");

	public void set(Instant time) {
		now = time;
	}

	public void advance(Duration time) {
		now = now.plus(time);
	}

	@Override
	public Instant instant() {
		return now;
	}

	@Override
	public ZoneId getZone() {
		return ZoneOffset.UTC;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		throw new UnsupportedOperationException();
	}
}
