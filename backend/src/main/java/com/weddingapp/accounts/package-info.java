/**
 * Login, roles, consent records, data export and deletion. See docs/specs/01-accounts.md.
 */
@ApplicationModule(
		displayName = "Accounts",
		allowedDependencies = {
				"shared", "shared :: *",
				"notification", "notification :: *",
				"media", "media :: *"
		})
package com.weddingapp.accounts;

import org.springframework.modulith.ApplicationModule;
