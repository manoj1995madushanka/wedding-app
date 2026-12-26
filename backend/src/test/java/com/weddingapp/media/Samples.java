package com.weddingapp.media;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

/** The files in {@code src/test/resources/media}, made by {@code make-samples.py}. None is anybody's real photo. */
public final class Samples {

	private Samples() {
	}

	public static byte[] read(String name) {
		try (InputStream file = Samples.class.getResourceAsStream("/media/" + name)) {
			return file.readAllBytes();
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}
}
