/*
 * Copyright (c) 2020 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filelist

import java8.nio.file.Path
import me.zhanghai.android.files.file.MimeType
import me.zhanghai.android.files.file.isSupportedArchive
import me.zhanghai.android.files.provider.archive.archiveFile
import me.zhanghai.android.files.provider.archive.isArchivePath
import me.zhanghai.android.files.provider.document.isDocumentPath
import me.zhanghai.android.files.provider.document.resolver.DocumentResolver
import me.zhanghai.android.files.provider.linux.isLinuxPath

val Path.name: String
    get() = fileName?.toString() ?: if (isArchivePath) archiveFile.fileName.toString() else "/"

fun Path.toUserFriendlyString(): String = if (isLinuxPath) toFile().path else toUri().toString()

// 第149批：嵌套归档（归档内再含归档文件）同样可浏览——原判定显式排除归档内路径，
// 归档内嵌套归档点击走外部打开选择器而非进入浏览（返回栈经 TrailData 既有展开上级链处理归档文件父级）；
// 改为按 MIME 判定可浏览：归档外路径与归档内条目同口径，归档内普通文件 MIME 非归档类型仍不误判。
// 注意：嵌套条目经 FileJob 复制打开时为系统选择器口径（ArchiveProvider 只读流经 FileProvider 授权），与本地文件同路径。
fun Path.isArchiveFile(mimeType: MimeType): Boolean = mimeType.isSupportedArchive

/** 第149批：条目是否为可进入的归档（支持归档 MIME）；纯函数口径供判定复用，与 isArchiveFile 同源。 */
fun isBrowsableArchiveMime(mimeType: MimeType): Boolean = mimeType.isSupportedArchive

val Path.isLocalPath: Boolean
    get() =
        isLinuxPath || (isDocumentPath && DocumentResolver.isLocal(this as DocumentResolver.Path))

val Path.isRemotePath: Boolean
    get() = !isLocalPath
