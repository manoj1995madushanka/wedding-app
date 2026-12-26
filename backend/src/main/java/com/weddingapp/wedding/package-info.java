/**
 * Shared weddings and their budgets. See docs/specs/05-wedding-budget.md.
 */
@ApplicationModule(
		displayName = "Wedding",
		allowedDependencies = {
				"shared", "shared :: *",
				"notification", "notification :: *",
				"media", "media :: *",
				"accounts", "accounts :: *",
				"marketplace", "marketplace :: *"
		})
package com.weddingapp.wedding;

import org.springframework.modulith.ApplicationModule;
