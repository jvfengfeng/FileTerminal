package me.zhanghai.android.files.ui.player

import java.util.Locale

/** 本地视频截图的纯逻辑：仅本地条目（非 v: 前缀）可截图导出到系统相册；
 *  保险箱视频禁止截图（菜单不执行导出，只弹明确提示），避免明文帧泄露。 */
object VideoScreenshot {
    /** 是否允许对该播放键截图。 */
    fun canScreenshot(key: String?): Boolean = !key.isNullOrEmpty() && !key.startsWith("v:")

    /** 相册文件名：净化标题 + 毫秒时间戳，避免特殊字符与重名。 */
    fun displayName(title: String?, positionMs: Long): String {
        val base = sanitizeBase(title).ifBlank { "视频截图" }
        val stamp = if (positionMs < 0L) 0L else positionMs
        return base + "_" + stamp + ".jpg"
    }

    fun sanitizeBase(title: String?): String {
        val cleaned = (title ?: "").replace(Regex("[\\/:*?\"<>|\u0000-\u001F]"), "_")
            .replace(Regex("\\s+"), " ").trim().trim('.')
        return cleaned.take(40)
    }

    fun isVaultKey(key: String?): Boolean = key != null && key.startsWith("v:")
}
