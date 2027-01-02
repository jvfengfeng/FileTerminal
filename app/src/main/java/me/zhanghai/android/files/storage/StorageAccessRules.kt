package me.zhanghai.android.files.storage

// 存储授权边界纯逻辑（第 157 批）：授权失效判定、重复弹窗节流与受限目录提示口径。
// 本对象只做纯判定与文案拼装，不作 Android 调用、不读盘，调用方负责真实的系统查询。
object StorageAccessRules {

    /** 本次会话内权限引导最多弹次数：首次冷启动一轮，拒绝后不再在 onResume 重复弹。 */
    const val MAX_PROMPTS_PER_SESSION: Int = 1

    /** 是否还应继续自动引导：已用次数小于上限且本次未被永久关闭时才 true。 */
    fun shouldPromptAgain(promptCount: Int, permanentlyDismissed: Boolean): Boolean {
        if (permanentlyDismissed) return false
        return promptCount.coerceAtLeast(0) < MAX_PROMPTS_PER_SESSION
    }

    /** 计数钳制：负数与超上限都归一到合法区间，供持久化与恢复共用。 */
    fun clampPromptCount(count: Int): Int = count.coerceIn(0, MAX_PROMPTS_PER_SESSION)

    /** 授权是否失效：已保存配置存在但持久化授权列表不含该值时为 true（被撤销或重启后丢失）。 */
    fun isGrantLost(savedUriPresent: Boolean, persistedContains: Boolean): Boolean =
        savedUriPresent && !persistedContains

    // 第345批：授权提示内存储显示名纯逻辑——存储名原串直拼 Toast 时长名（如卷下深层文件夹名）可撑长提示行；
    // 此口径 trim 后超 24 字截尾加省略号共 24 字（沿用全应用 24 字标题口径），短名与空名口径不变。
    fun lostGrantDisplayName345(name: String?): String {
        val raw = name?.trim().orEmpty()
        if (raw.length <= 24) return raw
        return raw.take(23) + "…"
    }

    /** 失效恢复文案（不带恢复入口本身，调用方配已有重新授权入口或编辑入口）：纯拼装便于单测。 */
    fun lostGrantHint(name: String?): String {
        val safeName = lostGrantDisplayName345(name)
        return if (safeName.isEmpty()) "该存储的授权已失效，请重新授权后使用"
        else "“" + safeName + "”的授权已失效，请重新授权后使用"
    }

    /** 受限目录判定：Android/data 与 Android/obb 下非本应用子路径视为系统受限目录。 */
    fun isRestrictedAndroidDir(path: String?, ownPackage: String?): Boolean {
        val text = path?.trim().orEmpty()
        if (text.isEmpty()) return false
        val normalized = text.replace('\\', '/')
        val dataIndex = normalized.indexOf("Android/data/")
        val obbIndex = normalized.indexOf("Android/obb/")
        val index = when {
            dataIndex >= 0 -> dataIndex
            obbIndex >= 0 -> obbIndex
            else -> return false
        }
        val rest = normalized.substring(index)
        val pkg = ownPackage?.trim().orEmpty()
        if (pkg.isEmpty()) return true
        return !rest.startsWith("Android/data/" + pkg) && !rest.startsWith("Android/obb/" + pkg) &&
            rest != "Android/data/" + pkg && rest != "Android/obb/" + pkg
    }

    /** 受限目录提示：说明分区存储限制而非泛泛的无权限，避免用户反复重试或误以为损坏。 */
    fun restrictedHint(path: String?, ownPackage: String?): String? {
        if (!isRestrictedAndroidDir(path, ownPackage)) return null
        return "该目录受系统分区存储限制，只能访问本应用自己的子目录，请用系统文件选择器重新授权或改用其他目录"
    }

    // 第295批：SAF 授权失效的存储计数纯逻辑。原 onStorageListChanged 逐条 Toast 且仅报首个失效存储，
    // 全部失效时用户不知共几项需重新授权；此口径仅计数与文案拼装：总数、失效数与已失效名称列表
    //（调用方传入已截断名称或由本函数截断前 3 项），文案明确计数与首项名称，不重复弹多条。
    const val MAX_LOST_GRANT_NAMES: Int = 3
    fun lostGrantCount(totalDocumentTrees: Int, lostCount: Int): Int =
        lostCount.coerceIn(0, totalDocumentTrees.coerceAtLeast(0))

    fun lostGrantSummary(totalDocumentTrees: Int, lostNames: List<String>?): String {
        val lost = lostGrantCount(totalDocumentTrees, lostNames?.size ?: 0)
        if (lost == 0) return ""
        val first = lostGrantDisplayName345(lostNames.orEmpty().firstOrNull())
        val more = if (lost > 1) "等 " + lost + " 项" else "的"
        return if (first.isEmpty()) lost.toString() + " 项存储授权已失效，请重新授权后使用"
        else "“" + first + "”" + more + "授权已失效，请重新授权后使用"
    }

    /** 媒体部分授权判定（仅部分照片）：系统仅授予少部分媒体时库只显示已授权部分，不误报为空或报错。 */
    // 第227批：新增 SAF 存储的前置判定——系统持久化授权保存失败时不应把存储加入书签
    //（原代码忽略 takePersistable 返回值，授权未落盘也入库，后续每次访问才以底层错误失败）。
    fun shouldAddStorage(persistedOk: Boolean): Boolean = persistedOk

    // 第227批：持久化授权保存失败文案：说明未添加成功并引导重选（系统授权上限或厂商限制时 SecurityException 走此口径）。
    fun persistFailedHint(name: String?): String {
        val safeName = lostGrantDisplayName345(name)
        return if (safeName.isEmpty()) "授权保存失败，未添加该存储，请重新选择文件夹后重试"
        else "“" + safeName + "”的授权保存失败，未添加该存储，请重新选择文件夹后重试"
    }

    // 第227批：删除已保存 SAF 存储时应同时释放其持久化授权（原代码从不释放，系统每应用授权槽位被删存储永久占用，
    // 槽位耗尽后新增授权 takePersistable 抛 SecurityException）。仅当系统持久化列表中确有该授权时才释放。
    fun shouldReleaseOnRemove(persistedPresent: Boolean): Boolean = persistedPresent

    // 第227批：SAF 授权仅读（持久化时读写取不到退回只读）时文件系统应报只读，使剪切与删除等写入口隐藏，
    // 而非菜单全显后写失败（原 DocumentFileSystem.isReadOnly 恒 false）。无持久化条目（临时授权）不判只读，行为不变。
    fun isReadOnlyGrant(persistedPresent: Boolean, writePermission: Boolean): Boolean =
        persistedPresent && !writePermission

    // 第255批：文件列表失败时工具栏副标题是否保留泛化错误标记纯逻辑。无文件失败时内容区
    // 错误区已显详细错误，副标题再显泛化错误属同义双显，故仅已有文件时保留副标题，
    // 已有文件时详细错误以 Toast 呈现，副标题作持久标记保留。
    fun shouldShowGenericFailureSubtitle(hasFiles: Boolean): Boolean = hasFiles

    // 第255批：存储列表行第二行描述纯逻辑。名称回退为完整地址且与描述逐字相同时
    // 两行同显同一长地址，返回空串供调用方隐藏第二行；异名时保留描述原样。
    fun storageRowDescription(name: String?, description: String?): String {
        val desc = description?.trim().orEmpty()
        if (desc.isEmpty()) return ""
        return if (name?.trim().orEmpty() == desc) "" else desc
    }

    // 第439批：存储列表行描述长址纯逻辑——描述为完整地址或 SAF 内容 URI 时原样交布局尾截，
    // 长址首段占满行宽、尾段（真实文件夹与授权尾段）在行内不可见，同名存储难以区分；
    // 此口径先沿用第255批与名逐字重复隐藏，超 64 字中段省略共 64 字保首尾，短址原样。
    fun storageRowDescription439(name: String?, description: String?): String {
        val desc439 = storageRowDescription(name, description)
        if (desc439.length <= 64) return desc439
        val head439 = 32
        val tail439 = 64 - 1 - head439
        return desc439.substring(0, head439) + '…' + desc439.substring(desc439.length - tail439)
    }

    // 第515批：存储列表行名称展示纯逻辑——隐藏(storage.isVisible=false)仅靠 @color/storage_name
    // 次要色淡化与可见行分辨（扫读看不出哪行被隐藏），且长名直填交布局尾截丢尾段；
    // 此口径隐藏时名称后追加（已隐藏）直报且整串上限 28 字（名与后缀同框，后缀恒完整），
    // 与书签失效名行（343）同分工；可见时短名原样、超 28 字尾截加省略号。
    fun storageRowName515(name: String?, isVisible: Boolean): String {
        val raw = name?.trim().orEmpty()
        if (isVisible) {
            if (raw.length <= 28) return raw
            return raw.take(27) + '…'
        }
        val suffix = "（已隐藏）"
        val budget = 28 - suffix.length
        val head = if (raw.length <= budget) raw else raw.take(budget - 1) + '…'
        return head + suffix
    }

    // 第515批：编辑存储弹窗路径/URI 展示纯逻辑——设备存储 linuxPath 与文档树 URI 此前全量直填
    // 只读输入框，长 URI/路径首段占满框宽、卷尾段与授权尾段不可见难以核对所选目录，
    // 且与书签编辑弹窗（343 editPathText343 中段省略 64 字）分工不一致；
    // 此口径与 343 同界委托（64 字内原样 trim 后，超限中段省略共 64 字保首尾），实际路径字段不变。
    fun storageEditPathText515(pathText: String?): String =
        me.zhanghai.android.files.navigation.BookmarkEntryRules.editPathText343(pathText)
    fun isPartialMedia(grantedCount: Int, totalKnownCount: Int): Boolean {
        val granted = grantedCount.coerceAtLeast(0)
        val total = totalKnownCount.coerceAtLeast(0)
        return total > 0 && granted in 1 until total
    }
}
