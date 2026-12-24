/*
 * Copyright (c) 2021 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.provider.sftp.client

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/** Legacy Parcelable DTO retained only for preference deserialization. */
sealed class Authentication : Parcelable

@Parcelize
data class PasswordAuthentication(
    val password: String
) : Authentication()

@Parcelize
data class PublicKeyAuthentication(
    val privateKey: String,
    val privateKeyPassword: String?
) : Authentication()
