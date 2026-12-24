/*
 * Copyright (c) 2024 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.provider.webdav.client

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/** Legacy Parcelable DTO retained only for preference deserialization. */
sealed class Authentication : Parcelable

@Parcelize
data object NoneAuthentication : Authentication()

@Parcelize
data class PasswordAuthentication(
    val password: String
) : Authentication()

@Parcelize
data class AccessTokenAuthentication(
    val accessToken: String
) : Authentication()
