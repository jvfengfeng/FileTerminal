package me.zhanghai.android.files.vault

// 第377批：保险箱单条与批量标签编辑纯逻辑。标签权威值只经 VaultTags 规范化后写入加密索引。
object VaultTagUi377 {
    // 单条编辑弹窗标题：只报文件名不报标签数，避免与行内副行标签段同数双显。
    fun singleEditTitle377(): String = "编辑标签/备注"
    // 输入框单行上限：单标签 24 字至多 8 个加分隔符留裕量，超限截断在输入侧（权威规范化仍由 VaultTags 再钳）。
    fun clampTagInput377(text: String?): String = (text ?: "").take(24 * 8 + 7)
    // 移除输入同样钳长：移除侧无写入风险但同口径防超长粘贴撑高输入框。
    fun clampRemoveInput377(text: String?): String = (text ?: "").take(24 * 8 + 7)
    // 批量保存可用性：添加与移除解析后均空且未勾选备注时无可保存动作，确认钮据此禁用（界面仍可取消退出）。
    fun canSaveBatch377(addParsedCount: Int, removeParsedCount: Int, editNote: Boolean): Boolean =
        addParsedCount.coerceAtLeast(0) + removeParsedCount.coerceAtLeast(0) > 0 || editNote
    // 第524批：单条保存可用性纯逻辑——批量已有 canSaveBatch377 按增删/备注勾选禁用无动作态确认钮，单条恒可点且无变化时走服务端短路回「无变化」假成功；
    // 此口径新旧标签（已规范化集合）与备注逐字不等才可保存，与批量无动作恒禁用同源；只定可用性不改比对与写入本体。
    fun canSaveSingle524(oldTags: Collection<String>?, newTags: Collection<String>?, oldNote: String?, newNote: String?): Boolean =
        VaultTags.normalizeAll(oldTags) != VaultTags.normalizeAll(newTags) || VaultTags.normalizeNote(oldNote) != VaultTags.normalizeNote(newNote)
    // 第524批：单条弹窗文件名回显纯逻辑——此前原名直显仅靠 Compose 单行 Ellipsis 尾截，长名同前缀异扩展名不可分且读屏只剩尾截段；
    // 此口径视觉经 513 保扩展名 28 字截断（与行主行/搜索命中行同源），读屏回完整原名（trim），短名两口径一致。
    fun singleEditName524(name: String?): String = VaultRowInfo.rowDisplayName513(name)
    fun singleEditNameContentDescription524(name: String?): String = (name ?: "").trim()
    // 单条保存标签替换口径：解析结果经 normalizeAll 后整表替换（空即清空），与批量 applyEdit 的增删分开。
    fun replacementTags377(parsed: Collection<String>?): List<String> = VaultTags.normalizeAll(parsed)
}
