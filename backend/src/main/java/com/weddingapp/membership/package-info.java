/**
 * Plans, orders, payments and membership periods. See docs/specs/03-membership.md.
 */
@ApplicationModule(
		displayName = "Membership",
		allowedDependencies = {
				"shared", "shared :: *",
				"notification", "notification :: *",
				"media", "media :: *",
				"accounts", "accounts :: *"
		})
package com.weddingapp.membership;

import org.springframework.modulith.ApplicationModule;
