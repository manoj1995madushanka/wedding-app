package com.weddingapp.media.web;

import com.weddingapp.media.FileId;
import com.weddingapp.media.PhotoSize;
import com.weddingapp.media.application.OpenLink;
import com.weddingapp.media.application.OpenLink.Content;
import com.weddingapp.media.domain.LinkSigner.Signature;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Opens the links made by {@code MediaApi.link}. The frontend gets them ready to use and never builds one. */
@RestController
class FileController {

	private final OpenLink openLink;

	FileController(OpenLink openLink) {
		this.openLink = openLink;
	}

	@GetMapping(path = "/api/v1/files/{id}/{size}", produces = {MediaType.IMAGE_JPEG_VALUE, MediaType.APPLICATION_PDF_VALUE})
	ResponseEntity<byte[]> open(@PathVariable FileId id, @PathVariable PhotoSize size, @RequestParam long expires,
			@RequestParam String signature) {
		Content content = openLink.open(id, size, new Signature(expires, signature));
		return ResponseEntity.ok().contentType(MediaType.parseMediaType(content.type())).body(content.bytes());
	}
}
