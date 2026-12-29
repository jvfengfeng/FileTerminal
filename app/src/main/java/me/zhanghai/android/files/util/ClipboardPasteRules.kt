package me.zhanghai.android.files.util

// 剪贴板粘贴入名纯逻辑（第 159 批）：把外部粘贴文本归一为单行候选名，供本地与保险箱
// 重命名、新建对话框共用。不作 Android 调用、不读盘；调用方仍走各自既有的合法性与重名校验。
object ClipboardPasteRules {

    /** 粘贴文本在名称输入框的字符上限：超出在此截断，避免超长粘贴触发整屏排版与底层 ENAMETOOLONG。 */
    const val MAX_PASTED_NAME_CHARS: Int = 255

    /** 把粘贴文本折叠为候选单行名：换行与制表折为空格并压缩连续空白、去首尾空白、按上限截断。
     *  空白折叠而非剔除，保留“我的 文件”这类正常空格；纯空白粘贴归一为空串由对话框拦下。 */
    fun toSingleLineName(raw: String?): String {
        val folded = StringBuilder()
        var lastWasSpace = true
        val text = raw.orEmpty()
        for (ch in text) {
            val isSpace = ch == '\u3000' || ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r'
            if (isSpace) {
                if (!lastWasSpace) {
                    folded.append(' ')
                }
                lastWasSpace = true
            } else {
                folded.append(ch)
                lastWasSpace = false
            }
        }
        val trimmedText = folded.toString().trim(' ')
        // 第220批：截断按 UTF-8 字节而非字符（255 个三字节字符原截后仍 765 字节超上限）；字符上限常量保留兼容既有断言，实际截断走 FileNameRules
        return FileNameRules.truncateToMaxBytes(trimmedText, FileNameRules.MAX_NAME_BYTES)
    }

    /** 剪贴板文本是否可作为名称候选：归一后非空为 true；纯空白或控制字符残留为 false。 */
    fun isUsableName(raw: String?): Boolean {
        val name = toSingleLineName(raw)
        if (name.isEmpty()) return false
        return name.none { it.code < 0x20 }
    }

    /** 保险箱重命名后端名称是否合法：与 VaultBatchRename.isValidName 同口径并补上方归一结论共用，
     *  此处仅判定剪贴板归一后的候选名，调用方仍须以 VaultManager 校验为准。 */
    fun isVaultNameAcceptable(raw: String?): Boolean {
        val name = toSingleLineName(raw)
        if (!isUsableName(name)) return false
        if (name == "." || name == "..") return false
        if (name.contains('/') || name.contains('\\')) return false
        return FileNameRules.utf8ByteCount(name) <= FileNameRules.MAX_NAME_BYTES
    }

    /** 第194批：复制到系统剪贴板的内容是否敏感（API33+ 须以 ClipData EXTRA_IS_SENSITIVE 标记，
     *  通知预览区打码且键盘不自动粘贴建议）。保险箱来源、保险箱里计算出的哈希结果均为敏感；本地路径与权限名为普通。 */
    fun shouldMarkSensitive(fromVault: Boolean): Boolean = fromVault

    /** 第231批：哈希结果复制的敏感口径复用 shouldMarkSensitive（保险箱来源标敏感、本地普通）；
     *  历史调用点曾经 Compose 剪贴板无标记通道，现统一走系统 copyText 的敏感参数，本函数仅供调用点与单测共判不新增面。 */
    fun shouldMarkHashSensitive(fromVault: Boolean): Boolean = shouldMarkSensitive(fromVault)

    /** 敏感复制在低于 API33 时无系统标记能力：返回是否应写入标记（仅 sdk>=33 且内容敏感）。纯逻辑供单测。 */
    fun shouldWriteSensitiveExtra(sdkInt: Int, fromVault: Boolean): Boolean =
        sdkInt >= 33 && shouldMarkSensitive(fromVault)

    /** 剪贴板当前文本是否可读：clip 为 null、无条目、条目文本/coerce 为 null 时为 false（空剪贴板表现）。 */
    fun hasReadableText(primaryItemPresent: Boolean, coercedTextPresent: Boolean): Boolean =
        primaryItemPresent && coercedTextPresent
}
