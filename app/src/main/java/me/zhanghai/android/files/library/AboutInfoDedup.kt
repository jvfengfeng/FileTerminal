package me.zhanghai.android.files.library

// 第258批：关于页去重纯逻辑——仅决定同屏文案显隐，不读 Android 资源、不拼版本号。
// 版本行：标题（版本）与副行（app_version 已含版本号加括号内构建号）同框同义，只显示数值副行；
// 仓库入口：应用仓库行与作者区第一行同为上游仓库链接，保留应用行（产品归属）隐藏作者区重复行。
object AboutInfoDedup {
    // 第541批：版本号读屏纯逻辑——258 起副行非空时标题隐藏只留版本号裸值，读屏只剩数字串无标签，与同页其余行均带标题读法分叉；
    // 此口径本地化标题由调用方传入（关于页 Version 字样），拼「标题，版本号」读屏；版本号空回空串、标题空只回版本号。视觉只留版本号不变。
    fun versionValueContentDescription541(versionTitle: String?, versionValue: String?): String {
        val title541 = versionTitle?.trim().orEmpty()
        val value541 = versionValue?.trim().orEmpty()
        return when {
            value541.isEmpty() -> ""
            title541.isEmpty() -> value541
            else -> title541 + "，" + value541
        }
    }
    fun shouldShowVersionTitle(versionValue: String): Boolean = versionValue.isBlank()
    fun shouldShowAuthorRepoRow(appRepoVisible: Boolean): Boolean = !appRepoVisible
    // 第455批：许可条目头行纯逻辑——原头行把名称与完整URL同行平铺、div仅有body的overflow-wrap兜不住长URL中段，
    // 长名条目(如33字全名加61字URL)被横向截断且与下行许可文本无空行分隔难分段；此口径头行分三段：
    // 名称段、URL段(空回空串、与名称同值时不重复拼)、版权段(空回空串)，渲染点只消费此口径拼HTML不自行拼串。
    fun licenseHeadName455(name: String?): String = name?.trim().orEmpty()

    fun licenseHeadUrl455(name: String?, url: String?): String {
        val urlText455 = url?.trim().orEmpty()
        if (urlText455.isEmpty()) return ""
        return if (urlText455 == name?.trim().orEmpty()) "" else urlText455
    }

    fun licenseHeadCopyright455(copyright: String?): String = copyright?.trim().orEmpty()
}
