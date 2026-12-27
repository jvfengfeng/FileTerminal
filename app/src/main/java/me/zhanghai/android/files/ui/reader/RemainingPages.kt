package me.zhanghai.android.files.ui.reader

/** 剩余页数与完成百分比纯逻辑（漫画与 PDF 共用：两者页码均为 0 起 currentPage + 总页数口径，两侧
 *  剩余页既有口径同为 total-current-1，与 MangaReadingTime/PdfReadingTime.remainingPages 一致，故不重复实现）。
 *  剩余页数：total-current-1（当前页已读不计），current/page 越界钳制，total<=0（未知/未加载总页）时剩余为 0、
 *  文案为空串不显示。完成百分比：已读页数（current+1，钳制后）×100/total 向下取整并钳 0..100，total<=0 时为 0；
 *  末页（current=total-1）剩余 0 页、完成 100%。纯内存计算，不影响加载、进度保存与预计时长。 */
object RemainingPages {
    /** 剩余页数：total-current-1；current 钳到 0..total-1，total<=0 时为 0。 */
    fun remainingPages(currentPage: Int, totalPages: Int): Int {
        if (totalPages <= 0) return 0
        val cur = currentPage.coerceIn(0, totalPages - 1)
        return (totalPages - cur - 1).coerceAtLeast(0)
    }

    /** 完成百分比（0..100 整数，向下取整）：total<=0 时为 0；current 钳到 0..total-1 后已读页数=current+1。 */
    fun percentOf(currentPage: Int, totalPages: Int): Int {
        if (totalPages <= 0) return 0
        val cur = currentPage.coerceIn(0, totalPages - 1)
        return ((cur + 1) * 100 / totalPages).coerceIn(0, 100)
    }

    /** 文案：「剩余 N 页 · 已完成 P%」；total<=0（未知总页）返回空串不显示。 */
    fun remainingLine(currentPage: Int, totalPages: Int): String =
        if (totalPages <= 0) "" else "剩余 " + remainingPages(currentPage, totalPages) + " 页 · 已完成 " + percentOf(currentPage, totalPages) + "%"
}
