package me.zhanghai.android.files.library

/** 批量清除进度的纯逻辑：只统计实际有进度记录并被清除的条目（无进度条目不计数），
 *  与单条 MediaLibrary.clearProgress 口径一致（复用 ProgressRemovalLogic）。
 *  清除进度仅移除 progress 记录，不删条目本身，不动收藏/标签/评分/备注。 */
object BatchClearProgress {
    /** 一批 key 中实际有进度记录的数量（调用方据此计数并决定是否落盘/提示）。 */
    fun countWithProgress(progressKeys: Collection<String>, selectedKeys: Collection<String>): Int =
        selectedKeys.toSet().count { it in progressKeys.toSet() }

    /** 清除后的进度表：从 progress 中移除已选 key（无记录的条目原样保留在外，不影响条目本身）。 */
    fun cleared(progress: Map<String, MediaProgress>, selectedKeys: Collection<String>): Map<String, MediaProgress> {
        var next = progress
        for (key in selectedKeys) next = ProgressRemovalLogic.removed(next, key)
        return next
    }
}
