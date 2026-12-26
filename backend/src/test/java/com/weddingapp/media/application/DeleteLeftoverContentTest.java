package com.weddingapp.media.application;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.weddingapp.media.FileId;
import com.weddingapp.media.domain.FileStorage;
import com.weddingapp.media.domain.StoredFiles;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DeleteLeftoverContentTest {

	private final FileStorage storage = mock();
	private final StoredFiles files = mock();

	@Test
	void oneThatCannotBeDeletedDoesNotStopTheOthers() {
		FileId stuck = FileId.create();
		FileId other = FileId.create();
		when(storage.list()).thenReturn(List.of(stuck, other));
		when(files.listed(List.of(stuck, other))).thenReturn(Set.of());
		doThrow(new IllegalStateException("Fails on purpose")).when(storage).delete(stuck);

		new DeleteLeftoverContent(storage, files, Clock.offset(Clock.systemUTC(), Duration.ofDays(2))).run();

		verify(storage).delete(other);
	}
}
