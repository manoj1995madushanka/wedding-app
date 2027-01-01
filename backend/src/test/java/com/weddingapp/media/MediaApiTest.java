package com.weddingapp.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.awaitility.Awaitility.await;

import com.weddingapp.IntegrationTest;
import com.weddingapp.TestClock;
import com.weddingapp.shared.DomainException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.FileSystemUtils;

/** 00-foundation.md, section 7, through the calls that other modules make and the links that browsers open. */
@IntegrationTest
class MediaApiTest {

	@Autowired
	MediaApi media;

	@Autowired
	TestClock clock;

	@Autowired
	RestTestClient browser;

	@Autowired
	TransactionTemplate transaction;

	@Value("${media.folder}")
	Path folder;

	@ParameterizedTest // the sample is 2000 pixels wide
	@EnumSource
	void linkOpensThePhotoInThatSize(PhotoSize size) throws IOException {
		FileId photo = savePhoto("gps.jpg");

		BufferedImage picture = ImageIO.read(new ByteArrayInputStream(open(media.link(photo, size), "image/jpeg")));

		assertThat(picture.getWidth()).isEqualTo(size.width());
	}

	@Test
	void linkOpensAPdfAsItWasUploaded() {
		byte[] pdf = Samples.read("document.pdf");
		FileId document = media.save(media.prepareDocument(pdf));

		assertThat(open(media.link(document, PhotoSize.LARGE), "application/pdf")).isEqualTo(pdf);
	}

	@Test
	void documentMayBeAPhoto() {
		FileId document = media.save(media.prepareDocument(Samples.read("iphone.heic")));

		assertThat(open(media.link(document, PhotoSize.LARGE), "image/jpeg")).isNotEmpty();
	}

	@Test
	void browserKeepsNoCopyAndDoesNotGuessTheType() {
		FileId photo = savePhoto("orientation-1.jpg");

		browser.get().uri(media.link(photo, PhotoSize.SMALL)).exchange()
			.expectHeader().valueMatches("Cache-Control", ".*no-store.*")
			.expectHeader().valueEquals("X-Content-Type-Options", "nosniff");
	}

	@Test
	void linkEndsAfterFiveMinutes() {
		String link = media.link(savePhoto("orientation-1.jpg"), PhotoSize.SMALL);

		clock.advance(Duration.ofMinutes(5).minusSeconds(1));
		assertThat(open(link, "image/jpeg")).isNotEmpty();

		clock.advance(Duration.ofSeconds(1));
		assertRefused(link, 403, "LINK_NOT_VALID");
	}

	@Test
	void changedLinkIsRefused() {
		FileId photo = savePhoto("orientation-1.jpg");
		FileId other = savePhoto("orientation-1.jpg");
		String link = media.link(photo, PhotoSize.SMALL);
		long expires = Long.parseLong(link.replaceAll(".*expires=(\\d+).*", "$1"));

		assertRefused(link.replace(photo.value().toString(), other.value().toString()), 403, "LINK_NOT_VALID");
		assertRefused(link.replace("SMALL", "LARGE"), 403, "LINK_NOT_VALID");
		assertRefused(link.replace("expires=" + expires, "expires=" + (expires + 60)), 403, "LINK_NOT_VALID");
		assertRefused(link.replaceAll("signature=.*", "signature=AAAA"), 403, "LINK_NOT_VALID");
		assertRefused(link.replaceAll("[?&]signature=.*", ""), 400, "BAD_REQUEST");
		assertRefused(link.replaceAll("\\?.*", ""), 400, "BAD_REQUEST");
	}

	/** A link that was never ours must not show whether the file exists. */
	@Test
	void unknownFileWithoutAValidLinkIsNotRevealed() {
		assertRefused("/api/v1/files/" + UUID.randomUUID() + "/SMALL?expires=99999999999&signature=x", 403, "LINK_NOT_VALID");
	}

	@ParameterizedTest
	@CsvSource({"not-accepted.gif,FILE_TYPE_NOT_ACCEPTED", "not-accepted.tiff,FILE_TYPE_NOT_ACCEPTED",
			"document.pdf,FILE_TYPE_NOT_ACCEPTED"})
	void refusesOtherTypesAsPhoto(String file, String code) {
		assertThatExceptionOfType(DomainException.class).isThrownBy(() -> media.preparePhoto(Samples.read(file)))
			.withMessage(code);
	}

	@ParameterizedTest
	@ValueSource(strings = {"not-accepted.gif", "not-accepted.tiff", "make-samples.py"})
	void refusesOtherTypesAsDocument(String file) {
		assertThatExceptionOfType(DomainException.class).isThrownBy(() -> media.prepareDocument(Samples.read(file)))
			.withMessage("FILE_TYPE_NOT_ACCEPTED");
	}

	@Test
	void acceptsUpToTenMegabytes() {
		int limit = 10 * 1024 * 1024;
		byte[] pdf = Samples.read("document.pdf");

		assertThat(media.prepareDocument(Arrays.copyOf(pdf, limit))).isNotNull();
		assertThatExceptionOfType(DomainException.class).isThrownBy(() -> media.prepareDocument(Arrays.copyOf(pdf, limit + 1)))
			.withMessage("FILE_TOO_LARGE");
	}

	@Test
	void acc10_otherModulesCanReadAFileInItsLargestForm() throws IOException {
		MediaApi.Content photo = media.read(savePhoto("gps.jpg")).orElseThrow();
		assertThat(photo.extension()).isEqualTo("jpg");
		assertThat(ImageIO.read(new ByteArrayInputStream(photo.bytes())).getWidth()).isEqualTo(PhotoSize.LARGE.width());

		byte[] pdf = Samples.read("document.pdf");
		MediaApi.Content document = media.read(media.save(media.prepareDocument(pdf))).orElseThrow();
		assertThat(document.extension()).isEqualTo("pdf");
		assertThat(document.bytes()).isEqualTo(pdf);
	}

	@Test
	void deletedFileIsGone() {
		FileId photo = savePhoto("orientation-1.jpg");
		String link = media.link(photo, PhotoSize.SMALL);
		assertThat(savedParts(photo)).hasSize(3);

		media.delete(photo);

		assertThat(media.read(photo)).isEmpty();
		assertRefused(link, 404, "NOT_FOUND");
		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(savedParts(photo)).isEmpty());
	}

	@Test
	void deletingTwiceIsHarmless() {
		FileId photo = savePhoto("orientation-1.jpg");

		media.delete(photo);
		media.delete(photo);
		media.delete(FileId.create());
	}

	@Test
	void photoIsNotKeptWhenTheOwnersChangeFails() {
		FileId photo = transaction.execute(status -> {
			status.setRollbackOnly();
			FileId saved = savePhoto("orientation-1.jpg");
			assertThat(savedParts(saved)).hasSize(3);
			return saved;
		});

		assertThat(savedParts(photo)).isEmpty();
		assertRefused(media.link(photo, PhotoSize.SMALL), 404, "NOT_FOUND");
	}

	@Test
	void photoIsKeptWhenTheOwnersDeletionFails() {
		FileId photo = savePhoto("orientation-1.jpg");

		transaction.executeWithoutResult(status -> {
			media.delete(photo);
			status.setRollbackOnly();
		});

		await().during(Duration.ofMillis(300)).atMost(Duration.ofSeconds(2))
			.untilAsserted(() -> assertThat(open(media.link(photo, PhotoSize.LARGE), "image/jpeg")).isNotEmpty());
	}

	/** The bytes can disappear while somebody opens the link. */
	@Test
	void missingContentIsNotFound() throws IOException {
		FileId photo = savePhoto("orientation-1.jpg");

		FileSystemUtils.deleteRecursively(folder.resolve(photo.value().toString()));

		assertRefused(media.link(photo, PhotoSize.SMALL), 404, "NOT_FOUND");
	}

	private FileId savePhoto(String sample) {
		return media.save(media.preparePhoto(Samples.read(sample)));
	}

	private byte[] open(String link, String type) {
		return browser.get().uri(link).exchange()
			.expectStatus().isOk()
			.expectHeader().contentType(MediaType.parseMediaType(type))
			.expectBody(byte[].class).returnResult().getResponseBody();
	}

	private void assertRefused(String link, int status, String code) {
		browser.get().uri(link).exchange()
			.expectStatus().isEqualTo(status)
			.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
			.expectBody().jsonPath("$.code").isEqualTo(code);
	}

	private List<Path> savedParts(FileId file) {
		try (Stream<Path> files = Files.walk(folder)) {
			return files.filter(path -> Files.isRegularFile(path) && path.toString().contains(file.value().toString())).toList();
		} catch (IOException ex) {
			throw new AssertionError(ex);
		}
	}
}
