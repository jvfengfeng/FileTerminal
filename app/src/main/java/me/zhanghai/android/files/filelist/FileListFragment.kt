/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filelist

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.view.GravityCompat
import androidx.core.view.MenuItemCompat
import androidx.core.view.updatePaddingRelative
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.leinardi.android.speeddial.SpeedDialView
import java8.nio.file.Path
import java8.nio.file.Paths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import me.zhanghai.android.files.R
import me.zhanghai.android.files.app.application
import me.zhanghai.android.files.app.clipboardManager
import me.zhanghai.android.files.compat.checkSelfPermissionCompat
import android.content.res.ColorStateList
import me.zhanghai.android.files.compat.setGroupDividerEnabledCompat
import me.zhanghai.android.files.compat.getDrawableCompat
import me.zhanghai.android.files.util.getColorByAttr
import me.zhanghai.android.files.databinding.FileListFragmentAppBarIncludeBinding
import me.zhanghai.android.files.databinding.FileListFragmentBinding
import me.zhanghai.android.files.databinding.FileListFragmentBottomBarIncludeBinding
import me.zhanghai.android.files.databinding.FileListFragmentContentIncludeBinding
import me.zhanghai.android.files.databinding.FileListFragmentIncludeBinding
import me.zhanghai.android.files.databinding.FileListFragmentSpeedDialIncludeBinding
import me.zhanghai.android.files.file.FileItem
import me.zhanghai.android.files.file.MimeType
import me.zhanghai.android.files.file.OpenRouteRules191
import me.zhanghai.android.files.file.asMimeTypeOrNull
import me.zhanghai.android.files.file.fileProviderUri
import me.zhanghai.android.files.file.intentType
import me.zhanghai.android.files.file.isApk
import me.zhanghai.android.files.file.isAudio
import me.zhanghai.android.files.file.isImage
import me.zhanghai.android.files.file.isPdf
import me.zhanghai.android.files.filejob.FileJobService
import me.zhanghai.android.files.filelist.FileSortOptions.By
import me.zhanghai.android.files.filelist.FileSortOptions.Order
import me.zhanghai.android.files.filelist.RestoreStateRules
import me.zhanghai.android.files.fileproperties.FilePropertiesDialogFragment
import me.zhanghai.android.files.navigation.BookmarkDirectories
import me.zhanghai.android.files.navigation.BookmarkDirectory
import me.zhanghai.android.files.navigation.BookmarkEntryRules
import me.zhanghai.android.files.navigation.NavigationFragment
import me.zhanghai.android.files.navigation.NavigationRootMapLiveData
import me.zhanghai.android.files.provider.archive.createArchiveRootPath
import me.zhanghai.android.files.provider.archive.isArchivePath
import me.zhanghai.android.files.provider.archive.ArchiveLimits
import me.zhanghai.android.files.provider.common.exists
import me.zhanghai.android.files.provider.linux.isLinuxPath
import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.library.ErrorMessageRules
import me.zhanghai.android.files.ui.media.BatchRenameDialog
import me.zhanghai.android.files.ui.media.FileHashDialog
import me.zhanghai.android.files.ui.media.FolderUsageDialog
import me.zhanghai.android.files.ui.media.MediaLibraryActivity
import me.zhanghai.android.files.library.mediaLibraryTypeOf
import me.zhanghai.android.files.reader.BookLoader
import me.zhanghai.android.files.reader.MangaBooks
import me.zhanghai.android.files.ui.reader.MangaReaderActivity
import me.zhanghai.android.files.ui.reader.NovelReaderActivity
import me.zhanghai.android.files.ui.reader.PdfReaderActivity
import me.zhanghai.android.files.ui.player.PlayerActivity
import me.zhanghai.android.files.ui.vault.VaultActivity
import me.zhanghai.android.files.vault.SearchKeywordGuard
import me.zhanghai.android.files.vault.VaultManager
import me.zhanghai.android.files.settings.Settings
import me.zhanghai.android.files.terminal.Terminal
import me.zhanghai.android.files.ui.AppBarLayoutExpandHackListener
import me.zhanghai.android.files.ui.CoordinatorAppBarLayout
import me.zhanghai.android.files.ui.DrawerLayoutOnBackPressedCallback
import me.zhanghai.android.files.ui.FixQueryChangeSearchView
import me.zhanghai.android.files.ui.OverlayToolbarActionMode
import me.zhanghai.android.files.ui.PersistentBarLayout
import me.zhanghai.android.files.ui.PersistentBarLayoutToolbarActionMode
import me.zhanghai.android.files.ui.PersistentDrawerLayout
import me.zhanghai.android.files.ui.ScrollingViewOnApplyWindowInsetsListener
import me.zhanghai.android.files.ui.SpeedDialViewOnBackPressedCallback
import me.zhanghai.android.files.ui.ThemedFastScroller
import me.zhanghai.android.files.ui.ToolbarActionMode
import me.zhanghai.android.files.util.DebouncedRunnable
import me.zhanghai.android.files.util.FileNameConflict
import me.zhanghai.android.files.util.Failure
import me.zhanghai.android.files.util.Loading
import me.zhanghai.android.files.util.ParcelableArgs
import me.zhanghai.android.files.util.Stateful
import me.zhanghai.android.files.util.Success
import me.zhanghai.android.files.util.addOnBackPressedCallback
import me.zhanghai.android.files.util.args
import me.zhanghai.android.files.util.checkSelfPermission
import me.zhanghai.android.files.util.copyText
import me.zhanghai.android.files.util.create
import me.zhanghai.android.files.util.createInstallPackageIntent
import me.zhanghai.android.files.util.createIntent
import me.zhanghai.android.files.util.createManageAppAllFilesAccessPermissionIntent
import me.zhanghai.android.files.util.createSendStreamIntent
import me.zhanghai.android.files.util.createViewIntent
import me.zhanghai.android.files.util.extraPath
import me.zhanghai.android.files.util.extraPathList
import me.zhanghai.android.files.util.fadeToVisibilityUnsafe
import me.zhanghai.android.files.util.getDimensionDp
import me.zhanghai.android.files.util.getQuantityString
import me.zhanghai.android.files.util.hasSw600Dp
import me.zhanghai.android.files.util.isOrientationLandscape
import me.zhanghai.android.files.storage.StorageAccessRules
import me.zhanghai.android.files.util.putArgs
import me.zhanghai.android.files.util.showToast
import me.zhanghai.android.files.util.startActivitySafe
import me.zhanghai.android.files.util.supportsExternalStorageManager
import me.zhanghai.android.files.util.takeIfNotEmpty
import me.zhanghai.android.files.util.valueCompat
import me.zhanghai.android.files.util.viewModels
import me.zhanghai.android.files.util.withChooser
import me.zhanghai.android.files.viewer.image.ImageViewerActivity
import me.zhanghai.android.files.viewer.text.TextEditorActivity
import kotlin.math.roundToInt

class FileListFragment : Fragment(), BreadcrumbLayout.Listener, FileListAdapter.Listener,
    OpenApkDialogFragment.Listener, ConfirmDeleteFilesDialogFragment.Listener,
    CreateArchiveDialogFragment.Listener, CreateZipDialogFragment.Listener, RenameFileDialogFragment.Listener,
    CreateFileDialogFragment.Listener, CreateDirectoryDialogFragment.Listener,
    NavigateToPathDialogFragment.Listener, NavigationFragment.Listener,
    ShowRequestAllFilesAccessRationaleDialogFragment.Listener,
    ShowRequestNotificationPermissionRationaleDialogFragment.Listener,
    ShowRequestNotificationPermissionInSettingsRationaleDialogFragment.Listener,
    ShowRequestStoragePermissionRationaleDialogFragment.Listener,
    ShowRequestStoragePermissionInSettingsRationaleDialogFragment.Listener {
    private val requestAllFilesAccessLauncher = registerForActivityResult(
        RequestAllFilesAccessContract(), this::onRequestAllFilesAccessResult
    )
    private val requestStoragePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(), this::onRequestStoragePermissionResult
    )
    private val requestStoragePermissionInSettingsLauncher = registerForActivityResult(
        RequestPermissionInSettingsContract(android.Manifest.permission.WRITE_EXTERNAL_STORAGE),
        this::onRequestStoragePermissionInSettingsResult
    )
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private val requestNotificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(), this::onRequestNotificationPermissionResult
    )
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private val requestNotificationPermissionInSettingsLauncher = registerForActivityResult(
        RequestPermissionInSettingsContract(android.Manifest.permission.POST_NOTIFICATIONS),
        this::onRequestNotificationPermissionInSettingsResult
    )

    private val args by args<Args>()
    private val argsPath by lazy { args.intent.extraPath }

    private val viewModel by viewModels { { FileListViewModel() } }

    private lateinit var binding: Binding

    private lateinit var navigationFragment: NavigationFragment

    private lateinit var menuBinding: MenuBinding
    // 第261批：搜索展开前工具栏标题暂存（展开时标题行收口、收起恢复）
    private var toolbarTitleBeforeSearch: String? = null

    private lateinit var overlayActionMode: ToolbarActionMode

    private lateinit var bottomActionMode: ToolbarActionMode

    private lateinit var layoutManager: GridLayoutManager

    private lateinit var adapter: FileListAdapter

    /** 暗码提交防重：同一次查询在解锁成功前（及启动 VaultActivity 后）只允许提交一次。 */
    private val vaultUnlockInFlight = AtomicBoolean(false)

    private val debouncedSearchRunnable = DebouncedRunnable(Handler(Looper.getMainLooper()), 1000) {
        if (!isResumed || !viewModel.isSearchViewExpanded) {
            return@DebouncedRunnable
        }
        val query = viewModel.searchViewQuery
        // 第123批：纯空格视为无查询，与媒体库/保险箱 trim 口径一致，避免空搜索把空白当文件名去查
        if (SearchKeywordGuard.isBlankQuery(query)) {
            // 第502批：改词为空须退出搜索清旧结果与计数（旧口径直接 return 会让上词结果冒充空词结果展示）
            if (SearchFilter.blankQueryShouldStopSearching502(viewModel.searchState.isSearching, true)) {
                viewModel.stopSearching()
            }
            return@DebouncedRunnable
        }
        viewModel.search(query)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setHasOptionsMenu(true)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View =
        Binding.inflate(inflater, container, false)
            .also { binding = it }
            .root

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        if (savedInstanceState == null) {
            navigationFragment = NavigationFragment()
            childFragmentManager.commit { add(R.id.navigationFragment, navigationFragment) }
        } else {
            navigationFragment = childFragmentManager.findFragmentById(R.id.navigationFragment)
                as NavigationFragment
        }
        navigationFragment.listener = this
        val activity = requireActivity() as AppCompatActivity
        activity.setTitle(R.string.file_list_title)
        activity.setSupportActionBar(binding.toolbar)
        overlayActionMode = OverlayToolbarActionMode(binding.overlayToolbar)
        bottomActionMode = PersistentBarLayoutToolbarActionMode(
            binding.persistentBarLayout, binding.bottomBarLayout, binding.bottomToolbar
        )
        val contentLayoutInitialPaddingBottom = binding.contentLayout.paddingBottom
        binding.appBarLayout.addOnOffsetChangedListener { _, verticalOffset ->
            binding.contentLayout.updatePaddingRelative(
                bottom = contentLayoutInitialPaddingBottom +
                    binding.appBarLayout.totalScrollRange + verticalOffset
            )
        }
        binding.appBarLayout.syncBackgroundColorTo(binding.overlayToolbar)
        binding.breadcrumbLayout.setListener(this)
        if (!(activity.hasSw600Dp && activity.isOrientationLandscape)) {
            binding.swipeRefreshLayout.setProgressViewEndTarget(
                true, binding.swipeRefreshLayout.progressViewEndOffset
            )
        }
        binding.swipeRefreshLayout.setOnRefreshListener { this.refresh() }
        // 第412批：错误区重试钮与工具栏刷新、下拉刷新同走 refresh()，仅失败无文件时显（显隐纯逻辑见 SearchFilter.shouldShowErrorRetry412）
        binding.errorRetryButton.setOnClickListener { this.refresh() }
        layoutManager = GridLayoutManager(activity, 1)
        binding.recyclerView.layoutManager = layoutManager
        adapter = FileListAdapter(this)
        binding.recyclerView.adapter = adapter
        val fastScroller = ThemedFastScroller.create(binding.recyclerView)
        binding.recyclerView.setOnApplyWindowInsetsListener(
            ScrollingViewOnApplyWindowInsetsListener(binding.recyclerView, fastScroller)
        )
        binding.speedDialView.inflate(R.menu.file_list_speed_dial)
        binding.speedDialView.setOnActionSelectedListener {
            when (it.id) {
                R.id.action_create_file -> showCreateFileDialog()
                R.id.action_create_directory -> showCreateDirectoryDialog()
            }
            // Returning false causes the speed dial to close without animation.
            //return false;
            binding.speedDialView.close()
            true
        }

        val viewLifecycleOwner = viewLifecycleOwner
        addOnBackPressedCallback(
            object : OnBackPressedCallback(false) {
                override fun handleOnBackPressed() {
                    // 第306批：系统返回走与菜单返回上级同一入口（先收起搜索框再返回上级），原直调致搜索框展开态与查询残留到上级目录
                    navigateUp()
                }
            }
                .also { callback ->
                    viewModel.breadcrumbLiveData.observe(viewLifecycleOwner) {
                        callback.isEnabled = viewModel.canNavigateUpBreadcrumb
                    }
                }
        )
        addOnBackPressedCallback(overlayActionMode.onBackPressedCallback)
        addOnBackPressedCallback(SpeedDialViewOnBackPressedCallback(binding.speedDialView))
        binding.drawerLayout?.let {
            addOnBackPressedCallback(DrawerLayoutOnBackPressedCallback(it))
        }

        if (!viewModel.hasTrail) {
            var path = argsPath
            val intent = args.intent
            var pickOptions: PickOptions? = null
            when (val action = intent.action ?: Intent.ACTION_VIEW) {
                Intent.ACTION_GET_CONTENT, Intent.ACTION_OPEN_DOCUMENT,
                Intent.ACTION_CREATE_DOCUMENT -> {
                    val readOnly = action == Intent.ACTION_GET_CONTENT
                    val mimeType = intent.type?.asMimeTypeOrNull() ?: MimeType.ANY
                    val extraMimeTypes = intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)
                        ?.mapNotNull { it.asMimeTypeOrNull() }?.takeIfNotEmpty()
                    val mimeTypes = extraMimeTypes ?: listOf(mimeType)
                    val localOnly = intent.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY, false)
                    val allowMultiple = intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)
                    // TODO: Actually support ACTION_CREATE_DOCUMENT.
                    pickOptions = PickOptions(readOnly, false, mimeTypes, localOnly, allowMultiple)
                }
                Intent.ACTION_OPEN_DOCUMENT_TREE -> {
                    val localOnly = intent.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY, false)
                    pickOptions = PickOptions(false, true, emptyList(), localOnly, false)
                }
                ACTION_VIEW_DOWNLOADS ->
                    path = Paths.get(
                        @Suppress("DEPRECATION")
                        Environment.getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_DOWNLOADS
                        ).path
                    )
                Intent.ACTION_VIEW ->
                    if (path != null) {
                        val mimeType = intent.type?.asMimeTypeOrNull()
                        if (mimeType != null && path.isArchiveFile(mimeType)) {
                            path = path.createArchiveRootPath()
                        }
                    }
                else ->
                    if (path != null) {
                        val mimeType = intent.type?.asMimeTypeOrNull()
                        if (mimeType != null && path.isArchiveFile(mimeType)) {
                            path = path.createArchiveRootPath()
                        }
                    }
            }
            // 第 162 批：进程重建后 args 路径可能已不存在（外部删除或移动），resetTo 不存在路径
            // 会落到空目录且面包屑指向失效层级。回落默认目录并保留 pickOptions 语义不变。
            val defaultPath = Settings.FILE_LIST_DEFAULT_DIRECTORY.valueCompat
            if (path == null) {
                path = defaultPath
            } else if (!path.isArchivePath) {
                val pathExists = try { path.exists() } catch (e: Exception) { false }
                val resolvedText = RestoreStateRules.resolveInitialPath(path.toString(), defaultPath.toString(), pathExists)
                if (resolvedText != path.toString()) {
                    path = defaultPath
                }
            }
            viewModel.resetTo(path)
            if (pickOptions != null) {
                viewModel.pickOptions = pickOptions
            }
        }
        viewModel.currentPathLiveData.observe(viewLifecycleOwner) { onCurrentPathChanged(it) }
        viewModel.searchViewExpandedLiveData.observe(viewLifecycleOwner) {
            onSearchViewExpandedChanged(it)
        }
        viewModel.breadcrumbLiveData.observe(viewLifecycleOwner) {
            binding.breadcrumbLayout.setData(it)
            // 第260批：面包屑能返回上级时菜单的返回上级项隐藏，只留面包屑一处入口；不能时保留菜单项为唯一入口
            if (this::menuBinding.isInitialized) {
                menuBinding.navigateUpItem.isVisible = FileListDisplayRules.shouldShowNavigateUpMenuItem(viewModel.canNavigateUpBreadcrumb)
            }
        }
        viewModel.viewTypeLiveData.observe(viewLifecycleOwner) { onViewTypeChanged(it) }
        // Live data only calls observeForever() on its sources when it is active, so we have to
        // make view type live data active first (so that it can load its initial value) before we
        // register another observer that needs to get the view type.
        if (binding.persistentDrawerLayout != null) {
            Settings.FILE_LIST_PERSISTENT_DRAWER_OPEN.observe(viewLifecycleOwner) {
                onPersistentDrawerOpenChanged(it)
            }
        }
        viewModel.sortOptionsLiveData.observe(viewLifecycleOwner) { onSortOptionsChanged(it) }
        viewModel.viewSortPathSpecificLiveData.observe(viewLifecycleOwner) {
            onViewSortPathSpecificChanged(it)
        }
        viewModel.pickOptionsLiveData.observe(viewLifecycleOwner) { onPickOptionsChanged(it) }
        viewModel.selectedFilesLiveData.observe(viewLifecycleOwner) { onSelectedFilesChanged(it) }
        viewModel.pasteStateLiveData.observe(viewLifecycleOwner) { onPasteStateChanged(it) }
        Settings.FILE_NAME_ELLIPSIZE.observe(viewLifecycleOwner) { onFileNameEllipsizeChanged(it) }
        viewModel.fileListLiveData.observe(viewLifecycleOwner) { onFileListChanged(it) }
        viewModel.searchFilterLiveData.observe(viewLifecycleOwner) { onSearchFilterChanged(it) }
        Settings.FILE_LIST_SHOW_HIDDEN_FILES.observe(viewLifecycleOwner) {
            onShowHiddenFilesChanged(it)
        }
    }

    override fun onResume() {
        super.onResume()

        if (!viewModel.isNotificationPermissionRequested) {
            ensureStorageAccess()
        }
        if (!viewModel.isStorageAccessRequested) {
            ensureNotificationPermission()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateOptionsMenu(menu, inflater)

        menuBinding = MenuBinding.inflate(menu, inflater)
        menuBinding.viewSortItem.subMenu!!.setGroupDividerEnabledCompat(true)
        setUpSearchView()
    }

    private fun setUpSearchView() {
        val searchView = menuBinding.searchItem.actionView as FixQueryChangeSearchView
        // MenuItem.OnActionExpandListener.onMenuItemActionExpand() is called before SearchView
        // resets the query.
        searchView.setOnSearchClickListener {
            viewModel.isSearchViewExpanded = true
            searchView.setQuery(viewModel.searchViewQuery, false)
            debouncedSearchRunnable()
        }
        // SearchView.OnCloseListener.onClose() is not always called.
        menuBinding.searchItem.setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
            override fun onMenuItemActionExpand(item: MenuItem): Boolean = true

            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                vaultUnlockInFlight.set(false)
                viewModel.isSearchViewExpanded = false
                viewModel.stopSearching()
                return true
            }
        })
        // 第588批CI修复：searchSrcText586 此前在监听器之后声明（局部量未赋值前即被闭包引用），
        // 提前到监听器注册之前声明并赋值，onQueryTextChange 与注册后初装共用同一输入框引用
        val searchSrcText586 = searchView.findViewById<android.widget.EditText>(androidx.appcompat.R.id.search_src_text)
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String): Boolean {
                debouncedSearchRunnable.cancel()
                // 第123批：纯空格/空查询不触发搜索也不试暗码（与防抖路径同一 guard 口径）
                if (SearchKeywordGuard.isBlankQuery(query)) {
                    return true
                }
                // 第123批：纯空格查询归一为空后不试解锁、不当文件搜索（错误暗码当普通搜索语义不变：含非空白字符的错误词仍走 search）；注意 VaultManager.unlock 本身不 trim，121/123 前后均把原文作暗码，故提交侧先用 guard 归一仅判空、暗码仍传原文保持与解锁口径一致
                if (!SearchKeywordGuard.isBlankQuery(query) && VaultManager.hasVault.value) {
                    // 同一次提交可能被硬件 Enter / IME 触发两次：只允许一次解锁与一次启动
                    if (!vaultUnlockInFlight.compareAndSet(false, true)) {
                        return true
                    }
                    viewLifecycleOwner.lifecycleScope.launch {
                        val unlocked = withContext(Dispatchers.IO) {
                            try {
                                VaultManager.unlock(query)
                            } catch (e: Exception) {
                                false
                            }
                        }
                        if (!isAdded) {
                            vaultUnlockInFlight.set(false)
                            return@launch
                        }
                        if (unlocked) {
                            viewModel.stopSearching()
                            viewModel.searchViewQuery = ""
                            collapseSearchView()
                            searchView.setQuery("", false)
                            startActivity(
                                VaultActivity.createIntent(requireContext(), null, true)
                            )
                            // 成功后保持 in-flight 标志，直到查询变化或搜索收起
                        } else {
                            vaultUnlockInFlight.set(false)
                            viewModel.search(SearchKeywordGuard.normalized(query))
                        }
                    }
                    return true
                }
                viewModel.search(SearchKeywordGuard.normalized(query))
                return true
            }

            override fun onQueryTextChange(query: String): Boolean {
                // 第586批：筛选态变化时同步搜索框读屏尾缀（活跃加筛选已启用、无活跃回基础标签）
                searchSrcText586?.contentDescription = SearchFilter.searchFieldContentDescription586(SortViewMenu378.filterActive424(viewModel.searchFilter))
                vaultUnlockInFlight.set(false)
                if (searchView.shouldIgnoreQueryChange) {
                    return false
                }
                viewModel.searchViewQuery = query
                debouncedSearchRunnable()
                return false
            }
        })
        // 第586批：搜索框输入区接中文标签读屏（展开态有效，收起态由系统提示承载）
        searchSrcText586?.contentDescription = SearchFilter.searchFieldContentDescription586(SortViewMenu378.filterActive424(viewModel.searchFilter))
        if (viewModel.isSearchViewExpanded) {
            menuBinding.searchItem.expandActionView()
        }
    }

    private fun collapseSearchView() {
        if (this::menuBinding.isInitialized && menuBinding.searchItem.isActionViewExpanded) {
            menuBinding.searchItem.collapseActionView()
        }
    }

    override fun onPrepareOptionsMenu(menu: Menu) {
        super.onPrepareOptionsMenu(menu)

        updateViewSortMenuItems()
        updateSelectAllMenuItem()
        updateShowHiddenFilesMenuItem()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                binding.drawerLayout?.openDrawer(GravityCompat.START)
                if (binding.persistentDrawerLayout != null) {
                    Settings.FILE_LIST_PERSISTENT_DRAWER_OPEN.putValue(
                        !Settings.FILE_LIST_PERSISTENT_DRAWER_OPEN.valueCompat
                    )
                }
                true
            }
            R.id.action_view_list -> {
                viewModel.viewType = FileViewType.LIST
                true
            }
            R.id.action_view_grid -> {
                viewModel.viewType = FileViewType.GRID
                true
            }
            R.id.action_sort_by_name -> {
                viewModel.setSortBy(By.NAME)
                true
            }
            R.id.action_sort_by_type -> {
                viewModel.setSortBy(By.TYPE)
                true
            }
            R.id.action_sort_by_size -> {
                viewModel.setSortBy(By.SIZE)
                true
            }
            R.id.action_sort_by_last_modified -> {
                viewModel.setSortBy(By.LAST_MODIFIED)
                true
            }
            R.id.action_sort_order_ascending -> {
                viewModel.setSortOrder(
                    if (!menuBinding.sortOrderAscendingItem.isChecked) {
                        Order.ASCENDING
                    } else {
                        Order.DESCENDING
                    }
                )
                true
            }
            R.id.action_sort_directories_first -> {
                viewModel.setSortDirectoriesFirst(!menuBinding.sortDirectoriesFirstItem.isChecked)
                true
            }
            R.id.action_view_sort_path_specific -> {
                viewModel.isViewSortPathSpecific = !menuBinding.viewSortPathSpecificItem.isChecked
                true
            }
            R.id.action_new_task -> {
                newTask()
                true
            }
            R.id.action_navigate_up -> {
                navigateUp()
                true
            }
            R.id.action_navigate_to -> {
                showNavigateToPathDialog()
                true
            }
            R.id.action_refresh -> {
                refresh()
                true
            }
            R.id.action_select_all -> {
                selectAllFiles()
                true
            }
            R.id.action_show_hidden_files -> {
                setShowHiddenFiles(!menuBinding.showHiddenFilesItem.isChecked)
                true
            }
            R.id.action_share -> {
                share()
                true
            }
            R.id.action_copy_path -> {
                copyPath()
                true
            }
            R.id.action_open_in_terminal -> {
                openInTerminal()
                true
            }
            R.id.action_add_bookmark -> {
                addBookmark()
                true
            }
            R.id.action_search_filter -> {
                showSearchFilterDialog()
                true
            }
            R.id.action_media_library -> {
                startActivity(MediaLibraryActivity.createIntent(requireContext()))
                true
            }
            R.id.action_create_shortcut -> {
                createShortcut()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    fun onKeyShortcut(keyCode: Int, event: KeyEvent): Boolean {
        // 第 174 批：搜索展开为文本输入态时字母快捷键不进 ActionMode 菜单（应进搜索框），
        // 否则外接键盘在搜索框打字会误触刷新、全选、剪切等命令。判定走纯逻辑 KeyboardShortcutRules。
        val textInputActive = KeyboardShortcutRules.isTextInputActive(viewModel.isSearchViewExpanded)
        if (!KeyboardShortcutRules.shouldDispatchToActionMode(
                bottomActionMode.isActive || overlayActionMode.isActive, textInputActive
            )
        ) {
            return false
        }
        if (bottomActionMode.isActive) {
            val menu = bottomActionMode.menu
            menu.setQwertyMode(
                KeyCharacterMap.load(event.deviceId).keyboardType != KeyCharacterMap.NUMERIC
            )
            if (menu.performShortcut(keyCode, event, 0)) {
                return true
            }
        }
        if (overlayActionMode.isActive) {
            val menu = overlayActionMode.menu
            menu.setQwertyMode(
                KeyCharacterMap.load(event.deviceId).keyboardType != KeyCharacterMap.NUMERIC
            )
            if (menu.performShortcut(keyCode, event, 0)) {
                return true
            }
        }
        return false
    }

    private fun onPersistentDrawerOpenChanged(open: Boolean) {
        binding.persistentDrawerLayout?.let {
            if (open) {
                it.openDrawer(GravityCompat.START)
            } else {
                it.closeDrawer(GravityCompat.START)
            }
        }
        updateSpanCount()
    }

    private fun onCurrentPathChanged(path: Path) {
        updateOverlayToolbar()
        updateBottomToolbar()
    }

    private fun onSearchViewExpandedChanged(expanded: Boolean) {
        // 第502批：展开/收起即刷新副标题显隐——展开藏计数行（搜索框承载上下文）、收起恢复（搜索仍在时计数回场），避免展开瞬间旧计数残留双显
        val curFiles502 = viewModel.fileListStateful.value
        if (curFiles502 != null) {
            binding.toolbar.subtitle = (if (!SearchFilter.shouldShowSearchSubtitle502(expanded, viewModel.searchState.isSearching) && viewModel.searchState.isSearching) null else if (SearchFilter.searchedEmptyShouldClearSubtitle(viewModel.searchState.isSearching, shownCountForSubtitle(curFiles502), viewModel.fileListStateful is me.zhanghai.android.files.util.Success)) null else getSubtitleAndSearchCount(curFiles502)).also { if (it == null) clearSearchSubtitleContentDescription542() }
        }
        updateViewSortMenuItems()
        // 第261批：搜索展开时工具栏固定标题与搜索框同屏只留搜索框，收起恢复标题（标题原文由 onPickOptionsChanged 写入，此处随展开态收口）
        if (SearchFilter.shouldShowToolbarTitle(expanded)) {
            if (toolbarTitleBeforeSearch.isNullOrEmpty()) {
                toolbarTitleBeforeSearch = requireActivity().title?.toString()
            }
            requireActivity().title = toolbarTitleBeforeSearch
        } else {
            if (toolbarTitleBeforeSearch.isNullOrEmpty()) {
                toolbarTitleBeforeSearch = requireActivity().title?.toString()
            }
            requireActivity().title = ""
        }
    }

    private fun onFileListChanged(stateful: Stateful<List<FileItem>>) {
        val files = stateful.value
        val isSearching = viewModel.searchState.isSearching
        val hasFilesEarly = !files.isNullOrEmpty()
        when {
            // 第255批：无文件失败时错误区已显详细错误，副标题不再重复泛化错误标记
            // 第412批：失败副标题不再显泛化 Error（有文件走 Toast 详细文案、无文件走错误区详细文案，双处均已报明细，副标题同义双报收口；纯判定见 SearchFilter.shouldShowFailureSubtitle412）
            stateful is Failure -> binding.toolbar.subtitle = if (SearchFilter.shouldShowFailureSubtitle412(true, hasFilesEarly)) getString(R.string.error) else null
            stateful is Loading && !isSearching -> binding.toolbar.setSubtitle(R.string.loading)
            else -> binding.toolbar.subtitle = (if (!SearchFilter.shouldShowSearchSubtitle502(viewModel.isSearchViewExpanded, isSearching) && isSearching) null else if (SearchFilter.searchedEmptyShouldClearSubtitle(isSearching, shownCountForSubtitle(files), stateful is Success)) null else getSubtitleAndSearchCount(files!!)).also { if (it == null) clearSearchSubtitleContentDescription542() }
        }
        val hasFiles = !files.isNullOrEmpty()
        // 第 156 批：空状态与计数以隐藏过滤后的实际显示项为准（全隐藏文件夹不再误报加载完仍无件却计数非空）
        val showHiddenNow = Settings.FILE_LIST_SHOW_HIDDEN_FILES.valueCompat
        val visibleCountNow = FileListDisplayRules.visibleCount(files?.size ?: 0, files?.count { it.isHidden } ?: 0, showHiddenNow)
        val shownCountNow = if (viewModel.searchState.isSearching) {
            if (viewModel.searchFilter.isEmpty) visibleCountNow
            else applySearchFilterToAdapter(visibleFilesAfterHiddenFilter(files ?: emptyList())).size
        } else visibleCountNow
        val displayedCountNow = FileListDisplayRules.displayedCount(visibleCountNow, shownCountNow)
        val showEmptyNow = FileListDisplayRules.showEmpty(stateful is Success, displayedCountNow)
        // 第328批：空状态区显示时工具栏副标题不再重复报空计数（真空报Empty与空状态文案同义双显），搜索无命中仍由 searchedEmptyShouldClearSubtitle 同口径清空
        if (showEmptyNow && !isSearching) binding.toolbar.subtitle = null; clearSearchSubtitleContentDescription542()
        binding.swipeRefreshLayout.isRefreshing = stateful is Loading && (hasFiles || isSearching)
        binding.progress.fadeToVisibilityUnsafe(stateful is Loading && !(hasFiles || isSearching))
        // 第412批：错误区整容器（含图标错误文案与重试钮）按失败无文件显隐，与空状态、加载圈互斥
        binding.errorLayout.fadeToVisibilityUnsafe(SearchFilter.shouldShowErrorRetry412(stateful is Failure, hasFiles))
        val throwable = (stateful as? Failure)?.throwable
        if (throwable != null) {
            throwable.printStackTrace()
            // 第 157 批：受限目录（Android/data 与 Android/obb 非本应用子路径）给分区限制专属提示，避免误报泛泛无权限/损坏
            val restrictedText = StorageAccessRules.restrictedHint(viewModel.currentPath.toString(), requireContext().packageName)
            val error = restrictedText ?: ErrorMessageRules.describeFailure("读取列表", null, throwable)
            if (hasFiles) {
                showToast(error)
            } else {
                binding.errorText.text = error
                binding.errorText.contentDescription = FileListDisplayRules.emptyStateContentDescription523(error)
            }
        }
        // 第 117 批：空状态文案跟随搜索/筛选口径（纯逻辑 SearchFilter.emptyHint），真空/搜不到/筛不到分开说；加载与错误态仍由 progress/errorText 单独显示不混淆
        // CI #211：Binding.emptyView 声明为 View 无 text 属性（布局中实为 TextView），与 errorText 同型经 (binding.emptyView as? TextView) 取文本视图写入，不改 Binding 声明口径
        if (showEmptyNow) {
            // 第306批：加载结果全为隐藏文件且开关关闭时专属提示隐藏口径，不误报真空（搜索命中全隐藏同口径）
            val allHiddenOnly = !showHiddenNow && hasFiles && visibleCountNow <= 0
            val isArchiveEmpty428 = !isSearching && viewModel.currentPath.isArchivePath && files.isNullOrEmpty()
            val emptyHintText = FileListDisplayRules.emptyHint523(isArchiveEmpty428, ArchiveLimits.entryCountLine428(0), allHiddenOnly, viewModel.searchState.isSearching, !viewModel.searchFilter.isEmpty, viewModel.searchState.query)
            (binding.emptyView as? TextView)?.text = emptyHintText
            binding.emptyView.contentDescription = FileListDisplayRules.emptyStateContentDescription523(emptyHintText)
        }
        binding.emptyView.fadeToVisibilityUnsafe(showEmptyNow)
        if (files != null) {
            updateAdapterFileList()
        } else {
            // This resets animation as well.
            adapter.clear()
        }
        if (stateful is Success) {
            viewModel.pendingState?.let { layoutManager.onRestoreInstanceState(it) }
        }
    }

    // 第523批：筛选/隐藏开关变化后重算空状态显隐/文案与副标题——此前两回调只刷新适配器，筛空/关隐藏后列表清空却无空提示
    // （306 全隐藏句经开关切换永远到不了）、清空筛选后空提示残留、副标题残留旧计数；仅成功态重算，选路与 328/156 门控件同 onFileListChanged 单源。
    private fun refreshEmptyState523() {
        val stateful = viewModel.fileListStateful
        if (!FileListDisplayRules.emptyStateNeedsRefresh523(stateful is Success)) return
        val files = stateful.value ?: return
        val isSearching = viewModel.searchState.isSearching
        val showHiddenNow = Settings.FILE_LIST_SHOW_HIDDEN_FILES.valueCompat
        val visibleCountNow = FileListDisplayRules.visibleCount(files.size, files.count { it.isHidden }, showHiddenNow)
        val shownCountNow = if (viewModel.searchState.isSearching) {
            if (viewModel.searchFilter.isEmpty) visibleCountNow
            else applySearchFilterToAdapter(visibleFilesAfterHiddenFilter(files)).size
        } else visibleCountNow
        val displayedCountNow = FileListDisplayRules.displayedCount(visibleCountNow, shownCountNow)
        val showEmptyNow = FileListDisplayRules.showEmpty(true, displayedCountNow)
        if (showEmptyNow && !isSearching) {
            binding.toolbar.subtitle = null
            clearSearchSubtitleContentDescription542()
        } else if (isSearching) binding.toolbar.subtitle = (if (!SearchFilter.shouldShowSearchSubtitle502(viewModel.isSearchViewExpanded, true)) null else if (SearchFilter.searchedEmptyShouldClearSubtitle(true, shownCountForSubtitle(files), true)) null else getSubtitleAndSearchCount(files)).also { if (it == null) clearSearchSubtitleContentDescription542() }
        else binding.toolbar.subtitle = getSubtitleAndSearchCount(files)
        if (showEmptyNow) {
            val allHiddenOnly = !showHiddenNow && files.isNotEmpty() && visibleCountNow <= 0
            val isArchiveEmpty428 = !isSearching && viewModel.currentPath.isArchivePath && files.isNullOrEmpty()
            val emptyHintText = FileListDisplayRules.emptyHint523(isArchiveEmpty428, ArchiveLimits.entryCountLine428(0), allHiddenOnly, isSearching, !viewModel.searchFilter.isEmpty, viewModel.searchState.query)
            (binding.emptyView as? TextView)?.text = emptyHintText
            binding.emptyView.contentDescription = FileListDisplayRules.emptyStateContentDescription523(emptyHintText)
        }
        binding.emptyView.fadeToVisibilityUnsafe(showEmptyNow)
    }

    private fun getSubtitle(files: List<FileItem>): String {
        // 第 156 批：副标题计数与列表实际显示项同口径（隐藏开关关时不计隐藏项）
        val files = visibleFilesAfterHiddenFilter(files)
        val directoryCount = files.count { it.attributes.isDirectory }
        val fileCount = files.size - directoryCount
        val directoryCountText = if (directoryCount > 0) {
            getQuantityString(
                R.plurals.file_list_subtitle_directory_count_format, directoryCount, directoryCount
            )
        } else {
            null
        }
        val fileCountText = if (fileCount > 0) {
            getQuantityString(
                R.plurals.file_list_subtitle_file_count_format, fileCount, fileCount
            )
        } else {
            null
        }
        return when {
            !directoryCountText.isNullOrEmpty() && !fileCountText.isNullOrEmpty() ->
                (directoryCountText + getString(R.string.file_list_subtitle_separator)
                    + fileCountText)
            !directoryCountText.isNullOrEmpty() -> directoryCountText
            !fileCountText.isNullOrEmpty() -> fileCountText
            else -> getString(R.string.empty)
        }
    }

    private fun onSearchFilterChanged(filter: SearchFilter.Filter) {
        updateAdapterFileList()
        val files = viewModel.fileListStateful.value
        if (files != null && viewModel.searchState.isSearching) {
            // 第261批：筛选后无命中时副标题清空，只留空状态单行提示，与搜索无命中同口径
            // 第502批：展开态副标题隐藏口径同 onFileListChanged——搜索框在场时计数行不双显
            binding.toolbar.subtitle = (if (!SearchFilter.shouldShowSearchSubtitle502(viewModel.isSearchViewExpanded, true)) null else if (SearchFilter.searchedEmptyShouldClearSubtitle(true, shownCountForSubtitle(files), true)) null else getSubtitleAndSearchCount(files)).also { if (it == null) clearSearchSubtitleContentDescription542() }
        }
        refreshEmptyState523()
    }

    private fun visibleFilesAfterHiddenFilter(files: List<FileItem>): List<FileItem> {
        return if (Settings.FILE_LIST_SHOW_HIDDEN_FILES.valueCompat) {
            files
        } else {
            files.filterNot { it.isHidden }
        }
    }

    private fun searchEntries(files: List<FileItem>): List<SearchFilter.Entry> =
        files.map { item ->
            val itemName = item.name
            val itemExt = item.extension
            val itemSize = item.attributes.size()
            val itemModified = item.attributes.lastModifiedTime().toMillis()
            SearchFilter.Entry(itemName, itemExt, itemSize, itemModified, item.attributes.isDirectory)
        }

    private fun applySearchFilterToAdapter(files: List<FileItem>): List<FileItem> {
        val filter = viewModel.searchFilter
        if (filter.isEmpty) {
            return files
        }
        val entries = searchEntries(files)
        val result = ArrayList<FileItem>()
        for (index in entries.indices) {
            val entry = entries[index]
            if (SearchFilter.matchesExt(entry.isDirectory, entry.ext, entry.sizeBytes, entry.lastModifiedMs, filter)) {
                result.add(files[index])
            }
        }
        return result
    }

    // 第261批：副标题计数口径辅助（与 getSubtitleAndSearchCount 的 shown 同源：可见数或筛选后数）
    private fun shownCountForSubtitle(files: List<FileItem>?): Int {
        if (!viewModel.searchState.isSearching) return 1
        val visible = visibleFilesAfterHiddenFilter(files ?: emptyList())
        return if (viewModel.searchFilter.isEmpty) visible.size else applySearchFilterToAdapter(visible).size
    }

    private fun getSubtitleAndSearchCount(files: List<FileItem>): String {
        val base = getSubtitle(files)
        if (!viewModel.searchState.isSearching) {
            binding.toolbar.subtitleContentDescription542(base)
            return base
        }
        val visible = visibleFilesAfterHiddenFilter(files)
        val filter = viewModel.searchFilter
        val shown = if (filter.isEmpty) visible.size else applySearchFilterToAdapter(visible).size
        // 第239批：基础计数已含总数，副标题改走 subtitleLine 仅补符合数与筛选摘要，不再重复「共 Y 项」
        // 第542批：副标题单行省略时整句经 542 纯逻辑补读屏（与视觉行同源），清空分支由 clearSubtitle542 一并清
        binding.toolbar.subtitleContentDescription542(SearchFilter.searchSubtitleContentDescription542(base, shown, visible.size, filter))
        return SearchFilter.subtitleLine(base, shown, visible.size, filter)
    }
    // 第542批：Toolbar 副标题无公开 contentDescription  setter，接线经 subtitleTextView 整句读屏；副标题被清（null/空）时同步清读屏防残留上一句
    // 第587批CI修复：AppCompat 的 subtitleTextView 为包内合成扩展对外不可见，改同 CrossfadeSubtitleToolbar 反射取 mSubtitleTextView 私有字段
    private fun androidx.appcompat.widget.Toolbar.subtitleTextView587(): TextView? = try {
        Toolbar::class.java.getDeclaredField("mSubtitleTextView")
            .apply { isAccessible = true }
            .get(this) as TextView?
    } catch (e: Exception) {
        null
    }
    private fun androidx.appcompat.widget.Toolbar.subtitleContentDescription542(text: String?) {
        val target542 = text?.trim().orEmpty()
        subtitleTextView587()?.contentDescription = if (target542.isEmpty()) null else target542
    }
    private fun clearSearchSubtitleContentDescription542() {
        binding.toolbar.subtitleTextView587()?.contentDescription = null
    }

    private fun showSearchFilterDialog() {
        val filter = viewModel.searchFilter
        val kinds = SearchFilter.Kind.values()
        val checkedIndex = filter.normalized.kind.ordinal.coerceIn(0, kinds.size - 1)
        val container = LinearLayout(requireContext())
        container.orientation = LinearLayout.VERTICAL
        container.setPadding(48, 24, 48, 8)
        val radioGroup = RadioGroup(requireContext())
        for (kind in kinds) {
            val button = RadioButton(requireContext())
            button.text = kind.label
            radioGroup.addView(button)
        }
        (radioGroup.getChildAt(checkedIndex) as? RadioButton)?.isChecked = true
        container.addView(radioGroup)
        val minInput = EditText(requireContext())
        minInput.hint = "最小大小（字节，可空）"
        minInput.inputType = android.text.InputType.TYPE_CLASS_NUMBER
        if (filter.normalized.minBytes != null) {
            minInput.setText(filter.normalized.minBytes.toString())
        }
        container.addView(minInput)
        val maxInput = EditText(requireContext())
        maxInput.hint = "最大大小（字节，可空）"
        maxInput.inputType = android.text.InputType.TYPE_CLASS_NUMBER
        if (filter.normalized.maxBytes != null) {
            maxInput.setText(filter.normalized.maxBytes.toString())
        }
        container.addView(maxInput)
        val fromInput = EditText(requireContext())
        fromInput.hint = "修改起（毫秒时间戳，可空）"
        fromInput.inputType = android.text.InputType.TYPE_CLASS_NUMBER
        if (filter.normalized.fromMs != null) {
            fromInput.setText(filter.normalized.fromMs.toString())
        }
        container.addView(fromInput)
        val toInput = EditText(requireContext())
        toInput.hint = "修改止（毫秒时间戳，可空）"
        toInput.inputType = android.text.InputType.TYPE_CLASS_NUMBER
        if (filter.normalized.toMs != null) {
            toInput.setText(filter.normalized.toMs.toString())
        }
        container.addView(toInput)
        val tip = TextView(requireContext())
        tip.text = "仅搜索时生效。设大小后文件夹不纳入。"
        container.addView(tip)
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("搜索筛选")
            .setView(container)
            .setPositiveButton("应用") { _, _ ->
                var selectedIndex = checkedIndex
                for (childIndex in 0 until radioGroup.childCount) {
                    val child = radioGroup.getChildAt(childIndex) as? RadioButton
                    if (child != null && child.isChecked) {
                        selectedIndex = childIndex
                        break
                    }
                }
                val checkedKind = kinds[selectedIndex.coerceIn(0, kinds.size - 1)]
                val newFilter = SearchFilter.Filter(
                    kind = checkedKind,
                    minBytes = minInput.text.toString().trim().toLongOrNull(),
                    maxBytes = maxInput.text.toString().trim().toLongOrNull(),
                    fromMs = fromInput.text.toString().trim().toLongOrNull(),
                    toMs = toInput.text.toString().trim().toLongOrNull()
                )
                viewModel.setSearchFilter(newFilter)
            }
            .setNegativeButton("清空筛选") { _, _ -> viewModel.clearSearchFilter() }
            .setNeutralButton("取消", null)
            .show()
    }

    private var lastViewType: FileViewType? = null

    private fun onViewTypeChanged(viewType: FileViewType) {
        // 第228批：切换视图前保存当前首项位置与偏移，切换后按同序位置恢复（原 spanCount 与视图类型同帧替换会重置到顶）；
        // 同视图重复回调与无状态时不恢复，避免抖动。
        val previous = lastViewType
        lastViewType = viewType
        val state = layoutManager.onSaveInstanceState()
        updateSpanCount()
        adapter.viewType = viewType
        updateViewSortMenuItems()
        if (FileSortOptions.shouldRestoreScrollAfterViewTypeChange(previous, viewType, state != null)) {
            layoutManager.onRestoreInstanceState(state)
        }
    }

    private fun updateSpanCount() {
        layoutManager.spanCount = when (viewModel.viewType) {
            FileViewType.LIST -> 1
            FileViewType.GRID -> {
                var widthDp = resources.configuration.screenWidthDp
                val persistentDrawerLayout = binding.persistentDrawerLayout
                if (persistentDrawerLayout != null &&
                    persistentDrawerLayout.isDrawerOpen(GravityCompat.START)) {
                    widthDp -= getDimensionDp(R.dimen.navigation_max_width).roundToInt()
                }
                (widthDp / 180).coerceAtLeast(2)
            }
        }
    }

    // 第228批：Activity 已声明 configChanges 含方向与屏幕尺寸，旋转不会重建 Fragment；
    // 网格列数依赖 screenWidthDp，必须在配置回调中重算（原无回调，旋转后网格仍按旧宽度列数布局）。
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::layoutManager.isInitialized) updateSpanCount()
    }

    private fun onSortOptionsChanged(sortOptions: FileSortOptions) {
        adapter.sortOptions = sortOptions
        updateViewSortMenuItems()
    }

    private fun onViewSortPathSpecificChanged(pathSpecific: Boolean) {
        updateViewSortMenuItems()
    }

    private fun updateViewSortMenuItems() {
        if (!this::menuBinding.isInitialized) {
            return
        }
        val searchViewExpanded = viewModel.isSearchViewExpanded
        menuBinding.viewSortItem.isVisible = !searchViewExpanded
        // 第586批：搜索筛选入口恒可见（原仅展开态可见，收起态藏于溢出菜单难发现）；展开态排序钮已隐藏只留搜索框不变，筛后看全部闭环不断
        // 第594批：展开态筛选钮回溢出只留搜索框（排序钮已互斥隐藏，此处补筛选钮同口径；入口不删、展开态溢出仍可达），收起态走586常驻不回退
        menuBinding.searchFilterItem.isVisible = !FileListDisplayRules.searchFilterOverflowWhenExpanded594(searchViewExpanded) && SearchFilter.shouldShowSearchFilterItem586(searchViewExpanded)
        // 第594批：筛选钮溢出读屏补筛选态（展开态经溢出打开时与586搜索框尾缀同源），收起态顶栏原讲解名36口径不变
        if (FileListDisplayRules.searchFilterOverflowWhenExpanded594(searchViewExpanded)) MenuItemCompat.setContentDescription(menuBinding.searchFilterItem, FileListDisplayRules.searchFilterOverflowContentDescription594(SortViewMenu378.filterActive424(viewModel.searchFilter), getString(R.string.file_list_action_search_filter)))
        menuBinding.searchFilterItem.title = SortViewMenu378.menuRowTitleWithState591(SortViewMenu378.filterActiveLabel424(SortViewMenu378.filterActive424(viewModel.searchFilter), getString(R.string.file_list_action_search_filter)))
        if (searchViewExpanded) {
            return
        }
        val viewType = viewModel.viewType
        val checkedViewTypeItem = when (viewType) {
            FileViewType.LIST -> menuBinding.viewListItem
            FileViewType.GRID -> menuBinding.viewGridItem
        }
        checkedViewTypeItem.isChecked = true
        // 第347批：视图两行选中标题直报当前（与第328批排序方式行同口径），未选中恢复默认文案靠资源串；第591批整行改走保后缀截断（长译文时（当前）后缀不丢）
        menuBinding.viewListItem.title = SortViewMenu378.menuRowTitleWithState591(FileViewSortRestore.viewTypeMenuLabel347(viewType == FileViewType.LIST, getString(R.string.file_list_action_view_list)))
        menuBinding.viewGridItem.title = SortViewMenu378.menuRowTitleWithState591(FileViewSortRestore.viewTypeMenuLabel347(viewType == FileViewType.GRID, getString(R.string.file_list_action_view_grid)))
        val sortOptions = viewModel.sortOptions
        val checkedSortByItem = when (sortOptions.by) {
            By.NAME -> menuBinding.sortByNameItem
            By.TYPE -> menuBinding.sortByTypeItem
            By.SIZE -> menuBinding.sortBySizeItem
            By.LAST_MODIFIED -> menuBinding.sortByLastModifiedItem
        }
        checkedSortByItem.isChecked = true
        // 第328批：排序方式四行选中行标题直报当前（纯逻辑 sortByMenuLabel），未选中恢复默认文案靠资源串，不新增设置项
        menuBinding.sortByNameItem.title = SortViewMenu378.menuRowTitleWithState591(FileSortOptions.sortByMenuLabel(sortOptions.by == By.NAME, getString(R.string.file_list_action_sort_by_name)))
        menuBinding.sortByTypeItem.title = SortViewMenu378.menuRowTitleWithState591(FileSortOptions.sortByMenuLabel(sortOptions.by == By.TYPE, getString(R.string.file_list_action_sort_by_type)))
        menuBinding.sortBySizeItem.title = SortViewMenu378.menuRowTitleWithState591(FileSortOptions.sortByMenuLabel(sortOptions.by == By.SIZE, getString(R.string.file_list_action_sort_by_size)))
        menuBinding.sortByLastModifiedItem.title = SortViewMenu378.menuRowTitleWithState591(FileSortOptions.sortByMenuLabel(sortOptions.by == By.LAST_MODIFIED, getString(R.string.file_list_action_sort_by_last_modified)))
        menuBinding.sortOrderAscendingItem.isChecked = SortViewMenu378.orderChecked378(sortOptions.order)
        // 第254批：方向行直报当前方向，降序时不再只靠未勾选反推
        menuBinding.sortOrderAscendingItem.title = SortViewMenu378.menuRowTitleWithState591(FileSortOptions.sortOrderMenuLabel(sortOptions.order))
        menuBinding.sortDirectoriesFirstItem.isChecked = sortOptions.isDirectoriesFirst
        menuBinding.sortDirectoriesFirstItem.title = SortViewMenu378.menuRowTitleWithState591(SortViewMenu378.directoriesFirstLabel424(sortOptions.isDirectoriesFirst, getString(R.string.file_list_action_sort_directories_first)))
        menuBinding.viewSortPathSpecificItem.isChecked = viewModel.isViewSortPathSpecific
        menuBinding.viewSortPathSpecificItem.title = SortViewMenu378.menuRowTitleWithState591(SortViewMenu378.pathSpecificLabel424(viewModel.isViewSortPathSpecific, getString(R.string.file_list_action_view_sort_path_specific)))
    }

    private fun navigateUp() {
        collapseSearchView()
        viewModel.navigateUp()
    }

    private fun showNavigateToPathDialog() {
        NavigateToPathDialogFragment.show(currentPath, this)
    }

    private fun newTask() {
        openInNewTask(currentPath)
    }

    private fun refresh() {
        viewModel.reload()
    }

    private fun setShowHiddenFiles(showHiddenFiles: Boolean) {
        Settings.FILE_LIST_SHOW_HIDDEN_FILES.putValue(showHiddenFiles)
    }

    private fun onShowHiddenFilesChanged(showHiddenFiles: Boolean) {
        updateAdapterFileList()
        refreshEmptyState523()
        updateShowHiddenFilesMenuItem()
    }

    private fun updateAdapterFileList() {
        var files = viewModel.fileListStateful.value ?: return
        if (!Settings.FILE_LIST_SHOW_HIDDEN_FILES.valueCompat) {
            files = files.filterNot { it.isHidden }
        }
        val shownFiles = if (viewModel.searchState.isSearching) {
            applySearchFilterToAdapter(files)
        } else {
            files
        }
        adapter.replaceListAndIsSearching(shownFiles, viewModel.searchState.isSearching)
    }

    private fun updateShowHiddenFilesMenuItem() {
        if (!this::menuBinding.isInitialized) {
            return
        }
        val showHiddenFiles = Settings.FILE_LIST_SHOW_HIDDEN_FILES.valueCompat
        menuBinding.showHiddenFilesItem.isChecked = showHiddenFiles
        // 第512批：显示隐藏文件行标题直报当前态（与方向/文件夹优先/路径专属三行同源），整行经 28 字截断收口；第591批改保后缀截断
        menuBinding.showHiddenFilesItem.title = SortViewMenu378.menuRowTitleWithState591(SortViewMenu378.showHiddenFilesLabel512(showHiddenFiles, getString(R.string.file_list_action_show_hidden_files)))
    }

    private fun share() {
        shareFile(currentPath, MimeType.DIRECTORY)
    }

    private fun copyPath() {
        copyPath(currentPath)
    }

    private fun openInTerminal() {
        val path = currentPath
        if (path.isLinuxPath) {
            Terminal.open(path.toFile().path, requireContext())
        } else {
            // TODO
        }
    }

    override fun navigateTo(path: Path) {
        collapseSearchView()
        val state = layoutManager.onSaveInstanceState()
        // 第181批：跳转路径先归一（点与双点段、尾斜杠），避免面包屑尾随点段与前向残留；归一失败回退原路径。
        val normalizedPathText = FileListDisplayRules.normalizePathString(path.toUserFriendlyString())
        val normalizedPath = try {
            if (normalizedPathText.isEmpty()) path else Paths.get(normalizedPathText)
        } catch (e: Exception) {
            path
        }
        viewModel.navigateTo(state!!, normalizedPath)
    }

    override fun copyPath(path: Path) {
        clipboardManager.copyText(path.toUserFriendlyString(), requireContext())
    }

    override fun openInNewTask(path: Path) {
        val intent = FileListActivity.createViewIntent(path)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        startActivitySafe(intent)
    }

    private fun onPickOptionsChanged(pickOptions: PickOptions?) {
        val title = if (pickOptions == null) {
            getString(R.string.file_list_title)
        } else {
            val titleRes = if (pickOptions.pickDirectory) {
                R.plurals.file_list_title_pick_directory
            } else {
                R.plurals.file_list_title_pick_file
            }
            val count = if (pickOptions.allowMultiple) Int.MAX_VALUE else 1
            getQuantityString(titleRes, count)
        }
        requireActivity().title = title
        updateSelectAllMenuItem()
        updateOverlayToolbar()
        updateBottomToolbar()
        adapter.pickOptions = pickOptions
    }

    private fun updateSelectAllMenuItem() {
        if (!this::menuBinding.isInitialized) {
            return
        }
        val pickOptions = viewModel.pickOptions
        menuBinding.selectAllItem.isVisible = pickOptions == null || pickOptions.allowMultiple
        // 第464批：全选入口在空列表时禁用显灰（纯逻辑同源），非空与已全选保持可达不变
        menuBinding.selectAllItem.isEnabled = FileListDisplayRules.selectAllEnabled464(adapter.itemCount, pickOptions == null || pickOptions.allowMultiple)
    }

    private fun pickFiles(files: FileItemSet) {
        pickPaths(files.mapTo(linkedSetOf()) { it.path })
    }

    private fun pickPaths(paths: LinkedHashSet<Path>) {
        val intent = Intent().apply {
            val pickOptions = viewModel.pickOptions!!
            if (paths.size == 1) {
                val path = paths.single()
                data = path.fileProviderUri
                extraPath = path
            } else {
                val mimeTypes = pickOptions.mimeTypes.map { it.value }
                val items = paths.map { ClipData.Item(it.fileProviderUri) }
                clipData = ClipData::class.create(null, mimeTypes, items)
                extraPathList = paths.toList()
            }
            var flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            // 第178批：写与持久化同行判定（只读拾取仅读），前缀授权仅目录拾取判定，收敛到 ShareAccessRules 纯逻辑同口径。
            val grantWritePick = me.zhanghai.android.files.util.ShareAccessRules.shouldGrantWriteOnPick(pickOptions.readOnly)
            val grantPersistablePick = me.zhanghai.android.files.util.ShareAccessRules.shouldGrantPersistableOnPick(pickOptions.readOnly)
            val grantPrefixPick = me.zhanghai.android.files.util.ShareAccessRules.shouldGrantPrefixOnPick(pickOptions.pickDirectory)
            if (grantWritePick) {
                flags = flags or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            }
            if (grantPersistablePick) {
                flags = flags or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            }
            if (grantPrefixPick) {
                flags = flags or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            }
            addFlags(flags)
        }
        requireActivity().run {
            setResult(Activity.RESULT_OK, intent)
            finish()
        }
    }

    private fun onSelectedFilesChanged(files: FileItemSet) {
        updateOverlayToolbar()
        adapter.replaceSelectedFiles(files)
    }

    private fun updateOverlayToolbar() {
        val files = viewModel.selectedFiles
        if (files.isEmpty()) {
            binding.overlayToolbar.contentDescription = null
            if (overlayActionMode.isActive) {
                overlayActionMode.finish()
            }
            return
        }
        val pickOptions = viewModel.pickOptions
        if (pickOptions != null) {
            overlayActionMode.title = getString(R.string.file_list_select_title_format, files.size)
            binding.overlayToolbar.contentDescription = FileListDisplayRules.selectTitleContentDescription533(files.size)
            overlayActionMode.setMenuResource(R.menu.file_list_pick)
            val menu = overlayActionMode.menu
            menu.findItem(R.id.action_select_all).isVisible = pickOptions.allowMultiple
        } else {
            overlayActionMode.title = getString(R.string.file_list_select_title_format, files.size)
            binding.overlayToolbar.contentDescription = FileListDisplayRules.selectTitleContentDescription533(files.size)
            overlayActionMode.setMenuResource(R.menu.file_list_select)
            val menu = overlayActionMode.menu
            val isAnyFileReadOnly = files.any { it.path.fileSystem.isReadOnly }
            menu.findItem(R.id.action_cut).isVisible = !isAnyFileReadOnly
            val areAllFilesArchivePaths = files.all { it.path.isArchivePath }
            menu.findItem(R.id.action_copy)
                .setIcon(
                    if (areAllFilesArchivePaths) {
                        R.drawable.extract_icon_control_normal_24dp
                    } else {
                        R.drawable.copy_icon_control_normal_24dp
                    }
                )
                .setTitle(
                    if (areAllFilesArchivePaths) R.string.file_list_select_action_extract else R.string.copy
                )
            menu.findItem(R.id.action_delete).isVisible = !isAnyFileReadOnly
            // 第389批：删除为危险操作，图标染主题 error 色与普通动作区分（禁用态仍随材质灰化）
            menu.findItem(R.id.action_delete).icon = requireContext().getDrawableCompat(R.drawable.delete_icon_control_normal_24dp).apply {
                if (FileListDisplayRules.isDangerousAction389(R.id.action_delete, R.id.action_delete)) {
                    setTintList(ColorStateList.valueOf(requireContext().getColorByAttr(com.google.android.material.R.attr.colorError)))
                }
            }
            val isCurrentPathReadOnly = viewModel.currentPath.fileSystem.isReadOnly
            menu.findItem(R.id.action_archive).isVisible = !isCurrentPathReadOnly
            menu.findItem(R.id.action_zip).isVisible = !isCurrentPathReadOnly
            val areAllFilesLocal = files.all { it.path.isLinuxPath }
            menu.findItem(R.id.action_encrypt).isVisible = !isAnyFileReadOnly && areAllFilesLocal
            // 第533批：已全选时隐全选行（纯逻辑同源，可选总数以适配器条目数为准）
            menu.findItem(R.id.action_select_all).isVisible = FileListDisplayRules.selectAllRowVisible533(files.size, adapter.itemCount)
        }
        if (!overlayActionMode.isActive) {
            binding.appBarLayout.setExpanded(true)
            binding.appBarLayout.addOnOffsetChangedListener(
                AppBarLayoutExpandHackListener(binding.recyclerView)
            )
            overlayActionMode.start(object : ToolbarActionMode.Callback {
                override fun onToolbarActionModeStarted(toolbarActionMode: ToolbarActionMode) {}

                override fun onToolbarActionModeItemClicked(
                    toolbarActionMode: ToolbarActionMode,
                    item: MenuItem
                ): Boolean = onOverlayActionModeItemClicked(toolbarActionMode, item)

                override fun onToolbarActionModeFinished(toolbarActionMode: ToolbarActionMode) {
                    onOverlayActionModeFinished(toolbarActionMode)
                }
            })
        }
    }

    private fun onOverlayActionModeItemClicked(
        toolbarActionMode: ToolbarActionMode,
        item: MenuItem
    ): Boolean =
        when (item.itemId) {
            R.id.action_pick -> {
                pickFiles(viewModel.selectedFiles)
                true
            }
            R.id.action_cut -> {
                cutFiles(viewModel.selectedFiles)
                true
            }
            R.id.action_copy -> {
                copyFiles(viewModel.selectedFiles)
                true
            }
            R.id.action_delete -> {
                confirmDeleteFiles(viewModel.selectedFiles)
                true
            }
            R.id.action_archive -> {
                showCreateArchiveDialog(viewModel.selectedFiles)
                true
            }
            R.id.action_zip -> {
                showCreateZipDialog(viewModel.selectedFiles)
                true
            }
            R.id.action_encrypt -> {
                encryptFiles(viewModel.selectedFiles)
                true
            }
            R.id.action_share -> {
                shareFiles(viewModel.selectedFiles)
                true
            }
            R.id.action_batch_rename -> {
                showBatchRenameDialog(viewModel.selectedFiles)
                true
            }
            R.id.action_select_all -> {
                selectAllFiles()
                true
            }
            else -> false
        }

    private fun onOverlayActionModeFinished(toolbarActionMode: ToolbarActionMode) {
        viewModel.clearSelectedFiles()
    }

    private fun cutFiles(files: FileItemSet) {
        viewModel.addToPasteState(false, files)
        viewModel.selectFiles(files, false)
    }

    private fun copyFiles(files: FileItemSet) {
        viewModel.addToPasteState(true, files)
        viewModel.selectFiles(files, false)
    }

    private fun encryptFiles(files: FileItemSet) {
        val paths = files.mapNotNull { file ->
            val path = file.path
            if (path.isLinuxPath) path.toFile().absolutePath else null
        }
        if (paths.isEmpty()) {
            return
        }
        viewModel.selectFiles(files, false)
        startVaultForEncrypt(paths)
    }

    override fun encryptFile(file: FileItem) {
        val path = file.path
        if (!path.isLinuxPath) {
            return
        }
        startVaultForEncrypt(listOf(path.toFile().absolutePath))
    }

    private fun startVaultForEncrypt(paths: List<String>) {
        startActivity(VaultActivity.createIntent(requireContext(), paths, false))
    }

    override fun addToLibrary(file: FileItem) {
        val path = file.path
        if (!path.isLinuxPath) {
            return
        }
        val type = mediaLibraryTypeOf(file.name, file.mimeType.value) ?: return
        startActivity(
            MediaLibraryActivity.createIntent(
                requireContext(),
                type,
                MediaLibrary.SCOPE_LOCAL,
                "f:" + path.toFile().absolutePath,
                file.name
            )
        )
    }

    override fun openManga(file: FileItem) {
        val path = file.path
        if (!path.isLinuxPath) {
            return
        }
        startActivity(
            MangaReaderActivity.createLocalIntent(
                requireContext(), path.toFile().absolutePath, file.name
            )
        )
    }

    private fun confirmDeleteFiles(files: FileItemSet) {
        ConfirmDeleteFilesDialogFragment.show(files, this)
    }

    override fun deleteFiles(files: FileItemSet) {
        // 第 58 批：本地删除默认移入回收站（保险箱节点走 VaultActivity 彻底删，不经此路径）；非本地路径在 TrashFileJob 内回退彻底删。
        FileJobService.trash(makePathListForJob(files), requireContext())
        viewModel.selectFiles(files, false)
    }

    override fun deleteFilesPermanently(files: FileItemSet) {
        FileJobService.delete(makePathListForJob(files), requireContext())
        viewModel.selectFiles(files, false)
    }

    private fun showCreateArchiveDialog(files: FileItemSet) {
        CreateArchiveDialogFragment.show(files, this)
    }

    private fun showCreateZipDialog(files: FileItemSet) {
        CreateZipDialogFragment.show(files, this)
    }

    override fun compressToZip(files: FileItemSet, name: String) {
        val archiveFile = viewModel.currentPath.resolve(name)
        FileJobService.compressToZip(makePathListForJob(files), archiveFile, requireContext())
        viewModel.selectFiles(files, false)
    }

    override fun archive(
        files: FileItemSet,
        name: String,
        format: Int,
        filter: Int,
        password: String?
    ) {
        val archiveFile = viewModel.currentPath.resolve(name)
        FileJobService.archive(
            makePathListForJob(files), archiveFile, format, filter, password, requireContext()
        )
        viewModel.selectFiles(files, false)
    }

    private fun shareFiles(files: FileItemSet) {
        // 第219批：分享启动失败（无应用）保留选择集供重试并提示，不提前清选假成功；成功清选。跨大类类型收敛通配时附加提示。
        // 第555批：内层 shareFiles 回传启动结果（此前内层吞异常弹提示、外层仍当成功清选，失败选择集被误清）；
        // 截断提示由内层随结果一并回传，外层与通配提示合并一行弹出（见 ShareAccessRules.shareFeedbackLine555），
        // 计数取实际尝试数（截断后件数），全量仅出现在截断提示里。
        val rules555 = me.zhanghai.android.files.util.ShareAccessRules
        val paths = files.map { it.path }
        val mimeTypes = files.map { it.mimeType }
        val attempt555 = try {
            shareFiles(paths, mimeTypes)
        } catch (e: android.content.ActivityNotFoundException) {
            showToast(rules555.shareResultLine(me.zhanghai.android.files.util.ShareAccessRules.ShareOutcome.FAILED, rules555.attemptedShareCount(paths.size)))
            Pair(false, "")
        }
        if (attempt555.first) {
            viewModel.selectFiles(files, false)
            val outcome = rules555.outcomeOf(true, mimeTypes.intentType)
            val resultLine555 = if (outcome == me.zhanghai.android.files.util.ShareAccessRules.ShareOutcome.WILDCARD_SUCCESS) {
                rules555.shareResultLine(outcome, rules555.attemptedShareCount(paths.size))
            } else {
                ""
            }
            val feedback555 = rules555.shareFeedbackLine555(attempt555.second, resultLine555)
            if (feedback555.isNotEmpty()) {
                showToast(feedback555)
            }
        }
    }

    private fun selectAllFiles() {
        adapter.selectAllFiles()
    }

    private fun onPasteStateChanged(pasteState: PasteState) {
        updateBottomToolbar()
    }

    private fun updateBottomToolbar() {
        val pickOptions = viewModel.pickOptions
        if (pickOptions != null) {
            if (!pickOptions.pickDirectory) {
                if (bottomActionMode.isActive) {
                    bottomActionMode.finish()
                }
                // 第357批：底栏未出现时恢复加速拨盘（与底栏活跃时隐藏互补，纯逻辑同源）
                binding.speedDialView.visibility =
                    if (me.zhanghai.android.files.library.ResponsiveLayout.speedDialVisibleWhenBottomBar(bottomActionMode.isActive))
                        android.view.View.VISIBLE else android.view.View.GONE
                return
            }
            bottomActionMode.setNavigationIcon(R.drawable.check_icon_control_normal_24dp)
            val path = viewModel.currentPath
            val navigationRoot = NavigationRootMapLiveData.valueCompat[path]
            val name = navigationRoot?.getName(requireContext()) ?: path.name
            // 第348批：选目录标题目录名经纯逻辑钳制 24 字，避免长目录名撑长标题挤压标题钮
            bottomActionMode.title =
                getString(R.string.file_list_select_current_directory_format, FileListDisplayRules.pickDirectoryTitleName348(name))
            binding.bottomToolbar.contentDescription = FileListDisplayRules.pickDirectoryTitleContentDescription464(FileListDisplayRules.pickDirectoryTitleName348(name))
        } else {
            val pasteState = viewModel.pasteState
            val files = pasteState.files
            if (files.isEmpty()) {
                if (bottomActionMode.isActive) {
                    bottomActionMode.finish()
                }
                // 第357批：无粘贴底栏时恢复加速拨盘
                binding.speedDialView.visibility =
                    if (me.zhanghai.android.files.library.ResponsiveLayout.speedDialVisibleWhenBottomBar(bottomActionMode.isActive))
                        android.view.View.VISIBLE else android.view.View.GONE
                return
            }
            bottomActionMode.setNavigationIcon(R.drawable.close_icon_control_normal_24dp)
            val areAllFilesArchivePaths = files.all { it.path.isArchivePath }
            bottomActionMode.title = getString(
                if (pasteState.copy) {
                    if (areAllFilesArchivePaths) {
                        R.string.file_list_paste_extract_title_format
                    } else {
                        R.string.file_list_paste_copy_title_format
                    }
                } else {
                    R.string.file_list_paste_move_title_format
                }, files.size
            )
            // 第568批：底栏读屏与可见标题三档（复制/移动/提取）同判，464 仅计数口径本体不变，此处补动作语义
            binding.bottomToolbar.contentDescription = FileListDisplayRules.pasteTitleContentDescription568(pasteState.copy, areAllFilesArchivePaths, files.size)
            bottomActionMode.setMenuResource(R.menu.file_list_paste)
            val isCurrentPathReadOnly = viewModel.currentPath.fileSystem.isReadOnly
            // 第568批：粘贴动作项补只读讲解（可用时动作名原样，只读禁用时尾缀原因，动词随提取/粘贴切换）；标题资源串不变
            bottomActionMode.menu.findItem(R.id.action_paste).apply {
                setTitle(
                    if (areAllFilesArchivePaths) R.string.file_list_paste_action_extract_here else R.string.paste
                )
                contentDescription = FileListDisplayRules.pasteActionContentDescription568(
                    getString(if (areAllFilesArchivePaths) R.string.file_list_paste_action_extract_here else R.string.paste),
                    areAllFilesArchivePaths,
                    isCurrentPathReadOnly
                )
                isEnabled = !isCurrentPathReadOnly
            }
        }
        if (!bottomActionMode.isActive) {
            bottomActionMode.start(object : ToolbarActionMode.Callback {
                override fun onToolbarActionModeStarted(toolbarActionMode: ToolbarActionMode) {
                    // 第357批：底栏出现即隐藏右下角加速拨盘，避免与底栏贴选按钮及粘贴按钮竖向重叠约 40dp
                    binding.speedDialView.visibility = android.view.View.GONE
                    // 第357批：拨盘打开时底栏_appear_顺手收起，避免展开项与底栏同屏遮挡列表
                    if (binding.speedDialView.isOpen) {
                        binding.speedDialView.close()
                    }
                }

                override fun onToolbarActionModeItemClicked(
                    toolbarActionMode: ToolbarActionMode,
                    item: MenuItem
                ): Boolean = onBottomActionModeItemClicked(toolbarActionMode, item)

                override fun onToolbarActionModeFinished(toolbarActionMode: ToolbarActionMode) {
                    onBottomActionModeFinished(toolbarActionMode)
                }
            })
        }
    }

    private fun onBottomActionModeItemClicked(
        toolbarActionMode: ToolbarActionMode,
        item: MenuItem
    ): Boolean =
        when (item.itemId) {
            R.id.action_paste -> {
                pasteFiles(currentPath)
                true
            }
            else -> false
        }

    private fun onBottomActionModeFinished(toolbarActionMode: ToolbarActionMode) {
        // 第357批：底栏收起后恢复右下角加速拨盘（与底栏活跃时隐藏互补）
        binding.speedDialView.visibility = android.view.View.VISIBLE
        val pickOptions = viewModel.pickOptions
        if (pickOptions != null) {
            if (pickOptions.pickDirectory) {
                pickPaths(linkedSetOf(viewModel.currentPath))
            }
        } else {
            viewModel.clearPasteState()
        }
    }

    private fun pasteFiles(targetDirectory: Path) {
        // 第231批：入口复检目标只读（与底部工具栏 paste 菜单项同口径）：原仅菜单项禁用，键盘/按钮直达本函数可绕过而 Job 失败无明确提示。
        if (PastePrecheck.isPasteTargetReadOnlyBlocked(targetDirectory.fileSystem.isReadOnly)) {
            showToast(getString(R.string.file_list_paste_target_readonly), android.widget.Toast.LENGTH_LONG)
            return
        }
        val pasteState = viewModel.pasteState
        // 第146批：粘贴前一致性预检：同目录剪切短路 + 源失效隔离（其余源照常入队），避免外部删除/改名后
        // scan 首源即抛 NoSuchFileException 整批中止且提示不指明源。剪切同目录移动目标即源本身无操作，
        // 复制同目录走既有自动编号名「副本」不短路。预检只读 exists，不写盘、不动 Job 冲突流。
        val sourcePaths = makePathListForJob(pasteState.files)
        val isCut = !pasteState.copy
        var staleMissingCount = 0
        var firstStaleName: String? = null
        var firstStaleIsCut = false
        val effective = sourcePaths.filterNot { src ->
            val looped = isCut && PastePrecheck.isCutPasteIntoSameDirectory(src.parent?.toString(), src.parent?.isLinuxPath == true, targetDirectory.toString())
            val stale = PastePrecheck.isLocalSourceMissing(src.isLinuxPath, src.exists())
            if (stale) {
                // 第294批：多源缺失只计数不逐源弹 Toast，统一以一行汇总呈现（计数见 PastePrecheck.pasteSummaryLine）；
                // 首缺失源名仅供汇总不足时回退到第231批单源文案口径（剪切与复制缺失区分不变）。
                staleMissingCount++
                if (firstStaleName == null) {
                    firstStaleName = src.name
                    firstStaleIsCut = PastePrecheck.isStaleCutSource(isCut, src.isLinuxPath, src.exists())
                }
            }
            looped || stale
        }
        if (staleMissingCount > 0) {
            // 第231批单源文案口径保留：仅一个源时逐字呈现该源名，多个源改汇总行避免连弹多条 Toast。
            if (sourcePaths.size == 1 && firstStaleName != null) {
                val staleRes = if (firstStaleIsCut) R.string.file_list_paste_cut_source_missing_format else R.string.file_list_paste_source_missing_format
                showToast(getString(staleRes, firstStaleName), android.widget.Toast.LENGTH_LONG)
            } else {
                showToast(PastePrecheck.pasteSummaryLine(sourcePaths.size, staleMissingCount, effective.size), android.widget.Toast.LENGTH_LONG)
            }
        }
        if (effective.isEmpty()) {
            viewModel.clearPasteState()
            return
        }
        if (pasteState.copy) {
            FileJobService.copy(effective, targetDirectory, requireContext())
        } else {
            FileJobService.move(effective, targetDirectory, requireContext())
        }
        viewModel.clearPasteState()
    }
    private fun makePathListForJob(files: FileItemSet): List<Path> =
        files.map { it.path }.sortedBy { it.toUri() }

    private fun onFileNameEllipsizeChanged(fileNameEllipsize: TextUtils.TruncateAt) {
        adapter.nameEllipsize = fileNameEllipsize
    }

    override fun clearSelectedFiles() {
        viewModel.clearSelectedFiles()
    }

    override fun selectFile(file: FileItem, selected: Boolean) {
        viewModel.selectFile(file, selected)
    }

    override fun selectFiles(files: FileItemSet, selected: Boolean) {
        viewModel.selectFiles(files, selected)
    }

    override fun openFile(file: FileItem) {
        // 第181批：特殊文件（管道、设备、套接字）直接打开会阻塞界面，点开给明确提示不进打开链；常规文件、目录、链接跟随目标的其他属性不拦截。
        val isOtherFile = file.attributes.isOther
        if (FileListDisplayRules.shouldBlockOpen(isOtherFile)) {
            showToast(getString(R.string.file_special_open_unsupported, file.name), android.widget.Toast.LENGTH_LONG)
            return
        }
        val pickOptions = viewModel.pickOptions
        if (pickOptions != null) {
            if (file.attributes.isDirectory) {
                navigateTo(file.path)
            } else if (!pickOptions.pickDirectory) {
                pickFiles(fileItemSetOf(file))
            }
            return
        }
        if (file.mimeType.isApk) {
            openApk(file)
            return
        }
        if (!file.attributes.isDirectory && file.path.isLinuxPath &&
            (MangaBooks.isMangaArchive(file.name) ||
                MangaBooks.extensionOf(file.name) == "zip")
        ) {
            // 第 103 批：zip 是否含图片需打开归档扫条目表，原在主线程同步执行，大 zip 点击会掉帧/卡顿。
            // 已知漫画归档直接打开；普通 .zip 改到 IO 线程判定后再分发（含图片走漫画阅读器、否则走普通打开路径），
            // 判定完成前不启动任何界面，避免双击竞态重复打开。
            val name = file.name
            val path = file.path.toFile()
            if (MangaBooks.isMangaArchive(name)) {
                startActivity(MangaReaderActivity.createLocalIntent(requireContext(), path.absolutePath, name))
            } else {
                viewLifecycleOwner.lifecycleScope.launch {
                    val hasImages = withContext(Dispatchers.IO) { MangaBooks.zipContainsImages(path) }
                    if (!isAdded) return@launch
                    if (hasImages) {
                        startActivity(MangaReaderActivity.createLocalIntent(requireContext(), path.absolutePath, name))
                    } else {
                        openFileAfterZipCheck(file)
                    }
                }
            }
            return
        }
        openFileAfterZipCheck(file)
    }

    /** zip 含图判定（IO 线程）未命中图片时的普通打开路径，与 openFile 后半段同口径。 */
    private fun openFileAfterZipCheck(file: FileItem) {
        if (file.isListable) {
            navigateTo(file.listablePath)
            return
        }
        if (file.mimeType.value.startsWith("video/")) {
            openVideos(file)
            return
        }
        if (BookLoader.isNovelFile(file.name) && file.path.isLinuxPath) {
            startActivity(
                NovelReaderActivity.createLocalIntent(
                    requireContext(), file.path.toFile().absolutePath, file.name
                )
            )
            return
        }
        // 第191批：弱 MIME（通用二进制）不走内置文本判定，避免无扩展名或未知扩展名被文本编辑器强行打开；直接回系统打开方式
        if (OpenRouteRules191.shouldFallbackToChooser(file.mimeType.value)) {
            openFileWithIntent(file, false)
            return
        }
        if (openFileInternally(file)) {
            return
        }
        openFileWithIntent(file, false)
    }

    /**
     * 直接在内置查看器里打开：图片 -> 图片查看器，文本/代码类 -> 文本编辑器，音频 -> 内置播放器，
     * 避免弹出系统“打开方式”选择框；其它本软件不支持的格式仍回退系统打开方式。
     */
    private fun openFileInternally(file: FileItem): Boolean {
        val path = file.path
        val mimeType = file.mimeType
        val context = requireContext()
        if (!path.isLinuxPath) {
            return false
        }
        when {
            mimeType.isPdf || me.zhanghai.android.files.core.media.FileExtensionRules.extensionOf(file.name) == "pdf" -> {
                startActivity(
                    PdfReaderActivity.createLocalIntent(
                        context, path.toFile().absolutePath, file.name
                    )
                )
                return true
            }
            mimeType.isImage -> {
                // 第148批：内置图片查看器为本应用内组件（setClass 本应用），只读即可；原无条件授写不必要。
                val intent = path.fileProviderUri.createViewIntent(mimeType)
                    .setClass(context, ImageViewerActivity::class.java)
                    .apply {
                        extraPath = path
                        maybeAddImageViewerActivityExtras(this, path, mimeType)
                    }
                startActivitySafe(intent)
                return true
            }
            isTextLikeFile(file) -> {
                val intent = Intent(Intent.ACTION_VIEW)
                    .setClass(context, TextEditorActivity::class.java)
                    .apply { extraPath = path }
                startActivitySafe(intent)
                return true
            }
            mimeType.isAudio -> {
                startActivity(
                    PlayerActivity.createLocalIntent(
                        context,
                        listOf(path.toFile().absolutePath),
                        listOf(file.name),
                        0
                    )
                )
                return true
            }
        }
        return false
    }

    private fun isTextLikeFile(file: FileItem): Boolean {
        val mime = file.mimeType.value.lowercase(Locale.ROOT)
        if (mime.startsWith("text/")) {
            return true
        }
        if (mime in TEXT_APPLICATION_MIME_TYPES) {
            return true
        }
        val extension = me.zhanghai.android.files.core.media.FileExtensionRules.extensionOf(file.name)
        // 第191批：ts 扩展名在文本集合内但须 MIME 为 typescript 才按文本（视频 ts 不误吞）
        if (extension.equals("ts", ignoreCase = true)) {
            return OpenRouteRules191.isTsTextRoute(extension, mime)
        }
        return extension in TEXT_FILE_EXTENSIONS
    }

    private fun openVideos(file: FileItem) {
        val data = viewModel.fileListStateful
        val siblings = if (data is Success) {
            data.value.filter {
                !it.attributes.isDirectory && it.mimeType.value.startsWith("video/") &&
                    it.path.isLinuxPath
            }
        } else {
            emptyList()
        }
        val videos = if (siblings.any { it.path == file.path }) siblings else listOf(file)
        if (videos.any { !it.path.isLinuxPath }) {
            openFileWithIntent(file, false)
            return
        }
        val paths = videos.map { it.path.toFile().absolutePath }
        val names = videos.map { it.name }
        val index = videos.indexOfFirst { it.path == file.path }.coerceAtLeast(0)
        startActivity(
            PlayerActivity.createLocalIntent(requireContext(), paths, names, index)
        )
    }

    private fun openApk(file: FileItem) {
        if (!file.isListable) {
            installApk(file)
            return
        }
        // 第297批：记忆默认动作先经目标存活与归档判定回退（目标已删或归档内路径回退询问，不直达空页）
        val rememberedAction = when (Settings.OPEN_APK_DEFAULT_ACTION.valueCompat) {
            OpenApkDefaultAction.INSTALL -> me.zhanghai.android.files.ui.ShortcutEntryRules.OpenApkDefaultActionKind.INSTALL
            OpenApkDefaultAction.VIEW -> me.zhanghai.android.files.ui.ShortcutEntryRules.OpenApkDefaultActionKind.VIEW
            OpenApkDefaultAction.ASK -> me.zhanghai.android.files.ui.ShortcutEntryRules.OpenApkDefaultActionKind.ASK
        }
        val apkTargetExists = try { file.path.exists() } catch (e: Exception) { false }
        val effectiveAction = me.zhanghai.android.files.ui.ShortcutEntryRules.effectiveApkAction(rememberedAction, apkTargetExists, file.path.isArchivePath)
        when (effectiveAction) {
            me.zhanghai.android.files.ui.ShortcutEntryRules.OpenApkDefaultActionKind.INSTALL -> installApk(file)
            me.zhanghai.android.files.ui.ShortcutEntryRules.OpenApkDefaultActionKind.VIEW -> viewApk(file)
            me.zhanghai.android.files.ui.ShortcutEntryRules.OpenApkDefaultActionKind.ASK -> OpenApkDialogFragment.show(file, this)
        }
    }

    override fun installApk(file: FileItem) {
        val path = file.path
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if (!path.isArchivePath) path.fileProviderUri else null
        } else {
            // PackageInstaller only supports file URI before N.
            if (path.isLinuxPath) Uri.fromFile(path.toFile()) else null
        }
        if (uri != null) {
            startActivitySafe(uri.createInstallPackageIntent())
        } else {
            FileJobService.installApk(path, requireContext())
        }
    }

    override fun viewApk(file: FileItem) {
        navigateTo(file.listablePath)
    }

    override fun openFileWith(file: FileItem) {
        openFileWithIntent(file, true)
    }

    private fun openFileWithIntent(file: FileItem, withChooser: Boolean) {
        val path = file.path
        val mimeType = file.mimeType
        if (path.isArchivePath) {
            FileJobService.open(path, mimeType, withChooser, requireContext())
        } else {
            // 第148批：查看打开方式只读（createViewIntent 已授读、默认不授写）；写权限仅经 EditFileActivity 编辑入口另授。
            // 顶部 initialIntents 的 EditFile/OpenFileAs 由各自 Activity 以只读/编辑口径构建，不在此处管理。
            val intent = path.fileProviderUri.createViewIntent(mimeType)
                .apply {
                    extraPath = path
                    maybeAddImageViewerActivityExtras(this, path, mimeType)
                }
                .let {
                    if (withChooser) {
                        it.withChooser(
                            me.zhanghai.android.files.util.ShareAccessRules.chooserTitle404(path.name, 1),
                            EditFileActivity::class.createIntent()
                                .putArgs(EditFileActivity.Args(path, mimeType)),
                            OpenFileAsDialogActivity::class.createIntent()
                                .putArgs(OpenFileAsDialogFragment.Args(path))
                        )
                    } else {
                        it
                    }
                }
            startActivitySafe(intent)
        }
    }

    private fun maybeAddImageViewerActivityExtras(intent: Intent, path: Path, mimeType: MimeType) {
        if (!mimeType.isImage) {
            return
        }
        var paths = mutableListOf<Path>()
        // We need the ordered list from our adapter instead of the list from FileListLiveData.
        for (index in 0..<adapter.itemCount) {
            val file = adapter.getItem(index)
            val filePath = file.path
            if (file.mimeType.isImage || filePath == path) {
                paths.add(filePath)
            }
        }
        var position = paths.indexOf(path)
        if (position == -1) {
            return
        }
        // HACK: Don't send too many paths to avoid TransactionTooLargeException.
        if (paths.size > IMAGE_VIEWER_ACTIVITY_PATH_LIST_SIZE_MAX) {
            val start = (position - IMAGE_VIEWER_ACTIVITY_PATH_LIST_SIZE_MAX / 2)
                .coerceIn(0, paths.size - IMAGE_VIEWER_ACTIVITY_PATH_LIST_SIZE_MAX)
            paths = paths.subList(start, start + IMAGE_VIEWER_ACTIVITY_PATH_LIST_SIZE_MAX)
            position -= start
        }
        ImageViewerActivity.putExtras(intent, paths, position)
    }

    override fun cutFile(file: FileItem) {
        cutFiles(fileItemSetOf(file))
    }

    override fun copyFile(file: FileItem) {
        copyFiles(fileItemSetOf(file))
    }

    override fun confirmDeleteFile(file: FileItem) {
        confirmDeleteFiles(fileItemSetOf(file))
    }

    override fun showRenameFileDialog(file: FileItem) {
        RenameFileDialogFragment.show(file, this)
    }

    override fun hasFileWithName(name: String): Boolean {
        val fileListData = viewModel.fileListStateful
        if (fileListData !is Success) return false
        // 第147批：大小写不敏感比较（SD 卡/FAT 卷上 A.txt 与 a.txt 同一文件）：原精确相等在不敏感卷绕过
        // 对话框、到 CreateFileJob 才抛 FileAlreadyExists 弹错误流。对话框已有「已存在」明确提示，
        // 此处统一不敏感拦截；本地 ext4 大小写敏感卷至多多拦大小写变体名（罕见且无数据风险）。
        return FileNameConflict.hasCaseInsensitiveConflict(name, fileListData.value.map { it.name })
    }

    // 第314批：单文件改名排除自身旧名后的重名判定，仅大小写变化不再自撞；新建调用仍走 hasFileWithName 全量口径
    override fun hasFileWithNameExcluding(name: String, ownName: String?): Boolean {
        if (ownName == null) return hasFileWithName(name)
        val fileListData = viewModel.fileListStateful
        if (fileListData !is Success) return false
        return FileNameConflict.hasCaseInsensitiveConflictExcluding(name, fileListData.value.map { it.name }, ownName)
    }

    override fun renameFile(file: FileItem, newName: String) {
        FileJobService.rename(file.path, newName, requireContext())
        viewModel.selectFile(file, false)
    }

    override fun extractFile(file: FileItem) {
        // 第 67 批：本地 ZIP/CBZ 文件单条解压到当前目录走专用 Job（冲突/防穿越/取消清理）；
        // 其他归档仍走既有复制粘贴解压路径。
        val ext = file.name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)
        val path = file.path
        if ((ext == "zip" || ext == "cbz") && path.isLinuxPath && !viewModel.currentPath.fileSystem.isReadOnly) {
            FileJobService.extractZipHere(path, viewModel.currentPath, requireContext())
            return
        }
        copyFile(file.createDummyArchiveRoot())
    }

    override fun showCreateArchiveDialog(file: FileItem) {
        showCreateArchiveDialog(fileItemSetOf(file))
    }

    override fun showCreateZipDialog(file: FileItem) {
        showCreateZipDialog(fileItemSetOf(file))
    }

    override fun shareFile(file: FileItem) {
        shareFile(file.path, file.mimeType)
    }

    private fun shareFile(path: Path, mimeType: MimeType) {
        shareFiles(listOf(path), listOf(mimeType))
    }

    // 第555批：回传 (是否启动成功, 截断提示行)——失败时内层已把截断行与失败行合并弹出（不再单独弹截断行被失败盖掉），
    // 成功时截断行交外层与通配提示合并；未超限两个调用方路径逐值不变（截断行恒空）。
    private fun shareFiles(paths: List<Path>, mimeTypes: List<MimeType>): Pair<Boolean, String> {
        // 第315批：批量分享上限截断（见 ShareAccessRules.MAX_SHARE_FILES），超限仅分享前 N 项并提示余下数，
        // 避免数千 URI 塞入跨进程事务必失败且无提示；未超限逐值不变。
        val rules = me.zhanghai.android.files.util.ShareAccessRules
        val truncatedPaths: List<Path>
        val truncatedMimes: List<MimeType>
        var truncatedLine555 = ""
        if (rules.shouldTruncateShare(paths.size)) {
            truncatedPaths = paths.take(rules.MAX_SHARE_FILES)
            truncatedMimes = mimeTypes.take(rules.MAX_SHARE_FILES)
            truncatedLine555 = rules.shareTruncatedLine(paths.size)
        } else {
            truncatedPaths = paths
            truncatedMimes = mimeTypes
        }
        val uris = truncatedPaths.map { it.fileProviderUri }
        // 第292批：chooser 标题取首文件名（多文件标注总数）经 ShareAccessRules 截断，
        // 不以 null 标题只显示系统默认分享字样；无应用时走既有活动未找到提示（单文件亦明确类别）
        val firstName = truncatedPaths.firstOrNull()?.name?.toString()
        val title = me.zhanghai.android.files.util.ShareAccessRules.shareTitle(firstName, truncatedPaths.size)
        val intent = uris.createSendStreamIntent(truncatedMimes)
            .withChooser(title.ifEmpty { null })
        return try {
            startActivity(intent)
            Pair(true, truncatedLine555)
        } catch (e: android.content.ActivityNotFoundException) {
            // 第555批：失败计数取实际尝试数（截断后件数），截断行与失败行合并一行（见 shareFeedbackLine555）
            val failedLine555 = rules.shareResultLine(me.zhanghai.android.files.util.ShareAccessRules.ShareOutcome.FAILED, rules.attemptedShareCount(paths.size))
            showToast(rules.shareFeedbackLine555(truncatedLine555, failedLine555))
            Pair(false, truncatedLine555)
        }
    }

    override fun copyPath(file: FileItem) {
        copyPath(file.path)
    }

    override fun addBookmark(file: FileItem) {
        addBookmark(file.path)
    }

    private fun addBookmark() {
        addBookmark(currentPath)
    }

    private fun addBookmark(path: Path) {
        // 第 161 批：归档内部路径不能持久书签（点击时归档未打开会失效且显示已失效误导），
        // 与本文件其余归档守卫同口径直接拒绝并提示；本地路径仍按路径去重。
        val isArchive = path.isArchivePath
        val isLinux = path.isLinuxPath
        if (!BookmarkEntryRules.isPersistableBookmarkPath(isLinux, isArchive)) {
            showToast(getString(R.string.file_add_bookmark_unsupported), android.widget.Toast.LENGTH_LONG)
            return
        }
        val added = BookmarkDirectories.add(BookmarkDirectory(null, path))
        if (added) {
            showToast(R.string.file_add_bookmark_success)
        } else {
            showToast(getString(R.string.file_add_bookmark_already_exists), android.widget.Toast.LENGTH_LONG)
        }
    }

    override fun createShortcut(file: FileItem) {
        createShortcut(file.path, file.mimeType)
    }

    private fun createShortcut() {
        createShortcut(currentPath, MimeType.DIRECTORY)
    }

    private fun createShortcut(path: Path, mimeType: MimeType) {
        // 第 161 批：仅本地路径可建桌面快捷方式（归档内部路径在外部启动器回调时归档文件系统
        // 状态未必可用，点击会打开不存在的位置）；拒绝时给出明确提示而非静默建失效快捷。
        val isArchive = path.isArchivePath
        val isLinux = path.isLinuxPath
        if (!BookmarkEntryRules.isCreatableShortcutPath(isLinux, isArchive)) {
            showToast(getString(R.string.file_create_shortcut_unsupported), android.widget.Toast.LENGTH_LONG)
            return
        }
        val context = requireContext()
        val isDirectory = mimeType == MimeType.DIRECTORY
        val shortcutInfo = ShortcutInfoCompat.Builder(context, path.toString())
            .setShortLabel(path.name)
            .setIntent(
                if (isDirectory) {
                    FileListActivity.createViewIntent(path)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                } else {
                    OpenFileActivity.createIntent(path, mimeType)
                }
            )
            .setIcon(
                IconCompat.createWithResource(
                    context, if (isDirectory) {
                        R.mipmap.directory_shortcut_icon
                    } else {
                        R.mipmap.file_shortcut_icon
                    }
                )
            )
            .build()
        // 第229批：先查启动器是否支持固定快捷，不支持时明确提示而非静默无操作。
        if (!BookmarkEntryRules.shouldRequestPinShortcut(ShortcutManagerCompat.isRequestPinShortcutSupported(context))) {
            showToast(getString(R.string.file_create_shortcut_unsupported_launcher), android.widget.Toast.LENGTH_LONG)
            return
        }
        ShortcutManagerCompat.requestPinShortcut(context, shortcutInfo, null)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            showToast(R.string.shortcut_created)
        }
    }

    override fun showPropertiesDialog(file: FileItem) {
        FilePropertiesDialogFragment.show(file, this)
    }

    override fun showHashCheckDialog(file: FileItem) {
        val path = file.path
        if (!path.isLinuxPath) return
        val absPath = path.toFile().absolutePath
        val dialog = FileHashDialog.createDialog(requireContext(), file.name, absPath)
        dialog.show()
    }

    override fun showFolderUsageDialog(file: FileItem) {
        val path = file.path
        if (!path.isLinuxPath) return
        val absPath = path.toFile().absolutePath
        val dialog = FolderUsageDialog.createDialog(requireContext(), absPath, file.name)
        dialog.show()
    }

    private fun showBatchRenameDialog(files: FileItemSet) {
        val localFiles = files.filter { it.path.isLinuxPath && !it.path.fileSystem.isReadOnly }
        if (localFiles.isEmpty()) return
        val dialog = BatchRenameDialog.createDialog(requireContext(), localFiles)
        dialog.show()
    }

    private fun showCreateFileDialog() {
        CreateFileDialogFragment.show(this)
    }

    override fun createFile(name: String) {
        val path = currentPath.resolve(name)
        FileJobService.create(path, false, requireContext())
    }

    private fun showCreateDirectoryDialog() {
        CreateDirectoryDialogFragment.show(this)
    }

    override fun createDirectory(name: String) {
        val path = currentPath.resolve(name)
        FileJobService.create(path, true, requireContext())
    }

    override val currentPath: Path
        get() = viewModel.currentPath

    override fun navigateToRoot(path: Path) {
        collapseSearchView()
        viewModel.resetTo(path)
    }

    override fun navigateToDefaultRoot() {
        navigateToRoot(Settings.FILE_LIST_DEFAULT_DIRECTORY.valueCompat)
    }

    override fun observeCurrentPath(owner: LifecycleOwner, observer: (Path) -> Unit) {
        viewModel.currentPathLiveData.observe(owner, observer)
    }

    override fun closeNavigationDrawer() {
        binding.drawerLayout?.closeDrawer(GravityCompat.START)
    }

    private fun ensureStorageAccess() {
        if (viewModel.isStorageAccessRequested) {
            return
        }
        // 第 157 批：拒绝后同会话不再在 onResume 重复弹窗（原每次返回都重弹形成死循环引导）
        if (!StorageAccessRules.shouldPromptAgain(viewModel.storagePromptCount, false)) {
            return
        }
        viewModel.storagePromptCount = StorageAccessRules.clampPromptCount(viewModel.storagePromptCount + 1)
        if (Environment::class.supportsExternalStorageManager()) {
            if (!Environment.isExternalStorageManager()) {
                ShowRequestAllFilesAccessRationaleDialogFragment.show(this)
                viewModel.isStorageAccessRequested = true
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                if (shouldShowRequestPermissionRationale(
                        android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                    )) {
                    ShowRequestStoragePermissionRationaleDialogFragment.show(this)
                } else {
                    requestStoragePermission()
                }
                viewModel.isStorageAccessRequested = true
            }
        }
    }

    override fun onShowRequestAllFilesAccessRationaleResult(shouldRequest: Boolean) {
        if (shouldRequest) {
            requestAllFilesAccess()
        } else {
            viewModel.isStorageAccessRequested = false
            // This isn't an onActivityResult() callback so it's not delivered before calling
            // onResume(), and we need to do this manually.
            ensureNotificationPermission()
        }
    }

    private fun requestAllFilesAccess() {
        requestAllFilesAccessLauncher.launch(Unit)
    }

    private fun onRequestAllFilesAccessResult(isGranted: Boolean) {
        viewModel.isStorageAccessRequested = false
        if (isGranted) {
            refresh()
        }
    }

    override fun onShowRequestStoragePermissionRationaleResult(shouldRequest: Boolean) {
        if (shouldRequest) {
            requestStoragePermission()
        } else {
            viewModel.isStorageAccessRequested = false
        }
    }

    private fun requestStoragePermission() {
        requestStoragePermissionLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }

    private fun onRequestStoragePermissionResult(isGranted: Boolean) {
        if (isGranted) {
            viewModel.isStorageAccessRequested = false
            refresh()
        } else if (shouldShowRequestPermissionRationale(
            android.Manifest.permission.WRITE_EXTERNAL_STORAGE
        )) {
            ShowRequestStoragePermissionRationaleDialogFragment.show(this)
        } else {
            ShowRequestStoragePermissionInSettingsRationaleDialogFragment.show(this)
        }
    }

    override fun onShowRequestStoragePermissionInSettingsRationaleResult(shouldRequest: Boolean) {
        if (shouldRequest) {
            requestStoragePermissionInSettings()
        } else {
            viewModel.isStorageAccessRequested = false
        }
    }

    private fun requestStoragePermissionInSettings() {
        requestStoragePermissionInSettingsLauncher.launch(Unit)
    }

    private fun onRequestStoragePermissionInSettingsResult(isGranted: Boolean) {
        viewModel.isStorageAccessRequested = false
        if (isGranted) {
            refresh()
        }
    }

    private fun ensureNotificationPermission() {
        if (viewModel.isNotificationPermissionRequested) {
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // 第345批：通知引导同会话只弹一轮（与存储第157批同口径），取消后不再经 onResume 反复重弹
            if (!StorageAccessRules.shouldPromptAgain(viewModel.notificationPromptCount, false)) {
                return
            }
            viewModel.notificationPromptCount = StorageAccessRules.clampPromptCount(viewModel.notificationPromptCount + 1)
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED) {
                if (shouldShowRequestPermissionRationale(
                        android.Manifest.permission.POST_NOTIFICATIONS
                    )) {
                    ShowRequestNotificationPermissionRationaleDialogFragment.show(this)
                } else {
                    requestNotificationPermission()
                }
                viewModel.isNotificationPermissionRequested = true
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onShowRequestNotificationPermissionRationaleResult(shouldRequest: Boolean) {
        if (shouldRequest) {
            requestNotificationPermission()
        } else {
            viewModel.isNotificationPermissionRequested = false
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun requestNotificationPermission() {
        requestNotificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun onRequestNotificationPermissionResult(isGranted: Boolean) {
        if (isGranted) {
            viewModel.isNotificationPermissionRequested = false
        } else if (shouldShowRequestPermissionRationale(
            android.Manifest.permission.POST_NOTIFICATIONS
        )) {
            ShowRequestNotificationPermissionRationaleDialogFragment.show(this)
        } else {
            ShowRequestNotificationPermissionInSettingsRationaleDialogFragment.show(this)
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onShowRequestNotificationPermissionInSettingsRationaleResult(
        shouldRequest: Boolean
    ) {
        if (shouldRequest) {
            requestNotificationPermissionInSettings()
        } else {
            viewModel.isNotificationPermissionRequested = false
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun requestNotificationPermissionInSettings() {
        requestNotificationPermissionInSettingsLauncher.launch(Unit)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun onRequestNotificationPermissionInSettingsResult(isGranted: Boolean) {
        if (isGranted) {
            viewModel.isNotificationPermissionRequested = false
        }
    }

    companion object {
        private val TEXT_APPLICATION_MIME_TYPES = setOf(
            "application/json", "application/ld+json", "application/xml", "application/xhtml+xml",
            "application/javascript", "application/x-javascript", "application/ecmascript",
            "application/typescript", "application/x-sh", "application/x-shellscript",
            "application/x-yaml", "application/yaml", "application/toml", "application/sql",
            "application/x-ndjson", "application/x-httpd-php", "application/x-properties"
        )
        private val TEXT_FILE_EXTENSIONS = setOf(
            "md", "markdown", "mdx", "json", "xml", "yaml", "yml", "toml", "ini", "conf", "cfg",
            "properties", "log", "csv", "tsv", "nfo", "srt", "ass", "vtt", "lrc",
            "html", "htm", "css", "scss", "less", "js", "mjs", "cjs", "jsx", "ts", "tsx",
            "kt", "kts", "java", "py", "rb", "go", "rs", "c", "h", "cpp", "hpp", "cs",
            "sh", "bash", "zsh", "bat", "ps1", "sql", "gradle", "patch", "diff", "env"
        )

        private const val ACTION_VIEW_DOWNLOADS =
            "me.zhanghai.android.files.intent.action.VIEW_DOWNLOADS"

        private const val IMAGE_VIEWER_ACTIVITY_PATH_LIST_SIZE_MAX = 1000
    }

    private class RequestAllFilesAccessContract : ActivityResultContract<Unit, Boolean>() {
        @RequiresApi(Build.VERSION_CODES.R)
        override fun createIntent(context: Context, input: Unit): Intent =
            Environment::class.createManageAppAllFilesAccessPermissionIntent(context.packageName)

        @RequiresApi(Build.VERSION_CODES.R)
        override fun parseResult(resultCode: Int, intent: Intent?): Boolean =
            Environment.isExternalStorageManager()
    }

    private class RequestPermissionInSettingsContract(private val permissionName: String)
        : ActivityResultContract<Unit, Boolean>() {
        override fun createIntent(context: Context, input: Unit): Intent =
            Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            )

        override fun parseResult(resultCode: Int, intent: Intent?): Boolean =
            application.checkSelfPermissionCompat(permissionName) ==
                PackageManager.PERMISSION_GRANTED
    }

    @Parcelize
    class Args(val intent: Intent) : ParcelableArgs

    private class Binding private constructor(
        val root: View,
        val drawerLayout: DrawerLayout? = null,
        val persistentDrawerLayout: PersistentDrawerLayout? = null,
        val persistentBarLayout: PersistentBarLayout,
        val appBarLayout: CoordinatorAppBarLayout,
        val toolbar: Toolbar,
        val overlayToolbar: Toolbar,
        val breadcrumbLayout: BreadcrumbLayout,
        val contentLayout: ViewGroup,
        val progress: ProgressBar,
        val errorText: TextView,
        val errorLayout: android.view.View,
        val errorRetryButton: android.widget.Button,
        val emptyView: View,
        val swipeRefreshLayout: SwipeRefreshLayout,
        val recyclerView: RecyclerView,
        val bottomBarLayout: ViewGroup,
        val bottomToolbar: Toolbar,
        val speedDialView: SpeedDialView
    ) {
        companion object {
            fun inflate(
                inflater: LayoutInflater,
                root: ViewGroup?,
                attachToRoot: Boolean
            ): Binding {
                val binding = FileListFragmentBinding.inflate(inflater, root, attachToRoot)
                val bindingRoot = binding.root
                val includeBinding = FileListFragmentIncludeBinding.bind(bindingRoot)
                val appBarBinding = FileListFragmentAppBarIncludeBinding.bind(bindingRoot)
                val contentBinding = FileListFragmentContentIncludeBinding.bind(bindingRoot)
                val bottomBarBinding = FileListFragmentBottomBarIncludeBinding.bind(bindingRoot)
                val speedDialBinding = FileListFragmentSpeedDialIncludeBinding.bind(bindingRoot)
                return Binding(
                    bindingRoot, includeBinding.drawerLayout, includeBinding.persistentDrawerLayout,
                    includeBinding.persistentBarLayout, appBarBinding.appBarLayout,
                    appBarBinding.toolbar, appBarBinding.overlayToolbar,
                    appBarBinding.breadcrumbLayout, contentBinding.contentLayout,
                    contentBinding.progress, contentBinding.errorText, contentBinding.errorLayout, contentBinding.errorRetryButton, contentBinding.emptyView,
                    contentBinding.swipeRefreshLayout, contentBinding.recyclerView,
                    bottomBarBinding.bottomBarLayout, bottomBarBinding.bottomToolbar,
                    speedDialBinding.speedDialView
                )
            }
        }
    }

    private class MenuBinding private constructor(
        val menu: Menu,
        val searchItem: MenuItem,
        val viewSortItem: MenuItem,
        val viewListItem: MenuItem,
        val viewGridItem: MenuItem,
        val sortByNameItem: MenuItem,
        val sortByTypeItem: MenuItem,
        val sortBySizeItem: MenuItem,
        val sortByLastModifiedItem: MenuItem,
        val sortOrderAscendingItem: MenuItem,
        val sortDirectoriesFirstItem: MenuItem,
        val viewSortPathSpecificItem: MenuItem,
        val selectAllItem: MenuItem,
        val showHiddenFilesItem: MenuItem,
        val searchFilterItem: MenuItem,
        val navigateUpItem: MenuItem
    ) {
        companion object {
            fun inflate(menu: Menu, inflater: MenuInflater): MenuBinding {
                inflater.inflate(R.menu.file_list, menu)
                return MenuBinding(
                    menu, menu.findItem(R.id.action_search), menu.findItem(R.id.action_view_sort),
                    menu.findItem(R.id.action_view_list), menu.findItem(R.id.action_view_grid),
                    menu.findItem(R.id.action_sort_by_name),
                    menu.findItem(R.id.action_sort_by_type),
                    menu.findItem(R.id.action_sort_by_size),
                    menu.findItem(R.id.action_sort_by_last_modified),
                    menu.findItem(R.id.action_sort_order_ascending),
                    menu.findItem(R.id.action_sort_directories_first),
                    menu.findItem(R.id.action_view_sort_path_specific),
                    menu.findItem(R.id.action_select_all),
                    menu.findItem(R.id.action_show_hidden_files),
                    menu.findItem(R.id.action_search_filter), menu.findItem(R.id.action_navigate_up)
                ).also { binding ->
                    // 第239批：搜索筛选入口初次创建默认隐藏，进入搜索展开态后由 updateViewSortMenuItems 显示
                    binding.searchFilterItem.isVisible = false
                    // 第260批：返回上级菜单项初次创建随面包屑可达性判定显隐，避免与面包屑上级入口双显
                    binding.navigateUpItem.isVisible = false
                }
            }
        }
    }
}
