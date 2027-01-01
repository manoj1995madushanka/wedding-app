package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.Device;
import com.weddingapp.accounts.domain.Devices;
import java.time.Clock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Deletes devices that are not known any more. */
@Component
class DeleteOldDevices {

	private final Devices devices;
	private final Clock clock;

	DeleteOldDevices(Devices devices, Clock clock) {
		this.devices = devices;
		this.clock = clock;
	}

	@Scheduled(cron = "0 45 * * * *")
	void run() {
		devices.removeLoggedInBefore(clock.instant().minus(Device.KNOWN_FOR));
	}
}
