package com.weddingapp.accounts.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NetworkAddressTest {

	@Test
	void eachIpv4AddressCountsAlone() {
		assertThat(NetworkAddress.of("203.0.113.7")).isEqualTo("203.0.113.7").isNotEqualTo(NetworkAddress.of("203.0.113.8"));
		assertThat(NetworkAddress.of("::ffff:203.0.113.7")).isEqualTo("203.0.113.7");
	}

	/** Otherwise one person could use a new address for every try. */
	@Test
	void allIpv6AddressesOfOneHomeCountTogether() {
		assertThat(NetworkAddress.of("2001:db8:1:2::7"))
			.isEqualTo(NetworkAddress.of("2001:db8:1:2:ffff:ffff:ffff:ffff"))
			.isNotEqualTo(NetworkAddress.of("2001:db8:1:3::7"));
	}
}
