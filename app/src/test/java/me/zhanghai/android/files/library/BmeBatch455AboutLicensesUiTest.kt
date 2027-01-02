package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

/** 第455批 开源许可与关于界面 UI 复查纯逻辑单测（手工逐字复核，脚本实测长度）。 */
class BmeBatch455AboutLicensesUiTest {

    @Test fun licenseHeadName() {
        // 名称原样去首尾空白；null与空白回空串，渲染点不渲染该段
        assertEquals("Floating Action Button Speed Dial", AboutInfoDedup.licenseHeadName455("Floating Action Button Speed Dial"))
        assertEquals("Coil", AboutInfoDedup.licenseHeadName455("  Coil  "))
        assertEquals("", AboutInfoDedup.licenseHeadName455(null))
        assertEquals("", AboutInfoDedup.licenseHeadName455("   "))
        assertEquals("", AboutInfoDedup.licenseHeadName455(""))
    }

    @Test fun licenseHeadUrl() {
        // 长URL原样保留在独立段（渲染点单独成行加 anywhere 断行，不再与长名同行横截）
        val longUrl = "https://github.com/davemorrissey/subsampling-scale-image-view"
        assertEquals(61, longUrl.length)
        assertEquals(longUrl, AboutInfoDedup.licenseHeadUrl455("SubsamplingScaleImageView", longUrl))
        // URL与名称同值不重复拼（同值双写是原头行重复显示根源之一）
        assertEquals("", AboutInfoDedup.licenseHeadUrl455("https://example.com/x", "https://example.com/x"))
        // 两侧空白同值归一后仍判同值不拼
        assertEquals("", AboutInfoDedup.licenseHeadUrl455(" https://example.com/x ", "https://example.com/x"))
        // 空URL回空串不渲染空链接；null名称时URL照常保留
        assertEquals("", AboutInfoDedup.licenseHeadUrl455("Coil", ""))
        assertEquals("", AboutInfoDedup.licenseHeadUrl455("Coil", null))
        assertEquals("https://github.com/coil-kt/coil", AboutInfoDedup.licenseHeadUrl455(null, "https://github.com/coil-kt/coil"))
    }

    @Test fun licenseHeadCopyrightAndRegression() {
        // 版权原样去首尾空白；null与空白回空串（头行不再与正文首行无空行同串重排问题仅收口为空判断）
        assertEquals("Copyright 1994 Oracle and/or its affiliates", AboutInfoDedup.licenseHeadCopyright455("Copyright 1994 Oracle and/or its affiliates"))
        assertEquals("", AboutInfoDedup.licenseHeadCopyright455(null))
        assertEquals("", AboutInfoDedup.licenseHeadCopyright455("  "))
        // 第258批关于页去重回归不变
        assertEquals(false, AboutInfoDedup.shouldShowVersionTitle("1.10.341 (496)"))
        assertEquals(true, AboutInfoDedup.shouldShowVersionTitle(""))
        assertEquals(false, AboutInfoDedup.shouldShowAuthorRepoRow(true))
        assertEquals(true, AboutInfoDedup.shouldShowAuthorRepoRow(false))
    }
}
