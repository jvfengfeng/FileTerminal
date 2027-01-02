/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.fileproperties.basic

import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import java8.nio.file.FileVisitResult
import java8.nio.file.FileVisitor
import java8.nio.file.Files
import java8.nio.file.Path
import java8.nio.file.attribute.BasicFileAttributes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import me.zhanghai.android.files.R
import me.zhanghai.android.files.file.FileItem
import me.zhanghai.android.files.file.fileSize
import me.zhanghai.android.files.file.formatLong
import me.zhanghai.android.files.filelist.extension
import me.zhanghai.android.files.filelist.getMimeTypeName
import me.zhanghai.android.files.filelist.name
import me.zhanghai.android.files.filelist.toUserFriendlyString
import me.zhanghai.android.files.fileproperties.FilePropertiesDialogFragment
import me.zhanghai.android.files.fileproperties.FilePropertiesFileViewModel
import me.zhanghai.android.files.fileproperties.FilePropertiesText
import me.zhanghai.android.files.fileproperties.FilePropertiesTabFragment
import me.zhanghai.android.files.provider.archive.ArchiveFileAttributes
import me.zhanghai.android.files.provider.archive.archiveFile
import me.zhanghai.android.files.provider.archive.isArchivePath
import me.zhanghai.android.files.util.Stateful
import me.zhanghai.android.files.util.getQuantityString
import me.zhanghai.android.files.util.viewModels
import java.io.IOException

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

class FilePropertiesBasicTabFragment : FilePropertiesTabFragment() {
    private val viewModel by viewModels<FilePropertiesFileViewModel>({ requireParentFragment() })

    private var contentJob: Job? = null

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        viewModel.fileLiveData.observe(viewLifecycleOwner) { onFileChanged(it) }
    }

    override fun refresh() {
        viewModel.reload()
    }

    private fun onFileChanged(stateful: Stateful<FileItem>) {
        contentJob?.cancel()
        contentJob = null
        bindView(stateful) { file ->
            // 第245批：短名时标题已完整显名可省名称行（长名保留全名防标题截尾丢字），见 FilePropertiesText.shouldOmitNameRow
            val dialogTitleName = (parentFragment as? FilePropertiesDialogFragment)?.titleNameText
            if (!FilePropertiesText.shouldOmitNameRow(dialogTitleName, file.name)) {
                addItemView(R.string.file_properties_basic_name, file.name)
            }
            val path = file.path
            if (path.isArchivePath) {
                val archiveFile = path.archiveFile
                val archiveFileFull535 = archiveFile.toUserFriendlyString()
                addItemView(
                    R.string.file_properties_basic_archive_file, FilePropertiesText.middleTruncate449(archiveFileFull535, FilePropertiesText.DETAIL_LINE_ONE_MAX_CHARS), fullValue535 = archiveFileFull535
                )
                val attributes = file.attributes as ArchiveFileAttributes
                addItemView(R.string.file_properties_basic_archive_entry, FilePropertiesText.middleTruncate449(attributes.entryName(), FilePropertiesText.DETAIL_LINE_ONE_MAX_CHARS), fullValue535 = attributes.entryName())
            } else {
                val parentPath = path.parent
                if (parentPath != null) {
                    val parentDisplay427 = FilePropertiesText.parentDisplay427(parentPath.toString())
                    if (parentDisplay427.isNotEmpty()) {
                        addItemView(
                            R.string.file_properties_basic_parent_directory, parentDisplay427, fullValue535 = parentPath.toString()
                        )
                    }
                }
            }
            addItemView(R.string.file_properties_basic_type, getTypeText(file))
            val symbolicLinkTarget = file.symbolicLinkTarget
            if (symbolicLinkTarget != null) {
                addItemView(R.string.file_properties_basic_symbolic_link_target, FilePropertiesText.middleTruncate449(symbolicLinkTarget, FilePropertiesText.DETAIL_LINE_ONE_MAX_CHARS), fullValue535 = symbolicLinkTarget)
            }
            if (file.attributes.isDirectory) {
                val textView = addItemView(
                    R.string.file_properties_basic_contents, getDirectoryContentsText(0, 0, 0, false)
                )
                contentJob = viewLifecycleOwner.lifecycleScope.launch {
                    getDirectoryContents(
                        path,
                        GET_DIRECTORY_CONTENTS_INTERVAL_MILLIS
                    ) { (count, size, failed, done) -> textView.text = getDirectoryContentsText(count, size, failed, done) }
                }
            } else {
                addItemView(R.string.file_properties_basic_size, getSizeText(file))
            }
            val lastModificationTime = file.attributes.lastModifiedTime().toInstant().formatLong()
            addItemView(R.string.file_properties_basic_last_modification_time, lastModificationTime)
        }
    }

    private fun getTypeText(file: FileItem): String {
        // 第245批：普通类型行走去重纯逻辑（类型名与扩展名/MIME 重叠时只显一份），链接行保持既有链接格式不变
        if (file.attributesNoFollowLinks.isSymbolicLink && !file.isSymbolicLinkBroken) {
            return getString(
                R.string.file_properties_basic_type_symbolic_link_format,
                file.getMimeTypeName(requireContext()), file.mimeType.value
            )
        }
        return FilePropertiesText.typeLine(
            file.getMimeTypeName(requireContext()), file.mimeType.value, file.extension
        )
    }

    private suspend fun getDirectoryContents(
        directory: Path,
        intervalMillis: Long,
        listener: (Quadruple<Int, Long, Int, Boolean>) -> Unit
    ) {
        withContext(Dispatchers.IO) {
            var count = 0
            var size = 0L
            var failedCount = 0
            fun notifyListener(done: Boolean = false) {
                // kotlinc: Suspension functions can be called only within coroutine body
                //withContext(Dispatchers.Main.immediate) {
                // We need to keep our job alive to know if it has been canceled before notifying
                // our listener on main thread.
                //mainExecutor.execute {
                runBlocking(Dispatchers.Main.immediate) {
                    if (this@withContext.isActive) {
                        listener(Quadruple(count, size, failedCount, done))
                    }
                }
            }
            Files.walkFileTree(directory, object : FileVisitor<Path> {
                private var lastTimeMillis = System.currentTimeMillis()

                override fun preVisitDirectory(
                    directory: Path,
                    attributes: BasicFileAttributes
                ): FileVisitResult = visit(directory, attributes, null)

                override fun visitFile(
                    file: Path,
                    attributes: BasicFileAttributes
                ): FileVisitResult = visit(file, attributes, null)

                override fun visitFileFailed(
                    file: Path,
                    exception: IOException
                ): FileVisitResult = visit(file, null, exception)

                override fun postVisitDirectory(
                    directory: Path,
                    exception: IOException?
                ): FileVisitResult = visit(null, null, exception)

                private fun visit(
                    path: Path?,
                    attributes: BasicFileAttributes?,
                    exception: IOException?
                ): FileVisitResult {
                    if (!isActive) {
                        return FileVisitResult.TERMINATE
                    }
                    if (path == directory) {
                        return FileVisitResult.CONTINUE
                    }
                    if (exception != null) {
                        failedCount++
                    }
                    // A failed entry has no reliable attributes; do not count it as contents.
                    if (FilePropertiesText.countsAsContents(exception != null)) {
                        path?.let { ++count }
                        // Directory sizes are platform dependent and would inflate contents; only files count toward size.
                        if (attributes != null && !attributes.isDirectory) {
                            size = FilePropertiesText.saturatingAdd(size, FilePropertiesText.folderFileSizeContribution(attributes.isDirectory, attributes.size()))
                        }
                    }
                    val currentTimeMillis = System.currentTimeMillis()
                    if (currentTimeMillis >= lastTimeMillis + intervalMillis) {
                        notifyListener()
                        lastTimeMillis = currentTimeMillis
                    }
                    return FileVisitResult.CONTINUE
                }
            })
            notifyListener(true)
        }
    }

    private fun getDirectoryContentsText(count: Int, size: Long, failedCount: Int = 0, completed: Boolean = true): String =
        if (FilePropertiesText.contentsKind507(count, size, failedCount, completed) == FilePropertiesText.ContentsKind507.COUNTING_EMPTY) {
            getString(R.string.loading)
        } else if (FilePropertiesText.contentsKind507(count, size, failedCount, completed) == FilePropertiesText.ContentsKind507.EMPTY) {
            getString(R.string.empty)
        } else {
            // 第145批：文件夹总量大小走与占用分析同源的 FilePropertiesText 口径（原走 FileSize.formatHumanReadable
            // 与列表页单个文件大小同源、与占用分析总量异源，同一文件夹两处显示不一致）；计数本体（walkFileTree
            // 含子目录与文件、符号链接目标跟随走 BasicFileAttributes.size）与占用分析的链接不跟随快照口径不同，
            // 属性页为「当前树实时汇总」语义，不在此统一遍历策略，仅收紧大小格式化与空夹文案范围。
            val sizeText = FilePropertiesText.folderSizeText(size)
            val baseText = getQuantityString(
                R.plurals.file_properties_basic_contents_format, count, count, sizeText
            )
            baseText + FilePropertiesText.failedNote(failedCount)
        }

    private fun getSizeText(file: FileItem): String {
        val size = file.attributes.fileSize
        val context = requireContext()
        // 第 106 批：>900B 只显示人读值（原「1.24 MB (1,300,000 bytes)」信息重复）；<=900B 显示精确字节不带括号重复
        return if (size.isHumanReadableInBytes) {
            size.formatInBytes(context)
        } else {
            size.formatHumanReadable(context)
        }
    }

    companion object {
        private const val GET_DIRECTORY_CONTENTS_INTERVAL_MILLIS = 200L
    }
}
