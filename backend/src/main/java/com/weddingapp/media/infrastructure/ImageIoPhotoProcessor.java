package com.weddingapp.media.infrastructure;

import com.drew.imaging.ImageProcessingException;
import com.drew.imaging.jpeg.JpegMetadataReader;
import com.drew.imaging.png.PngChunk;
import com.drew.imaging.png.PngChunkReader;
import com.drew.imaging.png.PngChunkType;
import com.drew.imaging.webp.WebpMetadataReader;
import com.drew.lang.ByteArrayReader;
import com.drew.lang.StreamReader;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.drew.metadata.exif.ExifReader;
import com.weddingapp.media.PhotoSize;
import com.weddingapp.media.domain.PhotoProcessor;
import com.weddingapp.media.domain.UploadFormat;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.DomainException.Kind;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/** Reads and writes pictures with Java's ImageIO, to which TwelveMonkeys adds WebP, and with {@link HeicConverter}. */
class ImageIoPhotoProcessor implements PhotoProcessor {

	/** Phones take photos of 12, 48, 50 and 64 million pixels. */
	private static final long MOST_PIXELS = 65_000_000;
	private static final long LONGEST_SIDE = 65_500; // of a JPEG

	/** For larger photos, every second row and column is enough. */
	private static final long PIXELS_TO_READ_FULLY = 25_000_000;

	/** A progressive JPEG has about ten. More would only cost time: a small file can hold thousands. */
	private static final int MOST_PASSES = 15;
	private static final float JPEG_QUALITY = 0.85f;
	private static final int UPRIGHT = 1;

	private final HeicConverter heic;

	/** One large photo needs some hundred megabytes of memory for a moment, so others wait. */
	private final Semaphore atOnce = new Semaphore(2);

	private final Duration longestWait;

	ImageIoPhotoProcessor(HeicConverter heic, Duration longestWait) {
		this.heic = heic;
		this.longestWait = longestWait;
	}

	@Override
	public Map<PhotoSize, byte[]> process(byte[] photo, UploadFormat format) {
		waitForTurn();
		try {
			if (format == UploadFormat.HEIC) {
				return inAllSizes(read(convert(photo), UploadFormat.JPEG), UPRIGHT);
			}
			return inAllSizes(read(photo, format), orientation(photo, format));
		} finally {
			atOnce.release();
		}
	}

	private void waitForTurn() {
		try {
			if (atOnce.tryAcquire(longestWait.toMillis(), TimeUnit.MILLISECONDS)) {
				return;
			}
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
		throw new DomainException(Kind.UNAVAILABLE, "SERVICE_UNAVAILABLE");
	}

	private byte[] convert(byte[] photo) {
		HeicConverter.sizes(photo).forEach(size -> refuseIfTooLarge(size.width(), size.height()));
		try {
			return heic.toJpeg(photo).orElseThrow(ImageIoPhotoProcessor::notReadable);
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	private static BufferedImage read(byte[] photo, UploadFormat format) {
		ImageReader reader = ImageIO.getImageReadersByFormatName(format.name()).next();
		try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(photo))) {
			reader.setInput(input, true, true);
			long width = reader.getWidth(0);
			long height = reader.getHeight(0);
			refuseIfTooLarge(width, height);
			ImageReadParam settings = reader.getDefaultReadParam();
			int step = width * height > PIXELS_TO_READ_FULLY ? 2 : 1;
			settings.setSourceSubsampling(step, step, 0, 0);
			settings.setSourceProgressivePasses(0, MOST_PASSES);
			return reader.read(0, settings);
		} catch (DomainException ex) {
			throw ex;
		} catch (IOException | RuntimeException ex) { // a damaged file can make the readers fail in any way
			throw notReadable();
		} finally {
			reader.dispose();
		}
	}

	/** Phones save the picture as the camera was held, and only note how to turn it: a number from 1 to 8. */
	private static int orientation(byte[] photo, UploadFormat format) {
		ByteArrayInputStream input = new ByteArrayInputStream(photo);
		try {
			Metadata metadata = switch (format) {
				case JPEG -> JpegMetadataReader.readMetadata(input, List.of(new ExifReader()));
				case WEBP -> WebpMetadataReader.readMetadata(input);
				case PNG -> pngMetadata(input);
				default -> new Metadata();
			};
			ExifIFD0Directory exif = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);
			Integer orientation = exif == null ? null : exif.getInteger(ExifIFD0Directory.TAG_ORIENTATION);
			return orientation == null ? UPRIGHT : orientation;
		} catch (ImageProcessingException | IOException | RuntimeException ex) {
			return UPRIGHT; // the picture itself was readable
		}
	}

	/** Reads only the EXIF part, because other parts can unpack to any size. */
	private static Metadata pngMetadata(InputStream input) throws ImageProcessingException, IOException {
		Metadata metadata = new Metadata();
		for (PngChunk exif : new PngChunkReader().extract(new StreamReader(input), Set.of(PngChunkType.eXIf))) {
			new ExifReader().extract(new ByteArrayReader(exif.getBytes()), metadata);
		}
		return metadata;
	}

	private static Map<PhotoSize, byte[]> inAllSizes(BufferedImage picture, int orientation) {
		boolean onItsSide = orientation >= 5 && orientation <= 8;
		int width = onItsSide ? picture.getHeight() : picture.getWidth();
		BufferedImage large = turn(shrink(picture, width, PhotoSize.LARGE), orientation);
		BufferedImage medium = shrink(large, large.getWidth(), PhotoSize.MEDIUM);
		BufferedImage small = shrink(medium, medium.getWidth(), PhotoSize.SMALL);
		return Map.of(PhotoSize.LARGE, jpeg(large), PhotoSize.MEDIUM, jpeg(medium), PhotoSize.SMALL, jpeg(small));
	}

	/** Halves the picture as often as possible first, because one big step would leave out most of its pixels. */
	private static BufferedImage shrink(BufferedImage picture, int uprightWidth, PhotoSize size) {
		double scale = Math.min(1, (double) size.width() / uprightWidth);
		BufferedImage result = picture;
		for (double left = scale; left <= 0.5; left *= 2) {
			result = draw(result, halfOf(result.getWidth()), halfOf(result.getHeight()));
		}
		return draw(result, scaled(picture.getWidth(), scale), scaled(picture.getHeight(), scale));
	}

	private static int halfOf(int length) {
		return scaled(length, 0.5);
	}

	private static int scaled(int length, double scale) {
		return Math.max(1, (int) Math.round(length * scale));
	}

	/** Leaves transparent parts white, because JPEG has no transparency. */
	private static BufferedImage draw(BufferedImage picture, int width, int height) {
		BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D canvas = result.createGraphics();
		canvas.setColor(Color.WHITE);
		canvas.fillRect(0, 0, width, height);
		canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		canvas.drawImage(picture, 0, 0, width, height, null);
		canvas.dispose();
		return result;
	}

	/** The numbers are from the EXIF standard, tag 0x0112. */
	private static BufferedImage turn(BufferedImage picture, int orientation) {
		int w = picture.getWidth();
		int h = picture.getHeight();
		AffineTransform turn = switch (orientation) {
			case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
			case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
			case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
			case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
			case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
			case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
			case 8 -> new AffineTransform(0, -1, 1, 0, 0, w);
			default -> null;
		};
		if (turn == null) {
			return picture;
		}
		boolean onItsSide = orientation >= 5;
		BufferedImage result = new BufferedImage(onItsSide ? h : w, onItsSide ? w : h, BufferedImage.TYPE_INT_RGB);
		Graphics2D canvas = result.createGraphics();
		canvas.drawImage(picture, turn, null);
		canvas.dispose();
		return result;
	}

	private static byte[] jpeg(BufferedImage picture) {
		ImageWriter writer = ImageIO.getImageWritersByFormatName("JPEG").next();
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		try (ImageOutputStream output = new MemoryCacheImageOutputStream(file)) {
			writer.setOutput(output);
			ImageWriteParam settings = writer.getDefaultWriteParam();
			settings.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			settings.setCompressionQuality(JPEG_QUALITY);
			writer.write(null, new IIOImage(picture, null, null), settings);
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		} finally {
			writer.dispose();
		}
		return file.toByteArray();
	}

	private static void refuseIfTooLarge(long width, long height) {
		if (width > LONGEST_SIDE || height > LONGEST_SIDE || width * height > MOST_PIXELS) {
			throw new DomainException(Kind.INVALID, "PHOTO_TOO_LARGE");
		}
	}

	private static DomainException notReadable() {
		return new DomainException(Kind.INVALID, "PHOTO_NOT_READABLE");
	}
}
