package com.weddingapp.media.infrastructure;

import com.weddingapp.media.domain.FileStorage;
import com.weddingapp.media.domain.LinkSigner;
import com.weddingapp.media.domain.PhotoProcessor;
import java.time.Clock;
import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(MediaProperties.class)
class MediaConfiguration {

	@Bean
	PhotoProcessor photoProcessor(MediaProperties settings) {
		return new ImageIoPhotoProcessor(new HeicConverter(settings.heicProgram(), Duration.ofSeconds(30)),
				Duration.ofSeconds(20));
	}

	@Bean
	FileStorage fileStorage(MediaProperties settings) {
		return new LocalFolderStorage(settings.folder());
	}

	@Bean
	LinkSigner linkSigner(MediaProperties settings, Clock clock) {
		return new LinkSigner(settings.linkKey(), clock);
	}
}
