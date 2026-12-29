package me.zhanghai.android.files.filejob

/** 文件任务冲突重命名纯逻辑（第211批）：冲突弹窗新名只作单级文件名使用，
 *  不允许路径段、分隔符或控制符把目标带出当前同级目录；净化结果为空回退原名。 */
object FileJobConflictRenameRules {

    /** 归一冲突新名：分隔符与控制符折为空格，折叠连续空白并裁剪首尾；结果为空返回兜底原名。 */
    fun normalizeRenameName(rawName: String?, fallbackName: String): String {
        val sb = StringBuilder()
        var pendingSpace = false
        var hasContent = false
        for (ch in rawName.orEmpty()) {
            if (ch == '/' || ch == '\\' || ch.code < 0x20) {
                if (hasContent) pendingSpace = true
                continue
            }
            if (ch.isWhitespace()) {
                if (hasContent) pendingSpace = true
                continue
            }
            if (pendingSpace) {
                sb.append(' ')
                pendingSpace = false
            }
            sb.append(ch)
            hasContent = true
        }
        val cleaned = sb.toString()
        return if (cleaned.isEmpty()) fallbackName else cleaned
    }
}
