
package me.zhanghai.android.files.ui.vault

import me.zhanghai.android.files.library.DialogText
import me.zhanghai.android.files.library.LoadFeedback
import me.zhanghai.android.files.ui.reader.ParagraphCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第573批：保险箱文件预览界面 UI 复查纯逻辑（手工核算）。
// 1) VaultPreviewRules.textPreviewSelectable573：保险箱文本恒不可选（移除选文容器守卫）。
// 2) VaultPreviewRules.imagePreviewDescription573：图片讲解名「图片预览：<保扩展名名>」。
// 既有口径回归：102 预览状态文案、247/253/337 标题/预览名截断、359 段落复制门与小说侧恒禁口径。
class BmeBatch573VaultPreviewUiTest {

    @Test fun textNotSelectable573() {
        // 恒不可选：保险箱文本不得经选文容器写入系统剪贴板（守卫函数无参数恒 false）
        assertFalse(VaultPreviewRules.textPreviewSelectable573())
        // 与小说侧恒禁口径同源：保险箱 key 恒不可复制、本地空段不可复制（本批不放宽）
        assertFalse(ParagraphCopy.canCopy("v:abc", "hello"))
        assertEquals(null, ParagraphCopy.textToCopy("v:abc", "hello"))
        assertFalse(ParagraphCopy.canCopy("f:/x.txt", "   "))
        assertTrue(ParagraphCopy.canCopy("f:/x.txt", "hello"))
    }

    @Test fun imageDesc573() {
        // 短名原样拼前缀（讲解名与顶部标题不再同文裸名）
        assertEquals("图片预览：photo.jpg", VaultPreviewRules.imagePreviewDescription573("photo.jpg"))
        // null/空白名回空名拼前缀（与 previewNameText 同口径）
        assertEquals("图片预览：", VaultPreviewRules.imagePreviewDescription573(null))
        assertEquals("图片预览：", VaultPreviewRules.imagePreviewDescription573("  "))
        // 长名保扩展名截断（28 字：省略号+23 字尾段+.jpg）
        val longName = "a".repeat(40) + ".jpg"
        assertEquals("图片预览：\u2026" + "a".repeat(23) + ".jpg", VaultPreviewRules.imagePreviewDescription573(longName))
    }

    @Test fun regression102_247_253_337() {
        // 102：预览状态文案本体不变（失败优先、图片/文本通道分档）
        assertEquals("无法解密或打开该文件", LoadFeedback.previewStateLabel(true, true))
        assertEquals("无法解密或打开该文件", LoadFeedback.previewStateLabel(true, false))
        assertEquals("正在解码图片\u2026", LoadFeedback.previewStateLabel(false, true))
        assertEquals("正在解密文本\u2026", LoadFeedback.previewStateLabel(false, false))
        // 247：预览标题截断本体不变（尾截 28 字）
        assertEquals("photo.jpg", DialogText.dialogTitleText("photo.jpg"))
        assertEquals("a".repeat(27) + "\u2026", DialogText.dialogTitleText("a".repeat(40) + ".jpg"))
        // 253/337：保扩展名预览名本体不变（573 讲解名只转发其结果）
        assertEquals("\u2026" + "a".repeat(23) + ".jpg", DialogText.previewNameText("a".repeat(40) + ".jpg"))
        assertEquals("\u2026" + "a".repeat(23) + ".jpg", DialogText.confirmNameText337("a".repeat(40) + ".jpg"))
        assertEquals("photo.jpg", DialogText.previewNameText("photo.jpg"))
    }

    @Test fun regression359_paragraphIndex() {
        // 359：段落长度加权定位本体不变（573 不触小说复制面）
        assertEquals(0, ParagraphCopy.paragraphIndexAtFraction("aaa\n\nbbb", 0f, 100))
        assertEquals(1, ParagraphCopy.paragraphIndexAtFraction("aaa\n\nbbb", 1f, 100))
        assertEquals(-1, ParagraphCopy.paragraphIndexAtFraction("", 0.5f, 100))
    }
}
