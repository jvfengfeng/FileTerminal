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

    fun canManage(size: Int): Boolean = size > 1

    fun emptyText(size: Int): String = when {
        size <= 0 -> "队列为空，暂无可管理的视频。"
        size == 1 -> "当前队列只有正在播放的这一集，无法移除或调整顺序。"
        else -> "队列为空"
    }
}
