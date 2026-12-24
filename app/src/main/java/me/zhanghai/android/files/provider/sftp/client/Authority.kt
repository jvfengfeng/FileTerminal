/*
 * Copyright (c) 2021 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.provider.sftp.client

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/** Legacy Parcelable DTO retained only for preference deserialization. */
@Parcelize
data class Authority(
    val host: String,
    val port: Int,
    val username: String
) : Parcelable {
    override fun toString(): String {
        val userInfo = if (username.isNotEmpty()) "$username@" else ""
        val portPart = if (port != DEFAULT_PORT) ":$port" else ""
        return "sftp://$userInfo$host$portPart"
    }

    companion object {
        const val DEFAULT_PORT = 22
    }
}
