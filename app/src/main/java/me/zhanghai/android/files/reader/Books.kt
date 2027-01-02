/*
 * 小说解析：TXT（编码识别 + 正则分章）与 EPUB（ZIP 内 container/OPF/spine 解析为纯文本章节）。
 * 数据来源既可以是普通本地文件（f:/abs/path），也可以是保险箱节点（v:/nodeId）。
 */

package me.zhanghai.android.files.reader

import android.content.Context
import me.zhanghai.android.files.core.content.ContentStores
import me.zhanghai.android.files.core.media.MediaFileClassifier
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.zip.ZipInputStream

private const val MAX_EPUB_ENTRY_BYTES = 8 * 1024 * 1024
private const val MAX_EPUB_TOTAL_BYTES = 64 * 1024 * 1024
/** EPUB 元数据（container.xml / OPF / NCX）单文件与总量上限。 */
private const val MAX_EPUB_META_ENTRY_BYTES = 4 * 1024 * 1024
private const val MAX_EPUB_META_TOTAL_BYTES = 8 * 1024 * 1024

interface Book {
    val title: String
    val chapterCount: Int
    fun chapterTitle(index: Int): String
    fun chapterText(index: Int): String
}

object BookLoader {
    private const val MAX_BOOK_BYTES = 128 * 1024 * 1024

    fun extensionOf(name: String): String = MediaFileClassifier.extensionOf(name)

    fun isNovelFile(name: String): Boolean = MediaFileClassifier.isNovelFile(name)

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
            val reader = ContentStores.vault?.openReader(nodeId)
                ?: throw IllegalStateException("无法打开保险箱文件")
            reader.use { readAll(it.inputStream()) }
        } else {
            // 与保险箱一致：本地书籍最多读取 MAX_BOOK_BYTES，避免超大文件 OOM
            FileInputStream(File(key.removePrefix("f:"))).use { readAll(it) }
        }
            // 优先用真实文件名（保险箱节点名 / 本地文件名），它们带扩展名
        val realFileName = if (key.startsWith("v:")) {
            ContentStores.vault?.findNode(key.substring(2))?.name
        } else {
            File(key.removePrefix("f:")).name
        }
        val name = realFileName?.takeIf { it.isNotBlank() }
            ?: nameHint.ifBlank { key.substringAfterLast('/') }
        val title = titleFromFileName(name)
        // 第166批：无扩展名（或扩展名缺失）文件按内容嗅探——EPUB 本质是 ZIP，头两字节为 PK 时按 EPUB 解析，
        // 避免改名去扩展名的 epub 被当 TXT 显示二进制乱码；嗅探仅在无 epub 扩展名时启用，不影响既有路径。
        val looksEpub = extensionOf(name) == "epub" || (extensionOf(name).isEmpty() && bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4b.toByte())
        return if (looksEpub) EpubBook(title, bytes) else TxtBook(title, bytes)
    }
}

/** 第125批（CI #224 修正）：无 BOM 的 UTF-16 启发式（纯逻辑），两级判据互补：
 * 1) ASCII 主导文本（旧口径）：样本每对字节单侧为 0x00（LE 低位非零/高位零，BE 反之）。纯 ASCII 的
 *    UTF-16LE/BE 本身能通过严格 UTF-8（0x00 合法），故此级须在 UTF-8 尝试前先行拦截，否则永不生效（CI #224）。
 * 2) 汉字主导文本：样本每对按某端序拼出的码位全部落在可打印 ASCII/CJK 常用区且另一端序不全命中
 *    （中文 UTF-16 高字节为 0x4E-0x9F 而非 0x00，旧“单侧零”判据必然漏判）。此级只在严格 UTF-8 失败后兜底，
 *    且 GBK 中文样本两端序均不全命中、不会误判；UTF-8 中文在第一级不命中、第二级也不全命中。
 * 样本取前 64 字节；纯逻辑无 IO，可单测。 */
private fun isPlausibleTextCodePoint(cp: Int): Boolean =
    cp in 0x20..0x7E || cp == 0x09 || cp == 0x0A || cp == 0x0D ||
        cp in 0x3000..0x303F || cp in 0x4E00..0x9FFF || cp in 0xFF00..0xFF65

/** 一级判据：样本单侧零分布（纯 ASCII UTF-16）。 */
private fun hasAsciiUtf16ZeroPattern(bytes: ByteArray): Boolean {
    if (bytes.size < 8 || bytes.size % 2 != 0) return false
    val sample = minOf(bytes.size, 64)
    var le = 0
    var be = 0
    var i = 0
    while (i + 1 < sample) {
        val b0 = bytes[i].toInt() and 0xFF
        val b1 = bytes[i + 1].toInt() and 0xFF
        if (b1 == 0 && b0 != 0) le++
        if (b0 == 0 && b1 != 0) be++
        i += 2
    }
    val pairs = sample / 2
    return pairs >= 4 && (le == pairs || be == pairs)
}

/** 二级判据端序：1=LE、-1=BE、0=不命中/两端序都全命中（歧义不判）。至少 8 对样本。 */
private fun plausibleUtf16Endianness(bytes: ByteArray): Int {
    if (bytes.size < 16 || bytes.size % 2 != 0) return 0
    val sample = minOf(bytes.size, 64)
    var leOk = true
    var beOk = true
    var i = 0
    while (i + 1 < sample) {
        val b0 = bytes[i].toInt() and 0xFF
        val b1 = bytes[i + 1].toInt() and 0xFF
        if (!isPlausibleTextCodePoint(b0 or (b1 shl 8))) leOk = false
        if (!isPlausibleTextCodePoint((b0 shl 8) or b1)) beOk = false
        i += 2
    }
    return when {
        leOk && !beOk -> 1
        beOk && !leOk -> -1
        else -> 0
    }
}

fun looksLikeUtf16WithoutBom(bytes: ByteArray): Boolean =
    hasAsciiUtf16ZeroPattern(bytes) || plausibleUtf16Endianness(bytes) != 0

/** 文本编码识别：BOM → 一级 ASCII-UTF16 先行拦截 → 严格 UTF-8 → 二级汉字-UTF16 兜底 → GBK → Latin-1。 */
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
    // CI #224：一级判据命中多为纯 ASCII UTF-16，其字节本身可通过严格 UTF-8（NUL 合法），
    // 若先走 UTF-8 分支永远轮不到启发式——必须先行拦截（样本单侧零分布对普通 UTF-8/GBK 文本不成立）。
    if (hasAsciiUtf16ZeroPattern(bytes)) {
        val be = (bytes[0].toInt() and 0xFF) == 0
        return try {
            String(bytes, if (be) Charsets.UTF_16BE else Charsets.UTF_16LE)
        } catch (e: Exception) {
            String(bytes, Charsets.ISO_8859_1)
        }
    }
    return try {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        decoder.decode(ByteBuffer.wrap(bytes)).toString()
    } catch (e: Exception) {
        // 二级判据：汉字 UTF-16 高字节非零、旧单侧零判据漏判；端序唯一全命中才解码，GBK 两端序不全命中不受影响
        val endianness = plausibleUtf16Endianness(bytes)
        if (endianness != 0) {
            return try {
                String(bytes, if (endianness < 0) Charsets.UTF_16BE else Charsets.UTF_16LE)
            } catch (e2: Exception) {
                String(bytes, Charsets.ISO_8859_1)
            }
        }
        try {
            String(bytes, charset("GBK"))
        } catch (e2: Exception) {
            String(bytes, Charsets.ISO_8859_1)
        }
    }
}

/** Batch278: no-heading chunk boundary and EPUB declared charset pure logic. */
object TxtChunkRules {
    fun chunkEnd(fullText: String, start: Int, chunkTarget: Int): Int {
        val len = fullText.length
        if (len <= start || chunkTarget <= 0) return len
        val rough = minOf(len, start + chunkTarget)
        if (rough >= len) return len
        val after = fullText.indexOf('\n', rough)
        val before = fullText.lastIndexOf('\n', rough)
        val lo = start + chunkTarget / 2
        val hi = start + chunkTarget + chunkTarget / 2
        val chosen = when {
            after >= 0 && (after <= hi || before < lo) -> after + 1
            before > start -> before + 1
            else -> rough
        }
        val hard = minOf(len, start + chunkTarget * 2)
        return chosen.coerceIn(start + 1, hard)
    }
    fun declaredCharsetName(htmlHead: String): String? {
        val m = Regex("(?i)charset\\s*=\\s*['\"]?([A-Za-z0-9._-]+)").find(htmlHead) ?: return null
        val raw = m.groupValues.getOrNull(1) ?: return null
        return normalizeDeclaredCharset(raw)
    }
    fun normalizeDeclaredCharset(raw: String): String? = when (raw.trim().uppercase(java.util.Locale.ROOT)) {
        "UTF-8", "UTF8" -> "UTF-8"
        "GBK", "GB2312", "GB18030", "CP936" -> "GBK"
        "UTF-16LE" -> "UTF-16LE"
        "UTF-16BE" -> "UTF-16BE"
        "ISO-8859-1", "LATIN1", "WINDOWS-1252" -> "ISO-8859-1"
        else -> null
    }
    fun decodeEpubContent(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        val headLen = minOf(bytes.size, 1024)
        val head = String(bytes, 0, headLen, Charsets.ISO_8859_1)
        val declared = declaredCharsetName(head)
        if (declared != null) {
            return try { String(bytes, charset(declared)) } catch (e: Exception) { String(bytes, Charsets.UTF_8) }
        }
        return try {
            val dec = Charsets.UTF_8.newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT).onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            dec.decode(java.nio.ByteBuffer.wrap(bytes)).toString()
        } catch (e: Exception) {
            try { String(bytes, charset("GBK")) } catch (e2: Exception) { String(bytes, Charsets.ISO_8859_1) }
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
            // 第125批：过滤括号注释/引用行（ChapterSplitGuard）——正文里的（第一章…）说明行不再误切成章；既有长度口径不变
            .filter { ChapterSplitGuard.isChapterHeadingLine(it.second) }
            .toList()
        if (marks.isEmpty()) {
            val chunk = 4000
            var start = 0
            var index = 1
            while (start < text.length) {
                val end = TxtChunkRules.chunkEnd(text, start, chunk)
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

    override fun chapterTitle(index: Int): String =
        chapters.getOrNull(ReaderBounds.safeChapterIndex(index, chapters.size))?.title ?: "正文"

    override fun chapterText(index: Int): String {
        val c = chapters.getOrNull(ReaderBounds.safeChapterIndex(index, chapters.size)) ?: return ""
        return text.substring(c.start.coerceIn(0, text.length), c.end.coerceIn(c.start.coerceIn(0, text.length), text.length)).trim()
    }
}

class EpubBook(override val title: String, private val bytes: ByteArray) : Book {
    private val titles = ArrayList<String>()
    private val texts = ArrayList<String>()

    init {
        parse()
    }

    override val chapterCount: Int get() = titles.size

    override fun chapterTitle(index: Int): String =
        titles.getOrNull(ReaderBounds.safeChapterIndex(index, titles.size)) ?: "正文"

    override fun chapterText(index: Int): String =
        texts.getOrNull(ReaderBounds.safeChapterIndex(index, texts.size)) ?: ""

    private fun parse() {
        // 第一遍：只读取元数据文件（container.xml / *.opf / *.ncx），跳过封面图片等大资源，
        // 避免正文很小的 EPUB 因内含大图被误判为“内容超过大小上限”。
        val meta = LinkedHashMap<String, ByteArray>()
        var metaTotal = 0L
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    if (!isMetadataName(entry.name)) continue
                    val data = try {
                        BookLoader.readAll(zip, MAX_EPUB_META_ENTRY_BYTES)
                    } catch (e: IOException) {
                        continue
                    }
                    if (metaTotal + data.size > MAX_EPUB_META_TOTAL_BYTES) continue
                    meta[entry.name] = data
                    metaTotal += data.size
                }
            }
        } catch (e: IOException) {
            // 非法/损坏的 ZIP：保留已读到的元数据，后续按无法解析处理；Error 不吞噬
        }

        val containerText = meta.entries
            .firstOrNull { it.key.equals("META-INF/container.xml", ignoreCase = true) }
            ?.value?.let { String(it, Charsets.UTF_8) }
        val opfPath = containerText?.let {
            Regex("full-path\\s*=\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1)
        }
        val opfBytes = opfPath?.let { meta[it] }
            ?: meta.entries.firstOrNull { it.key.endsWith(".opf", ignoreCase = true) }?.value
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
            .filter { attr(it.value, "linear")?.equals("no", ignoreCase = true) != true }
            .mapNotNull { attr(it.value, "idref") }
            .toList()

        val ncxTitles = HashMap<String, String>()
        val ncxEntry = meta.entries.firstOrNull { it.key.endsWith(".ncx", ignoreCase = true) }
        if (ncxEntry != null) {
            val ncx = String(ncxEntry.value, Charsets.UTF_8)
            ncxTitles.putAll(EpubTitleRules.parseNcxTitles(ncx, EpubTitleRules.dirOf(ncxEntry.key)))
        }

        val spineDocs = ArrayList<Pair<String, String>>() // href -> 解析后的完整路径
        for (idref in spineIds) {
            val href = manifest[idref] ?: continue
            spineDocs.add(href to resolvePath(opfDir, href))
        }

        // 第二遍：只加载 spine 指向的正文章节文档，其它资源（图片/样式/字体）完全跳过
        val docs = LinkedHashMap<String, ByteArray>()
        var docsTotal = 0L
        var docsTooLarge = false
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val name = entry.name
                    val needed = if (spineDocs.isNotEmpty()) {
                        matchesSpineDoc(name, spineDocs)
                    } else {
                        isHtmlName(name)
                    }
                    if (!needed) continue
                    val data = try {
                        BookLoader.readAll(zip, MAX_EPUB_ENTRY_BYTES)
                    } catch (e: IOException) {
                        docsTooLarge = true
                        break
                    }
                    if (docsTotal + data.size > MAX_EPUB_TOTAL_BYTES) {
                        docsTooLarge = true
                        break
                    }
                    docs[name] = data
                    docsTotal += data.size
                }
            }
        } catch (e: IOException) {
            // 非法/损坏的 ZIP：使用已解析出的正文章节；Error（如 OOM）不吞噬
        }
        if (docsTooLarge) {
            // 正文章节本身超出单章/总大小上限：明确告知内容未完整加载
            titles.add("正文")
            texts.add("（EPUB 内容超过大小上限，后续内容未加载，无法完整阅读）")
            return
        }

        var chapterNo = 0
        for ((href, exactName) in spineDocs) {
            val content = docs[exactName]
                ?: docs[href]
                ?: docs.entries.firstOrNull {
                    it.key.equals(href, ignoreCase = true) ||
                        it.key.equals(exactName, ignoreCase = true) ||
                        it.key.endsWith("/$href", ignoreCase = true) ||
                        it.key.endsWith("/$exactName", ignoreCase = true)
                }?.value
            if (content == null) {
                // 第499批：缺失 spine 文档与空文档同口径留空章占位（第125批），直接跳过会让其后章节序号与 NCX 标题
                // 整体错位一章、目录点头却跳错章且静默丢章。占位保留序号对位并明确标示缺失类别，不静默。
                chapterNo++
                val missingHeading = EpubTitleRules.titleFor(ncxTitles, EpubTitleRules.spineKey(opfDir, href), href)
                titles.add(missingHeading ?: "第 $chapterNo 章")
                texts.add("（本章内容缺失，EPUB 内未找到对应文档）")
                continue
            }
            val html = TxtChunkRules.decodeEpubContent(content)
            var text = htmlToText(html)
            // 第125批：EPUB 空 spine 文档不再整条跳过——跳过会让后续章节序号/NCX 标题对位错一章（目录点第 N 章跳到错章）。
            // 改为保留为空章（标题照常登记、正文空串），目录与正文由同一计数推进；纯空白文档（含仅图片/封面页）以空正文占位，不再吞掉。
            if (text.isBlank()) {
                chapterNo++
                val emptyHeading = EpubTitleRules.titleFor(ncxTitles, EpubTitleRules.spineKey(opfDir, href), href)
                    ?: Regex("<h[1-3][^>]*>([\\s\\S]*?)</h[1-3]>").find(html)?.groupValues?.get(1)
                        ?.let { unescapeHtml(stripTags(it)).trim() }?.take(40)?.ifBlank { null }
                titles.add(emptyHeading ?: "第 $chapterNo 章")
                texts.add("")
                continue
            }
            chapterNo++
            val heading = EpubTitleRules.titleFor(ncxTitles, EpubTitleRules.spineKey(opfDir, href), href)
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
            val all = docs.values.joinToString("\n") { htmlToText(TxtChunkRules.decodeEpubContent(it)) }
            titles.add("正文")
            texts.add(all.ifBlank { "（空）" })
        }
    }

    private fun isMetadataName(name: String): Boolean =
        name.equals("META-INF/container.xml", ignoreCase = true) ||
            name.endsWith(".opf", ignoreCase = true) ||
            name.endsWith(".ncx", ignoreCase = true)

    private fun isHtmlName(name: String): Boolean =
        name.endsWith(".xhtml", ignoreCase = true) ||
            name.endsWith(".html", ignoreCase = true) ||
            name.endsWith(".htm", ignoreCase = true)

    private fun matchesSpineDoc(entryName: String, spineDocs: List<Pair<String, String>>): Boolean {
        for ((href, exact) in spineDocs) {
            if (entryName == exact || entryName == href) return true
            if (entryName.equals(exact, ignoreCase = true) || entryName.equals(href, ignoreCase = true)) return true
            if (entryName.endsWith("/$href", ignoreCase = true) ||
                entryName.endsWith("/$exact", ignoreCase = true)
            ) return true
        }
        return false
    }

    // 第203批：委托 EpubTitleRules 统一解码与规范化（百分号解码、去 fragment、.. 钳制），与 NCX 键同口径
    private fun resolvePath(dir: String, href: String): String = EpubTitleRules.resolveRef(dir, href)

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
        numericEntityOrSelf(m.groupValues[1], 16, m.value)
    }
    s = Regex("&#(\\d+);").replace(s) { m ->
        numericEntityOrSelf(m.groupValues[1], 10, m.value)
    }
    return s
}

private fun numericEntityOrSelf(raw: String, radix: Int, fallback: String): String {
    val cp = raw.toIntOrNull(radix) ?: return fallback
    if (cp < 0 || cp > 0x10FFFF || cp in 0xD800..0xDFFF) return fallback
    return try { String(Character.toChars(cp)) } catch (e: Exception) { fallback }
}
