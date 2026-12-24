/*
 * Copyright (c) 2022 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.provider.ftp.client

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import java.nio.charset.StandardCharsets

/** Legacy Parcelable DTO retained only for preference deserialization. */
@Parcelize
data class Authority(
    val protocol: Protocol,
    val host: String,
    val port: Int,
    val username: String,
    val mode: Mode,
    val encoding: String
) : Parcelable {
    override fun toString(): String {
        val userInfo = if (username.isNotEmpty()) "$username@" else ""
        val defaultPort = protocol.defaultPort
        val portPart = if (port != defaultPort) ":$port" else ""
        return "${protocol.scheme}://$userInfo$host$portPart"
    }

    companion object {
        const val ANONYMOUS_USERNAME = "anonymous"
        const val ANONYMOUS_PASSWORD = "guest"
        val DEFAULT_MODE = Mode.PASSIVE
        val DEFAULT_ENCODING = StandardCharsets.UTF_8.name()!!
    }
}
