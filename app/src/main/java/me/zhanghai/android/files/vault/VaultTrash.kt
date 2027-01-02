package me.zhanghai.android.files.vault


/**
 * 保险箱回收站纯逻辑（第62批）：过期判定 / 剩余天数 / 恢复目标命名 / 子树计数。
 * 不触文件系统、不解密 blob。时钟回拨按未到期处理（剩余天数钳制在 [0, RETENTION_DAYS]）。
 */
object VaultTrash {
    const val RETENTION_DAYS = 30
    const val RETENTION_MS = RETENTION_DAYS * 24L * 60L * 60L * 1000L
    /** 回收站根节点 id（虚拟节点，不落盘为真实文件夹内容）。 */
    const val TRASH_ROOT_ID = "__vault_trash__"
    const val TRASH_ROOT_NAME = "回收站"

    /** 是否已超过保留期（恰好 30 天整算过期）；deletedAt 非正（未知时间）算过期可清理，与本地 TrashRules 同口径；未来时间（时钟回拨）不算过期。 */
    fun isExpired(deletedAtMs: Long, nowMs: Long): Boolean {
        if (deletedAtMs <= 0L) return true
        if (nowMs <= deletedAtMs) return false
        return nowMs - deletedAtMs >= RETENTION_MS
    }

    /** 剩余天数（向上取整到天，钳制 [0,30]）：刚删除=30；恰好满 30 天=0。时钟回拨钳制为 30。 */
    fun remainingDays(deletedAtMs: Long, nowMs: Long): Int {
        if (deletedAtMs <= 0L) return RETENTION_DAYS
        if (nowMs <= deletedAtMs) return RETENTION_DAYS
        val remainingMs = RETENTION_MS - (nowMs - deletedAtMs)
        if (remainingMs <= 0L) return 0
        val days = (remainingMs + 24L * 60L * 60L * 1000L - 1L) / (24L * 60L * 60L * 1000L)
        return days.toInt().coerceIn(0, RETENTION_DAYS)
    }

    /** 恢复目标父目录：原父目录存在且未进回收站则回原处，否则根目录。 */
    fun restoreParentId(originalParentId: String?, parentExists: Boolean, parentInTrash: Boolean): String? =
        if (originalParentId != null && parentExists && !parentInTrash) originalParentId else null

    /** 恢复重名自动编号：第308批与 VaultIndex.uniqueName 及 VaultImportCheck.cappedNumberedName 同口径，
     *  编号名按 UTF-8 字节保 255 上限（超限尾部截断 base 保留编号与扩展名，截后仍冲突继续下一编号）；
     *  无冲突时原样返回（含超长原名只在备份导入等既有边界处理，不在此强行截断）。 */
    fun uniqueRestoreName(desired: String, siblingNames: Collection<String>): String {
        val siblings = siblingNames.toMutableSet()
        if (desired !in siblings) return desired
        val dot = desired.lastIndexOf('.')
        val base = if (dot > 0) desired.substring(0, dot) else desired
        val ext = if (dot > 0) desired.substring(dot) else ""
        var i = 1
        while (true) {
            val candidate = VaultImportCheck.cappedNumberedName(base, ext, i)
            if (candidate !in siblings) return candidate
            i++
        }
    }

    /** 一棵回收站子树的文件数与总大小（文件夹节点计入文件夹数，文件计入文件数）。 */
    data class SubtreeStats(val files: Int, val folders: Int, val bytes: Long)

    fun subtreeStats(nodes: List<VaultNode>, rootId: String): SubtreeStats {
        val byId = nodes.associateBy { it.id }
        val children = HashMap<String, MutableList<VaultNode>>()
        for (n in nodes) {
            val p = n.parentId
            if (p != null) children.getOrPut(p) { mutableListOf() }.add(n)
        }
        var files = 0
        var folders = 0
        var bytes = 0L
        val seen = HashSet<String>()
        fun visit(id: String) {
            if (!seen.add(id)) return
            val node = byId[id] ?: return
            if (node.isDirectory) folders++ else {
                files++
                val s = node.size.coerceAtLeast(0L)
                bytes = if (bytes > Long.MAX_VALUE - s) Long.MAX_VALUE else bytes + s
            }
            children[id].orEmpty().forEach { visit(it.id) }
        }
        visit(rootId)
        return SubtreeStats(files, folders, bytes)
    }

    /** 回收站条目是否属于直接顶层项（parentId 为回收站根）。 */
    // 第539批：回收站条目行读屏纯逻辑——行名经 DialogText 单行截断（28 字尾截）、副行单行省略，Row 无 semantics 时长名读屏只剩截断形、副行只剩可见尾；
    // 此口径读屏拼「完整原名 + 完整副行」逗号连接（双侧空白 trim，单侧空只回另一侧、双空回空串），视觉截断不变（与 534/537/538 行读屏同分工）。
    fun trashRowContentDescription539(name: String?, subline: String?): String {
        val n539 = name?.trim().orEmpty()
        val s539 = subline?.trim().orEmpty()
        return when {
            n539.isEmpty() && s539.isEmpty() -> ""
            n539.isEmpty() -> s539
            s539.isEmpty() -> n539
            else -> n539 + "，" + s539
        }
    }
    // 第539批：回收站打开落点纯逻辑——弹窗此前无 LazyListState，打开恒从首条起滚，505 待清理段（真过期/未知时间）
    // 条目埋在降序列表尾部难寻；此口径与 needsCleanupHighlight505 同源：首个待清理条目下标，无待清理/空集回 -1。
    fun trashScrollTarget539(list: List<VaultNode>, nowMs: Long): Int {
        if (list.isEmpty()) return -1
        return list.indexOfFirst { needsCleanupHighlight505(it.trashedAt, nowMs) }
    }
    // 第550批：回收站行内钮读屏辨识纯逻辑——行内「恢复/彻底删除」两钮同文，读屏逐行只听动作无法定位对象条目，
    // 且相邻同名异路径条目仅靠行读屏(539)切换焦点后仍分不清钮属哪一条；此口径各回「恢复<完整原名> / 彻底删除<完整原名>」
    // （名 trim、空名回「未命名条目」与 parentLabel 空名口径同源，均不截断与 539 整名同源），供两钮 contentDescription 消费。
    fun restoreButtonContentDescription550(name: String?): String =
        "恢复" + lineName550(name) + "，将移回原目录"

    fun purgeButtonContentDescription550(name: String?): String =
        "彻底删除" + lineName550(name) + "，不可恢复"

    private fun lineName550(name: String?): String =
        """ + name?.trim()?.ifEmpty { "未命名条目" }.orEmpty().ifEmpty { "未命名条目" } + """

    // 第550批：单条彻底删除确认正文读屏纯逻辑——视觉正文经 confirmNameText337 保尾截断(28 字)长名只剩截断形，
    // 读屏只听截断名无法确认将删哪一条；此口径回「确定彻底删除“<完整原名>”吗？此操作不可恢复。」同源整句
    // （名仅 trim 不截断、空名回未命名条目），呼应 337「完整名在列表行可查」分工，视觉截断不变。
    fun purgeConfirmContentDescription550(name: String?): String =
        "确定彻底删除“" + name?.trim()?.ifEmpty { "未命名条目" }.orEmpty().ifEmpty { "未命名条目" } + "”吗？此操作不可恢复。"

    fun isTrashTopLevel(node: VaultNode): Boolean = node.parentId == TRASH_ROOT_ID

    // 第457批：回收站行状态是否用 error 色——复用本地 TrashRules 第392批口径：真过期且时间已知才染 error，
    // 未知时间仅待清理不染防误报紧急，时钟回拨不算过期。纯逻辑。
    fun statusUsesError457(trashedAtMs: Long, nowMs: Long): Boolean =
        trashedAtMs > 0L && isExpired(trashedAtMs, nowMs)

    // 第457批：回收站列表行副文案纯逻辑——状态段提前到删除日期前，防单行省略把最要紧的过期或剩余信息截掉；
    // 未知时间不拼日期不显剩余 30 天误导文，直接报删除时间未知待清理；文件夹行可附子树文件数与占用。
    fun rowSubline457(kindText: String, folderInfoText: String?, deletedAtText: String?, trashedAtMs: Long, nowMs: Long): String {
        val kind457 = kindText.trim()
        val folder457 = folderInfoText?.trim().orEmpty()
        val kindDisplay457 = when {
            kind457.isEmpty() -> folder457
            folder457.isEmpty() -> kind457
            else -> kind457 + "（" + folder457 + "）"
        }
        val status457 = when {
            trashedAtMs <= 0L -> "删除时间未知，待清理"
            remainingDays(trashedAtMs, nowMs) <= 0 -> "已过期，待清理"
            remainingDays(trashedAtMs, nowMs) == 1 -> "剩余 1 天"
            else -> "剩余 " + remainingDays(trashedAtMs, nowMs) + " 天"
        }
        val parts457 = ArrayList<String>()
        if (kindDisplay457.isNotEmpty()) parts457.add(kindDisplay457)
        parts457.add(status457)
        val date457 = deletedAtText?.trim().orEmpty()
        if (trashedAtMs > 0L && date457.isNotEmpty()) parts457.add(date457)
        return parts457.joinToString(" · ")
    }


    // 第505批：回收站列表排序纯逻辑——旧 trashItems 按 trashedAt 降序（最新在前），与行内状态段
    // （剩余/过期）优先的视觉口径脱节：已过期待清理与未知时间条目被埋在列表尾部难寻，而「最旧已删除」
    // 提醒口径恰指最优先条目。此口径仍按删除时间降序承载「最近删除在前」的列表预期，但把已过期
    // （含未知时间）条目标记为待清理段并在提醒行给出可达计数，列表本身保持降序不变（不改动 VaultManager 排序）。
    // 本函数只判条目是否属待清理段（真过期且时间已知用 error 色的既有口径由 statusUsesError457 承载），供行样式与测试同源。
    fun needsCleanupHighlight505(trashedAtMs: Long, nowMs: Long): Boolean =
        trashedAtMs <= 0L || isExpired(trashedAtMs, nowMs)

    // 第505批：副行最长段截断纯逻辑——行副文案由 Compose 单行 Ellipsis 截尾，但调用方先拼全量
    // （大小 · 剩余 · 日期可达 40+ 字），窄屏上状态段常被尾部日期挤到截断外。此纯逻辑在拼装时
    // 把日期段缩为仅日期（去掉时分秒）优先保状态段完整，短行与未知时间口径不变，仅供调用方拼日期入参时取舍。
    fun sublineDateText505(deletedAtText: String?): String {
        val t = deletedAtText?.trim().orEmpty()
        if (t.length < 10) return t
        return t.substring(0, 10)
    }

    // 第505批：空态与加载态可分谓词——弹窗打开即同步读索引（trashItems 为内存索引同步返回），
    // 无异步加载态；故空列表恒为空态而非加载中。此谓词锁死：仅 items 为空且弹窗已确认为空态时
    // 才显空态文（避免后续若引入异步时误把加载中当空态），调用方据此渲染。
    fun isEmptyTrash505(itemCount: Int): Boolean = itemCount <= 0
    /** 删除时间文案格式化由调用方提供 SimpleDateFormat（避免库内依赖时区口径分歧）；这里只做剩余天数文案。 */
    fun remainingText(deletedAtMs: Long, nowMs: Long): String {
        val d = remainingDays(deletedAtMs, nowMs)
        return when {
            d <= 0 -> "已过期，待清理"
            d == 1 -> "剩余 1 天"
            else -> "剩余 $d 天"
        }
    }
}
