package me.zhanghai.android.files.library

// 媒体扫描去重纯逻辑（第 160 批）：本地扫描中目录条目复用已列出的子列表结果，
// 避免 isImageFolder 对同一目录重复 listFiles。纯判定不读盘，调用方按既有口径继续深入。
object MediaScanDedupRules {

    /** 图片文件夹判定结果：图片占多数时为 true，与既有 images 大于 0 且 images 大于等于 others 口径一致。 */
    fun isImageMajority(images: Int, others: Int): Boolean {
        val safeImages = images.coerceAtLeast(0)
        val safeOthers = others.coerceAtLeast(0)
        return safeImages > 0 && safeImages >= safeOthers
    }

    /** 单目录图片统计 oracle：对已列出子项名称逐项归类，供复用路径调用同一判定。
     *  归类口径与既有 isImageFolder 一致：隐藏名跳过、子目录按 2 计、图片名计图片、其余计其他。 */
    fun countKinds(names: List<String>, isDirectoryFlags: List<Boolean>, isImageFlags: List<Boolean>): Pair<Int, Int> {
        var images = 0
        var others = 0
        val safeFlags = isDirectoryFlags.size == names.size && isImageFlags.size == names.size
        for (index in names.indices) {
            val name = names[index]
            if (name.startsWith(".")) continue
            val directory = if (safeFlags) isDirectoryFlags[index] else false
            val image = if (safeFlags) isImageFlags[index] else false
            if (directory) {
                others += 2
            } else if (!name.startsWith("._") && image) {
                images++
            } else {
                others++
            }
        }
        return Pair(images, others)
    }

    /** 复用判定：子列表非空引用即复用其分类结果，不再重复列目录。 */
    fun shouldReuseListing(listedChildCount: Int): Boolean = listedChildCount.coerceAtLeast(0) > 0

    /** Batch 317: within-directory cancellation / result cap gate for the local DFS.
     *  The outer loop checked cancellation and the result cap only between directories,
     *  so one huge directory (or a manga zip probe) could run long after cancel or cap.
     *  Callers break the child loop when this returns true. */
    fun shouldStopChildLoop(cancelled: Boolean, foundCount: Int, maxResults: Int): Boolean =
        cancelled || foundCount >= maxResults.coerceAtLeast(0)
}
