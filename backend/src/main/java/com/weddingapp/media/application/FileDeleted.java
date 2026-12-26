package com.weddingapp.media.application;

import com.weddingapp.media.FileId;

/** The file is no longer listed, and its content must go too. Only for this module. */
record FileDeleted(FileId file) {
}
