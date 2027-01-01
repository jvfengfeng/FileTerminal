package me.zhanghai.android.files.filelist

/** 文件列表行副标题拼接纯逻辑（第 106 批）：过滤空段后用分隔符连接，
 *  避免时间/大小任一为空时出现悬空分隔符（如「 · 1.2 MB」）或双分隔符。 */
object FileItemDescription {
    fun join(parts: List<String>, separator: String): String =
        parts.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(separator)

    // 419 grid description: normal dir empty, encrypted archive dir shows encrypted text, file joins time and size, encrypted archive file appends mark
    fun gridDescription419(isDirectory: Boolean, isArchivePath: Boolean, isEncrypted: Boolean, lastModifiedText: String?, sizeText: String?, separator: String): String {
        if (isDirectory) {
            return if (isArchivePath) directoryEncryptedText419(isEncrypted) else ""
        }
        if (isArchivePath) {
            return archiveFileDescription419(lastModifiedText, sizeText, separator, isEncrypted)
        }
        return join(listOf(lastModifiedText ?: "", sizeText ?: ""), separator)
    }

    fun directoryEncryptedText419(isEncrypted: Boolean): String = if (isEncrypted) "加密" else ""

    fun archiveFileDescription419(lastModifiedText: String?, sizeText: String?, separator: String, isEncrypted: Boolean): String {
        val base419 = join(listOf(lastModifiedText ?: "", sizeText ?: ""), separator)
        if (!isEncrypted) return base419
        return if (base419.isEmpty()) "加密" else base419 + separator + "加密"
    }

    // 419 type badge: video always, image only without thumbnail, audio always, dir never
    fun shouldShowTypeBadge419(isDirectory: Boolean, isImage: Boolean, isVideo: Boolean, isAudio: Boolean, hasThumbnail: Boolean): Boolean {
        if (isDirectory) return false
        if (isVideo) return true
        if (isImage) return !hasThumbnail
        if (isAudio) return true
        return false
    }

    fun typeBadgeDrawable419(isVideo: Boolean, isImage: Boolean, isAudio: Boolean): String {
        return when {
            isVideo -> "video"
            isImage -> "image"
            isAudio -> "audio"
            else -> ""
        }
    }

    // 419 grid description: normal dir empty, encrypted archive dir shows encrypted text, file joins time and size, encrypted archive file appends mark_ROW_KIND
    fun gridDescriptionRowKind419(viewIsGrid: Boolean, descriptionEmpty: Boolean): String {
        return if (!viewIsGrid) "list" else if (descriptionEmpty) "gridEmpty" else "gridFilled"
    }
}
