package com.weddingapp.media.domain;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** What people may upload. The first bytes of a file show what it really is, whatever its name says. */
public enum UploadFormat {
	JPEG("\u00ff\u00d8\u00ff"),
	PNG("\u0089PNG\r\n\u001a\n"),
	WEBP("RIFF.{4}WEBP"),
	/** AVIF and MP4 files look alike, but name another type after "ftyp". */
	HEIC(".{4}ftyp(hei[cxms]|mif1.{4}(.{4})*hei[cxms])"),
	PDF("%PDF-");

	private static final int LONGEST_START = 64;

	private final Pattern start;

	UploadFormat(String start) {
		this.start = Pattern.compile(start, Pattern.DOTALL);
	}

	public static Optional<UploadFormat> of(byte[] file) {
		// This character set turns each byte into the character with the same number.
		String text = new String(file, 0, Math.min(file.length, LONGEST_START), StandardCharsets.ISO_8859_1);
		return Stream.of(values()).filter(format -> format.start.matcher(text).lookingAt()).findFirst();
	}
}
