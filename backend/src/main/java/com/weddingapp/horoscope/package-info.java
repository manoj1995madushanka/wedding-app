/**
 * Birth charts, porondam rules, match reports and astrologers. See docs/specs/04-horoscope.md.
 */
@ApplicationModule(
		displayName = "Horoscope",
		allowedDependencies = {
				"shared", "shared :: *",
				"notification", "notification :: *",
				"media", "media :: *",
				"accounts", "accounts :: *"
		})
package com.weddingapp.horoscope;

import org.springframework.modulith.ApplicationModule;
