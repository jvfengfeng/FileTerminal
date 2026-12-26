package me.zhanghai.android.files.ui.reader

import java.util.Locale

/**
 * 本地漫画单页导出的安全纯逻辑：仅本地条目（非 v: 前缀）可把当前页保存为图片；
 * 保险箱漫画一律禁止导出明文页（界面隐藏入口并明确提示），避免泄露。
 */
object MangaPageExport {
    fun canExport(key: String): Boolean = !key.startsWith("v:")

    fun extensionForMime(mime: String?): String = when ((mime ?: "").lowercase(Locale.ROOT)) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "image/bmp" -> "bmp"
        else -> "jpg"
    }

    fun mimeForExtension(ext: String): String = when (ext.lowercase(Locale.ROOT)) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "bmp" -> "image/bmp"
        else -> "image/jpeg"
    }

    /** 由页图片魔数猜 MIME（原始字节导出时保留原格式）；无法识别按 JPEG。 */
    fun sniffMime(bytes: ByteArray): String = when {
        bytes.size >= 8 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte() -> "image/png"
        bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> "image/jpeg"
        bytes.size >= 12 && bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() -> "image/webp"
        bytes.size >= 6 && bytes[0] == 'G'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() -> "image/gif"
        bytes.size >= 2 && bytes[0] == 'B'.code.toByte() && bytes[1] == 'M'.code.toByte() -> "image/bmp"
        else -> "image/jpeg"
    }

    fun sanitizeBase(title: String?): String {
        val cleaned = (title ?: "").replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")
            .replace(Regex("\\s+"), " ").trim().trim('.')
        return cleaned.ifEmpty { "漫画" }.take(40)
    }

    /** 导出的图片文件名：<书名>_p<页码>.<扩展名>（页码从 1 起）。 */
    fun displayName(title: String?, pageIndex: Int, ext: String): String =
        sanitizeBase(title) + "_p" + (pageIndex.coerceAtLeast(0) + 1) + "." + extensionForMime(mimeForExtension(ext))
}
