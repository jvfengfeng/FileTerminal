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

    fun coverFileName(key: String): String {
        val safe = key.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val vault = key.startsWith("v:")
        return "cover_" + safe + "_" + shortHash(key) + if (vault) ".enc" else ".jpg"
    }
}
