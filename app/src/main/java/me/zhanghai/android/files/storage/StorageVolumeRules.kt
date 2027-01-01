package me.zhanghai.android.files.storage

import java.io.File
import java.util.Locale

// 存储卷挂载边界纯逻辑（第179批）：卷列表去重与挂载可达判定，不触 Android，便于单测。
// 卷以规范化路径为身份去重（同一卷重复挂载在系统返回中可能出现两条）；
// 挂载可达要求路径非空、目录形态且在给定已挂载根目录集合之下（与 NavigationItems 的 isMounted 过滤同口径）。
object StorageVolumeRules {

    // 路径归一：去首尾空白、统一斜杠、去尾斜杠（根目录除外）。空串归一为空串。
    fun normalizePath(raw: String): String {
        var s = raw.trim().replace('\\', '/')
        if (s.length > 1) s = s.trimEnd('/')
        return s.lowercase(Locale.ROOT)
    }

    // 同一卷判定：归一路径相等即同卷（大小写与尾斜杠差异不算两卷）。
    fun isSameVolume(a: String, b: String): Boolean =
        normalizePath(a).isNotEmpty() && normalizePath(a) == normalizePath(b)

    // 卷列表去重（保持首次出现顺序）：按归一路径去重，空路径丢弃。
    fun dedupVolumePaths(paths: List<String>): List<String> {
        val seen = LinkedHashSet<String>()
        val out = ArrayList<String>()
        for (p in paths) {
            val n = normalizePath(p)
            if (n.isEmpty()) continue
            if (seen.add(n)) out.add(p.trim())
        }
        return out
    }

    // 本地条目在卷上是否可达（纯判定）：路径已归一且等于某已挂载根或位于其下即视为在挂载卷上；
    // 未知根集合（空）时返回 false（调用方据此把条目判为待复核而非已失效）。
    fun isOnMountedVolume(path: String, mountedRoots: List<String>): Boolean {
        val target = normalizePath(path)
        if (target.isEmpty()) return false
        for (root in mountedRoots) {
            val r = normalizePath(root)
            if (r.isEmpty()) continue
            if (target == r || target.startsWith(r.trimEnd('/') + "/")) return true
        }
        return false
    }

    // 卷目录形态判定（纯判定，与 Android 侧 isMounted 的可观测信号对齐）：路径非空即视为可导航根。
    fun isNavigableVolumeRoot(path: String): Boolean = normalizePath(path).isNotEmpty()

    // 容量统计的可用与总量钳制（纯判定）：负值归零、可用不超过总量，0 总量表示未知。
    fun clampCapacity(totalBytes: Long, freeBytes: Long): Pair<Long, Long> {
        val total = totalBytes.coerceAtLeast(0L)
        val free = freeBytes.coerceIn(0L, total)
        return Pair(total, free)
    }

    // 第342批：抽屉存储副行容量对纯逻辑——此前副行直接以自由空间与总量原值格式化，
    // 底层在个别卷上报可用大于总量或负数时副行会显出大于总量或负数而不可信，且总量为零时应隐藏副行；
    // 此口径复用 clampCapacity 钳制（负数归零、可用不超过总量），总量钳制后为零返回 null 由调用方隐藏副行。
    fun subtitleCapacity342(totalBytes: Long, freeBytes: Long): Pair<Long, Long>? {
        val (total, free) = clampCapacity(totalBytes, freeBytes)
        return if (total <= 0L) null else Pair(total, free)
    }

    // 第439批：抽屉卷根选中态纯逻辑——此前条目选中为路径逐字相等，浏览到卷根子目录时卷根行不高亮、
    // 抽屉内无任何选中行难以定位当前位置；此口径导航根行（设备存储项与存储卷项）在当前位置等于或位于
    // 其下（段边界匹配防前缀误认）时选中，普通条目仅精确相等选中，根目录本身仅精确相等防永亮。
    fun navRootChecked439(currentPath: String?, rootPath: String?, isNavigationRoot: Boolean): Boolean {
        val current439 = normalizePath(currentPath.orEmpty())
        val root439 = normalizePath(rootPath.orEmpty())
        if (current439.isEmpty() || root439.isEmpty()) return false
        if (current439 == root439) return true
        if (!isNavigationRoot) return false
        if (root439 == "/") return false
        return current439.startsWith(root439.trimEnd('/') + "/")
    }

    // 路径是否位于保险箱私有目录之下（纯判定）：保险箱固定在应用私有 filesDir/vault，
    // 与任何外部存储卷无关；外部卷拔出不影响其可达性，调用方据此不把保险箱条目误判失效。
    fun isVaultPrivatePath(path: String, vaultDirPath: String): Boolean {
        val target = normalizePath(path)
        val root = normalizePath(vaultDirPath)
        if (target.isEmpty() || root.isEmpty()) return false
        return target == root || target.startsWith(root.trimEnd('/') + "/")
    }

    // 第248批：导航抽屉存储区同卷入口去重保留标记纯逻辑。抽屉内设备存储项与存储卷项
    // 指向同一卷根时（如 SAF 文档树与主存储卷同卷）同标题同容量副行双入口易混；此口径按
    // 规范化卷路径保留首次出现，null（意图型入口无本地卷路径）与空路径恒保留不误杀，
    // 返回与入参同长同序的保留标记供调用方过滤。此判定不触 Android 便于单测。
    fun dedupKeepFlags(paths: List<String?>): List<Boolean> {
        val seen = LinkedHashSet<String>()
        val out = ArrayList<Boolean>(paths.size)
        for (p in paths) {
            if (p.isNullOrBlank()) { out.add(true); continue }
            out.add(seen.add(normalizePath(p)))
        }
        return out
    }

    // 卷是否在给定卷根之下（工具，供上层把书签与媒体库条目按卷分组计数时复用）。
    fun volumeRootOf(path: String, mountedRoots: List<String>): String? {
        val target = normalizePath(path)
        if (target.isEmpty()) return null
        for (root in mountedRoots) {
            val r = normalizePath(root)
            if (r.isEmpty()) continue
            if (target == r || target.startsWith(r.trimEnd('/') + "/")) return r
        }
        return null
    }

    // 仅供测试与上层以 File 形式调用时的等价入口（路径字符串口径与 normalizePath 一致）。
    fun filePathOf(file: File): String = file.absolutePath
}
