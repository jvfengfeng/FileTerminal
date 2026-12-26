package me.zhanghai.android.files.ui.reader

/** PDF 本地文本复制 / 保险箱禁止的纯逻辑。
 *  核查结论（android-pdf-viewer 4.0.0 AAR，javap PdfiumCore/PdfFile）：该库仅暴露页面渲染、
 *  大纲书签、页面链接、元数据与坐标映射，无页面文本提取/选区 API（底层 PdfiumCore 无 getPageText 类方法），
 *  故无法实现本地可选文字复制；本对象仅保留规范化与门禁口径供后续库升级时接入，并供单测锁定保险箱恒禁止。 */
object PdfTextCopy {
    fun normalize(raw: String?): String = raw?.replace(Regex("\\s+"), " ")?.trim().orEmpty()

    fun canCopy(key: String, rawText: String?): Boolean = !key.startsWith("v:") && normalize(rawText).isNotEmpty()

    fun textToCopy(key: String, rawText: String?): String? {
        val n = normalize(rawText)
        return if (canCopy(key, n)) n else null
    }
}
