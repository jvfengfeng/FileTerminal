package me.zhanghai.android.files.library

/** 视频时间点书签导出清单文本的纯逻辑。
 *  VideoBookmark 只含位置毫秒/创建时间（无标题/备注字段，本地与保险箱同为纯数字），故本地导出
 *  首行含视频名、逐行时间点；保险箱视频只导出时间点，首行恒为通用标题、不含视频名明文。
 *  仅格式化内存中的清单，不解密、不落盘；导出文件由调用方经系统选择器写到用户自选 .txt。 */
object VideoBookmarkExport {
    fun isVaultKey(key: String): Boolean = key.startsWith("v:")

    /** 单条导出行：时间点文案（与播放器书签列表同源的 formatTime 口径）。 */
    fun lineOf(bookmark: VideoBookmark): String = "- " + VideoBookmarks.formatTime(bookmark.positionMs)

    /** 整份清单：本地首行含视频名（空名回退「未命名」）；保险箱首行恒为通用标题、不含视频名。空书签为统计头+暂无。 */
    fun format(key: String, fileName: String, bookmarks: List<VideoBookmark>): String {
        val titleLine = if (isVaultKey(key)) "保险箱视频书签清单" else "视频书签清单：" + fileName.ifBlank { "未命名" }
        val lines = ArrayList<String>()
        lines.add(titleLine + "（共 " + bookmarks.size + " 项）")
        if (bookmarks.isEmpty()) lines.add("暂无书签。")
        for (b in bookmarks) lines.add(lineOf(b))
        return lines.joinToString("\n")
    }
}
