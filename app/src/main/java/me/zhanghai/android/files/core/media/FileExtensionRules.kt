package me.zhanghai.android.files.core.media

import java.util.Locale

/** 第166批：文件扩展名解析纯逻辑（与 MediaFileClassifier 同口径，供 MIME 猜测与打开拦截共用）。
 *  规则：点号须在首字符之后（.gitignore 类隐藏文件名无扩展名）；末尾点号扩展名为空；
 *  双扩展名保留末段判定（a.tar.gz 取 gz、a.epub.zip 取 zip，归档判定走末段是既有口径）；
 *  结果统一小写 Locale.ROOT。无 Android 依赖可单测。 */
object FileExtensionRules {

    fun extensionOf(name: String): String {
        val fileName = name.substringAfterLast('/').substringAfterLast('\\')
        val dot = fileName.lastIndexOf('.')
        if (dot <= 0) return ""
        if (dot == fileName.length - 1) return ""
        return fileName.substring(dot + 1).lowercase(Locale.ROOT)
    }

    fun hasExtension(name: String): Boolean = extensionOf(name).isNotEmpty()

    // 打开拦截口径：MIME 与扩展名冲突时以扩展名所属内置阅读器为准需调用方显式比较两者；
    // 此处仅提供判定：扩展名命中某类时返回 true（.ts 不在本批改动范围，调用方不得据此改其归属）。
    fun extMatches(name: String, exts: Set<String>): Boolean = extensionOf(name) in exts
}
