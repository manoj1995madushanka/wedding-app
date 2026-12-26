/**
 * Partner profiles, search and access requests. See docs/specs/02-find-partner.md.
 */
@ApplicationModule(
		displayName = "Matrimony",
		allowedDependencies = {
				"shared", "shared :: *",
				"notification", "notification :: *",
				"media", "media :: *",
				"accounts", "accounts :: *",
				"membership", "membership :: *",
				"horoscope", "horoscope :: *"
		})
package com.weddingapp.matrimony;

import org.springframework.modulith.ApplicationModule;
