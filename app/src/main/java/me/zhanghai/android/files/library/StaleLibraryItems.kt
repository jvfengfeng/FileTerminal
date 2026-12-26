package me.zhanghai.android.files.library

/** 媒体库失效条目检测的纯逻辑：以调用方注入的存在性判断为输入，不做 IO。
 *  本地条目（f:<路径>）由 localExists 判断源文件是否存在；保险箱条目（v:<nodeId>）仅在解锁时由
 *  vaultNodeExists 判断节点是否仍在索引中——上锁时不检测、不判定失效（避免泄露保险箱内容信息）。 */
object StaleLibraryItems {

    data class Detection(
        /** 已确认失效的条目 key（保持输入顺序、去重）。 */
        val staleKeys: List<String>,
        /** 实际检测的本地条目数。 */
        val checkedLocalCount: Int,
        /** 实际检测的保险箱条目数（未解锁时为 0）。 */
        val checkedVaultCount: Int
    ) {
        val hasStale: Boolean get() = staleKeys.isNotEmpty()
    }

    fun isVaultKey(key: String): Boolean = key.startsWith("v:")

    /** 本地条目的源文件路径（去掉 f: 前缀；无前缀按原样）。 */
    fun localPathOf(key: String): String = key.removePrefix("f:")

    /** 保险箱条目的节点 id（去掉 v: 前缀）。 */
    fun vaultNodeIdOf(key: String): String = key.removePrefix("v:")

    fun detect(
        keys: Collection<String>,
        vaultUnlocked: Boolean,
        localExists: (path: String) -> Boolean,
        vaultNodeExists: (nodeId: String) -> Boolean
    ): Detection {
        val stale = LinkedHashSet<String>()
        var checkedLocal = 0
        var checkedVault = 0
        for (key in keys) {
            if (key.isEmpty()) continue
            if (isVaultKey(key)) {
                if (!vaultUnlocked) continue
                checkedVault++
                if (!vaultNodeExists(vaultNodeIdOf(key))) stale.add(key)
            } else {
                checkedLocal++
                if (!localExists(localPathOf(key))) stale.add(key)
            }
        }
        return Detection(stale.toList(), checkedLocal, checkedVault)
    }
}
