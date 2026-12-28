package me.zhanghai.android.files.file

// 第191批：文件打开路由纯判定（弱 MIME 回退与扩展名优先），与 FileListFragment 接线同口径可单测。
object OpenRouteRules191 {

    // 弱 MIME（通用二进制 application/octet-stream）时按扩展名走既有内置判定：
    // 文本扩展名集合外一律回系统打开方式，不强行进文本编辑器或播放器。
    fun shouldFallbackToChooser(mimeValue: String): Boolean =
        mimeValue.equals("application/octet-stream", ignoreCase = true)

    // ts 双扩展口径：仅当扩展名确为 ts 且 MIME 为 typescript 时按文本代码处理（不进视频序），
    // 其余 ts 文件（视频 MIME）回系统打开方式，避免被文本集合误吞。
    fun isTsTextRoute(extension: String, mimeValue: String): Boolean =
        extension.equals("ts", ignoreCase = true) && mimeValue.contains("typescript")

    // 内置优先级：与 openFileInternally 既有顺序一致（PDF、图片、文本、音频），
    // 本函数仅供接线对账：扩展名 pdf 即使 MIME 非 pdf 也走内置 PDF（既有双判口径不变）。
    fun pdfByExtension(extension: String): Boolean =
        extension.equals("pdf", ignoreCase = true)
}
