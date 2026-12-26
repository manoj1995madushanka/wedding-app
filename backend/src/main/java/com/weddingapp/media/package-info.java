/**
 * Private file storage and image processing. See docs/specs/00-foundation.md, section 7.
 */
@ApplicationModule(
		displayName = "Media",
		allowedDependencies = {
				"shared", "shared :: *"
		})
package com.weddingapp.media;

import org.springframework.modulith.ApplicationModule;
