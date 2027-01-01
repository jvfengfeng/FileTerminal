package me.zhanghai.android.files.library

import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale

/** 文件 SHA-256 校验的纯逻辑（第 56 批）：流式计算、十六进制格式化、期望值规范化与比对。不触 Android 类型，便于单测。 */
object FileHash {
    const val BUFFER_SIZE = 64 * 1024

    /** 一次性计算字节数组的 SHA-256 十六进制串（小写）。 */
    fun sha256Hex(bytes: ByteArray): String = formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))

    /** 把摘要字节格式化为小写十六进制串（无分隔符）。 */
    fun formatHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) sb.append(String.format(Locale.ROOT, "%02x", b.toInt() and 0xFF))
        return sb.toString()
    }

    /** 期望值规范化：去掉全部空白（空格/制表/换行等）、转小写。粘贴时可能带"0x"前缀，一并去掉。 */
    fun normalizeExpected(raw: String): String {
        var s = raw.filter { !it.isWhitespace() }.lowercase(Locale.ROOT)
        if (s.startsWith("0x")) s = s.substring(2)
        return s
    }

    enum class Compare { MATCH, MISMATCH, EMPTY_EXPECTED }

    /** 比较真实哈希与用户粘贴的期望值（先规范化期望值；真实值也规范化以兼容大小写）。 */
    fun compare(actualHex: String, expectedRaw: String): Compare {
        val expected = normalizeExpected(expectedRaw)
        if (expected.isEmpty()) return Compare.EMPTY_EXPECTED
        return if (normalizeExpected(actualHex) == expected) Compare.MATCH else Compare.MISMATCH
    }

    /** 比对结果的界面文案（与单测逐字对齐）。 */
    fun compareText(result: Compare): String = when (result) {
        Compare.MATCH -> "与期望值一致"
        Compare.MISMATCH -> "与期望值不一致"
        Compare.EMPTY_EXPECTED -> "请输入期望值进行比对"
    }

    /** 已处理字节数 → 百分比；总数未知（<=0）时返回 -1 表示不确定。 */
    fun progressPercent(doneBytes: Long, totalBytes: Long): Int =
        if (totalBytes <= 0L) -1 else ((doneBytes * 100L / totalBytes).toInt().coerceIn(0, 100))

    /** 进度区文案：有总数显示百分比，无总数只显示已读字节。 */
    fun progressText(doneBytes: Long, totalBytes: Long): String {
        val pct = progressPercent(doneBytes, totalBytes)
        return if (pct < 0) "已读取 ${formatBytes(doneBytes)}" else "已读取 ${formatBytes(doneBytes)}（${pct}%）"
    }

    fun formatBytes(bytes: Long): String = when {
        bytes < 0L -> "未知大小"
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format(Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }

    /** 结果区文案：到底是哪个文件的哈希、完整串与多少字节。 */
    fun resultText(fileName: String, hex: String, sizeBytes: Long): String =
        "「$fileName」的 SHA-256（${formatBytes(sizeBytes)}）：\n$hex"

    // 第291批：哈希展示截断纯逻辑。完整 64 位十六进制在窄宽弹窗折行挤压比对区，
    // 此口径仅界面展示截为首尾各保留段并以省略号连，复制仍用完整串；
    // 短串（总长不超首尾合计）原样返，不误截。阈值与标准 SHA-256 64 位对齐。
    const val DISPLAY_HEX_HEAD_CHARS: Int = 16
    const val DISPLAY_HEX_TAIL_CHARS: Int = 16

    fun displayHex(hex: String?): String {
        val full = hex.orEmpty().trim()
        if (full.length <= DISPLAY_HEX_HEAD_CHARS + DISPLAY_HEX_TAIL_CHARS) return full
        val head = full.substring(0, DISPLAY_HEX_HEAD_CHARS)
        val tail = full.substring(full.length - DISPLAY_HEX_TAIL_CHARS)
        return head + "…" + tail
    }

    // 第400批：哈希弹窗首行与结果行去重。首行报文件名，结果区只回 SHA-256（大小）加展示截断串，文件名不再于结果行重复。
    fun titleLine400(fileName: String): String = fileName.trim()

    fun resultLine400(hex: String?, sizeBytes: Long): String = "SHA-256（" + formatBytes(sizeBytes) + "）：\n" + displayHex(hex)

    /** 复制口径：永远复制完整十六进制串（trim 后），不以展示截断串代替。 */
    fun copyHex(hex: String?): String = hex.orEmpty().trim()

    // 第338批：哈希错误行展示纯逻辑。失败消息直拼异常全量文案（含长绝对路径）于无行数上限文本中撑高弹窗并挤压比对区；
    // 此口径保留首尾各段（路径尾段最具可读性），超上限省略号连，短消息原样。
    const val ERROR_TEXT_MAX_CHARS: Int = 120

    fun errorText338(message: String?): String {
        val raw = message?.trim().orEmpty()
        if (raw.length <= ERROR_TEXT_MAX_CHARS) return raw
        val head = (ERROR_TEXT_MAX_CHARS - 1) / 2
        val tail = ERROR_TEXT_MAX_CHARS - 1 - head
        return raw.substring(0, head) + '\u2026' + raw.substring(raw.length - tail)
    }

    class CancelledException : Exception("哈希计算已取消")
    class LockedException : Exception("保险箱已上锁，哈希计算已中止")

    // 连续零字节读的上限（第175批）：个别流一次 read 返回 0 表示未到文件尾；
    // 若无限重试会空转，若当文件尾则会把截断内容当完整文件算出错误哈希。超过上限按读取异常报错。
    const val MAX_CONSECUTIVE_ZERO_READS = 1000

    /**
     * 流式计算：分块读 [input] 并更新摘要；[onProgress] 回调已读字节数。
     * 每块检查 [isCancelled]（用户取消）与 [stillValid]（保险箱仍解锁）；
     * 返回（小写十六进制串, 实际读取字节数）。调用方负责关闭 input。
     */
    fun computeSha256(
        input: InputStream,
        isCancelled: () -> Boolean = { false },
        stillValid: () -> Boolean = { true },
        onProgress: (Long) -> Unit = {}
    ): Pair<String, Long> {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        var done = 0L
        var zeroReads = 0
        while (true) {
            if (isCancelled()) throw CancelledException()
            if (!stillValid()) throw LockedException()
            val n = input.read(buffer)
            if (n < 0) break
            if (n == 0) {
                zeroReads++
                if (zeroReads > MAX_CONSECUTIVE_ZERO_READS) {
                    throw IOException("读取连续返回 0 字节，无法继续计算哈希")
                }
                continue
            }
            zeroReads = 0
            digest.update(buffer, 0, n)
            done += n
            onProgress(done)
        }
        return formatHex(digest.digest()) to done
    }
}
