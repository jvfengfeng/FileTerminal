package me.zhanghai.android.files.ui.media

/** 媒体库封面缓存键纯逻辑：自动封面与自定义封面共用前缀、后缀区分。
 *  手动「刷新封面」只失效自动封面键（及失败标记），自定义封面缓存键不在失效范围内，不受影响；
 *  保险箱条目封面仍走既有密文存储，本纯逻辑不涉及任何明文落盘。 */
object CoverCacheKeys {
    const val CUSTOM_SUFFIX = "|custom"

    fun autoKey(key: String, type: String): String = "$type|$key"

    /** Batch112 fingerprint in auto key; empty falls back to base key. */
    fun autoKey(key: String, type: String, fingerprint: String): String =
        if (fingerprint.isEmpty()) autoKey(key, type) else autoKey(key, type) + "|" + fingerprint

    fun fingerprint(size: Long, mtimeMillis: Long): String = size.coerceAtLeast(-1L).toString() + ":" + mtimeMillis.coerceAtLeast(-1L).toString()
    fun customKey(key: String, type: String): String = autoKey(key, type) + CUSTOM_SUFFIX

    /** 刷新封面时应清除的缓存键：仅自动封面键。 */
    fun keysToInvalidateOnRefresh(key: String, type: String): List<String> = listOf(autoKey(key, type))

    /** 判断某缓存键是否属于该条目的自定义封面（刷新时必须保留）。 */
    fun isCustomKey(cacheKey: String, key: String, type: String): Boolean =
        cacheKey == customKey(key, type)

    /** 保险箱条目（v: 前缀）与本地条目（f: 前缀）生成不同的缓存键，不会串。 */
    fun isVaultKey(key: String): Boolean = key.startsWith("v:")
}
