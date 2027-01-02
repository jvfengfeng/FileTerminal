/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filelist

import android.text.TextUtils
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import coil.dispose
import coil.load
import java8.nio.file.Path
import me.zhanghai.android.fastscroll.PopupTextProvider
import me.zhanghai.android.files.R
import me.zhanghai.android.files.coil.AppIconPackageName
import me.zhanghai.android.files.compat.foregroundCompat
import android.content.res.ColorStateList
import me.zhanghai.android.files.compat.getDrawableCompat
import me.zhanghai.android.files.util.getColorByAttr
import me.zhanghai.android.files.compat.isSingleLineCompat
import me.zhanghai.android.files.databinding.FileItemGridBinding
import me.zhanghai.android.files.databinding.FileItemListBinding
import me.zhanghai.android.files.file.FileItem
import me.zhanghai.android.files.file.fileSize
import me.zhanghai.android.files.file.formatShort
import me.zhanghai.android.files.file.iconRes
import me.zhanghai.android.files.file.isApk
import me.zhanghai.android.files.file.isAudio
import me.zhanghai.android.files.file.isImage
import me.zhanghai.android.files.file.isVideo
import me.zhanghai.android.files.provider.archive.ArchiveLimits
import me.zhanghai.android.files.provider.archive.isArchivePath
import me.zhanghai.android.files.provider.common.isEncrypted
import me.zhanghai.android.files.library.mediaLibraryTypeOf
import me.zhanghai.android.files.provider.linux.isLinuxPath
import me.zhanghai.android.files.reader.MangaBooks
import me.zhanghai.android.files.settings.Settings
import me.zhanghai.android.files.ui.AnimatedListAdapter
import me.zhanghai.android.files.ui.CheckableForegroundLinearLayout
import me.zhanghai.android.files.ui.CheckableItemBackground
import me.zhanghai.android.files.util.isMaterial3Theme
import me.zhanghai.android.files.util.layoutInflater
import me.zhanghai.android.files.util.valueCompat
import java.nio.charset.StandardCharsets
import java.util.Locale

class FileListAdapter(
    private val listener: Listener
) : AnimatedListAdapter<FileItem, FileListAdapter.ViewHolder>(CALLBACK), PopupTextProvider {
    private var isSearching = false

    private lateinit var _viewType: FileViewType
    var viewType: FileViewType
        get() = _viewType
        set(value) {
            _viewType = value
            if (!isSearching) {
                super.replace(list, true)
            }
        }

    private lateinit var _sortOptions: FileSortOptions
    var sortOptions: FileSortOptions
        get() = _sortOptions
        set(value) {
            _sortOptions = value
            // 第 156 批：搜索态也按新排序重排（原跳过重排致快滚头按新排序取值与实际遍历序文不对题）
            val sortedList = sortWithPrecomputedKeys(list, value)
            super.replace(sortedList, true)
            rebuildFilePositionMap()
        }

    var pickOptions: PickOptions? = null
        set(value) {
            field = value
            notifyItemRangeChanged(0, itemCount, PAYLOAD_STATE_CHANGED)
        }

    private val selectedFiles = fileItemSetOf()

    private val filePositionMap = mutableMapOf<Path, Int>()

    private lateinit var _nameEllipsize: TextUtils.TruncateAt
    var nameEllipsize: TextUtils.TruncateAt
        get() = _nameEllipsize
        set(value) {
            _nameEllipsize = value
            notifyItemRangeChanged(0, itemCount, PAYLOAD_STATE_CHANGED)
        }

    fun replaceSelectedFiles(files: FileItemSet) {
        val changedFiles = fileItemSetOf()
        val iterator = selectedFiles.iterator()
        while (iterator.hasNext()) {
            val file = iterator.next()
            if (file !in files) {
                iterator.remove()
                changedFiles.add(file)
            }
        }
        for (file in files) {
            if (file !in selectedFiles) {
                selectedFiles.add(file)
                changedFiles.add(file)
            }
        }
        for (file in changedFiles) {
            val position = filePositionMap[file.path]
            position?.let { notifyItemChanged(it, PAYLOAD_STATE_CHANGED) }
        }
    }

    private fun selectFile(file: FileItem) {
        if (!isFileSelectable(file)) {
            return
        }
        val selected = file in selectedFiles
        val pickOptions = pickOptions
        if (!selected && pickOptions != null && !pickOptions.allowMultiple) {
            listener.clearSelectedFiles()
        }
        listener.selectFile(file, !selected)
    }

    fun selectAllFiles() {
        val files = fileItemSetOf()
        for (index in 0..<itemCount) {
            val file = getItem(index)
            if (isFileSelectable(file)) {
                files.add(file)
            }
        }
        listener.selectFiles(files, true)
    }

    private fun isFileSelectable(file: FileItem): Boolean {
        val pickOptions = pickOptions ?: return true
        return if (pickOptions.pickDirectory) {
            file.attributes.isDirectory
        } else {
            !file.attributes.isDirectory && pickOptions.mimeTypes.any { it.match(file.mimeType) }
        }
    }

    override fun clear() {
        super.clear()

        rebuildFilePositionMap()
    }

    @Deprecated("", ReplaceWith("replaceListAndSearching(list, searching)"))
    override fun replace(list: List<FileItem>, clear: Boolean) {
        throw UnsupportedOperationException()
    }

    fun replaceListAndIsSearching(list: List<FileItem>, isSearching: Boolean) {
        val clear = this.isSearching != isSearching
        this.isSearching = isSearching
        val sortedList = sortWithPrecomputedKeys(list, sortOptions)
        super.replace(sortedList, clear)
        rebuildFilePositionMap()
    }

    // 第 160 批：大列表排序键预计算（阈值见 LargeDirSortRules），小列表沿用原 comparator 直排保口径。
    // 与 FileSortOptions.createComparator 逐级等价：先目录位（可选）、再主键（可选）、再名称链、
    // 最后路径文本兜底；降序与目录优先的反转口径与原整链反转一致。键在排序前一次预取。
    private fun sortWithPrecomputedKeys(list: List<FileItem>, options: FileSortOptions): List<FileItem> {
        if (!LargeDirSortRules.usePrecomputedKeys(list.size)) {
            return list.sortedWith(options.createComparator())
        }
        val descending = options.order == FileSortOptions.Order.DESCENDING
        val decorated = list.map { item ->
            val unimportantRank = if (LargeDirSortRules.isUnimportantName(item.name)) 1 else 0
            val directoryRank = if (item.attributes.isDirectory) 0 else 1
            val pathText = item.path.toString()
            // 第201批：名称键文本取比较器字节串而非 CollationKey 的源字符串（其 toString 为源名原文，与小列表所用 compareTo 键序不一致）
            val nameKeyText = String(item.nameCollationKey.toByteArray(), StandardCharsets.ISO_8859_1)
            val primaryValue = when (options.by) {
                FileSortOptions.By.NAME -> nameKeyText
                FileSortOptions.By.TYPE -> FileSortOptions.typeSortKey(item.extension.lowercase(Locale.ROOT))
                FileSortOptions.By.SIZE -> item.attributes.size().toString().padStart(20, '0')
                FileSortOptions.By.LAST_MODIFIED -> me.zhanghai.android.files.library.DateBoundRules.sortKeyText(item.attributes.lastModifiedTime().toMillis())
            }
            val secondaryKey = LargeDirSortRules.buildKey(unimportantRank == 1, directoryRank == 0, pathText)
            Triple(item, primaryValue, Pair(nameKeyText, secondaryKey))
        }
        val sortedDecorated = decorated.sortedWith { a, b ->
            var result = 0
            val aKey = a.third.second
            val bKey = b.third.second
            if (options.isDirectoriesFirst && aKey.isDirectoryRank != bKey.isDirectoryRank) {
                // 目录优先位在原整链反转之外（先反转后前置目录比较器），不随降序翻转
                result = aKey.isDirectoryRank - bKey.isDirectoryRank
            } else {
                val primaryCmp = a.second.compareTo(b.second)
                val nameCmp = a.third.first.compareTo(b.third.first)
                if (options.by == FileSortOptions.By.NAME) {
                    val nameOrderCmp = if (aKey.unimportantRank != bKey.unimportantRank) {
                        aKey.unimportantRank - bKey.unimportantRank
                    } else {
                        nameCmp
                    }
                    result = if (nameOrderCmp != 0) {
                        LargeDirSortRules.applyOrder(nameOrderCmp, descending)
                    } else {
                        LargeDirSortRules.applyOrder(aKey.pathText.compareTo(bKey.pathText), descending)
                    }
                } else if (primaryCmp != 0) {
                    result = LargeDirSortRules.applyOrder(primaryCmp, descending)
                } else if (aKey.unimportantRank != bKey.unimportantRank) {
                    result = LargeDirSortRules.applyOrder(aKey.unimportantRank - bKey.unimportantRank, descending)
                } else if (nameCmp != 0) {
                    result = LargeDirSortRules.applyOrder(nameCmp, descending)
                } else {
                    result = LargeDirSortRules.applyOrder(aKey.pathText.compareTo(bKey.pathText), descending)
                }
            }
            result
        }
        return sortedDecorated.map { it.first }
    }

    private fun rebuildFilePositionMap() {
        filePositionMap.clear()
        for (index in 0..<itemCount) {
            val file = getItem(index)
            filePositionMap[file.path] = index
        }
    }

    override fun getItemViewType(position: Int): Int = viewType.ordinal

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val viewType = FileViewType.entries[viewType]
        val inflater = parent.context.layoutInflater
        val holder = when (viewType) {
            FileViewType.LIST -> ViewHolder(FileItemListBinding.inflate(inflater, parent, false))
            FileViewType.GRID -> ViewHolder(FileItemGridBinding.inflate(inflater, parent, false))
        }
        return holder.apply {
            itemLayout.apply {
                val context = context
                val isMaterial3Theme = context.isMaterial3Theme
                if (viewType == FileViewType.GRID && isMaterial3Theme) {
                    foregroundCompat =
                        context.getDrawableCompat(R.drawable.file_item_grid_foreground_material3)
                }
                background = if (viewType == FileViewType.GRID && isMaterial3Theme) {
                    CheckableItemBackground.create(4f, 12f, context)
                } else {
                    CheckableItemBackground.create(0f, 0f, context)
                }
            }
            thumbnailOutlineView?.apply {
                val context = context
                if (context.isMaterial3Theme) {
                    background = context.getDrawableCompat(
                        R.drawable.file_item_grid_thumbnail_outline_material3
                    )
                }
            }
            popupMenu = PopupMenu(menuButton.context, menuButton)
                .apply { inflate(R.menu.file_item) }
            menuButton.setOnClickListener { popupMenu.show() }
        }
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        throw UnsupportedOperationException()
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int, payloads: List<Any>) {
        val file = getItem(position)
        val isDirectory = file.attributes.isDirectory
        val isEnabled = isFileSelectable(file) || isDirectory
        holder.itemLayout.isEnabled = isEnabled
        holder.menuButton.isEnabled = isEnabled
        val menu = holder.popupMenu.menu
        val path = file.path
        val hasPickOptions = pickOptions != null
        val isReadOnly = path.fileSystem.isReadOnly
        menu.findItem(R.id.action_cut).isVisible = !hasPickOptions && !isReadOnly
        menu.findItem(R.id.action_copy).isVisible = !hasPickOptions
        val checked = file in selectedFiles
        holder.itemLayout.isChecked = checked
        holder.nameText.apply {
            if (isSingleLineCompat) {
                val nameEllipsize = nameEllipsize
                ellipsize = nameEllipsize
                isSelected = nameEllipsize == TextUtils.TruncateAt.MARQUEE
            }
        }
        if (payloads.isNotEmpty()) {
            return
        }
        bindViewHolderAnimation(holder)
        holder.itemLayout.apply {
            setOnClickListener {
                if (selectedFiles.isEmpty()) {
                    listener.openFile(file)
                } else {
                    selectFile(file)
                }
            }
            setOnLongClickListener {
                if (selectedFiles.isEmpty()) {
                    selectFile(file)
                } else {
                    listener.openFile(file)
                }
                true
            }
        }
        holder.iconLayout.setOnClickListener { selectFile(file) }
        val iconRes = file.mimeType.iconRes
        holder.iconImage.apply {
            isVisible = true
            setImageResource(iconRes)
        }
        holder.directoryThumbnailImage?.isVisible = isDirectory
        holder.thumbnailOutlineView?.isVisible = !isDirectory
        val supportsThumbnail = file.supportsThumbnail
        val shouldLoadThumbnailIcon = supportsThumbnail && holder.thumbnailIconImage != null &&
            file.mimeType.isApk
        val attributes = file.attributes
        holder.thumbnailIconImage?.apply {
            dispose()
            isVisible = !isDirectory
            setImageResource(iconRes)
            if (shouldLoadThumbnailIcon) {
                load(path to attributes)
            }
        }
        holder.thumbnailImage.apply {
            dispose()
            setImageDrawable(null)
            val shouldLoadThumbnail = supportsThumbnail && !shouldLoadThumbnailIcon
            isVisible = shouldLoadThumbnail
            if (shouldLoadThumbnail) {
                load(path to attributes) {
                    listener { _, _ ->
                        val iconImage = holder.thumbnailIconImage ?: holder.iconImage
                        iconImage.isVisible = false
                    }
                }
            }
        }
        holder.appIconBadgeImage.apply {
            dispose()
            setImageDrawable(null)
            val appDirectoryPackageName = file.appDirectoryPackageName
            val hasAppIconBadge = appDirectoryPackageName != null
            isVisible = hasAppIconBadge
            if (hasAppIconBadge) {
                load(AppIconPackageName(appDirectoryPackageName!!))
            }
        }
        holder.badgeImage.apply {
            val badgeIconRes = if (file.attributesNoFollowLinks.isSymbolicLink) {
                if (file.isSymbolicLinkBroken) {
                    R.drawable.error_badge_icon_18dp
                } else {
                    R.drawable.symbolic_link_badge_icon_18dp
                }
            } else if (file.attributesNoFollowLinks.isEncrypted()) {
                R.drawable.encrypted_badge_icon_18dp
            } else {
                null
            }
            val hasBadge = badgeIconRes != null
            // 第391批：徽章图标加无障碍状态描述（锁形与断链仅靠小图屏幕阅读器不可读），选图口径不变、无徽章回空串
            contentDescription = ArchiveLimits.badgeStateDescription391(isDirectory, file.attributesNoFollowLinks.isSymbolicLink && file.isSymbolicLinkBroken, file.attributesNoFollowLinks.isSymbolicLink, file.attributesNoFollowLinks.isEncrypted()).ifEmpty { null }
            isVisible = hasBadge
            if (hasBadge) {
                setImageResource(badgeIconRes!!)
            } else {
                setImageDrawable(null)
            }
        }
        // 第243批：归档条目名只显末段（全相对路径行内截断不可读），普通路径原名不变
        holder.nameText.text = if (path.isArchivePath) ArchiveLimits.displayListEntryName338(file.name) else file.name
        var baseDesc542: String? = null
        holder.descriptionText?.text = run {
            val descContext419 = holder.descriptionText!!.context
            val lastMod419 = attributes.lastModifiedTime().toInstant().formatShort(descContext419)
            val size419 = attributes.fileSize.formatHumanReadable(descContext419)
            val sep419 = descContext419.getString(R.string.file_item_description_separator)
            val desc419 = FileItemDescription.gridDescription419(isDirectory, path.isArchivePath, attributes.isEncrypted(), lastMod419, size419, sep419)
            baseDesc542 = desc419
            // 第502批：搜索结果（跨目录命中）副行前置所属目录——同名不同目录可分辨（长路径保尾截断、根目录直属不带前缀）；非搜索浏览目录为空串与旧口径一致
            val searchedDesc502 = if (isSearching) SearchFilter.searchResultDescription502(path.parent?.toString(), desc419, sep419) else desc419
            if (searchedDesc502.isEmpty()) null else searchedDesc502
        }
        // 第542批：搜索结果行名读屏——长名行内省略只剩可见尾时补完整文件名+完整父路径+基础副行整句
        // 第583批：非搜索归档行补完整名与目录种类读屏（纯逻辑 ArchiveLimits.archiveRowNameContentDescription583，
        // 短文件行与非归档行回空串保持既有，搜索行仍走 542 整句优先）
        holder.nameText.contentDescription = if (isSearching) SearchFilter.searchHitRowContentDescription542(file.name, path.parent?.toString(), baseDesc542).ifEmpty { null } else ArchiveLimits.archiveRowNameContentDescription583(file.name, holder.nameText.text?.toString(), path.isArchivePath, isDirectory, baseDesc542).ifEmpty { null }
        holder.typeBadgeImage?.apply {
            val isVideo419 = file.mimeType.isVideo
            val isImage419 = file.mimeType.isImage
            val isAudio419 = file.mimeType.isAudio
            val showType419 = FileItemDescription.shouldShowTypeBadge419(isDirectory, isImage419, isVideo419, isAudio419, supportsThumbnail)
            isVisible = showType419
            if (showType419) {
                val kind419 = FileItemDescription.typeBadgeDrawable419(isVideo419, isImage419, isAudio419)
                setImageResource(when (kind419) {
                    "video" -> R.drawable.file_item_type_video_badge
                    "image" -> R.drawable.file_item_type_image_badge
                    else -> R.drawable.file_item_type_audio_badge
                })
                contentDescription = when (kind419) {
                    "video" -> "视频文件"
                    "image" -> "图片文件"
                    else -> "音频文件"
                }
            } else {
                setImageDrawable(null)
            }
        }
        val isArchivePath = path.isArchivePath
        // 第243批：归档内条目的 action_copy 已改题为提取，与 action_extract 同走复制粘贴解压路径双入口重复，
        // 归档内隐藏 action_copy 只留 action_extract 一处提取入口；归档外文件本体 action_extract 仍是解压本归档的入口，两者不冲突
        menu.findItem(R.id.action_copy).isVisible = !isArchivePath
        menu.findItem(R.id.action_copy)
            .setTitle(R.string.copy)
        menu.findItem(R.id.action_delete).isVisible = !isReadOnly
        // 第389批：单项长按菜单删除项图标染主题 error 色与普通项区分，长文案由系统菜单单行省略承载
        menu.findItem(R.id.action_delete).icon = holder.itemLayout.context.getDrawableCompat(R.drawable.delete_icon_control_normal_24dp).apply {
            if (FileListDisplayRules.isDangerousAction389(R.id.action_delete, R.id.action_delete)) {
                setTintList(ColorStateList.valueOf(holder.itemLayout.context.getColorByAttr(com.google.android.material.R.attr.colorError)))
            }
        }
        menu.findItem(R.id.action_rename).isVisible = !isReadOnly
        // 第243批：归档内条目（含嵌套归档条目）一律可见提取入口（提取到当前归档目录/上级粘贴路径），
        // 隐藏同义的 action_copy 提取替题后，只留此一处提取入口（原仅归档文件本体显示，归档内普通条目靠改题复制达成提取易混）
        menu.findItem(R.id.action_extract).isVisible = isArchivePath || file.isArchiveFile
        menu.findItem(R.id.action_archive).isVisible = !isArchivePath
        menu.findItem(R.id.action_zip).isVisible = !isReadOnly && !isArchivePath && path.isLinuxPath
        menu.findItem(R.id.action_add_bookmark).isVisible = isDirectory
        // 第348批：建快捷方式在归档内部路径经第161批运行期守门拒绝并提示，与同菜单压缩加密隐藏口径不一致（显项点后才拒）；改菜单层直接隐藏，运行期守门保留兜底
        menu.findItem(R.id.action_create_shortcut).isVisible = !isArchivePath && path.isLinuxPath
        menu.findItem(R.id.action_encrypt).isVisible =
            !isReadOnly && !isArchivePath && path.isLinuxPath
        menu.findItem(R.id.action_manga).isVisible =
            !isReadOnly && path.isLinuxPath && !isArchivePath &&
                (isDirectory || MangaBooks.isMangaFile(file.name))
        menu.findItem(R.id.action_add_library).isVisible =
            !isDirectory && !isReadOnly && !isArchivePath && path.isLinuxPath &&
                mediaLibraryTypeOf(file.name, file.mimeType.value) != null
        menu.findItem(R.id.action_hash_check).isVisible =
            !isDirectory && !isArchivePath && path.isLinuxPath
        menu.findItem(R.id.action_folder_usage).isVisible =
            isDirectory && !isArchivePath && path.isLinuxPath
        holder.popupMenu.setOnMenuItemClickListener {
            when (it.itemId) {
                R.id.action_open_with -> {
                    listener.openFileWith(file)
                    true
                }
                R.id.action_cut -> {
                    listener.cutFile(file)
                    true
                }
                R.id.action_copy -> {
                    listener.copyFile(file)
                    true
                }
                R.id.action_delete -> {
                    listener.confirmDeleteFile(file)
                    true
                }
                R.id.action_rename -> {
                    listener.showRenameFileDialog(file)
                    true
                }
                R.id.action_extract -> {
                    listener.extractFile(file)
                    true
                }
                R.id.action_archive -> {
                    listener.showCreateArchiveDialog(file)
                    true
                }
                R.id.action_zip -> {
                    listener.showCreateZipDialog(file)
                    true
                }
                R.id.action_add_library -> {
                    listener.addToLibrary(file)
                    true
                }
                R.id.action_manga -> {
                    listener.openManga(file)
                    true
                }
                R.id.action_encrypt -> {
                    listener.encryptFile(file)
                    true
                }
                R.id.action_share -> {
                    listener.shareFile(file)
                    true
                }
                R.id.action_copy_path -> {
                    listener.copyPath(file)
                    true
                }
                R.id.action_add_bookmark -> {
                    listener.addBookmark(file)
                    true
                }
                R.id.action_create_shortcut -> {
                    listener.createShortcut(file)
                    true
                }
                R.id.action_properties -> {
                    listener.showPropertiesDialog(file)
                    true
                }
                R.id.action_hash_check -> {
                    listener.showHashCheckDialog(file)
                    true
                }
                R.id.action_folder_usage -> {
                    listener.showFolderUsageDialog(file)
                    true
                }
                else -> false
            }
        }
    }

    override fun getPopupText(view: View, position: Int): CharSequence {
        val file = getItem(position)
        return when (sortOptions.by) {
            FileSortOptions.By.NAME -> me.zhanghai.android.files.library.ResponsiveLayout.popupTextForName(file.name)
            FileSortOptions.By.TYPE -> file.extension.uppercase(Locale.ROOT)
            FileSortOptions.By.SIZE -> file.attributes.fileSize.formatHumanReadable(view.context)
            FileSortOptions.By.LAST_MODIFIED ->
                file.attributes.lastModifiedTime().toInstant().formatShort(view.context)
        }
    }

    override val isAnimationEnabled: Boolean
        get() = Settings.FILE_LIST_ANIMATION.valueCompat

    companion object {
        private val PAYLOAD_STATE_CHANGED = Any()

        private val CALLBACK = object : DiffUtil.ItemCallback<FileItem>() {
            override fun areItemsTheSame(oldItem: FileItem, newItem: FileItem): Boolean =
                oldItem.path == newItem.path

            override fun areContentsTheSame(oldItem: FileItem, newItem: FileItem): Boolean =
                oldItem == newItem
        }
    }

    class ViewHolder private constructor(
        root: View,
        val itemLayout: CheckableForegroundLinearLayout,
        val iconLayout: View,
        val iconImage: ImageView,
        val directoryThumbnailImage: ImageView?,
        val thumbnailOutlineView: View?,
        val thumbnailIconImage: ImageView?,
        val thumbnailImage: ImageView,
        val appIconBadgeImage: ImageView,
        val badgeImage: ImageView,
        val typeBadgeImage: ImageView?,
        val nameText: TextView,
        val descriptionText: TextView?,
        val menuButton: ImageButton
    ) : RecyclerView.ViewHolder(root) {
        constructor(binding: FileItemListBinding) : this(
            binding.root,
            binding.itemLayout,
            binding.iconLayout,
            binding.iconImage,
            null,
            null,
            null,
            binding.thumbnailImage,
            binding.appIconBadgeImage,
            binding.badgeImage,
            null,
            binding.nameText,
            binding.descriptionText,
            binding.menuButton
        )

        constructor(binding: FileItemGridBinding) : this(
            binding.root,
            binding.itemLayout,
            binding.iconLayout,
            binding.iconImage,
            binding.directoryThumbnailImage,
            binding.thumbnailOutlineView,
            binding.thumbnailIconImage,
            binding.thumbnailImage,
            binding.appIconBadgeImage,
            binding.badgeImage,
            binding.typeBadgeImage,
            binding.nameText,
            binding.descriptionText,
            binding.menuButton
        )

        lateinit var popupMenu: PopupMenu
    }

    interface Listener {
        fun clearSelectedFiles()
        fun selectFile(file: FileItem, selected: Boolean)
        fun selectFiles(files: FileItemSet, selected: Boolean)
        fun openFile(file: FileItem)
        fun openFileWith(file: FileItem)
        fun cutFile(file: FileItem)
        fun copyFile(file: FileItem)
        fun confirmDeleteFile(file: FileItem)
        fun showRenameFileDialog(file: FileItem)
        fun extractFile(file: FileItem)
        fun showCreateArchiveDialog(file: FileItem)
        fun showCreateZipDialog(file: FileItem)
        fun shareFile(file: FileItem)
        fun encryptFile(file: FileItem)
        fun openManga(file: FileItem)
        fun addToLibrary(file: FileItem)
        fun copyPath(file: FileItem)
        fun addBookmark(file: FileItem)
        fun createShortcut(file: FileItem)
        fun showPropertiesDialog(file: FileItem)
        fun showHashCheckDialog(file: FileItem)
        fun showFolderUsageDialog(file: FileItem)
    }
}
