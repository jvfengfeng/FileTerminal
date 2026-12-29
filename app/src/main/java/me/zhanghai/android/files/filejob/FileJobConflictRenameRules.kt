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
        // 净化后仍不得含 ".." 穿越片段、不得以点开头（"."、".."/".hidden" 等会构成当前/上级目录或隐藏名）：
        // 先折掉全部 ".." 片段，再裁掉首部残留的点与空白；结果为空回退原名。
        var cleaned = sb.toString()
        while (cleaned.contains("..")) cleaned = cleaned.replace("..", "")
        cleaned = cleaned.trimStart('.', ' ')
        return if (cleaned.isEmpty()) fallbackName else cleaned
    }

    // 第276批：冲突弹窗长名纯逻辑——标题与通知标题共用同一截断口径（省略号开头保短扩展名与尾段），
    // 完整名仍在正文文件行与改名输入框内保留，不因标题截断丢失可辨信息；短名与恰界原样。
    fun conflictTitleName(name: String?): String = FileJobNotificationRules.displaySourceName(name)

    // 第276批：冲突重命名的目标名纯逻辑——先归一为单级名，若该名仍被占用则按保留两者口径自动编号
    // （基名 (1).ext、(2).ext 顺延；输入已带 (n) 后缀时从其基名续号，不累积成 (1) (1)）。
    // 与解压冲突改名后的首个空闲名同语义，避免复制/移动路径重命名后再次弹冲突框。
    fun renamedTargetName(rawName: String?, fallbackName: String, isTaken: (String) -> Boolean): String {
        val normalized = normalizeRenameName(rawName, fallbackName)
        if (!isTaken(normalized)) return normalized
        val dot = normalized.lastIndexOf('.')
        val stem = if (dot > 0) normalized.substring(0, dot) else normalized
        val ext = if (dot > 0) normalized.substring(dot) else ""
        val base = stem.substringBeforeLast(" (", stem)
        val startNumber = if (base != stem) {
            val suffix = stem.substring(base.length + 2).removeSuffix(")")
            val parsed = if (suffix.isNotEmpty() && suffix.all { it.isDigit() }) suffix.toIntOrNull() else null
            if (parsed != null) parsed + 1 else 1
        } else {
            1
        }
        var i = startNumber
        while (true) {
            val candidate = base + " (" + i.toString() + ")" + ext
            if (!isTaken(candidate)) return candidate
            i++
        }
    }

    // 第276批：目录被跳过时其整棵子树的批量计数纯逻辑——扫描按每个节点计入总数与总字节，
    // 跳过目录只扣目录自身会让进度分母虚高；此处按后代节点数/字节扣除并钳底为零，
    // 扫描与实际遍历不一致（读失败等）时也不出现负数进度。
    fun descendantNodeCount(subtreeNodeCount: Int): Int = (subtreeNodeCount - 1).coerceAtLeast(0)

    fun fileCountAfterSubtreeSkip(currentFileCount: Int, descendantCount: Int): Int =
        (currentFileCount - descendantCount.coerceAtLeast(0)).coerceAtLeast(0)

    fun sizeAfterSubtreeSkip(currentSize: Long, descendantSize: Long): Long =
        (currentSize - descendantSize.coerceAtLeast(0L)).coerceAtLeast(0L)
}
