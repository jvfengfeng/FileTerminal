package me.zhanghai.android.files.ui.reader

/** 小说段落复制的纯逻辑（与书签段落切分同一口径）：
 *  段落按空行切分（与 NovelReaderActivity.currentParagraphIndex/addCurrentBookmark 一致）；
 *  复制前规范化空白：连续空白折叠为单个空格、trim、空段落返回空串（不复制）。
 *  保险箱条目禁止复制（canCopy 恒 false）——调用方不得把明文写入剪贴板。 */
object ParagraphCopy {

    /** 按空行切分段落（Regex "\n\\s*\n"，与既有段落索引口径一致）。 */
    fun paragraphsOf(chapterText: String): List<String> {
        if (chapterText.isEmpty()) return emptyList()
        return chapterText.split(Regex("\n\\s*\n"))
    }

    fun paragraphAt(chapterText: String, index: Int): String {
        val list = paragraphsOf(chapterText)
        if (list.isEmpty()) return ""
        return normalize(list[index.coerceIn(0, list.size - 1)])
    }

    /** 复制文本规范化：连续空白（空格/制表/换行）折叠为单个空格并 trim；纯空白返回空串。 */
    fun normalize(raw: String): String = raw.replace(Regex("\\s+"), " ").trim()

    /** 第359批：按滚动进度定位段落序号（长度加权）：原等分在段落长短悬殊时与屏幕位置不符，
     *  长按复制会取到邻段；改按各段字符长度累计占比定位。段落为空回 -1；maxValue 非正回 0；进度越界钳端。 */
    fun paragraphIndexAtFraction(chapterText: String, scrollFraction: Float, maxValue: Int): Int {
        val list = paragraphsOf(chapterText)
        if (list.isEmpty()) return -1
        if (maxValue <= 0) return 0
        val fraction = scrollFraction.coerceIn(0f, 1f)
        var total = 0L
        for (para in list) {
            total += para.length.toLong()
        }
        if (total <= 0L) return 0
        var target = kotlin.math.ceil(fraction.toDouble() * total.toDouble())
        if (target < 0.0) target = 0.0
        if (target > total.toDouble()) target = total.toDouble()
        var acc = 0L
        for (i in list.indices) {
            acc += list[i].length.toLong()
            if (acc.toDouble() >= target) {
                return i
            }
        }
        return list.size - 1
    }

    /** 是否允许复制：仅本地条目（非 v: 前缀）且规范化后非空。保险箱条目恒 false。 */
    fun canCopy(key: String, paragraphText: String): Boolean =
        !key.startsWith("v:") && normalize(paragraphText).isNotEmpty()

    /** 取可复制文本：不可复制（保险箱/空段落）返回 null，调用方据此只弹禁止提示、不写剪贴板。 */
    fun textToCopy(key: String, paragraphText: String): String? {
        val normalized = normalize(paragraphText)
        return if (canCopy(key, normalized)) normalized else null
    }
}
