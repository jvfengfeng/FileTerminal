package me.zhanghai.android.files.ui.reader

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import me.zhanghai.android.files.library.MangaItemPrefs
import me.zhanghai.android.files.library.MangaItemPrefsLogic
import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.reader.MangaBooks
import me.zhanghai.android.files.reader.MangaPaging
import me.zhanghai.android.files.reader.NaturalOrder
import me.zhanghai.android.files.reader.ReaderBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** 第498批：漫画阅读模式与页序联动一致性复查（Robolectric JVM + 纯逻辑）。
 *  全程生产入口 MediaLibrary init/addToLibrary/setMangaPrefs/mangaPrefsOf/setProgress/getProgress/migrateLocalKey、
 *  MangaPaging/ReaderBounds/ReaderPageLine/NaturalOrder 纯逻辑与真实文件搬运对账（MangaReaderActivity 的
 *  Pager 条漫列表与自动翻页依赖 Compose 运行时不可在 JVM 直驱，故以其同源纯逻辑判定入口与模式归位函数对账）。
 *  本批真 bug（以单测要求锁死）：
 *  1) 模式切换当前页可能跳页：切双页时当前页落进跨页中间页（如第3页进入跨页 [3,4] 中间）被 pager 回钳首页，
 *     状态页码与可见跨页不一致。修法：MangaPaging.pageAfterModeSwitch498 归位到 spread 首页，切单页/条漫逐页不变。
 *  2) 漫画恢复 Long 进度回绕：resumePageFromSaved 对 Long 大值 toInt 回绕到小页。修法：ReaderBounds.mangaRestorePageIndex
 *     先钳 Int 合法域再按总页钳制，与 pdfRestore/novel 恢复同口径。
 *  3) 保险箱漫画偏好锁定态明文落盘：setMangaPrefs 对锁定态 v: 条目无守卫，偏好以明文 key 写 library.json，
 *     暴露条目存在性。修法：与 setNote 同口径锁定态拒绝写入，解锁态放行走既有回写。
 *  其余面锁死为既有口径：双页跨页配对与奇数页尾页、右到左阅读方向页序、条漫滚动位置与页码换算、页数变化后进度钳制、
 *  归档内图片自然排序与嵌套目录、保险箱漫画锁定态标题不泄露（不改 ZIP 打开路径既有结论）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch498MangaModePageOrderConsistencyTest {

    private lateinit var context: Context
    private lateinit var workDir498: File

    @Before fun setUp498() {
        context = ApplicationProvider.getApplicationContext()
        context.filesDir?.deleteRecursively()
        workDir498 = File(context.filesDir, "batch498").apply { mkdirs() }
        MediaLibrary.init(context)
    }

    @After fun tearDown498() {
        workDir498.deleteRecursively()
    }

    @Test fun modeSwitchNormalizesCurrentPage498() {
        // 手工核算：切双页归位 spread 首页——total=20 coverAlone=false：页2(0基)->跨页[2,3]首页2；页3->同跨页首页2；
        assertEquals(2, MangaPaging.pageAfterModeSwitch498(3, 20, 1, false))
        assertEquals(2, MangaPaging.pageAfterModeSwitch498(2, 20, 1, false))
        // 末页奇数：total=5 双页末跨页仅[4]，页4 归位 4 不越界
        assertEquals(4, MangaPaging.pageAfterModeSwitch498(4, 5, 1, false))
        // 封面单独：coverAlone=true total=5：页面序列 [0],[1,2],[3,4]；页2->首页1；页4->首页3
        assertEquals(1, MangaPaging.pageAfterModeSwitch498(2, 5, 1, true))
        assertEquals(3, MangaPaging.pageAfterModeSwitch498(4, 5, 1, true))
        assertEquals(0, MangaPaging.pageAfterModeSwitch498(0, 5, 1, true))
        // 切单页/条漫逐页不变；越界先钳；总数未知回 0
        assertEquals(3, MangaPaging.pageAfterModeSwitch498(3, 20, 0, false))
        assertEquals(3, MangaPaging.pageAfterModeSwitch498(3, 20, 2, false))
        assertEquals(19, MangaPaging.pageAfterModeSwitch498(99, 20, 0, false))
        assertEquals(0, MangaPaging.pageAfterModeSwitch498(3, 0, 1, false))
    }

    @Test fun mangaRestoreClampsLong498() {
        // 手工核算：存量 20（恰总量）钳末页 19；中间页 7 逐值不变；负数钳 0；大值超 Int.MAX 不回绕钳末页
        assertEquals(19, ReaderBounds.mangaRestorePageIndex(20L, 20))
        assertEquals(7, ReaderBounds.mangaRestorePageIndex(7L, 20))
        assertEquals(0, ReaderBounds.mangaRestorePageIndex(-5L, 20))
        assertEquals(19, ReaderBounds.mangaRestorePageIndex(4294967297L, 20))
        assertEquals(19, ReaderBounds.mangaRestorePageIndex(Long.MAX_VALUE, 20))
        assertEquals(0, ReaderBounds.mangaRestorePageIndex(null, 20))
        assertEquals(0, ReaderBounds.mangaRestorePageIndex(5L, 0))
        // 与 resumePageFromSaved 在合法域内同口径（存量恰总量均回退末页）
        assertEquals(19, MangaPaging.resumePageFromSaved(20L, 20))
        assertEquals(7, MangaPaging.resumePageFromSaved(7L, 20))
    }

    @Test fun vaultMangaPrefsLockedGuard498() {
        // 本地漫画偏好放行并回读（生产入口）
        val localKey498 = "f:" + File(workDir498, "a498.cbz").absolutePath
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_MANGA, localKey498, "a498.cbz"))
        assertTrue(MediaLibrary.setMangaPrefs(localKey498, MangaItemPrefs(mode = 1, rtl = true, fitWidth = false, coverAlone = true)))
        val read498 = MediaLibrary.mangaPrefsOf(localKey498)
        assertEquals(1, read498?.mode)
        assertEquals(true, read498?.rtl)
        // 模式钳制：越界 mode 归一 0 单页档（MangaItemPrefsLogic.normalize 同口径）
        assertEquals(2, MangaItemPrefsLogic.normalizeMode(2))
        assertEquals(0, MangaItemPrefsLogic.normalizeMode(9))
        assertEquals(0, MangaItemPrefsLogic.normalizeMode(-3))
        // 保险箱条目锁定态拒绝写入偏好（Robolectric 无 Vault 主密钥即锁定态，mangaPrefsOf 回 null 不落明文键）
        val vaultKey498 = "v:n498"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_MANGA, vaultKey498, "secret498"))
        assertFalse(MediaLibrary.setMangaPrefs(vaultKey498, MangaItemPrefs(mode = 2, rtl = true, fitWidth = true, coverAlone = false)))
        assertTrue(MediaLibrary.mangaPrefsOf(vaultKey498) == null)
    }

    @Test fun spreadPairingAndRtlOrder498() {
        // 奇数页尾页：total=5 双页无封面单独为 [0,1][2,3][4] 三跨页，末跨页单页
        assertEquals(3, MangaPaging.spreadCount(5, 2, false))
        assertEquals(listOf(4), MangaPaging.pagesOfSpread(2, 2, 5, false))
        assertEquals(listOf(2, 3), MangaPaging.pagesOfSpread(1, 2, 5, false))
        // 封面单独：[0][1,2][3,4]
        assertEquals(listOf(0), MangaPaging.pagesOfSpread(0, 2, 5, true))
        assertEquals(listOf(1, 2), MangaPaging.pagesOfSpread(1, 2, 5, true))
        assertEquals(listOf(3, 4), MangaPaging.pagesOfSpread(2, 2, 5, true))
        // 单页退化逐页；步进整跨页末尾钳住不越界；双页末跨页落盘存总量（第321批口径）
        assertEquals(listOf(2), MangaPaging.pagesOfSpread(2, 1, 5, false))
        assertEquals(4, MangaPaging.stepPage367(2, 5, 2, false, 1))
        assertEquals(5L, MangaPaging.progressValueForSpreadSave(4, 5, 2, false))
        assertEquals(2L, MangaPaging.progressValueForSpreadSave(2, 5, 2, false))
        // RTL 页序：气泡 fraction 镜像，左右页渲染由 reverseLayout 与左右互换承接（第730行左互换逻辑纯口径）
        assertEquals(0.95f, ReaderPageLine.bubbleFraction414(0, 20, true), 0.0001f)
        assertEquals(0.05f, ReaderPageLine.bubbleFraction414(0, 20, false), 0.0001f)
    }
    @Test fun stripCurrentPageAndProgress498() {
        // 条漫当前页：中线命中可见项取中线项，未命中回首可见项（第417批口径）
        assertEquals(3, ReaderPageLine.stripCurrentPage417(2, listOf(2, 3, 4), 3, 20))
        assertEquals(2, ReaderPageLine.stripCurrentPage417(2, listOf(2, 3, 4), 9, 20))
        assertEquals(2, ReaderPageLine.stripCurrentPage417(2, emptyList<Int>(), 3, 20))
        // 页数变化后进度钳制：存量恰总量且总页减少时恢复末页；保存值末页存总量
        assertEquals(4, MangaPaging.resumePageFromSaved(10L, 5))
        assertEquals(10L, MangaPaging.progressValueForSave(9, 10))
        assertEquals(5L, MangaPaging.progressValueForSave(5, 10))
        // 单页/双页落盘与恢复往返（生产入口 MediaLibrary）：中页值逐页不变、末页存总量恢复末页
        val mangaKey498 = "f:" + File(workDir498, "b498.cbz").absolutePath
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_MANGA, mangaKey498, "b498.cbz"))
        MediaLibrary.setProgress(mangaKey498, MediaLibrary.TYPE_MANGA, "b498.cbz", 7L, null, 20L)
        assertEquals(7L, MediaLibrary.getProgress(mangaKey498)!!.value)
        assertEquals(7, MangaPaging.resumePageFromSaved(MediaLibrary.getProgress(mangaKey498)!!.value, 20))
    }

    @Test fun naturalOrderNested498() {
        // 手工核算：数值段大小（page2 在 page10 前）、目录段顺序（a/ 在 b/ 前）、前导零决胜（第2话 在 第02话 前）
        assertEquals(
            listOf("page1.png", "page2.png", "page02.png", "page10.png"),
            listOf("page10.png", "page02.png", "page2.png", "page1.png").sortedWith(NaturalOrder)
        )
        assertEquals(
            listOf("a/2.jpg", "a/10.jpg", "a/sub/1.jpg", "b/1.jpg"),
            listOf("b/1.jpg", "a/sub/1.jpg", "a/10.jpg", "a/2.jpg").sortedWith(NaturalOrder)
        )
        assertTrue(NaturalOrder.compare("第2话", "第02话") < 0)
        assertTrue(NaturalOrder.compare("page3.png", "page٣.png") < 0)
        // 真实文件搬运对账：同目录图片按自然序读首图即封面页口径
        val zipDir498 = File(workDir498, "zip498").apply { mkdirs() }
        val p10 = File(zipDir498, "page10.png"); p10.writeBytes(byteArrayOf(10))
        val p2 = File(zipDir498, "page2.png"); p2.writeBytes(byteArrayOf(2))
        val p1 = File(zipDir498, "page1.png"); p1.writeBytes(byteArrayOf(1))
        val sorted498 = zipDir498.listFiles()!!.filter { MangaBooks.isImageName(it.name) }.sortedWith(compareBy(NaturalOrder) { it.name })
        assertEquals(listOf("page1.png", "page2.png", "page10.png"), sorted498.map { it.name })
    }

    @Test fun renameMigrateMangaHygiene498() {
        // 改名迁移：漫画进度、偏好与标题派生同步新键（生产入口 migrateLocalKey）
        val oldAbs498 = File(workDir498, "old498.cbz").absolutePath
        val newAbs498 = File(workDir498, "new498.cbz").absolutePath
        val oldKey498 = "f:" + oldAbs498
        val newKey498 = "f:" + newAbs498
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_MANGA, oldKey498, "old498.cbz"))
        MediaLibrary.setProgress(oldKey498, MediaLibrary.TYPE_MANGA, "old498.cbz", 9L, null, 12L)
        assertTrue(MediaLibrary.setMangaPrefs(oldKey498, MangaItemPrefs(mode = 2, rtl = false, fitWidth = true, coverAlone = false)))
        assertTrue(MediaLibrary.migrateLocalKey(oldAbs498, newAbs498))
        assertEquals(9L, MediaLibrary.getProgress(newKey498)!!.value)
        assertTrue(MediaLibrary.getProgress(oldKey498) == null)
        val migratedPrefs498 = MediaLibrary.mangaPrefsOf(newKey498)
        assertEquals(2, migratedPrefs498?.mode)
        assertEquals(true, migratedPrefs498?.fitWidth)
        assertTrue(MediaLibrary.mangaPrefsOf(oldKey498) == null)
        // 保险箱漫画锁定态标题不泄露：锁定态存入的标题回读为占位（setProgress 密文口径）
        val vaultManga498 = "v:m498"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_MANGA, vaultManga498, "secret498"))
        MediaLibrary.setProgress(vaultManga498, MediaLibrary.TYPE_MANGA, "secret498", 3L, null, 10L)
        val vp498 = MediaLibrary.getProgress(vaultManga498)
        assertEquals(3L, vp498?.value)
        assertFalse(vp498?.title == "secret498")
        assertEquals("保险箱文件", vp498?.title)
    }
}
