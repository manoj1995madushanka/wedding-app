package com.weddingapp.media;

/** Every photo is saved in these sizes. A photo that is already narrower keeps its own width. */
public enum PhotoSize {
	SMALL(320),
	MEDIUM(960),
	LARGE(1600);

	private final int width;

	PhotoSize(int width) {
		this.width = width;
	}

	/** In pixels. */
	public int width() {
		return width;
	}
}
