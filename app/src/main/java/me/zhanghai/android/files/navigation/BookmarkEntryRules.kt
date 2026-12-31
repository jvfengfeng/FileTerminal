package me.zhanghai.android.files.navigation

// 第 161 批：书签与快捷方式入口边界的纯逻辑口径（无 Android 依赖，供单测与调用点共用）。
object BookmarkEntryRules {
    // 同路径同自定义名视为同一书签：null 与空白自定义名等价（界面显示名均回退路径名）。
    fun isSameBookmark(existingPath: String, existingCustomName: String?, candidatePath: String, candidateCustomName: String?): Boolean {
        if (existingPath != candidatePath) return false
        val existingName = existingCustomName?.trim().orEmpty()
        val candidateName = candidateCustomName?.trim().orEmpty()
        return existingName == candidateName
    }

    // 列表中是否已有同一书签（路径文本逐字比较，不改变大小写语义）。
    fun contains(existing: List<Pair<String, String?>>, candidatePath: String, candidateCustomName: String?): Boolean =
        existing.any { isSameBookmark(it.first, it.second, candidatePath, candidateCustomName) }

    fun isPersistableBookmarkPath(isLinuxPath: Boolean, isArchivePath: Boolean): Boolean =
        isLinuxPath && !isArchivePath

    fun isCreatableShortcutPath(isLinuxPath: Boolean, isArchivePath: Boolean): Boolean =
        isLinuxPath && !isArchivePath

    // 第229批：删除或移入回收站成功后以原路径文本 id 禁用桌面快捷（原代码仅改名禁用旧 id，
    // 删除后快捷仍指向已删路径，点击只得 OpenFileActivity 的失效提示而非启动器失效态）。
    fun shouldDisableShortcutOnDelete(pathText: String, isLinuxPath: Boolean): Boolean =
        isLinuxPath && pathText.isNotBlank()

    // 第229批：改名后固定快捷的更新 id 口径：updateShortcuts 仅对已固定且 id 仍在集合中的快捷生效，
    // 故必须保留原 id 更新标签与意图（原代码以新路径文本为新 id 调用 updateShortcuts，系统无此 id 为无操作，
    // 固定快捷仍指向旧路径，只能靠后续禁用兜底）。新 id 仅在 disable 旧 id 时作废原快捷用。
    fun shortcutIdForUpdate(oldPathText: String): String = oldPathText

    // 第229批：创建桌面快捷前先查启动器是否支持固定快捷（原代码直接 requestPinShortcut，
    // 不支持时系统静默无操作且 O 以上不弹已建提示，用户不知失败）。不支持时明确提示而非静默。
    fun shouldRequestPinShortcut(supported: Boolean): Boolean = supported

    // 第248批：书签设置行路径副行纯逻辑。行内名字段已显书签名（自定义名或路径尾段），
    // 路径副行再显全路径时尾段与名字逐字重复且长路径被单行省略截尾不可读；此口径名字与
    // 路径尾段一致时只显父目录（与回收站第244批同口径），名字为自定义异名时保留全路径区分
    // 同名异目录，超 40 字保留尾段以省略号开头截断；路径与名字严格相等（无分隔相对名）回空串。
    fun displayPathText(pathText: String?, displayName: String?): String {
        val bs = 92.toChar()
        val raw = pathText.orEmpty().replace(bs, '/').trim().trimEnd('/')
        if (raw.isEmpty()) return ""
        val name = displayName?.trim().orEmpty()
        if (name.isNotEmpty() && raw == name) return ""
        val base = if (name.isNotEmpty()) {
            val tail = raw.substringAfterLast('/')
            if (tail == name) {
                val idx = raw.lastIndexOf('/')
                when {
                    idx > 0 -> raw.substring(0, idx)
                    idx == 0 -> "/"
                    else -> ""
                }
            } else raw
        } else raw
        if (base.length <= 40) return base
        return '\u2026' + base.takeLast(39)
    }

    // 第248批：标准目录第二起地址标题纯逻辑。首地址标题为目录名（如相片），第二起地址标题
    // 拼「目录名 · 地址尾段」，地址尾段与目录名同名时（如自定义地址尾段与标准名一致）同词重复
    // 且长尾段无省略号硬截 16 字不可分；此口径首地址与同名尾段只显目录名一份，异名尾段
    // 超 12 字以省略号截尾保留可读前缀，空尾段回目录名本身。
    fun standardAddressTitle(baseTitle: String?, fileName: String?, addressIndex: Int): String {
        val base = baseTitle?.trim().orEmpty()
        // CI #406：标题空时不拼尾段，避免前导分隔符（单测期望空串与此口径一致，实现补空标题守卫）
        if (base.isEmpty()) return ""
        if (addressIndex == 0) return base
        val fn = fileName?.trim().orEmpty()
        if (fn.isEmpty() || fn.equals(base, ignoreCase = true)) return base
        val short = if (fn.length > 12) fn.take(11) + '\u2026' else fn
        return base + " \u00b7 " + short
    }

    // 第342批：抽屉书签标题纯逻辑——失效目录原以名直拼「（已失效）」后走单行尾截，长名时该后缀先被截掉，行内分辨不出已失效；
    // 此口径有效名上限 24 字（超限截尾加省略号），失效名总长上限同样 24 字（名与后缀同框，后缀恒完整保留），空名失效只显后缀。
    fun drawerBookmarkTitle342(name: String?, exists: Boolean): String {
        val raw = name?.trim().orEmpty()
        if (!exists) {
            val suffix = "（已失效）"
            val budget = 24 - suffix.length
            val head = if (raw.length <= budget) raw else raw.take(budget - 1) + '…'
            return head + suffix
        }
        if (raw.length <= 24) return raw
        return raw.take(23) + '…'
    }

    // 快捷方式改名更新口径：旧路径未变化或新路径非本地路径时不更新。
    fun shouldUpdateShortcutOnRename(oldPathText: String, newPathText: String, newIsLinuxPath: Boolean): Boolean {
        if (!newIsLinuxPath) return false
        if (oldPathText == newPathText) return false
        return oldPathText.isNotEmpty() && newPathText.isNotEmpty()
    }
}