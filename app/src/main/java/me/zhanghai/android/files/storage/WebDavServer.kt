/*
 * Copyright (c) 2024 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.storage

import android.content.Context
import android.content.Intent
import kotlinx.parcelize.Parcelize

/** Legacy Parcelable DTO retained only so old preferences can be deserialized and pruned. */
@Parcelize
class WebDavServer(
    override val id: Long,
    override val customName: String?,
    val authority: me.zhanghai.android.files.provider.webdav.client.Authority,
    val authentication: me.zhanghai.android.files.provider.webdav.client.Authentication,
    val relativePath: String
) : Storage() {
    override val isVisible: Boolean
        get() = false

    override val description: String
        get() = authority.toString()

    override fun getDefaultName(context: Context): String =
        if (relativePath.isNotEmpty()) "$authority/$relativePath" else authority.toString()

    override val path: java8.nio.file.Path?
        get() = null

    override fun createEditIntent(): Intent =
        throw UnsupportedOperationException("Remote storages are not supported")
}
