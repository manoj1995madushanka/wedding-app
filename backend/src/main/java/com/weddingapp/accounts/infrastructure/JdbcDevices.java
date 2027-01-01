package com.weddingapp.accounts.infrastructure;

import com.weddingapp.accounts.domain.Device;
import com.weddingapp.accounts.domain.DeviceId;
import com.weddingapp.accounts.domain.Devices;
import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.KeyedHash;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcDevices implements Devices {

	private final JdbcClient jdbc;
	private final KeyedHash hashes;
	private final Clock clock;

	JdbcDevices(JdbcClient jdbc, KeyedHash hashes, Clock clock) {
		this.jdbc = jdbc;
		this.hashes = hashes;
		this.clock = clock;
	}

	@Override
	public Optional<Device> find(AccountId account, String deviceToken) {
		return jdbc.sql("SELECT * FROM accounts.device WHERE account_id = :account AND token_hash = :token")
			.param("account", account.value())
			.param("token", deviceHash(deviceToken))
			.query(JdbcDevices::read)
			.optional();
	}

	@Override
	public Optional<Device> findLoggedIn(String sessionToken, Instant now) {
		return jdbc.sql("SELECT * FROM accounts.device WHERE session_hash = :session AND logged_in_at > :oldest")
			.param("session", sessionHash(sessionToken))
			.param("oldest", oldestLogin(now))
			.query(JdbcDevices::read)
			.optional();
	}

	@Override
	public List<Device> listLoggedIn(AccountId account, Instant now) {
		return jdbc.sql("""
				SELECT * FROM accounts.device
				WHERE account_id = :account AND session_hash IS NOT NULL AND logged_in_at > :oldest
				ORDER BY logged_in_at DESC, id DESC""")
			.param("account", account.value())
			.param("oldest", oldestLogin(now))
			.query(JdbcDevices::read)
			.list();
	}

	@Override
	public void saveLoggedIn(Device device, String deviceToken, String sessionToken) {
		jdbc.sql("""
				INSERT INTO accounts.device
				  (id, account_id, token_hash, session_hash, browser, system, logged_in_at, created_at, updated_at)
				VALUES (:id, :account, :token, :session, :browser, :system, :loggedIn, :now, :now)
				ON CONFLICT (id) DO UPDATE SET token_hash = :token, session_hash = :session, browser = :browser,
				  system = :system, logged_in_at = :loggedIn, second_factor_at = NULL, updated_at = :now""")
			.param("id", device.id().value())
			.param("account", device.account().value())
			.param("token", deviceHash(deviceToken))
			.param("session", sessionHash(sessionToken))
			.param("browser", device.browser())
			.param("system", device.system())
			.param("loggedIn", Tries.utc(device.loggedInAt()))
			.param("now", OffsetDateTime.now(clock))
			.update();
	}

	@Override
	public void replaceToken(String oldDeviceToken, String newDeviceToken) {
		jdbc.sql("UPDATE accounts.device SET token_hash = :new, updated_at = :now WHERE token_hash = :old")
			.param("old", deviceHash(oldDeviceToken))
			.param("new", deviceHash(newDeviceToken))
			.param("now", OffsetDateTime.now(clock))
			.update();
	}

	@Override
	public void saveSecondFactor(DeviceId id, Instant time) {
		jdbc.sql("UPDATE accounts.device SET second_factor_at = :time, updated_at = :now WHERE id = :id")
			.param("id", id.value())
			.param("time", Tries.utc(time))
			.param("now", OffsetDateTime.now(clock))
			.update();
	}

	@Override
	public void removeSecondFactors(AccountId account) {
		jdbc.sql("UPDATE accounts.device SET second_factor_at = NULL, updated_at = :now WHERE account_id = :account")
			.param("account", account.value())
			.param("now", OffsetDateTime.now(clock))
			.update();
	}

	@Override
	public void endSession(String sessionToken) {
		jdbc.sql("UPDATE accounts.device SET session_hash = NULL, updated_at = :now WHERE session_hash = :session")
			.param("session", sessionHash(sessionToken))
			.param("now", OffsetDateTime.now(clock))
			.update();
	}

	@Override
	public boolean remove(AccountId account, DeviceId id) {
		return jdbc.sql("DELETE FROM accounts.device WHERE account_id = :account AND id = :id")
			.param("account", account.value())
			.param("id", id.value())
			.update() == 1;
	}

	@Override
	public void removeAll(AccountId account) {
		jdbc.sql("DELETE FROM accounts.device WHERE account_id = :account").param("account", account.value()).update();
	}

	@Override
	public void removeLoggedInBefore(Instant time) {
		jdbc.sql("DELETE FROM accounts.device WHERE logged_in_at < :time").param("time", Tries.utc(time)).update();
	}

	private static Device read(ResultSet row, int number) throws SQLException {
		OffsetDateTime secondFactor = row.getObject("second_factor_at", OffsetDateTime.class);
		return new Device(new DeviceId(row.getObject("id", UUID.class)),
				new AccountId(row.getObject("account_id", UUID.class)), row.getString("browser"), row.getString("system"),
				row.getObject("logged_in_at", OffsetDateTime.class).toInstant(),
				secondFactor == null ? null : secondFactor.toInstant());
	}

	private static OffsetDateTime oldestLogin(Instant now) {
		return Tries.utc(now.minus(Device.SESSION_LIFETIME));
	}

	private byte[] deviceHash(String token) {
		return hashes.of("device", token);
	}

	private byte[] sessionHash(String token) {
		return hashes.of("session", token);
	}
}
