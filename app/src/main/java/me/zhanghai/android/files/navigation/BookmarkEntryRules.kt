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

    // 快捷方式改名更新口径：旧路径未变化或新路径非本地路径时不更新。
    fun shouldUpdateShortcutOnRename(oldPathText: String, newPathText: String, newIsLinuxPath: Boolean): Boolean {
        if (!newIsLinuxPath) return false
        if (oldPathText == newPathText) return false
        return oldPathText.isNotEmpty() && newPathText.isNotEmpty()
    }
}