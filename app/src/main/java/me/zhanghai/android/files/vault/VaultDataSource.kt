/*
 * 保险箱文件的 Media3 DataSource：经 VaultManager 的分块解密读取器按需解密，
 * 支持任意位置 seek（拖动进度条只读取对应分块）。
 */

package me.zhanghai.android.files.vault

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException

@UnstableApi
class VaultDataSource : DataSource {
    private var reader: VaultFileReader? = null
    private var uri: Uri? = null
    private var position = 0L

    override fun addTransferListener(transferListener: TransferListener) {
        // 本地解密读取，不需要传输进度回调
    }

    override fun open(dataSpec: DataSpec): Long {
        close()
        val nodeId = dataSpec.uri.authority
            ?: dataSpec.uri.schemeSpecificPart?.trimStart('/')
            ?: throw IOException("Invalid vault uri: ${dataSpec.uri}")
        val opened = VaultManager.openReader(nodeId) ?: throw IOException("Vault file unavailable")
        val start = dataSpec.position
        if (start > opened.size) {
            opened.close()
            throw IOException("Position out of range")
        }
        reader = opened
        uri = dataSpec.uri
        position = start
        return opened.size - start
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) {
            return 0
        }
        val current = reader ?: return C.RESULT_END_OF_INPUT
        val read = current.read(position, buffer, offset, length)
        if (read < 0) {
            return C.RESULT_END_OF_INPUT
        }
        position += read
        return read
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        reader?.close()
        reader = null
        uri = null
    }
}

@UnstableApi
class VaultDataSourceFactory : DataSource.Factory {
    override fun createDataSource(): DataSource = VaultDataSource()
}
