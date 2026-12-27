/*
 * 媒体库候选扫描：供“分组 -> 添加内容”选择器使用。
 * 保险箱：遍历保险箱索引中的媒体节点（按类型匹配，图片文件夹视为漫画）；
 * 本地：遍历内部共享存储的常见媒体文件（跳过隐藏文件/Android 目录）。
 */

package me.zhanghai.android.files.library

import android.os.Environment
import me.zhanghai.android.files.core.content.ContentStores
import me.zhanghai.android.files.core.media.MediaFileClassifier
import me.zhanghai.android.files.core.media.MediaFileInspector
import java.io.File
import java.util.Locale

data class MediaCandidate(
    val key: String,
    val type: String,
    val title: String,
    val subtitle: String
)

object MediaScanner {
    private const val MAX_LOCAL_RESULTS = 500
    private const val MAX_LOCAL_DIRS = 30000

    fun isVideoName(name: String): Boolean = MediaFileClassifier.isVideoName(name)

    /** 按作用域与分类扫描可加入分组的媒体文件。需在后台线程调用。旧签名保留：不传参时行为与从前一致。 */
    fun scan(scope: String, type: String): List<MediaCandidate> =
        scanOutcome(scope, type).results

    /**
     * 带进度与取消的扫描：onProgress 按 ScanProgress 节流触发（已扫描目录数/已找到候选数，
     * 保险箱作用域目录数计为已遍历的索引节点数）；isCancelled 在 DFS 每层循环前检查，
     * 为 true 时尽快停下并返回已找到的部分结果（cancelled=true）。不传参时等价于旧 scan。
     */
    fun scanOutcome(
        scope: String,
        type: String,
        onProgress: ((scannedDirs: Int, found: Int) -> Unit)? = null,
        isCancelled: () -> Boolean = { false }
    ): ScanProgress.ScanOutcome =
        if (scope == MediaLibrary.SCOPE_VAULT) scanVault(type, onProgress, isCancelled) else scanLocal(type, onProgress, isCancelled)

    private fun scanVault(type: String, onProgress: ((Int, Int) -> Unit)? = null, isCancelled: () -> Boolean = { false }): ScanProgress.ScanOutcome {
        val vault = ContentStores.vault ?: return ScanProgress.ScanOutcome(emptyList(), false)
        if (!vault.unlocked.value) return ScanProgress.ScanOutcome(emptyList(), false)
        val all = vault.listAllNodes()
        val byParent = all.groupBy { it.parentId }
        val out = mutableListOf<MediaCandidate>()
        var visited = 0
        var cancelled = false
        for (node in all) {
            visited++
            if (onProgress != null && ScanProgress.shouldReport(visited, out.size, false, false)) {
                onProgress(visited, out.size)
            }
            if (isCancelled()) { cancelled = true; break }
            if (node.isDirectory) {
                if (type == MediaLibrary.TYPE_MANGA) {
                    val pages = byParent[node.id].orEmpty().count {
                        !it.isDirectory && MediaFileClassifier.isImageName(it.name) &&
                            !it.name.substringAfterLast('/').startsWith("._")
                    }
                    if (pages > 0) {
                        out.add(
                            MediaCandidate(
                                key = "v:${node.id}",
                                type = type,
                                title = node.name,
                                subtitle = "保险箱文件夹 · $pages 页"
                            )
                        )
                    }
                }
                continue
            }
            if (matchesName(type, node.name)) {
                out.add(
                    MediaCandidate(
                        key = "v:${node.id}",
                        type = type,
                        title = node.name,
                        subtitle = "保险箱 · ${formatSize(node.size)}"
                    )
                )
            }
        }
        return ScanProgress.ScanOutcome(out.sortedBy { it.title.lowercase(Locale.ROOT) }, cancelled)
    }

    private fun scanLocal(type: String, onProgress: ((Int, Int) -> Unit)? = null, isCancelled: () -> Boolean = { false }): ScanProgress.ScanOutcome {
        val root = try {
            Environment.getExternalStorageDirectory()
        } catch (e: Exception) {
            null
        } ?: return ScanProgress.ScanOutcome(emptyList(), false)
        val out = mutableListOf<MediaCandidate>()
        val stack = ArrayDeque<File>()
        stack.add(root)
        var visited = 0
        var cancelled = false
        while (stack.isNotEmpty() && visited < MAX_LOCAL_DIRS && out.size < MAX_LOCAL_RESULTS) {
            if (isCancelled()) { cancelled = true; break }
            val dir = stack.removeLast()
            visited++
            if (onProgress != null && ScanProgress.shouldReport(visited, out.size, false, false)) {
                onProgress(visited, out.size)
            }
            val children = try {
                dir.listFiles()
            } catch (e: Exception) {
                null
            } ?: continue
            for (f in children) {
                val name = f.name
                if (name.startsWith(".")) continue
                if (f.isDirectory) {
                    if (name == "Android") continue
                    if (type == MediaLibrary.TYPE_MANGA && isImageFolder(f)) {
                        out.add(
                            MediaCandidate(
                                key = "f:${f.absolutePath}",
                                type = type,
                                title = name,
                                subtitle = "${f.parentFile?.name ?: "内部存储"} · 图片文件夹"
                            )
                        )
                    }
                    // 仍然继续深入，避免把普通目录误判为图片文件夹时漏掉其中的文件
                    stack.add(f)
                } else if (matchesLocalFile(type, f, name)) {
                    out.add(
                        MediaCandidate(
                            key = "f:${f.absolutePath}",
                            type = type,
                            title = name,
                            subtitle = "${f.parentFile?.name ?: "内部存储"} · ${formatSize(f.length())}"
                        )
                    )
                }
            }
        }
        return ScanProgress.ScanOutcome(out.sortedBy { it.title.lowercase(Locale.ROOT) }, cancelled)
    }

    private fun matchesName(type: String, name: String): Boolean = when (type) {
        MediaLibrary.TYPE_NOVEL -> MediaFileClassifier.isNovelFile(name)
        MediaLibrary.TYPE_MANGA -> MediaFileClassifier.isMangaFile(name)
        MediaLibrary.TYPE_VIDEO -> isVideoName(name)
        MediaLibrary.TYPE_PDF -> MediaFileClassifier.isPdfFile(name)
        else -> false
    }

    private fun matchesLocalFile(type: String, file: File, name: String): Boolean = when (type) {
        MediaLibrary.TYPE_NOVEL -> MediaFileClassifier.isNovelFile(name)
        MediaLibrary.TYPE_VIDEO -> isVideoName(name)
        MediaLibrary.TYPE_PDF -> MediaFileClassifier.isPdfFile(name)
        MediaLibrary.TYPE_MANGA -> when {
            MediaFileClassifier.isMangaArchive(name) -> true
            MediaFileClassifier.extensionOf(name) == "zip" ->
                MediaFileInspector.zipContainsImages(file)
            else -> false
        }
        else -> false
    }

    /** 图片文件夹判定：图片占多数（避免 Download 这类夹着截图的普通目录被当成漫画文件夹）。 */
    private fun isImageFolder(dir: File): Boolean {
        val children = try {
            dir.listFiles()
        } catch (e: Exception) {
            null
        } ?: return false
        var images = 0
        var others = 0
        for (c in children) {
            val name = c.name
            if (name.startsWith(".")) continue
            if (c.isDirectory) {
                others += 2
            } else if (!name.startsWith("._") && MediaFileClassifier.isImageName(name)) {
                images++
            } else {
                others++
            }
        }
        return images > 0 && images >= others
    }

    private fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.ROOT, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.ROOT, "%.1f MB", mb)
        return String.format(Locale.ROOT, "%.2f GB", mb / 1024.0)
    }
}
