/*
 * Copyright (c) 2020 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.provider.smb.client

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/** Legacy Parcelable DTO retained only for preference deserialization. */
@Parcelize
data class Authority(
    val host: String,
    val port: Int,
    val username: String,
    val domain: String?
) : Parcelable {
    override fun toString(): String {
        val userInfo = if (domain != null) "$domain\$username" else username
        val userPart = if (userInfo.isNotEmpty()) "$userInfo@" else ""
        val portPart = if (port != DEFAULT_PORT) ":$port" else ""
        return "smb://$userPart$host$portPart"
    }

    companion object {
        const val DEFAULT_PORT = 445
    }
}
