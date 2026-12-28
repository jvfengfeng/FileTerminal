package me.zhanghai.android.files.filelist

/** 第146批：粘贴前纯逻辑预检（源存在性 / 同目录剪切短路），不触文件系统写入与 Job。
 *  isLinux/exists 由调用方以 Path 扩展算好传入（本地路径判定与存在性本身依赖 Provider，单测以布尔复算）。
 *  CI #257：同目录判定改字符串入参精确相等，避免 java8.nio.Path 在单测/无 Provider 环境初始化失败；
 *  调用方传 sourceParent?.toString() 与 targetDirectory.toString()，本地 Linux 路径字符串即其绝对路径文本。 */
object PastePrecheck {

    /** 本地源是否缺失：仅本地 Linux 路径且不存在才判缺失；归档内路径无法廉价预检一律放行交既有 Job 流。 */
    fun isLocalSourceMissing(isLinuxPath: Boolean, exists: Boolean): Boolean =
        isLinuxPath && !exists

    /** 剪切粘贴到源所在目录本身：无操作（同目录移动目标即源，冲突弹窗亦无意义）。
     *  复制到同目录不走此路（复制走既有自动编号「副本」名）。仅本地 Linux 路径且父路径字符串与目标路径字符串精确相等才短路。 */
    fun isCutPasteIntoSameDirectory(sourceParentPath: String?, parentIsLinux: Boolean, targetDirectoryPath: String): Boolean =
        sourceParentPath != null && parentIsLinux && sourceParentPath == targetDirectoryPath
}
