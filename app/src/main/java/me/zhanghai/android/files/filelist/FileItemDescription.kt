package me.zhanghai.android.files.filelist

/** 文件列表行副标题拼接纯逻辑（第 106 批）：过滤空段后用分隔符连接，
 *  避免时间/大小任一为空时出现悬空分隔符（如「 · 1.2 MB」）或双分隔符。 */
object FileItemDescription {
    fun join(parts: List<String>, separator: String): String =
        parts.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(separator)
}
