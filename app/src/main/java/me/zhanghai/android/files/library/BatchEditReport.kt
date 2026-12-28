package me.zhanghai.android.files.library

/** 批量编辑结果提示纯逻辑（第131批）：批量批处理已返回实际变更数，但对话框旧口径直接 onSaved 关窗，用户看不到「0 项变更」与「N 项未生效」——
 *  部分失败（已选条目未登记、保险箱条目按口径跳过、无实际变化）须明确提示，不允许假装成功。
 *  skipped 为未生效条目数（total-changed 的下界估算由调用方按语义传入：未登记/跳过/已达标合并计），文案口径与既有批量结果一致。 */
object BatchEditReport {
    /** 结果提示：changed 为实际变更数，selected 为已选总数，skipped 为未生效数（调用方按既有口径统计）。 */
    fun line(action: String, selected: Int, changed: Int, skipped: Int = 0): String {
        val sel = selected.coerceAtLeast(0)
        val ch = changed.coerceIn(0, sel)
        val sk = skipped.coerceAtLeast(0)
        return when {
            sel == 0 -> action + "：未选择条目"
            ch == 0 -> action + "：0 项变更（共 " + sel + " 项" + (if (sk > 0) "，" + sk + " 项未生效" else "") + "）"
            sk > 0 -> action + "：已更新 " + ch + " 项，" + sk + " 项未生效（共 " + sel + " 项）"
            else -> action + "：已更新 " + ch + " 项"
        }
    }
}
