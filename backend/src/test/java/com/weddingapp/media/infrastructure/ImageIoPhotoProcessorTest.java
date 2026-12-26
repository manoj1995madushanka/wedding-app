package com.weddingapp.media.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.awaitility.Awaitility.await;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.metadata.Directory;
import com.drew.metadata.exif.GpsDirectory;
import com.weddingapp.media.PhotoSize;
import com.weddingapp.media.Samples;
import com.weddingapp.media.domain.UploadFormat;
import com.weddingapp.shared.DomainException;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.StreamSupport;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** 00-foundation.md, section 7. The HEIC tests need {@code heif-convert}, see README.md. */
class ImageIoPhotoProcessorTest {

	/** The corners of every sample when it is upright: top left, top right, bottom left, bottom right. */
	private static final List<Color> UPRIGHT = List.of(new Color(0xdc1e1e), new Color(0x1eb41e), new Color(0x1e1edc),
			new Color(0xe6dc1e));

	private final ImageIoPhotoProcessor processor = with("heif-convert", Duration.ofSeconds(30));

	@ParameterizedTest
	@ValueSource(strings = {"gps.jpg", "iphone.heic", "turned.webp", "transparent.png"})
	void removesTheGpsPositionAndAllOtherMetadata(String file) {
		byte[] photo = Samples.read(file);
		assertThat(metadata(photo)).hasAtLeastOneElementOfType(GpsDirectory.class);
		assertThat(photo).asString(StandardCharsets.ISO_8859_1).contains("SecretCamera", "SecretOwner");

		assertThat(process(photo).values()).hasSize(3).allSatisfy(saved -> {
			assertThat(metadata(saved)).extracting(Directory::getName)
				.containsExactlyInAnyOrder("JPEG", "JFIF", "Huffman", "File Type");
			assertThat(saved).asString(StandardCharsets.ISO_8859_1).doesNotContain("Secret", "Exif", "adobe");
		});
	}

	@ParameterizedTest
	@ValueSource(strings = {"orientation-1.jpg", "orientation-2.jpg", "orientation-3.jpg", "orientation-4.jpg",
			"orientation-5.jpg", "orientation-6.jpg", "orientation-7.jpg", "orientation-8.jpg", "turned.webp", "turned.png",
			"iphone.heic", "two-pictures.heic"})
	void turnsThePhotoUpright(String file) {
		assertThat(process(Samples.read(file)).values()).hasSize(3).allSatisfy(saved -> {
			BufferedImage picture = picture(saved);
			assertThat((double) picture.getWidth() / picture.getHeight()).isEqualTo(4.0 / 3);
			assertColours(picture, UPRIGHT);
		});
	}

	@ParameterizedTest // the samples are 2000, 1200 and 400 pixels wide when upright
	@CsvSource({"gps.jpg,320x240,960x720,1600x1200", "iphone.heic,320x240,960x720,1200x900",
			"turned.webp,320x240,960x720,1200x900", "orientation-6.jpg,320x240,400x300,400x300"})
	void savesThreeSizesAndNeverEnlarges(String file, String small, String medium, String large) {
		Map<PhotoSize, byte[]> saved = process(Samples.read(file));

		assertThat(size(saved.get(PhotoSize.SMALL))).isEqualTo(small);
		assertThat(size(saved.get(PhotoSize.MEDIUM))).isEqualTo(medium);
		assertThat(size(saved.get(PhotoSize.LARGE))).isEqualTo(large);
	}

	@Test
	void keepsColoursFromAPhoneWithAWideColourScreen() {
		assertColours(picture(process(Samples.read("display-p3.jpg")).get(PhotoSize.LARGE)), UPRIGHT);
	}

	@Test
	void readsPhotosForPrintAndInBlackAndWhite() {
		BufferedImage forPrint = picture(process(Samples.read("cmyk.jpg")).get(PhotoSize.LARGE));
		BufferedImage grey = picture(process(Samples.read("grey.jpg")).get(PhotoSize.LARGE));

		Color red = new Color(forPrint.getRGB(20, 20));
		assertThat(red.getRed()).isGreaterThan(2 * Math.max(red.getGreen(), red.getBlue()));
		// The usual weights for brightness: 0.299 red, 0.587 green, 0.114 blue.
		assertColours(grey, List.of(new Color(87, 87, 87), new Color(118, 118, 118), new Color(52, 52, 52),
				new Color(201, 201, 201)));
	}

	@ParameterizedTest
	@ValueSource(strings = {"transparent.png", "transparent.webp"})
	void transparentPartsBecomeWhite(String file) {
		BufferedImage picture = picture(process(Samples.read(file)).get(PhotoSize.LARGE));

		assertColours(picture, UPRIGHT);
		assertThat(new Color(picture.getRGB(200, 150))).isEqualTo(Color.WHITE);
	}

	/** A file of a few bytes can claim any size. Reading it would need the memory for all those pixels. */
	@ParameterizedTest // the last one is more than a long can count
	@CsvSource({"30000,30000", "70000,400", "400,70000", "-1,-1"})
	void refusesTooManyPixelsBeforeReadingThem(int width, int height) {
		byte[] png = Arrays.copyOf(Samples.read("transparent.png"), 1000);
		ByteBuffer.wrap(png).putInt(16, width & Integer.MAX_VALUE).putInt(20, height & Integer.MAX_VALUE);

		assertRefused(png, "PHOTO_TOO_LARGE");
		assertRefused(heicOfSize(width, height), "PHOTO_TOO_LARGE");
	}

	/** The compressed picture can contain any letters, also those that start the size. */
	@Test
	void doesNotMistakePictureDataForASize() {
		byte[] heic = Samples.read("iphone.heic");
		byte[] byChance = "ispe and any other bytes".getBytes(StandardCharsets.ISO_8859_1);
		byte[] photo = Arrays.copyOf(heic, heic.length + byChance.length);
		System.arraycopy(byChance, 0, photo, heic.length, byChance.length);

		assertThat(process(photo)).hasSize(3);
	}

	private static byte[] heicOfSize(int width, int height) {
		byte[] heic = Samples.read("iphone.heic");
		int size = new String(heic, StandardCharsets.ISO_8859_1).indexOf("\0\0\3\u0084\0\0\4\u00b0"); // 900 x 1200
		ByteBuffer.wrap(heic).putInt(size, width).putInt(size + 4, height);
		return heic;
	}

	/** 65 million pixels of 8 bytes, the most a photo can need. Reading them all would take more than 500 MB. */
	@Test
	void largestPhotoNeedsLittleMemory() throws IOException {
		byte[] photo = blankPng(6_300, 10_300);
		com.sun.management.ThreadMXBean threads = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
		long before = threads.getCurrentThreadAllocatedBytes();

		assertThat(size(process(photo).get(PhotoSize.LARGE))).isEqualTo("1600x2616");

		assertThat(threads.getCurrentThreadAllocatedBytes() - before).isLessThan(400_000_000);
	}

	/** 16 bits for each of red, green, blue and transparency. */
	private static byte[] blankPng(int width, int height) throws IOException {
		ByteArrayOutputStream pixels = new ByteArrayOutputStream();
		try (DeflaterOutputStream compressed = new DeflaterOutputStream(pixels)) {
			byte[] row = new byte[1 + 8 * width];
			for (int y = 0; y < height; y++) {
				compressed.write(row);
			}
		}
		ByteArrayOutputStream png = new ByteArrayOutputStream();
		png.write("\u0089PNG\r\n\u001a\n".getBytes(StandardCharsets.ISO_8859_1));
		writeChunk(png, "IHDR", ByteBuffer.allocate(13).putInt(width).putInt(height).put((byte) 16).put((byte) 6).array());
		writeChunk(png, "IDAT", pixels.toByteArray());
		writeChunk(png, "IEND", new byte[0]);
		return png.toByteArray();
	}

	private static void writeChunk(ByteArrayOutputStream png, String type, byte[] content) throws IOException {
		CRC32 check = new CRC32();
		check.update(type.getBytes(StandardCharsets.US_ASCII));
		check.update(content);
		DataOutputStream output = new DataOutputStream(png);
		output.writeInt(content.length);
		output.writeBytes(type);
		output.write(content);
		output.writeInt((int) check.getValue());
	}

	/** A progressive JPEG is drawn in about ten passes. Each pass takes a few bytes, but goes over the whole picture. */
	@Test
	void stopsAfterTheUsualNumberOfPasses() {
		String photo = new String(Samples.read("progressive.jpg"), StandardCharsets.ISO_8859_1);
		int end = photo.length() - 2;
		String lastPass = photo.substring(photo.lastIndexOf("\u00ff\u00da"), end);
		String endless = photo.substring(0, end) + lastPass.repeat(3000) + photo.substring(end);

		byte[] saved = Assertions.assertTimeoutPreemptively(Duration.ofSeconds(10),
				() -> process(endless.getBytes(StandardCharsets.ISO_8859_1)).get(PhotoSize.LARGE));

		assertColours(picture(saved), UPRIGHT);
	}

	@ParameterizedTest
	@ValueSource(strings = {"gps.jpg", "transparent.png", "turned.webp", "iphone.heic"})
	void refusesADamagedPhoto(String file) {
		assertRefused(Arrays.copyOf(Samples.read(file), 60), "PHOTO_NOT_READABLE");
	}

	/** The picture is fine, so the person should not be asked for another one. */
	@Test
	void readsAPhotoWithDamagedMetadata() {
		byte[] photo = Samples.read("orientation-1.jpg");
		int exif = new String(photo, StandardCharsets.ISO_8859_1).indexOf("Exif");
		Arrays.fill(photo, exif + 6, exif + 60, (byte) 0xff);

		assertColours(picture(process(photo).get(PhotoSize.LARGE)), UPRIGHT);
	}

	@Test
	void stopsAHeicProgramThatHangs(@TempDir Path folder) throws IOException {
		assertThatExceptionOfType(DomainException.class)
			.isThrownBy(() -> with(program(folder, "exec sleep 20"), Duration.ofMillis(300))
				.process(Samples.read("iphone.heic"), UploadFormat.HEIC))
			.withMessage("PHOTO_NOT_READABLE");
	}

	/** Otherwise many uploads at once would keep every request of the site waiting. */
	@Test
	void doesNotWaitForeverForItsTurn(@TempDir Path folder) throws Exception {
		Path running = folder.resolve("running");
		ImageIoPhotoProcessor busy = new ImageIoPhotoProcessor(
				new HeicConverter(program(folder, "echo x >> " + running + "; exec sleep 20"), Duration.ofSeconds(3)),
				Duration.ofMillis(100));
		try (ExecutorService others = Executors.newFixedThreadPool(2)) {
			for (int i = 0; i < 2; i++) {
				others.submit(() -> busy.process(Samples.read("iphone.heic"), UploadFormat.HEIC));
			}
			await().atMost(Duration.ofSeconds(2)).until(() -> Files.exists(running) && Files.size(running) == 4);

			assertThatExceptionOfType(DomainException.class)
				.isThrownBy(() -> busy.process(Samples.read("orientation-1.jpg"), UploadFormat.JPEG))
				.withMessage("SERVICE_UNAVAILABLE");
		}
	}

	/** The program reads files from strangers and has had security holes, so it must not see our passwords. */
	@Test
	void heicProgramSeesNoSettings(@TempDir Path folder) throws IOException {
		assertThat(System.getenv()).containsKey("HOME");

		assertThatExceptionOfType(DomainException.class)
			.isThrownBy(() -> with(program(folder, "/usr/bin/env > " + folder + "/seen; exit 1"), Duration.ofSeconds(10))
				.process(Samples.read("iphone.heic"), UploadFormat.HEIC));

		assertThat(folder.resolve("seen")).content().doesNotContain("HOME=");
	}

	/** This is our mistake, not the person's, so it must not blame the photo. */
	@Test
	void missingHeicProgramIsAnError() {
		assertThatExceptionOfType(UncheckedIOException.class)
			.isThrownBy(() -> with("no-such-program", Duration.ofSeconds(10))
				.process(Samples.read("iphone.heic"), UploadFormat.HEIC));
	}

	private static ImageIoPhotoProcessor with(String heicProgram, Duration longest) {
		return new ImageIoPhotoProcessor(new HeicConverter(heicProgram, longest), Duration.ofSeconds(10));
	}

	private static String program(Path folder, String script) throws IOException {
		Path file = Files.createFile(folder.resolve("program"),
				PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
		return Files.writeString(file, "#!/bin/sh\n" + script + "\n").toString();
	}

	private Map<PhotoSize, byte[]> process(byte[] photo) {
		return processor.process(photo, UploadFormat.of(photo).orElseThrow());
	}

	private void assertRefused(byte[] photo, String code) {
		assertThatExceptionOfType(DomainException.class).isThrownBy(() -> process(photo)).withMessage(code);
	}

	private static List<Directory> metadata(byte[] photo) {
		try {
			return StreamSupport.stream(
					ImageMetadataReader.readMetadata(new ByteArrayInputStream(photo)).getDirectories().spliterator(), false)
				.toList();
		} catch (ImageProcessingException | IOException ex) {
			throw new AssertionError(ex);
		}
	}

	private static BufferedImage picture(byte[] photo) {
		try {
			return ImageIO.read(new ByteArrayInputStream(photo));
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	private static String size(byte[] photo) {
		BufferedImage picture = picture(photo);
		return picture.getWidth() + "x" + picture.getHeight();
	}

	private static void assertColours(BufferedImage picture, List<Color> corners) {
		int right = picture.getWidth() - 20;
		int bottom = picture.getHeight() - 20;
		assertColour(picture.getRGB(20, 20), corners.get(0));
		assertColour(picture.getRGB(right, 20), corners.get(1));
		assertColour(picture.getRGB(20, bottom), corners.get(2));
		assertColour(picture.getRGB(right, bottom), corners.get(3));
	}

	/** JPEG changes colours a little. */
	private static void assertColour(int found, Color expected) {
		Color colour = new Color(found);
		assertThat(List.of(Math.abs(colour.getRed() - expected.getRed()), Math.abs(colour.getGreen() - expected.getGreen()),
				Math.abs(colour.getBlue() - expected.getBlue())))
			.as("%s instead of %s", colour, expected).allMatch(difference -> difference <= 6);
	}
}
