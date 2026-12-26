package com.weddingapp.media.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.weddingapp.media.Samples;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** 00-foundation.md, section 7: "Check the real file content, not the extension". */
class UploadFormatTest {

	@ParameterizedTest
	@CsvSource({"gps.jpg,JPEG", "transparent.png,PNG", "turned.webp,WEBP", "transparent.webp,WEBP", "iphone.heic,HEIC",
			"two-pictures.heic,HEIC", "document.pdf,PDF"})
	void knowsEveryAcceptedFormat(String file, UploadFormat format) {
		assertThat(UploadFormat.of(Samples.read(file))).contains(format);
	}

	/** Some programs write the general type first and "heic" only in the list after it. */
	@ParameterizedTest
	@ValueSource(strings = {"\0\0\0\30ftypmif1\0\0\0\0mif1heic", "\0\0\0\30ftypheix\0\0\0\0mif1heix"})
	void knowsOtherWaysToWriteHeic(String start) {
		assertThat(UploadFormat.of(bytes(start))).contains(UploadFormat.HEIC);
	}

	@ParameterizedTest
	@ValueSource(strings = {"not-accepted.gif", "not-accepted.tiff", "make-samples.py"})
	void refusesOtherFiles(String file) {
		assertThat(UploadFormat.of(Samples.read(file))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = {"", "\u00ff\u00d8", "<html><script>alert(1)</script>", "<svg xmlns='http://www.w3.org/2000/svg'/>",
			" %PDF-1.7", "<!-- %PDF-1.7", "RIFF\0\0\0\0WAVE", "\0\0\0\34ftypavif\0\0\0\0avifmif1miaf",
			"\0\0\0\34ftypmif1\0\0\0\0mif1avifmiaf", "\0\0\0\30ftypisom\0\0\0\0isommp42"})
	void refusesFilesThatOnlyLookSimilar(String start) {
		assertThat(UploadFormat.of(bytes(start))).isEmpty();
	}

	private static byte[] bytes(String text) {
		return text.getBytes(StandardCharsets.ISO_8859_1);
	}
}
