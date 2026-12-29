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

    /** 第122批：全选范围计算（纯逻辑，与保险箱全选「当前目录 children」口径一致）。
     *  [visibleKeys] 为当前可见条目（已过滤隐藏/搜索/筛选后由调用方传入）；[selected] 已含全部可见时全选即取消语义由调用方按返回空集处理——
     *  本函数只做「并集」：返回 selected ∪ visible（去重保序），调用方若已全选应先判 allSelected 再清空（既有 UI 已做该判定）。
     *  手工口径：筛选外条目不在 visibleKeys 中，不会被并入；已选的筛选外历史项保留（不误清），与既有 pruned 在条目变化时统一清理的口径分工明确。 */
    fun selectAll(selected: Set<String>, visibleKeys: List<String>): Set<String> {
        val out = LinkedHashSet<String>(selected)
        for (k in visibleKeys) out.add(k)
        return out
    }

    // 第259批：多选计数与显隐纯逻辑——批量条已显已选 N 项时，工具栏统计行不再同屏报总数（共 N 项），避免同屏两处项数计数打架；全选入口状态文案口径与保险箱既有互斥语义同源。
    fun shouldShowStatsText(multiSelectActive: Boolean): Boolean = !multiSelectActive

    fun selectAllLabel(allSelected: Boolean): String = if (allSelected) "取消全选" else "全选"

    /** 是否已全选当前可见集（可见非空且每个可见 key 都已在 selected 中）。 */
    fun isAllSelected(selected: Set<String>, visibleKeys: List<String>): Boolean =
        visibleKeys.isNotEmpty() && visibleKeys.all { it in selected }
}
