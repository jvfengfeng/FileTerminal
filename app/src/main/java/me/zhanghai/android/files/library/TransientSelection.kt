package me.zhanghai.android.files.library

/**
 * 瞬态多选的选择集恢复（第 97 批纯逻辑）：进程被杀/配置变更重建后，
 * 已保存的选择 id 列表可能包含已删除/已移走的条目（☆ 保险箱节点删除、
 * ☆ 媒体库条目移除）。恢复时须与当前存活集合求交、丢掉失效 id、
 * 去重；结果为空即退出多选模式。
 */
object TransientSelection {

    /**
     * 把已保存（或当前）的选择与存活集合求交并去重，保持保存顺序。
     * 手工口径：仅保留同时出现在 [alive] 中的 id，首次出现顺序不变。
     */
    fun restored(saved: List<String>, alive: Set<String>): Set<String> {
        val out = LinkedHashSet<String>()
        for (id in saved) {
            if (id in alive) out.add(id)
        }
        return out
    }

    /** 从集合恢复：等价于 restored(集合.toList(), alive)。 */
    fun pruned(selected: Set<String>, alive: Set<String>): Set<String> =
        restored(selected.toList(), alive)

    /** 恢复后是否仍处于多选模式：仅当存活选择非空。 */
    fun isActive(restored: Set<String>): Boolean = restored.isNotEmpty()

    /** 保存格式：集合 -> 列表（顺序与集合迭代序一致，供 rememberSaveable 落盘）。 */
    fun toSavedList(selected: Set<String>): List<String> = selected.toList()
}
