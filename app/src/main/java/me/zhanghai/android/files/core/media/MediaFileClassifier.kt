/*
 * 媒体文件分类器：统一小说、漫画、图片、视频扩展名判断，
 * 供 library、reader、vault 与 UI 共同使用，避免各模块重复维护规则。
 */

package me.zhanghai.android.files.core.media

import java.io.File
import java.util.Locale
import java.util.zip.ZipFile

object MediaFileClassifier {
    private val NOVEL_EXTS = setOf("txt", "epub")
    private val PDF_EXTS = setOf("pdf")
    private val MANGA_ARCHIVE_EXTS = setOf("cbz", "cbr", "rar", "7z")
    private val MANGA_EXTS = MANGA_ARCHIVE_EXTS + "zip"

    val IMAGE_EXTS: Set<String> = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif")
    // 第124批：".ts" 不再列为视频扩展名——本地 MimeType.guessFromExtension 的覆盖表已把 ts 定为 application/typescript（代码），FileListFragment 按 mime 判定视频走不到播放器、按 TEXT_FILE_EXTENSIONS 走文本编辑器；分类器若仍称视频，媒体库会把它登记为视频、点击却进文本编辑器（串台）。真 .ts 视频回退系统打开方式，不再误入播放器/媒体库视频类。
    val VIDEO_EXTS: Set<String> = setOf(
        "mp4", "mkv", "avi", "mov", "webm", "flv", "wmv", "m4v", "3gp", "rmvb", "mpg", "mpeg", "ogv"
    )

    fun extensionOf(name: String): String {
        val dot = name.lastIndexOf('.')
        if (dot < 0) return ""
        return name.substring(dot + 1).lowercase(Locale.ROOT)
    }

    fun isNovelFile(name: String): Boolean = extensionOf(name) in NOVEL_EXTS

    fun isPdfFile(name: String): Boolean = extensionOf(name) in PDF_EXTS

    fun isImageName(name: String): Boolean = extensionOf(name) in IMAGE_EXTS

    /** 不包括 zip（zip 可能是普通压缩包，需要检查内部是否含图片）。 */
    fun isMangaArchive(name: String): Boolean = extensionOf(name) in MANGA_ARCHIVE_EXTS

    /** 可作为漫画打开的归档（含 zip，用于行内菜单与保险箱内）。 */
    fun isMangaFile(name: String): Boolean = extensionOf(name) in MANGA_EXTS

    fun isVideoName(name: String): Boolean = extensionOf(name) in VIDEO_EXTS

    fun matchesLibraryType(type: String, name: String, mime: String = ""): Boolean = when (type) {
        MediaTypes.TYPE_NOVEL -> mime.startsWith("video/").not() && isNovelFile(name)
        MediaTypes.TYPE_MANGA -> mime.startsWith("video/").not() && isMangaFile(name)
        MediaTypes.TYPE_VIDEO -> mime.startsWith("video/") || isVideoName(name)
        MediaTypes.TYPE_PDF -> mime.startsWith("video/").not() && isPdfFile(name)
        else -> false
    }

    fun mediaLibraryTypeOf(name: String, mime: String): String? {
        if (mime.startsWith("video/")) return MediaTypes.TYPE_VIDEO
        if (isNovelFile(name)) return MediaTypes.TYPE_NOVEL
        if (isMangaFile(name)) return MediaTypes.TYPE_MANGA
        if (isVideoName(name)) return MediaTypes.TYPE_VIDEO
        if (isPdfFile(name)) return MediaTypes.TYPE_PDF
        return null
    }
}

/** 需要读取归档内容才能确认的媒体检查，和纯扩展名分类分开。 */
object MediaFileInspector {
    fun zipContainsImages(file: File): Boolean {
        return try {
            ZipFile(file).use { zip ->
                zip.entries().asSequence().any {
                    !it.isDirectory && MediaFileClassifier.isImageName(it.name) &&
                        !it.name.startsWith("__MACOSX/") &&
                        !it.name.substringAfterLast('/').startsWith("._")
                }
            }
        } catch (e: Exception) {
            false
        }
    }
}
