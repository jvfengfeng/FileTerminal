/*
 * 内置漫画阅读器：支持图片文件夹、ZIP/CBZ、7z、CBR/RAR（本地或保险箱节点）。
 * 单页 / 双页 / 条漫垂直滚动，阅读方向（左→右 / 日漫右→左），整页 / 适应宽度，翻页进度记忆与分组。
 */

package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.reader.MangaBooks
import me.zhanghai.android.files.reader.ImageDecodeRules
import me.zhanghai.android.files.reader.MangaNextChapter
import me.zhanghai.android.files.reader.MangaBook
import me.zhanghai.android.files.reader.MangaPaging
import me.zhanghai.android.files.reader.ReaderBounds
import me.zhanghai.android.files.reader.MangaPreload
import me.zhanghai.android.files.reader.MangaAutoCrop
import me.zhanghai.android.files.core.content.ContentStores
import me.zhanghai.android.files.ui.player.ContrastFix153
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import me.zhanghai.android.files.library.A11yLabels
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.LruCache
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import me.zhanghai.android.files.ui.PointerInputPolicy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import me.zhanghai.android.files.library.DisplayScaleRules
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.zhanghai.android.files.app.AppActivity
import me.zhanghai.android.files.ui.media.GroupPickerDialog
import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.library.ResponsiveLayout
import me.zhanghai.android.files.library.ErrorMessageRules
import me.zhanghai.android.files.library.MangaBookmark
import me.zhanghai.android.files.library.MangaPageSpeed
import me.zhanghai.android.files.library.MangaHighlightPages
import me.zhanghai.android.files.library.MangaBookmarkExport
import me.zhanghai.android.files.library.MangaBookmarkNote
import me.zhanghai.android.files.library.MangaItemPrefs
import me.zhanghai.android.files.library.MangaItemPrefsLogic
import android.content.ContentValues
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import me.zhanghai.android.files.library.ViewerForegroundTime
import me.zhanghai.android.files.core.ui.AppTheme
import java.io.IOException

class MangaReaderActivity : AppActivity() {
    companion object {
        private const val EXTRA_KEY = "manga_key"
        private const val EXTRA_NAME = "manga_name"

        fun createVaultIntent(context: Context, nodeId: String, name: String): Intent =
            Intent(context, MangaReaderActivity::class.java)
                .putExtra(EXTRA_KEY, "v:$nodeId")
                .putExtra(EXTRA_NAME, name)

        fun createLocalIntent(context: Context, absolutePath: String, name: String): Intent =
            Intent(context, MangaReaderActivity::class.java)
                .putExtra(EXTRA_KEY, "f:$absolutePath")
                .putExtra(EXTRA_NAME, name)
    }

    private var isVault = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val key = intent.getStringExtra(EXTRA_KEY) ?: run { finish(); return }
        val name = intent.getStringExtra(EXTRA_NAME) ?: key.substringAfterLast('/')
        isVault = key.startsWith("v:")
        if (isVault) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            AppTheme {
                MangaReaderRoot(key = key, name = name, onExit = { finish() })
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

private class PageCache(maxBytes: Int) : LruCache<Int, Bitmap>(maxBytes) {
    override fun sizeOf(key: Int, value: Bitmap): Int = value.byteCount
    /** 当前缓存键的快照副本（android.util.LruCache.snapshot() 返回 Map 的副本，线程安全）。 */
    fun snapshotKeys(): Set<Int> = snapshot().keys.toSet()
}

private data class PageLoadResult(val bitmap: Bitmap?, val error: String?)

private fun loadPageBitmap(book: MangaBook, cache: LruCache<Int, Bitmap>, index: Int, stripMode: Boolean = false): PageLoadResult {
    cache.get(index)?.let { return PageLoadResult(it, null) }
    return try {
        val bytes = book.pageBytes(index)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return PageLoadResult(null, "图片已损坏或格式不支持")
        // 第128批：条漫长图按像素预算采样（最长边口径会把超宽长图压成不可读窄条）；分页模式仍走 2400 最长边口径
        val sample = if (stripMode) ImageDecodeRules.sampleSizeForStripPixels(bounds.outWidth, bounds.outHeight) else ImageDecodeRules.sampleSize(bounds.outWidth, bounds.outHeight, ImageDecodeRules.MAX_PAGE_EDGE_PX)
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?: return PageLoadResult(null, "图片已损坏或格式不支持")
        cache.put(index, bitmap)
        PageLoadResult(bitmap, null)
    } catch (e: OutOfMemoryError) {
        cache.evictAll()
        PageLoadResult(null, "设备内存不足")
    } catch (e: IOException) {
        // 第302批：损坏页走统一归类文案并附截断细节，不再把底层拼接串或英文异常原样透出（可能含保险箱页名或本地全路径）
        val detail = ErrorMessageRules.truncateDetail(e.message)
        PageLoadResult(null, if (detail.isEmpty()) "读取失败（" + MangaBooks.pageReadFailureDetail(e) + "）" else ErrorMessageRules.describeFailure("读取本页", null, e))
    } catch (e: Exception) {
        PageLoadResult(null, ErrorMessageRules.describeFailure("读取本页", null, e))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MangaReaderRoot(key: String, name: String, onExit: () -> Unit) {
    val context = LocalContext.current
    val activity = context as Activity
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
    val scope = rememberCoroutineScope()
    val prefs = remember { context.applicationContext.getSharedPreferences("manga_prefs", Context.MODE_PRIVATE) }

    var book by remember { mutableStateOf<MangaBook?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var pageCount by remember { mutableStateOf(0) }
    var currentPage by remember { mutableStateOf(0) }
    // 第358批：页码滑杆拖动标志（松手或值未变时回落 false；气泡只在拖动态跟随拇指）
    var mangaPageDragging358 by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    // 第128批：条漫末项是否完整可见（由条漫列表收集器更新；通用进度副作用据此决定是否弹下一话，模式切走时无更新但 mode!=2 不采用）
    var stripFullyVisible by remember { mutableStateOf(false) }

    // 0 单页 / 1 双页 / 2 条漫：优先该条目单独保存的偏好，未设置时回退全局 manga_prefs 默认
    val initialMangaPrefs = remember(key) {
        val global = MangaItemPrefs(mode = MangaItemPrefsLogic.normalizeMode(prefs.getInt("mode", 0)), rtl = prefs.getBoolean("rtl", false), fitWidth = prefs.getBoolean("fit_width", false), coverAlone = prefs.getBoolean("cover_alone", false))
        MangaItemPrefsLogic.resolve(MediaLibrary.mangaPrefsOf(key), global)
    }
    var mode by remember(key) { mutableStateOf(initialMangaPrefs.mode) }
    var rtl by remember(key) { mutableStateOf(initialMangaPrefs.rtl) }
    var fitWidth by remember(key) { mutableStateOf(initialMangaPrefs.fitWidth) }
    var coverAlone by remember(key) { mutableStateOf(initialMangaPrefs.coverAlone) }
    var zoomLock by remember(key) { mutableStateOf(prefs.getBoolean(MangaZoomLock.PREF_KEY_ZOOM_LOCK, false)) }
    var autoCropEnabled by remember(key) { mutableStateOf(MangaAutoCrop.restore(prefs.contains(MangaAutoCrop.PREF_KEY), prefs.getBoolean(MangaAutoCrop.PREF_KEY, MangaAutoCrop.DEFAULT_ENABLED))) }
    var pageMarginIndex by remember(key) { mutableStateOf(MangaPageMargin.restoreIndex(prefs.getInt(MangaPageMargin.PREF_KEY, MangaPageMargin.DEFAULT_INDEX))) }
    var stripSpacingIndex by remember(key) { mutableStateOf(MangaStripSpacing.restoreIndex(prefs.getInt(MangaStripSpacing.PREF_KEY, MangaStripSpacing.DEFAULT_INDEX))) }
    var stripWidthIndex by remember(key) { mutableStateOf(MangaStripWidth.restoreIndex(prefs.getInt(MangaStripWidth.PREF_KEY, MangaStripWidth.DEFAULT_INDEX))) }
    var spreadGapIndex by remember(key) { mutableStateOf(MangaSpreadGap.restoreIndex(prefs.getInt(MangaSpreadGap.PREF_KEY, MangaSpreadGap.DEFAULT_INDEX))) }
    var backgroundIndex by remember(key) { mutableStateOf(MangaBackground.restoreIndex(prefs.getInt(MangaBackground.PREF_KEY, MangaBackground.DEFAULT_INDEX))) }
    var autoPageEnabled by remember(key) { mutableStateOf(MangaAutoPage.restoreEnabled(prefs.contains(MangaAutoPage.PREF_KEY_ENABLED), prefs.getBoolean(MangaAutoPage.PREF_KEY_ENABLED, false))) }
    var autoPageIntervalIndex by remember(key) { mutableStateOf(MangaAutoPage.restoreIndex(prefs.getInt(MangaAutoPage.PREF_KEY_INTERVAL, MangaAutoPage.DEFAULT_INDEX))) }
    var brightnessIndex by remember(key) { mutableStateOf(MangaBrightness.restoreIndex(prefs.getInt(MangaBrightness.PREF_KEY, MangaBrightness.DEFAULT_INDEX))) }
    var readingTimeIndex by remember(key) { mutableStateOf(MangaReadingTime.restoreIndex(prefs.getInt(MangaReadingTime.PREF_KEY, MangaReadingTime.DEFAULT_INDEX))) }
    var pageLabelEnabled by remember(key) { mutableStateOf(MangaPageLabel.restore(prefs.contains(MangaPageLabel.PREF_KEY), prefs.getBoolean(MangaPageLabel.PREF_KEY, MangaPageLabel.DEFAULT_ENABLED))) }
    var barVisibleEnabled by remember(key) { mutableStateOf(MangaBarVisible.restore(prefs.contains(MangaBarVisible.PREF_KEY), prefs.getBoolean(MangaBarVisible.PREF_KEY, MangaBarVisible.DEFAULT_ENABLED))) }
    var tapZoneIndex by remember(key) { mutableStateOf(MangaTapZone.restoreIndex(prefs.getInt(MangaTapZone.PREF_KEY, MangaTapZone.DEFAULT_INDEX))) }
    var barFontSizeIndex by remember(key) { mutableStateOf(MangaBarFontSize.restoreIndex(prefs.getInt(MangaBarFontSize.PREF_KEY, MangaBarFontSize.DEFAULT_INDEX))) }
    var topBarFontSizeIndex by remember(key) { mutableStateOf(MangaTopBarFontSize.restoreIndex(prefs.getInt(MangaTopBarFontSize.PREF_KEY, MangaTopBarFontSize.DEFAULT_INDEX))) }
    var bookmarkFontSizeIndex by remember(key) { mutableStateOf(MangaBookmarkFontSize.restoreIndex(prefs.getInt(MangaBookmarkFontSize.PREF_KEY, MangaBookmarkFontSize.DEFAULT_INDEX))) }
    var settingRowHeightIndex by remember(key) { mutableStateOf(MangaSettingRowHeight.restoreIndex(prefs.getInt(MangaSettingRowHeight.PREF_KEY, MangaSettingRowHeight.DEFAULT_INDEX))) }
    var bookmarkRowHeightIndex by remember(key) { mutableStateOf(MangaBookmarkRowHeight.restoreIndex(prefs.getInt(MangaBookmarkRowHeight.PREF_KEY, MangaBookmarkRowHeight.DEFAULT_INDEX))) }
    var tocRowHeightIndex by remember(key) { mutableStateOf(MangaTocRowHeight.restoreIndex(prefs.getInt(MangaTocRowHeight.PREF_KEY, MangaTocRowHeight.DEFAULT_INDEX))) }
    LaunchedEffect(brightnessIndex) {
        val a = activity.window.attributes; a.screenBrightness = MangaBrightness.valueOf(brightnessIndex); activity.window.attributes = a
    }
    DisposableEffect(Unit) {
        onDispose { val a = activity.window.attributes; a.screenBrightness = MangaBrightness.exitValue(); activity.window.attributes = a }
    }
    var zoomScale by remember(key) { mutableStateOf(MangaZoomLock.MIN_SCALE) }
    // 第360批：缩放后平移偏移（像素）与倍率短提示（捏合或双击后置文案，900ms 后自清，居中短显不压顶底栏）
    var zoomPanX by remember(key) { mutableStateOf(0f) }
    var zoomPanY by remember(key) { mutableStateOf(0f) }
    var zoomHintText360 by remember(key) { mutableStateOf("") }
    LaunchedEffect(zoomHintText360) { if (zoomHintText360.isNotEmpty()) { delay(900); zoomHintText360 = "" } }
    var barsVisible by remember { mutableStateOf(true) }
    var showSettings by remember { mutableStateOf(false) }
    var mangaTopMoreMenu by remember { mutableStateOf(false) }
    var nextDecision by remember(key) { mutableStateOf<MangaNextChapter.Decision?>(null) }
    var showNextDialog by remember { mutableStateOf(false) }
    var nextCheckedKey by remember(key) { mutableStateOf<String?>(null) }
    var showPageJump by remember { mutableStateOf(false) }
    var showGroups by remember { mutableStateOf(false) }
    var showMangaBookmarks by remember { mutableStateOf(false) }
    var bookmarkSeq by remember { mutableStateOf(0) }
    var editingMangaBookmark by remember { mutableStateOf<MangaBookmark?>(null) }
    // 漫画书签导出：文本由 MangaBookmarkExport 生成（保险箱只页码、不含书名），经系统选择器写到用户自选 .txt
    val mangaBookmarkExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val currentBook = book ?: return@rememberLauncherForActivityResult
        val pending = MangaBookmarkExport.format(key, currentBook.title.ifBlank { name }, MediaLibrary.mangaBookmarksOf(key))
        scope.launch(Dispatchers.IO) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { it.write(pending.toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("无法打开输出")
                withContext(Dispatchers.Main) { Toast.makeText(context, "书签已导出", Toast.LENGTH_SHORT).show() }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { Toast.makeText(context, ErrorMessageRules.describeFailure("导出书签", null, e), Toast.LENGTH_SHORT).show() }
            }
        }
    }
    var exportBusy by remember { mutableStateOf(false) }
    var showExportVaultTip by remember { mutableStateOf(false) }

    // 本地漫画单页导出：原始页字节写入系统相册（MediaStore，无需存储权限）；保险箱漫画禁止导出明文页，只提示
    fun exportCurrentPage(book: MangaBook) {
        if (!MangaPageExport.canExport(key)) { showExportVaultTip = true; return }
        if (exportBusy || pageCount <= 0) return
        exportBusy = true
        val page = currentPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        scope.launch {
            val msg = withContext(Dispatchers.IO) {
                try {
                    val bytes = book.pageBytes(page)
                    val mime = MangaPageExport.sniffMime(bytes)
                    val ext = MangaPageExport.extensionForMime(mime)
                    val display = MangaPageExport.displayName(book.title.ifBlank { name }, page, ext)
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, display)
                        put(MediaStore.Images.Media.MIME_TYPE, mime)
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FileTerminal")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext ErrorMessageRules.describeFailure("保存到相册", display, java.io.IOException("无法创建相册文件"))
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: throw IOException("无法打开输出流")
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        context.contentResolver.update(uri, values, null, null)
                        "已保存到相册 Pictures/FileTerminal/$display"
                    } catch (e: Exception) {
                        runCatching { context.contentResolver.delete(uri, null, null) }
                        ErrorMessageRules.describeFailure("保存到相册", display, e)
                    }
                } catch (e: Exception) {
                    ErrorMessageRules.describeFailure("保存到相册", null, e)
                }
            }
            exportBusy = false
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }

    val restPrefs = remember { context.applicationContext.getSharedPreferences(ReaderRestReminder.PREF_FILE, Context.MODE_PRIVATE) }
    var restMinutes by remember(key) { mutableStateOf(ReaderRestReminder.restoreMinutes(restPrefs.getInt(ReaderRestReminder.PREF_KEY, ReaderRestReminder.DEFAULT_MINUTES))) }

    fun persist() {
        prefs.edit().putInt("mode", mode).putBoolean("rtl", rtl).putBoolean("fit_width", fitWidth).putBoolean("cover_alone", coverAlone).putBoolean(MangaZoomLock.PREF_KEY_ZOOM_LOCK, zoomLock).putBoolean(MangaAutoCrop.PREF_KEY, autoCropEnabled).putInt(MangaPageMargin.PREF_KEY, pageMarginIndex).putInt(MangaStripSpacing.PREF_KEY, stripSpacingIndex).putInt(MangaSpreadGap.PREF_KEY, spreadGapIndex).putInt(MangaStripWidth.PREF_KEY, stripWidthIndex).putInt(MangaBackground.PREF_KEY, backgroundIndex).putBoolean(MangaAutoPage.PREF_KEY_ENABLED, autoPageEnabled).putInt(MangaAutoPage.PREF_KEY_INTERVAL, autoPageIntervalIndex).putInt(MangaBrightness.PREF_KEY, brightnessIndex).putInt(MangaReadingTime.PREF_KEY, readingTimeIndex).putBoolean(MangaPageLabel.PREF_KEY, pageLabelEnabled).putInt(MangaTapZone.PREF_KEY, tapZoneIndex).putInt(MangaBarFontSize.PREF_KEY, barFontSizeIndex).putBoolean(MangaBarVisible.PREF_KEY, barVisibleEnabled).putInt(MangaTopBarFontSize.PREF_KEY, topBarFontSizeIndex).putInt(MangaBookmarkFontSize.PREF_KEY, bookmarkFontSizeIndex).putInt(MangaSettingRowHeight.PREF_KEY, settingRowHeightIndex).putInt(MangaBookmarkRowHeight.PREF_KEY, bookmarkRowHeightIndex).putInt(MangaTocRowHeight.PREF_KEY, tocRowHeightIndex).apply()
        MediaLibrary.setMangaPrefs(key, MangaItemPrefs(mode = mode, rtl = rtl, fitWidth = fitWidth, coverAlone = coverAlone))
        restPrefs.edit().putInt(ReaderRestReminder.PREF_KEY, restMinutes).apply()
    }

    val cache = remember {
        val maxBytes = (Runtime.getRuntime().maxMemory() / 8).coerceAtMost(MangaPreload.MAX_BYTES).toInt()
        PageCache(maxBytes)
    }
    val cropCache = remember {
        val maxBytes = (Runtime.getRuntime().maxMemory() / 8).coerceAtMost(MangaPreload.MAX_BYTES).toInt()
        CropCache(maxBytes)
    }

    ViewerForegroundTime(key)
    // 连续阅读休息提醒（三阅读器共用档位，独立 reader_rest_prefs）；满设定时长温和弹窗（声明见 persist 前）
    ReadingRestGuard(sessionKey = key, limitMinutes = restMinutes) { onExit() }

    fun saveProgress() {
        val current = book ?: return
        if (pageCount <= 0) return
        MediaLibrary.setProgress(
            key, MediaLibrary.TYPE_MANGA, current.title.ifBlank { name },
            MangaPaging.progressValueForSpreadSave(currentPage, current.pageCount, if (mode == 1) 2 else 1, coverAlone), null, current.pageCount.toLong()
        )
    }

    fun isImageFolderLocal(dir: java.io.File): Boolean {
        val children = dir.listFiles() ?: return false
        return children.any { it.isFile && MangaBooks.isImageName(it.name) }
    }
    fun computeNextDecision(): MangaNextChapter.Decision? {
        val entries = ArrayList<MangaNextChapter.Entry>()
        if (key.startsWith("v:")) {
            val nodeId = key.removePrefix("v:")
            val store = ContentStores.vault ?: return null
            val node = store.findNode(nodeId) ?: return null
            val siblings = store.listChildren(node.parentId)
            for (s in siblings) {
                val imgFolder = s.isDirectory && (store.listChildren(s.id).any { !it.isDirectory && MangaBooks.isImageName(it.name) })
                entries.add(MangaNextChapter.Entry("v:" + s.id, s.name, s.isDirectory, false, imgFolder))
            }
        } else {
            val path = key.removePrefix("f:")
            val file = java.io.File(path)
            val parent = file.parentFile ?: return null
            val children = parent.listFiles() ?: return null
            for (c in children) {
                if (c.name.startsWith(".")) continue
                entries.add(MangaNextChapter.Entry("f:" + c.absolutePath, c.name, c.isDirectory, false, c.isDirectory && isImageFolderLocal(c)))
            }
        }
        return MangaNextChapter.nextOf(entries, key)
    }
    fun maybeOfferNextChapter(atStripBottom: Boolean) {
        val total = pageCount
        // 第128批：条漫调用方已以 isStripFullyVisible 把关（末项完整可见），此处信任调用方，不再用 firstVisible 判到底
        val atLast = if (atStripBottom) true else MangaNextChapter.isAtLastPage(currentPage, total)
        if (!atLast || nextCheckedKey == key) return
        nextCheckedKey = key
        scope.launch(Dispatchers.IO) {
            val decision = computeNextDecision()
            withContext(Dispatchers.Main) {
                // 第210批：计算失败（目录暂时读不到/节点刚删）时不要把决策钉死并弹空框：复原已检查标记，下次到底再试；只有算出 FOUND/LAST/UNKNOWN 时才弹窗。
                if (decision == null) {
                    if (nextCheckedKey == key) nextCheckedKey = null
                } else {
                    nextDecision = decision
                    showNextDialog = true
                }
            }
        }
    }
    fun openNextChapter() {
        val decision = nextDecision ?: return
        val nx = decision.next ?: return
        saveProgress()
        showNextDialog = false
        if (nx.key.startsWith("v:")) {
            context.startActivity(MangaReaderActivity.createVaultIntent(context, nx.key.removePrefix("v:"), nx.name))
        } else {
            context.startActivity(MangaReaderActivity.createLocalIntent(context, nx.key.removePrefix("f:"), nx.name))
        }
        onExit()
    }

    LaunchedEffect(key) {
        try {
            val loaded = withContext(Dispatchers.IO) { MangaBooks.open(context, key, name) }
            val saved = MediaLibrary.getProgress(key)?.value ?: 0L
            pageCount = loaded.pageCount
            currentPage = ReaderBounds.mangaRestorePageIndex(saved, loaded.pageCount)
            book = loaded
            ready = true
        } catch (e: IOException) {
            errorText = "无法打开：${e.message ?: "不支持的格式"}"
        } catch (e: Exception) {
            errorText = "无法打开：${e.message ?: "文件已损坏"}"
        }
    }

    val disposableBook = book
    DisposableEffect(disposableBook) {
        onDispose {
            saveProgress()
            // 第204批：关书释放书源——关闭 ZipFile 句柄；保险箱 ZIP 临时明文在此删除清零（此前仅封面路径 close，阅读器退出不关致明文残留至 prune）
            runCatching { disposableBook?.close() }
        }
    }
    // 第 115 批：切后台/按 Home 立即存页码（700ms 迟滞窗口内被杀进程会丢最后几页；旋转屏幕因 configChanges 不重建）
    val mangaLifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(mangaLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) saveProgress()
        }
        mangaLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { mangaLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(currentPage, ready) {
        if (!ready) return@LaunchedEffect
        delay(700)
        saveProgress()
        // 第128批：条漫进度副作用不绕过完整可见把关（分页模式不变）
        if (ready) maybeOfferNextChapter(mode == 2 && stripFullyVisible)
    }

    BackHandler {
        when {
            showNextDialog -> showNextDialog = false
            showMangaBookmarks -> showMangaBookmarks = false
            showGroups -> showGroups = false
            showSettings -> showSettings = false
            // 第165批：沉浸分级——工具栏可见时返回先隐藏工具栏（面板已全关），再按一次退出。
            me.zhanghai.android.files.library.BackLevel.readerAction(false, barsVisible) == me.zhanghai.android.files.library.BackLevel.ReaderAction.HIDE_BARS -> barsVisible = false
            else -> {
                saveProgress()
                onExit()
            }
        }
    }

    val onBackground = if (MangaBackground.isLight(backgroundIndex)) Color.Black else Color.White
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(MangaBackground.colorArgb(backgroundIndex)))
    ) {
        when {
            errorText != null -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(errorText!!, color = onBackground, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 560.dp))
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = onExit) { Text("返回") }
                }
            }
            !ready || book == null -> {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = onBackground)
            }
            ReaderBounds.mangaEmpty(pageCount) -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("没有可读的图片页（文件可能已损坏或不含图片）", color = onBackground)
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = onExit) { Text("返回") }
                }
            }
            else -> {
                val currentBook = book!!
                val total = pageCount
                val toggleBars = { barsVisible = !barsVisible; if (!barsVisible) showSettings = false }
                when (mode) {
                    2 -> {
                        // 条漫：垂直滚动
                        val listState = remember {
                            androidx.compose.foundation.lazy.LazyListState(currentPage)
                        }
                        var barJumping by remember { mutableStateOf(false) }
                        LaunchedEffect(Unit) { if (currentPage > 0) listState.scrollToItem(currentPage) }
                        LaunchedEffect(listState) {
                            // 第128批：同一次快照同时读进度页与到底判定——末项完整可见才算到底（旧 firstVisible==末页 在末页露头时误弹）
                            snapshotFlow {
                                val info = listState.layoutInfo
                                val lastVisible = info.visibleItemsInfo.maxByOrNull { it.index }
                                val visibleBottom = info.visibleItemsInfo.maxOfOrNull { it.offset + it.size } ?: 0
                                val vh = MangaNextChapter.stripViewportHeightPx(info.viewportStartOffset, info.viewportEndOffset, visibleBottom)
                                val midY = vh / 2
                                val middleIdx = info.visibleItemsInfo.firstOrNull { it.offset <= midY && midY < it.offset + it.size }?.index ?: listState.firstVisibleItemIndex
                                val visibleIdx = info.visibleItemsInfo.map { it.index }
                                Triple(ReaderPageLine.stripCurrentPage417(listState.firstVisibleItemIndex, visibleIdx, middleIdx, total), lastVisible?.index ?: -1, (lastVisible?.let { it.offset + it.size } ?: 0) to vh)
                            }.collect { snap ->
                                val firstIdx = snap.first
                                val lastIdx = snap.second
                                val lastBottom = snap.third.first
                                val viewportH = snap.third.second
                                stripFullyVisible = MangaNextChapter.isStripFullyVisible(lastIdx, lastBottom, viewportH, total)
                                if (ready && !barJumping && firstIdx != currentPage) {
                                    currentPage = firstIdx.coerceIn(0, (total - 1).coerceAtLeast(0))
                                    if (stripFullyVisible) maybeOfferNextChapter(true)
                                }
                            }
                        }
                        // 条漫预加载视口下方若干页（纯逻辑口径；快速滚动时 LaunchedEffect 取消过期预加载）
                        LaunchedEffect(listState.firstVisibleItemIndex, total) {
                            val wanted = MangaPreload.pagesForStrip(listState.firstVisibleItemIndex, total)
                            withContext(Dispatchers.IO) {
                                val missing = MangaPreload.missingPages(wanted, cache.snapshotKeys(), total)
                                for (idx in missing) {
                                    if (!currentCoroutineContext().isActive) break
                                    loadPageBitmap(currentBook, cache, idx, stripMode = true)
                                }
                            }
                        }
                        // 滑条/按钮改变 currentPage 后真正滚动（此前条漫从不滚动，故拖动无效）
                        LaunchedEffect(currentPage) {
                            if (barJumping) return@LaunchedEffect
                            if (listState.firstVisibleItemIndex != currentPage) {
                                barJumping = true
                                try { listState.scrollToItem(currentPage.coerceIn(0, (total - 1).coerceAtLeast(0))) } finally { barJumping = false }
                            }
                        }
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(MangaStripSpacing.effectiveDp(stripSpacingIndex, mode).dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) { detectTapGestures { toggleBars() } }
                        ) {
                            items(total) { index ->
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    MangaPageImage(
                                        book = currentBook, cache = cache, index = index,
                                        stripMode = true,
                                        fitWidth = true, wrapScroll = false, modifier = Modifier.fillMaxWidth(MangaStripWidth.effectiveFraction(stripWidthIndex, mode)), foregroundTint = onBackground, cropEnabled = autoCropEnabled, cropCache = cropCache
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        val perSpread = if (mode == 1) 2 else 1
                        val spreadCount = MangaPaging.spreadCount(total, perSpread, coverAlone)
                        val pagerState = rememberPagerState(
                            initialPage = MangaPaging.spreadOfPage(currentPage, perSpread, coverAlone).coerceIn(0, (spreadCount - 1).coerceAtLeast(0)),
                            pageCount = { spreadCount }
                        )
                        var programmaticTargetPage by remember { mutableStateOf<Int?>(null) }
                        LaunchedEffect(pagerState) {
                            snapshotFlow { pagerState.currentPage }.collect { spread ->
                                val page = MangaPaging.firstPageOfSpread(spread, perSpread, total, coverAlone)
                                val target = programmaticTargetPage
                                if (MangaPaging.shouldAcceptPagerReport(currentPage, page, target)) {
                                    currentPage = page
                                    if (target != null && page == target) programmaticTargetPage = null
                                } else if (target != null && page == target) {
                                    programmaticTargetPage = null
                                }
                            }
                        }
                        LaunchedEffect(currentPage) {
                            val targetSpread = MangaPaging.spreadOfPage(currentPage, perSpread, coverAlone).coerceIn(0, (spreadCount - 1).coerceAtLeast(0))
                            if (pagerState.currentPage != targetSpread) {
                                programmaticTargetPage = MangaPaging.firstPageOfSpread(targetSpread, perSpread, total, coverAlone)
                                try { pagerState.scrollToPage(targetSpread) } finally {
                                    if (pagerState.currentPage == targetSpread) programmaticTargetPage = null
                                }
                            }
                        }
                        // 预加载下一页/跨页（第 59 批纯逻辑口径 MangaPreload；LaunchedEffect 随翻页取消过期预加载）
                        LaunchedEffect(pagerState.currentPage, perSpread, coverAlone) {
                            val wanted = MangaPreload.pagesForPager(pagerState.currentPage, perSpread, total, coverAlone)
                            // 上一跨页首页一并预热（回翻）
                            val prevPages = MangaPaging.pagesOfSpread(pagerState.currentPage - 1, perSpread, total, coverAlone)
                            withContext(Dispatchers.IO) {
                                // 清理不在「当前 spread + 预加载窗口」内的旧页（跳页/快速翻页后）
                                val keep = (MangaPaging.pagesOfSpread(pagerState.currentPage, perSpread, total, coverAlone) + wanted + prevPages).toSet()
                                for (k in cache.snapshotKeys().toList()) {
                                    if (k !in keep) cache.remove(k)
                                }
                                val missing = MangaPreload.missingPages(wanted + prevPages, cache.snapshotKeys(), total)
                                for (idx in missing) {
                                    if (!currentCoroutineContext().isActive) break
                                    loadPageBitmap(currentBook, cache, idx)
                                }
                            }
                        }
                        // 自动翻页：currentPage 变化即重启计时（手动翻页重置计时）；条漫不自动翻，到末页停；打开设置/弹窗时暂停
                        LaunchedEffect(currentPage, mode, autoPageEnabled, autoPageIntervalIndex, showSettings, showPageJump, showGroups, showMangaBookmarks) {
                            if (!MangaAutoPage.shouldAdvance(autoPageEnabled, mode, currentPage, total, showSettings || showPageJump || showGroups || showMangaBookmarks)) return@LaunchedEffect
                            delay(MangaAutoPage.secondsOf(autoPageIntervalIndex) * 1000L)
                            if (MangaAutoPage.shouldAdvanceSpread(autoPageEnabled, mode, pagerState.currentPage, spreadCount, showSettings || showPageJump || showGroups || showMangaBookmarks)) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            }
                        }
                        // 翻页时按缩放锁定决定是否保持倍率（锁定保持、关闭回 1.0）
                        LaunchedEffect(pagerState.currentPage) {
                            // 第360批：翻页回正口径与倍率同源——关锁回 1.0 时平移上限 0 同步回中，
                            // 开锁保持倍率时旧平移保留（同倍率同页边距）；提示清零防上一页倍率悬在新页上。
                            zoomScale = MangaZoomLock.scaleOnPageChange(zoomScale, zoomLock)
                            if (!zoomLock) { zoomPanX = 0f; zoomPanY = 0f }
                            zoomHintText360 = ""
                        }
                        // 第189批：双指捏合直接调缩放倍率（与双击同走钳制口径），未放大时才允许横滑翻页由上方门控决定
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTransformGestures(
                                        onGesture = { _, panChange, zoomChange, _ ->
                                            // 第360批：捏合同时承接平移（原忽略 pan，放大后拖不动只能靠翻页回正），倍率与双击同走钳制口径；
                                            // 平移按当前视口与倍率经 MangaZoomLock 纯逻辑钳到溢出半宽高内，回 1.0 时上限 0 自动回正中；
                                            // 每次手势置居中倍率短提示（900ms 自清），与底栏页码行不叠、不与顶栏同值双报。
                                            val wasZoomed360 = MangaZoomLock.isZoomed(zoomScale)
                                            zoomScale = PointerInputPolicy.pinchScale(zoomScale, zoomChange)
                                            val limitX360 = MangaZoomLock.maxPanPx(size.width, zoomScale)
                                            val limitY360 = MangaZoomLock.maxPanPx(size.height, zoomScale)
                                            val clampedPan360 = MangaZoomLock.clampPanOffset(zoomPanX, zoomPanY, panChange.x, panChange.y, limitX360, limitY360)
                                            zoomPanX = clampedPan360.first
                                            zoomPanY = clampedPan360.second
                                            if (wasZoomed360 || MangaZoomLock.isZoomed(zoomScale)) {
                                                zoomHintText360 = MangaZoomLock.scaleHintText(zoomScale)
                                            }
                                        }
                                    )
                                }
                                .pointerInput(mode, rtl, total, tapZoneIndex) {
                                    detectTapGestures(
                                        onTap = { offset ->
                                            val w = size.width
                                            val zone = MangaTapZone.zoneOf(tapZoneIndex, if (w > 0) offset.x / w else 0.5f, rtl)
                                            // 放大状态下点按不翻页（第 98 批）：走 toggleBars 分支，避免误翻页丢缩放位置；双击等待窗内点按亦不翻页仅显隐，避免先翻页后缩放叠加误触（第274批纯门禁）
                                            val zoomedNow = MangaZoomLock.isZoomed(zoomScale)
                                            val allowTurn = GestureSwipeGate.mangaTapAllowsPageTurn(zoomedNow, false)
                                            val goNext = allowTurn && zone == MangaTapZone.Zone.NEXT
                                            val goPrev = allowTurn && zone == MangaTapZone.Zone.PREV
                                            when {
                                                goNext && pagerState.currentPage < spreadCount - 1 ->
                                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                                goPrev && pagerState.currentPage > 0 ->
                                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                                else -> toggleBars()
                                            }
                                        },
                                        onDoubleTap = {
                                            // 双击缩放：1.0 与 2.0 间切换（钳制见 MangaZoomLock）；锁定开启时翻页保持该倍率
                                            // 第360批：双击与捏合同源置居中倍率短提示，回正 1.0 时平移回中（上限归零）、放大时新平移从中起步不带上一轮残留
                                            zoomScale = MangaZoomLock.toggleOnDoubleTap(zoomScale)
                                            if (!MangaZoomLock.isZoomed(zoomScale)) { zoomPanX = 0f; zoomPanY = 0f }
                                            zoomHintText360 = MangaZoomLock.scaleHintText(zoomScale)
                                        }
                                    )
                                }
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                // 放大状态下关闭横滑翻页（第 98 批）：避免横滑同时翻页拖走放大页
                                userScrollEnabled = GestureSwipeGate.pagerUserScrollEnabled(zoomScale),
                                reverseLayout = rtl,
                                modifier = Modifier.fillMaxSize().padding(all = MangaPageMargin.effectiveDp(pageMarginIndex, mode).dp)
                            ) { spread ->
                                val pages = MangaPaging.pagesOfSpread(spread, perSpread, total, coverAlone)
                                val a = pages.firstOrNull() ?: 0
                                if (perSpread == 1 || pages.size < 2) {
                                    MangaPageImage(
                                        book = currentBook, cache = cache, index = a,
                                        fitWidth = fitWidth, modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = zoomScale; scaleY = zoomScale; translationX = zoomPanX; translationY = zoomPanY }, foregroundTint = onBackground, cropEnabled = autoCropEnabled, cropCache = cropCache
                                    )
                                } else {
                                    val b = pages[1]
                                    val left = if (rtl) b else a
                                    val right = if (rtl) a else b
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(MangaSpreadGap.effectiveDp(spreadGapIndex, mode).dp)
                                    ) {
                                        Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                                            MangaPageImage(currentBook, cache, left, fitWidth, Modifier.fillMaxSize().graphicsLayer { scaleX = zoomScale; scaleY = zoomScale; translationX = zoomPanX; translationY = zoomPanY }, foregroundTint = onBackground, cropEnabled = autoCropEnabled, cropCache = cropCache)
                                        }
                                        if (right < total) {
                                            Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                                                MangaPageImage(currentBook, cache, right, fitWidth, Modifier.fillMaxSize().graphicsLayer { scaleX = zoomScale; scaleY = zoomScale; translationX = zoomPanX; translationY = zoomPanY }, foregroundTint = onBackground, cropEnabled = autoCropEnabled, cropCache = cropCache)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 第360批：倍率短提示居中短显（捏合与双击同源置文案、900ms 自清），不贴顶底栏、不与页码行同值双报；空文案不渲染
                if (zoomHintText360.isNotEmpty()) {
                    // 第560批：缩放短提示补行级读屏（可见百分比不变），读屏捏合/双击后即播报当前缩放
                    Text(
                        zoomHintText360,
                        color = Color.White,
                        fontSize = MangaBarFontSize.spOf(barFontSizeIndex).sp,
                        modifier = Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 6.dp)
                            .semantics { contentDescription = MangaZoomLock.scaleHintA11yText560(zoomScale) }
                    )
                }

                // 顶部栏
                if (barsVisible) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            saveProgress()
                            onExit()
                        }) {
                            val isRtl354 = LocalLayoutDirection.current == LayoutDirection.Rtl
                            Icon(Icons.Filled.ArrowBack, contentDescription = "返回", tint = Color.White, modifier = Modifier.graphicsLayer { scaleX = DisplayScaleRules.mirrorScaleX354(isRtl354) })
                        }
                        Text(
                            text = currentBook.title.ifBlank { name },
                            color = Color.White,
                            fontSize = MangaTopBarFontSize.spOf(topBarFontSizeIndex).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        // 第266批：设置面板打开时顶栏模式标签与面板内当前模式按钮同义重复显示，面板在显期抑制顶栏标签
                        // 第414批：标签经 shouldShowModeLabel414 收口（转发第266批口径），色由禁用灰改白与书名同权重可辨，补单行省略防长模式名挤压右侧钮
                        if (ReaderPageLine.shouldShowModeLabel414(mode, showSettings)) Text(
                            text = ReaderPageLine.modeLabel(mode),
                            color = Color.White,
                            fontSize = MangaTopBarFontSize.spOf(topBarFontSizeIndex).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(end = 4.dp).semantics { stateDescription = "当前模式 " + ReaderPageLine.modeLabel(mode) }
                        )
                        val currentHighlight = MangaHighlightPages.clampPage(currentPage, pageCount)
                        val isHighlightedNow = remember(bookmarkSeq, currentHighlight, pageCount) { MangaHighlightPages.containsPage(MediaLibrary.mangaBookmarksOf(key), currentHighlight, pageCount) }
                        IconButton(onClick = {
                            if (pageCount > 0) {
                                val page = MangaHighlightPages.clampPage(currentPage, pageCount)
                                val target = MangaBookmark(page, pageCount, System.currentTimeMillis())
                                if (MangaHighlightPages.containsPage(MediaLibrary.mangaBookmarksOf(key), page, pageCount)) {
                                    // 第210批：顶栏取消收藏当前页走钳制口径（高亮判定同口径），已存书签就是当前页时删、越界旧书签不误亮也不在此误删。
                                    MediaLibrary.removeMangaBookmarkPage(key, page, pageCount)
                                } else {
                                    MediaLibrary.addMangaBookmark(key, target)
                                }
                                bookmarkSeq++
                            }
                        }) {
                            Icon(if (isHighlightedNow) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, contentDescription = if (isHighlightedNow) "取消收藏本页" else "收藏本页", tint = Color.White)
                        }
                        IconButton(onClick = { showMangaBookmarks = true }) {
                            Icon(Icons.Filled.List, contentDescription = "书签列表", tint = Color.White)
                        }
                        Box {
                            IconButton(onClick = { mangaTopMoreMenu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "更多", tint = Color.White) }
                            DropdownMenu(expanded = mangaTopMoreMenu, onDismissRequest = { mangaTopMoreMenu = false }) {
                                DropdownMenuItem(text = { Text("导出本页") }, leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) }, onClick = { mangaTopMoreMenu = false; exportCurrentPage(currentBook) })
                                DropdownMenuItem(text = { Text("加入分组") }, leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) }, onClick = { mangaTopMoreMenu = false; showGroups = true })
                            }
                        }
                        IconButton(onClick = { showSettings = !showSettings }, modifier = Modifier.semantics { selected = showSettings }) {
                            Icon(Icons.Filled.Settings, contentDescription = "阅读设置", tint = Color.White)
                        }
                    }
                }

                // 底部栏（MangaBarVisible 关时整栏不渲染，恢复见顶栏设置面板「底栏显示」；与 barsVisible 临时显隐正交，顶栏与设置入口保留）
                if (barsVisible && MangaBarVisible.shouldShow(barVisibleEnabled)) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                    ) {
                        Slider(
                            value = (currentPage + 1).toFloat(),
                            onValueChange = { value ->
                                mangaPageDragging358 = true
                                currentPage = MangaPaging.pageFromSlider(value, total)
                            },
                            onValueChangeFinished = { mangaPageDragging358 = false; saveProgress() },
                            valueRange = 1f..total.coerceAtLeast(1).toFloat(),
                            // 第351批：页码滑杆状态描述报当前页与总页（标准 Slider 只报百分比，与播放滑杆第154批同口径）
                            modifier = Modifier.fillMaxWidth().semantics { stateDescription = A11yLabels.pageSliderLabel351(currentPage, total) }
                        )
                        // 第358批：拖动态页码气泡以左右占位比例跟随拇指（fraction 由当前页与总页算，两端占位自然内缩防溢出，与 bubbleInsetDp 同口径）；松手即隐，与主行页码不同时双报
                        if (mangaPageDragging358 && total > 0) {
                            // 第417批：气泡文案改走跨页区间口径与静止页码行同口径，双页时气泡不再只报单页
                            val bubbleFractionM358 = ReaderPageLine.bubbleFraction414(currentPage, total, rtl)
                            val bubblePerSpread417 = ReaderPageLine.perSpreadOfMode417(mode)
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Spacer(Modifier.weight(bubbleFractionM358))
                                Text(
                                    ReaderPageLine.bubblePageText417(currentPage, total, bubblePerSpread417, coverAlone),
                                    color = Color.White,
                                    fontSize = MangaBarFontSize.spOf(barFontSizeIndex).sp,
                                    maxLines = 1,
                                    modifier = Modifier.background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                                Spacer(Modifier.weight(1f - bubbleFractionM358))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // 第367批：步进钮按可见 spread 整步（双页时整跨页进退，单页退化逐页），可用性与落点同源
                            // 第417批：跨页档位收口到 ReaderPageLine（双页 2 其余 1），步进与页码行同源不漂移
                            val mangaPerSpread367 = ReaderPageLine.perSpreadOfMode417(mode)
                            val mangaCanPrev367 = MangaPaging.canStep367(currentPage, total, mangaPerSpread367, coverAlone, -1)
                            val mangaCanNext367 = MangaPaging.canStep367(currentPage, total, mangaPerSpread367, coverAlone, 1)
                            IconButton(
                                enabled = mangaCanPrev367,
                                onClick = { currentPage = MangaPaging.stepPage367(currentPage, total, mangaPerSpread367, coverAlone, -1) }
                            ) {
                                val isRtl354 = LocalLayoutDirection.current == LayoutDirection.Rtl
                                Icon(
                                    Icons.Filled.KeyboardArrowLeft, contentDescription = "上一页", modifier = Modifier.graphicsLayer { scaleX = DisplayScaleRules.mirrorScaleX354(isRtl354) },
                                    tint = if (mangaCanPrev367) Color.White else Color(ContrastFix153.PLAYER_DISABLED_GRAY)
                                )
                            }
                            if (MangaPageLabel.shouldShow(pageLabelEnabled)) Text(
                                // 第367批：双页显跨页区间页码、单页与条漫回落既有合并行
                                ReaderPageLine.pageLabelAfterModeSwitch414(currentPage, total, mangaPerSpread367, coverAlone, RemainingPages.remainingLine(currentPage, total), MangaReadingTime.remainingLine(currentPage, total, MangaReadingTime.secondsPerPageOf(readingTimeIndex))),
                                color = Color.White,
                                fontSize = MangaBarFontSize.spOf(barFontSizeIndex).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false).clickable { if (total > 0) showPageJump = true }
                            )
                            val mangaSpeedStats = remember(key, currentPage, total, bookmarkSeq) { MangaPageSpeed.statsOf(MediaLibrary.spentMsOf(key), currentPage.toLong(), total.toLong()) }
                            val mangaSpeedLine = MangaPageSpeed.barSummaryLine(mangaSpeedStats, MangaPageLabel.shouldShow(pageLabelEnabled))
                            if (mangaSpeedLine.isNotEmpty()) {
                                Text(mangaSpeedLine, color = Color.White, fontSize = MangaBarFontSize.spOf(barFontSizeIndex).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            }
                            IconButton(
                                enabled = mangaCanNext367,
                                onClick = { currentPage = MangaPaging.stepPage367(currentPage, total, mangaPerSpread367, coverAlone, 1) }
                            ) {
                                val isRtl354 = LocalLayoutDirection.current == LayoutDirection.Rtl
                                Icon(
                                    Icons.Filled.KeyboardArrowRight, contentDescription = "下一页", modifier = Modifier.graphicsLayer { scaleX = DisplayScaleRules.mirrorScaleX354(isRtl354) },
                                    tint = if (mangaCanNext367) Color.White else Color(ContrastFix153.PLAYER_DISABLED_GRAY)
                                )
                            }
                        }
                    }
                }

                if (showPageJump && pageCount > 0) {
                    var jumpText by remember(currentPage, pageCount) { mutableStateOf(MangaPaging.displayPage(currentPage, pageCount).toString()) }
                    fun submitJump110() {
                        MangaPaging.pageFromInput(jumpText, pageCount)?.let { currentPage = it }
                        saveProgress()
                        showPageJump = false
                    }
                    AlertDialog(onDismissRequest = { showPageJump = false }, title = { Text("跳转到页码") }, text = {
                        Column(modifier = Modifier.heightIn(min = MangaTocRowHeight.dpOf(tocRowHeightIndex).dp)) {
                            OutlinedTextField(value = jumpText, onValueChange = { v -> jumpText = v.filter { it.isDigit() }.take(9) }, label = { Text(ReaderPageLine.jumpFieldLabel432(pageCount)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { submitJump110() }), modifier = Modifier.fillMaxWidth())
                            // 第576批：双页输入第二页时可见预告将落跨页区间（与底栏跨页区间同源），单页/仅一页回落单页预告；不可解析回空串不显（跳转钮禁用门 528 不变）
                            val jumpTargetLine576 = ReaderPageLine.jumpTargetLine576(jumpText, pageCount, ReaderPageLine.perSpreadOfMode417(mode), coverAlone)
                            if (jumpTargetLine576.isNotEmpty()) Text(jumpTargetLine576, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            // 第576批：当前行与钳制说明两行读屏合并一条整句，预告行并入其尾同一描述（空则回当前整句），可见三行文案本体不变
                            val jumpDialogDesc576 = ReaderPageLine.jumpDialogContentDescription576(currentPage, pageCount) + if (jumpTargetLine576.isNotEmpty()) "。" + jumpTargetLine576 else ""
                            Text(ReaderPageLine.jumpCurrentLine528(currentPage, pageCount), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.semantics { contentDescription = jumpDialogDesc576 })
                            Text(ReaderPageLine.jumpHelperText432(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics { })
                        }
                    }, confirmButton = {
                        TextButton(enabled = ReaderPageLine.jumpCanSubmit528(jumpText, pageCount), onClick = { submitJump110() }) { Text("跳转") }
                    }, dismissButton = { TextButton(onClick = { showPageJump = false }) { Text("取消") } })
                }

                if (showNextDialog && nextDecision != null) {
                    val decision = nextDecision!!
                    AlertDialog(
                        onDismissRequest = { showNextDialog = false },
                        title = { Text("已读到最后一页") },
                        text = { Text(MangaNextChapter.nextPromptDisplay432(decision), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        confirmButton = {
                            if (decision.next != null) TextButton(onClick = { openNextChapter() }) { Text(MangaNextChapter.openLabel(decision)) }
                            else TextButton(onClick = { showNextDialog = false }) { Text("知道了") }
                        },
                        dismissButton = { TextButton(onClick = { showNextDialog = false }) { Text("继续看本话" ) } }
                    )
                }

                // 设置面板
                if (showSettings && barsVisible) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = 110.dp)
                            .background(Color(0xF0222222))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .heightIn(max = ResponsiveLayout.dialogMaxHeightDp(520, LocalConfiguration.current.screenHeightDp, 56).dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        SettingRow("翻页模式") {
                            OptionButton("单页", mode == 0) { mode = 0; currentPage = MangaPaging.pageAfterModeSwitch498(currentPage, total, 0, coverAlone); showSettings = false; persist() }
                            OptionButton("双页", mode == 1) { mode = 1; currentPage = MangaPaging.pageAfterModeSwitch498(currentPage, total, 1, coverAlone); showSettings = false; persist() }
                            OptionButton("条漫", mode == 2) { mode = 2; currentPage = MangaPaging.pageAfterModeSwitch498(currentPage, total, 2, coverAlone); showSettings = false; persist() }
                        }
                        SettingRow("封面单独一页") {
                            OptionButton("关", !coverAlone) { coverAlone = false; persist() }
                            OptionButton("开（双页时）", coverAlone) { coverAlone = true; persist() }
                        }
                        SettingRow("自动裁白边") {
                            OptionButton("关", !autoCropEnabled) { autoCropEnabled = false; persist() }
                            OptionButton("开", autoCropEnabled) { autoCropEnabled = true; persist() }
                        }
                        SettingRow("阅读方向") {
                            OptionButton("左→右", !rtl) { rtl = false; persist() }
                            OptionButton("右→左（日漫）", rtl) { rtl = true; persist() }
                        }
                        SettingRow("休息提醒") {
                            listOf(0, 30, 60).forEach { mins ->
                                OptionButton(ReaderRestReminder.limitLabel(mins), ReaderRestReminder.restoreMinutes(restMinutes) == mins) { restMinutes = mins; persist() }
                            }
                        }
                        SettingRow("页面适应") {
                            OptionButton("整页", !fitWidth) { fitWidth = false; persist() }
                            OptionButton("适应宽度", fitWidth) { fitWidth = true; persist() }
                        }
                        SettingRow("缩放锁定") {
                            OptionButton("关", !zoomLock) { zoomLock = false; persist() }
                            OptionButton("开（双击缩放后翻页保持）", zoomLock) { zoomLock = true; persist() }
                        }
                        SettingRow("页边距（分页）") {
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(pageMarginIndex, MangaPageMargin.LEVELS_DP.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("页边距（分页）", -1, MangaPageMargin.label(pageMarginIndex), ReaderPageLine.mangaStepIsMin519(pageMarginIndex, MangaPageMargin.LEVELS_DP.size), ReaderPageLine.mangaStepIsMax519(pageMarginIndex, MangaPageMargin.LEVELS_DP.size)) }, onClick = { pageMarginIndex = MangaPageMargin.step(pageMarginIndex, -1); persist() }) { Text("－", color = if (ReaderPageLine.mangaStepIsMin519(pageMarginIndex, MangaPageMargin.LEVELS_DP.size)) Color.Gray else Color.White) }
                            Text(MangaPageMargin.label(pageMarginIndex), color = Color.White)
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(pageMarginIndex, MangaPageMargin.LEVELS_DP.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("页边距（分页）", 1, MangaPageMargin.label(pageMarginIndex), ReaderPageLine.mangaStepIsMin519(pageMarginIndex, MangaPageMargin.LEVELS_DP.size), ReaderPageLine.mangaStepIsMax519(pageMarginIndex, MangaPageMargin.LEVELS_DP.size)) }, onClick = { pageMarginIndex = MangaPageMargin.step(pageMarginIndex, 1); persist() }) { Text("＋", color = if (ReaderPageLine.mangaStepIsMax519(pageMarginIndex, MangaPageMargin.LEVELS_DP.size)) Color.Gray else Color.White) }
                        }
                        // 第560批：双页中缝行模式门——非双页时两钮禁用（改动在当前模式不生效），读屏尾缀模式不适用原因
                        SettingRow("双页中缝（仅双页）") {
                            TextButton(enabled = MangaZoomLock.spreadGapRowUsable560(mode) && !ReaderPageLine.mangaStepIsMin519(spreadGapIndex, MangaSpreadGap.LEVELS_DP.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("双页中缝（仅双页）", -1, MangaSpreadGap.label(spreadGapIndex), ReaderPageLine.mangaStepIsMin519(spreadGapIndex, MangaSpreadGap.LEVELS_DP.size), ReaderPageLine.mangaStepIsMax519(spreadGapIndex, MangaSpreadGap.LEVELS_DP.size)) + MangaZoomLock.rowModeMismatchSuffix560(MangaZoomLock.spreadGapRowUsable560(mode)) }, onClick = { spreadGapIndex = MangaSpreadGap.step(spreadGapIndex, -1); persist() }) { Text("－", color = if (!MangaZoomLock.spreadGapRowUsable560(mode) || ReaderPageLine.mangaStepIsMin519(spreadGapIndex, MangaSpreadGap.LEVELS_DP.size)) Color.Gray else Color.White) }
                            Text(MangaSpreadGap.label(spreadGapIndex), color = Color.White)
                            TextButton(enabled = MangaZoomLock.spreadGapRowUsable560(mode) && !ReaderPageLine.mangaStepIsMax519(spreadGapIndex, MangaSpreadGap.LEVELS_DP.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("双页中缝（仅双页）", 1, MangaSpreadGap.label(spreadGapIndex), ReaderPageLine.mangaStepIsMin519(spreadGapIndex, MangaSpreadGap.LEVELS_DP.size), ReaderPageLine.mangaStepIsMax519(spreadGapIndex, MangaSpreadGap.LEVELS_DP.size)) + MangaZoomLock.rowModeMismatchSuffix560(MangaZoomLock.spreadGapRowUsable560(mode)) }, onClick = { spreadGapIndex = MangaSpreadGap.step(spreadGapIndex, 1); persist() }) { Text("＋", color = if (ReaderPageLine.mangaStepIsMax519(spreadGapIndex, MangaSpreadGap.LEVELS_DP.size)) Color.Gray else Color.White) }
                        }
                        SettingRow("条漫宽度（仅条漫）") {
                            TextButton(enabled = MangaZoomLock.stripRowUsable560(mode) && !ReaderPageLine.mangaStepIsMin519(stripWidthIndex, MangaStripWidth.PERCENTS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("条漫宽度（仅条漫）", -1, MangaStripWidth.label(stripWidthIndex), ReaderPageLine.mangaStepIsMin519(stripWidthIndex, MangaStripWidth.PERCENTS.size), ReaderPageLine.mangaStepIsMax519(stripWidthIndex, MangaStripWidth.PERCENTS.size)) + MangaZoomLock.rowModeMismatchSuffix560(MangaZoomLock.stripRowUsable560(mode)) }, onClick = { stripWidthIndex = MangaStripWidth.step(stripWidthIndex, -1); persist() }) { Text("－", color = if (!MangaZoomLock.stripRowUsable560(mode) || ReaderPageLine.mangaStepIsMin519(stripWidthIndex, MangaStripWidth.PERCENTS.size)) Color.Gray else Color.White) }
                            Text(MangaStripWidth.label(stripWidthIndex), color = Color.White)
                            TextButton(enabled = MangaZoomLock.stripRowUsable560(mode) && !ReaderPageLine.mangaStepIsMax519(stripWidthIndex, MangaStripWidth.PERCENTS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("条漫宽度（仅条漫）", 1, MangaStripWidth.label(stripWidthIndex), ReaderPageLine.mangaStepIsMin519(stripWidthIndex, MangaStripWidth.PERCENTS.size), ReaderPageLine.mangaStepIsMax519(stripWidthIndex, MangaStripWidth.PERCENTS.size)) + MangaZoomLock.rowModeMismatchSuffix560(MangaZoomLock.stripRowUsable560(mode)) }, onClick = { stripWidthIndex = MangaStripWidth.step(stripWidthIndex, 1); persist() }) { Text("＋", color = if (ReaderPageLine.mangaStepIsMax519(stripWidthIndex, MangaStripWidth.PERCENTS.size)) Color.Gray else Color.White) }
                        }
                        SettingRow("条漫页间距（仅条漫）") {
                            TextButton(enabled = MangaZoomLock.stripRowUsable560(mode) && !ReaderPageLine.mangaStepIsMin519(stripSpacingIndex, MangaStripSpacing.LEVELS_DP.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("条漫页间距（仅条漫）", -1, MangaStripSpacing.label(stripSpacingIndex), ReaderPageLine.mangaStepIsMin519(stripSpacingIndex, MangaStripSpacing.LEVELS_DP.size), ReaderPageLine.mangaStepIsMax519(stripSpacingIndex, MangaStripSpacing.LEVELS_DP.size)) + MangaZoomLock.rowModeMismatchSuffix560(MangaZoomLock.stripRowUsable560(mode)) }, onClick = { stripSpacingIndex = MangaStripSpacing.step(stripSpacingIndex, -1); persist() }) { Text("－", color = if (!MangaZoomLock.stripRowUsable560(mode) || ReaderPageLine.mangaStepIsMin519(stripSpacingIndex, MangaStripSpacing.LEVELS_DP.size)) Color.Gray else Color.White) }
                            Text(MangaStripSpacing.label(stripSpacingIndex), color = Color.White)
                            TextButton(enabled = MangaZoomLock.stripRowUsable560(mode) && !ReaderPageLine.mangaStepIsMax519(stripSpacingIndex, MangaStripSpacing.LEVELS_DP.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("条漫页间距（仅条漫）", 1, MangaStripSpacing.label(stripSpacingIndex), ReaderPageLine.mangaStepIsMin519(stripSpacingIndex, MangaStripSpacing.LEVELS_DP.size), ReaderPageLine.mangaStepIsMax519(stripSpacingIndex, MangaStripSpacing.LEVELS_DP.size)) + MangaZoomLock.rowModeMismatchSuffix560(MangaZoomLock.stripRowUsable560(mode)) }, onClick = { stripSpacingIndex = MangaStripSpacing.step(stripSpacingIndex, 1); persist() }) { Text("＋", color = if (ReaderPageLine.mangaStepIsMax519(stripSpacingIndex, MangaStripSpacing.LEVELS_DP.size)) Color.Gray else Color.White) }
                        }
                        SettingRow("背景色") {
                            MangaBackground.LABELS.indices.forEach { i ->
                                OptionButton(MangaBackground.label(i), backgroundIndex == i) { backgroundIndex = i; persist() }
                            }
                        }
                        SettingRow("自动翻页") {
                            OptionButton("关", !autoPageEnabled) { autoPageEnabled = false; persist() }
                            OptionButton("开", autoPageEnabled) { autoPageEnabled = true; persist() }
                        }
                        // 第567批：翻页间隔行加可用门（开且分页才生效，同 560 模式门分工）——未开启/条漫时两钮禁用变灰并读屏尾缀原因，519 端点门照常叠加
                        SettingRow("翻页间隔") {
                            TextButton(enabled = MangaAutoPage.intervalRowUsable567(autoPageEnabled, mode) && !ReaderPageLine.mangaStepIsMin519(autoPageIntervalIndex, MangaAutoPage.INTERVALS_SEC.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("翻页间隔", -1, MangaAutoPage.label(autoPageIntervalIndex), ReaderPageLine.mangaStepIsMin519(autoPageIntervalIndex, MangaAutoPage.INTERVALS_SEC.size), ReaderPageLine.mangaStepIsMax519(autoPageIntervalIndex, MangaAutoPage.INTERVALS_SEC.size)) + MangaAutoPage.intervalRowMismatchSuffix567(autoPageEnabled, mode) }, onClick = { autoPageIntervalIndex = MangaAutoPage.step(autoPageIntervalIndex, -1); persist() }) { Text("－", color = if (!MangaAutoPage.intervalRowUsable567(autoPageEnabled, mode) || ReaderPageLine.mangaStepIsMin519(autoPageIntervalIndex, MangaAutoPage.INTERVALS_SEC.size)) Color.Gray else Color.White) }
                            Text(MangaAutoPage.label(autoPageIntervalIndex), color = if (MangaAutoPage.intervalRowUsable567(autoPageEnabled, mode)) Color.White else Color.Gray)
                            TextButton(enabled = MangaAutoPage.intervalRowUsable567(autoPageEnabled, mode) && !ReaderPageLine.mangaStepIsMax519(autoPageIntervalIndex, MangaAutoPage.INTERVALS_SEC.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("翻页间隔", 1, MangaAutoPage.label(autoPageIntervalIndex), ReaderPageLine.mangaStepIsMin519(autoPageIntervalIndex, MangaAutoPage.INTERVALS_SEC.size), ReaderPageLine.mangaStepIsMax519(autoPageIntervalIndex, MangaAutoPage.INTERVALS_SEC.size)) + MangaAutoPage.intervalRowMismatchSuffix567(autoPageEnabled, mode) }, onClick = { autoPageIntervalIndex = MangaAutoPage.step(autoPageIntervalIndex, 1); persist() }) { Text("＋", color = if (!MangaAutoPage.intervalRowUsable567(autoPageEnabled, mode) || ReaderPageLine.mangaStepIsMax519(autoPageIntervalIndex, MangaAutoPage.INTERVALS_SEC.size)) Color.Gray else Color.White) }
                        }
                        SettingRow("亮度") {
                            MangaBrightness.LABELS.indices.forEach { i ->
                                OptionButton(MangaBrightness.label(i), brightnessIndex == i) { brightnessIndex = i; persist() }
                            }
                        }
                        SettingRow("点击翻页区") {
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(tapZoneIndex, MangaTapZone.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("点击翻页区", -1, MangaTapZone.label(tapZoneIndex), ReaderPageLine.mangaStepIsMin519(tapZoneIndex, MangaTapZone.LABELS.size), ReaderPageLine.mangaStepIsMax519(tapZoneIndex, MangaTapZone.LABELS.size)) }, onClick = { tapZoneIndex = MangaTapZone.step(tapZoneIndex, -1); persist() }) { Text("－", color = if (ReaderPageLine.mangaStepIsMin519(tapZoneIndex, MangaTapZone.LABELS.size)) Color.Gray else Color.White) }
                            Text(MangaTapZone.label(tapZoneIndex), color = Color.White)
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(tapZoneIndex, MangaTapZone.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("点击翻页区", 1, MangaTapZone.label(tapZoneIndex), ReaderPageLine.mangaStepIsMin519(tapZoneIndex, MangaTapZone.LABELS.size), ReaderPageLine.mangaStepIsMax519(tapZoneIndex, MangaTapZone.LABELS.size)) }, onClick = { tapZoneIndex = MangaTapZone.step(tapZoneIndex, 1); persist() }) { Text("＋", color = if (ReaderPageLine.mangaStepIsMax519(tapZoneIndex, MangaTapZone.LABELS.size)) Color.Gray else Color.White) }
                        }
                        SettingRow("页码显示") {
                            OptionButton("关", !pageLabelEnabled) { pageLabelEnabled = false; persist() }
                            OptionButton("开", pageLabelEnabled) { pageLabelEnabled = true; persist() }
                        }
                        SettingRow("底栏显示") {
                            OptionButton("关", !barVisibleEnabled) { barVisibleEnabled = false; persist() }
                            OptionButton("开", barVisibleEnabled) { barVisibleEnabled = true; persist() }
                        }
                        SettingRow("顶栏字号") {
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(topBarFontSizeIndex, MangaTopBarFontSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("顶栏字号", -1, MangaTopBarFontSize.label(topBarFontSizeIndex), ReaderPageLine.mangaStepIsMin519(topBarFontSizeIndex, MangaTopBarFontSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(topBarFontSizeIndex, MangaTopBarFontSize.LABELS.size)) }, onClick = { topBarFontSizeIndex = MangaTopBarFontSize.step(topBarFontSizeIndex, -1); persist() }) { Text("－", color = if (ReaderPageLine.mangaStepIsMin519(topBarFontSizeIndex, MangaTopBarFontSize.LABELS.size)) Color.Gray else Color.White) }
                            Text(MangaTopBarFontSize.label(topBarFontSizeIndex), color = Color.White)
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(topBarFontSizeIndex, MangaTopBarFontSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("顶栏字号", 1, MangaTopBarFontSize.label(topBarFontSizeIndex), ReaderPageLine.mangaStepIsMin519(topBarFontSizeIndex, MangaTopBarFontSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(topBarFontSizeIndex, MangaTopBarFontSize.LABELS.size)) }, onClick = { topBarFontSizeIndex = MangaTopBarFontSize.step(topBarFontSizeIndex, 1); persist() }) { Text("＋", color = if (ReaderPageLine.mangaStepIsMax519(topBarFontSizeIndex, MangaTopBarFontSize.LABELS.size)) Color.Gray else Color.White) }
                        }
                        SettingRow("书签字号") {
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(bookmarkFontSizeIndex, MangaBookmarkFontSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("书签字号", -1, MangaBookmarkFontSize.label(bookmarkFontSizeIndex), ReaderPageLine.mangaStepIsMin519(bookmarkFontSizeIndex, MangaBookmarkFontSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(bookmarkFontSizeIndex, MangaBookmarkFontSize.LABELS.size)) }, onClick = { bookmarkFontSizeIndex = MangaBookmarkFontSize.step(bookmarkFontSizeIndex, -1); persist() }) { Text("－", color = if (ReaderPageLine.mangaStepIsMin519(bookmarkFontSizeIndex, MangaBookmarkFontSize.LABELS.size)) Color.Gray else Color.White) }
                            Text(MangaBookmarkFontSize.label(bookmarkFontSizeIndex), color = Color.White)
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(bookmarkFontSizeIndex, MangaBookmarkFontSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("书签字号", 1, MangaBookmarkFontSize.label(bookmarkFontSizeIndex), ReaderPageLine.mangaStepIsMin519(bookmarkFontSizeIndex, MangaBookmarkFontSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(bookmarkFontSizeIndex, MangaBookmarkFontSize.LABELS.size)) }, onClick = { bookmarkFontSizeIndex = MangaBookmarkFontSize.step(bookmarkFontSizeIndex, 1); persist() }) { Text("＋", color = if (ReaderPageLine.mangaStepIsMax519(bookmarkFontSizeIndex, MangaBookmarkFontSize.LABELS.size)) Color.Gray else Color.White) }
                        }
                        SettingRow("书签行高") {
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(bookmarkRowHeightIndex, MangaBookmarkRowHeight.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("书签行高", -1, MangaBookmarkRowHeight.label(bookmarkRowHeightIndex), ReaderPageLine.mangaStepIsMin519(bookmarkRowHeightIndex, MangaBookmarkRowHeight.LABELS.size), ReaderPageLine.mangaStepIsMax519(bookmarkRowHeightIndex, MangaBookmarkRowHeight.LABELS.size)) }, onClick = { bookmarkRowHeightIndex = MangaBookmarkRowHeight.step(bookmarkRowHeightIndex, -1); persist() }) { Text("－", color = if (ReaderPageLine.mangaStepIsMin519(bookmarkRowHeightIndex, MangaBookmarkRowHeight.LABELS.size)) Color.Gray else Color.White) }
                            Text(MangaBookmarkRowHeight.label(bookmarkRowHeightIndex), color = Color.White)
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(bookmarkRowHeightIndex, MangaBookmarkRowHeight.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("书签行高", 1, MangaBookmarkRowHeight.label(bookmarkRowHeightIndex), ReaderPageLine.mangaStepIsMin519(bookmarkRowHeightIndex, MangaBookmarkRowHeight.LABELS.size), ReaderPageLine.mangaStepIsMax519(bookmarkRowHeightIndex, MangaBookmarkRowHeight.LABELS.size)) }, onClick = { bookmarkRowHeightIndex = MangaBookmarkRowHeight.step(bookmarkRowHeightIndex, 1); persist() }) { Text("＋", color = if (ReaderPageLine.mangaStepIsMax519(bookmarkRowHeightIndex, MangaBookmarkRowHeight.LABELS.size)) Color.Gray else Color.White) }
                        }
                        SettingRow("目录行高") {
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(tocRowHeightIndex, MangaTocRowHeight.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("目录行高", -1, MangaTocRowHeight.label(tocRowHeightIndex), ReaderPageLine.mangaStepIsMin519(tocRowHeightIndex, MangaTocRowHeight.LABELS.size), ReaderPageLine.mangaStepIsMax519(tocRowHeightIndex, MangaTocRowHeight.LABELS.size)) }, onClick = { tocRowHeightIndex = MangaTocRowHeight.step(tocRowHeightIndex, -1); persist() }) { Text("－", color = if (ReaderPageLine.mangaStepIsMin519(tocRowHeightIndex, MangaTocRowHeight.LABELS.size)) Color.Gray else Color.White) }
                            Text(MangaTocRowHeight.label(tocRowHeightIndex), color = Color.White)
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(tocRowHeightIndex, MangaTocRowHeight.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("目录行高", 1, MangaTocRowHeight.label(tocRowHeightIndex), ReaderPageLine.mangaStepIsMin519(tocRowHeightIndex, MangaTocRowHeight.LABELS.size), ReaderPageLine.mangaStepIsMax519(tocRowHeightIndex, MangaTocRowHeight.LABELS.size)) }, onClick = { tocRowHeightIndex = MangaTocRowHeight.step(tocRowHeightIndex, 1); persist() }) { Text("＋", color = if (ReaderPageLine.mangaStepIsMax519(tocRowHeightIndex, MangaTocRowHeight.LABELS.size)) Color.Gray else Color.White) }
                        }
                        SettingRow("底栏字号") {
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(barFontSizeIndex, MangaBarFontSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("底栏字号", -1, MangaBarFontSize.label(barFontSizeIndex), ReaderPageLine.mangaStepIsMin519(barFontSizeIndex, MangaBarFontSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(barFontSizeIndex, MangaBarFontSize.LABELS.size)) }, onClick = { barFontSizeIndex = MangaBarFontSize.step(barFontSizeIndex, -1); persist() }) { Text("－", color = if (ReaderPageLine.mangaStepIsMin519(barFontSizeIndex, MangaBarFontSize.LABELS.size)) Color.Gray else Color.White) }
                            Text(MangaBarFontSize.label(barFontSizeIndex), color = Color.White)
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(barFontSizeIndex, MangaBarFontSize.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("底栏字号", 1, MangaBarFontSize.label(barFontSizeIndex), ReaderPageLine.mangaStepIsMin519(barFontSizeIndex, MangaBarFontSize.LABELS.size), ReaderPageLine.mangaStepIsMax519(barFontSizeIndex, MangaBarFontSize.LABELS.size)) }, onClick = { barFontSizeIndex = MangaBarFontSize.step(barFontSizeIndex, 1); persist() }) { Text("＋", color = if (ReaderPageLine.mangaStepIsMax519(barFontSizeIndex, MangaBarFontSize.LABELS.size)) Color.Gray else Color.White) }
                        }
                        SettingRow("每页时长") {
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(readingTimeIndex, MangaReadingTime.VALUES_SEC_PER_PAGE.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("每页时长", -1, MangaReadingTime.label(readingTimeIndex), ReaderPageLine.mangaStepIsMin519(readingTimeIndex, MangaReadingTime.VALUES_SEC_PER_PAGE.size), ReaderPageLine.mangaStepIsMax519(readingTimeIndex, MangaReadingTime.VALUES_SEC_PER_PAGE.size)) }, onClick = { readingTimeIndex = MangaReadingTime.step(readingTimeIndex, -1); persist() }) { Text("－", color = if (ReaderPageLine.mangaStepIsMin519(readingTimeIndex, MangaReadingTime.VALUES_SEC_PER_PAGE.size)) Color.Gray else Color.White) }
                            Text(MangaReadingTime.label(readingTimeIndex), color = Color.White)
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(readingTimeIndex, MangaReadingTime.VALUES_SEC_PER_PAGE.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("每页时长", 1, MangaReadingTime.label(readingTimeIndex), ReaderPageLine.mangaStepIsMin519(readingTimeIndex, MangaReadingTime.VALUES_SEC_PER_PAGE.size), ReaderPageLine.mangaStepIsMax519(readingTimeIndex, MangaReadingTime.VALUES_SEC_PER_PAGE.size)) }, onClick = { readingTimeIndex = MangaReadingTime.step(readingTimeIndex, 1); persist() }) { Text("＋", color = if (ReaderPageLine.mangaStepIsMax519(readingTimeIndex, MangaReadingTime.VALUES_SEC_PER_PAGE.size)) Color.Gray else Color.White) }
                        }
                        SettingRow("行高") {
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMin519(settingRowHeightIndex, MangaSettingRowHeight.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("行高", -1, MangaSettingRowHeight.label(settingRowHeightIndex), ReaderPageLine.mangaStepIsMin519(settingRowHeightIndex, MangaSettingRowHeight.LABELS.size), ReaderPageLine.mangaStepIsMax519(settingRowHeightIndex, MangaSettingRowHeight.LABELS.size)) }, onClick = { settingRowHeightIndex = MangaSettingRowHeight.step(settingRowHeightIndex, -1); persist() }) { Text("－", color = if (ReaderPageLine.mangaStepIsMin519(settingRowHeightIndex, MangaSettingRowHeight.LABELS.size)) Color.Gray else Color.White) }
                            Text(MangaSettingRowHeight.label(settingRowHeightIndex), color = Color.White)
                            TextButton(enabled = !ReaderPageLine.mangaStepIsMax519(settingRowHeightIndex, MangaSettingRowHeight.LABELS.size), modifier = Modifier.semantics { contentDescription = ReaderPageLine.mangaStepButtonLabel519("行高", 1, MangaSettingRowHeight.label(settingRowHeightIndex), ReaderPageLine.mangaStepIsMin519(settingRowHeightIndex, MangaSettingRowHeight.LABELS.size), ReaderPageLine.mangaStepIsMax519(settingRowHeightIndex, MangaSettingRowHeight.LABELS.size)) }, onClick = { settingRowHeightIndex = MangaSettingRowHeight.step(settingRowHeightIndex, 1); persist() }) { Text("＋", color = if (ReaderPageLine.mangaStepIsMax519(settingRowHeightIndex, MangaSettingRowHeight.LABELS.size)) Color.Gray else Color.White) }
                        }
                    }
                }
            }
        }
    }

    if (showMangaBookmarks && book != null) {
        val list = remember(bookmarkSeq, showMangaBookmarks) { MediaLibrary.mangaBookmarksOf(key) }
        val mangaBookmarkListState538 = rememberLazyListState()
        LaunchedEffect(showMangaBookmarks, list) {
            if (showMangaBookmarks) {
                val t538 = MangaHighlightPages.bookmarkScrollTarget538(list, currentPage, pageCount)
                if (t538 >= 0) mangaBookmarkListState538.scrollToItem(t538)
            }
        }
        AlertDialog(onDismissRequest = { showMangaBookmarks = false }, title = { Text("书签（${list.size}）") }, text = {
            if (list.isEmpty()) Text("暂无书签。点顶栏书签图标在当前页添加。") else LazyColumn(state = mangaBookmarkListState538, modifier = Modifier.heightIn(max = ResponsiveLayout.dialogListMaxHeightDp(460, LocalConfiguration.current.screenHeightDp).dp)) {
                items(list, key = { it.pageIndex }) { b ->
                    val bookmarkRestoredPage396 = MangaHighlightPages.restorePage(b, pageCount)
                    val bookmarkIsCurrent396 = MangaHighlightPages.isCurrentBookmarkPage432(b, currentPage, pageCount)
                    val bookmarkBaseText396 = "第 ${bookmarkRestoredPage396 + 1} 页" + if (MangaHighlightPages.displayTotal(b, pageCount) > 0) " / 共 ${MangaHighlightPages.displayTotal(b, pageCount)} 页" else ""
                    val bookmarkRowDesc538 = MangaHighlightPages.bookmarkRowContentDescription538(bookmarkBaseText396, MangaBookmarkNote.summary(b.note), java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA).format(java.util.Date(b.createdAt)), bookmarkIsCurrent396)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = MangaBookmarkRowHeight.dpOf(bookmarkRowHeightIndex).dp).fillMaxWidth().clickable {
                        currentPage = bookmarkRestoredPage396; showMangaBookmarks = false
                    }.semantics { selected = bookmarkIsCurrent396; contentDescription = bookmarkRowDesc538 }.padding(vertical = 8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(MangaHighlightPages.bookmarkPageText396(bookmarkBaseText396, bookmarkIsCurrent396), style = androidx.compose.ui.text.TextStyle(fontWeight = FontWeight.Bold), fontSize = MangaBookmarkFontSize.spOf(bookmarkFontSizeIndex).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            // 第121批：AlertDialog 面（主题 surface）上次要文字改主题次要色，深色模式下原浅灰 BDBDBD 与浅色面融为一体（浅色模式不变浅灰、不改）；第396批：备注补单行省略防撑高行（摘要已截40字）
                            if (MangaBookmarkNote.summary(b.note).isNotEmpty()) Text(MangaBookmarkNote.summary(b.note), fontSize = MangaBookmarkFontSize.secondarySp(bookmarkFontSizeIndex).sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val bookmarkTimeText461 = MangaHighlightPages.bookmarkTimeText461(java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA).format(java.util.Date(b.createdAt)), bookmarkIsCurrent396)
                            if (bookmarkTimeText461.isNotEmpty()) Text(bookmarkTimeText461, fontSize = MangaBookmarkFontSize.secondarySp(bookmarkFontSizeIndex).sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (MangaBookmarkNote.canEdit(key)) TextButton(onClick = { editingMangaBookmark = b }) { Text("备注") }
                        TextButton(onClick = { MediaLibrary.removeMangaBookmark(key, b); bookmarkSeq++ }, modifier = Modifier.semantics { contentDescription = MangaHighlightPages.deleteBookmarkLabel461(b.pageIndex) }) { Text("删除", color = Color.Red) }
                    }
                }
            }
        }, confirmButton = {
            Row {
                if (list.isNotEmpty()) TextButton(onClick = { mangaBookmarkExportLauncher.launch("漫画书签导出.txt") }) { Text(if (key.startsWith("v:")) "导出（仅页码）" else "导出书签文本") }
                TextButton(onClick = { showMangaBookmarks = false }) { Text("关闭") }
            }
        })
    }

    if (editingMangaBookmark != null) {
        val target = editingMangaBookmark!!
        var noteText by remember(target.pageIndex, target.note) { mutableStateOf(target.note) }
        AlertDialog(onDismissRequest = { editingMangaBookmark = null }, title = { Text("书签备注 · 第 ${target.pageIndex + 1} 页") }, text = {
            OutlinedTextField(value = noteText, onValueChange = { noteText = it }, label = { Text("备注（200 字以内，空=清除）") }, modifier = Modifier.fillMaxWidth())
        }, confirmButton = {
            TextButton(onClick = { if (MediaLibrary.setMangaBookmarkNote(key, target, noteText)) { bookmarkSeq++ }; editingMangaBookmark = null }) { Text("保存") }
        }, dismissButton = { TextButton(onClick = { editingMangaBookmark = null }) { Text("取消") } })
    }

    if (showExportVaultTip) {
        AlertDialog(onDismissRequest = { showExportVaultTip = false }, title = { Text("保险箱漫画") }, text = { Text("为保护保险箱内容，只有本地漫画才可导出单页到相册；保险箱中的漫画不能导出明文图片（可使用保险箱的导出功能导出整个文件）。") }, confirmButton = { TextButton(onClick = { showExportVaultTip = false }) { Text("知道了") } })
    }

    if (showGroups && book != null) {
        GroupPickerDialog(
            type = MediaLibrary.TYPE_MANGA,
            itemKey = key,
            itemTitle = book!!.title.ifBlank { name },
            onDismiss = { showGroups = false }
        )
    }
}

@Composable
private fun SettingRow(label: String, minHeightDp: Int = MangaSettingRowHeight.DEFAULT_DP, content: @Composable () -> Unit) {
    // 第331批：标签列固定，控件行横滑触达远端按钮（关与开等宽行不撑出屏外不可达）
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = minHeightDp.dp).horizontalScroll(rememberScrollState())) {
        // 第383批：设置行标签补单行省略，84dp 列下长标签尾段不折行撑高行、与顶栏标题同口径
        Text(label, color = Color.White, modifier = Modifier.width(84.dp).semantics { contentDescription = label.trim() }, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            content()
        }
    }
}

@Composable
private fun OptionButton(text: String, selected: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.semantics { stateDescription = if (selected) "已选中" else "未选中" }) {
        Text(
            if (selected) "● $text" else text,
            color = if (selected) Color(ContrastFix153.PLAYER_SELECTED_BLUE) else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private class CropCache(maxBytes: Int) : LruCache<String, Bitmap>(maxBytes) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
}

private fun isNearWhitePixel(argb: Int): Boolean {
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    return r >= 248 && g >= 248 && b >= 248
}

private fun computeCropRectForBitmap(src: Bitmap): MangaAutoCrop.CropRect? {
    return try {
        val w = src.width
        val h = src.height
        if (w < MangaAutoCrop.MIN_DIM_PX || h < MangaAutoCrop.MIN_DIM_PX) return null
        val maxDim = 240
        var step = 1
        while (maxOf(w, h) / step > maxDim) step *= 2
        val sw = (w + step - 1) / step
        val sh = (h + step - 1) / step
        val scaled = if (step == 1) src else Bitmap.createScaledBitmap(src, sw, sh, true)
        try {
            val pixels = IntArray(sw * sh)
            scaled.getPixels(pixels, 0, sw, 0, 0, sw, sh)
            val rows = IntArray(sh)
            val cols = IntArray(sw)
            for (y in 0 until sh) {
                for (x in 0 until sw) {
                    if (!isNearWhitePixel(pixels[y * sw + x])) { rows[y]++; cols[x]++ }
                }
            }
            val rect = MangaAutoCrop.computeCrop(
                MangaAutoCrop.CropInput(width = sw, height = sh, nonBlankRows = rows, nonBlankCols = cols)
            )
            if (MangaAutoCrop.isFullRect(rect, sw, sh) || !MangaAutoCrop.isValid(rect, sw, sh)) {
                null
            } else {
                val l = rect.left * step
                val t = rect.top * step
                val cw = (rect.width * step).coerceAtMost(w - l)
                val ch = (rect.height * step).coerceAtMost(h - t)
                val mapped = MangaAutoCrop.CropRect(left = l, top = t, width = cw, height = ch)
                if (MangaAutoCrop.isValid(mapped, w, h)) mapped else null
            }
        } finally {
            if (scaled !== src) scaled.recycle()
        }
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }
}

private suspend fun displayBitmapForPage(
    src: Bitmap,
    pageIndex: Int,
    cropEnabled: Boolean,
    cropCache: CropCache
): Bitmap {
    if (!cropEnabled) return src
    val rect = withContext(Dispatchers.IO) { computeCropRectForBitmap(src) } ?: return src
    val key = MangaAutoCrop.cacheKey(pageIndex, src.width, src.height, rect)
    cropCache.get(key)?.let { return it }
    return try {
        val sub = Bitmap.createBitmap(src, rect.left, rect.top, rect.width, rect.height)
        cropCache.put(key, sub)
        sub
    } catch (e: Exception) {
        src
    } catch (e: OutOfMemoryError) {
        src
    }
}
private data class PageImageState(val bitmap: Bitmap?, val failed: Boolean, val error: String? = null)

@Composable
private fun MangaPageImage(
    book: MangaBook,
    cache: LruCache<Int, Bitmap>,
    index: Int,
    fitWidth: Boolean,
    modifier: Modifier = Modifier,
    wrapScroll: Boolean = true,
    foregroundTint: Color = Color.White,
    cropEnabled: Boolean = false,
    cropCache: CropCache? = null,
    // 第128批：条漫模式解码提示（须与条漫预加载一致，否则同页先以分页采样入缓存、条漫再取窄条图；默认 false 保持分页/双页口径）
    stripMode: Boolean = false
) {
    var attempt by remember(index, book) { mutableStateOf(0) }
    val cached = cache.get(index)
    val state by produceState<PageImageState>(
        initialValue = if (cached != null) PageImageState(cached, false) else PageImageState(null, false),
        key1 = index, key2 = book, key3 = (attempt to cropEnabled)
    ) {
        val hit = cache.get(index)
        var loadError: String? = null
        val raw: Bitmap? = if (hit != null) hit else withContext(Dispatchers.IO) {
            // 第128批：条漫页面走像素预算采样，与条漫预加载口径一致
            val r = loadPageBitmap(book, cache, index, stripMode = stripMode)
            loadError = r.error
            r.bitmap
        }
        value = if (raw == null) {
            PageImageState(null, true, loadError)
        } else {
            val cc = cropCache
            val disp = if (cropEnabled && cc != null) displayBitmapForPage(raw, index, true, cc) else raw
            PageImageState(disp, false)
        }
    }
    val bmp = state.bitmap
    if (bmp != null) {
        if (fitWidth) {
            if (wrapScroll) {
                Column(
                    modifier = modifier.verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "第 ${index + 1} 页",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "第 ${index + 1} 页",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "第 ${index + 1} 页",
                contentScale = ContentScale.Fit,
                modifier = modifier
            )
        }
    } else if (state.failed) {
        Box(
            modifier = if (fitWidth) Modifier.fillMaxWidth().aspectRatio(0.7f) else modifier,
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // 第331批：页失败文案走纯逻辑同源，长原因单行省略不撑出画面（重试按钮独立一行不变）
                Text(
                    ReaderPageLine.pageFailureText(index, state.error),
                    color = foregroundTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 560.dp)
                )
                TextButton(onClick = { attempt++ }) {
                    Text("重试", color = foregroundTint)
                }
            }
        }
    } else {
        Box(
            modifier = if (fitWidth) Modifier.fillMaxWidth().aspectRatio(0.7f) else modifier,
            contentAlignment = Alignment.Center
        ) {
            // 第567批：加载占位圈补「第 N 页加载中」读屏（此前小圈无语义，读屏不知在加载预计页），与页图「第 N 页」讲解同源
            CircularProgressIndicator(color = foregroundTint, modifier = Modifier.size(32.dp).semantics { contentDescription = MangaAutoPage.loadingContentDescription567(index) })
        }
    }
}
