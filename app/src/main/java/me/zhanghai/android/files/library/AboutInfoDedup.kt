package me.zhanghai.android.files.library

// 第258批：关于页去重纯逻辑——仅决定同屏文案显隐，不读 Android 资源、不拼版本号。
// 版本行：标题（版本）与副行（app_version 已含版本号加括号内构建号）同框同义，只显示数值副行；
// 仓库入口：应用仓库行与作者区第一行同为上游仓库链接，保留应用行（产品归属）隐藏作者区重复行。
object AboutInfoDedup {
    fun shouldShowVersionTitle(versionValue: String): Boolean = versionValue.isBlank()
    fun shouldShowAuthorRepoRow(appRepoVisible: Boolean): Boolean = !appRepoVisible
}
