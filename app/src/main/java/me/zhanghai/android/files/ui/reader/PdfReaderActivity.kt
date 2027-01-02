/*
 * 内置 PDF 阅读器：基于开源 AndroidPdfViewer（Apache-2.0，Pdfium 原生渲染，io.github.petretiandrea:android-pdf-viewer）。
 * 支持本地文件与保险箱节点（解密到内存字节后渲染，不落地明文），竖向连续滚动、双指缩放、双击放大、夜间模式与页码跳转。
 */

package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.ui.player.ContrastFix153
import me.zhanghai.android.files.library.ResponsiveLayout
import me.zhanghai.android.files.library.DisplayScaleRules
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import me.zhanghai.android.files.library.A11yLabels
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import me.zhanghai.android.files.library.ErrorMessageRules
import androidx.compose.material.icons.filled.Settings
import me.zhanghai.android.files.library.PdfBookmark
import me.zhanghai.android.files.library.PdfBookmarkExport
import me.zhanghai.android.files.library.PdfReadingStats
import me.zhanghai.android.files.library.PdfBookmarkNote
import me.zhanghai.android.files.library.PdfBookmarks
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding as layoutPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.text.font.FontWeight
import java.util.Locale
import me.zhanghai.android.files.library.ViewerForegroundTime
import me.zhanghai.android.files.reader.BookLoader
import me.zhanghai.android.files.reader.ReaderBounds
import me.zhanghai.android.files.core.content.ContentStores
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.barteksc.pdfviewer.PDFView
import io.github.petretiandrea.pdfium.PdfDocument
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import com.github.barteksc.pdfviewer.listener.OnErrorListener
import com.github.barteksc.pdfviewer.listener.OnLoadCompleteListener
import com.github.barteksc.pdfviewer.listener.OnPageChangeListener
import com.github.barteksc.pdfviewer.util.FitPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.zhanghai.android.files.app.AppActivity
import me.zhanghai.android.files.core.ui.AppTheme
import java.io.File

class PdfReaderActivity : AppActivity() {
    companion object {
        private const val EXTRA_KEY = "pdf_key"
        private const val EXTRA_NAME = "pdf_name"

        fun createVaultIntent(context: Context, nodeId: String, name: String): Intent =
            Intent(context, PdfReaderActivity::class.java)
                .putExtra(EXTRA_KEY, "v:$nodeId")
                .putExtra(EXTRA_NAME, name)

        fun createLocalIntent(context: Context, absolutePath: String, name: String): Intent =
            Intent(context, PdfReaderActivity::class.java)
                .putExtra(EXTRA_KEY, "f:$absolutePath")
                .putExtra(EXTRA_NAME, name)
    }

    private var isVault = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val key = intent.getStringExtra(EXTRA_KEY) ?: run { finish(); return }
        val name = intent.getStringExtra(EXTRA_NAME) ?: key.substringAfterLast('/')
        isVault = key.startsWith("v:")
        if (isVault) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        setContent {
            AppTheme {
                PdfReaderRoot(key = key, name = name, onExit = { finish() })
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (isVault) ContentStores.vault?.onVaultUiStarted()
    }

    override fun onStop() {
        super.onStop()
        if (isVault) ContentStores.vault?.onVaultUiStopped()
    }
}

@Composable
private fun PdfReaderRoot(key: String, name: String, onExit: () -> Unit) {
    val context = LocalContext.current
    val unlocked by ContentStores.vaultOrThrow.unlocked.collectAsStateWithLifecycle()
    // 第569批：本会话曾解锁标记（同 558 播放器与 501 标题口径）——冷启动未解锁不得误报自动上锁
    var everUnlocked569 by remember { mutableStateOf(false) }
    LaunchedEffect(unlocked) { if (unlocked) everUnlocked569 = true }
    if (key.startsWith("v:") && !unlocked) {
        // 第569批：锁定退出 Toast 取真实两参（曾解锁分档回自动/已上锁句），不再硬编码恒报自动上锁
        val lockedToast420 = me.zhanghai.android.files.vault.PasscodeInputRules.vaultLockedExitToast569(true, everUnlocked569)
        LaunchedEffect(Unit) { if (lockedToast420.isNotEmpty()) { android.widget.Toast.makeText(context, lockedToast420, android.widget.Toast.LENGTH_SHORT).show() }; onExit() }
        return
    }

    val prefs = remember {
        context.applicationContext.getSharedPreferences("pdf_prefs", Context.MODE_PRIVATE)
    }
    // PDF 设置：夜间键沿用既有 "night"，其余为本批新增可选键，下次打开自动恢复
    var nightMode by remember { mutableStateOf(prefs.getBoolean(PdfReaderPrefsLogic.KEY_NIGHT, false)) }
    var fitPolicyIndex by remember { mutableStateOf(PdfReaderPrefsLogic.restore(PdfReaderSettings(fitPolicy = prefs.getInt(PdfReaderPrefsLogic.KEY_FIT_POLICY, 0))).fitPolicy) }
    var fitEachPage by remember { mutableStateOf(prefs.getBoolean(PdfReaderPrefsLogic.KEY_FIT_EACH_PAGE, true)) }
    var scrollDirection by remember { mutableStateOf(PdfScrollDirection.restore(prefs.contains(PdfReaderPrefsLogic.KEY_SWIPE_HORIZONTAL), prefs.getBoolean(PdfReaderPrefsLogic.KEY_SWIPE_HORIZONTAL, false))) }
    // swipeHorizontal 派生只读量：配置器与 LaunchedEffect 仍用布尔口径，方向切换统一写 scrollDirection
    val swipeHorizontal: Boolean = PdfScrollDirection.toStored(scrollDirection)
    var pageSnap by remember { mutableStateOf(prefs.getBoolean(PdfReaderPrefsLogic.KEY_PAGE_SNAP, false)) }
    var pageSpacing by remember { mutableStateOf(PdfReaderPrefsLogic.restore(PdfReaderSettings(spacing = prefs.getInt(PdfReaderPrefsLogic.KEY_SPACING, 8))).spacing) }
    var showPdfSettings by remember { mutableStateOf(false) }
    var restMinutes by remember(key) { mutableStateOf(ReaderRestReminder.restoreMinutes(prefs.getInt(ReaderRestReminder.PREF_KEY, ReaderRestReminder.DEFAULT_MINUTES))) }
    var brightnessIndex by remember(key) { mutableStateOf(PdfBrightness.restoreIndex(prefs.getInt(PdfBrightness.PREF_KEY, PdfBrightness.DEFAULT_INDEX))) }
    var readingTimeIndex by remember(key) { mutableStateOf(PdfReadingTime.restoreIndex(prefs.getInt(PdfReadingTime.PREF_KEY, PdfReadingTime.DEFAULT_INDEX))) }
    var pageMarginIndex by remember(key) { mutableStateOf(PdfPageMargin.restoreIndex(prefs.getInt(PdfPageMargin.PREF_KEY_CHIP, PdfPageMargin.DEFAULT_INDEX))) }
    var pageLabelSizeIndex by remember(key) { mutableStateOf(PdfPageLabelSize.restoreIndex(prefs.getInt(PdfPageLabelSize.PREF_KEY, PdfPageLabelSize.DEFAULT_INDEX))) }
    var barVisible by remember(key) { mutableStateOf(PdfBarVisible.restore(prefs.contains(PdfBarVisible.PREF_KEY), prefs.getBoolean(PdfBarVisible.PREF_KEY, PdfBarVisible.DEFAULT_ENABLED))) }
    var topBarFontSizeIndex by remember(key) { mutableStateOf(PdfTopBarFontSize.restoreIndex(prefs.getInt(PdfTopBarFontSize.PREF_KEY, PdfTopBarFontSize.DEFAULT_INDEX))) }
    var outlineFontSizeIndex by remember(key) { mutableStateOf(PdfOutlineFontSize.restoreIndex(prefs.getInt(PdfOutlineFontSize.PREF_KEY, PdfOutlineFontSize.DEFAULT_INDEX))) }
    var bookmarkFontSizeIndex by remember(key) { mutableStateOf(PdfBookmarkFontSize.restoreIndex(prefs.getInt(PdfBookmarkFontSize.PREF_KEY, PdfBookmarkFontSize.DEFAULT_INDEX))) }
    var settingRowHeightIndex by remember(key) { mutableStateOf(PdfSettingRowHeight.restoreIndex(prefs.getInt(PdfSettingRowHeight.PREF_KEY, PdfSettingRowHeight.DEFAULT_INDEX))) }
    // 第187批：设置行有效行高随系统字体缩放放大
    val pdfFontScale = LocalDensity.current.fontScale
    val pdfSettingRowHeightDp = DisplayScaleRules.effectiveRowHeightDp(PdfSettingRowHeight.dpOf(settingRowHeightIndex), pdfFontScale)
    var bookmarkRowHeightIndex by remember(key) { mutableStateOf(PdfBookmarkRowHeight.restoreIndex(prefs.getInt(PdfBookmarkRowHeight.PREF_KEY, PdfBookmarkRowHeight.DEFAULT_INDEX))) }
    val pdfActivity = context as? Activity
    LaunchedEffect(brightnessIndex) {
        pdfActivity?.window?.let { w -> val a = w.attributes; a.screenBrightness = PdfBrightness.valueOf(brightnessIndex); w.attributes = a }
    }
    DisposableEffect(Unit) {
        onDispose { pdfActivity?.window?.let { w -> val a = w.attributes; a.screenBrightness = PdfBrightness.exitValue(); w.attributes = a } }
    }

    fun persistPdfSettings() {
        prefs.edit()
            .putBoolean(PdfReaderPrefsLogic.KEY_NIGHT, nightMode)
            .putInt(PdfReaderPrefsLogic.KEY_FIT_POLICY, fitPolicyIndex)
            .putBoolean(PdfReaderPrefsLogic.KEY_FIT_EACH_PAGE, fitEachPage)
            .putBoolean(PdfReaderPrefsLogic.KEY_SWIPE_HORIZONTAL, PdfScrollDirection.toStored(scrollDirection))
            .putBoolean(PdfReaderPrefsLogic.KEY_PAGE_SNAP, pageSnap)
            .putInt(PdfReaderPrefsLogic.KEY_SPACING, pageSpacing)
            .putInt(ReaderRestReminder.PREF_KEY, restMinutes)
            .putInt(PdfBrightness.PREF_KEY, brightnessIndex)
            .putInt(PdfReadingTime.PREF_KEY, readingTimeIndex)
            .putInt(PdfPageMargin.PREF_KEY_CHIP, pageMarginIndex)
            .putInt(PdfPageLabelSize.PREF_KEY, pageLabelSizeIndex)
            .putBoolean(PdfBarVisible.PREF_KEY, barVisible)
            .putInt(PdfTopBarFontSize.PREF_KEY, topBarFontSizeIndex)
            .putInt(PdfOutlineFontSize.PREF_KEY, outlineFontSizeIndex)
            .putInt(PdfBookmarkFontSize.PREF_KEY, bookmarkFontSizeIndex)
            .putInt(PdfSettingRowHeight.PREF_KEY, settingRowHeightIndex)
            .putInt(PdfBookmarkRowHeight.PREF_KEY, bookmarkRowHeightIndex)
            .apply()
    }
    var pdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var localPath by remember { mutableStateOf<String?>(null) }
    var dataReady by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf(false) }
    ViewerForegroundTime(key)
    // 连续阅读休息提醒（三阅读器共用档位，存 pdf_prefs 新键）；满设定时长温和弹窗（声明见 persistPdfSettings 前）
    ReadingRestGuard(sessionKey = key, limitMinutes = restMinutes) { onExit() }
    var pageCount by remember { mutableStateOf(0) }
    // 第500批：恢复总页走 Long 重载先钳 Int 域避免污染大值回绕；实测总页加载后在 onLoad 内按新总页复核并回写。
    val savedTotal500 = MediaLibrary.getProgress(key)?.total
    var currentPage by remember { mutableStateOf(
        ReaderBounds.pdfRestorePageIndex(MediaLibrary.getProgress(key)?.value, savedTotal500 ?: 0L)
    ) }
    var lastSavedPage by remember { mutableStateOf(currentPage) }
    // 第358批：页码滑杆拖动标志（气泡只在拖动态跟随拇指，松手即隐）
    var pdfPageDragging358 by remember { mutableStateOf(false) }
    var lastPdfSaveAtMs by remember { mutableStateOf(0L) }
    // 实测阅读统计（第 77 批）：spentMs 由 MediaLibrary.viewerForegroundTime 经既有 ViewerForegroundTime 累计，只读不新计时
    var measuredStatsSeq by remember { mutableStateOf(0) }

    var pdfView by remember { mutableStateOf<PDFView?>(null) }
    var showPdfBookmarks by remember { mutableStateOf(false) }
    var showPdfOutline by remember { mutableStateOf(false) }
    var showPdfThumbs by remember { mutableStateOf(false) }
    var thumbBatch by remember { mutableStateOf(0) }
    val thumbCache = remember { PdfThumbnails.LruSim(PdfThumbnails.MAX_CACHED_PAGES) }
    var thumbSeq by remember { mutableStateOf(0) }
    val thumbBitmaps = remember { mutableStateMapOf<Int, Bitmap>() }
    // 第279批：缩略图渲染失败页会话内记账——失败页显降级占位不再无限转圈，重开窗口再试
    var thumbFailedPages by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var showPageJump by remember { mutableStateOf(false) }
    var pdfTopMoreMenu by remember { mutableStateOf(false) }
    var bookmarkSeq by remember { mutableStateOf(0) }
    var editingPdfBookmark by remember { mutableStateOf<PdfBookmark?>(null) }
    val scope = rememberCoroutineScope()
    // PDF 书签导出：文本由 PdfBookmarkExport 生成（保险箱 PDF 只页码、不含文件名），经系统选择器写到用户自选 .txt
    val pdfBookmarkExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val pendingBookmarks548 = MediaLibrary.pdfBookmarksOf(key)
        val pending = PdfBookmarkExport.format(key, name, pendingBookmarks548)
        scope.launch(Dispatchers.IO) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { it.write(pending.toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("无法打开输出")
                withContext(Dispatchers.Main) { android.widget.Toast.makeText(context, PdfBookmarkExport.successMessage548(pendingBookmarks548.size), android.widget.Toast.LENGTH_SHORT).show() }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { android.widget.Toast.makeText(context, ErrorMessageRules.describeFailure("导出书签", null, e), android.widget.Toast.LENGTH_SHORT).show() }
            }
        }
    }
    var pdfOutline by remember { mutableStateOf<List<OutlineEntry>>(emptyList()) }

    // 读取文件内容（保险箱文件在内存中解密，不落地明文）
    LaunchedEffect(key) {
        try {
            if (key.startsWith("v:")) {
                val nodeId = key.substring(2)
                pdfBytes = withContext(Dispatchers.IO) {
                    val reader = ContentStores.vaultOrThrow.openReader(nodeId)
                        ?: throw IllegalStateException("无法解密该文件")
                    reader.use { BookLoader.readAll(it.inputStream()) }
                }
            } else {
                val file = File(key.removePrefix("f:"))
                if (!file.exists()) throw IllegalStateException("文件不存在")
                localPath = file.absolutePath
            }
            dataReady = true
        } catch (e: OutOfMemoryError) {
            // 第322批：内存解密堆不足是 Error 非 Exception，归一为超限错误态而非逃逸崩溃
            errorText = ReaderBounds.pdfOpenErrorLine(e)
        } catch (e: Exception) {
            errorText = ReaderBounds.pdfOpenErrorLine(e)
        }
    }

    // 交给 PDFView 渲染（任一显示设置变化时用当前页重新加载）
    LaunchedEffect(pdfView, dataReady, nightMode, fitPolicyIndex, fitEachPage, swipeHorizontal, pageSnap, pageSpacing) {
        val view = pdfView ?: return@LaunchedEffect
        if (!dataReady) return@LaunchedEffect
        val bytes = pdfBytes
        val path = localPath
        try {
            val configurator = (if (bytes != null) view.fromBytes(bytes) else view.fromFile(File(path!!)))
                .enableSwipe(true)
                .swipeHorizontal(swipeHorizontal)
                .enableDoubletap(true)
                .enableAntialiasing(true)
                .pageFitPolicy(when (fitPolicyIndex) { 1 -> FitPolicy.HEIGHT; 2 -> FitPolicy.BOTH; else -> FitPolicy.WIDTH })
                .fitEachPage(fitEachPage)
                .pageSnap(pageSnap)
                .autoSpacing(pageSnap)
                .spacing(pageSpacing)
                .nightMode(nightMode)
                .defaultPage(currentPage)
                .onLoad(object : OnLoadCompleteListener {
                    override fun loadComplete(nbPages: Int) {
                        pageCount = nbPages
                        if (ReaderBounds.pdfZeroPages(nbPages)) {
                            errorText = "无法打开 PDF：文件没有可读页面（可能已损坏、加密或为空）"
                            loaded = true
                            return
                        }
                        // 第500批：按实测总页复核恢复页并跟随页数变化——已存页或已存总量与实测不一致时钳到新范围并立即落盘新总量，
                        // 否则百分比与下次打开仍读旧总量旧页码；回调期间不重复触发保存节流。
                        val restored500 = ReaderBounds.pdfRestorePageIndex500(MediaLibrary.getProgress(key)?.value, MediaLibrary.getProgress(key)?.total, nbPages)
                        val totalChanged500 = ReaderBounds.pdfTotalChanged500(MediaLibrary.getProgress(key)?.total, nbPages)
                        if (currentPage !in 0 until nbPages || currentPage != restored500 || totalChanged500) {
                            currentPage = restored500
                            MediaLibrary.setProgress(key, MediaLibrary.TYPE_PDF, name, ReaderBounds.pdfProgressValueForSave(restored500, nbPages), null, nbPages.toLong())
                            lastSavedPage = restored500
                            lastPdfSaveAtMs = System.currentTimeMillis()
                        }
                        loaded = true
                        fun toNode(b: PdfDocument.Bookmark): OutlineNode =
                            OutlineNode(b.title, b.pageIdx.toInt(), if (b.hasChildren()) b.children.map { toNode(it) } else emptyList())
                        pdfOutline = try {
                            val tree = view.pdfFile?.bookmarks ?: emptyList()
                            PdfOutline.flatten(tree.map { toNode(it) }, nbPages)
                        } catch (e: Exception) {
                            emptyList()
                        }
                    }
                })
                .onPageChange(object : OnPageChangeListener {
                    override fun onPageChanged(page: Int, pageCount: Int) {
                        currentPage = page
                        // 第 115 批节流：底层库每次 fling/滑条跳页都会逐页回调，逐回调 setProgress 会高频 bump+合并写盘，快速翻页时多数回调被丢弃且白耗序列化；改 700ms 节流（末页必存），迟滞纯逻辑在 ReaderBounds.pdfPageDueForSave，退出/切后台由 ON_STOP 补存兜底
                        val nowMs = System.currentTimeMillis()
                        if (ReaderBounds.pdfPageDueForSave(lastSavedPage, page, lastPdfSaveAtMs, nowMs, pageCount)) {
                            val total = pageCount.toLong()
                            MediaLibrary.setProgress(key, MediaLibrary.TYPE_PDF, name, ReaderBounds.pdfProgressValueForSave(page, pageCount), null, total)
                            lastSavedPage = page
                            lastPdfSaveAtMs = nowMs
                        }
                    }
                })
                .onError(object : OnErrorListener {
                    override fun onError(t: Throwable?) {
                        errorText = ReaderBounds.pdfOpenErrorLine(t)
                    }
                })
            configurator.load()
        } catch (e: Exception) {
            errorText = ReaderBounds.pdfOpenErrorLine(e)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // 退出时补保存一次当前页（与最后一页回调去重，写盘由媒体库后台合并）
            if (pageCount > 0 && currentPage != lastSavedPage) {
                MediaLibrary.setProgress(key, MediaLibrary.TYPE_PDF, name, ReaderBounds.pdfProgressValueForSave(currentPage, pageCount), null, pageCount.toLong())
            }
            pdfView?.recycle()
            // 第206批：退出前释放缩略图位图与保险箱解密字节的引用——位图不 recycle 会在内存图上残留到 GC，
            // 解密字节数组不主动清零会继续被 pdfBytes 持有到组合销毁；清零后渲染回调读到全 0 字节必然失败收尾，
            // 不再向已退出的界面回填。本地 PDF 无此字节面，不受影响。
            thumbBitmaps.values.forEach { it.recycle() }
            thumbBitmaps.clear()
            pdfBytes?.fill(0)
            // 不在此处给 pdfBytes 置 null：onDispose 执行时组合正在销毁，写入状态无意义；本地 PDF 本就恒为 null 不受影响
            // 上锁即退出口径在上方 unlocked 守卫，上锁后组合销毁触发本 onDispose 的统一清理
        }
    }

    // 第 115 批：切后台/按 Home 时立即补存当前页（此前仅靠 700ms 节流窗口兜底，窗口内翻页后立刻被杀进程会丢最后几页；进程被杀前 onStop 必达）
    val pdfLifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(pdfLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP && pageCount > 0 && currentPage != lastSavedPage) {
                val nowMs = System.currentTimeMillis()
                MediaLibrary.setProgress(key, MediaLibrary.TYPE_PDF, name, ReaderBounds.pdfProgressValueForSave(currentPage, pageCount), null, pageCount.toLong())
                lastSavedPage = currentPage
                lastPdfSaveAtMs = nowMs
            }
        }
        pdfLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { pdfLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 节流窗口尾随保存：快速滚动停下未满 700ms 的页在窗口到期后补存（与漫画 700ms 迟滞同口径），避免停留阅读却停留在旧页
    LaunchedEffect(currentPage) {
        if (pageCount <= 0 || currentPage == lastSavedPage) return@LaunchedEffect
        delay(700)
        if (pageCount > 0 && currentPage != lastSavedPage) {
            val nowMs = System.currentTimeMillis()
            MediaLibrary.setProgress(key, MediaLibrary.TYPE_PDF, name, ReaderBounds.pdfProgressValueForSave(currentPage, pageCount), null, pageCount.toLong())
            lastSavedPage = currentPage
            lastPdfSaveAtMs = nowMs
        }
    }

    fun renderPdfThumb(page: Int): Bitmap? {
        // 第126批：保险箱 PDF 缩略图此前把全部解密字节写入 cacheDir 临时明文文件再喂 PdfRenderer，
        // 与正文 fromBytes 内存口径不一致（进程被杀/清理间隙即明文落盘，违反保险箱不落明文）。改走底层库
        // PdfiumCore.newDocument(byte[]) + renderPageBitmap 纯内存渲染（签名已核 AAR 4.0.0 javap），不再写临时文件。
        return try {
            if (key.startsWith("v:")) {
                val bytes = pdfBytes ?: return null
                val core = io.github.petretiandrea.pdfium.PdfiumCore(context)
                val doc = core.newDocument(bytes)
                try {
                    if (page < 0 || page >= core.getPageCount(doc)) null else {
                        val size = core.getPageSize(doc, page)
                        val (tw, th) = PdfThumbnails.thumbSize(size.width, size.height)
                        val bmp = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(AndroidColor.WHITE)
                        core.renderPageBitmap(doc, bmp, page, 0, 0, tw, th)
                        bmp
                    }
                } finally {
                    core.closeDocument(doc)
                }
            } else {
                val srcFile = File(localPath ?: key.removePrefix("f:"))
                ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (page < 0 || page >= renderer.pageCount) null else renderer.openPage(page).use { pg ->
                            val (tw, th) = PdfThumbnails.thumbSize(pg.width, pg.height)
                            val bmp = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(AndroidColor.WHITE)
                            pg.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            }
        } catch (e: Exception) {
            null
        }
    }
    fun ensureThumb(page: Int) {
        if (thumbCache.contains(page)) { thumbCache.get(page); return }
        if (ReaderBounds.pdfThumbShouldShowFailure(false, thumbFailedPages, page)) return
        scope.launch(Dispatchers.IO) {
            val bmp = renderPdfThumb(page)
            if (bmp == null) {
                withContext(Dispatchers.Main) {
                    thumbFailedPages = ReaderBounds.pdfThumbFailedWith(thumbFailedPages, page)
                    thumbSeq++
                }
                return@launch
            }
            withContext(Dispatchers.Main) {
                val evicted = thumbCache.put(page)
                evicted.forEach { thumbBitmaps.remove(it)?.recycle() }
                thumbBitmaps[page] = bmp
                thumbSeq++
            }
        }
    }

    BackHandler {
        when {
            showPdfSettings -> showPdfSettings = false
            showPageJump -> showPageJump = false
            showPdfOutline -> showPdfOutline = false
            showPdfThumbs -> showPdfThumbs = false
            showPdfBookmarks -> showPdfBookmarks = false
            else -> onExit()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (errorText != null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 第332批：根级错误整屏长文案两行省略加宽上限，长原因不撑出屏外挤压返回钮（错误对象与返回语义不变）
                Text(errorText!!, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 560.dp))
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onExit) { Text("返回") }
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    PDFView(ctx, null).also { view ->
                        view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        pdfView = view
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    // 第571批：阅读区补不可选说明语义（长按无选区面在阅读区即时可达），仅语义不拦手势，库本体缩放/滑动不变
                    .semantics { contentDescription = PdfPageJump.pdfPageAreaContentDescription571(key.startsWith("v:")) }
                    .padding(start = PdfPageMargin.dpOf(pageMarginIndex).dp, end = PdfPageMargin.dpOf(pageMarginIndex).dp, top = 56.dp, bottom = 84.dp)
            )

            if (!loaded) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White
                )
            }

            // 顶栏
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onExit) {
                    val isRtl354 = LocalLayoutDirection.current == LayoutDirection.Rtl
                    Icon(Icons.Filled.ArrowBack, contentDescription = "返回", tint = Color.White, modifier = Modifier.graphicsLayer { scaleX = DisplayScaleRules.mirrorScaleX354(isRtl354) })
                }
                Text(
                    text = name,
                    color = Color.White,
                    fontSize = PdfTopBarFontSize.spOf(topBarFontSizeIndex).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (pageCount > 0 && PdfBarVisible.shouldShow(barVisible)) {
                    Text(
                        ReaderPageLine.lastPageLine(currentPage, pageCount, ReaderPageLine.merged(currentPage, pageCount, RemainingPages.remainingLine(currentPage, pageCount), PdfReadingTime.remainingLine(currentPage, pageCount, PdfReadingTime.secondsPerPageOf(readingTimeIndex)))),
                        color = Color.White,
                        fontSize = PdfPageLabelSize.spOf(pageLabelSizeIndex).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp).weight(1f, fill = false).semantics { stateDescription = PdfPageJump.pageLineStateDesc388(PdfPageJump.canOpenJump379(pageCount, barVisible)) }.clickable { if (PdfPageJump.canOpenJump379(pageCount, barVisible)) showPageJump = true }
                    )
                }
                val measuredLine = PdfReadingStats.topSummaryLine(PdfReadingStats.statsOf(MediaLibrary.spentMsOf(key), currentPage, pageCount), pageCount > 0 && PdfBarVisible.shouldShow(barVisible))
                // 第332批：窄屏且页码行在显时统计行让位标题列；页码栏关时统计行是顶栏唯一信息不让位，宽屏原样口径不变
                val showMeasured332 = PdfPageJump.shouldShowMeasuredTopLine332(LocalConfiguration.current.screenWidthDp, 96) || !(pageCount > 0 && PdfBarVisible.shouldShow(barVisible))
                if (measuredLine.isNotEmpty() && showMeasured332) {
                    Text(measuredLine, color = Color.White, fontSize = PdfPageLabelSize.spOf(pageLabelSizeIndex).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 8.dp).weight(1f, fill = false))
                }
                val currentPageBookmarked462 = remember(bookmarkSeq, currentPage, pageCount) { PdfBookmarks.isCurrentPageBookmarked462(MediaLibrary.pdfBookmarksOf(key), currentPage, pageCount) }
                IconButton(onClick = {
                    if (pageCount > 0) {
                        MediaLibrary.addPdfBookmark(key, PdfBookmark(currentPage, pageCount, System.currentTimeMillis()))
                        bookmarkSeq++
                    }
                }, enabled = !currentPageBookmarked462, modifier = Modifier.semantics { selected = currentPageBookmarked462 }) {
                    Icon(if (currentPageBookmarked462) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, contentDescription = if (currentPageBookmarked462) "本页已收藏" else "添加书签", tint = Color.White)
                }
                IconButton(onClick = { showPdfBookmarks = true }) {
                    Icon(Icons.Filled.Bookmark, contentDescription = "书签列表", tint = Color.White)
                }
                Box {
                    IconButton(onClick = { pdfTopMoreMenu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "更多", tint = Color.White) }
                    DropdownMenu(expanded = pdfTopMoreMenu, onDismissRequest = { pdfTopMoreMenu = false }) {
                        DropdownMenuItem(text = { Text("大纲目录") }, leadingIcon = { Icon(Icons.Filled.List, contentDescription = null) }, onClick = { pdfTopMoreMenu = false; showPdfOutline = true })
                        DropdownMenuItem(text = { Text("页面缩略图") }, leadingIcon = { Icon(Icons.Filled.GridView, contentDescription = null) }, onClick = { pdfTopMoreMenu = false; thumbBatch = PdfThumbnails.batchOf(currentPage, pageCount); showPdfThumbs = true })
                    }
                }
                IconButton(onClick = { showPdfSettings = true }) {
                    Icon(Icons.Filled.Settings, contentDescription = "PDF 显示设置", tint = Color.White)
                }
                TextButton(onClick = {
                    nightMode = !nightMode
                    persistPdfSettings()
                }, modifier = Modifier.semantics { stateDescription = PdfFitNight415.nightStateDesc415(nightMode) }) {
                    Text(
                        // 第237批：夜间按钮文案与第236批漫画模式标签同口径——显示当前状态而非点击后动作，避免误读当前模式
                        // 第415批：文案与状态描述改走 PdfFitNight415 同源判定，色口径不变（开蓝关白）
                        PdfFitNight415.nightLabel415(nightMode),
                        color = if (nightMode) Color(ContrastFix153.PLAYER_SELECTED_BLUE) else Color.White
                    )
                }
            }

            if (showPdfSettings) {
                AlertDialog(onDismissRequest = { showPdfSettings = false }, title = { Text("PDF 显示设置") }, text = {
                    // 第155批：设置行多且矮屏横屏时原 Column 不可滚动会截断底部行，按小说设置面板同口径限高加纵滚
                    Column(modifier = Modifier.heightIn(max = ResponsiveLayout.dialogMaxHeightDp(520, LocalConfiguration.current.screenHeightDp, 56).dp).verticalScroll(rememberScrollState())) {
                        Text("页面适应", style = MaterialTheme.typography.labelLarge)
                        Row {
                            listOf(0, 1, 2).forEach { idx ->
                                val fitSel415 = fitPolicyIndex == idx
                                TextButton(onClick = { fitPolicyIndex = idx; persistPdfSettings() }, modifier = Modifier.semantics { selected = fitSel415 }) {
                                    Text(PdfFitNight415.fitOptionText415(idx, fitSel415), color = if (fitSel415) MaterialTheme.colorScheme.primary else Color.White)
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp)) {
                            Text("每页单独适应", modifier = Modifier.weight(1f))
                            TextButton(onClick = { fitEachPage = !fitEachPage; persistPdfSettings() }, modifier = Modifier.semantics { stateDescription = PdfPageJump.settingsOnOffStateDesc448(fitEachPage) }) { Text(if (fitEachPage) "开" else "关") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp).horizontalScroll(rememberScrollState())) {
                            Text("滚动方向", modifier = Modifier.weight(1f))
                            TextButton(onClick = { scrollDirection = PdfScrollDirection.Direction.VERTICAL; persistPdfSettings() }, modifier = Modifier.semantics { selected = scrollDirection == PdfScrollDirection.Direction.VERTICAL; stateDescription = PdfPageJump.pdfOptionStateDesc521(scrollDirection == PdfScrollDirection.Direction.VERTICAL) }) { Text(if (scrollDirection == PdfScrollDirection.Direction.VERTICAL) "● " + PdfScrollDirection.label(PdfScrollDirection.Direction.VERTICAL) else PdfScrollDirection.label(PdfScrollDirection.Direction.VERTICAL), color = if (scrollDirection == PdfScrollDirection.Direction.VERTICAL) MaterialTheme.colorScheme.primary else Color.White) }
                            TextButton(onClick = { scrollDirection = PdfScrollDirection.Direction.HORIZONTAL; persistPdfSettings() }, modifier = Modifier.semantics { selected = scrollDirection == PdfScrollDirection.Direction.HORIZONTAL; stateDescription = PdfPageJump.pdfOptionStateDesc521(scrollDirection == PdfScrollDirection.Direction.HORIZONTAL) }) { Text(if (scrollDirection == PdfScrollDirection.Direction.HORIZONTAL) "● " + PdfScrollDirection.label(PdfScrollDirection.Direction.HORIZONTAL) else PdfScrollDirection.label(PdfScrollDirection.Direction.HORIZONTAL), color = if (scrollDirection == PdfScrollDirection.Direction.HORIZONTAL) MaterialTheme.colorScheme.primary else Color.White) }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp)) {
                            Text("分页吸附", modifier = Modifier.weight(1f))
                            TextButton(onClick = { pageSnap = !pageSnap; persistPdfSettings() }, modifier = Modifier.semantics { stateDescription = PdfPageJump.settingsOnOffStateDesc448(pageSnap) }) { Text(if (pageSnap) "开" else "关") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp)) {
                            Text("页间距", modifier = Modifier.weight(1f))
                            TextButton(enabled = !PdfPageJump.pdfSpacingIsMin521(pageSpacing), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("页间距", -1, pageSpacing.toString(), PdfPageJump.pdfSpacingIsMin521(pageSpacing), PdfPageJump.pdfSpacingIsMax521(pageSpacing)) }, onClick = { pageSpacing = PdfReaderPrefsLogic.normalize(PdfReaderSettings(spacing = pageSpacing - 2)).spacing; persistPdfSettings() }) { Text("－") }
                            Text("$pageSpacing")
                            TextButton(enabled = !PdfPageJump.pdfSpacingIsMax521(pageSpacing), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("页间距", 1, pageSpacing.toString(), PdfPageJump.pdfSpacingIsMin521(pageSpacing), PdfPageJump.pdfSpacingIsMax521(pageSpacing)) }, onClick = { pageSpacing = PdfReaderPrefsLogic.normalize(PdfReaderSettings(spacing = pageSpacing + 2)).spacing; persistPdfSettings() }) { Text("＋") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp)) {
                            Text("页边距", modifier = Modifier.weight(1f))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(pageMarginIndex, PdfPageMargin.LEVELS_DP.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("页边距", -1, PdfPageMargin.label(pageMarginIndex), ReaderPageLine.mangaStepIsMin519(pageMarginIndex, PdfPageMargin.LEVELS_DP.size), ReaderPageLine.mangaStepIsMax519(pageMarginIndex, PdfPageMargin.LEVELS_DP.size)) }, onClick = { pageMarginIndex = PdfPageMargin.step(pageMarginIndex, -1); persistPdfSettings() }) { Text("－") }
                            Text(PdfPageMargin.label(pageMarginIndex))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(pageMarginIndex, PdfPageMargin.LEVELS_DP.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("页边距", 1, PdfPageMargin.label(pageMarginIndex), ReaderPageLine.mangaStepIsMin519(pageMarginIndex, PdfPageMargin.LEVELS_DP.size), ReaderPageLine.mangaStepIsMax519(pageMarginIndex, PdfPageMargin.LEVELS_DP.size)) }, onClick = { pageMarginIndex = PdfPageMargin.step(pageMarginIndex, 1); persistPdfSettings() }) { Text("＋") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp)) {
                            Text("顶栏字号", modifier = Modifier.weight(1f))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(topBarFontSizeIndex, PdfTopBarFontSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("顶栏字号", -1, PdfTopBarFontSize.label(topBarFontSizeIndex), ReaderPageLine.mangaStepIsMin519(topBarFontSizeIndex, PdfTopBarFontSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(topBarFontSizeIndex, PdfTopBarFontSize.LABELS.size)) }, onClick = { topBarFontSizeIndex = PdfTopBarFontSize.step(topBarFontSizeIndex, -1); persistPdfSettings() }) { Text("－") }
                            Text(PdfTopBarFontSize.label(topBarFontSizeIndex))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(topBarFontSizeIndex, PdfTopBarFontSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("顶栏字号", 1, PdfTopBarFontSize.label(topBarFontSizeIndex), ReaderPageLine.mangaStepIsMin519(topBarFontSizeIndex, PdfTopBarFontSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(topBarFontSizeIndex, PdfTopBarFontSize.LABELS.size)) }, onClick = { topBarFontSizeIndex = PdfTopBarFontSize.step(topBarFontSizeIndex, 1); persistPdfSettings() }) { Text("＋") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp)) {
                            Text("大纲字号", modifier = Modifier.weight(1f))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(outlineFontSizeIndex, PdfOutlineFontSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("大纲字号", -1, PdfOutlineFontSize.label(outlineFontSizeIndex), ReaderPageLine.mangaStepIsMin519(outlineFontSizeIndex, PdfOutlineFontSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(outlineFontSizeIndex, PdfOutlineFontSize.LABELS.size)) }, onClick = { outlineFontSizeIndex = PdfOutlineFontSize.step(outlineFontSizeIndex, -1); persistPdfSettings() }) { Text("－") }
                            Text(PdfOutlineFontSize.label(outlineFontSizeIndex))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(outlineFontSizeIndex, PdfOutlineFontSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("大纲字号", 1, PdfOutlineFontSize.label(outlineFontSizeIndex), ReaderPageLine.mangaStepIsMin519(outlineFontSizeIndex, PdfOutlineFontSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(outlineFontSizeIndex, PdfOutlineFontSize.LABELS.size)) }, onClick = { outlineFontSizeIndex = PdfOutlineFontSize.step(outlineFontSizeIndex, 1); persistPdfSettings() }) { Text("＋") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp)) {
                            Text("书签字号", modifier = Modifier.weight(1f))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(bookmarkFontSizeIndex, PdfBookmarkFontSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("书签字号", -1, PdfBookmarkFontSize.label(bookmarkFontSizeIndex), ReaderPageLine.mangaStepIsMin519(bookmarkFontSizeIndex, PdfBookmarkFontSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(bookmarkFontSizeIndex, PdfBookmarkFontSize.LABELS.size)) }, onClick = { bookmarkFontSizeIndex = PdfBookmarkFontSize.step(bookmarkFontSizeIndex, -1); persistPdfSettings() }) { Text("－") }
                            Text(PdfBookmarkFontSize.label(bookmarkFontSizeIndex))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(bookmarkFontSizeIndex, PdfBookmarkFontSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("书签字号", 1, PdfBookmarkFontSize.label(bookmarkFontSizeIndex), ReaderPageLine.mangaStepIsMin519(bookmarkFontSizeIndex, PdfBookmarkFontSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(bookmarkFontSizeIndex, PdfBookmarkFontSize.LABELS.size)) }, onClick = { bookmarkFontSizeIndex = PdfBookmarkFontSize.step(bookmarkFontSizeIndex, 1); persistPdfSettings() }) { Text("＋") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp)) {
                            Text("书签行高", modifier = Modifier.weight(1f))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(bookmarkRowHeightIndex, PdfBookmarkRowHeight.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("书签行高", -1, PdfBookmarkRowHeight.label(bookmarkRowHeightIndex), ReaderPageLine.mangaStepIsMin519(bookmarkRowHeightIndex, PdfBookmarkRowHeight.LABELS.size), ReaderPageLine.mangaStepIsMax519(bookmarkRowHeightIndex, PdfBookmarkRowHeight.LABELS.size)) }, onClick = { bookmarkRowHeightIndex = PdfBookmarkRowHeight.step(bookmarkRowHeightIndex, -1); persistPdfSettings() }) { Text("－") }
                            Text(PdfBookmarkRowHeight.label(bookmarkRowHeightIndex))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(bookmarkRowHeightIndex, PdfBookmarkRowHeight.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("书签行高", 1, PdfBookmarkRowHeight.label(bookmarkRowHeightIndex), ReaderPageLine.mangaStepIsMin519(bookmarkRowHeightIndex, PdfBookmarkRowHeight.LABELS.size), ReaderPageLine.mangaStepIsMax519(bookmarkRowHeightIndex, PdfBookmarkRowHeight.LABELS.size)) }, onClick = { bookmarkRowHeightIndex = PdfBookmarkRowHeight.step(bookmarkRowHeightIndex, 1); persistPdfSettings() }) { Text("＋") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp)) {
                            Text("页码栏显示", modifier = Modifier.weight(1f))
                            TextButton(onClick = { barVisible = PdfBarVisible.next(barVisible); persistPdfSettings() }, modifier = Modifier.semantics { stateDescription = PdfPageJump.settingsOnOffStateDesc448(barVisible) }) { Text(PdfBarVisible.label(barVisible)) }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp)) {
                            Text("页码字号", modifier = Modifier.weight(1f))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(pageLabelSizeIndex, PdfPageLabelSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("页码字号", -1, PdfPageLabelSize.label(pageLabelSizeIndex), ReaderPageLine.mangaStepIsMin519(pageLabelSizeIndex, PdfPageLabelSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(pageLabelSizeIndex, PdfPageLabelSize.LABELS.size)) }, onClick = { pageLabelSizeIndex = PdfPageLabelSize.step(pageLabelSizeIndex, -1); persistPdfSettings() }) { Text("－") }
                            Text(PdfPageLabelSize.label(pageLabelSizeIndex))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(pageLabelSizeIndex, PdfPageLabelSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("页码字号", 1, PdfPageLabelSize.label(pageLabelSizeIndex), ReaderPageLine.mangaStepIsMin519(pageLabelSizeIndex, PdfPageLabelSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(pageLabelSizeIndex, PdfPageLabelSize.LABELS.size)) }, onClick = { pageLabelSizeIndex = PdfPageLabelSize.step(pageLabelSizeIndex, 1); persistPdfSettings() }) { Text("＋") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp).horizontalScroll(rememberScrollState())) {
                            Text("休息提醒", modifier = Modifier.weight(1f))
                            listOf(0, 30, 60).forEach { mins ->
                                TextButton(onClick = { restMinutes = mins; persistPdfSettings() }, modifier = Modifier.semantics { selected = ReaderRestReminder.restoreMinutes(restMinutes) == mins; stateDescription = PdfPageJump.pdfOptionStateDesc521(ReaderRestReminder.restoreMinutes(restMinutes) == mins) }) {
                                    Text(if (ReaderRestReminder.restoreMinutes(restMinutes) == mins) "● " + ReaderRestReminder.limitLabel(mins) else ReaderRestReminder.limitLabel(mins), color = if (ReaderRestReminder.restoreMinutes(restMinutes) == mins) MaterialTheme.colorScheme.primary else Color.White)
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp)) {
                            Text("夜间反色", modifier = Modifier.weight(1f))
                            TextButton(onClick = { nightMode = !nightMode; persistPdfSettings() }, modifier = Modifier.semantics { stateDescription = PdfFitNight415.nightStateDesc415(nightMode) }) { Text(if (nightMode) "开" else "关") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp).horizontalScroll(rememberScrollState())) {
                            Text("亮度", modifier = Modifier.weight(1f))
                            PdfBrightness.LABELS.indices.forEach { i ->
                                TextButton(onClick = { brightnessIndex = i; persistPdfSettings() }, modifier = Modifier.semantics { selected = brightnessIndex == i; stateDescription = PdfPageJump.pdfOptionStateDesc521(brightnessIndex == i) }) {
                                    Text(if (brightnessIndex == i) "● " + PdfBrightness.label(i) else PdfBrightness.label(i), color = if (brightnessIndex == i) MaterialTheme.colorScheme.primary else Color.White)
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp)) {
                            Text("行高", modifier = Modifier.weight(1f))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(settingRowHeightIndex, PdfSettingRowHeight.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("行高", -1, PdfSettingRowHeight.label(settingRowHeightIndex), ReaderPageLine.mangaStepIsMin519(settingRowHeightIndex, PdfSettingRowHeight.LABELS.size), ReaderPageLine.mangaStepIsMax519(settingRowHeightIndex, PdfSettingRowHeight.LABELS.size)) }, onClick = { settingRowHeightIndex = PdfSettingRowHeight.step(settingRowHeightIndex, -1); persistPdfSettings() }) { Text("－") }
                            Text(PdfSettingRowHeight.label(settingRowHeightIndex))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(settingRowHeightIndex, PdfSettingRowHeight.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("行高", 1, PdfSettingRowHeight.label(settingRowHeightIndex), ReaderPageLine.mangaStepIsMin519(settingRowHeightIndex, PdfSettingRowHeight.LABELS.size), ReaderPageLine.mangaStepIsMax519(settingRowHeightIndex, PdfSettingRowHeight.LABELS.size)) }, onClick = { settingRowHeightIndex = PdfSettingRowHeight.step(settingRowHeightIndex, 1); persistPdfSettings() }) { Text("＋") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = pdfSettingRowHeightDp.dp)) {
                            Text("每页时长", modifier = Modifier.weight(1f))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(readingTimeIndex, PdfReadingTime.VALUES_SEC_PER_PAGE.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("每页时长", -1, PdfReadingTime.label(readingTimeIndex), ReaderPageLine.mangaStepIsMin519(readingTimeIndex, PdfReadingTime.VALUES_SEC_PER_PAGE.size), ReaderPageLine.mangaStepIsMax519(readingTimeIndex, PdfReadingTime.VALUES_SEC_PER_PAGE.size)) }, onClick = { readingTimeIndex = PdfReadingTime.step(readingTimeIndex, -1); persistPdfSettings() }) { Text("－") }
                            Text(PdfReadingTime.label(readingTimeIndex))
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(readingTimeIndex, PdfReadingTime.VALUES_SEC_PER_PAGE.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("每页时长", 1, PdfReadingTime.label(readingTimeIndex), ReaderPageLine.mangaStepIsMin519(readingTimeIndex, PdfReadingTime.VALUES_SEC_PER_PAGE.size), ReaderPageLine.mangaStepIsMax519(readingTimeIndex, PdfReadingTime.VALUES_SEC_PER_PAGE.size)) }, onClick = { readingTimeIndex = PdfReadingTime.step(readingTimeIndex, 1); persistPdfSettings() }) { Text("＋") }
                        }
                        // 第571批：提示行读屏回 448 整句不截断（可见 maxLines=3 尾截不变），本地句尾缩放可用说明读屏可达
                        Text(PdfPageJump.textSelectHint448(key.startsWith("v:")), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = PdfPageJump.textSelectHintContentDescription571(key.startsWith("v:")) })
                    }
                }, confirmButton = { TextButton(onClick = { showPdfSettings = false }) { Text("关闭") } })
            }

            if (showPageJump) {
                var jumpText by remember(currentPage, pageCount) { mutableStateOf(PdfPageJump.displayPage(currentPage, pageCount).toString()) }
                // 第365批：本轮跳转在途标记（键盘 Done 与跳转按钮共用提交闸，双入口连按只跳转一次）
                var jumpInFlight365 by remember { mutableStateOf(false) }
                fun submitJump110() {
                    // 第322批：输入不可提交（空、非数字、总页数未知）时保持对话框打开，不再静默关闭伪装已跳转
                    // 第365批：再过共用闸（在途已派发则跳过），与 363 批解锁闸同源防双入口重派
                    if (PdfPageJump.shouldSubmitJump365(jumpText, pageCount, jumpInFlight365)) {
                        jumpInFlight365 = true
                        val target = PdfPageJump.targetPage(jumpText, pageCount)!!
                        currentPage = target
                        pdfView?.jumpTo(target, false)
                        showPageJump = false
                    }
                }
                AlertDialog(onDismissRequest = { showPageJump = false }, title = { Text("跳转到页码") }, text = {
                    Column {
                        OutlinedTextField(value = jumpText, onValueChange = { v -> jumpText = v.filter { ch -> ch.isDigit() }.take(9) }, label = { Text(PdfPageJump.jumpFieldLabel388(pageCount)) }, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { submitJump110() }), modifier = Modifier.fillMaxWidth())
                        Text(PdfPageJump.jumpHelperText388(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }, confirmButton = {
                    TextButton(enabled = PdfPageJump.jumpConfirmEnabled379(jumpText, pageCount, jumpInFlight365), onClick = { submitJump110() }) { Text("跳转") }
                }, dismissButton = { TextButton(onClick = { showPageJump = false }) { Text("取消") } })
            }

            val outlineListState531 = rememberLazyListState()
            LaunchedEffect(showPdfOutline) {
                if (showPdfOutline) {
                    val t531 = PdfOutline.outlineScrollTarget531(pdfOutline, currentPage, pageCount)
                    if (t531 >= 0) outlineListState531.scrollToItem(t531)
                }
            }
            if (showPdfOutline) {
                AlertDialog(onDismissRequest = { showPdfOutline = false }, title = { Text("大纲/目录" + if (pdfOutline.isNotEmpty()) "（" + pdfOutline.size + "）" else "") }, text = {
                    if (pdfOutline.isEmpty()) {
                        Text("这份 PDF 没有大纲/书签目录。可使用下方滑条或点「添加书签」记录页码。", color = MaterialTheme.colorScheme.onSurface)
                    } else LazyColumn(state = outlineListState531, modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(460, LocalConfiguration.current.screenHeightDp).dp)) {
                        // 第500批：行键含行序号防同页同名重复条目键冲突，跳转与高亮判定不变。
                        itemsIndexed(pdfOutline, key = { idx, entry -> PdfOutline.entryKey500(entry, idx) }) { outlineIndex397, entry ->
                            // 第372批：目录当前条目高亮（与缩略图 365 批同口径：盖色加粗区分，不另加标记符重复报页码）
                            // 第397批：目录当前判定收口——首条命中才亮（与第372批 indexOfFirst 口径等价）；标题当前加圆点标记并补行选中语义，长标题改单行省略防撑高
                            val outlineFirstCurrentIndex397 = pdfOutline.indexOfFirst { PdfOutline.isCurrent372(it.pageIndex, currentPage) }
                            val isOutlineCurrent372 = outlineIndex397 == outlineFirstCurrentIndex397
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().background(if (isOutlineCurrent372) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else androidx.compose.ui.graphics.Color.Transparent).clickable {
                                val target = PdfOutline.clampPage(entry.pageIndex, pageCount)
                                currentPage = target
                                pdfView?.jumpTo(target, false)
                                showPdfOutline = false
                            }.semantics { selected = isOutlineCurrent372 }.layoutPadding(start = PdfOutline.indentDp372(entry.depth).dp, top = 8.dp, bottom = 8.dp, end = 8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(PdfOutline.currentTitleText397(entry.title, isOutlineCurrent372), style = androidx.compose.ui.text.TextStyle(fontWeight = FontWeight.Bold), fontSize = PdfOutlineFontSize.spOf(outlineFontSizeIndex).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = PdfOutline.outlineRowContentDescription531(entry.title, isOutlineCurrent372) })
                                    Text(PdfOutline.pageLine430(entry.pageIndex, isOutlineCurrent372), fontSize = PdfOutlineFontSize.secondarySp(outlineFontSizeIndex).sp, fontWeight = if (isOutlineCurrent372) FontWeight.Bold else FontWeight.Normal, color = if (isOutlineCurrent372) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }, confirmButton = { TextButton(onClick = { showPdfOutline = false }) { Text("关闭") } })
            }

            if (showPdfThumbs) {
                val window = PdfThumbnails.loadWindow(thumbBatch * PdfThumbnails.PAGE_BATCH, pageCount)
                AlertDialog(onDismissRequest = { showPdfThumbs = false }, title = { Text("页面缩略图 · " + PdfThumbnails.batchLabel(thumbBatch, pageCount), maxLines = 1, overflow = TextOverflow.Ellipsis) }, text = {
                    Column {
                        // 窗口变化时为窗口内页触发懒加载（produceState 不在此对话框使用）
                        LaunchedEffect(thumbBatch, showPdfThumbs) {
                            if (showPdfThumbs) {
                                // 第279批：重开缩略图窗口时清掉本窗口失败记账允许重试，他处不扩大重试面
                                val windowFailed = window.filter { thumbFailedPages.contains(it) }
                                if (windowFailed.isNotEmpty()) thumbFailedPages = thumbFailedPages - windowFailed.toSet()
                                window.forEach { pg -> ensureThumb(pg) }
                            }
                        }
                        val windowPages: List<Int> = window.toList()
                        if (windowPages.isEmpty()) Text("暂无页面。", color = MaterialTheme.colorScheme.onSurface) else LazyVerticalGrid(columns = GridCells.Fixed(3), modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(480, LocalConfiguration.current.screenHeightDp).dp)) {
                            items(items = windowPages, key = { pg: Int -> pg }) { pg: Int ->
                                val bmp = thumbBitmaps[pg]
                                val isCurrent = pg == currentPage
                                Column(modifier = Modifier.padding(6.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isCurrent) 0.35f else 0.18f)).border(if (PdfThumbnails.thumbIsHighlighted365(pg, currentPage)) 2.dp else 0.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)).clickable {
                                    val target = pg.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
                                    currentPage = target
                                    pdfView?.jumpTo(target, false)
                                    showPdfThumbs = false
                                }.semantics { selected = isCurrent; contentDescription = PdfThumbnails.thumbSelectedDesc430(pg, isCurrent) }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (bmp != null) {
                                        Image(bitmap = bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxWidth().height(140.dp))
                                    } else if (ReaderBounds.pdfThumbShouldShowFailure(false, thumbFailedPages, pg)) {
                                        Box(modifier = Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) { Text(ReaderBounds.pdfThumbPlaceholderLine(pg), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    } else {
                                        Box(modifier = Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp)) }
                                    }
                                    // 第121批：弹窗面（主题 surface）上页码标签改主题文字色（当前页保留选中蓝并加 ✓），原白色在浅色模式下与弹窗面融为一体
                                    Text(PdfThumbnails.thumbLabel(pg, isCurrent), color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        Row {
                            TextButton(enabled = thumbBatch > 0, onClick = { thumbBatch = (thumbBatch - 1).coerceAtLeast(0) }) { Text("上一批") }
                            TextButton(enabled = !PdfThumbnails.nextWindow(thumbBatch, pageCount).isEmpty(), onClick = { thumbBatch++ }) { Text("下一批") }
                        }
                    }
                }, confirmButton = { TextButton(onClick = { showPdfThumbs = false }) { Text("关闭") } })
            }

            val pdfBookmarkListState531 = rememberLazyListState()
            if (showPdfBookmarks) {
                val list = remember(bookmarkSeq, showPdfBookmarks) { MediaLibrary.pdfBookmarksOf(key) }
                LaunchedEffect(showPdfBookmarks, list) {
                    if (showPdfBookmarks) {
                        val t531b = PdfBookmarks.bookmarkScrollTarget531(list, currentPage, pageCount)
                        if (t531b >= 0) pdfBookmarkListState531.scrollToItem(t531b)
                    }
                }
                AlertDialog(onDismissRequest = { showPdfBookmarks = false }, title = { Text("书签（${list.size}）") }, text = {
                    if (list.isEmpty()) Text("暂无书签。点顶栏书签图标在当前页添加。") else LazyColumn(state = pdfBookmarkListState531, modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(460, LocalConfiguration.current.screenHeightDp).dp)) {
                        items(list, key = { it.pageIndex }) { b ->
                            // 第397批：书签当前判定先声明后用（与第372批当前尾标同口径），行选中语义与尾标共用同源判定
                            val bookmarkIsCurrent397 = PdfBookmarks.isCurrent372(b, currentPage, pageCount)
                            val bookmarkRestoredPage397 = PdfBookmarks.restorePage(b, pageCount)
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = PdfBookmarkRowHeight.dpOf(bookmarkRowHeightIndex).dp).fillMaxWidth().clickable {
                                // 第136批：点击落点走恢复页钳制（当前总页优先、自有总页回退），与行显示 restorePage/displayTotal 同口径
                                currentPage = bookmarkRestoredPage397
                                pdfView?.jumpTo(bookmarkRestoredPage397, false)
                                showPdfBookmarks = false
                            }.semantics { selected = bookmarkIsCurrent397 }.layoutPadding(vertical = 8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    // 第372批：书签当前页标记与备注摘要省略口径——当前页在页码后加当前尾标，备注超限由 PdfBookmarkNote.summary 截断后以省略号收尾，行容器内完成不另占行
                                    Text((if (bookmarkIsCurrent397) "当前 · " else "") + "第 " + (PdfBookmarks.restorePage(b, pageCount) + 1) + " 页" + if (PdfBookmarks.displayTotal(b, pageCount) > 0) " / 共 " + PdfBookmarks.displayTotal(b, pageCount) + " 页" else "", style = androidx.compose.ui.text.TextStyle(fontWeight = FontWeight.Bold), fontSize = PdfBookmarkFontSize.spOf(bookmarkFontSizeIndex).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = PdfBookmarks.bookmarkRowContentDescription531("第 " + (bookmarkRestoredPage397 + 1) + " 页" + if (PdfBookmarks.displayTotal(b, pageCount) > 0) " / 共 " + PdfBookmarks.displayTotal(b, pageCount) + " 页" else "", bookmarkIsCurrent397) })
                                    if (PdfBookmarkNote.summary(b.note).isNotEmpty()) Text(PdfBookmarkNote.summary(b.note), fontSize = PdfBookmarkFontSize.secondarySp(bookmarkFontSizeIndex).sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = PdfBookmarkNote.summaryContentDescription561(b.note) })
                                    val bookmarkTimeText462 = PdfBookmarks.bookmarkTimeText462(java.text.SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(java.util.Date(b.createdAt)), bookmarkIsCurrent397)
                                    if (bookmarkTimeText462.isNotEmpty()) Text(bookmarkTimeText462, fontSize = PdfBookmarkFontSize.secondarySp(bookmarkFontSizeIndex).sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (PdfBookmarkNote.canEdit(key)) TextButton(onClick = { editingPdfBookmark = b }, modifier = Modifier.semantics { contentDescription = PdfBookmarks.noteBookmarkLabel462(bookmarkRestoredPage397) }) { Text("备注") }
                                TextButton(onClick = { MediaLibrary.removePdfBookmark(key, b); bookmarkSeq++ }, modifier = Modifier.semantics { contentDescription = PdfBookmarks.deleteBookmarkLabel462(bookmarkRestoredPage397) }) { Text("删除", color = Color.Red) }
                            }
                        }
                    }
                }, confirmButton = {
                    Row {
                        if (list.isNotEmpty()) TextButton(onClick = { pdfBookmarkExportLauncher.launch(PdfBookmarkExport.defaultFileName548(key, name)) }, modifier = Modifier.semantics { contentDescription = PdfBookmarkExport.exportButtonContentDescription548(key, list.size) }) { Text(if (key.startsWith("v:")) "导出（仅页码）" else "导出书签文本") }
                        TextButton(onClick = { showPdfBookmarks = false }) { Text("关闭") }
                    }
                })
            }

            if (editingPdfBookmark != null) {
                val target = editingPdfBookmark!!
                var noteText by remember(target.pageIndex, target.note) { mutableStateOf(target.note) }
                AlertDialog(onDismissRequest = { editingPdfBookmark = null }, title = { Text("书签备注 · 第 ${target.pageIndex + 1} 页") }, text = {
                    OutlinedTextField(value = noteText, onValueChange = { noteText = it.take(me.zhanghai.android.files.library.EntryNotes.MAX_NOTE_CHARS) }, label = { Text("备注（200 字以内，空=清除）") }, modifier = Modifier.fillMaxWidth())
                }, confirmButton = {
                    // 第561批：保存门同 setPdfBookmarkNote 的 wouldChange 同源——未改/仅空白差异时禁用保存（清空已有备注仍不同故可存），且仅实际保存时递增 bookmarkSeq 后关弹窗
                    TextButton(enabled = PdfBookmarkNote.canSaveNote561(target.note, noteText), onClick = { if (MediaLibrary.setPdfBookmarkNote(key, target, noteText)) { bookmarkSeq++; editingPdfBookmark = null } }) { Text("保存") }
                }, dismissButton = { TextButton(onClick = { editingPdfBookmark = null }) { Text("取消") } })
            }

            // 底部页码滑条（页码栏关时随顶栏页码一并隐藏，恢复见设置对话框「页码栏显示」）
            if (pageCount > 1 && PdfBarVisible.shouldShow(barVisible)) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                ) {
                    Slider(
                        value = (currentPage + 1).toFloat().coerceIn(1f, pageCount.toFloat()),
                        valueRange = 1f..pageCount.toFloat(),
                        onValueChangeFinished = { pdfPageDragging358 = false },
                        onValueChange = { value ->
                            pdfPageDragging358 = true
                            val target = (value.toInt() - 1).coerceIn(0, pageCount - 1)
                            if (target != currentPage) {
                                currentPage = target
                                pdfView?.jumpTo(target, false)
                            }
                        },
                        // 第351批：页码滑杆状态描述报当前页与总页（标准 Slider 只报百分比，与播放滑杆第154批同口径）
                        modifier = Modifier.fillMaxWidth().semantics { stateDescription = A11yLabels.pageSliderLabel351(currentPage, pageCount) }
                    )
                    // 第358批：拖动态页码气泡以左右占位比例跟随拇指（fraction 由页码算，两端占位自然内缩防溢出，与 bubbleInsetDp 同口径）；松手即隐，顶栏页码行不双报
                    if (pdfPageDragging358 && pageCount > 0) {
                        val bubbleFractionP358 = ((currentPage + 1).toFloat() / pageCount.toFloat()).coerceIn(0f, 1f)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.weight(bubbleFractionP358))
                            Text(
                                (currentPage + 1).toString() + " / " + pageCount.toString(),
                                color = Color.White,
                                fontSize = PdfPageLabelSize.spOf(pageLabelSizeIndex).sp,
                                maxLines = 1,
                                modifier = Modifier.background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                            Spacer(Modifier.weight(1f - bubbleFractionP358))
                        }
                    }
                }
            }
        }
    }
}
