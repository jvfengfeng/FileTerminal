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
    // 单条保存标签替换口径：解析结果经 normalizeAll 后整表替换（空即清空），与批量 applyEdit 的增删分开。
    fun replacementTags377(parsed: Collection<String>?): List<String> = VaultTags.normalizeAll(parsed)
}
