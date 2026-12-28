package me.zhanghai.android.files.core.media

/**
 * 第124批：打开方式路由纯逻辑（无 Android 依赖，供本地与保险箱共用口径锁定）。
 * 路由优先级与两端既有 when 顺序一致：视频/音频（播放器）> PDF > 漫画 > 小说 > 图片 > 文本。
 * 主要串台点 ".ts"：本地 mime 覆盖表定为 application/typescript（代码）走文本编辑器，而分类器 VIDEO_EXTS 曾含 "ts"，
 * 使媒体库登记为视频却点击进文本编辑器。已从 VIDEO_EXTS 摘除 "ts"（真 .ts 视频回退系统打开方式），
 * 保险箱侧视频判定改走本守卫与分类器同源，避免两端再各自维护一份易漂移的集合；音频扩展名亦收敛于此供保险箱分支共用。
 */
object OpenRouteGuard {
    /** 保险箱音频扩展名（本地走 mime isAudio；保险箱无 mime 按扩展名进同一播放器）。 */
    val AUDIO_EXTS: Set<String> = setOf("mp3", "wav", "flac", "aac", "ogg", "oga", "m4a", "opus", "wma", "aif", "aiff")

    /** 是否为视频播放路由扩展名：分类器 VIDEO_EXTS（已小写、已摘除 "ts"）。 */
    fun isVideoRouteExtension(extension: String): Boolean = extension in MediaFileClassifier.VIDEO_EXTS

    /** 是否为音频播放路由扩展名（已小写）。 */
    fun isAudioRouteExtension(extension: String): Boolean = extension in AUDIO_EXTS
}
