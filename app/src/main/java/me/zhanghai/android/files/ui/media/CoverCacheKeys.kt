package me.zhanghai.android.files.ui.media

/** 媒体库封面缓存键纯逻辑：自动封面与自定义封面共用前缀、后缀区分。
 *  手动「刷新封面」只失效自动封面键（及失败标记），自定义封面缓存键不在失效范围内，不受影响；
 *  保险箱条目封面仍走既有密文存储，本纯逻辑不涉及任何明文落盘。 */
object CoverCacheKeys {
    const val CUSTOM_SUFFIX = "|custom"
    /** 第132批：指纹段格式版本前缀，硬区分旧裸段，避免碰撞与歧义。 */
    const val FINGERPRINT_PREFIX = "f1:"

    /** 第132批：缓存键短哈希（FNV-1a 32 位，纯逻辑跨进程稳定），防 16MiB 上限碰撞串图。 */
    fun shortHash(bytes: ByteArray): String {
        var h = 2166136261u
        for (b in bytes) {
            h = h xor (b.toInt() and 0xFF).toUInt()
            h *= 16777619u
        }
        return h.toString(16).padStart(8, '0')
    }

    /** 第132批：自定义封面缓存键含内容哈希，同键换图必换键。 */
    fun customKey(key: String, type: String, contentHash: String): String =
        if (contentHash.isEmpty()) customKey(key, type) else customKey(key, type) + "|" + contentHash

    /** 第132批：该键是否属该条目的自定义封面（含内容哈希段）。 */
    fun isCustomCoverKey(cacheKey: String, key: String, type: String): Boolean {
        val exact = customKey(key, type)
        return cacheKey == exact || cacheKey.startsWith(exact + "|")
    }

    fun autoKey(key: String, type: String): String = "$type|$key"

    /** Batch112 fingerprint in auto key; empty falls back to base key. */
    fun autoKey(key: String, type: String, fingerprint: String): String =
        if (fingerprint.isEmpty()) autoKey(key, type) else autoKey(key, type) + "|" + fingerprint

    fun fingerprint(size: Long, mtimeMillis: Long): String =
        FINGERPRINT_PREFIX + size.coerceAtLeast(-1L).toString() + ":" + mtimeMillis.coerceAtLeast(-1L).toString()

    /** 第202批：自定义封面键的全部键段（无哈希裸键 与 哈希键）：cached 同图命中须按内容哈希取键，裸键不直接作图源防同名串图。 */
    // 第324批：内嵌封面上限纯逻辑（与自定义封面 16MiB 解码口径独立）：超过 2MiB 的内嵌图
    // 在交给解码器前即拒收，避免列表缩略图路径为超大 APIC 块付全量解码内存。
    const val MAX_EMBEDDED_PICTURE_BYTES: Int = 2 * 1024 * 1024

    fun isEmbeddedPictureAcceptable(bytes: Int): Boolean = bytes in 1..MAX_EMBEDDED_PICTURE_BYTES

    fun customKeyVariants(key: String, type: String): List<String> = listOf(customKey(key, type))

    /** 第202批：该缓存键是否属保险箱条目（上锁清理与锁定门禁共用）：首个竖线后即为条目键，v: 前缀判保险箱，本地 f: 路径含该子串不被误判。 */
    fun isVaultCacheKey(cacheKey: String): Boolean {
        val sep = cacheKey.indexOf('|')
        if (sep < 0) return false
        val afterType = cacheKey.substring(sep + 1)
        return afterType.startsWith("v:")
    }

    /** 第132批：指纹段是否合法（旧裸段/空段均视为无指纹）。 */
    fun isFingerprinted(body: String): Boolean = body.startsWith(FINGERPRINT_PREFIX)
    fun customKey(key: String, type: String): String = autoKey(key, type) + CUSTOM_SUFFIX

    /** 刷新封面时应清除的缓存键：仅自动封面键。 */
    fun keysToInvalidateOnRefresh(key: String, type: String): List<String> = listOf(autoKey(key, type))

    /** 判断某缓存键是否属于该条目的自定义封面（刷新时必须保留）。 */
    fun isCustomKey(cacheKey: String, key: String, type: String): Boolean =
        isCustomCoverKey(cacheKey, key, type)

    /** 保险箱条目（v: 前缀）与本地条目（f: 前缀）生成不同的缓存键，不会串。 */
    fun isVaultKey(key: String): Boolean = key.startsWith("v:")
    /** 第281批：自动封面缓存命中口径——指纹键命中优先；仅当指纹为空（源缺失回退裸键）时才允许裸键作图源；指纹非空但未命中时禁止回退裸键防文件替换后旧图串回。 */
    fun shouldUseBareAutoKey(fingerprint: String, fingerprintedHit: Boolean): Boolean =
        !fingerprintedHit && fingerprint.isEmpty()

    /** 第281批：封面生成连续失败的重试间隔——首次 60 秒，连续失败指数退避上限 15 分钟；成功后调用方清零计数回首次档。 */
    const val FAILED_BASE_RETRY_MS = 60_000L
    const val FAILED_MAX_RETRY_MS = 900_000L
    fun failureRetryMs(consecutiveFailures: Int): Long {
        val n = consecutiveFailures.coerceIn(0, 30)
        if (n <= 0) return FAILED_BASE_RETRY_MS
        var ms = FAILED_BASE_RETRY_MS
        repeat(n) { ms = (ms * 2L).coerceAtMost(FAILED_MAX_RETRY_MS) }
        return ms
    }
    fun failureRetryMs(prevFailures: Int, lastFailureAtMs: Long, nowMs: Long): Long = failureRetryMs(prevFailures)

    // 第312批：失败标记账本容量上限纯逻辑。failedAt 与 failedCount 以完整缓存键记账且无淘汰，
    // 条目被删、源文件被替换（指纹变化）后旧键永不命中也永不被清，长会话中无限累积。
    // 调用方在记账超过上限时按 failTime 淘汰最旧条目（见 MediaThumbnails.recordFailure）。
    const val FAILED_TRACK_MAX_KEYS: Int = 512

    /** 当前失败账本键数是否已达淘汰阈值（纯判定）：达到上限时触发最旧淘汰，使集合有界。 */
    fun shouldEvictOldestFailure(failureKeyCount: Int): Boolean =
        failureKeyCount >= FAILED_TRACK_MAX_KEYS

    /** 源文件指纹变化后应清理的旧自动封面键段（纯逻辑）：所有指纹变体（裸键含指纹段）与失败标记同基不同段，
     *  调用方按此前缀在快照中一并移除，避免旧指纹图与旧失败账在新指纹下永久残留。 */
    fun autoKeyPrefix(key: String, type: String): String = autoKey(key, type) + "|"
}
