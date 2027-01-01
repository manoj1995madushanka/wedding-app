package com.weddingapp.accounts.web;

import com.weddingapp.accounts.domain.Device;
import com.weddingapp.accounts.domain.DeviceId;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * One line in the list of devices where a person is logged in.
 *
 * @param current whether the person looks at the list on this one
 */
record MyDevice(DeviceId id, @Nullable String browser, @Nullable String system, Instant loggedInAt, boolean current) {

	static MyDevice of(Device device, @Nullable DeviceId current) {
		return new MyDevice(device.id(), device.browser(), device.system(), device.loggedInAt(), device.id().equals(current));
	}
}
