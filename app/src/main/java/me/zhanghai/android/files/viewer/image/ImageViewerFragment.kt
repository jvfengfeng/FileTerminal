/*
 * Copyright (c) 2019 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.viewer.image

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.doOnPreDraw
import androidx.fragment.app.Fragment
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.viewpager2.widget.ViewPager2
import dev.chrisbanes.insetter.applySystemWindowInsetsToPadding
import java8.nio.file.Path
import kotlinx.parcelize.Parcelize
import kotlinx.parcelize.WriteWith
import me.zhanghai.android.files.R
import me.zhanghai.android.files.databinding.ImageViewerFragmentBinding
import me.zhanghai.android.files.file.fileProviderUri
import me.zhanghai.android.files.provider.common.delete
import me.zhanghai.android.files.library.ErrorMessageRules
import me.zhanghai.android.files.ui.DepthPageTransformer
import me.zhanghai.android.files.util.ParcelableArgs
import me.zhanghai.android.files.util.ParcelableListParceler
import me.zhanghai.android.files.util.ParcelableState
import me.zhanghai.android.files.util.args
import me.zhanghai.android.files.util.createSendImageIntent
import me.zhanghai.android.files.util.extraPath
import me.zhanghai.android.files.util.extraPathList
import me.zhanghai.android.files.util.finish
import me.zhanghai.android.files.util.getState
import me.zhanghai.android.files.util.mediumAnimTime
import me.zhanghai.android.files.util.putState
import me.zhanghai.android.files.util.showToast
import me.zhanghai.android.files.util.startActivitySafe
import me.zhanghai.android.files.util.withChooser
import me.zhanghai.android.systemuihelper.SystemUiHelper

class ImageViewerFragment : Fragment(), ConfirmDeleteDialogFragment.Listener {
    private val args by args<Args>()
    private val argsPaths by lazy { args.intent.extraPathList }

    private lateinit var paths: MutableList<Path>

    private lateinit var binding: ImageViewerFragmentBinding

    private lateinit var systemUiHelper: SystemUiHelper

    private lateinit var adapter: ImageViewerAdapter

    // 第418批：当前倍率短提示文案（回调内只比对该字段防旧延迟误删新文案）
    private var imageScaleHintText418: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        paths = (savedInstanceState?.getState<State>()?.paths ?: argsPaths).toMutableList()

        setHasOptionsMenu(true)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View =
        ImageViewerFragmentBinding.inflate(inflater, container, false)
            .also { binding = it }
            .root

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        if (paths.isEmpty()) {
            // TODO: Show a toast.
            finish()
            return
        }

        val activity = activity as AppCompatActivity
        activity.setSupportActionBar(binding.toolbar)
        activity.supportActionBar!!.setDisplayHomeAsUpEnabled(true)
        // Our app bar will draw the status bar background.
        activity.window.statusBarColor = Color.TRANSPARENT
        binding.appBarLayout.applySystemWindowInsetsToPadding(left = true, top = true, right = true)
        systemUiHelper = SystemUiHelper(
            activity, SystemUiHelper.LEVEL_IMMERSIVE, SystemUiHelper.FLAG_IMMERSIVE_STICKY
        ) { visible: Boolean ->
            binding.appBarLayout.animate()
                .alpha(if (visible) 1f else 0f)
                .translationY(if (visible) 0f else -binding.appBarLayout.bottom.toFloat())
                .setDuration(mediumAnimTime.toLong())
                .setInterpolator(FastOutSlowInInterpolator())
                .start()
        }
        // This will set up window flags.
        systemUiHelper.show()
        adapter = ImageViewerAdapter(viewLifecycleOwner, { systemUiHelper.toggle() }, { scale ->
            // 第418批：缩放倍率居中短提示（900ms 自清，与顶栏标题与副标题页码分居两端不叠）；
            // 放大时禁用 pager 横滑翻页（倍率回正恢复由 shouldAllowPagerSwipe418 同口径）。
            val hint418 = ImageViewerRules.scaleHintText418(scale)
            imageScaleHintText418 = hint418
            if (hint418.isNotEmpty()) {
                binding.scaleHint.postDelayed({ if (imageScaleHintText418 == hint418) { imageScaleHintText418 = ""; binding.scaleHint.text = "" } }, 900L)
            }
            binding.scaleHint.text = hint418
            binding.viewPager.isUserInputEnabled = ImageViewerRules.shouldAllowPagerSwipe418(scale)
        }).apply {
            replace(paths)
        }
        binding.viewPager.apply {
            // 1 is the default for the old androidx.viewpager.widget.ViewPager.
            offscreenPageLimit = 1
            adapter = this@ImageViewerFragment.adapter
            // ViewPager saves its position and will restore it later.
            setCurrentItem(ImageViewerRules.clampInitialIndex509(args.position, paths.size), false)
            setPageTransformer(DepthPageTransformer)
            registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                // 第286批：记录拖拽开始页，落回同页且在首尾时提示边界（纯逻辑判定，中间页与单页不弹）
                private var dragStartPage: Int = -1

                override fun onPageScrollStateChanged(state: Int) {
                    if (state == ViewPager2.SCROLL_STATE_DRAGGING) {
                        dragStartPage = binding.viewPager.currentItem
                    } else if (state == ViewPager2.SCROLL_STATE_IDLE && dragStartPage >= 0) {
                        val hint = ImageViewerRules.boundaryPagerHint(
                            binding.viewPager.currentItem, paths.size,
                            binding.viewPager.currentItem == dragStartPage
                        )
                        dragStartPage = -1
                        if (hint.isNotEmpty()) showToast(hint)
                    }
                }

                override fun onPageSelected(position: Int) {
                    updateTitle()
                }
            })
        }
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)

        if (paths.isEmpty()) {
            // We did finish the activity in onActivityCreated(), however we will still be called
            // here before the activity is actually finished.
            return
        }

        updateTitle()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putState(State(paths))
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateOptionsMenu(menu, inflater)

        inflater.inflate(R.menu.image_viewer, menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean =
        when (item.itemId) {
            R.id.action_delete -> {
                confirmDelete()
                true
            }
            R.id.action_share -> {
                share()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }

    private fun confirmDelete() {
        ConfirmDeleteDialogFragment.show(currentPath, this)
    }

    override fun delete(path: Path) {
        try {
            // 第 58 批：图片查看器删除同样移入本地回收站（非本地路径 FileJobService.trash 内部回退彻底删）
            me.zhanghai.android.files.filejob.FileJobService.trash(listOf(path), requireContext())
        } catch (e: Exception) {
            e.printStackTrace()
            showToast(ErrorMessageRules.describeFailure("删除", ImageViewerRules.ellipsizedTitle(path.fileName?.toString()), e))
            return
        }
        paths.removeAll(listOf(path))
        if (paths.isEmpty()) {
            finish()
            return
        }
        adapter.replace(paths)
        // ViewPager only asynchronously sets current item to 0, which isn't a desirable behavior
        // for us and will make updateTitle() crash for index out of bounds.
        // 第 150 批：经 ImageViewerRules 钳制，下标在新范围外（删末页）回退到新末页。
        val clamped = ImageViewerRules.clampIndexAfterDelete(binding.viewPager.currentItem, paths.size)
        if (clamped >= 0 && binding.viewPager.currentItem != clamped) {
            binding.viewPager.currentItem = clamped
        }
        updateTitle()
        // Work around blank screen due to ViewPager2.PageTransformer not being called (and thus the
        // next item keeps its 0 alpha) when we have offscreenPageLimit = 1.
        binding.viewPager.doOnPreDraw { binding.viewPager.requestTransform() }
    }

    private fun updateTitle() {
        val path = currentPath
        val fileName = path.fileName.toString()
        // 第263批：长文件名标题截断口径收归 ImageViewerRules（门控与 24 字上限同源），防折行挤压副标题与右侧菜单；短名原样。
        requireActivity().title = ImageViewerRules.ellipsizedTitle(fileName)
        binding.toolbar.contentDescription = ImageViewerRules.titleContentDescription536(fileName).ifEmpty { null }
        val size = paths.size
        // 第263批：副标题显隐同走纯逻辑（多于一张才显示页码计数，单张不设副标题）
        val subtitlePage435 = ImageViewerRules.subtitlePageAfterDelete509(ImageViewerRules.clampInitialIndex509(binding.viewPager.currentItem, size), size)
        binding.toolbar.subtitle = if (subtitlePage435 > 0) {
            getString(R.string.image_viewer_subtitle_format, subtitlePage435, size)
        } else {
            null
        }
    }

    private fun share() {
        val path = currentPath
        // 第443批：图片查看器分享选择器此前空标题只显系统默认分享字样，接收方与用户均看不到目标文件名，与文件列表分享标题（第292批）不一致；此口径走 ShareAccessRules.shareTitle 单文件截断（保扩展名），空名走 chooser 空回退（分享语境回 null 沿用系统默认字样，不回打开方式四字）
        val shareTitle443 = me.zhanghai.android.files.util.ShareAccessRules.shareTitle(path.fileName?.toString(), 1)
        val intent = path.fileProviderUri.createSendImageIntent()
            .apply { extraPath = path }
            .withChooser(shareTitle443.ifEmpty { null })
        startActivitySafe(intent)
    }

    private val currentPath: Path
        get() = paths[ImageViewerRules.clampIndexAfterDelete(binding.viewPager.currentItem, paths.size)]

    @Parcelize
    class Args(val intent: Intent, val position: Int) : ParcelableArgs

    @Parcelize
    private class State(val paths: @WriteWith<ParcelableListParceler> List<Path>) : ParcelableState
}
