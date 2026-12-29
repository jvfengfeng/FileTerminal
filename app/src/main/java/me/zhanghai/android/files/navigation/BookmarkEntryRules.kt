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

    // 快捷方式改名更新口径：旧路径未变化或新路径非本地路径时不更新。
    fun shouldUpdateShortcutOnRename(oldPathText: String, newPathText: String, newIsLinuxPath: Boolean): Boolean {
        if (!newIsLinuxPath) return false
        if (oldPathText == newPathText) return false
        return oldPathText.isNotEmpty() && newPathText.isNotEmpty()
    }
}