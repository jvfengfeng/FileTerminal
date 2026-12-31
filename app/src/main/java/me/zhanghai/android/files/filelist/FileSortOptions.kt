/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filelist

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import me.zhanghai.android.files.compat.reversedCompat
import me.zhanghai.android.files.file.FileItem
import java.util.Locale

@Parcelize
data class FileSortOptions(
    val by: By,
    val order: Order,
    val isDirectoriesFirst: Boolean
) : Parcelable {
    fun createComparator(): Comparator<FileItem> {
        var comparator = compareBy<FileItem> {
            NAME_UNIMPORTANT_PREFIXES.any { prefix -> it.name.startsWith(prefix) }
        }.thenBy { it.nameCollationKey }.thenBy { it.path.toString() }
        when (by) {
            // Nothing to do.
            By.NAME -> {}
            By.TYPE ->
                comparator = compareBy<FileItem, String>(String.CASE_INSENSITIVE_ORDER) {
                    typeSortKey(it.extension)
                }.then(comparator)
            By.SIZE -> comparator = compareBy<FileItem> { it.attributes.size() }.then(comparator)
            By.LAST_MODIFIED ->
                // 第 105 批：修改时间主键 + 名称链次序 + 路径兜底，同秒/同名不再依赖输入顺序；
                // 降序时整链反转（含兜底）与既有「降序整链反转」口径一致，不做不对称特例。
                comparator = compareBy<FileItem> { it.attributes.lastModifiedTime() }
                    .then(comparator)
                    .thenBy { it.path.toString() }
        }
        when (order) {
            Order.ASCENDING -> {}
            Order.DESCENDING -> comparator = comparator.reversedCompat()
        }
        if (isDirectoriesFirst) {
            comparator = directoriesFirstComparator().then(comparator)
        }
        return comparator
    }

    companion object {
        // Same behavior as Nautilus.
        private val NAME_UNIMPORTANT_PREFIXES = listOf(".", "#")
    // 第228批：TYPE 排序中无扩展名文件的键口径。扩展名比较器以空串最前，文件按名参与目录优先前置时
    // 无扩展名文件恒在最前（目录扩展名亦为空，两者同段靠名称链才分开）。归一为高位哨兵使无扩展名文件
    // 排在有扩展名之后，与 Explorer/Nautilus「无类型沉底」口径一致；有扩展名与大小写不敏感口径不变。
    fun typeSortKey(extension: String): String = if (extension.isEmpty()) "\uFFFF" else extension

    // 第228批：目录优先置于整链反转之外时降序方向的目录位取向。降序只反转主键与名称链，
    // 目录组始终在前（与大列表预计算路径「目录位在反转之外」注释口径一致），组内序随降序反转。
    fun directoriesFirstComparator(): Comparator<FileItem> =
        compareBy<FileItem> { it.attributes.isDirectory }
            .reversedCompat()

    // 第228批：网格与列表切换时首项位置保持的纯判定（仅位置整数，不涉布局对象）：
    // 视图类型不同时恢复，状态为空时不恢复；同视图类型重复回调不恢复避免抖动。
    // 第254批：排序方向菜单行文案纯逻辑。菜单只有「升序」一项带勾选，降序时该行未勾选读不出
    // 当前实为降序；此口径行文案直报当前方向（升序时「升序（当前）」、降序时「降序（当前）」），
    // 仍保留勾选态，方向切换口径（点击在升降序间翻转）不变。
    // 第328批：排序方式行选中态文案纯逻辑——名称类型大小修改四行靠单选勾选区分，
    // 勾选在溢出菜单里较难分辨；选中行标题追加当前标记（复用方向行的当前口径），
    // 点击切换口径不变，恢复默认文案由调用方按未选中态传入。
    fun sortByMenuLabel(isCurrent: Boolean, baseTitle: String): String =
        if (isCurrent) baseTitle + "（当前）" else baseTitle

    fun sortOrderMenuLabel(order: Order): String = when (order) {
        Order.ASCENDING -> "升序（当前）"
        Order.DESCENDING -> "降序（当前）"
    }

    fun shouldRestoreScrollAfterViewTypeChange(previous: FileViewType?, next: FileViewType?, hasSavedState: Boolean): Boolean =
        hasSavedState && previous != null && previous != next
    }

    enum class By {
        NAME,
        TYPE,
        SIZE,
        LAST_MODIFIED
    }

    enum class Order {
        ASCENDING,
        DESCENDING
    }
}
