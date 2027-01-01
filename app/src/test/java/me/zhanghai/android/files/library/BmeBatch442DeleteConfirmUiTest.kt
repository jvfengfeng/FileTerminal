package me.zhanghai.android.files.library

import me.zhanghai.android.files.vault.VaultBatchOps
import me.zhanghai.android.files.vault.VaultBatchRename
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第442批 删除确认与撤销提示 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch442DeleteConfirmUiTest {

    @Test fun multiDeleteBodyDualDestination() {
        // 全文件/全夹/混合/零/负钳零（双去向句：移入回收站可恢复 或 彻底删除永久）
        assertEquals("确定将选中的 3 个文件移入回收站（可在回收站恢复），或点「彻底删除」直接永久删除吗？", DialogText.multiDeleteBody442(3, 0, 3))
        assertEquals("确定将选中的 3 个文件夹移入回收站（可在回收站恢复），或点「彻底删除」直接永久删除吗？", DialogText.multiDeleteBody442(3, 3, 0))
        assertEquals("确定将选中的 5 项文件和文件夹移入回收站（可在回收站恢复），或点「彻底删除」直接永久删除吗？", DialogText.multiDeleteBody442(5, 2, 3))
        assertEquals("确定将选中的 0 项移入回收站（可在回收站恢复），或点「彻底删除」直接永久删除吗？", DialogText.multiDeleteBody442(0, 0, 0))
        assertEquals("确定将选中的 0 项移入回收站（可在回收站恢复），或点「彻底删除」直接永久删除吗？", DialogText.multiDeleteBody442(-1, 0, 0))
        // 正文含双去向关键词（与两钮文案同词一处承载，不另拼第三句）
        assertTrue(DialogText.multiDeleteBody442(2, 2, 0).contains("彻底删除"))
        assertTrue(DialogText.multiDeleteBody442(2, 2, 0).contains("可在回收站恢复"))
    }

    @Test fun singleVaultConfirmTruncatesName() {
        // 短名原样拼（文件 43 字、夹加尾缀）
        assertEquals("确定将“photo.jpg”移入回收站吗？30 天内可在回收站恢复，逾期自动彻底删除。", VaultBatchOps.singleDeleteConfirmText442("photo.jpg", false))
        assertEquals("确定将“data”及其中的所有内容移入回收站吗？30 天内可在回收站恢复，逾期自动彻底删除。", VaultBatchOps.singleDeleteConfirmText442("data", true))
        // 长名经 28 字保扩展截断后拼（40 字 a 加 .zip → 省略号加 23 字 a 加 .zip 共 28 字）
        val longName442 = "a".repeat(40) + ".zip"
        val expected442 = "确定将“" + "\u2026" + "a".repeat(23) + ".zip”及其中的所有内容移入回收站吗？30 天内可在回收站恢复，逾期自动彻底删除。"
        assertEquals(expected442, VaultBatchOps.singleDeleteConfirmText442(longName442, true))
        // 空名回空引号句（不崩）
        assertEquals("确定将“”移入回收站吗？30 天内可在回收站恢复，逾期自动彻底删除。", VaultBatchOps.singleDeleteConfirmText442(null, false))
    }

    @Test fun trashSuccessTextNamesItem() {
        assertEquals("已将“photo.jpg”移入回收站", DialogText.trashSuccessText442("photo.jpg"))
        assertEquals("已移入回收站", DialogText.trashSuccessText442("  "))
        assertEquals("已移入回收站", DialogText.trashSuccessText442(null))
        // vault 包同值复制与 library 版一致
        assertEquals(DialogText.trashSuccessText442("a.zip"), VaultBatchOps.trashSuccessText442("a.zip"))
    }

    @Test fun regressions337And392And406() {
        // 第337批回归：确认名 28 字保扩展
        assertEquals("photo.jpg", DialogText.confirmNameText337("photo.jpg"))
        assertEquals("\u2026" + "a".repeat(23) + ".zip", DialogText.confirmNameText337("a".repeat(40) + ".zip"))
        // 第392批回归：危险判定（彻底删除为危险、移入回收站非危险）供中立钮着色同源
        assertTrue(DialogText.isDangerousLabel("彻底删除"))
        assertFalse(DialogText.isDangerousLabel("移入回收站"))
        assertTrue(DialogText.isDangerousLabel("清空回收站"))
        // 第406批回归：vault 截断同值
        assertEquals("photo.jpg", VaultBatchRename.truncatePreviewName406("photo.jpg"))
        assertEquals("\u2026" + "a".repeat(27), VaultBatchRename.truncatePreviewName406("a".repeat(40)))
        // 第392批回归：保险箱批量确认原句不变（count/folder 分支）
        assertEquals("确定将选中的 2 项移入回收站吗？其中包含 1 个文件夹，将连同里面的全部子项一并移入回收站。 30 天内可在回收站恢复，逾期自动彻底删除。", VaultBatchOps.deleteConfirmText(2, 1))
    }
}
