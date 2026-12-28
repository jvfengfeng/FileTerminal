package me.zhanghai.android.files.provider.document.resolver

import java.util.Locale

// 第183批：文档提供方行与未知大小纯逻辑（不作 Android 调用）：子项缺列跳行口径、负大小归一与进度分母口径。
object DocumentRowRules {

    /** 子项行是否可反查：文档 id 与显示名都非空才可用，缺任一列（提供方异常列或空值）跳过该行继续其余子项。 */
    fun isUsableChildRow(documentId: String?, displayName: String?): Boolean =
        !documentId.isNullOrEmpty() && !displayName.isNullOrEmpty()

    /** 文档大小归一：提供方未知大小以负数（常见 -1）或双零占位出现；负数归一为 -1 表示未知，双零保留为零字节由上层判空文件口径决定。 */
    fun normalizeSize(rawSize: Long?): Long {
        if (rawSize == null) return -1L
        return if (rawSize < 0L) -1L else rawSize
    }

    /** 拷贝进度分母：已知正大小原样返回；未知（负数）返回零表示不确定型进度，不以零冒充已完成总量。 */
    fun progressTotal(normalizedSize: Long): Long =
        if (normalizedSize > 0L) normalizedSize else 0L

    /** URI 解码容错判定（纯逻辑）：百分号编码不完整或非八进制十六进制字符或非 ASCII 时整名不可解，应回退原名而非抛错中断遍历。 */
    fun isDecodablePercentEncoding(encoded: String): Boolean {
        var index = 0
        val length = encoded.length
        while (index < length) {
            val ch = encoded[index]
            if (ch.code > 0x7F) return false
            if (ch == '%') {
                if (index + 2 >= length) return false
                if (!isHexDigit(encoded[index + 1]) || !isHexDigit(encoded[index + 2])) return false
                index += 3
            } else {
                index++
            }
        }
        return true
    }

    private fun isHexDigit(ch: Char): Boolean =
        (ch in '0'..'9') || (ch in 'A'..'F') || (ch in 'a'..'f')
}
