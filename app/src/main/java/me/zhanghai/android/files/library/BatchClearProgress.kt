package me.zhanghai.android.files.library

/** 批量清除进度的纯逻辑：只统计实际有进度记录并被清除的条目（无进度条目不计数），
 *  与单条 MediaLibrary.clearProgress 口径一致（复用 ProgressRemovalLogic）。
 *  清除进度仅移除 progress 记录，不删条目本身，不动收藏/标签/评分/备注。 */
object BatchClearProgress {
    /** 一批 key 中实际有进度记录的数量（调用方据此计数并决定是否落盘/提示）。 */
    fun countWithProgress(progressKeys: Collection<String>, selectedKeys: Collection<String>): Int =
        selectedKeys.toSet().count { it in progressKeys.toSet() }

    // 第289批：批量入参去重纯逻辑。调用方传入的选集可含重复 key（如多选来源合并），
    // 批量计数与实际变更口径须按去重后集合为准，避免同一条目被重复计入已更新或未生效；
    // 保序去重（LinkedHashSet 首出现序），空集返空集。
    fun uniqueKeys(keys: Collection<String>?): List<String> {
        if (keys.isNullOrEmpty()) return emptyList()
        val seen = LinkedHashSet<String>()
        for (k in keys) seen.add(k)
        return seen.toList()
    }

    /** 清除后的进度表：从 progress 中移除已选 key（无记录的条目原样保留在外，不影响条目本身）。 */
    fun cleared(progress: Map<String, MediaProgress>, selectedKeys: Collection<String>): Map<String, MediaProgress> {
        var next = progress
        for (key in selectedKeys) next = ProgressRemovalLogic.removed(next, key)
        return next
    }
}
