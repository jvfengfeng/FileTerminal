/*
 * 小说解析：TXT（编码识别 + 正则分章）与 EPUB（ZIP 内 container/OPF/spine 解析为纯文本章节）。
 * 数据来源既可以是普通本地文件（f:/abs/path），也可以是保险箱节点（v:/nodeId）。
 */

package me.zhanghai.android.files.reader

import android.content.Context
import me.zhanghai.android.files.vault.VaultManager
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.util.Locale
import java.nio.charset.CodingErrorAction
import java.util.zip.ZipInputStream

private const val MAX_EPUB_ENTRY_BYTES = 8 * 1024 * 1024
private const val MAX_EPUB_TOTAL_BYTES = 64 * 1024 * 1024

interface Book {
    val title: String
    val chapterCount: Int
    fun chapterTitle(index: Int): String
    fun chapterText(index: Int): String
}

object BookLoader {
    private const val MAX_BOOK_BYTES = 128 * 1024 * 1024

    fun extensionOf(name: String): String = name.substringAfterLast('.', "").lowercase(Locale.ROOT)

    fun isNovelFile(name: String): Boolean {
        val ext = extensionOf(name)
        return ext == "txt" || ext == "epub"
    }

    fun titleFromFileName(name: String): String =
        name.substringBeforeLast('.').trim().ifEmpty { name }

    /**
     * 读取整个输入流，最多 [limit] 字节；超过上限时抛出 IOException（而不是静默截断，
     * 避免超大文件被误判为“内容损坏”）。调用方可在界面直接展示异常信息。
     */
    fun readAll(input: InputStream, limit: Int = MAX_BOOK_BYTES): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0
        while (true) {
            // 多读 1 字节用于判断是否真正超过上限
            val want = minOf(buffer.size, limit - total + 1)
            if (want <= 0) break
            val n = input.read(buffer, 0, want)
            if (n < 0) break
            total += n
            if (total > limit) {
                throw IOException("文件过大（超过 ${limit / (1024 * 1024)} MB）")
            }
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    /** 从输入流读取全部字节并写入文件（用于把保险箱内的压缩包流式落到缓存，避免整包进内存）。 */
    fun copyToFile(input: InputStream, file: File) {
        FileOutputStream(file).use { out ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
            }
        }
    }

    /**
     * key: "v:<nodeId>"（保险箱）或 "f:<绝对路径>"（本地）。
     */
    fun loadKey(context: Context, key: String, nameHint: String): Book {
        val bytes = if (key.startsWith("v:")) {
            val nodeId = key.substring(2)
            val reader = VaultManager.openReader(nodeId)
                ?: throw IllegalStateException("无法打开保险箱文件")
            reader.use { readAll(it.inputStream()) }
        } else {
            // 与保险箱一致：本地书籍最多读取 MAX_BOOK_BYTES，避免超大文件 OOM
            FileInputStream(File(key.removePrefix("f:"))).use { readAll(it) }
        }
            // 优先用真实文件名（保险箱节点名 / 本地文件名），它们带扩展名
        val realFileName = if (key.startsWith("v:")) {
            VaultManager.findNode(key.substring(2))?.name
        } else {
            File(key.removePrefix("f:")).name
        }
        val name = realFileName?.takeIf { it.isNotBlank() }
            ?: nameHint.ifBlank { key.substringAfterLast('/') }
        val title = titleFromFileName(name)
        return if (extensionOf(name) == "epub") EpubBook(title, bytes) else TxtBook(title, bytes)
    }
}

/** 文本编码识别：BOM → 严格 UTF-8 → GBK → Latin-1。 */
fun decodeText(bytes: ByteArray): String {
    if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
        return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
    }
    if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
        return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
    }
    if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
        return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
    }
    return try {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        decoder.decode(ByteBuffer.wrap(bytes)).toString()
    } catch (e: Exception) {
        try {
            String(bytes, charset("GBK"))
        } catch (e2: Exception) {
            String(bytes, Charsets.ISO_8859_1)
        }
    }
}

class TxtBook(override val title: String, bytes: ByteArray) : Book {
    private class Chapter(val title: String, val start: Int, val end: Int)

    private val text: String = decodeText(bytes)
    private val chapters = ArrayList<Chapter>()

    init {
        splitChapters()
    }

    private fun splitChapters() {
        val heading = Regex(
            "(?m)^[ \\t\\u3000]*(第[0-9零一二三四五六七八九十百千万两〇]{1,10}[章节回卷集部篇][^\\n]{0,28}" +
                "|序章[^\\n]{0,20}|序言[^\\n]{0,20}|楔子[^\\n]{0,20}|引子[^\\n]{0,20}|番外[^\\n]{0,24})[ \\t\\u3000]*$"
        )
        val marks = heading.findAll(text)
            .map { it.range.first to it.value.trim() }
            .filter { it.second.length <= 40 }
            .toList()
        if (marks.isEmpty()) {
            val chunk = 4000
            var start = 0
            var index = 1
            while (start < text.length) {
                val end = minOf(text.length, start + chunk)
                chapters.add(Chapter("第 $index 节", start, end))
                start = end
                index++
            }
            if (chapters.isEmpty()) chapters.add(Chapter("正文", 0, 0))
            return
        }
        if (marks.first().first > 0) {
            chapters.add(Chapter("开始", 0, marks.first().first))
        }
        for (i in marks.indices) {
            val end = if (i + 1 < marks.size) marks[i + 1].first else text.length
            // 标题行由阅读器单独渲染，正文从标题行之后开始
            val lineEnd = text.indexOf('\n', marks[i].first)
            val bodyStart = if (lineEnd < 0 || lineEnd + 1 > end) end else lineEnd + 1
            chapters.add(Chapter(marks[i].second, bodyStart, end))
        }
    }

    override val chapterCount: Int get() = chapters.size

    override fun chapterTitle(index: Int): String = chapters[index].title

    override fun chapterText(index: Int): String {
        val c = chapters[index]
        return text.substring(c.start, c.end).trim()
    }
}

class EpubBook(override val title: String, private val bytes: ByteArray) : Book {
    private val titles = ArrayList<String>()
    private val texts = ArrayList<String>()

    init {
        parse()
    }

    override val chapterCount: Int get() = titles.size

    override fun chapterTitle(index: Int): String = titles[index]

    override fun chapterText(index: Int): String = texts[index]

    private fun parse() {
        val entries = LinkedHashMap<String, ByteArray>()
        var totalBytes = 0L
        var tooLarge = false
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    // 限制单条目与总解压大小，防止压缩炸弹占用过多内存
                    val data = try {
                        BookLoader.readAll(zip, MAX_EPUB_ENTRY_BYTES)
                    } catch (e: IOException) {
                        tooLarge = true
                        break
                    }
                    // 先判断总量再放入，确保不会短暂超过上限
                    if (totalBytes + data.size > MAX_EPUB_TOTAL_BYTES) {
                        tooLarge = true
                        break
                    }
                    entries[entry.name] = data
                    totalBytes += data.size
                }
            }
        } catch (e: Exception) {
            // 非完整 zip，下面按无内容处理
        }
        if (tooLarge) {
            // 已超出单条目/总量上限：不再基于不完整的条目构建章节，明确告诉用户内容未完整加载
            titles.add("正文")
            texts.add("（EPUB 内容超过大小上限，后续内容未加载，无法完整阅读）")
            return
        }
        val containerText = entries.entries
            .firstOrNull { it.key.equals("META-INF/container.xml", ignoreCase = true) }
            ?.value?.let { String(it, Charsets.UTF_8) }
        val opfPath = containerText?.let {
            Regex("full-path\\s*=\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1)
        }
        val opfBytes = opfPath?.let { entries[it] }
            ?: entries.entries.firstOrNull { it.key.endsWith(".opf", ignoreCase = true) }?.value
        if (opfBytes == null) {
            titles.add("正文")
            texts.add("（无法解析 EPUB 内容）")
            return
        }
        val opf = String(opfBytes, Charsets.UTF_8)
        val opfDir = opfPath?.substringBeforeLast('/', "") ?: ""

        val manifest = HashMap<String, String>()
        Regex("<item\\b[^>]*>").findAll(opf).forEach { m ->
            val tag = m.value
            val id = attr(tag, "id")
            val href = attr(tag, "href")
            val mediaType = attr(tag, "media-type") ?: ""
            if (id != null && href != null &&
                (mediaType.contains("html") || href.endsWith(".xhtml", true) ||
                    href.endsWith(".html", true) || href.endsWith(".htm", true))
            ) {
                manifest[id] = href
            }
        }
        val spineIds = Regex("<itemref\\b[^>]*>").findAll(opf)
            .mapNotNull { attr(it.value, "idref") }
            .toList()

        val ncxTitles = HashMap<String, String>()
        val ncxEntry = entries.entries.firstOrNull { it.key.endsWith(".ncx", ignoreCase = true) }
        if (ncxEntry != null) {
            val ncx = String(ncxEntry.value, Charsets.UTF_8)
            Regex("<navPoint\\b[\\s\\S]*?</navPoint>").findAll(ncx).forEach { m ->
                val block = m.value
                val label = Regex("<text>\\s*([\\s\\S]*?)\\s*</text>").find(block)?.groupValues?.get(1)
                    ?.let { unescapeHtml(stripTags(it)).trim() }
                val src = Regex("src\\s*=\\s*\"([^\"#]+)").find(block)?.groupValues?.get(1)
                if (!label.isNullOrBlank() && src != null) {
                    ncxTitles[src.substringAfterLast('/')] = label
                }
            }
        }

        var chapterNo = 0
        for (idref in spineIds) {
            val href = manifest[idref] ?: continue
            val exactName = resolvePath(opfDir, href)
            val content = entries[exactName]
                ?: entries[href]
                ?: entries.entries.firstOrNull {
                    it.key.equals(href, ignoreCase = true) ||
                        it.key.endsWith("/$href", ignoreCase = true)
                }?.value
                ?: continue
            val html = String(content, Charsets.UTF_8)
            var text = htmlToText(html)
            if (text.isBlank()) continue
            chapterNo++
            val heading = ncxTitles[href.substringAfterLast('/')]
                ?: Regex("<h[1-3][^>]*>([\\s\\S]*?)</h[1-3]>").find(html)?.groupValues?.get(1)
                    ?.let { unescapeHtml(stripTags(it)).trim() }?.take(40)?.ifBlank { null }
            val chapterTitle = heading ?: "第 $chapterNo 章"
            // 去掉正文开头与章节标题重复的那一行（阅读器会单独渲染标题）
            val firstLine = text.lineSequence().firstOrNull()?.trim().orEmpty()
            if (heading != null && firstLine.isNotEmpty() &&
                (firstLine == heading || firstLine.startsWith(heading))
            ) {
                text = text.removePrefix(firstLine).trimStart('\n', ' ', '\u3000')
            }
            titles.add(chapterTitle)
            texts.add(text)
        }
        if (titles.isEmpty()) {
            val all = entries.values.joinToString("\n") { htmlToText(String(it, Charsets.UTF_8)) }
            titles.add("正文")
            texts.add(all.ifBlank { "（空）" })
        }
    }

    private fun resolvePath(dir: String, href: String): String {
        val parts = ArrayList<String>()
        if (dir.isNotEmpty()) parts.addAll(dir.split('/').filter { it.isNotEmpty() })
        for (segment in href.split('/')) {
            when (segment) {
                "", "." -> {}
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.size - 1)
                else -> parts.add(segment)
            }
        }
        return parts.joinToString("/")
    }

    private fun attr(tag: String, name: String): String? =
        Regex("$name\\s*=\\s*\"([^\"]*)\"").find(tag)?.groupValues?.get(1)
            ?: Regex("$name\\s*=\\s*'([^']*)'").find(tag)?.groupValues?.get(1)
}

private fun stripTags(html: String): String =
    html.replace(Regex("<[^>]+>"), "")

private fun htmlToText(html: String): String {
    var s = html
    s = s.replace(Regex("(?is)<(script|style|head)[^>]*>.*?</\\1>"), "")
    s = s.replace(Regex("(?i)<br\\s*/?>"), "\n")
    s = s.replace(Regex("(?i)</(p|div|h[1-6]|li|tr|section|article|blockquote|pre)\\s*>"), "\n")
    s = s.replace(Regex("(?i)<(p|div|h[1-6]|li|tr|section|article|blockquote|pre)(\\s[^>]*)?>"), "\n")
    s = stripTags(s)
    s = unescapeHtml(s)
    s = s.replace('\u00A0', ' ').replace("\r\n", "\n").replace('\r', '\n')
    val lines = s.split('\n').map { it.trim() }
    return lines.joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim()
}

private fun unescapeHtml(text: String): String {
    var s = text
        .replace("&nbsp;", " ")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&mdash;", "—")
        .replace("&hellip;", "…")
        .replace("&ldquo;", "“")
        .replace("&rdquo;", "”")
        .replace("&amp;", "&")
    s = Regex("&#x([0-9a-fA-F]+);").replace(s) { m ->
        m.groupValues[1].toIntOrNull(16)?.let { String(Character.toChars(it)) } ?: m.value
    }
    s = Regex("&#(\\d+);").replace(s) { m ->
        m.groupValues[1].toIntOrNull()?.let { String(Character.toChars(it)) } ?: m.value
    }
    return s
}
