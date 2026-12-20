# 以 Material Files v1.7.0 为底座分支

表面身份需要一个成熟、可信、被长期当作普通文件管理器的成品，因此 fork `zhanghai/MaterialFiles` 的 **v1.7.0** 标签（GPL-3.0、Kotlin、compileSdk 34、build-tools 34.0.0），而不是从零编写。不选更新的 master：它要求 compileSdk 37、NDK 30、Gradle 9.6，与本机已有的 android-34 工具链不符且过新；也不选 Fossify：其主线要求 AGP 9.4.1 / compileSdk 36，构建风险高。作为分支，我们移除全部网络存储（SMB/FTP/SFTP/WebDAV）入口、Firebase/统计代码与 INTERNET 权限。代价：受 GPL-3.0 约束，若对外分发修改版须提供源码（仅自用无此义务）。
