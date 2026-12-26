package com.weddingapp.media.domain;

import com.weddingapp.media.PhotoSize;
import com.weddingapp.shared.DomainException;
import java.util.Map;

public interface PhotoProcessor {

	/**
	 * Turns the photo upright and saves it as a JPEG in every size. Only the picture itself is copied, so nothing else
	 * from the file is left, such as the GPS position.
	 *
	 * @throws DomainException if the photo is damaged or has too many pixels
	 */
	Map<PhotoSize, byte[]> process(byte[] photo, UploadFormat format);
}
