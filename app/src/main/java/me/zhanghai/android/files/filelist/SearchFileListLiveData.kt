/*
 * Copyright (c) 2019 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filelist

import android.os.AsyncTask
import java8.nio.file.Path
import me.zhanghai.android.files.file.FileItem
import me.zhanghai.android.files.file.loadFileItem
import me.zhanghai.android.files.provider.common.search
import me.zhanghai.android.files.util.CloseableLiveData
import me.zhanghai.android.files.util.Failure
import me.zhanghai.android.files.util.Loading
import me.zhanghai.android.files.util.Stateful
import me.zhanghai.android.files.util.Success
import me.zhanghai.android.files.util.valueCompat
import java.io.IOException
import java.util.Collections
import java.util.HashSet
import java.util.concurrent.ExecutorService
import java.util.concurrent.Future

class SearchFileListLiveData(
    private val path: Path,
    private val query: String
) : CloseableLiveData<Stateful<List<FileItem>>>() {
    private var future: Future<Unit>? = null
    // 第214批：取消后旧任务的 postValue 竞态守卫——每次 loadValue 或 close 递增代次，后台回调先核代次再发
    @Volatile private var generation = 0
    // 第283批：已发出路径集合防符号链接别名/进度重发同路径重复入列（计数与列表重复虚高）
    private val seenPaths: MutableSet<String> = Collections.synchronizedSet(HashSet())

    init {
        loadValue()
    }

    fun loadValue() {
        generation++
        val myGeneration = generation
        seenPaths.clear()
        future?.cancel(true)
        value = Loading(emptyList())
        future = (AsyncTask.THREAD_POOL_EXECUTOR as ExecutorService).submit<Unit> {
            val fileList = mutableListOf<FileItem>()
            try {
                path.search(query, INTERVAL_MILLIS) { paths: List<Path> ->
                    for (path in paths) {
                        // 第283批：同路径已入列则跳过（符号链接别名、进度重发），保持首次顺序与计数一致
                        if (!seenPaths.add(path.toString())) continue
                        val fileItem = try {
                            path.loadFileItem()
                        } catch (e: IOException) {
                            e.printStackTrace()
                            // TODO: Support file without information.
                            continue
                        }
                        fileList.add(fileItem)
                    }
                    if (generation == myGeneration) postValue(Loading(fileList.toList()))
                }
                if (generation == myGeneration) postValue(Success(fileList))
            } catch (e: Exception) {
                // 第214批：已取消代次的失败不再回写（恢复时序与现口径不变，同代次失败照常 Failure）
                // 第283批：失败时保留已加载的部分结果（原读 valueCompat 在首回调前可能为初始 Loading 空表而丢已扫命中），无命中时为已发出的部分快照
                if (generation == myGeneration) postValue(Failure(fileList.toList(), e))
            }
        }
    }

    override fun close() {
        generation++
        future?.cancel(true)
    }

    companion object {
        private const val INTERVAL_MILLIS = 500L
    }
}
