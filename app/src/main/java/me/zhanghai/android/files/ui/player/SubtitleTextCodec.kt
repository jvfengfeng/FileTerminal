package me.zhanghai.android.files.ui.player

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** 外挂字幕文本解码纯逻辑（第 170 批）：BOM → 严格 UTF-8 → GBK → Latin-1，与阅读器口径一致。
 *  第 119 批口径只做严格 UTF-8：国内大量 GBK 字幕严格解码失败后在延迟调整路径回退原文件 Uri
 *  （Media3 按 UTF-8 解码乱码）、在搜索路径读文本直接抛错变空列表（误报解析不到台词）。本解码器把
 *  非 UTF-8 外挂字幕在应用层转成 UTF-8 文本再交给 Media3 与搜索解析，GBK 与 Latin-1 不再乱码或误报空。
 *  仅处理已读入的字节数组，不做文件 IO；调用方只传本地外挂字幕文件字节，不触保险箱明文。 */
object SubtitleTextCodec {

    /** 解码状态：OK=严格 UTF-8（含 BOM 剥离后）成功；RECOVERED=非 UTF-8 经 GBK 或 Latin-1 恢复。 */
    enum class Status { OK, RECOVERED }

    data class Decoded(val text: String, val status: Status)

    fun decode(bytes: ByteArray): Decoded {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return Decoded(String(bytes, 3, bytes.size - 3, Charsets.UTF_8), Status.OK)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return Decoded(String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE), Status.RECOVERED)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return Decoded(String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE), Status.RECOVERED)
        }
        return try {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            Decoded(decoder.decode(ByteBuffer.wrap(bytes)).toString(), Status.OK)
        } catch (e: Exception) {
            try {
                Decoded(String(bytes, charset("GBK")), Status.RECOVERED)
            } catch (e2: Exception) {
                Decoded(String(bytes, Charsets.ISO_8859_1), Status.RECOVERED)
            }
        }
    }

    /** 是否需要把非 UTF-8 字幕写成 UTF-8 副本（延迟调整路径用）：RECOVERED 时需要，OK 时原文本即可。 */
    fun needsUtf8Copy(decoded: Decoded): Boolean = decoded.status == Status.RECOVERED

    /** 字幕文件不可读或内容为空时的统一提示（搜索弹窗与加载失败共用口径，避免笼统的解析不到台词）。 */
    fun unreadableHint(): String = "字幕文件不可读或为空（可能已损坏、被移动或编码不支持），无法搜索台词。"

    /** 字幕已读到但解析不到任何 cue 的提示（搜索弹窗用，与不可读区分）。 */
    fun noCuesHint(): String = "字幕已加载但解析不到任何台词条目（可能不是有效的 .srt/.vtt，或文件已损坏）。"
}
