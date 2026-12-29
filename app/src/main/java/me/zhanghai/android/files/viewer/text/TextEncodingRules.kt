package me.zhanghai.android.files.viewer.text

import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * 文本编辑器编码识别纯逻辑（第 151 批）：本地阅读器 decodeText 的同口径子集，
 * 供编辑器打开时定初始编码并按所选编码回写，避免 GBK 文件被当作 UTF-8 替换字符解码后
 * 再以 UTF-8 静默改编码保存。仅依赖 java.nio/java.charset，可单测。
 * 顺序：BOM（UTF-8/UTF-16LE/UTF-16BE）-> 纯 ASCII 的无 BOM UTF-16 先行拦截
 * （其 NUL 字节能通过严格 UTF-8）-> 严格 UTF-8 -> 汉字 UTF-16 端序兜底 -> GBK。
 */
object TextEncodingRules {

    const val UTF8_NAME: String = "UTF-8"
    const val UTF16LE_NAME: String = "UTF-16LE"
    const val UTF16BE_NAME: String = "UTF-16BE"
    const val GBK_NAME: String = "GBK"

    // 第225批：保存回写编码名须与菜单项标题同口径。Charset.forName 的规范名各实现大体一致，
    // 但个别别名（如 cp932 的规范名）与打开识别名可能不一致；菜单勾选按规范名查找，
    // 故保存侧统一经 canonicalCharsetName 归一（规范名），避免勾选找不到而崩溃或错勾。
    fun canonicalCharsetName(charsetName: String): String = charsetOrDefault(charsetName).name()

    // 第225批：大文件拒绝打开的提示文案（纯逻辑）。原仅以英文 IOException 上屏，
    // 用户看不懂且不知上限；统一给出中文含上限数值，与既有 1 MiB 门槛同口径（不截断打开，仍拒绝）。
    fun tooLargeMessage(sizeBytes: Long, maxBytes: Long): String =
        "文件过大（" + sizeBytes + " 字节），超过编辑上限 " + maxBytes + " 字节，无法打开编辑"

    /** 识别字节应使用的编码名（回退 GBK，与阅读器口径一致）。 */
    fun detectCharsetName(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) {
            return UTF8_NAME
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return UTF16LE_NAME
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return UTF16BE_NAME
        }
        if (hasAsciiUtf16ZeroPattern(bytes)) {
            val be = (bytes[0].toInt() and 0xFF) == 0
            return if (be) UTF16BE_NAME else UTF16LE_NAME
        }
        if (isStrictUtf8(bytes)) {
            return UTF8_NAME
        }
        val endianness = plausibleUtf16Endianness(bytes)
        if (endianness == 1) return UTF16LE_NAME
        if (endianness == -1) return UTF16BE_NAME
        return GBK_NAME
    }

    /** 按编码名解码并剥离与该编码匹配的 BOM（避免 BOM 字符进编辑区并被回写进文件）。 */
    fun decodeBytes(bytes: ByteArray, charsetName: String): String {
        val skip = when (charsetName) {
            UTF8_NAME -> if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() &&
                bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
            ) {
                3
            } else {
                0
            }
            UTF16LE_NAME -> if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xFE.toByte()
            ) {
                2
            } else {
                0
            }
            UTF16BE_NAME -> if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() &&
                bytes[1] == 0xFF.toByte()
            ) {
                2
            } else {
                0
            }
            else -> 0
        }
        val charset = charsetOrDefault(charsetName)
        return String(bytes, skip, bytes.size - skip, charset)
    }

    /** 编码名转 Charset，未知或非法名回退 UTF-8（菜单选择项均来自可用编码表，正常不命中）。 */
    fun charsetOrDefault(charsetName: String): Charset =
        try {
            Charset.forName(charsetName)
        } catch (e: Exception) {
            Charsets.UTF_8
        }

    private fun isStrictUtf8(bytes: ByteArray): Boolean =
        try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
            true
        } catch (e: Exception) {
            false
        }

    private fun isPlausibleTextCodePoint(cp: Int): Boolean =
        cp in 0x20..0x7E || cp == 0x09 || cp == 0x0A || cp == 0x0D ||
            cp in 0x3000..0x303F || cp in 0x4E00..0x9FFF || cp in 0xFF00..0xFF65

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
}
