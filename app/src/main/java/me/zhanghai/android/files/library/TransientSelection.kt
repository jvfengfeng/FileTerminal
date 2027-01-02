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

    // 第387批：批量条已选计数文案纯逻辑——计数与按钮同Row横滑时计数长串（已选 12345 项）可把首钮挤出可视区且与关闭钮重叠裁切（weight 1f 列内无上限）；此口径计数串与操作钮文案共走单行省略承载、计数数值口径不变（已选 N 项）。负数钳 0 与既有 BatchEditReport 口径同源。
    fun batchBarCountText387(selectedCount: Int): String = "已选 " + selectedCount.coerceAtLeast(0) + " 项"

    // 第387批：全选入口可见性纯逻辑——媒体库多选此前只有长按逐个勾选进多选、批量条内无全选反选入口（全选纯逻辑 selectAll/isAllSelected/selectAllLabel 已备齐却只在保险箱目录用），用户须逐项长按；此口径多选激活且当前可见条目非空时批量条显全选/取消全选钮（与保险箱同源互斥语义），可见空时不显避免空点（点之无项可全选只剩困惑）。反选不新增：筛选外历史项保留口径与 selectAll 并集同源、反选会误清筛选外已选故只补全选互斥钮。
    fun shouldShowSelectAll387(multiSelectActive: Boolean, visibleCount: Int): Boolean = multiSelectActive && visibleCount > 0

    // 第581批：多选时单卡入口显隐纯逻辑——多选态点击只切换选中、长按也走切换选中，未分组卡常驻更多菜单与右键
    // 次级按钮仍会直开单条菜单（收藏、标记、改标签等对单条生效），与批量语境冲突且读屏可达单条项易误触；
    // 此口径多选激活时卡片不再渲染常驻更多钮（既有菜单实现与单卡动作保留、非多选原样），选中集与批量口径不变。
    fun cardMoreMenuVisible581(multiSelectActive: Boolean): Boolean = !multiSelectActive

    // 第581批：全选钮读屏纯逻辑——钮面只写全选或取消全选二字，不报当前可见范围，筛选后用户不知全选清的是哪一集；
    // 此口径未全选回全选当前可见 N 项、已全选回取消全选当前可见 N 项（负数钳 0，与计数同源）；
    // 可见钮文案不变、仅读屏多报范围；可见空时显隐由 387 闸承载不显此钮。
    fun selectAllStateDescription581(allSelected: Boolean, visibleCount: Int): String =
        (if (allSelected) "取消全选" else "全选") + "当前可见 " + visibleCount.coerceAtLeast(0) + " 项"

    // 第581批：已读下拉钮读屏纯逻辑——钮面只写已读二字加装饰下拉箭头，看不出是下拉入口、展开后三项去向不明；
    // 此口径收起回已读标记下拉入口、展开时回展开中（与钮上展开态同源）。三项文案与色不变。
    fun readMenuButtonLabel581(expanded: Boolean): String = if (expanded) "已读标记下拉入口，展开中" else "已读标记下拉入口"

    /** 是否已全选当前可见集（可见非空且每个可见 key 都已在 selected 中）。 */
    fun isAllSelected(selected: Set<String>, visibleKeys: List<String>): Boolean =
        visibleKeys.isNotEmpty() && visibleKeys.all { it in selected }
}
