package com.weddingapp.accounts.web;

import jakarta.servlet.http.HttpServletRequest;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.HexFormat;

/** Where a request comes from, for limits. */
final class NetworkAddress {

	private static final int HOME_NETWORK_BYTES = 8;

	private NetworkAddress() {
	}

	static String of(HttpServletRequest request) {
		return of(request.getRemoteAddr());
	}

	/** With IPv6 every home has billions of addresses, so only the first half counts, which is the same for all of them. */
	static String of(String address) {
		try {
			InetAddress parsed = InetAddress.getByName(address); // asks no name server, because this is never a name
			return parsed instanceof Inet6Address
					? HexFormat.of().formatHex(Arrays.copyOf(parsed.getAddress(), HOME_NETWORK_BYTES))
					: parsed.getHostAddress();
		} catch (UnknownHostException ex) {
			throw new IllegalArgumentException("Not a network address", ex);
		}
	}
}
