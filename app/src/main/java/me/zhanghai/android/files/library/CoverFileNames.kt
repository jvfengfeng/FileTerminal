package me.zhanghai.android.files.library

/** 第215批：自定义封面文件名纯逻辑 - 净化键名加原始键短哈希后缀，防净化同名碰撞覆盖。 */
object CoverFileNames {
    /** FNV-1a 32 位短哈希（对原始键 UTF-8 字节），稳定跨进程，8 位十六进制。 */
    fun shortHash(key: String): String {
        var h = 2166136261u
        for (b in key.toByteArray(Charsets.UTF_8)) {
            h = h xor (b.toInt() and 0xFF).toUInt()
            h *= 16777619u
        }
        return h.toString(16).padStart(8, '0')
    }

    // 第312批：启动清理孤儿封面文件的纯判定。coversDir 中文件名不在当前存活条目
    // customCover 集合内视为孤儿（条目被删、旧命名批次残留、恢复自动封面后残留）。
    // 本地明文与保险箱密文同口径一并回收；.tmp 写盘残留由 MediaLibrary.init 单独清理。
    fun isOrphanCoverFileName(fileName: String, liveCoverNames: Set<String>): Boolean =
        fileName !in liveCoverNames

    fun coverFileName(key: String): String {
        val safe = key.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val vault = key.startsWith("v:")
        return "cover_" + safe + "_" + shortHash(key) + if (vault) ".enc" else ".jpg"
    }
}
