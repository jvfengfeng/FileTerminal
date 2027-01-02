package me.zhanghai.android.files.filelist

/** 文件列表可见项与空状态口径纯逻辑（第 156 批）：工具栏计数、空状态显隐与搜索排序
 *  必须以隐藏文件过滤与搜索筛选之后的实际显示项为准，避免文件夹里全是隐藏文件或
 *  筛选后无项时仍显示非空计数或误报真空。 */
object FileListDisplayRules {

    /** 按隐藏开关过滤后的可见项数：开关开时原量，关时仅非隐藏项；负量钳零。 */
    fun visibleCount(totalCount: Int, hiddenCount: Int, showHidden: Boolean): Int {
        val total = totalCount.coerceAtLeast(0)
        if (showHidden) return total
        val hidden = hiddenCount.coerceIn(0, total)
        return total - hidden
    }

    /** 实际显示项数：筛选后项数钳到可见总数内，防止计数超过可见总数。 */
    fun displayedCount(visibleCount: Int, shownCount: Int): Int {
        val visible = visibleCount.coerceAtLeast(0)
        return shownCount.coerceIn(0, visible)
    }

    /** 空状态是否显示：仅成功加载且实际显示项为空时显示；加载中与失败恒不显示。 */
    fun showEmpty(isSuccess: Boolean, displayedCount: Int): Boolean =
        isSuccess && displayedCount <= 0
    // 第348批：底部栏选目录标题目录名钳制纯逻辑——选目录模式标题拼当前目录名，长路径名原串直拼撑长标题挤压粘贴钮；
    // trim 后超 24 字首 11 加省略号加尾 12 共 24 字，短名与空名口径不变，实际所选路径不变。
    const val MAX_PICK_DIRECTORY_NAME_CHARS: Int = 24
    fun pickDirectoryTitleName348(name: String?): String {
        val raw = name?.trim().orEmpty()
        if (raw.length <= MAX_PICK_DIRECTORY_NAME_CHARS) return raw
        val head = (MAX_PICK_DIRECTORY_NAME_CHARS - 1) / 2
        val tail = MAX_PICK_DIRECTORY_NAME_CHARS - 1 - head
        return raw.substring(0, head) + "…" + raw.substring(raw.length - tail)
    }


    // 第594批：展开态顶栏筛选钮回溢出口径纯逻辑——回 true 时调用方把筛选钮 isVisible 置 false 走溢出菜单（入口不删、展开态溢出仍可达），
    // 收起态回 false 保持 586 收起常驻不回退；与排序钮展开互斥（261 只留搜索框不逐字同判）分工，调用方以本口径取显隐。
    fun searchFilterOverflowWhenExpanded594(searchExpanded: Boolean): Boolean = searchExpanded

    // 第594批：筛选钮溢出读屏纯逻辑——展开态经溢出入口打开时读屏须听筛选已启用或未启用，与 586 搜索框尾缀、424 行内已启用标记同源；
    // 收起态顶栏常驻行标题已直报（424），本口径仅展开溢出用，调用方以本口径拼讲解名。
    fun searchFilterOverflowContentDescription594(hasActiveFilter: Boolean, baseTitle: String?): String {
        val base594 = baseTitle?.trim().orEmpty()
        if (base594.isEmpty()) return "搜索筛选"
        return if (hasActiveFilter) base594 + "，筛选已启用" else base594
    }

    /** 隐藏文件名口径（与本地及文档提供方一致）：以点开头即隐藏，点与双点同属隐藏；空与未知不隐藏。 */
    fun isHiddenFileName(name: String?): Boolean = name != null && name.startsWith(".")

    // 第260批：面包屑去重纯逻辑——当前目录已是末项激活态时，根标记与末项同名不双显；工具栏菜单的返回上级与面包屑上级项同为返回入口时只保留面包屑一处。
    fun shouldShowRootTrailItem(rootName: String, trailNames: List<String>): Boolean {
        val root = rootName.trim()
        if (root.isEmpty()) return true
        val first = trailNames.firstOrNull()?.trim().orEmpty()
        return first != root
    }

    fun shouldShowNavigateUpMenuItem(breadcrumbCanNavigateUp: Boolean): Boolean = !breadcrumbCanNavigateUp

    // 第373批：面包屑长目录名截断纯逻辑——目录名过长时尾截只留前缀，同级长名前缀相同尾部不同难分辨；
    // 此口径超 24 字取首 11 加省略号加尾 12 共 24 字（与 pickDirectoryTitleName348 同形态），短名与空名口径不变，实际路径不变。
    fun breadcrumbName373(name: String?): String {
        val raw = name?.trim().orEmpty()
        if (raw.length <= 24) return raw
        return raw.substring(0, 11) + "…" + raw.substring(raw.length - 12)
    }

    // 第516批：面包屑滚动目标段钳制纯逻辑——selectedIndex 越界（空链或恢复态不一致）时
    // getChildAt 回 null 直接解引用崩溃、滚动落点也不确定；此口径空链回 -1 由调用方跳过滚动，
    // 负值钳 0、超尾钳末段，与 navigateUp 裁剪后 trail 同源不改正常段定位。
    fun breadcrumbScrollTarget516(selectedIndex: Int, itemCount: Int): Int {
        if (itemCount <= 0) return -1
        return selectedIndex.coerceIn(0, itemCount - 1)
    }
    // 第373批：面包屑是否可横滑纯逻辑——HorizontalScrollView 恒可滑，深层路径整链宽超可见宽时当前项滚到右侧不可见先滑；
    // 此口径按总宽减可见宽判定：总宽不大于可见宽为假（不滑），大于则为真（可滑到当前项）；负量钳零，零可见宽回退可滑口径不变。
    // 第516批：面包屑段读屏文案纯逻辑——段文本此前仅显 373 截断名且根项无 contentDescription，
    // 长目录名读屏只剩中段省略串听不出完整段名，当前段与普通段同读无法分辨所在层级；
    // 此口径读屏回完整原名（未截断），当前段后拼（当前位置），非当前段原名，空名回空串。
    fun breadcrumbContentDescription516(fullName: String?, isSelected: Boolean): String {
        val raw = fullName?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        return if (isSelected) raw + "（当前位置）" else raw
    }
    fun breadcrumbNeedsScroll373(totalWidthDp: Int, visibleWidthDp: Int): Boolean {
        val total = totalWidthDp.coerceAtLeast(0)
        val visible = visibleWidthDp.coerceAtLeast(0)
        if (visible <= 0) return true
        return total > visible
    }

    // 第389批：多选标题无障碍纯逻辑——标题仅裸数字时屏幕阅读器只读数字读不出已选量语义，
    // 此口径在数字前补已选二字后拼数字（负数钳零），视觉标题仍只显数字不变。
    fun selectTitleContentDescription389(count: Int): String {
        val clamped = count.coerceAtLeast(0)
        return "已选 " + clamped.toString()
    }

    // 第464批：底栏粘贴标题无障碍纯逻辑——底栏标题（移动加数、复制加数、提取加数）为动作加裸数字，
    // 底栏 toolbar 本身未设 contentDescription，读屏单报数字外文混读听不出待粘贴量；此口径补待粘贴语义后拼数（负数钳零），视觉标题仍由既有资源串不变。
    fun pasteTitleContentDescription464(count: Int): String {
        val clamped464 = count.coerceAtLeast(0)
        return "待粘贴 " + clamped464.toString() + " 项"
    }

    // 第568批：底栏粘贴标题动作分档无障碍纯逻辑——464 口径仅报「待粘贴 N 项」，不分复制/移动/提取三档，
    // 与可见标题资源串（file_list_paste_copy/move/extract_title_format 三档）分叉，读屏听不出当前待执行动作；
    // 此口径与 updateBottomToolbar 可见标题同判（copy 且全归档源为提取、copy 非全归档为复制、非 copy 为移动），
    // 负数钳零同 464；464 函数本体与既有测试口径不变（533 等回归面同源引用）。
    fun pasteTitleContentDescription568(copy: Boolean, allArchiveSources: Boolean, count: Int): String {
        val clamped568 = count.coerceAtLeast(0)
        val verb568 = when {
            copy && allArchiveSources -> "待提取"
            copy -> "待复制"
            else -> "待移动"
        }
        return verb568 + " " + clamped568.toString() + " 项"
    }

    // 第568批：底栏粘贴动作项只读讲解纯逻辑——action_paste 在目标目录只读时仅 isEnabled=false 变灰，
    // 代码此前未设该项 contentDescription，禁用项点不到、「目标为只读」复检 Toast（pasteFiles 入口 231）读屏不可达，
    // 聚焦时只播「粘贴/在此提取」听不出为何不可用；此口径在动作名后补原因（提取与粘贴同门同判、动词随动作切换），
    // 可用时回动作名原样，菜单项标题资源串不变。
    fun pasteActionContentDescription568(actionLabel: String, isExtract: Boolean, targetReadOnly: Boolean): String {
        if (!targetReadOnly) return actionLabel
        return actionLabel + if (isExtract) "，目标为只读目录，不可提取" else "，目标为只读目录，不可粘贴"
    }

    // 第464批：底栏选目录标题无障碍纯逻辑——标题含当前目录截断名时读屏只读名拼串，听不出点击导航图标即确认选择此目录；
    // 此口径在截断名后补确认语义，空名（路径无名时）退纯确认句不带孤悬分隔，名先去首尾空格。
    fun pickDirectoryTitleContentDescription464(name: String?): String {
        val trimmed464 = name?.trim().orEmpty()
        return if (trimmed464.isEmpty()) "点击导航图标确认选择当前目录" else "当前目录 " + trimmed464 + "，点击导航图标确认选择"
    }

    // 第464批：全选菜单项可达口径纯逻辑——主菜单全选入口在列表为空时点之无项可选无反馈，
    // 且拾取单选模式入口本就不可见；此口径仅列表非空且允许多选时可达，空列表恒禁用显灰，负量钳零与空等价。
    // 注意已全选时入口仍可达（重算无害且标题数不变可感知），不在此收口防误伤既有键盘快捷全选路径。
    fun selectAllEnabled464(itemCount: Int, allowMultiple: Boolean): Boolean {
        val total464 = itemCount.coerceAtLeast(0)
        if (!allowMultiple) return false
        return total464 > 0
    }

    // 第533批：多选操作栏全选行显隐纯逻辑——菜单含全选行但 updateOverlayToolbar 仅在 pick 模式管其显隐，
    // 普通多选恒显可点的全选行（已全选时再点无变化且无禁用态）；此口径已全选（选中数≥可选总数且总数>0）恒隐，
    // 未全选/零条目显行（与行内全选钮禁用态同判），调用方以可选条目总数传入。
    fun selectAllRowVisible533(selectedCount: Int, selectableTotal: Int): Boolean =
        selectableTotal <= 0 || selectedCount < selectableTotal
    // 第533批：多选操作栏已选读屏纯逻辑——标题资源串为「已选 N 项文件」视觉长串，读屏经 toolbar contentDescription 现仅回「已选 N」；
    // 此口径读屏补项数语义（与底栏粘贴 464 待粘贴 N 项同分工，负值钳零），视觉标题资源串不变。
    fun selectTitleContentDescription533(count: Int): String =
        "已选 " + count.coerceAtLeast(0).toString() + " 项"
    // 第389批：删除危险项纯逻辑——单项菜单与多选栏删除项图标是否走危险色由动作等值判定，
    // 供调用方在渲染删除项图标时取主题 error 色 tint，其余动作恒普通色不变。
    fun isDangerousAction389(actionId: Int, deleteActionId: Int): Boolean = actionId == deleteActionId

    // 第523批：筛选/隐藏开关变化后空状态与副标题刷新口径纯逻辑——此前 onFileListChanged 才重算空视图显隐与文案，
    // 而 onSearchFilterChanged/onShowHiddenFilesChanged 只刷新适配器列表：筛掉全部命中或关隐藏后列表清空却无空提示
    // （306 全隐藏专属句经切换开关永远到不了）、反之清空筛选后空提示残留，副标题残留旧计数同源陈旧。
    // 此口径仅成功态需重算（加载/失败态空视图恒不显与 156 门控不变），重算落点与选路同 onFileListChanged 单源。
    fun emptyStateNeedsRefresh523(isSuccess: Boolean): Boolean = isSuccess

    /** 第523批：空状态文案选路纯逻辑——全隐藏（306）优先于归档空（428）优先于搜索/筛选/真空三分（117），与
     *  onFileListChanged 既有选路逐字同序；archiveEmptyText 由调用方传 ArchiveLimits.entryCountLine428(0) 现值。 */
    fun emptyHint523(isArchiveEmpty: Boolean, archiveEmptyText: String, allHiddenOnly: Boolean, isSearching: Boolean, hasActiveFilter: Boolean, query: String?): String = when {
        allHiddenOnly -> SearchFilter.hiddenOnlyEmptyHint()
        isArchiveEmpty -> archiveEmptyText
        else -> SearchFilter.emptyHint(isSearching, hasActiveFilter, query)
    }

    /** 第523批：空/错长文案读屏纯逻辑——emptyView/errorText 布局 320dp 限宽 4 行尾截，视觉截断后半句时
     *  读屏须回完整原句；此口径 trim 后原样回传，空回空串，实际控件文案不变。 */
    fun emptyStateContentDescription523(text: String?): String = text?.trim().orEmpty()

    /** 特殊文件打开守门：其余类型（管道、字符与块设备、套接字）直接打开会阻塞或无意义，禁止进入打开链。 */
    fun shouldBlockOpen(isOther: Boolean): Boolean = isOther

    /** 路径归一纯口径（与底层路径实现的归一语义同源）：点段丢弃、双点段抵消上一段、绝对路径在根处双点不越根、相对路径保留前置双点、尾斜杠与重复斜杠折叠；相对归一为空返回空串。 */
    fun normalizePathString(path: String): String {
        val absolute = path.startsWith("/")
        val out = mutableListOf<String>()
        for (segment in path.split("/")) {
            if (segment.isEmpty() || segment == ".") {
                continue
            } else if (segment == "..") {
                if (out.isEmpty()) {
                    if (!absolute) out.add(segment)
                } else if (out.last() == "..") {
                    out.add(segment)
                } else {
                    out.removeAt(out.size - 1)
                }
            } else {
                out.add(segment)
            }
        }
        if (!absolute && out.isEmpty()) return ""
        return (if (absolute) "/" else "") + out.joinToString("/")
    }

}