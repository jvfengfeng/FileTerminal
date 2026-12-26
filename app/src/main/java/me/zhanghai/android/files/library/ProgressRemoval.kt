package me.zhanghai.android.files.library

/** 「继续观看/阅读」单条清除的纯逻辑：在进度表里移除一条，不触碰媒体库条目与分组。 */
object ProgressRemovalLogic {
    /** 返回移除指定 key 后的新表（key 不存在时原样返回，调用方可据此判断是否真的清除）。 */
    fun removed(progress: Map<String, MediaProgress>, key: String): Map<String, MediaProgress> {
        if (!progress.containsKey(key)) return progress
        val next = LinkedHashMap(progress)
        next.remove(key)
        return next
    }

    fun contains(progress: Map<String, MediaProgress>, key: String): Boolean = progress.containsKey(key)
}
