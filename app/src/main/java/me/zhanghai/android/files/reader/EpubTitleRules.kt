package me.zhanghai.android.files.reader

// 第203批：EPUB 路径与 NCX 标题纯逻辑（无 Android 依赖）。
// NCX 标题原以文件名basename为键：不同目录同名 spine 文档（如 a/ch1.html 与 b/ch1.html）互相覆盖串题。
// 改为按相对 OPF 根的规范化完整路径为键，basename 仅作无歧义时的兜底。
object EpubTitleRules {

    /** 路径段百分号解码（UTF-8 字节序），非法 % 原样保留；加号在路径中不转空格。 */
    fun percentDecode(segment: String): String {
        if (!segment.contains('%')) return segment
        val bytes = ArrayList<Byte>()
        var i = 0
        while (i < segment.length) {
            val c = segment[i]
            if (c == '%' && i + 2 < segment.length) {
                val hi = hexValue(segment[i + 1])
                val lo = hexValue(segment[i + 2])
                if (hi >= 0 && lo >= 0) {
                    bytes.add(((hi shl 4) or lo).toByte())
                    i += 3
                    continue
                }
            }
            for (b in c.toString().toByteArray(Charsets.UTF_8)) bytes.add(b)
            i++
        }
        val arr = ByteArray(bytes.size)
        for (j in bytes.indices) arr[j] = bytes[j]
        return String(arr, Charsets.UTF_8)
    }

    private fun hexValue(c: Char): Int = when (c) {
        in '0'..'9' -> c.code - '0'.code
        in 'a'..'f' -> c.code - 'a'.code + 10
        in 'A'..'F' -> c.code - 'A'.code + 10
        else -> -1
    }

    /** 以 baseDir 为基规范化 ref（去 fragment 与解码、处理 . 与 ..），绝对路径 ref 忽略 baseDir。 */
    fun resolveRef(baseDir: String, ref: String): String {
        val noFragment = ref.substringBefore('#')
        val parts = ArrayList<String>()
        if (!noFragment.startsWith("/")) {
            for (seg in baseDir.split('/')) {
                if (seg.isNotEmpty() && seg != ".") parts.add(seg)
            }
        }
        for (rawSeg in noFragment.split('/')) {
            val seg = percentDecode(rawSeg)
            when (seg) {
                "", "." -> {}
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.size - 1)
                else -> parts.add(seg)
            }
        }
        return parts.joinToString("/")
    }

    /** 目录段：路径最后斜线前部分，无斜线为空串。 */
    fun dirOf(path: String): String = path.substringBeforeLast('/', "")

    /** NCX src 相对 NCX 所在目录解析为完整键；spine href 相对 OPF 目录解析后同口径对位。 */
    fun ncxKey(ncxDir: String, src: String): String = resolveRef(ncxDir, src)

    fun spineKey(opfDir: String, href: String): String = resolveRef(opfDir, href)

    /**
     * 标题查表：先完整路径键精确命中；未命中才走 basename 兜底，且该 basename 在全表唯一时才用（防同名串题）。
     */
    fun titleFor(fullTitles: Map<String, String>, spineFullPath: String, href: String): String? {
        fullTitles[spineFullPath]?.let { return it }
        val hrefKey = spineFullPath.substringAfterLast('/')
        var found: String? = null
        var count = 0
        for ((k, v) in fullTitles) {
            if (k.substringAfterLast('/') == hrefKey) {
                found = v
                count++
            }
        }
        return if (count == 1) found else null
    }
    // Batch319: parse NCX navPoints by opening-tag segments; nested navPoints keep own titles.
    fun parseNcxTitles(ncx: String, ncxDir: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        val openings = Regex("<navPoint\\b[^>]*>").findAll(ncx).toList()
        for (i in openings.indices) {
            val segStart = openings[i].range.last + 1
            val segEnd = if (i + 1 < openings.size) openings[i + 1].range.first else ncx.length
            val seg = ncx.substring(segStart, segEnd)
            val label = Regex("<text>\\s*([\\s\\S]*?)\\s*</text>").find(seg)?.groupValues?.get(1)
                ?.let { unescapeHtml(it.replace(Regex("<[^>]+>"), "")).trim() }
            val dbl = Regex("src\\s*=\\s*\\\"([^\\\"#]+)").find(seg)?.groupValues?.get(1)
            val sgl = if (dbl == null) Regex("src\\s*=\\s*'([^'#]+)").find(seg)?.groupValues?.get(1) else null
            val src = dbl ?: sgl
            if (!label.isNullOrBlank() && !src.isNullOrBlank()) {
                out[resolveRef(ncxDir, src)] = label
            }
        }
        return out
    }

    private fun unescapeHtml(text: String): String {
        var s = text
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&mdash;", "\u2014")
            .replace("&hellip;", "\u2026")
            .replace("&ldquo;", "\u201c")
            .replace("&rdquo;", "\u201d")
            .replace("&amp;", "&")
        s = Regex("&#x([0-9a-fA-F]+);").replace(s) { m ->
            numericEntity(m.groupValues[1], 16) ?: m.value
        }
        s = Regex("&#(\\d+);").replace(s) { m ->
            numericEntity(m.groupValues[1], 10) ?: m.value
        }
        return s
    }

    private fun numericEntity(raw: String, radix: Int): String? {
        val cp = raw.toIntOrNull(radix) ?: return null
        if (cp < 0 || cp > 0x10FFFF || cp in 0xD800..0xDFFF) return null
        return try { String(Character.toChars(cp)) } catch (e: Exception) { null }
    }
}
