package me.zhanghai.android.files.ui.player

/**
 * 视频连播队列增删移索引修正纯逻辑（第 57 批）：不触播放器、不持久化，仅会话内存队列。
 * 队列来源为传入播放器的 ids/names 列表（同目录/分组/媒体库一次传入）。
 * 移除当前集不打断正在播放：队列里移除、currentIndex 钳制；播完本集时由播放器按调整后顺序跳下一集
 * （调用方在移除当前集后须以新列表重建 Media3 播放列表并定位到钳制后索引，不 seek 中断当前播放）。
 * 索引越界一律钳制，空队列返回安全值，不抛异常。
 */
object VideoQueue {

    data class Edited<T>(
        val items: List<T>,
        val currentIndex: Int,
        val removedItem: T?,
        val movedFrom: Int,
        val movedTo: Int
    )

    fun clampIndex(index: Int, size: Int): Int =
        if (size <= 0) -1 else index.coerceIn(0, size - 1)

    /** 移除指定索引；移除当前集时 currentIndex 指向原下一集（尾集时回退到前一集），并在结果中给出 removedItem 供调用方定位。 */
    fun <T> removeAt(items: List<T>, currentIndex: Int, removeIndex: Int): Edited<T> {
        if (items.isEmpty() || removeIndex !in items.indices) {
            return Edited(items, clampIndex(currentIndex, items.size), null, -1, -1)
        }
        val removed = items[removeIndex]
        val newItems = items.filterIndexed { idx, _ -> idx != removeIndex }
        val cur = clampIndex(currentIndex, items.size)
        val newCurrent = when {
            newItems.isEmpty() -> -1
            removeIndex < cur -> cur - 1
            removeIndex == cur -> cur.coerceAtMost(newItems.size - 1)
            else -> cur
        }
        return Edited(newItems, newCurrent, removed, -1, -1)
    }

    /** 上移/下移一格（delta=-1/+1，其它值钳制为一步方向）；跨当前集时当前索引跟随被移动条目所在位置修正。 */
    fun <T> moveBy(items: List<T>, currentIndex: Int, fromIndex: Int, delta: Int): Edited<T> {
        if (items.size < 2 || fromIndex !in items.indices) {
            return Edited(items, clampIndex(currentIndex, items.size), null, -1, -1)
        }
        val step = if (delta < 0) -1 else 1
        val toIndex = (fromIndex + step).coerceIn(items.indices)
        val cur = clampIndex(currentIndex, items.size)
        if (toIndex == fromIndex) return Edited(items, cur, null, -1, -1)
        val newItems = items.toMutableList().apply {
            val moved = removeAt(fromIndex)
            add(toIndex, moved)
        }
        val newCurrent = when (cur) {
            fromIndex -> toIndex
            in minOf(fromIndex, toIndex)..maxOf(fromIndex, toIndex) -> cur - step
            else -> cur
        }
        return Edited(newItems, clampIndex(newCurrent, newItems.size), null, fromIndex, toIndex)
    }

    /** 清空队列只留当前集；当前集非法（空队列）时原样返回，currentIndex=-1。 */
    fun <T> clearKeepingCurrent(items: List<T>, currentIndex: Int): Edited<T> {
        if (items.isEmpty()) return Edited(items, -1, null, -1, -1)
        val cur = clampIndex(currentIndex, items.size)
        val keep = items[cur]
        return Edited(listOf(keep), 0, null, -1, -1)
    }

    /** 队列按钮文案：空队列/单集时说明不可管理原因，多集显示「队列（N）」。 */
    fun buttonText(size: Int): String = when {
        size <= 0 -> "队列（空）"
        size == 1 -> "队列（单集）"
        else -> "队列（" + size + "）"
    }

    // 第242批：顶栏队列总数去重纯逻辑。顶栏此前同屏并排显示「队列（N）」按钮与「当前/总数」计数，
    // 总数 N 重复出现两次且两个入口分别打开队列管理与选集弹窗易混；此口径多集时按钮只保留「队列」二字，
    // 总数仅由计数文本出现一次（下标经 clampIndex 钳制），单集/空队列按钮文案与 buttonText 同口径不变。
    fun topBarQueueButtonText(size: Int): String = if (size > 1) "队列" else buttonText(size)

    /** 第242批：顶栏当前/总数计数纯逻辑；总数不大于 1 或空队列返回空串（界面据此不渲染计数）。 */
    fun topBarCounterText(currentIndex: Int, size: Int): String {
        if (size <= 1) return ""
        return (clampIndex(currentIndex, size) + 1).toString() + "/" + size
    }

    /** 第133批：入队去重纯逻辑——按 id 保首个出现、保输入顺序，剔空串；恢复点映射供恢复起始索引。 */
    fun dedup(ids: List<String>): List<String> = ids.filter { it.isNotEmpty() }.distinct()

    /** 第133批：去重后索引映射——原 start 索引在去重表中的首位置（查不到钳最后一格，空表 -1）。 */
    fun restoredStart(ids: List<String>, startIndex: Int): Int {
        val d = dedup(ids)
        if (d.isEmpty()) return -1
        val target = ids.getOrNull(startIndex)
        if (target == null || target.isEmpty()) return startIndex.coerceIn(0, d.size - 1)
        val at = d.indexOf(target)
        return if (at >= 0) at else startIndex.coerceIn(0, d.size - 1)
    }

    /** 第133批：下一首/上一首纯逻辑（手动跳转）——无下一首/上一首回 -1（调用方据此淡置按钮/不 seek），
     *  空表/单集时 next/prev 均 -1；下标越界钳制后判定。delta 方向：>0 向后至首个满足下标，<0 向前，==0 无动作回 -1。 */
    fun nextIndex(currentIndex: Int, size: Int, delta: Int = 1): Int {
        if (size <= 0) return -1
        val cur = clampIndex(currentIndex, size)
        if (cur < 0) return -1
        // Batch 320: delta==0 is a no-op (stay). Previously it fell into the backward
        // branch and jumped to the previous episode, contradicting the caller guard.
        if (delta == 0) return -1
        return if (delta > 0) {
            if (cur < size - 1) cur + 1 else -1
        } else {
            if (cur > 0) cur - 1 else -1
        }
    }

    fun prevIndex(currentIndex: Int, size: Int): Int = nextIndex(currentIndex, size, -1)

    // 第497批：随机模式下一首纯逻辑——从除当前集外的候选下标中按种子确定性选一（不重复当前、空表与单集回 -1）。
    // 种子由调用方以当前毫秒或计数传入，本函数不取系统随机便于单测复算；候选顺序按原下标升序，
    // 选中下标为候选表第 (种子 mod 候选数) 项（种子负数先钳非负），与顺序 nextIndex 口径并存不替代。
    fun shuffledNextIndex(currentIndex: Int, size: Int, seed: Long): Int {
        if (size <= 1) return -1
        val cur497 = clampIndex(currentIndex, size)
        if (cur497 < 0) return -1
        val candidates497 = (0 until size).filter { it != cur497 }
        if (candidates497.isEmpty()) return -1
        val pick497 = (seed.coerceAtLeast(0L) % candidates497.size.toLong()).toInt()
        return candidates497[pick497]
    }

    /** 第133批：模式切换回退口径——effectiveMode 冲突时循环优先（既有规则不变），此处集中供 UI 回退校验复用。 */
    fun normalizedMode(autoNext: Boolean, loopOne: Boolean): VideoPlayMode = VideoAutoNext.effectiveMode(autoNext, loopOne)

    // 第340批：队列行时长副行纯逻辑——队列与选集行此前径直以当前色整行显长曲名，唯有相对时长并入副行后，长名行在窄屏与三枚行内钮同排可开始可辨；
    // 此口径未知或零时长时不拼副行（未知时长不冒充零），已拼时长串由调用方格式化传入。
    fun queueRowMetaText340(durationText: String?): String = durationText?.trim().orEmpty()

    /** 第340批：当前行标记文案纯逻辑——当前条目只此一处显「正在播放」且以强调色与行内序号同色同读；非当前条目空串不渲染占位。 */
    fun queueCurrentMarker340(isCurrent: Boolean): String = if (isCurrent) "正在播放 ▶" else ""

    fun canManage(size: Int): Boolean = size > 1

    fun emptyText(size: Int): String = when {
        size <= 0 -> "队列为空，暂无可管理的视频。"
        size == 1 -> "当前队列只有正在播放的这一集，无法移除或调整顺序。"
        else -> "队列为空"
    }
}
