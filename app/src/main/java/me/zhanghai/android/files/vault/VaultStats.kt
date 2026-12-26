package me.zhanghai.android.files.vault

/** 保险箱容量统计的纯逻辑。口径：明文大小为各节点 size 之和（导入时记录的原始文件大小）；密文体积为 blobs 目录下实际 .bin 文件长度之和（含分块 nonce/tag 开销），由调用方枚举后传入。 */
data class VaultStats(
    val fileCount: Int,
    val folderCount: Int,
    /** 明文总大小（字节）：所有文件的原始大小之和，不含文件夹。 */
    val plaintextBytes: Long,
    /** 磁盘密文总大小（字节）：b/<id>.bin 实际文件长度之和；无法枚举时为 0（仅纯逻辑测试用）。 */
    val ciphertextBytes: Long
)

object VaultStatsCalc {
    fun compute(nodes: List<VaultNode>, ciphertextBytes: Long = 0L): VaultStats = VaultStats(
        fileCount = nodes.count { !it.isDirectory },
        folderCount = nodes.count { it.isDirectory },
        plaintextBytes = nodes.filter { !it.isDirectory }.sumOf { it.size.coerceAtLeast(0L) },
        ciphertextBytes = ciphertextBytes.coerceAtLeast(0L)
    )

    /** 密文体积：按节点 id 汇总 blobs 目录里对应 .bin 文件的长度（缺失文件按 0 计）。 */
    fun ciphertextFromLengths(lengthById: Map<String, Long>): Long =
        lengthById.values.sumOf { it.coerceAtLeast(0L) }
}
