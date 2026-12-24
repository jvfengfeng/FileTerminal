/*
 * Copyright (c) 2022 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.provider.ftp.client

/** Legacy Parcelable enum retained only for preference deserialization. */
enum class Protocol(val scheme: String, val defaultPort: Int) {
    FTP("ftp", 21),
    FTPS("ftps", 990),
    FTPES("ftpes", 21);

    companion object {
        val SCHEMES = entries.map { it.scheme }

        fun fromScheme(scheme: String): Protocol =
            entries.firstOrNull { it.scheme == scheme } ?: throw IllegalArgumentException(scheme)
    }
}
