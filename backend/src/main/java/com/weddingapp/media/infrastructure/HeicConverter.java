package com.weddingapp.media.infrastructure;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.FileSystemUtils;

/**
 * Reads HEIC, the format iPhones save, with the program {@code heif-convert} from libheif. No Java library reads it well.
 *
 * <p>The program has had many security holes, and it gets files from strangers. So it runs apart from this application,
 * for a limited time, and sees none of our settings. Keep it up to date on the server.
 */
class HeicConverter {

	private static final Logger log = LoggerFactory.getLogger(HeicConverter.class);

	/**
	 * The start of the box with the width and height of one picture: its length, its name and its version
	 * (ISO/IEC 23008-12, section 6.5.3). The name alone also turns up by chance in a compressed picture.
	 */
	private static final String SIZE_BOX = "\0\0\0\24ispe\0\0\0\0";

	private final String program;
	private final Duration longest;

	HeicConverter(String program, Duration longest) {
		this.program = program;
		this.longest = longest;
	}

	record Size(long width, long height) {
	}

	/** What the file claims about each picture in it. The numbers can be wrong, and larger than any real picture. */
	static List<Size> sizes(byte[] heic) {
		String text = new String(heic, StandardCharsets.ISO_8859_1);
		ByteBuffer numbers = ByteBuffer.wrap(heic);
		List<Size> sizes = new ArrayList<>();
		for (int box = text.indexOf(SIZE_BOX); box >= 0 && box + 20 <= heic.length; box = text.indexOf(SIZE_BOX, box + 20)) {
			sizes.add(new Size(Integer.toUnsignedLong(numbers.getInt(box + 12)), Integer.toUnsignedLong(numbers.getInt(box + 16))));
		}
		return sizes;
	}

	/**
	 * Returns the first picture as an upright JPEG, or nothing if the file is damaged. The JPEG still has the metadata.
	 *
	 * @throws IOException if the program is not installed
	 */
	Optional<byte[]> toJpeg(byte[] heic) throws IOException {
		Path folder = Files.createTempDirectory("heic");
		try {
			Path input = Files.write(folder.resolve("photo.heic"), heic);
			ProcessBuilder command = new ProcessBuilder(program, "-q", "95", input.toString(), folder.resolve("photo.jpg").toString())
				.redirectErrorStream(true)
				.redirectOutput(ProcessBuilder.Redirect.DISCARD);
			command.environment().clear();
			if (!succeeds(command.start())) {
				return Optional.empty();
			}
			// A file with several pictures, such as a spatial photo, becomes photo-1.jpg, photo-2.jpg and so on.
			Path only = folder.resolve("photo.jpg");
			return Optional.of(Files.readAllBytes(Files.exists(only) ? only : folder.resolve("photo-1.jpg")));
		} finally {
			FileSystemUtils.deleteRecursively(folder);
		}
	}

	private boolean succeeds(Process process) {
		try {
			if (process.waitFor(longest.toMillis(), TimeUnit.MILLISECONDS)) {
				return process.exitValue() == 0;
			}
			log.warn("Stopped {} after {}", program, longest);
			return false;
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			return false;
		} finally {
			process.destroyForcibly().onExit().join(); // it must not write to the folder while that is deleted
		}
	}
}
