/**
 * Vendors, listings, enquiries, quotes, bookings and reviews. See docs/specs/06-vendor-marketplace.md.
 */
@ApplicationModule(
		displayName = "Marketplace",
		allowedDependencies = {
				"shared", "shared :: *",
				"notification", "notification :: *",
				"media", "media :: *",
				"accounts", "accounts :: *"
		})
package com.weddingapp.marketplace;

import org.springframework.modulith.ApplicationModule;
