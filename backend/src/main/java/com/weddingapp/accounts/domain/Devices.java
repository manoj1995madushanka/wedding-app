package com.weddingapp.accounts.domain;

import com.weddingapp.shared.AccountId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** The tokens are secrets that only the browser keeps, in its cookies. Here they are saved as hashes. */
public interface Devices {

	/** @param deviceToken several accounts can share a browser, so this alone does not name one device */
	Optional<Device> find(AccountId account, String deviceToken);

	/** Finds the device only while its session lasts. */
	Optional<Device> findLoggedIn(String sessionToken, Instant now);

	/** Newest login first. */
	List<Device> listLoggedIn(AccountId account, Instant now);

	/** Adds the device, or replaces the one with the same id. It is logged in from now on, without a second factor. */
	void saveLoggedIn(Device device, String deviceToken, String sessionToken);

	/** Every account in this browser stays known there, but only with the new token. */
	void replaceToken(String oldDeviceToken, String newDeviceToken);

	/** Opens the administrator pages in the current session of this device. */
	void saveSecondFactor(DeviceId id, Instant time);

	/** Closes the administrator pages in every session of this account. The sessions go on. */
	void removeSecondFactors(AccountId account);

	/** The device stays known. Does nothing if there is no such session. */
	void endSession(String sessionToken);

	/** Ends its session too. @return false if this account has no such device */
	boolean remove(AccountId account, DeviceId id);

	void removeAll(AccountId account);

	void removeLoggedInBefore(Instant time);
}
