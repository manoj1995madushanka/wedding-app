package com.weddingapp.media.infrastructure;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * @param folder where files are kept
 * @param linkKey secret text of at least 32 characters. Links made with one key do not open with another
 * @param heicProgram name or path of {@code heif-convert}
 */
@Validated
@ConfigurationProperties("media")
record MediaProperties(@NotNull Path folder, @NotNull @Size(min = 32) String linkKey,
		@DefaultValue("heif-convert") String heicProgram) {
}
