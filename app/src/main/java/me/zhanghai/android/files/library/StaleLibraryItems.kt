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

    // Batch 317: local stale detection gate. When external storage state is not
    // mounted (or unknown), local existence checks cannot distinguish a missing
    // file from an unavailable volume, so local entries are neither counted nor
    // judged stale. Vault entries are unaffected by external storage.
    fun shouldCheckLocal(storageMounted: Boolean): Boolean = storageMounted

    fun shouldCheckVaultKey(key: String, vaultUnlocked: Boolean): Boolean =
        isVaultKey(key) && vaultUnlocked

    /** 本地条目的源文件路径（去掉 f: 前缀；无前缀按原样）。 */
    fun localPathOf(key: String): String = key.removePrefix("f:")

    /** 保险箱条目的节点 id（去掉 v: 前缀）。 */
    fun vaultNodeIdOf(key: String): String = key.removePrefix("v:")

    fun detect(
        keys: Collection<String>,
        vaultUnlocked: Boolean,
        localExists: (path: String) -> Boolean,
        vaultNodeExists: (nodeId: String) -> Boolean,
        localStorageMounted: Boolean = true
    ): Detection {
        val stale = LinkedHashSet<String>()
        var checkedLocal = 0
        var checkedVault = 0
        // 第 108 批：先按 key 去重再检测，重复 key 不重复计数（计数口径与 detectInScope 一致）
        for (key in GroupItemKeys.deduped(keys.toList())) {
            if (key.isEmpty()) continue
            if (isVaultKey(key)) {
                if (!vaultUnlocked) continue
                checkedVault++
                if (!vaultNodeExists(vaultNodeIdOf(key))) stale.add(key)
            } else {
                if (!shouldCheckLocal(localStorageMounted)) continue
                checkedLocal++
                if (!localExists(localPathOf(key))) stale.add(key)
            }
        }
        return Detection(stale.toList(), checkedLocal, checkedVault)
    }

    /** 第 76 批：当前作用域扫描结果（失效条目展示项 + 已检测计数）。 */
    data class StaleItem(
        val key: String,
        val title: String,
        val isVault: Boolean
    )

    data class ScopeResult(
        val stale: List<StaleItem>,
        val checkedLocalCount: Int,
        val checkedVaultCount: Int
    ) {
        val hasStale: Boolean get() = stale.isNotEmpty()
        val staleKeys: List<String> get() = stale.map { it.key }
    }

    /**
     * 按当前作用域扫描条目（先按 key 去重、保持输入顺序）：只检测 keyScope 与 [scope] 一致的条目，
     * 另一作用域不计数、不判定；保险箱条目未解锁时不检测、不计数、不出现在结果中。
     * 展示标题：条目标题非空用标题；本地为空回退路径末段；保险箱为空用占位「保险箱文件」不泄露原名。
     */
    fun detectInScope(
        items: List<MediaItem>,
        scope: String,
        vaultUnlocked: Boolean,
        localExists: (path: String) -> Boolean,
        vaultNodeExists: (nodeId: String) -> Boolean,
        localStorageMounted: Boolean = true
    ): ScopeResult {
        val seen = LinkedHashMap<String, MediaItem>()
        for (item in items) {
            if (item.key.isEmpty() || seen.containsKey(item.key)) continue
            seen[item.key] = item
        }
        val stale = ArrayList<StaleItem>()
        var checkedLocal = 0
        var checkedVault = 0
        for ((key, item) in seen) {
            if (MediaLibrary.keyScope(key) != scope) continue
            if (isVaultKey(key)) {
                if (!vaultUnlocked) continue
                checkedVault++
                if (!vaultNodeExists(vaultNodeIdOf(key))) {
                    stale.add(StaleItem(key, item.title.trim().ifEmpty { "保险箱文件" }, true))
                }
            } else {
                if (!shouldCheckLocal(localStorageMounted)) continue
                checkedLocal++
                if (!localExists(localPathOf(key))) {
                    stale.add(StaleItem(key, item.title.trim().ifEmpty { localPathOf(key).substringAfterLast('/') }, false))
                }
            }
        }
        return ScopeResult(stale, checkedLocal, checkedVault)
    }

    /** 确认框汇总文案（纯逻辑版，与既有对话框文案一致）。 */
    fun confirmSummary(count: Int): String =
        if (count <= 0) "没有失效条目。"
        else "检测到 " + count + " 个失效条目（源文件已不存在）。清理将把它们移出媒体库并从所有分组移除，不会删除任何文件。确定清理吗？"

    /** 清理完成文案。 */
    fun resultLine(removed: Int): String = "已清理 " + removed + " 个失效条目"
}
