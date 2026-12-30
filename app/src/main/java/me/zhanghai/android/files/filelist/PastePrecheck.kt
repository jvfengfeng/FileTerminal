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

    /** 第231批：粘贴入口（onPaste 键盘/按钮/菜单）可用性纯判定，与底部工具栏 paste 菜单项同口径：
     *  目标目录只读文件系统时不可粘贴（原仅菜单项禁用、pasteFiles 入口不复检，键盘粘贴可绕过直达 Job 失败）。
     *  归档路径目标不在只读判定内（解压落点由 Job 冲突流处理），本判定仅以只读布尔入参收敛。 */
    fun isPasteTargetReadOnlyBlocked(targetIsReadOnly: Boolean): Boolean = targetIsReadOnly

    /** 第231批：剪切后源在粘贴前被外部改名（原路径不存在但同名在父目录以异名存在）与已删的区分口径：
     *  exists=false 且同名新名同逻辑文件无法廉价确认，故一律按已删提示并保留 pasteState 不清除（已在预检中隔离，
     *  其余有效源照常入队）；本函数显式标注「缺失」语义供调用点文案与测试共用，避免剪切与复制混述。
     *  仅本地 Linux 路径参与（归档内同 146 批放行）。 */
    fun isStaleCutSource(isCut: Boolean, isLinuxPath: Boolean, exists: Boolean): Boolean =
        isCut && isLocalSourceMissing(isLinuxPath, exists)

    // 第294批：粘贴一半源失效时的残留计数纯逻辑。原预检按 filterNot 逐源弹 Toast 后整批清状态：
    // 多源时每缺失源各弹一次同类提示且用户无法从提示知晓入队与失效各自几项，此口径仅供调用点汇总展示：
    // 入参为源总数、缺失数与入队数，复检后 caller 以一行汇总呈现（不再逐源 Toast）。计数钳制：负数按 0、
    // 缺失与入队之和不超总数时以入参为准，超总数按总数截缺失侧（预检结果至多出现一次矛盾，两侧同源同数）。
    fun pasteSummaryLine(totalSources: Int, missingCount: Int, effectiveCount: Int): String {
        val total = totalSources.coerceAtLeast(0)
        var missing = missingCount.coerceAtLeast(0)
        if (missing > total) missing = total
        val effective = effectiveCount.coerceAtLeast(0)
        val eff = if (effective > total) total else effective
        return if (missing == 0) "" else "已跳过 " + missing + " 个已失效源，继续粘贴 " + eff + " 项（共 " + total + " 项）"
    }
}
