package me.zhanghai.android.files.ui.player

import java.util.Locale

/** 本地外挂字幕匹配的纯逻辑：以同目录文件名列表为输入，不做文件 IO。
 *  支持 .srt / .vtt；同名（同 stem）或「stem.<语言>.ext」的语言后缀形式；
 *  保险箱条目永远返回空（不扫描明文字幕文件）。 */
object VideoSubtitles {
    const val EXT_SRT = "srt"
    const val EXT_VTT = "vtt"
    const val MIME_SRT = "application/x-subrip"
    const val MIME_VTT = "text/vtt"

    private val SUPPORTED = setOf(EXT_SRT, EXT_VTT)

    fun isSupportedExtension(fileName: String): Boolean = extensionOf(fileName) in SUPPORTED

    fun extensionOf(fileName: String): String {
        val n = fileName.substringAfterLast('/').substringAfterLast('\\')
        val dot = n.lastIndexOf('.')
        return if (dot < 0 || dot == n.length - 1) "" else n.substring(dot + 1).lowercase(Locale.ROOT)
    }

    fun stemOf(fileName: String): String {
        val n = fileName.substringAfterLast('/').substringAfterLast('\\')
        val dot = n.lastIndexOf('.')
        return if (dot <= 0) n else n.substring(0, dot)
    }

    fun mimeTypeFor(fileName: String): String? = when (extensionOf(fileName)) {
        EXT_SRT -> MIME_SRT
        EXT_VTT -> MIME_VTT
        else -> null
    }

    /** 从「stem.<lang>.ext」提取语言标签；同名无后缀时返回空串。 */
    fun languageOf(videoFileName: String, subtitleFileName: String): String {
        val stem = stemOf(videoFileName).lowercase(Locale.ROOT)
        val base = stemOf(subtitleFileName)
        val lower = base.lowercase(Locale.ROOT)
        if (lower == stem) return ""
        if (!lower.startsWith(stem + ".")) return ""
        val lang = base.substring(stem.length + 1)
        return if (lang.contains('.')) "" else lang
    }

    /** 返回同目录下与视频同名的字幕文件名（保险箱返回空）。结果按语言后缀/文件名排序保持确定性。 */
    fun candidatesFor(videoFileName: String, siblingNames: Collection<String>, isVault: Boolean): List<String> {
        if (isVault) return emptyList()
        val stemLower = stemOf(videoFileName).lowercase(Locale.ROOT)
        if (stemLower.isEmpty()) return emptyList()
        val videoLower = videoFileName.substringAfterLast('/').substringAfterLast('\\').lowercase(Locale.ROOT)
        return siblingNames
            .map { it.substringAfterLast('/').substringAfterLast('\\') }
            .filter { name ->
                val lower = name.lowercase(Locale.ROOT)
                lower != videoLower && isSupportedExtension(lower) && languageOf(videoFileName, name).let { lang ->
                    // languageOf 用原始 stem/大小写比较；这里仅用其结果判断同名或合法单段语言后缀
                    val baseLower = stemOf(lower)
                    baseLower == stemLower || (lang.isNotEmpty() && lang.length in 2..8 && !baseLower.substring(stemLower.length + 1).contains('.'))
                }
            }
            .distinct()
            .sortedWith(compareBy({ it.lowercase(Locale.ROOT) }))
    }
}
