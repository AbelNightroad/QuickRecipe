package com.github.abelnightroad.ui

import java.io.File

/**
 * Cover model: the local file when present (no network call), otherwise the
 * remote URL (Coil serves it from network/disk cache).
 */
internal fun coverModel(localCoverPath: String?, imageUrl: String?): Any? =
    localCoverPath?.takeIf { File(it).exists() }?.let { File(it) } ?: imageUrl
