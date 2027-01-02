package me.zhanghai.android.files.ui.media

/** 媒体库封面缓存键纯逻辑：自动封面与自定义封面共用前缀、后缀区分。
 *  手动「刷新封面」只失效自动封面键（及失败标记），自定义封面缓存键不在失效范围内，不受影响；
 *  保险箱条目封面仍走既有密文存储，本纯逻辑不涉及任何明文落盘。 */
/** 第570批：选图失败分类标记异常（仅区分读不到流与非图片两类，文案由 customCoverPickFailure570 收口短句）。 */
class CoverCacheKeys570Unreadable : Exception()

/** 第570批：选图非图片标记异常（bounds 无效或解码为空），与读不到流分流短句。 */
class CoverCacheKeys570NotImage : Exception()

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

    // 第570批：自定义封面选图失败分类纯逻辑——CustomCoverDialog 此前三类失败（读不到流/非图片/保存落盘失败）
    // 前两类恒拼异常全串或固定原因括号（「封面保存失败：<名>（无法读取图片）」读屏误以为已读到但保存失败），
    // 且读流失败与非图片本为同一句不可操作区分；此口径三类原因回固定短句：读不到回「无法读取所选图片」、
    // 非图片回「所选文件不是图片」、落盘回「保存封面失败：<短名>」（条目短名同 445 三七口径，空名回固定句不拼空引号），
    // 不带异常全串（长栈/包名不进界面）。调用方以类别入参消费，445 customCoverFailure445 本体与既有回归不变。
    fun customCoverPickFailure570(title: String?, kind: String): String {
        val shown570 = title?.trim().orEmpty()
        return when (kind) {
            "unreadable" -> "无法读取所选图片"
            "notImage" -> "所选文件不是图片"
            else -> if (shown570.isEmpty()) "保存封面失败" else "封面保存失败：" + shown570
        }
    }

    // 第570批：自定义封面已选图忙态纯逻辑——选图后读取/解码/压缩全程在 IO 协程无任何忙态，
    // 对话框仍可连点「选择图片」重复起选图器、点「取消」关窗后协程回主线程写已卸状态（errorText 写到已离开组合）；
    // 此口径忙时两钮同禁用（选择图片改名不可用语义由调用方文案承载「正在处理…」），忙中取消亦禁用防中途关窗，
    // 空闲回两钮可用原样。存盘与解码链路本体不变，仅门控弹窗按钮。
    fun customCoverBusy570(isProcessing: Boolean): Boolean = isProcessing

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

    // 第497批：刷新封面清除口径纯逻辑对账——裸键无指纹时只清裸键；指纹非空时同清指纹键与裸键，
    // 与 MediaThumbnails.refresh 的前缀清理（排除自定义变体）同口径，自定义键永不清。
    fun keysToInvalidateOnRefresh497(key: String, type: String, fingerprint: String): List<String> =
        if (fingerprint.isEmpty()) keysToInvalidateOnRefresh(key, type)
        else listOf(autoKey(key, type, fingerprint), autoKey(key, type))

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

    // 第466批：自定义封面签名复用纯逻辑——同键自定义封面文件未变时复用已算的内容哈希键，免在 cached 熱路徑重复读盘或解密全文件。
    // 签名只含文件长度与修改时间（负数钳到 -1），不含标题或文件名明文；任一变化即视为签名失效须重算哈希。
    fun customCoverSignature466(fileLength: Long, lastModifiedMs: Long): String =
        fileLength.coerceAtLeast(-1L).toString() + ":" + lastModifiedMs.coerceAtLeast(-1L).toString()

    /** 第466批：签名与已存哈希键是否可复用——签名非空且与当前一致、哈希键非空三项同时成立才可复用，任一不成立须重读重算。 */
    fun canReuseCachedCustomHash466(cachedSignature: String, currentSignature: String, cachedHashKey: String): Boolean =
        cachedSignature.isNotEmpty() && cachedSignature == currentSignature && cachedHashKey.isNotEmpty()

    /** 第466批：自定义封面签名账本容量上限——同键经条目键记账，删条目或换文件后旧签名靠失效口清理，上限防长会话无界累积。 */
    const val CUSTOM_SIG_TRACK_MAX_KEYS_466: Int = 512

    fun shouldEvictOldestCustomSig466(entryCount: Int): Boolean = entryCount >= CUSTOM_SIG_TRACK_MAX_KEYS_466

    /** 第466批：并发去重条纹锁下标纯逻辑——同缓存键恒落同一条纹，跨键散列分布，条纹数为非正时钳到 1 防除零。 */
    fun stripeIndexFor466(cacheKey: String, stripes: Int): Int {
        val n = stripes.coerceAtLeast(1)
        return (cacheKey.hashCode().inv() and 0x7fffffff) % n
    }
}
