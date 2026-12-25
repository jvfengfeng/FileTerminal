/*
 * 媒体库共享类型与 key 作用域判断（纯 Kotlin，不依赖 UI 或具体阅读器）。
 */

package me.zhanghai.android.files.core.media

object MediaTypes {
    const val TYPE_NOVEL = "novel"
    const val TYPE_MANGA = "manga"
    const val TYPE_VIDEO = "video"
    const val TYPE_PDF = "pdf"

    /** 分组作用域：普通媒体库 / 保险箱媒体库互相隔离。 */
    const val SCOPE_LOCAL = "local"
    const val SCOPE_VAULT = "vault"

    fun keyScope(key: String): String =
        if (key.startsWith("v:")) SCOPE_VAULT else SCOPE_LOCAL
}
