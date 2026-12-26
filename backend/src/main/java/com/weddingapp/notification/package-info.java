/**
 * In-app, email and SMS messages. See docs/specs/00-foundation.md, section 8.
 */
@ApplicationModule(
		displayName = "Notification",
		allowedDependencies = {
				"shared", "shared :: *"
		})
package com.weddingapp.notification;

import org.springframework.modulith.ApplicationModule;
