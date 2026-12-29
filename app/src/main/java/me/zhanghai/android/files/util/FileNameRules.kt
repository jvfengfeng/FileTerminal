package me.zhanghai.android.files.util

/**
 * 文件名边界纯逻辑（第 93 批）：Linux/ext4 单文件名上限 255 字节（UTF-8 计）。
 * 超长名当前对话框放行后到 rename 才抛 ENAMETOOLONG 无明确提示；此处仅供对话框提前拦截，
 * 不改变既有特殊字符校验（slash/NUL）与重名校验口径。无 Android 依赖，便于单测。
 */
object FileNameRules {

    /** ext4 上限：单个文件名最多 255 字节。 */
    const val MAX_NAME_BYTES: Int = 255

    /** 名称 UTF-8 字节数（手工核算测试基准；空串为 0）。 */
    fun utf8ByteCount(name: String): Int = name.toByteArray(Charsets.UTF_8).size

    /** 第 109 批：保留名 "."/".."（经 trim 后）不合法；其余（尾点、首尾空格已由对话框 trim）按既有口径放行。 */
    fun isReservedName(name: String): Boolean = name == "." || name == ".."

    /** 合法单文件名：非空、非保留名、无 NUL、无 '/'。控制字符（除 NUL）与既有 asFileNameOrNull 口径一致放行，
     *  仅路径分隔与保留名在此拦截，避免误杀编辑器等合法控制字符名。 */
    // 第220批：反斜杠与斜杠同为路径分隔拦截（与保险箱及本地批量重命名口径一致，原本地单名校验只拦斜杠、反斜杠名直达 Job）；全角空格归一为半角后判定，纯全角空格归一为空不再当非空名放行
    fun isValidSingleName(name: String): Boolean {
        val unified = name.replace(chr(12288), ' ')
        return unified.isNotEmpty() && unified.trim() != "" && !isReservedName(unified) && !unified.contains(chr(0)) && !unified.contains('/') && !unified.contains(chr(92))
    }

    // 第220批：超长名按 UTF-8 字节截断（纯逻辑）。原粘贴归一按字符截 255，三字节字符 255 字 = 765 字节仍超 ext4 上限到 Job 才失败；按字节截断且不切断多字节字符，保留扩展名口径不变（纯截尾）。
    fun truncateToMaxBytes(name: String, maxBytes: Int = MAX_NAME_BYTES): String {
        val limit = maxBytes.coerceAtLeast(0)
        if (utf8ByteCount(name) <= limit) return name
        val sb = StringBuilder()
        var used = 0
        for (ch in name) {
            val b = ch.toString().toByteArray(Charsets.UTF_8).size
            if (used + b > limit) break
            sb.append(ch)
            used += b
        }
        return sb.toString()
    }

    /** 是否在 255 字节内。空名不在此处判（对话框空名另有提示），本判定空名返回 false 与整体校验一致。 */
    fun isWithinMaxBytes(name: String): Boolean = name.isNotEmpty() && utf8ByteCount(name) <= MAX_NAME_BYTES

    /** 是否过长（>255 字节）。超长纯由字节数判定，与字符个数无关（中英混排以字节为准）。 */
    fun isTooLong(name: String): Boolean = utf8ByteCount(name) > MAX_NAME_BYTES
}
