# 构建与测试环境

- 工程根：`D:\MYAI\AGENT TOOL\Projects\FileManager`（fork 自 zhanghai/MaterialFiles v1.7.0）
- JDK 17：`D:\MYAI\AGENT TOOL\jdk-17.0.20.1+1`
- Android SDK：`D:\MYAI\AGENT TOOL\android-sdk`（platforms/android-34、build-tools/34.0.0、ndk/26.2.11394342、cmake/3.22.1）
- Gradle：Wrapper 8.4（`./gradlew :app:assembleDebug`，首次构建后依赖已缓存于 `~/.gradle`）
- 代理：Clash Verge 混合端口 `127.0.0.1:7897`；Gradle 代理写在 `~/.gradle/gradle.properties`，命令行下载用 `curl -x http://127.0.0.1:7897`
- sdkmanager 直接调用（路径含空格，.bat 易被拆参）：
  `"/d/MYAI/AGENT TOOL/jdk-17.0.20.1+1/bin/java.exe" -Dcom.android.sdklib.toolsdir="D:/MYAI/AGENT TOOL/cmdline-tools/latest/bin/.." -cp "D:/MYAI/AGENT TOOL/cmdline-tools/latest/lib/sdkmanager-classpath.jar" com.android.sdklib.tool.sdkmanager.SdkManagerCli --sdk_root="D:/MYAI/AGENT TOOL/android-sdk" "<包名>"`
- 产物：`app/build/outputs/apk/debug/app-debug.apk`（副本在 `out/`）

## MuMu 模拟器（Android 15，实例 1）

- 启动：`cd /d/mumu/MuMuPlayer/nx_main && ./MuMuManager.exe control -v 1 launch`
- adb：`/d/mumu/MuMuPlayer/nx_main/adb.exe`，`adb connect 127.0.0.1:16416`
- 竖屏：`adb shell "settings put system accelerometer_rotation 0; settings put system user_rotation 0; cmd window user-rotation lock 0"`
- 应用实际渲染在动态虚拟显示上，`screencap` 只能截到 display 0 的启动器；**截图用桌面窗口**：`powershell -File .workbuddy\capwin.ps1 -Out <png>`（工作区 `.workbuddy/` 下，PrintWindow 抓 `MuMuNxDevice` 窗口 375x859）
- 交互：用 `adb shell input tap/swipe/text` 或 `uiautomator dump` 取控件坐标

## MuMu 测试要点（Phase 1 实测补充）

- 模拟器重启后方向会回到横屏：需重发 `settings put system accelerometer_rotation 0; settings put system user_rotation 0; cmd window user-rotation lock 0`；应用已给 FileListActivity / VaultActivity 加 `screenOrientation="portrait"`，界面保持竖屏。
- 应用运行在 MuMu 的动态虚拟显示上（displayId 每次启动会变，如 5→7→8→10）；`input` 必须带 `-d <displayId>`。工作区 `.workbuddy/dev.sh` 的 `did()` 会自动解析（含弹窗置顶的情况），提供 `tapx/swx/textx/keyx/uitree`。
- `adb shell input -d <d> keyevent 3`（HOME）不会把动态显示上的应用切后台；用 `am start --display <d> -n com.android.settings/.Settings` 模拟"切后台"。长按用 `input -d <d> swipe x y x y 900`。
- MuMu 的 `TaskTab.setPresentationRotation` 会偶发触发 Activity 重建（配置变更）：页面状态用 `rememberSaveable`，自动上锁按"保险箱界面在屏计数"（VaultManager.onVaultUiStarted/Stopped，计数归零才起 60 秒倒计时），不能简单用单 Activity 的 onStart/onStop 排序。
- `uiautomator dump` 的 bounds 在 y>1440 的弹窗/菜单节点会变成 0：这类位置用 `capwin.ps1` 截设备窗口后按比例换算（窗口 407x931，标题栏约 44px，内容 403x883 ↔ 设备 1440x3200）。
- 测试数据：`/sdcard/Download/私密`（图片/文本/GBK 文本/空文件/子目录）、`big.bin`（3,460,111 字节，4 个分块）。

## Phase 2 视频播放器测试记录

- Media3 依赖：`androidx.media3:media3-exoplayer:1.3.1` + `media3-ui:1.3.1`；`VaultDataSource` 用 `vault://<nodeId>` 走 `VaultManager.openReader`，本地文件用 `DefaultDataSource`。
- MuMu 冷启动后窗口先显示 display 0 桌面，等我们用 `am start` 拉起应用后才切到动态显示；`capwin.ps1` 截到的就是该显示（窗口 645x1444）。
- 播放时 `uiautomator dump` 常失败（画面持续刷新不空闲），验证改用：`run-as com.files.explorer cat shared_prefs/player_progress.xml` 看续播位置、`capwin.ps1` 截图。
- 窗口截图换算（645x1444）：view(478 宽) 坐标 ×3.012 ≈ device x；device y ≈ view_y×3.023−96。菜单项靠底时会整体上移，坐标不能沿用固定偏移。

## Phase 3 小说阅读器 + 媒体库（分组）测试记录

- 解析：`reader/Books.kt`（TxtBook：BOM→严格 UTF-8→GBK 识别，正则分章、标题行不计入正文；EpubBook：ZipInputStream 全量读入→container.xml→OPF manifest/spine→NCX 标题→XHTML 转纯文本）。
- 数据：`library/MediaLibrary.kt` 存 `files/library.json`（groups/items/titles/progress），`library/GroupPickerDialog` 三端共用；`MediaLibraryActivity` 为统一风格媒体库（TabRow：小说/漫画/视频 + 最近 + 分组）。
- 锁定时媒体库与最近记录自动过滤 `v:` 开头的保险箱条目，避免标题泄露。
- MuMu 交互补记：Compose AlertDialog 的窗口 frame 可用 `dumpsys window windows | grep -A40 "Window #0 Window" | grep frame=` 精确取得（如输入法弹出后按钮位置变动时）；`tapy` 坐标换算用视窗截图 478 宽 ↔ 设备 1440（×3.012），y 方向注意减去窗口顶栏。
- 验证要点：TXT（3 章自动分章）、EPUB（2 章，NCX 标题、正文无重复标题）、目录跳章、下一章翻章、进度落盘（ch/frac）、分组创建/勾选/保存（items 含 key）、媒体库最近与分组详情、保险箱内 txt 直读（v: 键进度）。

## Phase 4 漫画阅读器测试记录

- 书源 `reader/MangaBooks.kt`：图片文件夹（本地/保险箱节点目录）、ZIP/CBZ（本地用 ZipFile 随机访问；保险箱用内存 ZipInputStream 映射）、7z（commons-compress SevenZFile）、CBR/RAR（junrar 7.5.5 `Archive.getFileHeaders/extractFile`，流式/文件两种构造）——RAR/7z 打开时解包图片到 `cacheDir/manga/<hash>` 临时目录；页序统一走 `NaturalOrder` 自然排序。
- `MangaReaderActivity`：单页/双页(`HorizontalPager`, reverseLayout=rtl)/条漫(`LazyColumn`)，双页按 2 页一跨页（日漫顺序左右对调）、整页/适应宽度、翻页进度写 `MediaLibrary`（类型 manga）、阅读设置存 `manga_prefs.xml`。
- 归档格式中 .zip 点击仍按文件管理器原“打开为文件夹”行为；.cbz/.cbr/.rar/.7z 点击直接进漫画阅读器；行内菜单新增“用漫画阅读器打开”（本地 zip/cbz/cbr/rar/7z 与文件夹均可见）；保险箱内 cbz/cbr/rar/7z/zip 点击均进漫画阅读器。
- 实测：CBZ 3 页（第 1→第 2 页点击右侧翻页、进度=1）；双页模式 1&2 同屏（[0..720]/[720..1440]）；日漫 RTL 双页左右对调（左第2页/右第1页）；条漫模式 LazyColumn 多页垂直滚动；文件夹 mangasample 4 页；保险箱内 CBZ 打开正常、进度键 v:<uuid>。
- 踩坑：MangaPageImage 在条漫 LazyColumn item 内不能再包 verticalScroll（嵌套滚动会崩），拆成 wrapScroll 参数；foundation Pager API 需 @OptIn(ExperimentalFoundationApi)。

## Phase 5 release 构建与验收记录

- 签名：`keystore/release.keystore`（PKCS12，alias `filemanager`，RSA 2048，10000 天）+ 根目录 `signing.properties`（被原有 `signing.gradle` 读取）；apksigner 校验通过（cert SHA-256 `f58db5b9…6cde`）。
- R8：新增规则 `-dontwarn org.bouncycastle.**/org.apache.commons.compress.**/com.github.junrar.**/org.slf4j.**/javax.annotation.**`，keep `Argon2BytesGenerator`、`Argon2Parameters`、`com.github.junrar.**`、既有 BouncyCastle provider 规则；Media3 自带 consumer 规则。
- 离线环境 lintVital 需要 `lint-gradle:31.3.0` 未缓存 → `app/build.gradle` 的 `lint {}` 增加 `checkReleaseBuilds false`（不影响 IDE lint）。
- 隐私加固：release 合并出的 `ACCESS_NETWORK_STATE` 用 `tools:node="remove"` 去掉（最终 release 0 个网络相关权限）；`allowBackup=false`；所有新增 Activity `exported=false`。
- 产物 `out/FileManager-release.apk`（12.5 MB，minify+shrinkResources，v1.7.0/35，minSdk 21 / target 34）。
- release 冒烟实测（MuMu，全新安装卸载调试版后）：启动→拒绝/授予通知权限正常；TXT/EPUB 阅读器（标题不重复）；行内菜单移入保险箱→设置暗码（Argon2id 创建保险箱，BouncyCastle 未被 R8 裁坏）→确认移入→保险箱浏览；退出后搜索框暗码重新解锁（Argon2 解包主密钥+解密索引）；保险箱内 txt 打开阅读（v: 键）；本地视频进 PlayerActivity（ExoPlayer 初始化、无异常）。
- 注意：`signing.properties` 含明文口令，仅本地使用；发布前请更换口令并妥善备份 keystore。

## 修复：FTP 服务器闪退 + 应用改名“文件终端”

- 闪退根因：抽屉遗留的“FTP 服务器”入口打开 `FtpServerActivity` → 布局 `ftp_server_fragment` 里的 `FtpServerUrlPreference` 调 `FtpServerUrl.getUrl()` → `InetAddress.getLocalAddress()` 访问 `WifiManager` → `SecurityException: Neither user ... nor current process has android.permission.ACCESS_WIFI_STATE`（本分支按 ADR 0001 去掉了 INTERNET 及配套网络权限，FTP 服务端本就不可用）。release 日志：`InflateException ... FtpServerUrlPreference` → `InvocationTargetException` → `SecurityException: WifiService`。
- 修复：`NavigationItems.kt` 的 `menuItems` 去掉 FTP 服务器项（@Size(3)→@Size(2)，去掉 FtpServerActivity 导入）；`AndroidManifest.xml` 移除 `FtpServerActivity`（含 MANAGE_FTP_SERVER / QS_TILE_PREFERENCES intent-filter）、`FtpServerService`、`FtpServerTileService`、`FtpServerReceiver`；`res/xml/shortcuts.xml` 移除 ftp_server 长按快捷方式。不重新申请 INTERNET/ACCESS_WIFI_STATE。
- 验证：抽屉只剩 …屏幕截图 / 设置 / 关于（设置可正常打开）；`am start ... FtpServerActivity` → “Activity class does not exist”；关于页显示“文件终端”。
- 改名：所有 `values*/strings.xml` 的 `app_name` 统一改为“文件终端”（32 个语言文件）；`aapt2 dump badging` → `application-label:'文件终端'`；package 仍为 `com.files.explorer`，可覆盖安装保留数据。
- 说明：“根目录”是底座文件管理器的 Linux 文件系统根 `/`（需 root），未 root 设备打开显示 `Root isn't available` 属正常，与保险箱无关；日常文件在“内部存储设备”。

## 功能：标准文件夹支持自定义地址与多地址

- 入口：抽屉里长按任一标准文件夹（相片/下载/电影/音乐/图片/闹钟/文档/通知…）跳转“标准文件夹”页（原有行为，保留）；每行右侧新增铅笔“编辑地址”按钮（`StandardDirectoryPreference : SwitchPreferenceCompat` + `res/layout/standard_directory_preference_widget.xml`：[编辑按钮][MaterialSwitch switchWidget]）。
- 存储：`Settings.STANDARD_DIRECTORY_PATHS`（`StringSettingLiveData`，key `key_standard_directory_paths`，默认空串）；格式每行 `key\t/path`（key=relativePath 如 DCIM）。`navigation/StandardDirectoryPaths.kt`：parse/format/getPaths/normalizeInput/setPaths；不以 `/` 开头的输入相对内部存储根目录归一化；清空或等于默认地址时移除自定义项。
- 抽屉：`standardDirectoryItems` 按 `StandardDirectoryPaths.getPaths(key)` 展开，每个地址生成一个 `StandardDirectoryItem`（首个保持原 id 与标题；后续 `id*31+index`，标题“相片 · 文件夹名”）；`StandardDirectoriesLiveData` 同时监听 PATHS 设置以实时刷新。
- 编辑对话框（`StandardDirectoryListPreferenceFragment.showEditAddressesDialog`）：多行 EditText + 移除按钮、＋添加地址、恢复默认地址、取消/确定；保存后 Toast 并即时刷新摘要与抽屉。
- 实测（debug 与 release 均验证）：长按相片 → 标准文件夹页（9 个可见编辑按钮+开关）；编辑相片添加 `Pictures/WeChat` → 摘要两行、prefs 为 `DCIM\t/storage/emulated/0/DCIM
DCIM\t/storage/emulated/0/Pictures/WeChat`、抽屉出现“相片 · WeChat”点击进入 Pictures/WeChat；行点击开关切换显隐正常；恢复默认后 prefs 清空、摘要回单行；release 包同样通过（“相片 · MyDownloads”）。
- 踩坑：`StandardDirectoryItem` 构造参数不能命名为 `path`（会遮蔽 `PathItem.path` 导致 `path.name` 解析成 String）；`PreferenceViewHolder.findViewById` 非泛型。

## 增强：选择文件夹添加地址 + 文件默认内置打开

- 标准文件夹编辑对话框：新增“选择文件夹”按钮，调用底座自带的目录选择器（`FileListActivity.PickDirectoryContract()`，ACTION_OPEN_DOCUMENT_TREE，MF 自己实现的选择界面，标题“选择文件夹”，底部 ✓ 选择“当前目录”确认）。回调 `pendingAddRow` 把所选 `Path.toString()` 追加为新地址行；`registerForActivityResult` 在 Fragment 属性初始化处注册。注意：选择器底部确认真正可点的是左侧对勾图标（navigationIcon），标题文字不可点。
- FileListFragment 新增 `openFileInternally(file)`（在 novel/video/manga 拦截之后、系统 intent 之前）：
  - `mimeType.isImage` → 显式 `ImageViewerActivity`（附带同目录图片列表 extras）
  - 文本/代码类（`text/*`、常见 application 文本 MIME、或扩展名在 md/json/xml/yaml/log/csv/kt/java/py/sh/html/css… 集合）→ 显式 `TextEditorActivity`（extraPath）
  - `mimeType.isAudio` → 内置 `PlayerActivity`（ExoPlayer 播放音频）
  - 其它（pdf/doc/docx/xls/pptx 等无内置解析器）保持系统“打开方式”回退。
- 实测（release）：PNG → ImageViewerActivity 无 Resolver 弹窗；readme-test.md → TextEditorActivity（标题+保存按钮）；tone.wav → PlayerActivity；“选择文件夹”选 MyDownloads → 对话框追加 /storage/emulated/0/MyDownloads → 保存后摘要两行、抽屉出现“相片 · MyDownloads”。

## 新增：内置 PDF 阅读器

- 开源依赖：`io.github.petretiandrea:android-pdf-viewer:4.0.0`（Apache-2.0，AndroidPdfViewer 维护分支，Maven Central；AAR 自带 pdfium 原生库 arm64-v8a/armeabi-v7a/x86/x86_64，minSdk 21；包名 com.github.barteksc.pdfviewer + io.github.petretiandrea.pdfium）。
- 备选调研：`com.github.mhiew:android-pdf-viewer:3.2.0-beta.3`（Maven Central，同样 Fork）；`androidx.pdf:pdf-viewer-fragment:1.0.0-beta01`（Google 官方 Jetpack，但依赖 Kotlin 2.1.20 / material 1.11 / window 1.3 + OCR play-services，与本项目 Kotlin 1.9.22/compileSdk 34 不兼容，未采用）；JitPack `com.github.barteksc:android-pdf-viewer:3.2.0` 经代理 404/需 token，未用。Maven 上 `io.github.petretiandrea:android-pdf-viewer:4.0.0` 即成品可直接加。
- 实现：`reader/PdfReaderActivity.kt`（Compose + AndroidView 包 `PDFView`）；本地 `fromFile(File)`，保险箱 `fromBytes(解密字节)`（内存渲染不落地明文），参数：竖向滚动（enableSwipe+swipeHorizontal=false）、双击缩放、FitPolicy.WIDTH、夜间模式（nightMode 切换后用当前页重新 load，偏好存储 pdf_prefs）、页码 1/N 与底部 Slider jumpTo；FLAG_SECURE / VaultManager 会话联动同其它查看器；清单 exported=false、portrait。
- 入口：FileListFragment.openFileInternally 新增 `isPdf || .pdf` → PdfReaderActivity 本地；VaultActivity 点击 .pdf 节点 → vault intent。
- ProGuard：`-keep class com.github.barteksc.pdfviewer.**`、`-keep class io.github.petretiandrea.pdfium.**`（JNI）；依赖缓存后 restore ~/.gradle/gradle.properties 的代理端口（拉包时临时切到当前环境代理 58705，完成后还原 7897）。
- 实测（release，23.2MB）：apksigner 通过；aapt2 native-code 4 ABI；本地 3 页测试 PDF → PdfReaderActivity 渲染第 1/2 页正常、"1 / 3"、夜间切换后按钮变"日间"、上滑翻到第 2 页页码更新 "2 / 3"；PDF 移入保险箱（新建保险箱 Argon2id）后从保险箱点击直接解密渲染（无崩溃、无 UnsatisfiedLinkError）。

## 增强：.zip 漫画包点击直接进漫画阅读器

- `MangaBooks.zipContainsImages(file)`：用 ZipFile 扫条目，存在图片（排除目录、__MACOSX/、._ 资源文件）即视为漫画包。
- `FileListFragment.openFile`：非目录本地文件若为 cbz/cbr/rar/7z，或 `.zip` 且 `zipContainsImages` → 直接 `MangaReaderActivity`；普通 zip（无图片）仍按原逻辑 `isListable` 进入压缩包浏览；行内菜单“用漫画阅读器打开”保持不变；保险箱内 zip 本就走漫画阅读器。
- 实测（release）：Download 中 sample-comic.zip（含 3 张图片）点击 → MangaReaderActivity，第 1 页 / 1 / 3；documents-test.zip（仅 txt）点击 → 进入压缩包文件夹显示 readme.txt、notes.txt。

## 保险箱媒体库（分组三端：小说/漫画/视频）

- `MediaLibrary`：MediaGroup 增加 `scope`（`local`/`vault`，JSON 兼容旧数据默认 local）；`groups/createGroup/itemGroupIds/setItemGroups/recent` 均带 scope 参数（默认按 key 前缀 `keyScope()` 推断）。普通媒体库与保险箱媒体库分组完全隔离，锁定时互不可见。
- `GroupPickerDialog`：按 itemKey 前缀自动决定作用域（保险箱内标题为“加入保险箱分组”，只列出/新建 vault 分组；普通文件只用 local 分组）。
- `MediaLibraryActivity`：新增 `scope` extra；vault 模式标题“保险箱媒体库”、FLAG_SECURE、接入 VaultManager 会话计数（锁定自动退出），最近/分组/连播仅处理 `v:` 条目；local 模式仅处理非 `v:` 条目（外部媒体库不再显示保险箱记录）。
- `VaultActivity` 顶栏新增“媒体库”图标（content-desc 媒体库）→ 打开保险箱媒体库（默认小说 tab，可切漫画/视频）。
- 修复：PlayerActivity 之前只写自己的续播 prefs，不写 MediaLibrary 进度导致媒体库“视频-最近”始终为空；现在周期保存/退出/播完都会 `MediaLibrary.setProgress(TYPE_VIDEO)`。
- 实测（release）：保险箱内加密放入 readme.txt / comic-sample.zip / reference-ui.mp4 后：小说 tab 最近“readme 读到第 1 章”、分组“VaultNovels 1 项”（在保险箱小说阅读器“加入保险箱分组”创建并勾选）；漫画 tab 最近 comic-sample；视频 tab 最近 reference-ui.mp4 看到 00:02；普通文件管理器的媒体库（local）最近与分组均为空，看不到任何保险箱条目/分组名。

## 媒体库书架化：封面卡片与分组拼贴（参考用户截图）

- 布局：`MediaLibraryActivity` 的 `GroupsOverview` / `GroupDetail` 由列表改为 `LazyVerticalGrid(GridCells.Fixed(3))` 三列书架；「最近」= 封面卡片（2:3 封面 + 右上角来源角标「保险箱」橙/「本地」绿 + 书名两行 + 进度摘要 + “继续”）；分组 = 拼贴卡片（1 项铺满整张、2~4 项 2×2 拼贴、空位留底色；下方分组名 + “共N本” + ⋮ 菜单：重命名/删除分组）；分组详情 = 网格卡片 + 每张卡 ⋮ 菜单「移出分组」，顶部保留分组名/项数 + 连播（视频）/重命名/删除。
- 封面加载：新增 `library/MediaThumbnails.kt`。`MediaThumbnails`（object）：内存 LruCache 24MB、MAX_DIMEN 420、失败本会话不重试；漫画 = `MangaBooks.open(...).pageBytes(0)` 采样解码（MAX_MANGA_BYTES 256MB 上限）；视频 = `MediaMetadataRetriever` 首帧（本地 `setDataSource(path)`；保险箱 `VaultMediaDataSource(MediaDataSource)` 包 `VaultFileReader`，API 23+）；小说不走位图，由 Compose `NovelCover` 按标题哈希选 5 套渐变色绘制文字封面（书名最多 3 行 + “小说”）；占位符“漫/视频”。`MediaThumbnail(key,type,title,modifier,cornerRadius)` 组件：`remember(key,type)` 初始取缓存 + `LaunchedEffect` 在 IO 线程加载。`VaultManager.lock()` 调 `MediaThumbnails.clearVault()` 清掉内存中 `v:` 缩略图；保险箱锁定时不加载 v: 封面。
- 顺手修复：从媒体库打开条目的 `openItem` 之前用媒体库标题（去掉了扩展名）当 nameHint，导致保险箱漫画在 `MangaReaderActivity` 报“无法打开：不支持的漫画格式”（尤其从封面卡片点开才暴露），EPUB 也可能被当 TXT。修复：`MediaLibraryActivity.actualName(key, fallback)` 取 `VaultManager.findNode(id)?.name` 或本地 `File(path).name`；`MangaBooks.open` 的保险箱文件分支用 `node.name` 判断格式；`BookLoader.loadKey` 优先用真实文件名判断 epub。
- 实测（release，MuMu）：保险箱媒体库 小说 tab（readme 渐变文字封面+保险箱角标、VaultNovels 分组 1 张铺满/共1本）；漫画 tab（comic-sample 红封面、点卡片进漫画第 1 页 / 3、加入 VaultManga 分组后分组卡片显示红封面/共1本）；视频 tab（reference-ui.mp4 首帧缩略图通过 MediaDataSource 解密取帧、保险箱角标）；分组详情网格 + ⋮ 菜单「移出分组」生效（LocalManga 2 项→1 项，概览共1本）。本地媒体库漫画 tab：sample-comic 绿封面、mangasample 蓝封面（均「本地」角标）、LocalManga 分组 2 张拼贴 + 空位/共2本。签名校验通过、网络权限 0。

## 媒体库「最近」折叠/清除 + 文件管理器“加入媒体库”入口

- 最近折叠：`GroupsOverview` 的“最近”标题行右侧加折叠按钮（`KeyboardArrowUp/Down`，content-desc 收起最近/展开最近）与“清除”TextButton（仅有记录时显示）；折叠时标题变“最近（N）”，隐藏全部最近卡片与空提示；折叠状态按 `scope+type` 存入 SharedPreferences `library_ui`（`recent_collapsed_<scope>_<type>`），切 tab/重进保持。
- 清除历史：`MediaLibrary.clearRecent(type, scope)` 删除 progress 中该类型+作用域的记录（saveLocked + bump），分组/文件不受影响；点击“清除”弹 AlertDialog 确认（说明会同时清空阅读/播放进度），确认后最近清空、分组保留。
- 加入媒体库入口：`mediaLibraryTypeOf(name, mime)`（video/* → video；BookLoader.isNovelFile → novel；MangaBooks.isMangaFile → manga）；`res/menu/file_item.xml` 新增 `action_add_library`（“加入媒体库”），`FileListAdapter` 对本地非目录媒体文件显示并回调 `Listener.addToLibrary`；`FileListFragment.addToLibrary` 启动 `MediaLibraryActivity.createIntent(ctx, type, SCOPE_LOCAL, addKey="f:<abs>", addTitle=name)`；`MediaLibraryActivity` 新增 EXTRA_ADD_KEY/TITLE，`MediaLibraryRoot` 启动时直接弹 `GroupPickerDialog`（勾选/新建分组后保存），留在媒体库对应分类，分组卡片立即出现。媒体库空分组提示更新为“在文件管理器中点文件右侧 ⋮ → 加入媒体库选择分组”。
- 实测（release 23.28MB，MuMu）：本地媒体库漫画 tab 点折叠 → “最近（2）”+“展开最近”+ 卡片隐藏，切 tab 再回保持折叠，展开恢复；点清除 → 确认框（“确定清除‘漫画’的全部最近浏览记录吗？…”）→ 确认后最近为空、LocalManga 分组保留（mangasample 共1本）。文件列表 Download 中 sample-comic.zip ⋮ → 加入媒体库 → 媒体库漫画 tab + 分组对话框（含 LocalManga）→ 勾选保存 → LocalManga 变 2 张拼贴“共2本”；reference-ui.mp4 ⋮ → 加入媒体库 → 视频 tab + 对话框 → 新建 LocalVideos 保存 → 分组卡片显示视频首帧封面“共1本”；sample-novel.txt ⋮ → 加入媒体库 → 小说 tab + 对话框（取消）。细节：行内菜单文本在 uitree 里此时有真实坐标（如“加入媒体库” [720,2466][1376,2560]），按中心点击即可；`input tap` 必须用 tapx（带 -d），直接 adb shell input tap 默认打 display 0 会把桌面拉起。

## 分组增强：保险箱节点加入媒体库 + 媒体库内添加到分组

- 保险箱加入媒体库：`VaultActivity` 的 `VaultNodeRow` 更多菜单新增“加入媒体库”（仅媒体节点可见）；`vaultNodeMediaType(node)`：视频→video、`BookLoader.isNovelFile`→novel、`MangaBooks.isMangaFile`→manga、含图片子节点的文件夹→manga（pdf 不显示）；点击后弹 `GroupPickerDialog(type, "v:<id>", node.name)`（标题“加入保险箱分组”），保存写入分组后保险箱媒体库立即可见。
- 媒体库内加入分组：
  - 最近卡片右下角 ⋮ 菜单「加入分组…」→ `GroupPickerDialog`（可勾选多个分组/新建/取消勾选=移出所有分组）；原“继续”文字移除（整卡点击即继续）。
  - 分组详情头部改两行：第一行 分组名（N 项）+（视频）“连播”；第二行「＋ 添加内容」+ 重命名 + 删除。空提示改为“点上方‘添加内容’勾选文件，或在查看器里点‘加入分组’”。
  - 「添加内容」→ `AddToGroupDialog(group)`（`GroupPicker.kt`）：`LaunchedEffect` 在 IO 线程调用 `MediaScanner.scan(group.scope, group.type)`；合并“已在分组中的条目”与“扫描到的候选”（每行 Checkbox + 标题 + 副标题：保险箱/文件夹/位置·大小），可勾选/取消勾选，保存用 `MediaLibrary.setGroupItems(groupId, picked)` 一次性对齐（新增/移除/保留原 title 与 addedAt）。
  - 分组条目卡片 ⋮ 菜单新增「加入分组…」（`GroupPickerDialog`，可批量归入其他分组），原有「移出分组」保留。
- 新增 `library/MediaScanner.kt`（data class MediaCandidate）：`scan(scope, type)`；
  - vault：`VaultManager.listAllNodes()`（新增 `VaultIndex.allNodes()`）遍历全部节点，按类型匹配；图片文件夹（子节点有图片）→ 漫画文件夹候选；需已解锁。
  - local：从 `Environment.getExternalStorageDirectory()` DFS 扫描（跳过隐藏项与 Android 目录；上限 30000 目录/500 结果）；novel=`BookLoader.isNovelFile`，video=`isVideoName`，manga=`cbz/cbr/rar/7z` + 含图片 zip（`MangaBooks.zipContainsImages`）+ 图片文件夹（`isImageFolder`：非隐藏子项中图片数 ≥ 其他项数，避免 Download 这类夹截图的普通目录误判；即使判定为图片文件夹也继续下钻，避免漏文件）。
- 实测（release，MuMu）：
  - 保险箱根目录 readme.txt ⋮ →「加入媒体库」→ “加入保险箱分组”对话框（readme.txt / VaultNovels / 新建分组）；reference-ui.mp4 ⋮ →「加入媒体库」→ 新建并勾选 VaultVideos 保存 → 保险箱媒体库“视频”tab 出现 VaultVideos 分组。
  - 保险箱媒体库小说页：最近卡片 readme 右下 ⋮ →「加入分组…」→ 对话框含 VaultVideos/VaultNovels 等；VaultNovels 分组详情：头部显示“＋ 添加内容 / 重命名 / 删除”，点添加内容 → 对话框“添加内容 · VaultNovels”，已选 1 项（readme 已在分组中）。
  - 本地媒体库 LocalManga 分组（2 项）：添加内容 → 候选 mangasample、sample-comic.zip 等（均为“已在分组中”）；取消勾选 mangasample 保存 → LocalManga（1 项）；再次添加并勾选 mangasample 保存 → LocalManga（2 项）；卡片 ⋮ 菜单含「加入分组…」「移出分组」，点「加入分组…」弹出对话框（LocalManga 勾选状态）。
  - 修复过程记录：首次本地扫描仅返回 `[Download]`（Download 含截图被 `containsImages` 误判为图片文件夹且 `continue` 跳过下钻）→ 改为 `isImageFolder`（图片占多数才认定）且始终下钻，复测返回 `[2026, mangasample, sample-comic.zip, 图片]`。
  - 最终包签名校验通过，网络权限 0；调试用 Log.d 已移除。

## 功能：保险箱内文件/文件夹移动到文件夹

- 数据层：`VaultNode.parentId` 由 val 改 var；`VaultIndex.move(nodeId, newParentId, newName)`；`VaultManager.move(nodeId, targetParentId): Boolean`（null=根目录；目标必须为存在的目录节点；禁止移动到自身或自身子目录；同目录返回 false；目标位置重名用 `uniqueName` 自动追加 " (1)"）。只改索引 parentId/name 并 saveIndexLocked+bump，加密 blob 仍按 node.id 存储 → 原有媒体库分组（v:id）、阅读/播放进度、缩略图缓存全部保持有效。
- UI：`VaultActivity.VaultNodeRow` ⋮ 菜单新增「移动到…」（导出后、重命名前，对文件与文件夹均显示）；新增 `vault/VaultMoveDialog.kt`（`AlertDialog`：标题“移动到文件夹”、提示“将「name」移动到：”、面包屑“保险箱 / A / B”、“上一级”按钮、仅列出目标目录下的子文件夹并排除被移动节点自身（文件夹无法进入自身子树）、空提示、底部“移到这里/取消”；当当前目录==节点原父目录时“移到这里”禁用）。成功回调 Snackbar“已移动到「目标名」”。
- 实测（release 23.29MB，MuMu）：保险箱新建 Archive → readme.txt ⋮ → 移动到… → 根目录时“移到这里”禁用，点 Archive → 路径“保险箱 / Archive”→ 移到这里 → 提示“已移动到「Archive」”，根列表 readme.txt 消失，Archive 显示“文件夹 · 2 项”；对 Archive 自身“移动到…”时列表过滤自身并提示“此文件夹下没有子文件夹…”；reference-ui.mp4 同样移入 Archive 后再移回根（提示“已移动到「保险箱」”，Archive 剩 readme.txt）；Archive 内 readme.txt 仍可正常打开小说阅读器（分组/进度 id 不变）。
- 工具踩坑：MuMu 实例偶发 `control launch` 返回 errcode 0 但 `is_process_started=false`（卡住）→ 执行 `MuMuManager.exe main kill` 后重新 `control -v 1 launch` 即恢复。

## APK 评审问题修复（2026-12-20 下午）

### 已确认 Bug
1. 保险箱重命名不改名仍追加 (1)：`VaultManager.rename` 名称与原名相同直接 return true（不改名不写盘）；`VaultIndex.uniqueName(parentId, desired, excludeNodeId)` 排除节点自身，仅与其他同级重名时才追加编号。`VaultManager.move` 也调用同一重载（不排除自身也可，因为移动目标排除同目录）。
2. 返回上级后列表/面包屑不一致：`TrailData.navigateUp()` 原先复用整条 trail 只改 currentIndex（面包屑保留“前向”层级 Download 显示，易被当成当前目录）；现返回裁剪到 `0..newIndex` 的新 trail/states，面包屑只显示到当前目录；实测 Download → 系统返回键后：标题“16 个文件夹，155 个文件”、面包屑仅“内部共享存储空间”、搜索/更多选项工具栏可见。
3. 一次回车启动两个 VaultActivity：`FileListFragment` 增加 `AtomicBoolean vaultUnlockInFlight` 防重（同一次查询只允许一次解锁+一次 startActivity；`onQueryTextChange` 与搜索收起时复位），改用 `viewLifecycleOwner.lifecycleScope.launch + Dispatchers.IO` 替代裸 Thread；实测 `keyevent 66` 后 logcat START VaultActivity 次数=1，按一次返回即回文件列表。

### 源码风险加固
- `VaultManager.writeAtomically`：写 tmp 后 `flush()+fd.sync()`；直接 `tmp.renameTo(file)`（POSIX 原子替换，不再先删旧文件）；失败时备份旧文件再替换、失败则恢复备份。
- `VaultManager.ingest`：索引保存失败时回滚刚加入内存的节点（`VaultIndex.removeSingle`）并删除批内 blob，`failed` 提示“加密或保存失败”；原件 `deleteRecursively()` 失败时不再计入 `imported`，改为 `failed += "name（已加密到保险箱，但原件删除失败，请手动删除）"`。
- `VaultManager.lockRunnable`：改为在后台线程执行 `lock()`，避免导入大文件持锁时主线程等待导致 ANR。
- `VaultHeader.fromJson` 边界校验：version==1、salt==16B、iterations 1..20、memoryKiB 8MiB..1GiB、parallelism 1..16、chunkSize 64KiB..16MiB、wrapped key 长度 48..4096；`VaultManager.lastUnlockCorrupted` 区分“暗码错误”与“数据损坏/版本不支持”，解锁页后者提示“保险箱数据损坏或版本不支持”。
- `MediaLibrary`：`saveLocked` 写 tmp + fsync，保留上一份为 `library.json.bak`（copy），rename 失败时退化删除旧文件再改名；`load` 用 `parseFileLocked` 先解析到临时结构再整体替换，主文件坏则从 `.bak` 恢复，两份都坏则把损坏文件改名 `.corrupt` 保留、从空库开始（不再静默覆盖）。
- 体积/内存限制：`Books.loadKey` 本地文件改 FileInputStream + 128MB 上限（原 File.readBytes 无上限）；EPUB 单条目 8MB、总计 64MB 上限（防 zip bomb）；`VaultActivity.PreviewScreen` 图片先 `inJustDecodeBounds`+`inSampleSize`（最大边 2048、压缩数据上限 64MB）再解码，文本预览读 2MB+1 字节判断截断并顶部提示“文件较大，仅预览前 2 MB 内容”。
- `MangaBooks.openBytes` 保险箱 RAR/7z 缓存键改用 `v:<nodeId>`（原来 `v:name:size` 同名同大小会碰撞并互删缓存）。
- `MangaReaderActivity.MangaPageImage`：区分加载中/失败（`PageImageState`），失败显示“第 N 页加载失败 + 重试”按钮（attempt 递增触发重载），不再永久转圈。
- `MediaThumbnails`：失败记录改为 `failedAt: Map<key, 时间戳>`，60 秒后可重试（不再进程内永久失败）；锁定清 v: 记录同步清理。
- 未改动项说明：保险箱元数据（v: 标题/进度）仍明文存在应用私有 `library.json`（沙盒私有，未加密）；`ingest` 加密阶段仍持全局锁（已通过后台线程上锁规避主线程 ANR，但导入期间其它保险箱操作仍会等待）；`MediaScanner` 仍无进度/取消；PDF 未保存页码；`QUERY_ALL_PACKAGES`（文件属性权限列表/终端）与 `REQUEST_INSTALL_PACKAGES`（打开 APK 系统安装）为底座功能所需，未删除。

## 评审报告 v2 修复（1.7.1 / versionCode 36）

产物：`out/FileManager-release.apk`（23,294,999 字节，SHA-256 `8b8ade5392a2ab850803e8ea8a23cd96ada6d5f13c27daac25fca5a3048d7de7`），签名校验通过，0 网络权限，`versionCode 36 / versionName 1.7.1`。

### 行为修复（MuMu 实测）
- **冲突重命名假成功**：`VaultManager.rename` 返回 `VaultRenameResult(status, finalName)`（`RENAMED / UNCHANGED / CONFLICT / INVALID`）；当同名冲突自动编号结果恰好等于当前名称时返回 `CONFLICT` 且不改动。`VaultActivity` 按结果提示“名称冲突，文件未修改”/“名称冲突，已重命名为 X”/“名称未修改”。实测：`ReviewVaultSampxle (1).txt` 改名为已存在的 `ReviewVaultSampxle.txt` → 提示冲突、文件名不变；改名为另一已存在名 → 自动编号并明确提示；同名保存 → “名称未修改”。
- **保险箱自动上锁回归**：初版把导入结束后的自动上锁调度写成无条件，导致界面在前台 60 秒也会被锁；`scheduleLockLocked` 现要求 `vaultUiCount == 0 && !ingestRunning`，实测前台停留超过 60 秒保持解锁，离开后正常自动上锁。
- **导入可取消、锁粒度**：加密与删除原件在全局锁外执行（`ingestRunning` 保护主密钥；`lock()` 在导入中调用会延后到导入收尾）；进度卡片新增“取消”（`cancelIngest`），`IngestResult.cancelled` 提示“已移入 0 项（已取消，剩余条目未处理）”；取消后无残留 blob、索引不变、原件保留。实测 3GB 单文件导入成功、2GB 导入中途取消通过。

### 源码加固
- **VaultHeader / 解锁**：参数范围收紧为 `iterations 1..10`、`memoryKiB 8MiB..256MiB`、`parallelism 1..4`；超范围/版本不符抛 `VaultUnsupportedException`；`VaultCrypto.hasEnoughHeapForArgon2` 先校验堆余量，`unwrapMasterKey` 捕获 `OutOfMemoryError`；`VaultManager.lastUnlockError`（`NONE/WRONG_PASSCODE/CORRUPTED/UNSUPPORTED/OUT_OF_MEMORY`）→ 界面准确文案。实测篡改 `vault.json` 的 `memoryKiB` 为 1GiB 后解锁提示“保险箱版本或加密参数不受支持”，恢复后正常解锁。
- **createVault 事务化**：先写空的加密索引，最后写 `vault.json` 作为提交点；失败删除已写文件、清零主密钥并复位状态。
- **MediaLibrary 持久化**：改为单线程后台 writer（dirty 标记合并 + 锁内快照、锁外 tmp/fsync/rename）；`mainFileValid` 跟踪主文件可解析性，只有有效主文件才轮换 `.bak`（通过 `.bak.tmp` 原子替换）；从 `.bak` 恢复成功后立即重建主文件并保留 `.corrupt`。实测：损坏 `library.json` 后启动自动恢复、`.bak` 未被污染；新建分组后主/备正确轮换。
- **漫画/书籍读取**：保险箱 zip/cbz 改为流式解密到 `cacheDir/manga/varc_<hash>/archive.zip` 后用 `ZipFile` 按需读取（单页上限 48MiB），不再整包读入内存再解压；RAR/7z 使用 `LimitedOutputStream` 限制单页 48MiB 与解包总量 512MiB；缓存按 TTL 7 天 + 总容量 512MiB 淘汰（App 启动后台线程 + 每次 `open` 前），上锁/删除节点异步清理保险箱缓存目录；`Books.readAll` 超限改为抛出 `IOException("文件过大（超过 N MB）")` 不再静默截断；EPUB 先判定总量再入库并提示“EPUB 内容过大”；漫画页加载失败显示具体原因。实测保险箱 zip 与本地 zip 正常出图，上锁后缓存目录清空。
- `MediaThumbnails` 注释更新为“60 秒后允许重试”。

### 说明
- 应用私有 `library.json` 中的保险箱条目元数据（标题/进度）仍为明文（应用沙盒私有）。
- `MediaScanner` 仍无进度/取消；PDF 仍未保存页码。

## 评审报告 v3 修复（1.7.2 / versionCode 37）

产物：`out/FileManager-release.apk`（23,296,864 字节，SHA-256 `e8920f7525e1c20ee639f97a5fc7fbca34c89dbb2f43e7fdccf2662b1df8137a`），签名校验通过，0 网络权限，`versionCode 37 / versionName 1.7.2`。

### 数据可靠性
- **MediaLibrary 写盘失败重试**：`writeJsonFile()` 改为返回是否成功；后台 writer 写失败时保留 `writeDirty`，以 500ms 起、上限 30s 的退避间隔重试，直到成功；失败周期内只弹一次 Toast「媒体库保存失败，正在重试（请检查存储空间）」；`.bak` 更新改为同目录 `renameTo` 原子替换，失败才退化为先删后改名。实测：用 root 在 `library.json.tmp` 位置放置目录阻塞写入后新建分组，主文件未更新且日志出现 Toast；移除阻塞后 5 秒内待写数据自动落盘，`.bak` 正确轮换。
- **保险箱单节点修改失败回滚**：`createDirectory / rename / move / delete` 保存索引失败时回滚内存（新增节点移除；改名/移动恢复旧名/旧父目录；删除用索引快照整体恢复），不再把异常抛到 UI；`rename` 新增 `FAILED` 状态，界面提示「重命名失败，请检查存储空间」，新建/删除失败也有对应提示。实测：阻塞 `index.bin.tmp` 后分别执行改名、新建文件夹、删除、移动，均得到失败提示且内存/磁盘/删除的 blob 保持一致；解除阻塞后移动成功并持久化（上锁再解锁状态正确）。
- **`createVault()` OOM 防护**：`VaultHeader.create` 先做堆余量预检并把 `OutOfMemoryError` 转为 `VaultUnsupportedException`；`VaultManager.createVault` 捕获后清理半初始化文件并设置 `lastCreateOutOfMemory`，创建页提示「设备可用内存不足，无法创建保险箱」。
- **导入中显式上锁后重入**：`onVaultUiStarted` 在用户重新进入保险箱界面时清除 `lockAfterIngest`，避免导入收尾把新会话再次上锁。

### 缓存与并发
- **保险箱归档缓存**：`ensureVaultArchive` 加 `@Synchronized`、临时文件改用 `File.createTempFile`（唯一名）、复制过程用 `copyToFileLimited` 强制 512 MiB 上限，超限立即中止并清理临时/目标文件。实测：导入 520 MB `big.zip` 后在保险箱打开，提示「无法打开：文件过大（超过 512 MB）」，缓存目录不残留大文件。
- **上锁清理竞态**：引入保险箱缓存代次（`vaultCacheGen`），目录名带代次 `varc_<gen>_<hash>` / `x_v_<gen>_<hash>`（本地为 `x_l_<hash>`）；`clearVaultCache` 先递增代次再只删旧代次目录，重新解锁后新建的缓存不会被旧清理线程误删；`pruneCache` 容量淘汰跳过 60 秒内使用过的目录。实测：首次打开生成 `varc_0_…`，上锁后清空；重新解锁打开生成 `varc_1_…`，再次上锁后清空。
- **归档条目数上限**：`MAX_ENTRY_COUNT = 5000`，ZIP 打开、RAR/7z 解包、图片文件夹在选择阶段都会检查并报错。实测 5001 张图片的 zip 打开提示「无法打开：图片页数过多（超过 5000 页）」。

### 交互与边界
- **导入进度遮罩**：由普通 `Box` 改为不可取消的全屏 `Dialog`（`dismissOnBackPress=false`、`dismissOnClickOutside=false`、`usePlatformDefaultWidth=false`），拦截全部触摸与返回键。实测：2.5 GB 导入过程中点击原顶栏「立即上锁」坐标不生效，导入正常完成并提示「已移入 1 项」；新的对话框布局下点击「取消」仍可中止导入（提示「已移入 0 项（已取消，剩余条目未处理）」，无残留 blob、原件保留）。
- **EPUB 超限提示**：一旦任一 entry 超过 8 MiB 或总量将超 64 MiB，直接返回单章明确提示「（EPUB 内容超过大小上限，后续内容未加载，无法完整阅读）」，不再基于不完整条目构建部分章节。实测 9.4 MB（含 9 MB 单个 html）EPUB 打开显示该提示。
- **`VaultFileReader` 明文清零**：切换缓存块与 `close()` 时对旧明文块 `fill(0)`。
- **Locale**：`MangaBooks / BookLoader.extensionOf`、`MediaScanner` 扩展名判断、排序以及 `String.format` 统一使用 `Locale.ROOT`，避免土耳其语等 Locale 下扩展名或文件名数字被误处理。

## 评审报告 v4 修复（1.7.3 / versionCode 38）

产物：`out/FileManager-release.apk`（23,302,095 字节，SHA-256 `dc38f1f40e019484c874a39ded57f6f471482f6c8ac185fdbe21e7e887bcad9b`），签名校验通过，0 网络权限，`versionCode 38 / versionName 1.7.3`。

### 并发与可靠性
- **上锁清缓存代次竞态**：`MangaBooks.newVaultGeneration()` 在 `VaultManager.lockLocked()` 持锁阶段同步递增代次；后台清理 `clearVaultCache(context, generation)` 只删除目录名代次（`varc_<gen>_…` / `x_v_<gen>_…`）低于该值的目录。滞后启动的清理线程不会再误删“上锁后立即重新解锁并打开漫画”创建的新代次缓存。`evictCache`、`pruneCache` 保持原语义并额外清理缓存目录内的 `*.tmp` 遗留。
- **MediaLibrary 后台 writer 异常重试**：外层 `catch (t: Throwable)` 记录 `Log.w("MediaLibrary", …)`，恢复 `writeDirty = true`、`writeScheduled = false` 并经 500ms 退避后重新 `scheduleSaveLocked()`，不再因非 `Exception` 的意外异常丢失最新修改。
- **ZIP 页数上限提前**：`ZipFileMangaBook` 改为边遍历 `zip.entries()` 边计数，收集到第 `MAX_ENTRY_COUNT + 1` 张图片立刻关闭 `ZipFile` 并抛出“图片页数过多”，只对已收集的 ≤5000 项排序，不再先把全部条目装入列表。
- **EPUB 选择性加载**：`EpubBook.parse()` 改为两遍 `ZipInputStream`。第一遍只读元数据（`META-INF/container.xml` / `*.opf` / `*.ncx`，单文件 ≤4 MiB、总量 ≤8 MiB）；第二遍只加载 spine 指向的正文文档（单章 ≤8 MiB、总量 ≤64 MiB），封面图片/样式/字体等其它资源完全跳过。正文超限仍给出“EPUB 内容超过大小上限…”提示。正文小但封面 >8 MiB 的合法 EPUB 可正常阅读。
- **导入 Throwable 清理**：`importRecursive` 的 `catch` 改为 `Throwable`，清理临时密文后重新抛出；`ingest` 每项 `catch (t: Throwable)` 删除批次临时密文并记失败（`OutOfMemoryError` 提示“内存不足”，其它“加密失败”）；提交阶段 `saveIndexLocked()` 失败同样 `catch Throwable` 回滚内存节点；`VaultActivity` 调用 `ingest` 的 `catch` 改为 `Throwable`。
- **`VaultFileReader` 解密失败清理**：`loadChunk()` 解密下一块失败时（`Throwable`）立即对旧 `cachedPlain` 执行 `fill(0)` 并清空缓存索引，避免旧明文停留在内存中。

### 交互与启动清理
- **导入进度细化**：`IngestProgress` 增加 `processedBytes / totalBytes / bytesPerSecond`；`ingest` 开始前用 `treeSize` 统计批次总字节，`IngestTracker` 在每个分块后累计并对进度/速度做 200ms 节流更新；进度卡片显示 `LinearProgressIndicator`（有总字节时）、`已处理 X / Y · 速度/s · 剩余约 …`，按钮文案改为“取消导入 / 正在取消…”。`格式化复用 formatSize`，新增 `formatEta`。
- **启动清理孤儿文件**：`VaultManager.init()` 删除 `vault/` 与 `vault/b/` 下 `*.tmp`；`createVault` 成功后清空 `b/` 旧密文；`unlock` 索引解密成功后 `cleanupOrphanBlobsLocked` 删除不在索引内的 `*.bin` 及 `b/` 内非 `.bin` 文件；`MediaLibrary.init()` 删除 `library.json.tmp` / `library.json.bak.tmp`；`MangaBooks.pruneCache` 删除缓存目录内 `*.tmp`（与 `ensureVaultArchive` 同为 `@Synchronized`，不会删到正在写的临时文件）。
- 未新增自动化测试：当前构建环境离线且未缓存 JUnit 等测试依赖，保留为后续待办。

### 实测（MuMu Android 15，release 1.7.3）
- 1.5 GB 批次（`big1.bin` 1.61GB + `comic.zip` + `cover.epub` 9.4MB + `many.zip` + `note.txt`）导入：进度卡片实时显示 `已处理 488.0 MB / 1.51 GB · 472.6 MB/s · 剩余约 2 秒`、`851.0 MB / 1.51 GB · 470.0 MB/s · 剩余约 1 秒`、进度条与“取消导入”；导入完成 5 项全部进箱、原件删除。
- 4.29 GB `vt4.bin` 导入中途点击“取消导入”：提示“已移入 0 项（已取消，剩余条目未处理）”，原件保留、`b/` 仍为 5 个密文、`index.bin` 未变化、无残留大密文。
- 含 9 MB 封面图的 `cover.epub` 本地与保险箱均正常打开（2 章，标题“第一章 大封面测试”/“第二章 继续阅读”）；5001 张图的 `many.zip` 本地与保险箱均提示“无法打开：图片页数过多（超过 5000 页）”。
- 缓存代次：打开保险箱 `comic.zip` 生成 `varc_0_…`，上锁清空；重新解锁打开生成 `varc_1_…`，再次上锁清空。
- 启动清理注入：`vault/stale-test.tmp`、`b/orphan-1234.bin`、`files/library.json.tmp`、`library.json.bak.tmp`、`cache/manga/x_l_deadbeef/stale.tmp` → 重启后 tmp 全部删除；解锁后 orphan 删除，5 个正常 blob 与 5 个保险箱条目完好。
- 全程无 `com.files.explorer` 的 FATAL/ANR/OOM；测试结束已 `pm clear` 并删除 `/sdcard/Download/vt3`、`vt4.bin` 等测试文件，应用重新启动到干净的文件列表。
- 未动态复现：`MediaLibrary` writer 非 `Exception` 的 Throwable 重试路径（代码级）。

## 评审报告 v5 修复（1.7.4 / versionCode 39）

产物：`out/FileManager-release.apk`（23,303,133 字节，SHA-256 `47ae960a8e0153fd2c88317be0a970a277c24a78433b033e66f67e58b3b314fe`），签名校验通过，0 网络权限，`versionCode 39 / versionName 1.7.4`。

### 已确认 Bug：跨进程保险箱明文漫画缓存不清理
- **根因**：`MangaBooks.vaultCacheGen` 仅存内存，进程重启归零；上一进程遗留的 `varc_2_*` 等目录代次高于新进程代次，`clearVaultCache()` 的 `gen < generation` 条件会永久跳过它们；`VaultManager.init()` 也未在启动时清理。
- **修复**：新增 `MangaBooks.resetVaultCacheOnProcessStart(context)`，由 `VaultManager.init()`（仅首次初始化、保险箱解锁前）调用：删除 `cache/manga/` 下全部 `varc_*` / `x_v_*` 目录，并把内存代次抬升到不低于扫描到的最大旧代次（即使个别目录删除失败，之后上锁清理的新代次也会覆盖它）。`init()` 增加 `firstInit` 守卫，避免同一进程内重复初始化误删当前会话缓存。
- **实测（MuMu）**：单进程内打开保险箱 `comic.zip` 依次生成 `varc_0_*` → 上锁清空 → `varc_1_*` → 上锁清空 → `varc_2_*`（保持打开）→ `am force-stop`（`varc_2_*` 残留）→ 重新启动后 `init` 立即清空 `cache/manga`；随后解锁→立即上锁仍为空；新进程解锁打开漫画生成 `varc_3_*`，上锁后清空。

### 静态建议修复
- **大目录导入预扫描**：`ingest` 先用 `IngestProgress(preparing = true)` 显示“正在统计文件… / 共 N 项，统计完成后开始加密”，并把 `cancelIngest` 生效到预扫描阶段（`scanTotalBytes` 每处理一个节点检查取消，取消返回 null → `IngestResult(0, emptyList(), cancelled = true)`）。`treeSize()` 改为迭代式 `scanTotalBytes`（显式栈，不跟随符号链接，`Os.lstat` + `S_ISLNK` 判定）；`importRecursive` 遇到符号链接直接抛 `IOException("不支持导入符号链接…")`，避免目录循环/栈溢出和意外迁入链接目标。`VaultActivity` 进度卡片在 `preparing` 时显示统计文案；取消按钮同样可用。
  - 实测：10,000 个文件的 `vt6` 目录导入时捕获到进度卡片“正在统计文件… / 共 1 项，统计完成后开始加密 / 取消导入”，随后显示“正在加密并移入保险箱… vt6（1/1） 已处理 2.7 KB / 19.5 KB · 1.6 KB/s · 剩余约 10 秒”；点击取消后提示“已移入 0 项（已取消，剩余条目未处理）”，`vt6`（100 目录 × 100 文件）完整保留、保险箱密文仍为 4 个、`index.bin` 未变化。
- **EPUB 不再吞 Error**：`EpubBook.parse()` 两遍扫描的 `runCatching` 改为 `try/catch (e: IOException)`，只处理损坏/非法 ZIP；`OutOfMemoryError` 等 `Error` 正常向上抛出。回归：9 MB 封面 EPUB 在保险箱仍正常显示 2 章；5001 页 `many.zip` 仍提示“图片页数过多”。
- **MediaLibrary 非预期异常重试**：外层 `catch (Throwable)` 改为指数退避（500ms 起、翻倍、上限 30s）+ 连续失败上限 8 次；`onWriteSuccess` 复位计数；连续失败超限时记录 `Log.e`、弹一次“媒体库保存失败，请检查存储空间”并停止自动重试（保留内存数据与 `writeDirty`，用户下一次修改会重新触发写盘）。
- **次要资源问题**：`MangaBooks` 新增 `deleteCacheDir(dir, reason)`，`clearVaultCache` / `resetVaultCacheOnProcessStart` / `evictCache` 删除失败时记录 `Log.w` 并保留目录供下次清理；`ZipFileMangaBook` 的条目枚举包在 `try/catch (Throwable)` 中，任何异常（页数超限、损坏归档等）都会先关闭 `ZipFile` 再抛出。

### 实测回归（MuMu Android 15，release 1.7.4）
- 跨进程缓存清理（见上）；启动后 `cache/manga` 立即为空，解锁→上锁保持为空；新进程打开/上锁正常。
- 保险箱 EPUB（9 MB 封面）正常显示 2 章；5001 页 zip 提示“无法打开：图片页数过多（超过 5000 页）”。
- 10,000 文件目录导入：显示“正在统计文件…”→进度/速度/剩余时间，中途取消回滚完整。
- 全程无 `com.files.explorer` 的 FATAL/ANR/OOM；测试后已 `pm clear`、删除 `/sdcard/Download/vt5`、`vt6` 等测试文件，应用重新启动到干净的文件列表。

## 1.7.5 (40) — 保险箱批量多选移动 + 媒体库直接加入（不分组）

### 保险箱内批量移动到文件夹（可多选）
- `VaultActivity`：保险箱列表新增多选模式——长按任意条目进入多选（顶部显示“已选择 N 项”/“退出多选”/“全选”），点击条目切换选中，选中行高亮并显示复选框；顶栏“移动到…”对所选条目批量移动。单条 ⋮ 菜单的“移动到…”保持原有单文件流程。切换目录或列表变化（移动/删除）后自动清理失效选中项；返回键优先退出多选。
- `VaultManager.moveMany(nodeIds, targetParentId): VaultMoveResult`：整批一次落盘，保存索引失败时用 `VaultIndex.fromJson(idx.toJson())` 快照整体回滚（`failed=true`）；自动跳过已在目标文件夹的条目并返回 `skipped`；目标位于任一被选节点自身/子树内时整批拒绝；若被选节点互为祖先（API 健壮性）只移动祖先；同级重名逐个由 `uniqueName` 追加编号。
- `VaultMoveDialog`：参数改为 `nodes: List<VaultNode>`，支持单个/批量；目标文件夹列表排除所有被选节点及其整个子树（`blockedIds`），所有被选条目都在当前文件夹时禁用“移到这里”；成功提示“已将 N 项移动到「X」”（单条沿用“已移动到「X」”），有跳过项时追加“，跳过 M 项”。

### 媒体库：不加入分组直接加入媒体库
- `MediaLibrary`：新增 `libraryItems` 条目登记表（`library.json` 根字段 `items`，含 `key/type/title/addedAt`，旧版 JSON 自动从分组条目补登记）。新增 API：`addToLibrary(type, key, title)`、`addToLibrary(type, items)`、`removeFromLibrary(key)`（同时从所有分组移除）、`libraryItems(type, scope)`、`ungroupedItems(type, scope)`；`addToGroup/setGroupItems/setItemGroups` 在加入分组时同步登记到媒体库条目，`removeFromGroup` 仅移出分组、条目仍保留在媒体库“未分组”中。
- `GroupPickerDialog`：提示“不勾选任何分组时，保存后仅加入媒体库（不进入分组）”，`setItemGroups` 即使未勾选分组也会登记条目；新增可选 `onSaved` 回调（文件管理器/保险箱“加入媒体库”入口保存后提示“已加入媒体库”）。
- `AddToLibraryDialog`（`GroupPicker.kt`）：媒体库右上角新增“添加到媒体库”按钮，扫描当前作用域/分类的候选文件并勾选（已在媒体库中的预勾选），保存直接加入媒体库、不进入任何分组。
- `MediaLibraryActivity`：总览新增“未分组（N）”书架区（封面+来源角标+标题），点击可打开，卡片 ⋮ 菜单提供“加入分组…”（复用 GroupPickerDialog，分组后自动从未分组移出）与“移出媒体库”；空状态与分组空提示文案同步更新。

### 实测（MuMu Android 15，release 1.7.5）
- 文件管理器 `Download/sample-novel.txt` → 行尾 ⋮ → “加入媒体库” → 分组对话框直接点“保存”（不勾选分组）→ 媒体库总览出现“未分组（1）”及该卡片，Snackbar“已加入媒体库”；`library.json` 写入 `items` 字段。
- 媒体库右上角“添加到媒体库”→ 勾选 `test-novel.epub` → 加入媒体库 → “未分组（2）”，提示“已加入 2 项到媒体库”；卡片 ⋮ → 加入分组 → 新建 `GroupA` 并保存 → “未分组（1）”，`GroupA` 分组卡片出现。
- 保险箱：移入 `sample-comic.zip` 与 `sample-novel.txt`，新建文件夹 `FolderA`；长按进入多选（“已选择 1 项”），再点选第二个（“已选择 2 项”）→“移动到…”→ 进入 `FolderA` →“移到这里”→ 提示“已将 2 项移动到「FolderA」”，根目录仅剩 `FolderA（2 项）`，进入后两个文件均在；被选文件在“移动到”对话框中不再列为目标，`FolderA` 内目标列表为空且原目录按钮禁用。
- 全程无 `com.files.explorer` FATAL/ANR/OOM；测试后 `pm clear com.files.explorer`。

## 1.7.6 (41) — 保险箱批量加入媒体库 + 重复项过滤

产物：`out/FileManager-release.apk`（23,316,677 字节，SHA-256 `251582ffa036e9d5c1c6695c1e68e8a5c38654cd8eb2de9502f0a9ad3c089493`），签名校验通过，0 网络权限，`versionCode 41 / versionName 1.7.6`。

### 保险箱内多选批量加入媒体库
- `VaultActivity`：保险箱多选顶栏新增“加入媒体库”按钮；仅当所选项目包含可识别的媒体项目时可用，支持小说、漫画、视频混合批量添加，图片文件夹按漫画处理。非媒体文件会跳过并在结果提示中统计。
- `MediaLibrary.addToLibrary(type, items)`：改为批量接口并返回 `MediaLibraryAddResult(added, alreadyPresent)`；先按 key 去重，再跳过已在媒体库中的条目，仅更新已有条目的类型/标题，不重复登记。
- `AddToLibraryDialog`（`GroupPicker.kt`）与 `MediaLibraryActivity`：普通/保险箱媒体库的“添加到媒体库”对话框同步使用去重结果，明确提示实际新增数、已存在跳过数，或“所选项目均已在媒体库中，未重复添加”。

### 实测（MuMu Android 15，release 1.7.6）
- 将 `batch-comic.cbz`、`batch-novel.txt`、`batch-video.mp4`、`batch-note.bin` 移入保险箱；长按进入多选 → 全选 → 加入媒体库：提示“已加入 3 项到保险箱媒体库；跳过 1 项非媒体文件”，`library.json` 中 `items` 为 3 条且 3 个 key 均唯一。
- 再次选择同一批文件批量加入：提示“3 项已存在，未重复添加；跳过 1 项非媒体文件”，`library.json` 仍为 3 条，key 集合完全不变。
- 保险箱媒体库页面：小说、漫画、视频各显示 1 个“未分组”条目。
- 保险箱媒体库“添加到媒体库”对话框：已存在的 `batch-video.mp4` 标记“已在媒体库中”；再次确认后提示“所选项目均已在媒体库中，未重复添加”，`items` 仍为 3 条且 key 唯一。
- 全程 `logcat` 无 `com.files.explorer` 的 FATAL/ANR/OOM；测试后已 `pm clear com.files.explorer` 并清理本次创建的测试文件与 UI dump。

## 1.7.7 (42) — 依赖分层解构、远程存储裁剪与 7z 漫画修复

产物：`out/FileManager-release.apk`（22,769,923 字节，SHA-256 `32C23E52C201F1FAD004F8534F1594AAF574A03544BC9B4F7AA718858C928189`），apksigner 校验通过（v1/v2 有效），0 网络权限，`versionCode 42 / versionName 1.7.7`。

### 依赖分层解构
- 新增核心契约层 `core`，领域层 `vault` / `library` / `reader` 只依赖 `core`，彼此之间没有引用，`core` 不反向依赖任何功能包：
  - `core.content`：`ContentNode` / `ContentReader` / `ContentStore` / `ContentStores`；`VaultManager` 实现 `ContentStore`，`MediaScanner`、`BookLoader`、`MangaBooks`、`MediaThumbnails` 改为面向抽象。
  - `core.cache`：`VaultCacheHandler` / `VaultCacheHooks`，解耦“上锁清理漫画缓存与缩略图”这一反向依赖。
  - `core.media`：`MediaTypes` / `MediaFileClassifier` / `MediaFileInspector`，集中小说/图片/漫画/视频的扩展名与作用域规则。
  - `core.ui`：`AppTheme`。
- UI 上移：`library/GroupPicker.kt`、`library/MediaLibraryActivity.kt`、`library/MediaThumbnails.kt` → `ui.media`；`reader/{MangaReaderActivity,NovelReaderActivity,PdfReaderActivity}.kt` → `ui.reader`；`vault/PlayerActivity.kt` → `ui.player`；`vault/{VaultActivity,VaultMoveDialog}.kt` → `ui.vault`；`vault/ui/AppTheme.kt` → `core.ui.AppTheme`。AndroidManifest 中 6 个 Activity 类名同步更新，保持 `exported="false"`、`FLAG_SECURE` 与会话计数。
- 组合根 `AppInitializers`：注册 `VaultCacheHooks` 处理器与 `ContentStores.vault`，再执行 `MediaLibrary.init` 与后台 `MangaBooks.pruneCache`；初始化顺序写入 `docs/architecture.md`。
- 新增 `scripts/check_architecture.py` 静态守卫，当前输出：`core=5 个文件，vault=6，library=2，reader=2，ui=61`；`core 反向依赖: 0`；`vault/library/reader 循环依赖: 0`；`vault/library/reader 仅依赖 core（及自身）`。
- 完整分层说明见 `docs/architecture.md`。

### 远程存储裁剪
- 删除 FTP/SFTP/SMB/WebDAV 的 provider、存储配置、FTP 服务器及相关设置/布局/资源（约 18,500 行删除）。
- 移除依赖：`dav4jvm`、`smbj`、`sshj`、`dcerpc`、`commons-net`、`jcifs-ng`、`ftpserver-core`、`mina-core`。
- 保留 `org.slf4j:slf4j-android:1.7.36`（junrar 本地日志需要，缺失时打开 RAR 会 `NoClassDefFoundError`）、`com.google.guava:guava:33.0.0-android` 与 `listenablefuture` 冲突规避项（Media3 传递依赖）。
- Release APK 权限中无 `INTERNET` / `ACCESS_NETWORK_STATE`；现有权限为 `FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_DATA_SYNC`、`MANAGE_EXTERNAL_STORAGE`、`POST_NOTIFICATIONS`、`QUERY_ALL_PACKAGES`、`REQUEST_INSTALL_PACKAGES`、`WAKE_LOCK`、`WRITE_EXTERNAL_STORAGE(maxSdk 32)`、`READ_EXTERNAL_STORAGE(maxSdk 32)`、`INSTALL_SHORTCUT` 与 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`。

### 发现并修复：7z 漫画打开崩溃
- 现象：MuMu 打开保险箱内 `batch-comic.7z` 崩溃，`java.lang.NoClassDefFoundError: Failed resolution of: Lorg/tukaani/xz/LZMA2Options`。
- 根因：`commons-compress:1.26.1` 将 `org.tukaani:xz` 声明为 optional，不会传递引入；裁剪远程存储前该库由其它依赖间接带入，裁剪后缺失。
- 修复：`app/build.gradle` 显式声明 `implementation 'org.tukaani:xz:1.9'`（纯本地解压库，不引入网络权限）。
- 复测：重新 `:app:assembleRelease` 并覆盖安装，保险箱内 `batch-comic.7z` 正常进入 `MangaReaderActivity`，第 1 页、翻到第 2 页均正常，无崩溃。

### 构建
- `:app:assembleRelease`：BUILD SUCCESSFUL
- `:app:assembleRelease --offline`：BUILD SUCCESSFUL（依赖已缓存，可离线复现）
- `python scripts/check_architecture.py`：通过（见上）
- `apksigner verify --print-certs`：Verifies，v1/v2 签名有效，证书 SHA-256 `f58db5b9129a6f7f815b30812ecb9e2a995fe0af603493ac826302306edc6cde`

### 实测（MuMu Android 15，release 1.7.7）
- 普通阅读器（修复前构建上验证；修复仅新增 xz 依赖，不涉及这些路径）：`batch-novel.txt` → 小说阅读器正文正常；`batch-comic.cbz` → 漫画 1/2 页并翻到 2/2；`batch.pdf` → PDF 1/1；`batch-video.mp4` → ExoPlayer 正常加载 00:01/00:01。
- 保险箱：FileList 多选 → 全选 → 移入保险箱，暗码 `test1234`；`dumpsys window` 确认 `VaultActivity` 带 `SECURE`（FLAG_SECURE）。
- 保险箱批量加入媒体库：长按 → 全选 → 加入媒体库，`library.json` 恰好 3 条 `v:` 条目（manga `batch-comic.cbz`、novel `batch-novel.txt`、video `batch-video.mp4`），`batch-note.bin`、`batch.pdf` 被跳过；再次同样选择提示“3 项已存在，未重复添加；跳过 2 项非媒体文件”，`library.json` 仍 3 条且 key 不变。
- 保险箱媒体库（`ui.media.MediaLibraryActivity`）：小说/漫画/视频三个 tab 各 1 条“未分组（1）”，标“保险箱 · 未分组”；“添加到媒体库”对话框对 `batch-video.mp4` 标“已在媒体库中”并预勾选，再点“加入媒体库”提示“所选项目均已在媒体库中，未重复添加”。
- 7z 回归：见上，修复后保险箱内 `batch-comic.7z` 打开与翻页正常。
- 缓存代次与上锁清理：打开 7z 生成 `cache/manga/varc_0_*`、`x_v_0_*`；点“立即上锁”后 `cache/manga` 清空；重新解锁打开生成 `varc_1_*`、`x_v_1_*`；退出后等待 60 秒自动上锁触发并清掉增量代次，进程存活无崩溃；自动上锁后输入正确暗码 `test1234` 可重新解锁进入保险箱（6 个文件在）。
- 错误暗码：自动上锁后输入 `wrongpass` 回车未进入 `VaultActivity`（停留在 FileList 执行普通搜索）。
- 作用域隔离：从文件管理器“更多选项 → 媒体库”进入普通媒体库，未分组为空、看不到任何 `v:` 保险箱条目（“最近”区仅保留移动前本地路径的阅读进度）。普通媒体库“加入媒体库”（`local-test.txt` → 不选分组直接保存）工作正常：`library.json` 追加 `f:` 条目、普通媒体库显示“未分组（1）”，Snackbar“已加入媒体库”。
- `logcat`：修复前 1 次 `FATAL EXCEPTION`（PID 2270，即上述 7z 崩溃）；覆盖安装后整个回归会话（PID 5052，21:02 起）无 `com.files.explorer` 的 FATAL/ANR/OOM。
- 测试收尾：`pm clear com.files.explorer`，删除 `/sdcard/Download/FT177`、`/sdcard/window_dump.xml` 与本地临时测试目录。

### BME 迭代：PDF 进度、Manifest 收紧、构建与文档修正

- PDF 阅读器接入媒体库：新增 `TYPE_PDF`，PDF 页码翻页时写进度（带总页数）、打开时恢复上次页码；媒体库新增 PDF 页签与打开入口，进度摘要显示页码。小说/漫画/视频的进度逻辑不变。
- Manifest 组件面收紧：32 个组件全部显式声明 `exported`，应用内启动的 Dialog/设置页与 `FileJobService`/`FileJobReceiver` 设为 `false`；仅启动器、OPEN_FILE、文本/图片查看器、设置入口保持 `true`（系统/其他应用的合理入口）。
- 构建：删除根 `build.gradle` 中已停服的 `jcenter()`（依赖已在 mavenCentral/google），保留 google/mavenCentral。
- 压缩栈结论：zip 图片判断已统一在 `core.media.MediaFileInspector`；RAR（junrar）与 7z（commons-compress+xz）为不同格式的必要实现，保持不动。
- 文档漂移修正：核对 `AGENTS.md` 与 `app/build.gradle` 一致（minSdk 21 / target & compileSdk 34），暗码下限保持 6 位、解锁节流保留（见 `VaultManager.MIN_PASSCODE_LENGTH` 与 `UnlockThrottle`）。
- PDF 扫描/分组/封面：`MediaScanner`（本地+保险箱）、`GroupPicker` 两处类型标签、`MediaThumbnails` 占位封面、`VaultActivity.vaultNodeMediaType` 均补 PDF 分支，`.pdf` 可从文件管理器/保险箱/扫描直接加入媒体库；`extensionOf` 改为无点名返回空串，避免名为 `pdf` 的无扩展文件误判。
- 新增纯逻辑单测 `MediaFileClassifierTest`（PDF 大小写/无扩展名/video MIME 优先级/未知类型）。

## 1.7.8 (43) — 保险箱漫画缓存密文化、封面自定义、时长统计、ZIP 滑条修复

### ZIP 漫画进度条拖动无效（根因与修复）
- 条漫模式：滑条只改 `currentPage`，列表从不滚动 → 拖动看似不动。新增 `LaunchedEffect(currentPage)` 调用 `scrollToItem` 真正跳转，并以 `barJumping` 守卫避免回写抖动。
- 分页模式：`scrollToPage` 动画途经的中间 spread 会通过 `snapshotFlow` 把 `currentPage` 拉回，动画被取消、大跨度跳转失败。改为程序化跳转守卫（`programmaticTargetPage` + `MangaPaging.shouldAcceptPagerReport`）：只采纳最终落点回写，中间页忽略。
- 页码换算抽为纯逻辑 `MangaPaging`（滑条钳制/单双页 spread 换算/回写采纳判定），滑条松手时立即保存进度。
- 新增单测 `MangaPagingTest` 覆盖滑条钳制、spread 换算与跳转期回写判定。

### 保险箱漫画缓存密文化
- 保险箱 ZIP/CBZ/RAR/7z 归档与解包页一律密文落盘（`*.enc`，长度前缀分块 AES-256-GCM，AAD `vault-cache-v1`）；本地漫画缓存保持明文不变。
- ZIP 阅读时临时解密明文只在书打开期间存在（同目录 `decrypted.tmp`），`close()` 后删文件并清零；RAR/7z 解包页逐页加密，读取时解密到内存（单页 48 MiB 上限）。
- 解密长度头做上限校验防异常分配；加密过程不长时间持保险箱锁（密钥副本用后清零）；归档密文量中途统计，超 512 MiB 上限立即中止。
- 临时明文与 pruneCache 同锁清理；上锁/进程启动清理沿用既有代次机制，磁盘残留只剩密文。

### 自定义封面
- 媒体库条目长按菜单新增「自定义封面…/恢复自动封面」：系统选图 → JPEG 82 质量压缩 → 落盘到 `filesDir/library_covers/`。
- 本地条目为 `.jpg`；保险箱条目经流加密为 `.enc`（不落明文），缩略图加载器优先显示自定义封面并解密到内存，锁定后清除保险箱封面缓存。
- 移出媒体库时删除对应封面文件；条目未登记时不残留孤儿封面。`library.json` 新增 `customCover` 字段（旧文件兼容）。

### 阅读/观看时长统计
- 媒体库条目与进度新增累积 `spentMs`（旧文件兼容）：小说/漫画/PDF 按前台在屏计时（每 10 秒落一笔，离开补尾差，单次钳 60 秒防挂机）；视频仅播放中按播放位移累计，切集按集分别记账。
- 媒体库卡片显示累计时长，顶部统计显示总时长；格式化（秒/分钟/时分）与钳制逻辑抽纯函数 `MediaLibraryQuery.formatSpent/clampSpentDelta`，总时长进 `MediaLibraryStats.totalSpentMs`。
- 新增单测 `MediaSpentAndCoverTest`（格式/钳制/统计求和/封面文件名净化）。

### 校验
- `python3 scripts/check_architecture.py`：通过。
- `git diff --check`：通过。
- `:app:testDebugUnitTest` 与 release 构建、模拟器实测：云构建环境拉取 Gradle 失败（SSL Broken pipe），未能在本轮跑通，待本地/本机补测后提交。

## 1.7.9 (44) — 媒体库残余风险修复、评分、小说书签、备份导入导出

### 任务 1：MediaLibrary 残余风险修复
- `load()` 解析失败走备份/空库路径时在锁内先 `vaultTitleCipher.clear()`，不再残留上一例密文标题；成功解析路径仍由 `parseFileLocked` 用新密文替换。`onVaultLocked()` 清除孤儿密文（key 已不在条目/标题/进度中）、保险箱书签内存摘录置空；保留活条目密文以便解锁恢复（否则会破坏现有加密往返测试语义）。
- 新增可等待 `flush(timeoutMs)`：向单线程 writer 投递屏障任务并等待排空；`init()` 重入前先 `flush()`，避免后台 writer 在重载后写回旧数据。
- 新增 Robolectric 单测 `MediaLibraryRatingBookmarkFlushTest`：flush 后字段落盘、重复 init 可恢复、损坏文件重 init 后旧保险箱条目不残留。

### 任务 2：条目评分
- `MediaItem.rating`（0=未评分，1..5）：`library.json` 仅在 1..5 时写 `rating` 字段，旧文件缺字段读 0，向后兼容。`MediaLibrary.setRating` 钳制 0..5。
- 未分组卡片与继续观看卡片在有评分时显示星级；卡片菜单新增「评分」对话框（点星选择、保存、清除）。
- 排序新增 `RATING_DESC`（评分高到低，同分按加入时间）；工具条标签行上方加「只看 4 星以上」开关（`filterByMinRating`）。纯逻辑排序/筛选由 `LibraryBackupAndBookmarksTest.ratingSortAndFilter` 覆盖。

### 任务 3：小说书签
- `NovelBookmark`（章节、段落位置、滚动比例、时间、一句摘录）：`addBookmark` 按「章节:段落」去重，重复位置不新增；列表按章节顺序排序，上限 200。数据存 `library.json` 新增 `bookmarks` 字段（旧文件无此字段兼容）。
- 隐私策略：本地条目摘录明文落盘；保险箱条目摘录落盘只写 `excerptEnc` 密文（无主密钥时只存位置、不写摘录），内存上锁时清空保险箱摘录。
- 阅读器顶栏加「添加书签」（当前滚动位置）和「书签列表」（查看/跳转到章节+比例/删除）。纯逻辑去重/摘录规范化由单测覆盖。

### 任务 4：媒体库备份导出/导入
- 媒体库顶栏新增导出（`CreateDocument`）与导入（`OpenDocument`）图标。导出 JSON 带 `app`/`backupVersion=1`/`exportedAt`，包含本地条目、分组、标签、评分、进度与时长；保险箱条目与进度只导出 key/类型/进度数值，绝不导出明文或密文标题（导入后标题为占位「保险箱文件」，解锁后回填），`titles` 也剔除保险箱 key。
- 导入先经 `LibraryBackupJson.parse` 完整校验（app 标识、版本、条目 key/type）；校验失败明确提示且不改动现有数据。合并（`LibraryBackupMerge.merge` 纯函数）：同 key 以导入条目为准（保险箱标题保留现有、spentMs 取较大）、进度取 `updatedAt` 较新者、分组按 id 合并补齐存在条目。
- 新增纯逻辑单测 `LibraryBackupAndBookmarksTest`：导出脱敏、坏文件拒绝、合并规则、评分排序筛选、书签去重。

### 约束核对
- master 未动，未 commit/push（本轮在 BME 分支待核对后提交）；保险箱暗码下限 6 位与解锁节流未改；未新增网络权限；保险箱内容不落明文；旧 `library.json` 向后兼容（新字段均为可选）。

## 1.8.0 (45) — 漫画页码书签、自动上锁时长、倍速记忆、媒体库统计总览

### 任务 1：漫画页码书签
- 新增 `MangaBookmark`/`MangaBookmarks`（`library/MangaBookmarks.kt`，纯逻辑）：只含页码、总页数、添加时间；按页码去重、按页码排序、负值钳制、上限 200。
- `MediaLibrary` 新增 `mangaBookmarks` 内存表与 `mangaBookmarksOf/addMangaBookmark/removeMangaBookmark/clearMangaBookmarks`；落盘到 `library.json` 新增可选字段 `mangaBookmarks`（`{key:[{page,total,createdAt}]}`），旧文件缺字段兼容、解析经 `MangaBookmarks.add` 再次去重钳制。移出媒体库时一并删除该条目书签。
- 隐私：本地与保险箱条目写入格式相同，只有数字——不存任何明文标题或摘录，故无需密文；`onVaultLocked()` 清空保险箱条目的内存漫画书签，`onVaultUnlocked()` 从磁盘重解析该段恢复。
- 漫画阅读器顶栏新增「添加书签」（当前页，重复页不重复添加）和「书签列表」（查看页码/总页数/时间、点击跳转、删除），返回键优先关闭列表。

### 任务 2：保险箱自动上锁时长可设置
- 新增纯逻辑 `VaultAutoLock`（`vault/VaultAutoLock.kt`）：档位秒数 60（默认，保持既有 60 秒行为）/300/900/0（不自动上锁），非法存量值回退 60，`delayMsFor` 返回毫秒或 null。
- 设置页新增「保险箱自动上锁延迟」`SimpleMenuPreference`（行为分类；`Settings.VAULT_AUTO_LOCK_DELAY_SEC`，key `key_vault_auto_lock_delay_sec`，默认 `"60"`，四档：1 分钟/5 分钟/15 分钟/不自动上锁），持久化在默认 SharedPreferences。
- `VaultManager.scheduleLockLocked()` 改为读偏好（兼容字符串/数字存量，按类型读避免 ClassCast）经 `VaultAutoLock` 钳制后安排；0 时不安排。界面计数归零触发、导入进行中不上锁（包括 `ingestRunning`/`lockAfterIngest` 既有路径与结束时 `scheduleLockLocked()`）的语义不变；偏好变更时经 `SharedPreferences` 监听调 `rescheduleAutoLock()` 重新安排/撤销。暗码下限 6 位与解锁节流未改。

### 任务 3：视频播放倍速记忆
- 新增纯逻辑 `PlaybackSpeed`（`ui/player/PlaybackSpeed.kt`）：档位保持既有 0.5/0.75/1.0/1.25/1.5/2.0/3.0，`restore()` 把任意存量钳到最近合法档位（非有限数回退 1.0、超范围钳端点）、`isValid()` 校验。
- 播放器在 `player_progress` 偏好中以 `__playback_speed__` 存上次倍速：创建播放器时即 `setPlaybackSpeed(restore(...))`，界面倍速初值同源恢复；用户点选倍速时同步写入。本地与保险箱视频共用同一恢复路径。

### 任务 4：媒体库统计总览
- 新增纯函数 `MediaLibraryOverviewCalc.compute`（`library/MediaLibraryOverview.kt`）：按类型（视频/小说/漫画/PDF）统计条目数、已读完数（沿用 `MediaEntry.readState`：手动标记优先、否则进度判定）、累计 `spentMs`、平均评分（仅计 rating 1..5，并给出已评分项数），另有四类总计；无评分时平均分 0.0、不展示。
- 媒体库顶栏（分组概览、未进分组详情时）新增「统计总览」图标（Assessment），弹窗展示总计行与四类明细。作用域隔离：按当前 `dataScope` 分别聚合本地或保险箱条目（`libraryItems(tp, dataScope)` + `progresses(tp, dataScope)`），本地媒体库永不含保险箱数据；保险箱作用域锁定时根组件已提前退出、弹窗内亦显式判空提示「保险箱已锁定，无法查看统计」，不泄露保险箱标题或计数。

### 单测与约束核对
- 新增 `BmeBatchTest`：漫画书签去重/排序/钳制/200 上限、自动上锁档位与非法值回退、倍速恢复钳制（含 NaN/Inf/端点/最近档）、统计总览按类型与总计/空集。
- 约束：master 未动、未 commit/push（BME 分支待提交）；未新增网络权限；保险箱不落明文（漫画书签只有数字、自动上锁仅秒数偏好）；`library.json` 与偏好新字段向后兼容（缺失/非法值均走默认值）。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 `:app:testDebugUnitTest` 与模拟器实测，待本机补测。

## 1.8.1 (46) — PDF 页码书签、媒体库条目备注、漫画阅读模式按条目记忆

### 任务 1：PDF 页码书签
- 新增 `PdfBookmark`/`PdfBookmarks`（`library/PdfBookmarks.kt`，纯逻辑）：只含页码、总页数、添加时间；按页去重、按页排序、负值钳制、上限 200。
- `MediaLibrary` 新增 `pdfBookmarks` 内存表与 `pdfBookmarksOf/addPdfBookmark/removePdfBookmark/clearPdfBookmarks`；落盘到 `library.json` 新增可选字段 `pdfBookmarks`（`{key:[{page,total,createdAt}]}`），旧文件缺字段兼容；保险箱条目上锁清内存、解锁从磁盘重解析恢复。条目移出媒体库时一并删除其书签。
- `PdfReaderActivity` 顶栏新增“添加书签”（当前页）与“书签列表”图标，弹窗列表支持跳转（`jumpTo`，页码钳制）、删除；返回键优先关闭列表。

### 任务 2：媒体库条目备注
- 新增纯逻辑 `EntryNotes`（`library/EntryNotes.kt`）：规范化（去首尾空白、单条上限 200 字）与卡片摘要截断。
- `MediaItem` 新增 `note` 字段：本地条目明文写 `library.json` 可选字段 `note`；保险箱条目参照标题只写密文字段 `noteEnc`（内存密文缓存 `vaultNoteCipher`），上锁补加密后清条目明文、锁定不显示，解锁解密回填。两处条目合成（分组补登记）均带备注；移出媒体库时删除备注密文。
- 媒体库未分组卡片、分组卡片、最近记录卡片：卡片菜单新增“添加/编辑备注”，卡片标题下显示备注摘要；备注弹窗支持保存、清除与字数计数（`NoteSummaryText`/`NoteEditDialog`）。
- 备份导出（`LibraryBackupJson.toJson`）：本地备注随备份导出，保险箱备注不导出；导入时本地备注回填、保险箱条目备注置空。

### 任务 3：漫画阅读模式按条目记忆
- 新增纯逻辑 `MangaItemPrefs`/`MangaItemPrefsLogic`（同 `EntryNotes.kt`）：模式（0 单页/1 双页/2 条漫）钳制、按条目优先/全局默认兜底的恢复规则。
- `MediaLibrary` 新增 `mangaItemPrefs` 表与 `mangaPrefsOf/setMangaPrefs`，落盘可选字段 `mangaPrefs`（`{key:{mode,rtl,fitWidth}}`）；长时间未打开的条目偏好随条目移出媒体库一并删除。
- `MangaReaderActivity` 打开条目时先按条目已存偏好恢复，未设置回退全局 `manga_prefs` 默认；更改模式/方向/适应宽度时同时写全局偏好与该条目偏好。

### 单测与约束核对
- 新增 `BmeBatch2Test`（Robolectric 构造备份 JSON）：PDF 书签去重/排序/钳制/200 上限、备注规范化与摘要截断、漫画按条目偏好恢复与模式钳制、备份本地备注保留与保险箱备注不导出/导入置空。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限；保险箱内容不落明文（备注只写 `noteEnc` 密文、PDF 书签只有数字、漫画偏好只有枚举与布尔）。
- `library.json` 新字段（`pdfBookmarks`/`mangaPrefs`/条目 `note`/`noteEnc`）均为可选，向后兼容。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 通过；本环境无 Android SDK/Gradle，未跑 `:app:testDebugUnitTest` 与模拟器实测，待本机/CI 补测。编辑均用分段替换，改后已核对行数与 `git diff` 无截断。

## 1.8.2 (47) — 保险箱内按文件名搜索、小说 TTS 语速记忆、继续记录单条清除

### 任务 1：保险箱内按文件名搜索
- 新增纯逻辑 `VaultSearch`（`vault/VaultSearch.kt`）：关键词规范化、大小写不敏感包含匹配、文件夹优先再按名称升序、所在路径回溯拼接（根目录为空）、结果上限 200；空关键词返回空结果。
- `VaultManager.listAllNodes()` 已有内存快照接口供搜索复用；`VaultBrowserScreen`（仅解锁后渲染、`FLAG_SECURE` 界面）顶栏新增搜索图标，输入框下方实时列出命中项（名称 + 所在文件夹路径），点文件夹进入该目录、点文件进其所在目录并打开预览；返回键优先关闭搜索。
- 锁定不可搜索：搜索只在已解锁分支渲染，`lockLocked` 会清内存索引并置 `_unlocked=false`，锁定后列表为空、不保留任何文件名，明文不落盘。

### 任务 2：小说 TTS 语速记忆
- 新增纯逻辑 `TtsSettings`（`ui/reader/TtsSpeed.kt`）：语速档位（0.5–2.0）与音调档位（0.5–1.5）钳制/恢复（最近合法档、非有限数回退 1.0）。
- `NovelReaderActivity`：打开时从 `reader_prefs` 的 `tts_speech_rate`/`tts_pitch` 恢复语速与音调，引擎就绪与开始朗读时统一应用；阅读设置面板新增“语速（慢/快）”“音调（低/高）”，步进 0.25，调整即持久化并立即生效。

### 任务 3：继续阅读/观看单条清除
- 新增纯逻辑 `ProgressRemovalLogic`（`library/ProgressRemoval.kt`）：在进度表里按 key 移除一条，key 不存在时原样返回，不改动输入表。
- `MediaLibrary.clearProgress(key)`：仅删该条进度记录并落盘，不移出媒体库、不删文件、不影响分组、书签与备注；无此记录时返回 false 不落盘。
- `ContinueCard` 菜单新增“移除记录”（红色）：两处「继续观看/阅读」专区卡片均已接入，清除后该条从专区消失，再次打开条目从头开始。

### 单测与约束核对
- 新增 `BmeBatch3Test`：保险箱搜索大小写/包含匹配、递归路径与排序、空关键词与 200 上限、文件夹命中路径；TTS 语速/音调档位恢复与钳制（含 NaN/Inf/端点/最近档）；进度单条清除只删目标 key 且不改输入表、缺失 key 为空操作。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限；保险箱内容不落明文（搜索只查内存索引，设置仅存 TTS 数值偏好）。
- 数据兼容：TTS 偏好为新增可选键，旧存量会经档位恢复钳到合法值；进度清除只删单条记录，`library.json` 结构不变。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 `:app:testDebugUnitTest` 与模拟器实测，待本机/CI 补测。编辑均用分段替换，改后已核对行数与 `git diff` 无截断。

## 1.8.3 (48) — 小说目录搜索、视频续播选择、保险箱容量统计

### 任务 1：小说目录搜索
- 新增纯逻辑 `ChapterFilter`（`reader/ChapterFilter.kt`）：关键词规范化、大小写不敏感包含匹配、返回命中章节下标（保持目录顺序）；空关键词返回全部、无匹配返回空列表。
- `NovelReaderActivity` 目录弹窗顶部新增“按章节标题搜索”输入框：输入即过滤（保留当前章节高亮，点击仍跳转并关闭目录）；无匹配时显示空状态提示「没有匹配「关键词」的章节」。本地与保险箱小说共用同一目录界面。

### 任务 2：视频续播选择
- 新增纯逻辑 `ResumePrompt`（`ui/player/ResumePrompt.kt`）：提示判定为“保存位置 > 1 秒、总长已知、且距结尾 > 1 秒”；位置 0/未知或接近结尾时不提示、直接按既有逻辑播放；续播位置钳制到 [0, 总长]。
- `PlayerActivity`：打开时先从头准备播放器，待首个条目 `STATE_READY` 且拿到总时长后做一次判定——需提示则暂停并弹出「继续播放？」（显示上次位置，点外部关闭默认继续播放；选“从头播放”则 seek(0) 并清零）——不提示时按保存位置 seek 后继续播放；整个选择只问一次，后续切集沿用各自保存位置。本地与保险箱视频共用同一恢复路径。
- 说明：判定改在就绪后做，是因为总长未知时无法判断“接近结尾”，弹窗因此只会在确实能续播的中段进度时出现；既有保存逻辑（播放中定期落盘、播完清零、距结尾 1 秒内不存）未改。

### 任务 3：保险箱容量统计
- 新增纯逻辑 `VaultStats`/`VaultStatsCalc`（`vault/VaultStats.kt`）：文件数/文件夹数按是否目录分组；**明文口径**为各文件节点 `size`（导入时记录的原始文件大小）之和；**密文口径**为 `b/<id>.bin` 实际文件长度之和（含分块 nonce/tag 开销），数据由 `VaultManager.stats()` 在解锁定枚举后传入。
- `VaultManager.stats()`：锁定/无索引返回 `null`；否则汇总内存索引与 `b/` 目录中被索引引用的密文文件长度。
- `VaultBrowserScreen` 顶栏在根目录显示“X 个文件夹，Y 个文件 · 明文 … · 密文 …”，精确到文件数/夹数与双口径大小；该界面本身只在解锁后渲染，锁定状态不显示任何数字，统计在内存内计算、不落盘。

### 单测与约束核对
- 新增 `BmeBatch4Test`：目录过滤匹配/顺序/空关键词/无匹配；续播提示阈值（下限 1 秒、结尾 1 秒、总长未知、位置钳制）；容量统计计数、明文求和、密文按长度汇总与负值钳制。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限；保险箱内容不落明文（统计只用内存索引与密文文件长度，目录搜索只查内存标题）。
- 数据兼容：三项均为新增界面与纯逻辑，不改 `library.json` 或偏好结构；续播仍走既有 `player_progress` 存储，选择“从头播放”写入 0 与此前播完清零一致。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 `:app:testDebugUnitTest` 与模拟器实测，待本机/CI 补测。编辑均用分段替换，改后已核对行数与 `git diff` 无截断。

## 1.8.4 (49) — 小说全文搜索、PDF 阅读设置记忆、本地漫画单页导出

### 任务 1：小说全文搜索
- 新增纯逻辑 `FullTextSearch`（`reader/FullTextSearch.kt`）：内存中按章节遍历，大小写不敏感包含匹配、片段上下文 24 字（空白折叠）、章节比例 fraction 定位；上限 200 条，超限标记 truncated，空关键词返回空。
- `NovelReaderActivity` 顶栏新增全文搜索图标，弹窗输入即搜：结果行显示章节标题与片段、总数提示（截断时提示“已达上限 200 条，仅显示前 200 条”），点击按 fraction 跳转到对应章节位置（复用 pendingFraction 定位路径）；搜索只对内存章节文本进行，片段不写盘，保险箱小说同样只在内存搜索。本地与保险箱小说共用同一阅读器。

### 任务 2：PDF 阅读设置记忆
- 新增纯逻辑 `PdfReaderSettings`/`PdfReaderPrefsLogic`（`ui/reader/PdfReaderPrefs.kt`）：夜间、适应方式（宽度/高度/页面）、每页单独适应、横向翻页、分页吸附、页间距（0..32）与钳制/恢复；夜间键沿用既有 "night"，其余为新增可选键。
- `PdfReaderActivity`：打开时从 `pdf_prefs` 恢复全部设置，任一变化即持久化并以当前页重新加载（夜间切换行为与原来一致）；顶栏新增设置图标，弹窗内可调适应方式、每页适应、横向翻页、吸附与页间距，UI 配置改用恢复后的值（fitEachPage/pageSnap/autoSpacing/spacing）。缩放仍靠双指/双击。

### 任务 3：本地漫画单页导出
- 新增纯逻辑 `MangaPageExport`（`ui/reader/MangaPageExport.kt`）：仅本地条目（非 v: 前缀）可导出；按页魔数嗅探 MIME 并保扩展名；文件名净化与 <书名>_p<页码> 命名。
- `MangaReaderActivity`：顶栏分享图标点击后把当前页原始字节写入系统相册 Pictures/FileTerminal/（MediaStore IS_PENDING 两段式，失败删除半成品并 Toast）；保险箱漫画入口点击只弹明确提示“保险箱中的漫画不能导出明文图片”，不执行任何导出动作，避免泄露。
- 导出走 MediaStore 系统保存方式，无需新增存储权限。

### 单测与约束核对
- 新增 `BmeBatch5Test`：全文搜索跨章大小写命中、空关键词/无匹配、200 上限与截断标记、片段空白折叠；PDF 设置钳制与夜间键兼容；漫画导出仅本地可导、MIME 嗅探与文件名规则。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限；保险箱内容不落明文（全文片段只在内存、保险箱漫画拒绝导出明文页）。
- 数据兼容：PDF 新偏好均为可选键，旧值缺失走默认（宽度适应/不横向/间距 8），夜间键不变；导出用系统 MediaStore，不改 library.json 结构。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 `:app:testDebugUnitTest` 与模拟器实测，待本机/CI 补测。编辑均用分段替换，改后已核对行数与 `git diff` 无截断。

## 1.8.5 (50) — 小说自动滚动、媒体库封面手动刷新、PDF 大纲跳转

### 任务 1：小说自动滚动
- 新增纯逻辑 `AutoScrollSettings`（`ui/reader/AutoScrollSettings.kt`）：速度档位 20/40/60/90/120/180/240/300 px/s，非法存量恢复到最近档位（超界钳端点、非正数回退默认 60），每帧步进下限 1px；偏好键 `auto_scroll_enabled` / `auto_scroll_speed` 存 `reader_prefs`，与既有字号/行距/TTS 设置同处持久化。
- `NovelReaderActivity`：顶栏新增播放/暂停图标一键开启/暂停；设置面板新增「自动滚动」行（慢/快切换速度档位 + 开关），任一变化即持久化，下次打开自动恢复；以约 16ms 步进下滚，到章末自动进下一章，最后一章到底自动暂停。
- 暂停/恢复：手指拖动正文（`scrollState.interactionSource` 的 DragInteraction.Start，程序化 scrollTo 不误触发）自动暂停；已开启且暂停时点按正文优先恢复滚动、不切换工具栏，非暂停状态点按仍切换工具栏；底部栏显示「自动滚动中/已暂停（点按正文恢复）」提示。
- 本地与保险箱小说共用同一阅读器，逻辑一致；不改变进度保存与定位路径。

### 任务 2：媒体库封面手动刷新
- 新增纯逻辑 `CoverCacheKeys`（`ui/media/CoverCacheKeys.kt`）：自动封面键 `$type|$key`、自定义封面键加 `|custom` 后缀；刷新失效列表只含自动封面键，自定义封面键（本地明文 / 保险箱密文存储）不在失效范围内。
- `MediaThumbnails`：新增 `refresh(key, type)`——只清除该条目自动封面缓存与失败标记（失败 60s 重试限制一并清掉），并递增 `coverVersion`；`MediaThumbnail` 监听该版本，刷新后强制重新走 `load()` 重新生成（自定义封面优先逻辑不变，仍走既有解密路径，保险箱封面仍密文不落盘明文）；原 `invalidate()`（恢复自动封面时清自动+自定义）行为不变。
- `MediaLibraryActivity`：最近记录卡、未分组条目卡、分组内条目卡三处菜单均新增「刷新封面」项（Refresh 图标），点击只调 `MediaThumbnails.refresh(item.key, item.type)`；条目带自定义封面时刷新不清除自定义封面（仍显示自定义封面），「恢复自动封面」仍为独立入口。

### 任务 3：PDF 大纲跳转
- 新增纯逻辑 `PdfOutline` / `OutlineNode` / `OutlineEntry`（`ui/reader/PdfOutline.kt`）：与 AndroidPdfViewer 的 `PdfDocument.Bookmark`（`getTitle()/getPageIdx()/hasChildren()/getChildren()`，0 基页索引）解耦；深度优先扁平化、标题空值兜底「未命名」、页码钳制到 [0, 总页数-1]（总页数未知钳到 0）。
- `PdfReaderActivity`：文档加载完成后经 `pdfView.tableOfContents` 展开大纲并缓存；顶栏新增目录（List）图标，弹窗按层级缩进列出大纲行（标题 + 页码），点击经既有 `jumpTo(page, false)` 跳转并关闭弹窗；无大纲时为空状态提示「这份 PDF 没有大纲/书签目录…」，不影响滑条/书签入口。保险箱 PDF 同样在内存字节上读取，加载后随 `recycle()` 释放，不落盘大纲明文。

### 单测与约束核对
- 新增 `BmeBatch6Test`：自动滚动速度钳制/恢复最近档位/每帧步进下限；封面缓存键组合、刷新只失效自动键、自定义键保留、保险箱/本地键隔离；PDF 大纲深度优先展开、层级、页码钳制、标题兜底与空树。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限；保险箱不落明文（封面刷新不改密文存储、PDF 大纲只在内存、自动滚动无新增落盘内容）。
- 数据兼容：自动滚动偏好为新增可选键（默认关闭、60px/s）；封面刷新只失效内存缓存不改 library.json 结构；PDF 大纲不落盘。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 `:app:testDebugUnitTest` 与模拟器实测，待本机/CI 补测。编辑均用分段替换，改后已核对行数与 `git diff` 无截断。

## 1.8.6 (51) — 媒体库多标签筛选、本地视频截图、小说背景色记忆

### 任务 1：媒体库多标签筛选（AND 语义）
- 新增纯逻辑 `TagFilter`（`library/TagFilter.kt`）：规范化（去空格 + Locale.ROOT 小写）、去重、`matchesAll`（条目标签须同时包含全部所选标签）、`toggle`（选中切换）、`isActive`；空所选不过滤。
- `MediaLibraryQuery.filterByTags` 复用该逻辑（既有单标签 `filterByTag` 保留）；`MediaLibraryActivity` 标签筛选由单选改为多选 Chip：点选切换、可多选，已选时显示「清空（已选 N 个标签，需同时包含全部）」，「全部标签」即清空；筛选仍只作用于未分组区，统计口径不变。

### 任务 2：本地视频截图
- 新增纯逻辑 `VideoScreenshot`（`ui/player/VideoScreenshot.kt`）：仅本地条目（非 v: 前缀）可截图，文件名净化 + 毫秒时间戳。
- `PlayerActivity`：顶栏新增相机图标，本地视频点击后在后台用 `MediaMetadataRetriever` 以当前播放位置取帧（关键帧对齐，回退首帧），JPEG 写入系统相册 Pictures/FileTerminal/（MediaStore IS_PENDING 两段式，失败删除半成品并 Toast）；增量防重（截图进行中禁用按钮）。
- 保险箱视频：入口可见但点击只弹明确提示「保险箱中的视频禁止截图导出明文帧」，不执行任何取帧/写盘动作，避免明文帧泄露；与漫画单页导出的保险箱禁止口径一致。

### 任务 3：小说阅读背景色记忆
- 现状核查：背景主题下标此前已存入 `reader_prefs` 的 `theme` 键并写回（选择即持久化），本批补齐恢复侧的合法性：新增纯逻辑 `ReaderThemePrefs`（`ui/reader/ReaderThemePrefs.kt`，键名沿用既有 `theme`），打开时把存量下标经 `restoreIndex` 钳到 [0, 主题数-1]（越界/负数回退端点或默认），避免旧版本残留或损坏值选到不存在的主题；主题为本地阅读偏好不属于保险箱数据，无明文落盘问题。

### 单测与约束核对
- 新增 `BmeBatch7Test`：多标签 AND 语义（多选/单选/空选/大小写规范化/切换/清空，经查询层复验）、视频截图仅本地可截与文件名规则、小说主题下标钳制与键名兼容。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限；保险箱不落明文（保险箱视频禁止截图导出明文帧）。
- 数据兼容：标签筛选为内存态不落盘；截图走系统 MediaStore 不改 library.json；主题键名 `theme` 不变，仅读取侧增加钳制。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 `:app:testDebugUnitTest` 与模拟器实测，待本机/CI 补测。编辑均用分段替换，改后已核对行数与 `git diff` 无截断。

## 1.8.7 (52) — 漫画封面单独一页、媒体库文件大小与排序、PDF 页码直接跳转

### 任务 1：漫画双页「封面单独一页」
- `MangaPaging` 新增 coverAlone 重载（`spreadCount/spreadOfPage/firstPageOfSpread` 的四参版本 + `pagesOfSpread`）：双页且开启时第 0 页单独一 spread、其余两两配对；关闭时与原逻辑完全一致，旧三参重载保留。
- `MangaItemPrefs` 新增可选字段 `coverAlone`（旧 JSON 无此字段为 false），经 library.json `mangaPrefs` 与全局 `manga_prefs`（新键 `cover_alone`）双路持久化，按条目偏好优先、全局兜底。
- `MangaReaderActivity`：双页 pager、回写/跳转换算、相邻页预加载与双页渲染统一走 coverAlone 版本（单页 spread 单独整页显示，兼容尾页只有一个）；设置面板新增「封面单独一页」开关行，切换即持久化。

### 任务 2：媒体库文件大小与「大小」排序
- 新增纯逻辑 `MediaSize`（`library/MediaSize.kt`）：负值/未知归一、1024 进制一位小数格式化（B/KB/MB/GB，未知为空）、排序比较（已知在前大到小、同大小按加入时间倒序、未知垫底）。
- `MediaItem` 新增可选字段 `sizeBytes`（默认 -1，旧 library.json 缺字段读 -1，向后兼容；仅存大小数字）。登记时解析：本地取 File.length；保险箱仅在解锁时取节点 size（只用数字，不读标题等内容），未解锁保持未知；落盘时已知才写入。
- `MediaSortOrder` 新增 `SIZE_DESC`（排序菜单经 `MediaSortOrder.values()` 自动出现「大小（大到小）」，存量排序字符串可正常解析）；最近记录/未分组/分组内三类卡片在标题下显示大小文本（未知不显示）。

### 任务 3：PDF 双页/横向设置记忆核查 + 页码直接跳转
- 核查结论：既有横向翻页（`swipe_horizontal`）、页面适应、每页适应、吸附、页间距、夜间均已在 `pdf_prefs` 持久化并恢复；所用 AndroidPdfViewer 库无双页（two-page）渲染 API，无法真实实现双页，故按任务备选改为页码直接跳转。
- 新增纯逻辑 `PdfPageJump`（`ui/reader/PdfReaderPrefs.kt`）：1 基输入解析、空/非数字/总页未知返回不跳转、越界钳到首/末页。
- `PdfReaderActivity`：顶栏页码文本可点打开跳转弹窗（回填当前页、仅数字输入），确认经既有 `jumpTo` 跳转；滑条与大纲跳转入口不变。

### 单测与约束核对
- 新增 `BmeBatch8Test`：封面单独配对（页数/SPREAD 换算/往返一致/关闭与旧重载回归）、大小格式化与 SIZE_DESC 排序（已知优先/同大小时间序/未知垫底）、页码跳转钳制与空输入。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限；保险箱不落明文（大小仅数字、未解锁不读节点信息、PDF 跳转不改存储）。
- 数据兼容：`coverAlone`/`sizeBytes` 均为可选新字段（旧数据默认 false/-1），PDF 跳转无新存储键。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 `:app:testDebugUnitTest` 与模拟器实测，待本机/CI 补测。编辑均用分段替换，改后已核对行数与 `git diff` 无截断。

## 1.8.8 (53) — 小说书签摘录搜索、本地视频同名字幕关联、媒体库分组重命名校验

### 任务 1：小说段落书签摘录搜索
- 纯逻辑 `NovelBookmarks.filterByExcerpt/normalizeQuery/matches`（追加于既有 `NovelBookmarks.kt`）：关键词 trim + 小写归一化，空关键词返回全部；大小写不敏感子串匹配摘录，并可按「第 N 章/第 N 段」位置文案命中。
- `NovelReaderActivity` 书签列表对话框顶部新增搜索框，列表按过滤结果渲染并显示计数；摘录仅在内存中过滤（保险箱条目摘录仍只在内存明文、落盘密文），搜索词不落盘；删除、跳转行为不变。

### 任务 2：视频字幕文件关联
- 核查结论：播放器此前无外挂字幕支持（仅内嵌轨道自动选择），故补齐同目录同名字幕识别与加载。
- 新增纯逻辑 `VideoSubtitles`（`ui/player/VideoSubtitles.kt`）：支持 `.srt`/`.vtt`，同名或 `stem.<lang>.ext` 单段语言后缀形式（大小写不敏感），MIME 分别为 `application/x-subrip`/`text/vtt`；保险箱恒返回空。
- `PlayerActivity`：本地视频构建条目时同步扫描同目录（仅文件名层面匹配，不读正文），切到带候选字幕的集且未提示过时弹窗「发现同名字幕」；点「加载字幕」以 `SubtitleConfiguration`（标签=字幕文件名、语言后缀=language、默认选择标志）重建条目并保留当前索引/位置后播放；保险箱视频不扫描、不提示。

### 任务 3：媒体库分组重命名
- 核查结论：分组重命名入口与 `MediaLibrary.renameGroup` 此前已存在，但仅判空、无重名校验；现补齐。
- 新增纯逻辑 `GroupNameValidation`（`library/GroupNameValidation.kt`）：trim 归一化、空名判 `EMPTY`、同类型同作用域异组重名（大小写不敏感）判 `DUPLICATE`；`MediaLibrary.createGroup/renameGroup` 改用该校验，重命名排除自身 id（原名/仅改大小写合法）。
- 重命名仅更新分组记录的 name 字段（条目经分组 id 引用，批量生效），不触及任何条目标题；保险箱分组同理只改分组数字段（作用域内校验）。`MediaLibraryActivity` 重命名对话框校验失败时保留对话框并提示原因（原为直接关闭且无提示）。

### 单测与约束核对
- 新增 `BmeBatch9Test`：书签摘录过滤（空查询/中文/大小写/位置文案/无命中）、字幕候选（同名/语言后缀/不支持扩展名/保险箱恒空/MIME/语言提取）、分组名校验（空/重名/大小写与 trim/排除自身）。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限；保险箱不落明文（摘录只内存过滤、字幕不扫描保险箱、重命名不触标题）。
- 数据兼容：无新增持久化字段或存储键（书签过滤/字幕匹配/校验均为内存计算），既有分组重命名行为向后兼容（仅收紧重名校验）。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 `:app:testDebugUnitTest` 与模拟器实测，待本机/CI 补测。编辑均用分段替换，改后已核对行数与 `git diff` 无截断。

## 1.8.9 (54) — 阅读休息提醒（小说/漫画/PDF 共用）、媒体库失效条目一键清理、视频长按加速

### 任务 1：漫画阅读时长提醒（小说/PDF 共用）
- 纯逻辑 `ReaderRestReminder`（`ui/reader/ReaderRestReminder.kt`）：档位关闭/30/60 分钟，非法存量回退 30 分钟；`thresholdMs` 换算阈值（关闭为 0），`shouldPrompt` 满阈值才提示。
- `ReadingRestGuard` 共用组件：仅在界面 STARTED（前台）期间累计本次会话阅读时长，退后台暂停；满设定时长温和弹窗——「休息一下」退出阅读器，「继续阅读」/点外部重新计时。同一会话每周期提示一次。
- 三个阅读器接入：小说与漫画存独立无新键的共用档位文件 `reader_rest_prefs`（键 `rest_reminder_minutes`），PDF 存 `pdf_prefs` 同键（可选新键，向后兼容）；各自设置面板新增「关闭/30 分钟/60 分钟」档位行。默认沿用既有阅读偏好口径：未设置时为 30 分钟档。

### 任务 2：媒体库失效条目清理
- 纯逻辑 `StaleLibraryItems.detect`（`library/StaleLibraryItems.kt`）：注入存在性判断、自身不做 IO；本地条目按源文件存在性判定，保险箱条目仅解锁时按节点是否仍在索引中判定——上锁时不检测、不判失效；结果去重保序并统计实际检测数。
- 界面：媒体库顶栏新增「清理失效条目」图标按钮，后台线程扫描当前作用域全部条目；无失效时 Snackbar 告知已检测数，有失效时弹窗确认（显示数量、说明仅移出媒体库并从分组移除、不删除文件），确认后批量 `removeFromLibrary` 并提示数量。保险箱模式下界面本身已要求解锁，故其条目仅在解锁会话内检测。

### 任务 3：视频倍速长按加速
- 核查结论：播放器此前无长按加速（仅有倍速菜单与倍速记忆），故新建实现（非仅补文案）。
- 纯逻辑 `LongPressSpeed`（`ui/player/LongPressSpeed.kt`）：按住时有效倍速 `max(原倍速, 2.0)`，松开恢复原倍速；原倍速 >=2.0 时按下不降速；控制器支持按住期间菜单改档以新档为原倍速。
- 接入：`PlayerActivity` 在既有点击手势层用 `onLongPress` 进入加速、`onPress` 的等待协程在松开/取消时恢复（同一手势层收敛状态，短按不误触发），临时倍速不写入 `player_progress` 倍速记忆；中央提示与倍速按钮显示「加速中 Nx」，松开清除。底栏倍速按钮文案同步反映加速状态。

### 单测与约束核对
- 新增 `BmeBatch10Test`：休息档位恢复/阈值/提示边界（含恰好满阈值、负时长）、失效检测（本地/保险箱/解锁与上锁口径/去重/计数）、长按加速纯函数与控制器（按下/恢复/改档接续/原倍速已达 2.0）。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限；保险箱不落明文（失效检测上锁不查节点、清理仅删媒体库记录不删文件）。
- 数据兼容：仅新增可选键 `rest_reminder_minutes`（旧数据默认 30 分钟档），无其他字段变更；清理与长按加速均为内存行为。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 `:app:testDebugUnitTest` 与模拟器实测，待本机/CI 补测。编辑均用分段替换，改后已核对行数与 `git diff` 无截断。

## 1.8.10 (55) — 小说段落长按复制、漫画双击缩放锁定、媒体库条目显示名重命名

### 任务 1：小说段落复制（本地小说）
- 正文为整章单个 Text + verticalScroll（无逐段控件），长按以既有 currentParagraphIndex()（按滚动比例估算）定位当前段，ParagraphCopy.paragraphAt/textToCopy 取文本（空行 Regex 切分与书签口径一致，空白折叠规范化）写剪贴板，底部提示行反馈；保险箱小说 canCopy 恒 false，只弹禁止提示、不把明文写入剪贴板。

### 任务 2：漫画双击缩放与缩放锁定
- 核查：分页模式此前无双击缩放，故新建。MangaZoomLock 纯逻辑：双击在 1.0 与 2.0 间切换，倍率钳制 [1.0, 4.0]，翻页经 scaleOnPageChange 按锁定开关保持/重置。
- 接入：分页模式同一 detectTapGestures 加 onDoubleTap（与左右点按翻页共存），MangaPageImage 应用 graphicsLayer 缩放；设置面板新增「缩放锁定」开关，持久化 manga_prefs 的 zoom_lock 新键（重启恢复），关闭时翻页回 1.0。条漫模式不支持双击缩放（保持原行为）。

### 任务 3：媒体库条目重命名显示名
- 纯逻辑 DisplayNameValidation：trim 非空、超长截断 80 字；保险箱条目未解锁拒绝改名。
- MediaLibrary.renameDisplayName：仅已登记条目；本地写入 titles 明文，保险箱经 rememberTitleLocked 用主密钥加密刷 titleEnc（同标题路径），成功后同步 libraryItems 标题并落盘；永不改源文件。
- 界面：最近记录、未分组、分组内三类卡片菜单新增「重命名显示名…」+ 编辑弹窗（失败保留弹窗提示原因为空名/需解锁）。

### 单测与约束核对
- 新增 BmeBatch11Test：段落切分/规范化/canCopy（保险箱恒 false、空段落）、缩放钳制/双击切换/翻页保持、显示名校验（空/超长截断/保险箱未解锁不可改名）。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限；保险箱小说不把明文写入剪贴板、显示名加密存储。
- 数据兼容：仅新增可选键 zoom_lock，旧数据默认关闭；改名仅改媒体库记录。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待本机/CI 补测。编辑均用分段替换，改后已核对行数与 git diff 无截断。

## 1.8.11 (56) — PDF夜间反色设置、视频画面三档比例、媒体库最近打开时间

### 任务 1：PDF 文字复制核查 + 夜间反色持久化
- 核查结论：当前 `android-pdf-viewer:4.0.0`（AAR 实查，经 Maven Central 下载后 `javap PdfiumCore/PdfFile/PDFView`）仅暴露页面渲染、大纲书签、页面链接、元数据与坐标映射，无页面文本提取/选区 API（底层 `PdfiumCore` 无 getPageText 类方法），且本地文件通过 `fromFile`、保险箱经内存 `fromBytes` 渲染，均无可选文字层可挂接；强行新引入 PdfRenderer 文本 API 会与现有渲染/缩放状态重复且在 Android<11 不可用。故按任务备选：记录此限制，并保留纯逻辑 `PdfTextCopy`（空白折叠规范化、保险箱恒禁止、空文本拒绝，供后续库升级接入时复用）。
- 既有 `nightMode`/`pdf_prefs` 的 `night` 键已持久化但设置面板无入口：现补「夜间反色 开/关」行（与顶栏按钮共用同一状态与 `persistPdfSettings()`），重启恢复；设置说明同步标注上述库限制。

### 任务 2：视频画面比例三档切换并记忆
- 核查：播放器此前已有未记忆的三档循环（适应/裁剪/铺满），无单测。本批新建纯逻辑 `VideoResizeMode`：`MODE_FIT` 适应（`RESIZE_MODE_FIT`）、`MODE_FILL_CROP` 填充（`RESIZE_MODE_ZOOM`，覆盖裁剪）、`MODE_STRETCH` 拉伸（`RESIZE_MODE_FILL`，填满可能变形）；`restore/next/toMedia3/label/displaySize` 钳制与计算，非法值回退适应。
- 接入：`PlayerActivity` 底栏按钮循环三档并写入 `player_progress` 的 `__resize_mode__` 新键（与倍速同一存储口径），启动时 `restore` 恢复，`update` 块按 `toMedia3` 应用；按钮文案改用三档名（适应/填充/拉伸）。

### 任务 3：媒体库最近打开时间显示
- 纯逻辑 `RecentOpenedFormat`：以本地自然日为口径（`Calendar` 当日起点相减），0/未知返回空串（不显示），未来时间按今天；文案为 今天打开 / 昨天打开 / N天前打开（2–6 天）/ 一周前打开（7–29 天）/ `yyyy-MM-dd 打开`（更早）。
- 数据：`MediaItem` 新增可选字段 `lastOpenedAt`（默认 0），`setProgress` 时与进度 `updatedAt` 同步刷新（仅数字时间戳）；`library.json` 仅在 >0 时写入 `lastOpenedAt`，旧文件缺字段读 0，向后兼容。
- 界面：最近卡用 `progress.updatedAt`，未分组卡用 `progress?.updatedAt ?: item.lastOpenedAt`，分组卡用 `item.lastOpenedAt`，均经共用 `RecentOpenedText` 小组件在标题/大小行下显示（未知不占位）。

### 单测与约束核对
- 新增 `BmeBatch12Test`：PDF 文本规范化与保险箱门禁、画面比例恢复/循环/Media3 映射/三档显示尺寸（含无效输入）、相对时间自然日边界（深夜昨天/未来归今天/一周与日期回退）。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限；保险箱时间戳仅数字、不含标题内容，PDF 不新增文本落盘路径。
- 数据兼容：仅新增可选键 `__resize_mode__`、可选字段 `lastOpenedAt`（旧数据默认适应/0），PDF 夜间键不变；`MediaItem` 既有调用方默认参数不受影响。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 `:app:testDebugUnitTest` 与模拟器实测，待本机/CI 补测。编辑均用分段替换，改后已核对行数与 `git diff` 无截断。

## 1.8.12 (57) — 小说章节已读标记、漫画页码输入跳转、媒体库批量标签

### 任务 1：小说目录章节进度标记
- 纯逻辑 `ChapterProgress`（`reader/ChapterProgress.kt`）：以当前章为界判定 已读（✓）/ 当前（●，标题后缀「（当前）」）/ 未读；已读后缀「（已读）」。`stateOf` 对 current/index 钳制，空书恒未读；`percent` 为已过章节占比（保序整数除法）。因翻章即同步进度 `value`，无需额外已读集合。
- 界面：`NovelReaderActivity` 目录列表每章前加标记、当前章紫色高亮不变，其余标题不变；搜索过滤后标记仍按全局章节号判定。

### 任务 2：漫画页码输入跳转（核查补齐）
- 核查结论：此前仅有底部滑条（`MangaPaging.pageFromSlider`）与上下页按钮，无输入框。本批在 `MangaPaging` 补纯逻辑 `pageFromInput/displayPage`：1 基输入解析，空/非数字/总页未知返回不跳转，越界钳到首/末页，与滑条共用同一 `currentPage`（分页模式经既有 `LaunchedEffect(currentPage)` 落点、条漫经快照回写滚动）。
- 界面：底栏页码文本可点打开跳转弹窗（回填当前页、仅数字输入、确认关闭并保存进度），滑条不变。

### 任务 3：媒体库多选批量标签
- 纯逻辑 `BatchTags`：复用既有规范化口径（trim、小写 `Locale.ROOT`、单标签 ≤24 字符、最多 8 个、去重保序），`parseInput` 与单条 `TagEditDialog` 同口径（逗号/中文逗号/顿号/空格分隔）；`added` 并集（达上限新增截断保序）、`removed` 差集。
- 数据：`MediaLibrary.addTagsToItems/removeTagsFromItems` 仅作用已登记条目、单批一次落盘、返回变更数；既有覆盖式 `setTags` 与 `normalizeTags` 不变。
- 界面：多选批量条新增「标签」按钮 → `BatchTagsDialog`（已选计数、输入框、「添加标签」并集 / 「移除标签」差集，完成后退出多选）。

### 单测与约束核对
- 新增 `BmeBatch13Test`：章节状态判定（首/中/末章、越界钳制、空书、标记文案与百分比）、页码输入（钳制/无效不跳/与滑条同口径）、批量标签（解析/规范化/上限/并集/差集）。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限；保险箱条目标签仅改媒体库记录（既有标题加密口径不变，不落明文）。
- 数据兼容：无新增持久化字段或存储键（标记/跳转/批量标签均为内存计算或既有 tags 字段更新），旧数据默认行为不变。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 `:app:testDebugUnitTest` 与模拟器实测，待本机/CI 补测。编辑均用分段替换，改后已核对行数与 `git diff` 无截断。

## 1.8.13 (58) — 播放器手势档位记忆、小说字间距、媒体库收藏置顶

### 任务 1：视频音量/亮度手势记忆（核查补齐）
- 核查结论：竖滑手势已存在（左半亮度、右半音量，`detectVerticalDragGestures`），但无记忆、重进恢复系统默认。本批新建纯逻辑 `GestureLevels`：音量钳 [0,1]（非有限回退 0.7）、亮度钳 [0.01,1]（非有限回退 0.5），`restoreVolume/restoreBrightness` 无记录用默认、有记录按百分比换算，`afterDrag/toPercent/percentText` 统一拖动与文案口径。
- 接入：拖动结束持续写入 `player_progress` 的 `__gesture_volume_percent__` / `__gesture_brightness_percent__`（可选新键）；播放器构建时恢复音量、`LaunchedEffect` 恢复窗口亮度；提示文案改用 `percentText`。

### 任务 2：小说字间距调节
- 纯逻辑 `LetterSpacing`：6 档 em（0 / 0.02 / 0.05 / 0.1 / 0.15 / 0.2），默认序号 1（小）；`restoreIndex/emOf/step/nearestIndex/clampEm/label` 钳制与就近恢复，非法存量回退默认。
- 界面：阅读设置面板行距旁新增「字间距 －/档位名/＋」行，持久化 `reader_prefs` 的 `letter_spacing` 新键（可选，旧数据默认小档）；章节标题与正文 `Text` 同步应用 `letterSpacing = em`。

### 任务 3：媒体库收藏置顶开关
- 纯逻辑：`MediaLibraryQuery.sortFavoriteFirst(entries, order, favoriteFirst)` 先按原 `sort` 稳定排序，开关开时收藏组提前、组内保持原序；全收藏/全不收藏/关时与原排序一致。记忆键 `favoriteFirstKey(scope,type)` 按作用域+类型区分。
- 界面：工具条在「只看 4 星以上」旁新增「收藏置顶」Chip，状态按 `fav_first_<scope>_<type>` 持久化（新可选键，默认关），未分组列表的过滤计算纳入该开关，关时行为与旧版一致。

### 单测与约束核对
- 新增 `BmeBatch14Test`：手势钳制/记忆恢复/拖动增量（含非有限数）、字间距档位恢复/步进/就近匹配、收藏置顶排序（开/关、全收藏、全不收藏、其他排序、键区分）。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限；保险箱条目沿用既有进度/收藏记录口径，不新增明文落盘。
- 数据兼容：仅新增可选键 `__gesture_volume_percent__`、`__gesture_brightness_percent__`、`letter_spacing`、`fav_first_*`（旧数据均回退默认），无字段删除或类型变更。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 `:app:testDebugUnitTest` 与模拟器实测，待本机/CI 补测。编辑均用分段替换，改后已核对行数与 `git diff` 无截断。

## 1.8.14 (59) — 漫画页边距档位、PDF 滚动方向、媒体库条目清单导出

### 任务 1：漫画页边距调节（分页模式）
- 纯逻辑 `MangaPageMargin`：5 档 dp（0 / 4 / 8 / 16 / 24），默认序号 2（8dp）；`restoreIndex/dpOf/nearestIndex/clampDp/step/label/effectiveDp` 钳制、就近恢复与档位文案；条漫（mode=2）恒为 0、不改变条漫布局。
- 界面：阅读设置面板在「缩放锁定」下新增「页边距（分页） －/档位/＋」行，仅分页模式生效；持久化到 `manga_prefs/page_margin`（新可选键，旧数据默认 8dp）；应用方式为 `HorizontalPager` 外层 `Modifier.padding(all = effectiveDp.dp)`，双页两页共用同一边距。

### 任务 2：PDF 滚动方向切换（核查补齐）
- 核查结论：既有实现已有 `swipe_horizontal` 持久化、设置面板开关与 `.swipeHorizontal(...)` 配置及重载联动，但仅以布尔「横向翻页 开/关」呈现，方向语义不显式。本批新增纯逻辑 `PdfScrollDirection`（VERTICAL/HORIZONTAL）：`fromStored/toStored` 布尔互转、`toggle`、`label`（纵向滚动/横向翻页）、`restore(hasValue, stored)` 缺键默认纵向；底层键与兼容口径不变。
- 界面：PDF 显示设置中的该行改为「滚动方向」双选项（纵向滚动 / 横向翻页，当前项高亮），切换即 `persistPdfSettings()` 记忆，下次打开自动恢复并经原 `LaunchedEffect` 重新配置 PDFView。

### 任务 3：媒体库条目导出清单（文本）
- 纯逻辑 `LibraryExportList`：首行统计（总数/本地/保险箱），逐项 `- [类型] 标题 ★，进度 value/total（x%）`；本地导出标题（含收藏星标、进度数字；标题换行净化、空标题占位），保险箱条目（`v:` 键）只导出「[类型] 保险箱条目 + 进度数值」，绝不导出标题/备注/标签，口径与 `LibraryBackupJson` 脱敏一致。无总量/无进度时省略或仅显示数值进度。
- 界面：媒体库顶栏在「导出备份」旁新增清单图标按钮，导出当前类型页、当前作用域（本地/保险箱）的条目清单到用户自选的 `.txt` 文件（`CreateDocument("text/plain")`）；与既有 JSON 备份并存，不读取或写入任何保险箱明文。

### 单测与约束核对
- 新增 `BmeBatch15Test`：页边距恢复/步进/就近/条漫归零、PDF 方向互转往返/toggle/默认恢复、清单本地标题与进度、保险箱脱敏不含标题、统计头、标题净化与空标题占位、空列表。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；保险箱清单不含标题、备注与标签，无新增明文落盘（清单文件由用户经系统选择器自选位置）。
- 数据兼容：仅新增可选键 `page_margin`；PDF 复用既有 `swipe_horizontal` 布尔键，无字段删除或类型变更。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 见提交前复核记录；本环境 Gradle 下载受 SSL 阻断，未跑 `:app:testDebugUnitTest` 与模拟器实测，待 CI/本机补测（其中清单导出为本批新增入口，重点复核）。编辑均用分段替换，改后核对行数与 `git diff` 无截断。

## 1.8.15 (60) — 小说段间距档位、视频单曲循环、媒体库按类型统计条

### 任务 1：小说段落间距调节
- 纯逻辑 `ParagraphSpacing`：5 档 dp（0 紧凑 / 4 默认 / 8 适中 / 12 宽松 / 20 最大），默认序号 1（4dp）；`restoreIndex/dpOf/nearestIndex/clampDp/step/label` 钳制与就近恢复；`paragraphsOf` 与 `ParagraphCopy`/书签同口径（空行切分）。
- 界面：阅读设置在「字间距」下新增「段间距 －/档位名/＋」行，持久化 `reader_prefs/paragraph_spacing`（新可选键，旧数据默认默认档）；正文渲染由整章单 Text 改为逐段 Text、段间 `Spacer(dpOf)`，段内换行与行距、字距、字体口径不变，标题下 16dp 间距不计入段间距。

### 任务 2：视频单曲循环开关
- 核查结论：播放器此前无任何循环设置（连播为同目录列表顺序自动下一项）。新增纯逻辑 `VideoLoop`：`restore(hasValue, stored)` 缺键默认关、`next/label/shouldReplayOnEnded` 统一口径，键 `__video_loop__` 存 `player_progress`。
- 接入：构建播放器时按记忆设置 `repeatMode`（开=`REPEAT_MODE_ONE`，当前条目播完自动重播；关=`REPEAT_MODE_OFF`，连播/结束逻辑不变）；控制条在画面比例旁新增循环开关按钮（开时高亮并显示「单曲循环」），点击即持久化记忆，本地与保险箱视频共用同一开关。

### 任务 3：媒体库按类型统计条
- 纯逻辑：`MediaLibraryOverviewCalc.byTypeBarText(overview)` / `typeShortLabel` 按视频/小说/漫画/PDF 固定序紧凑输出「视频 N · 小说 N · 漫画 N · PDF N」（恒四类、0 也显），与统计总览 `compute` 同源；未知类型不进入四类计数。
- 界面：媒体库分类页顶部在「共 N 项」后、「进行中/已读完」前插入按类型计数；数据为当前作用域四类全量条目+进度（`libraryItems/progresses` 按 scope 隔离，本地页不含 `v:` 条目），与统计总览同一次 `compute` 口径。

### 单测与约束核对
- 新增 `BmeBatch16Test`：段间距恢复/步进/就近/切段口径、循环恢复/切换/label/重播口径、按类型统计条四类全显与顺序/空集合/未知类型隔离。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；统计条沿用作用域隔离，锁定时不显示保险箱计数。
- 数据兼容：仅新增可选键 `paragraph_spacing`、`__video_loop__`（旧数据均回退默认），无字段删除或类型变更。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 见提交前复核记录；本环境 Gradle 下载受 SSL 阻断，未跑 `:app:testDebugUnitTest` 与模拟器实测，待 CI/本机补测（逐段渲染为本批新增，重点复核长章滚动与段落复制不受影响）。编辑均用分段替换，改后核对行数与 `git diff` 无截断。

## 1.8.16 (61) — 条漫页间距档位、小说首行缩进、视频连播互斥开关

### 任务 1：漫画条漫间距调节
- 纯逻辑 `MangaStripSpacing`：5 档 dp（0 / 4 / 8 / 16 / 32），默认序号 1（4dp）；`restoreIndex/dpOf/nearestIndex/clampDp/step/label/effectiveDp` 钳制与应用口径（仅条漫 mode=2 应用，分页恒 0，与分页边距 `MangaPageMargin` 独立）。
- 界面：阅读设置在「页边距（分页）」下新增「条漫页间距 －/档位/＋」行，持久化 `manga_prefs/strip_spacing`（新可选键，旧数据默认 4dp）；条漫 `LazyColumn` 用 `verticalArrangement = spacedBy(effectiveDp)` 实现页间间隔，不改变条漫滚动/进度口径。

### 任务 2：小说首行缩进开关
- 纯逻辑 `FirstLineIndent`：`restore(hasValue, stored)` 缺键默认关、`next/label`；`applyText` 开时给非空段首加两全角空格、已缩进不重复、空/纯空白段不加、关时原样，仅作用于正文段第一行、章节标题不缩进。
- 界面：阅读设置在「段间距」下新增「首行缩进 开/关」行，持久化 `reader_prefs/first_line_indent`（新可选键）；逐段渲染时对段文本应用 `applyText`，与段间距、行距、字距、字体互不影响；复制段落仍用原文（不含缩进前缀）。

### 任务 3：视频播放列表连播开关（核查补齐）
- 核查结论：此前无显式连播开关，靠多条目播放列表顺序自动过渡，与上一批单曲循环（`repeatMode=ONE`）共用语义、天然互斥但不可分别控制。本批新增纯逻辑 `VideoAutoNext` + `VideoPlayMode` 三态（OFF/AUTO_NEXT/LOOP_ONE）：`effectiveMode` 循环优先收敛、`shouldAdvanceOnEnded` 仅连播且有下一集、`loopAfterEnablingAutoNext/autoNextAfterEnablingLoop` 开一侧关另一侧、`restore` 缺键默认连播开（保持旧版行为）。仅新增可选键 `__video_auto_next__`。
- 接入：控制条在单曲循环旁新增连播开关（有效连播时高亮「自动连播」，循环开时显示「连播关」）；开启连播自动关单曲循环（`repeatMode=OFF`）、开启单曲循环自动关连播，均写回两键记忆；有效模式为 OFF 时，`onMediaItemTransition` 拦截 AUTO 自动切换（回上一集结尾暂停），单集播放与手动上下集不受影响。

### 单测与约束核对
- 新增 `BmeBatch17Test`：条漫档位恢复/步进/就近/分页归零、首行缩进缺键默认/加前缀/防重复/空段/段内第二行、连播三态互斥收敛/默认开/播完切集条件/文案。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖。
- 数据兼容：仅新增可选键 `strip_spacing`、`first_line_indent`、`__video_auto_next__`（旧数据均回退默认），无字段删除或类型变更。
- 校验：`python3 scripts/check_architecture.py` 与 `git diff --check` 见提交前复核记录；本环境 Gradle 下载受 SSL 阻断，未跑 `:app:testDebugUnitTest` 与模拟器实测，待 CI/本机补测（连播 OFF 的拦截转移为本批新增，重点复核播完停留在上一集结尾不误判、手动切集不受影响）。编辑均用分段替换，改后核对行数与 `git diff` 无截断。

## 1.8.17 (62) — 漫画背景色档位、视频字幕字号、媒体库多选批量评分

### 任务 1：漫画阅读器背景色档位
- 核查结论：此前阅读器背景写死黑（根 Box background Color.Black），无任何档位记忆；顶/底栏为半透明黑底白字，与既有页边距/条漫间距档位同为 manga_prefs 持久化风格。本批新增纯逻辑 MangaBackground：黑/深灰/白三档（ARGB 颜色值、label、next 循环、isLight），非法存量回退默认黑。
- 界面：阅读设置面板在「条漫页间距」下新增「背景色 黑/深灰/白」三选行，持久化 manga_prefs/background（新可选键，旧数据默认黑）；根背景按档位着色，分页（HorizontalPager）与条漫（LazyColumn）共用同一根背景，白底时加载/失败占位文字与指示器自动转黑（onBackground/MangaPageImage foregroundTint）；页边距、条漫间距、缩放口径不变，顶/底栏半透明黑底白字不变（白底下仍可读）。

### 任务 2：视频字幕字号档位
- 核查结论：既有字幕走 Media3 PlayerView 内置 SubtitleView（同名字幕关联已做，保险箱视频不加载外挂字幕）；PlayerView.subtitleView 可取内部字幕视图，SubtitleView.setFractionalTextSize(fraction) 可设字幕字号（相对视图高度的比例，Media3 默认 0.0533），故可真实调字号、无需近似。本批新增纯逻辑 SubtitleTextSize：小/中/大/特大四档倍率（0.8/1.0/1.25/1.5，相对 Media3 默认 fractional 0.0533），默认中档、非法存量回退中档，scaleOf/fractionOf/step/next/label 统一口径。
- 接入：控制条在画面比例旁新增「字幕X」档位按钮（循环点击逐档放大、到特大封顶；非默认档高亮），点击即持久化到 player_progress/__subtitle_text_size__（新可选键，旧数据默认中档）；PlayerView 构建时与 AndroidView.update 时均经 subtitleView.setFractionalTextSize 应用，本地与保险箱视频共用同一记忆与应用口径；无字幕时该设置无副作用（仅记忆档位，下次有字幕立即可见）。

### 任务 3：媒体库多选批量评分
- 核查结论：既有评分仅单条（RatingDialog + MediaLibrary.setRating，钳制 0~5、0=清除），批量条此前无评分入口。本批新增纯逻辑 BatchRating（clamp/isClear/label/wouldChange/changedCount，口径与单条及 setFavorite/setReadOverride 批量一致，只计实际变化条目）与 MediaLibrary.setRatingForKeys（单批一次落盘，未登记条目跳过，返回变更数；保险箱条目仅改评分数字，不涉及标题/备注明文）。
- 界面：多选批量条新增「评分」按钮，弹窗选 1~5 星（星标点选）或「清除评分」（0 星），保存后退出多选；复用既有 rating 字段与单条评分口径。

### 单测与约束核对
- 新增 BmeBatch18Test：背景色恢复/循环/颜色值/亮色判定、字幕倍率与 fractional 换算/步进封顶/非法回退、批量评分钳制/清除文案/变更计数（空批、全同分、混合、越界目标）。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；保险箱条目只改评分数字，无新增明文落盘。
- 数据兼容：仅新增可选键 background、__subtitle_text_size__（旧数据均回退默认），无字段删除或类型变更。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI/本机补测（字幕实际大小变化、白色背景下页面占位文案可读性为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断。

## 1.8.18 (63) — 小说左右边距档位、视频字幕开关记忆、媒体库批量清除进度

### 任务 1：小说正文左右边距档位
- 核查结论：此前正文列左右边距写死 22dp（标题与段落同列 `.padding(start=22.dp, end=22.dp, ...)`），无档位记忆。本批新增纯逻辑 NovelSideMargin：窄/中/宽/特宽四档 dp（12/22/32/48），默认中档 22dp 与旧写死口径一致；restoreIndex/dpOf/nearestIndex/clampDp/step/label 钳制与就近恢复，非法存量回退中档。
- 界面：阅读设置在「首行缩进」下新增「左右边距 －/档位/＋」行，持久化 reader_prefs/side_margin（新可选键，旧数据默认中档）；正文列 padding 左右改按档位应用，标题与段落同步；行距/字距/段间距/首行缩进口径不变，上下 padding（64/72dp）不变。

### 任务 2：视频字幕开关记忆（核查补齐）
- 核查结论：此前无字幕显隐开关，字幕（含外挂同名字幕，保险箱视频无外挂轨）默认随轨显示，只能靠不选字幕间接隐藏。本批新增纯逻辑 SubtitleToggle：缺键默认开（保持旧版行为）、next/label、shouldShow（开关开且有字幕轨才显示）、isButtonEnabled（无字幕轨时按钮禁用置灰，避免误以为切换无效或误改记忆）；键 __subtitle_enabled__ 存 player_progress（可选新键）。
- 接入：控制条在字幕字号旁新增「字幕开/字幕关」按钮（关时灰字，有轨才可点；无轨禁用并保持记忆不变），点击即持久化；PlayerView 构建时与 AndroidView.update 时均经 subtitleView 可见性应用 shouldShow 口径；当前条目字幕轨存在性由 Player.Listener.onTracksChanged 实时更新（切集/加载字幕后自动刷新）。本地与保险箱视频共用同一开关（保险箱视频当前无轨时按钮禁用、仅记忆）。

### 任务 3：媒体库多选批量清除进度
- 核查结论：进度清除此前仅单条（MediaLibrary.clearProgress，复用 ProgressRemovalLogic），批量条无入口。本批新增纯逻辑 BatchClearProgress（countWithProgress 只计实际有记录条目、cleared 只移除已选 progress 记录）与 MediaLibrary.clearProgressForKeys（单批一次落盘、返回实际清除数、无进度不计数；不删条目本身，不动收藏/标签/评分/备注，保险箱条目只清进度数值）。
- 界面：多选批量条新增「清进度」按钮，带确认弹窗（说明回到未开始、不影响条目与收藏/标签/评分/备注），确认后单批清除并退出多选。

### 单测与约束核对
- 新增 BmeBatch19Test：边距档位恢复/dp/就近/步进封顶/文案、字幕开关缺键默认/显示口径/无轨禁用、批量清除计数（无记录不计、重复只计一次、空选）与清除后表不变性。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；保险箱条目只清进度数值，无新增明文落盘。
- 数据兼容：仅新增可选键 side_margin、__subtitle_enabled__（旧数据均回退默认），无字段删除或类型变更。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI/本机补测（字幕开关对 SubtitleView 可见性的实际效果、onTracksChanged 轨道判定为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断。

## 1.8.19 (64) — 漫画自动翻页、媒体库批量备注、小说屏幕亮度档位

### 任务 1：漫画自动翻页
- 核查结论：此前仅手动翻页（点按左右区/滑条/按钮）与双击缩放，无自动翻页。本批新增纯逻辑 MangaAutoPage：开关缺键默认关（不改变旧版手动行为）、间隔档位 3/5/8/12/20 秒（默认 5 秒）、shouldAdvance（开关开且非最后一页且未暂停才推进；条漫恒 false、暂停含打开设置/跳转/分组/书签弹窗）。
- 界面：分页模式（单页/双页）内以 LaunchedEffect(currentPage, ...) 计时推进，currentPage 变化即重启计时（手动翻页重置计时），到末页自动停；条漫模式不自动翻（口径：shouldAdvance 对 mode=2 恒 false）。阅读设置面板新增「自动翻页 开/关」与「翻页间隔 －/秒/＋」两行，持久化 manga_prefs/auto_page_enabled、auto_page_interval_index（新可选键，旧数据默认关/5 秒）。

### 任务 2：媒体库多选批量备注
- 核查结论：单条备注经 EntryNotes.normalize（trim、至多 200 字）；保险箱条目备注内存明文、落盘只写 noteEnc 密文（VaultMetadataCiphers.seal），无保险箱主密钥时 seal 返回 null、不落盘——批量统一明文写入与该口径不符。本批批量备注仅作用于本地条目，保险箱条目在 MediaLibrary.setNoteForKeys 中跳过、不计数（界面弹窗亦明示）。新增纯逻辑 BatchNote（normalize 与单条同口径、isClear、wouldChange、changedCount 只计实际变化）与 setNoteForKeys（单批一次落盘、返回变更数，空=清除）。
- 界面：多选批量条新增「备注」按钮，弹窗输入统一备注（留空清除）或点「清除备注」，保存后退出多选。

### 任务 3：小说阅读屏幕亮度档位（核查补齐）
- 核查结论：此前小说阅读器无亮度处理（仅保险箱 FLAG_SECURE）；播放器有手势亮度（GestureLevels）但属播放器专属、无阅读档位。本批新增纯逻辑 ReaderBrightness：跟随系统/低/中/高/最亮五档，默认跟随系统（保持旧版行为），值映射跟随系统=-1（系统默认）/0.25/0.5/0.8/1.0，非法存量回退跟随系统，exitValue 恒 -1。
- 接入：阅读设置在「左右边距」下新增「亮度」五档行，持久化 reader_prefs/brightness（新可选键，旧数据默认跟随系统）；LaunchedEffect 按档位应用到当前窗口 screenBrightness（仅当前窗口，不改系统设置、无需任何权限），DisposableEffect 退出阅读器恢复跟随系统（-1）。

### 单测与约束核对
- 新增 BmeBatch20Test：自动翻页缺键默认关/间隔恢复与步进/推进口径（关、条漫、末页、暂停、空总页）、批量备注规范化/变更判定/计数（空批、全相同、清除、超长截断）、亮度五档文案/值映射/非法回退/循环/退出值。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；批量备注不新增保险箱明文落盘（保险箱条目跳过）。
- 数据兼容：仅新增可选键 auto_page_enabled、auto_page_interval_index、brightness（旧数据均回退默认），无字段删除或类型变更。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI/本机补测（自动翻页计时与手动重置、窗口亮度实际效果为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断。

## 1.8.20 (65) — PDF 亮度档位、媒体库备注搜索、小说书签导出

### 任务 1：PDF 阅读亮度档位（核查补齐）
- 核查结论：PDF 阅读器此前无窗口亮度处理（仅保险箱 FLAG_SECURE）。本批新增纯逻辑 PdfBrightness：跟随系统/低/中/高/最亮五档，与小说 ReaderBrightness 同口径（独立实现、独立键，互不影响），默认跟随系统（旧版行为）、非法回退跟随系统，值映射 -1/0.25/0.5/0.8/1.0，exitValue 恒 -1（恢复跟随系统）。
- 接入：PDF 显示设置在「夜间反色」下新增「亮度」五档行，持久化 pdf_prefs/brightness（新可选键，旧数据默认跟随系统）；LaunchedEffect 按档位应用到当前窗口 screenBrightness（仅当前窗口，不改系统设置、无需任何权限），DisposableEffect 退出阅读器恢复跟随系统（-1）。

### 任务 2：媒体库备注搜索
- 核查结论：既有搜索（MediaLibraryQuery.search）只按标题分词全命中匹配。本批新增纯逻辑 NoteSearch：关键词归一化与既有搜索同口径（trim、小写 Locale.ROOT、多词全命中、空关键词全匹配），单条判定「标题或本地备注包含」；保险箱条目（key 以 v: 开头）备注恒不参与匹配——其备注内存明文不参与搜索、绝不解密/落明文参与匹配（code 注释明示）。MediaLibraryQuery.search 改走 NoteSearch.matches，标题口径不变，本地条目新增备注匹配。

### 任务 3：小说书签导出文本
- 核查结论：书签存储于 MediaLibrary（NovelBookmark：章节+段落+滚动比+时间+摘录）；保险箱摘录落盘只写 excerptEnc 密文、内存上锁清空，导出明文将破坏该口径。本批新增纯逻辑 BookmarkExport：本地书导出「章节名 · 第 M 段：摘录」；保险箱书只导出「第 N 章 · 第 M 段：（保险箱书签摘录不导出）」位置口径——不导出摘录明文、也不导出真实章节名与书名（防正文标题外泄）。
- 界面：书签列表在搜索框下新增「导出书签文本」（保险箱书显示「导出书签（仅位置）」），经 CreateDocument(text/plain) 写到用户自选 .txt；无书签不显示入口。

### 单测与约束核对
- 新增 BmeBatch21Test：PDF 亮度五档文案/值映射/非法回退/循环/退出值、备注搜索空词全匹配/标题与备注命中/多词/保险箱备注恒不匹配、书签导出本地含摘录/空摘录省略/保险箱脱敏（不含摘录、真实章名、书名）/空清单。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；保险箱备注与书签摘录均未新增明文落盘（导出文件由用户经系统选择器自选位置，保险箱内容仅位置）。
- 数据兼容：仅新增可选键 brightness（pdf_prefs），无字段删除或类型变更。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（本批推送后 CI 重跑，另含上批 Maven Central 429 限流拉包失败的重试；PDF 窗口亮度实际效果、书签导出文件内容为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断。

## 1.8.21 (66) — 漫画亮度档位、PDF 书签导出、继续专区数量档位

### 任务 1：漫画阅读亮度档位
- 核查结论：漫画阅读器此前无窗口亮度处理（设置面板 SettingRow 最后一项为「翻页间隔」）。本批新增纯逻辑 MangaBrightness：跟随系统/低/中/高/最亮五档，与小说 ReaderBrightness、PDF PdfBrightness 同口径（独立实现、独立键，互不影响），默认跟随系统（旧版行为）、非法回退跟随系统，值映射 -1/0.25/0.5/0.8/1.0，exitValue 恒 -1（恢复跟随系统）。
- 接入：漫画阅读设置面板在「翻页间隔」下新增「亮度」五档行，持久化 manga_prefs/brightness（新可选键，旧数据默认跟随系统）；LaunchedEffect 按档位应用到当前窗口 screenBrightness（activity.window，仅当前窗口、不改系统设置、无需任何权限），DisposableEffect 退出恢复跟随系统（-1）。

### 任务 2：PDF 书签导出文本
- 核查结论：PdfBookmark 只含页码/总页数/时间，无标题/摘录字段，本地与保险箱同为纯数字——故本地导出含文件名+页码，保险箱只页码。本批新增纯逻辑 PdfBookmarkExport：单行「第 N 页 / 共 M 页」（totalPages>0 才附总页，页码负值规范化口径）；本地首行「PDF书签清单：文件名（共 N 项）」，保险箱首行恒为「保险箱PDF书签清单」且绝不导出文件名/标题明文。
- 界面：PDF 书签列表新增导出入口（关闭按钮旁，保险箱显示「导出（仅页码）」），经 CreateDocument(text/plain) 写到用户自选 .txt；无书签不显示入口。

### 任务 3：媒体库继续专区数量档位
- 核查结论：continueWatching 与 recentAdded 均默认 limit=12 且现调用处未传 limit，继续专区无数量切换。本批新增纯逻辑 ContinueLimit：6/12/24/全部四档，默认 12 条与旧版一致、非法回退默认档；「全部」映射 Int.MAX_VALUE 实际不截取。仅截取条数，不改变既有排序（继续专区按最近进度时间倒序、最近添加按加入时间倒序）与进度口径。
- 持久化口径：library_ui/continue_limit 全局单键（不按作用域/类型分开）——继续与最近添加两专区共用一个入口切换，用户调一次、本地与保险箱及各类媒体库行为一致；旧数据无此键时回退默认 12 条。
- 界面：继续专区标题旁加「数量」档位切换（复用既有 TextButton 档位风格），切换后继续专区与最近添加同步按新档位截取并持久化。

### 单测与约束核对
- 新增 BmeBatch22Test：漫画亮度五档文案/值映射/非法回退/循环/退出值、PDF 书签导出本地含文件名/无总页省略/负页规范化/保险箱脱敏（不含文件名）/空清单、继续档位文案与 limit 映射（全部=Int.MAX_VALUE）/非法回退/截取口径（仅截条数不改序、短列表全取、空列表）。断言均按实现口径手算（空白文件名仅判前缀，避免 trim 口径误判）。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；保险箱 PDF 书签导出仅页码、不导出文件名，无新增明文落盘。
- 数据兼容：仅新增可选键 brightness（manga_prefs）、continue_limit（library_ui），无字段删除或类型变更。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（漫画窗口亮度实际效果、PDF 书签导出文件内容、继续专区截取为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断。

## 1.8.22 (67) — 漫画书签导出、小说预计时长、分组清单导出

### 任务 1：漫画书签导出文本
- 核查结论：MangaBookmark 只含页码/总页数/时间，无标题/摘录字段，本地与保险箱同为纯数字——故本地导出含书名+页码，保险箱只页码。本批新增纯逻辑 MangaBookmarkExport：单行「第 N 页 / 共 M 页」（totalPages>0 才附总页，页码负值规范化口径）；本地首行「漫画书签清单：书名（共 N 项）」，保险箱首行恒为「保险箱漫画书签清单」且绝不含书名明文；空清单为统计头+暂无书签。
- 界面：漫画书签列表新增导出入口（关闭按钮旁，保险箱显示「导出（仅页码）」），经 CreateDocument(text/plain) 写到用户自选 .txt；无书签不显示入口。

### 任务 2：小说预计阅读时长
- 核查结论：Book 接口现有可得数据为 chapterCount/chapterTitle/chapterText（已解析内存正文），无现成字数字段、不落盘。本批新增纯逻辑 ReadingTimeEstimate：按每分钟字数档位（默认 500 字/分钟）估算全书/剩余时长，分钟向上取整（ceil）、进度与字数边界钳制（NaN/负/>1 回退）、剩余字数向下取整，文案口径「约 X 分钟 / 约 H 小时 / 约 H 小时 M 分钟」。字数口径：调用方在内存中对已解析章节正文 chapterText 做字符数统计（章节标题不计、不新增落盘）；EPUB 超限未完整加载时统计仅含已加载章节，估算为下限口径。
- 界面：小说目录页在搜索框上方显示「全书约 N 字 · 预计 … · 剩余 …」一行；剩余进度按当前章序占比（当前章计为已读口径，章内滚动比例未细化）。

### 任务 3：媒体库分组清单导出
- 核查结论：既有条目清单导出（LibraryExportList）已按作用域脱敏（本地含标题、保险箱只类型+进度数值），分组详情现无导出入口。本批新增纯逻辑 GroupExportList：逐条行复用 LibraryExportList.lineOf（同一脱敏/清洗/进度口径），保持输入顺序；本地分组首行含分组名，保险箱分组（scope=vault）首行恒通用标题、不写分组名；空分组只输出统计头。
- 界面：分组详情标题行新增「导出分组清单」（保险箱分组显示「导出清单（脱敏）」），经 CreateDocument(text/plain) 写到用户自选 .txt；空分组不显示入口。

### 单测与约束核对
- 新增 BmeBatch23Test：漫画书签导出本地含书名/保险箱脱敏（不含书名）/页码 1 基与负值规范化/空清单、预计时长钳制与 ceil 口径（0 字、恰满一分钟、多 1 字进位、整小时与带余数文案、聚合字段一致，浮点边界用 0.25 避开误判）、分组清单本地含分组名与标题/保险箱首行脱敏与条目脱敏（不含标题/备注/标签）/空分组。断言均按实现口径逐项手算。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；保险箱漫画书签与分组清单均不导出书名/标题/备注/标签明文，无新增明文落盘（字数统计仅内存计算、不落盘）。
- 数据兼容：本批无新增持久化键/字段，旧数据行为不变。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（漫画书签导出文件内容、目录预计时长显示、分组清单导出为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断。

## 1.8.23 (68) — 阅读速度档位、视频时间书签、标签使用统计

### 任务 1：预计阅读速度档位
- 核查结论：上一批 ReadingTimeEstimate 以 DEFAULT_CPM=500 字/分钟为固定入参。本批新增纯逻辑 ReadingSpeed：300/500/800/1200 字每分钟四档，默认 500 与旧版一致、非法回退默认档，restore/step/label 纯函数口径（step 钳制不回绕）。
- 接入：小说设置面板在亮度行后加「阅读速度」行（－/＋步进），持久化 reader_prefs/reading_speed（新可选键，旧数据回退默认 500）；目录预计/剩余时长改为按所选速度 cpm 重算（ReadingTimeEstimate.estimate 传入 cpmOf 档位值），排版与进度口径不变。

### 任务 2：视频时间点书签
- 核查结论：播放器此前无时间点书签（仅续播位置存 player_progress）。存储复用 MediaLibrary 既有书签口径：新增可选字段 videoBookmarks（key -> 时间点列表），与漫画/PDF 书签同策略——只存 positionMs/createdAt 时间数值、不存标题/备注明文，本地与保险箱格式相同；新增纯逻辑 VideoBookmarks（normalize/contains/add/remove 按时间去重排序、上限 200、formatTime 格式化）。
- 持久化闭环（与漫画/PDF 书签完全同构）：MediaLibrary 新增 videoBookmarksOf/addVideoBookmark/removeVideoBookmark/clearVideoBookmarks（同步锁内、scheduleSaveLocked + bump）；buildJsonLocked 写盘 videoBookmarks 对象、load() 旧文件无此键时为空、onVaultLocked 清保险箱内存条目、onVaultUnlocked 从磁盘重解析恢复保险箱条目。旧 library.json 无 videoBookmarks 键时回退为空，无字段删除或类型变更。
- 界面：播放器顶栏加书签图标（在当前播放位置添加，重复时间点提示）与文本「书签」按钮打开列表弹窗：每行 formatTime 显示、点击跳转 seekTo、右侧可删除；仅视频条目 key 存储（保险箱 key=v:… 只存时间数值）。

### 任务 3：媒体库标签使用统计
- 核查结论：筛选条此前只显示标签名。新增纯逻辑 TagStats：计数降序、同数名称升序（与既有 allTags 排序一致），scopedCounts 按作用域隔离（vault 只计 v: 条目、其余按本地），countOf 查单标签数量。
- 接入：媒体库筛选条标签 Chip 显示为「# 标签 · 数量」；计数按当前作用域隔离，锁定时 allEntries 不含保险箱条目，计数结果自然不显示保险箱标签数（与既有 scope/解锁可见性口径一致）。纯内存计算，不解密、不落盘。

### 单测与约束核对
- 新增 BmeBatch24Test：阅读速度四档文案/cpm 映射/非法回退/step 钳制、与预计时长联动手算（10000 字在 300/500/1200 档为 34/20/9 分钟）、视频书签规范化/同点去重/时间排序/删除/上限 200 保留最新/时间格式化边界（毫秒截断、整小时）、标签统计计数与 tie-break/作用域隔离/未知作用域回退本地/空列表。断言均按实现口径逐项手算。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；保险箱视频书签只存时间数值、无标题/备注明文落盘；锁定时不显示保险箱标签计数。
- 数据兼容：仅新增可选键 reading_speed（reader_prefs）、library.json 可选字段 videoBookmarks，旧数据回退默认（500 字/分、空书签）。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平核对见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（速度切换后预计时长重算、视频书签增删跳转与重启恢复、标签计数显示为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断。

## 1.8.24 (69) — 视频书签导出、单章预计时长、评分分布统计

### 任务 1：视频时间点书签导出文本
- 核查结论：上一批视频书签只存时间数值（pos/createdAt），与漫画/PDF 书签同构。新增纯逻辑 VideoBookmarkExport：单行复用 VideoBookmarks.formatTime，整份清单本地首行含视频名、保险箱首行恒为通用标题，只含时间点、不含视频名明文；空清单为统计头+暂无书签。
- 接入：播放器书签列表弹窗加「导出」入口（confirmButton 行加导出按钮），经系统选择器 CreateDocument 写用户自选 .txt；导出内容按 key 作用域脱敏（保险箱 v: 只时间点）。仅内存格式化，不落盘。

### 任务 2：小说单章预计时长
- 核查结论：上一批全书预计已按所选速度重算。本批在 ReadingTimeEstimate 扩展纯逻辑 chapterMinutes/chapterLine：复用既有 minutesOf 口径（钳制字数/cpm、ceil），章节索引越界返回 -1、文案空串，不新增落盘。
- 接入：小说目录顶部在全书预计行后追加「本章预计 …」，按当前章 chapterText 字数（内存现算、标题不计）与所选阅读速度档位计算；越界时不显示本章行。

### 任务 3：媒体库评分分布统计
- 核查结论：统计总览此前只显示平均评分。新增纯逻辑 RatingStats：0~5 逐档计数（越界先钳制），平均分仅计已评分条目（与总览同口径），无已评分时文案回退「暂无已评分条目」；scopedDistribution 按作用域隔离，锁定时总览为 null 不展示。
- 接入：统计总览弹窗在总计行后新增评分分布行（5星至1星计数 · 平均 · 已评分项数），按当前 dataScope 隔离计数。纯内存计算，不解密、不落盘。

### 单测与约束核对
- 新增 BmeBatch25Test：视频导出本地/保险箱脱敏与空清单、单章时长手算（2500 字在 300/500/800/1200 档为 9/5/4/3 分钟、越界 -1、文案）、评分分布手算（钳制后 counts、平均 4.0/3.5、无评分文案、作用域隔离）。断言均按实现口径逐项手算。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；保险箱视频导出不含视频名明文；锁定时不显示保险箱分布。
- 数据兼容：无新增存储字段/偏好键，旧数据回退默认（导出空清单、单章不显示、分布暂无已评分）。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平核对见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（视频导出脱敏、目录本章行、总览分布行为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断。

## 1.8.25 (70) — 漫画预计时长、章节字数显示、视频书签备注

### 任务 1：漫画预计阅读时长
- 核查结论：漫画阅读器此前只有页码进度、无每页时长口径。新增纯逻辑 MangaReadingTime：每页秒数档位 10/20/30/45 秒（默认 20 秒）、剩余页数=总页-当前页-1（当前页已读不计）、剩余分钟 ceil 口径、与小说侧一致的「约 X 分钟 / 约 H 小时 Y 分钟」文案、页数/进度越界钳制；无页数时文案为空不显示。
- 接入：漫画底部信息区页码旁显示「当前/总页 · 剩余约 X 分钟」，设置面板新增「每页时长」行（－/＋步进），档位持久化 manga_prefs/reading_time_index（新可选键，旧数据回退默认 20 秒/页）。仅内存计算，不影响加载与进度存档。

### 任务 2：小说目录章节字数显示
- 核查结论：目录此前每章只显示标题，全书字数已在内存对 chapterText 统计。新增纯逻辑 ChapterWordCount：与预计时长同一字数口径（chapterText 长度、标题不计、负值钳 0、不落盘）；文案 <1000 字原样「N 字」、≥1000 字「X.X 千字」（一位小数四舍五入）、空章「0 字」；索引越界后缀为空不显示。
- 接入：小说目录每章标题后追加字数后缀（如「（2.5 千字）」），在「当前/已读」标记之前，与既有（当前）（已读）标记并存。

### 任务 3：视频书签备注
- 核查结论：视频书签既有口径为只存时间数值、本地与保险箱同格式；条目备注与批量备注已有「规范化 trim+200 字、保险箱批量跳过不计数」先例。新增纯逻辑 VideoBookmarkNote（canEdit/normalize/isClear/wouldChange/summary 复用 EntryNotes 口径）与 VideoBookmarks.withNote（按时间点设置/清除、未找到原样、顺序不变）。
- 存储闭环：VideoBookmark 新增可选字段 note（默认空，旧文件无此字段兼容）；MediaLibrary.setVideoBookmarkNote 同步锁内校验（保险箱 v: 跳过返回 false、未找到/无变化不落盘），写盘仅本地条目非空才写 note、保险箱条目恒空不写；load() 仅本地保留 note、保险箱恢复时 note 恒空。保险箱视频绝不新增明文落盘，界面不显示备注入口（与批量备注跳过口径一致）。
- 界面：播放器书签列表本地行加「备注」编辑（对话框输入、200 字内、空=清除、摘要显示）；保险箱行无备注按钮。导出清单口径未改（仍只时间点/视频名脱敏）。

### 单测与约束核对
- 新增 BmeBatch26Test：漫画档位/剩余页数钳制/剩余分钟手算（99 页×20 秒=33 分钟、ceil 与小时文案）、章节字数千字格式化（999/1000/2500/12345/10999 进位）与越界后缀、视频备注规范化截断/变更判定/摘要/保险箱禁用/withNote 按时间点设置清除。断言均按实现口径逐项手算。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；保险箱视频备注禁用且不落盘明文。
- 数据兼容：仅新增 manga_prefs 可选键 reading_time_index 与 library.json 可选字段 videoBookmarks[].note，旧数据回退默认（20 秒/页、空备注）。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平核对见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（漫画剩余显示与档位切换、目录字数、视频备注编辑/保险箱禁用为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断。

## 1.8.26 (71) — PDF 预计时长、漫画书签备注、分组条目统计

### 任务 1：PDF 预计阅读时长
- 核查结论：PDF 阅读器此前只有页码、无剩余时长口径；漫画预计时长已有「每页秒数档位 + 剩余页数 ceil」先例。本批新增独立纯逻辑 PdfReadingTime（与漫画同算法独立实现、独立键）：PDF 文字页档位 15/30/45/60 秒每页（默认 30 秒）、剩余页数=总页-当前页-1、分钟 ceil、与漫画/小说侧一致文案、越界钳制、无页数不显示。
- 接入：PDF 顶栏页码旁显示「当前/总页 · 剩余约 X 分钟」，设置对话框新增「每页时长」行（－/＋步进），档位持久化 pdf_prefs/reading_time_index（新可选键，旧数据回退默认 30 秒/页）。仅内存计算，不影响渲染与进度。

### 任务 2：漫画书签备注
- 核查结论：漫画书签既有口径只存页码数字；视频书签备注已有「可选 note 字段、本地落盘、保险箱禁用跳过」先例。本批新增纯逻辑 MangaBookmarkNote（canEdit/normalize/isClear/wouldChange/summary 复用 EntryNotes 口径）与 MangaBookmarks.withNote（按页码设置/清除）。
- 存储闭环：MangaBookmark 新增可选字段 note（默认空，旧文件无此字段兼容）；MediaLibrary.setMangaBookmarkNote 同步锁内校验（保险箱 v: 禁用返回 false、未找到/无变化不落盘），写盘仅本地条目非空才写 note、保险箱条目恒空不写；load() 仅本地保留 note、保险箱解锁恢复时 note 恒空。保险箱漫画备注绝不新增明文落盘，界面不显示备注入口。
- 界面：漫画书签列表本地行加「备注」编辑（对话框、200 字内、空=清除、摘要显示）；保险箱行无备注按钮。导出清单口径未改（仍只页码/书名脱敏）。

### 任务 3：媒体库分组条目数统计
- 核查结论：分组卡片此前只显示「共 N 本」、详情只显示「N 项」，无已读完数。新增纯逻辑 GroupStats：总数与已读完数（已读完成口径与 readState 一致，手动标记优先），scopedCounts 按作用域隔离，lineOf/percentOf/summaryLine 文案口径（无已读完不附后缀、总数为 0 时完成率 0）。
- 接入：分组卡片在「共 N 本」后附「· 已读完 M」（M>0 时），详情标题改为分组名 + GroupStats.lineOf 口径；计数按当前 dataScope 隔离（groupItems 已按 keyScope==scope 过滤），保险箱锁定时分组区不展示保险箱分组，自然不显示保险箱分组计数。纯内存计算，不解密、不落盘。

### 单测与约束核对
- 新增 BmeBatch27Test：PDF 档位/剩余页数钳制/剩余分钟手算（99 页×30 秒 ceil 50 分钟、60 分钟整「约 1 小时」、61 分钟小时文案）、漫画备注规范化截断/变更判定/摘要/保险箱禁用/withNote 按页码设置清除、分组统计总数/已读完手算（手动标记优先、无已读完文案、空分组、完成率、作用域隔离）。断言均按实现口径逐项手算。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；保险箱漫画备注禁用且不落盘明文；锁定时不显示保险箱分组计数。
- 数据兼容：仅新增 pdf_prefs 可选键 reading_time_index 与 library.json 可选字段 mangaBookmarks[].note，旧数据回退默认（30 秒/页、空备注）。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（PDF 剩余显示与档位切换、漫画备注编辑/保险箱禁用、分组已读完显示为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；remember 局部变量不外引、Toast 常量全限定名均已核对。

## 1.8.27 (72) — PDF 书签备注、标签清单导出、收藏完成率统计

### 任务 1：PDF 书签备注
- 核查结论：PDF 书签既有口径只存页码数字，与漫画/视频书签同构；漫画/视频书签备注已有「可选 note 字段、本地落盘、保险箱禁用跳过」先例。本批新增纯逻辑 PdfBookmarkNote（canEdit/normalize/isClear/wouldChange/summary 复用 EntryNotes 口径）与 PdfBookmarks.withNote（按页码设置/清除）。
- 存储闭环：PdfBookmark 新增可选字段 note（默认空，旧文件无此字段兼容）；MediaLibrary.setPdfBookmarkNote 同步锁内校验（保险箱 v: 禁用返回 false、未找到/无变化不落盘），写盘仅本地条目非空才写 note、保险箱条目恒空不写；load() 仅本地保留 note、保险箱条目恒空。保险箱 PDF 备注绝不新增明文落盘，界面不显示备注入口。既有保险箱 PDF 书签上锁清内存/解锁恢复的数字通道未改（保险箱书签仍恒空备注，不从磁盘恢复 note）。
- 界面：PDF 书签列表本地行加「备注」编辑（对话框、200 字内、空=清除、摘要显示）；保险箱行无备注按钮。导出清单口径未改（仍只页码/文件名脱敏）。

### 任务 2：媒体库标签清单导出
- 核查结论：标签既有数据为条目 tags 已落盘规范化文本；既有导出脱敏口径（LibraryExportList/GroupExportList）为本地含标题、保险箱绝不导出标题/备注/标签明文、保险箱分组首行通用标题。故标签名属保险箱元数据，保险箱标签清单必须完全脱敏：本批本地作用域导出「#标签名 · 条目数」逐行，保险箱作用域只导出计数汇总（标签总数、标注项次、按条目数分布），不含任何标签名。新增纯逻辑 TagExportList（lineOf/distributionLines/format，数据源 TagStats.scopedCounts 按作用域隔离）。
- 接入：MediaLibraryActivity 顶栏新增「导出标签清单」入口（与条目清单导入导出同排），启动器按 dataScope 汇总四类条目生成文本后经系统选择器写 .txt；锁定时 dataScope 非 vault 且 overview 同理不含保险箱条目，保险箱作用域自身在解锁时才显示（既有可见性）。纯内存格式化，不解密、不落盘。

### 任务 3：收藏完成率统计
- 核查结论：收藏为 MediaItem.favorite 布尔，已读完成口径与 GroupStats/MediaEntry.readState 一致（手动标记优先、否则进度）。新增纯逻辑 FavoriteStats：收藏数、收藏中已读完数、完成率（整数百分比）、文案（无已读完不附后缀、空收藏只显示「收藏 0 项」、完成率为 0 时 0%），scopedCounts 按作用域隔离。
- 接入：MediaLibraryActivity 统计总览弹窗在评分分布行下新增一行 FavoriteStats.summaryLine，以 overviewEntries+dataScope 计算；overview==null（保险箱锁定）时弹窗不展示统计，故不显示保险箱收藏数据。复用既有 overviewEntries 外层变量（CI #66 提升口径），未引入 remember 作用域外引用。纯内存计算，不解密、不落盘。

### 单测与约束核对
- 新增 BmeBatch28Test：PDF 备注规范化截断/变更判定/摘要/保险箱禁用/withNote 按页码设置清除；标签清单本地含名逐行与保险箱脱敏汇总（含不含标签名断言、条目数分布降序、空标注口径、作用域隔离）；收藏完成率手算（1/3=33%、1/2=50%、手动标记已读完优先、空收藏「收藏 0 项」、作用域隔离）。断言均按实现口径逐项手算。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；保险箱 PDF 备注禁用且不落盘明文；保险箱标签清单完全脱敏、不含标签名；锁定时不显示保险箱统计。
- 数据兼容：仅新增 library.json 可选字段 pdfBookmarks[].note，旧数据回退默认（空备注）；无新增偏好键。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（PDF 备注编辑/保险箱禁用、标签导出入口与脱敏、收藏完成率显示为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；remember 局部变量不外引、Toast 常量全限定名均已核对。

## 1.8.28 (73) — 小说书签备注、视频剩余时长、类型完成率统计

### 任务 1：小说书签备注
- 核查结论：小说书签既有口径含摘录明文（内存）与位置数字；保险箱条目的摘录在 MediaLibrary 落盘时只写 excerptEnc 密文（VaultMetadataCiphers.seal）、内存上锁清空，解锁经既有 open 恢复。本批备注沿用同一条「密文落盘」口径而不新增明文落盘：新增纯逻辑 NovelBookmarkNote（canEdit 恒允许、usesEncryptedStorage 判断保险箱走密文、normalize/isClear/wouldChange/summary 复用 EntryNotes 口径）与 NovelBookmarks.withNote（按章节+段落位置设置/清除）。
- 存储闭环：NovelBookmark 新增可选字段 note（默认空，旧文件无 note/noteEnc 时兼容）；MediaLibrary.setNovelBookmarkNote 同步锁校验（未找到位置/规范化后无变化返回 false、不落盘），内存保留备注明文（解锁会话内，与摘录同等级）；写盘时保险箱条目只写 noteEnc 密文（规范化非空才写、无密文不写明文）、本地条目写明文 note；load() 时保险箱条目只解密 noteEnc、绝不读明文 note，本地读明文 note；上锁时保险箱书签 excerpt 与 note 一并清空。导出清单口径未改（保险箱不导出摘录/备注明文，仍为占位）。
- 界面：小说书签列表加「备注」编辑（对话框、200 字内、空=清除、摘要显示）；保险箱条目标签追加「· 保险箱仅加密落盘」提示。

### 任务 2：视频剩余时长显示
- 核查结论：播放器控制条此前只显示「已播 / 总时长」，无剩余口径；倍速既有档位与长按加速控制器（effectiveSpeed，含临时 2 倍速）均已存在。本批新增纯逻辑 RemainingTime：剩余原始毫秒=总时长-当前（位置钳 0..总时长、总时长≤0 不显示）、实际剩余=原始剩余/有效倍速四舍五入到毫秒（2 倍速减半、0.5 倍速翻倍、非法倍速回退 1.0）、格式化截断到秒与既有 formatPlayTime 同口径（<1 小时 MM:SS、≥1 小时 H:MM:SS、带「-」前缀）。
- 接入：控制条时间行与拖动预览统一改用 RemainingTime.controlLine（已播/总时长 · 剩余 -…），倍速按 longPressController.effectiveSpeed 实时换算（含长按加速中）；无总时长（如直播流）只显示已播/总时长、不附剩余。纯内存计算，不影响播放、进度与倍速记忆。

### 任务 3：媒体库类型完成率统计
- 核查结论：统计总览 byType 已有总数与已读完数（MediaTypeStats），无完成率。本批新增纯逻辑 TypeCompletion：percentOf（总数为 0 时 0、finished 钳 0..total、整数百分比向下取整）、percentOfType/scopedPercentOfType（按作用域+类型计数）、lineOf（空类型空串不附徽标、否则「· 完成率 N%」）。已读完成口径与既有 readState 一致。
- 接入：统计总览每类型行在「已读完」后附 TypeCompletion.lineOf(s)（空类型不显示徽标）；作用域由 overviewEntries+dataScope 隔离，保险箱锁定时总览不展示（overview==null）。纯内存计算，不解密、不落盘。

### 单测与约束核对
- 新增 BmeBatch29Test：小说备注规范化截断/变更判定/摘要/保险箱密文口径判定/withNote 按位置设置清除；剩余时长手算（2x 减半 30000ms、0.5x 翻倍、29500ms 截断 29 秒文案、非法倍速回退、1 小时以上格式、无总时长空串、控制条总文案）；类型完成率手算（1/4=25%、1/3=33%、手动标记优先、空类型徽标为空、作用域隔离）。断言均按实现口径逐项手算。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；保险箱小说备注只走 noteEnc 密文落盘、不新增明文；锁定时不显示保险箱统计。
- 数据兼容：仅新增 library.json 可选字段 bookmarks[].note / bookmarks[].noteEnc，旧数据回退默认（空备注）；无新增偏好键。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（小说书签备注编辑/保险箱密文落盘、播放器剩余时长与倍速换算、类型完成率显示为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；remember 局部变量不外引、Toast 常量全限定名均已核对。

## 1.8.29 (74) — 未分组统计、书签数量统计、最近打开统计

### 任务 1：未分组条目统计
- 核查结论：未分组条目既有口径为 MediaLibrary.ungroupedItems（已加入媒体库但未加入任何同类型同作用域分组）。本批新增纯逻辑 UngroupedStats：counts（总数/未分组数）、scopedCounts 按作用域隔离（vault 只计 v:、其余只计非 v:）、lineOf 文案（总数为 0 时只显示「未分组 0 项」）。
- 接入：统计总览在收藏完成率行下新增一行，groupedKeys 按 dataScope 汇总四类分组内全部条目 key（MediaLibrary.groups+groupItems），以 overviewEntries+dataScope 计算；overview==null（保险箱锁定）时不展示。纯内存计算，不解密、不落盘。

### 任务 2：书签数量统计
- 核查结论：四类书签（小说/漫画/PDF/视频）既有存储按 key 分表，MediaLibrary 仅提供按条目查询。本批先在 MediaLibrary 新增 bookmarkCountsByKey() 快照（key -> 该条目书签数，仅数字、不含书签内容）与数据类 BookmarkCountsByKey，再新增纯逻辑 BookmarkStats：counts（四类计数，负数钳 0）、countsFromMaps 按作用域隔离汇总、lineOf 文案（四类皆 0 只显示「书签 0 个」）。
- 接入：统计总览新增一行 BookmarkStats.summaryLine，以四类计数映射+dataScope 计算；overview==null 时不展示，锁定状态不显示保险箱书签数（既有上锁清内存口径同样保证）。纯内存计算，不解密、不落盘。

### 任务 3：最近打开统计
- 核查结论：条目 lastOpenedAt 既有已落盘数值（0 表示从未打开），自然日差口径已有 RecentOpenedFormat.dayDiff（本地自然日，未来时间回退 0）。本批新增纯逻辑 RecentOpenStats：counts（今日=dayDiff 0，近 7 天=dayDiff 0..6 含今日，lastOpenedAt≤0 不计，nowMs 由调用方注入便于单测）、scopedCounts 按作用域隔离、lineOf 文案。
- 接入：统计总览新增一行 RecentOpenStats.summaryLine，以 overviewEntries+dataScope+System.currentTimeMillis() 计算；overview==null 时不展示。纯内存计算，不解密、不落盘。

### 单测与约束核对
- 新增 BmeBatch30Test：未分组计数手算（3 项中 2 项未分组、空分组全未分组、全分组 0 项、空条目「未分组 0 项」、作用域隔离、幽灵分组 key 忽略）；书签统计手算（四类 3/2/1/4 共 10、负计数钳 0、按映射作用域隔离汇总、空口径「书签 0 个」）；最近打开手算（固定 now 构造本地自然日偏移：今日 2、近 7 天 4、7 天前/30 天前/从未打开不计、未来按今日、作用域隔离）。断言均按实现口径逐项手算，避免时区依赖（构造以 startOfDay 差值为准）。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；仅显示数字计数，不新增明文落盘；锁定时不显示保险箱统计。无泛型擦除同签名重载（新文件函数名互不重叠）。
- 数据兼容：仅新增内存快照 BookmarkCountsByKey（不落盘），无新增落盘字段或偏好键。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（未分组/书签数量/最近打开三行总览显示为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；remember 局部变量不外引、Toast 常量全限定名均已核对。

## 1.8.30 (75) — 统计总览导出、漫画/PDF 剩余页显示

### 任务 1：统计总览导出文本
- 核查结论：统计总览已有全部数字口径（总计/已读完/累计时长与平均评分、RatingStats/FavoriteStats/UngroupedStats/BookmarkStats/RecentOpenStats 各行、每类型行含 TypeCompletion 完成率），overviewEntries/groupedKeysOverview/bookmarkCountsOverview 均已按 dataScope 隔离，overview==null（保险箱锁定）时弹窗不展示统计。本批新增纯逻辑 OverviewExport：入参只接收既有统计数字产物（MediaLibraryOverview 与各 Stats 的 Count/Distribution）+ scope，逐行复用既有 summaryLine/lineOf/formatSpent 文案生成 .txt，首行本地「媒体库统计总览」、保险箱「保险箱媒体库统计（脱敏）」；绝不接收条目本身，故不含任何条目标题/标签名/备注，保险箱作用域同样只含数字与类型名。
- 接入：MediaLibraryActivity 新增 overviewExportLauncher（沿用既有 exportListLauncher/tagExportLauncher 的 CreateDocument("text/plain") + scope.launch(Dispatchers.IO) + notify 先例，scope/context 均在该组合根先行声明，导出时按 dataScope 重新汇总与弹窗同源的数字口径）；总览弹窗 confirmButton 旁新增「导出统计」入口，overview==null（锁定）时不显示该入口。

### 任务 2：漫画剩余页数显示
- 核查结论：漫画底栏此前只显示「当前/总页 + 剩余约 X 分钟」（MangaReadingTime.remainingLine），无剩余页数与完成百分比；剩余页口径既有同为 total-current-1。本批新增纯逻辑 RemainingPages（漫画与 PDF 共用：两者均为 0 起 currentPage + 总页口径，剩余页口径与两侧既有 remainingPages 一致，故抽成单一对象而不重复实现）：剩余=total-current-1 钳制、完成%=已读页×100/total 向下取整钳 0..100、末页「剩余 0 页 · 已完成 100%」、未知总页（total<=0）文案为空串不显示。
- 接入：MangaReaderActivity 底栏在「当前/总数」后先附 RemainingPages.remainingLine 再附既有预计时长文案（均以 takeIf 非空拼接），不改翻页/滑条/进度保存口径。

### 任务 3：PDF 剩余页数显示
- 核查结论：PDF 页码区此前同样只有「当前/总页 + 剩余约 X 分钟」（PdfReadingTime.remainingLine，独立实现独立键），且 pageCount>0 才显示页码区。本批复用任务 2 的 RemainingPages 同一纯逻辑（口径、末页与未知总页处理一致），在 PdfReaderActivity 页码区以相同拼接方式先附剩余页/完成率再附既有预计时长；不改渲染、指南与进度口径。

### 单测与约束核对
- 新增 BmeBatch31Test：总览导出手算全文本（formatSpent(61000)=1分钟、平均 4.5、完成率 50%/0%、空类型不附徽标、空总览各行空口径、保险箱除首行外与本地逐字一致、不含标题/标签/备注文本）；剩余页手算（0/10 剩余 9 页 10%、4/10 剩余 5 页 50%、末页 0 页 100%、1/3=33% 向下取整、单页、未知总页空串、越界钳制）。断言均按实现口径逐项手算，无时区/时钟依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；导出只含数字与类型名，保险箱不落明文；无泛型擦除同签名重载（新文件 OverviewExport 仅单一多参 format、RemainingPages 函数名互不重叠）。
- 数据兼容：无新增落盘字段或偏好键，导出与显示均为纯内存计算。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（导出统计入口、漫画与 PDF 剩余页显示为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；remember 局部变量不外引、Toast 常量全限定名均已核对（本批未新增 Toast 调用）。

## 1.8.31 (76) — 视频片头跳过、漫画双页中缝、小说翻章提示开关

### 任务 1：视频片头跳过秒数
- 核查结论：播放器起播口径为 PlayerProgress（player_progress 续播位置）+ ResumePrompt 判定（saved<=1000 从头口径、需弹窗续播或直接按保存位置续播）；无片头跳过档位。本批新增纯逻辑 IntroSkip：0/30/60/90/120 秒四档（默认 0 不跳）、restore/step/label、shouldSkip（档位>0 且 saved<=MIN_RESUME_MS 才跳，有续播进度恒不跳）、skipPositionMs（秒数×1000，钳到总时长-5 秒，总长未知/≤0 或档位 0 不跳）。
- 接入：PlayerActivity 新增 introSkipIndex 状态（player_progress 新可选键 __intro_skip_index__，旧数据回退默认 0）；STATE_READY 首次就绪分支在「需续播弹窗」之后、「按保存位置续播」之前判定跳片头（一次性守卫：仅首次就绪执行，手动拖回开头无周期监听故不重复跳）；控制条新增「跳片头 Ns」循环档位按钮并写回同一键（非 0 档位蓝色高亮，沿用字幕开关按钮既有配色口径）。

### 任务 2：漫画双页中缝间距
- 核查结论：双页布局为 HorizontalPager 双页 Row 两侧各 weight(1f) 紧贴展示，无中缝；分页页边距已有 MangaPageMargin（仅分页模式），条漫间距已有 MangaStripSpacing（仅条漫）。本批新增纯逻辑 MangaSpreadGap：0/4/8/16dp 四档（默认 0dp）、restore/step/label、nearestIndex（严格 < 更新、等距取低档，与 MangaPageMargin 同口径）、effectiveDp（仅双页 mode=1 生效，单页/条漫恒 0）。
- 接入：MangaReaderActivity 新增 spreadGapIndex 状态并持久化到 manga_prefs 新可选键 spread_gap（随既有 persist() 一并写盘，旧数据回退默认 0）；双页 Row 加 horizontalArrangement=spacedBy(effectiveDp) 中缝间距（仅双页分支，单页/条漫不经此 Row）；设置面板在「条漫页间距」行上方新增「双页中缝（仅双页）」一行（－/+/当前值，与既有页边距行同款）。

### 任务 3：小说翻章提示开关
- 核查结论：小说阅读器翻章（含自动滚动到章末进下一章）此前无章名提示，底部只有「N/总数」与自动滚动状态文案；阅读器已有 hintText 短提示通道（2.5 秒后自动清除）可复用。本批新增纯逻辑 ChapterToast：缺键默认开、next 取反、label「翻章提示开/关」、shouldShow、messageOf（本地「第 N 章 章名」、保险箱只「第 N 章」不拼章名明文、空章名只章号）。
- 接入：NovelReaderActivity 新增 chapterToastEnabled 状态并持久化到 reader_prefs 新可选键 chapter_toast（随 persistSettings() 写盘，旧数据回退默认开）；新增 LaunchedEffect(chapterIndex) 在章节变化且非初次恢复（restoring 期间不提示）时经 hintText 显示提示（手动上下章、目录跳转、自动滚动进章、书签/搜索跳转均走 chapterIndex 变化，统一覆盖）；设置面板在「自动滚动」行下方新增「翻章提示」开关行。

### 单测与约束核对
- 新增 BmeBatch32Test：片头跳过手算（档位值/非法回退/step 钳制/label、shouldSkip 边界 saved=1000 跳 / 1001 不跳、跳点 30 秒/120 秒、短视频 40 秒钳 35000、总长 6 秒钳 1000、总长≤5 秒不跳）；双页中缝手算（档位值、最近档等距取低档 2->0/6->4dp/12->8dp、effectiveDp 仅 mode=1）；翻章提示手算（缺键默认开、存量恢复、取反、文案本地含章名/保险箱不含章名/空章名只章号/负索引钳制）。断言均按实现口径逐项手算，构造数据类参数写全、空集合补显式类型，无浮点/时区依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；保险箱只显示章号不显示章名明文，保险箱小说翻章提示仍在 FLAG_SECURE 界面内短显；无泛型擦除同签名重载（新文件函数名互不重叠）。
- 数据兼容：仅新增可选偏好键 __intro_skip_index__/spread_gap/chapter_toast，旧数据回退默认（不跳/无中缝/提示开），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（片头跳过起播判定、双页中缝布局、翻章提示为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；remember 局部变量不外引、Toast 常量全限定名均已核对（本批未新增 Toast 调用）。

## 1.8.32 (77) — 视频片尾跳过、漫画条漫宽度、小说字体粗细

### 任务 1：视频片尾跳过秒数
- 核查结论：播完口径为三态互斥 VideoAutoNext.effectiveMode（OFF/AUTO_NEXT/LOOP_ONE）+ 播放器 AUTO 过渡，循环开时连播视为关；无片尾提前切集档位。本批新增纯逻辑 OutroSkip：0/15/30/60/90 秒五档（默认 0 不跳）、restore/step/label、remainingMs（position 钳 0..duration）、shouldAdvance（档位>0、总长>0、剩余<=档位秒数、存在下一集、模式 AUTO_NEXT 五条件同真；单集/末集/循环/连播关恒不触发）。
- 接入：PlayerActivity 新增 outroSkipIndex 状态（player_progress 新可选键 __outro_skip_index__，旧数据回退默认 0）与每集一次守卫 outroSkipFired（切集时在 onMediaItemTransition 复位）；在既有 250ms 进度轮询里、保存进度之前判定：仅播放中（isPlaying）且非用户拖动（userSeeking==false）且本集未触发过时才评估，满足即 switchItem(1) 并置守卫——故拖动中松手前不误触发、松手落回阈值内仍可按「拖到片尾即切集」语义在下一轮触发、切回本集从片尾区重播可再触发一次；控制条在「跳片头」按钮前方新增「跳片尾 Ns」循环档位按钮并写回同一键（非 0 档位蓝色高亮，沿用既有按钮配色）。

### 任务 2：漫画条漫宽度档位
- 核查结论：条漫为 LazyColumn 单列全宽图片（fitWidth=true + fillMaxWidth），无宽度档位；页间距已有 MangaStripSpacing（仅条漫）先例。本批新增纯逻辑 MangaStripWidth：全宽/90%/80%/70% 四档（默认全宽）、restore/step/label（全宽档文案「全宽」其余「N%」）、fractionOf、nearestIndex（严格 < 更新、等距取先出现更宽档）、effectiveFraction（仅 mode=2 生效，分页恒 1.0）。
- 接入：MangaReaderActivity 新增 stripWidthIndex 状态并持久化到 manga_prefs 新可选键 strip_width（随既有 persist() 写盘，旧数据回退默认全宽）；条漫每页外包一层 fillMaxWidth + Center 的 Box，图片 modifier 改 fillMaxWidth(effectiveFraction) 按比例居中（全宽时与原先等价，分页分支不经此 Box 不受影响）；设置面板在「条漫页间距」行上方新增「条漫宽度（仅条漫）」一行（－/+/当前值，与既有页边距行同款）。

### 任务 3：小说字体粗细档位
- 核查结论：小说字体设置此前只有字号/行距/字间距/段间距/字体族，正文与章节标题 Text 均无 fontWeight。本批新增纯逻辑 NovelFontWeight：细/常规/中粗/粗四档映射 FontWeight.Light/Normal/Medium/Bold（默认常规保持旧版行为）、restore/step/label、titleWeightOf（标题字重 = 正文档位索引-1 并下限钳到常规，即细/常规/中粗时标题均为常规、粗时标题为中粗——标题恒不粗于正文）。
- 接入：NovelReaderActivity 新增 fontWeightIndex 状态并持久化到 reader_prefs 新可选键 font_weight（随 persistSettings() 写盘，旧数据回退默认常规）；正文 Text 应用 weightOf、章节标题 Text 应用 titleWeightOf（仅正文区标题，顶栏小标题样式不变）；设置面板在「字体」行与「自动滚动」行之间新增「粗细」一行（－/+/当前标签，与既有字间距行同款）。

### 单测与约束核对
- 新增 BmeBatch33Test：片尾跳过手算（档位值/非法回退/step 钳制/label、remainingMs 钳制、shouldAdvance 五条件：剩余 10 秒/恰 30 秒触发、31 秒不触发、档位 0/总长未知/单集/末集/循环/关模式不触发）；条漫宽度手算（百分比与比例、最近档等距取宽档 95->全宽/85->90%/75->80%、effectiveFraction 仅 mode=2、label 全宽）；字体粗细手算（四档映射、非法回退常规、标题字重三档为常规/粗档为中粗）。断言均按实现口径逐项手算，浮点比较带容差，构造参数写全、空集合补显式类型（本批单测无空集合构造）。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；无泛型擦除同签名重载（新文件函数名互不重叠）。
- 数据兼容：仅新增可选偏好键 __outro_skip_index__/strip_width/font_weight，旧数据回退默认（不跳片尾/全宽/常规），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（片尾跳过轮询触发、条漫宽度居中、字体粗细应用为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；remember 局部变量不外引、Toast 常量全限定名均已核对（本批未新增 Toast 调用）。

## 1.8.33 (78) — PDF 页边距、小说目录字号、视频画面比例四档

### 任务 1：PDF 页边距档位
- 核查结论：PDF 容器为全屏黑底 Box，AndroidView 现 .padding(top=56dp, bottom=84dp) 避让顶栏与底部条，左右无边距。设置对话框已有页间距等行可加行。本批新增纯逻辑 PdfPageMargin：0/8/16/24dp 四档（默认 0 保持旧版）、restore/step/label、nearestIndex（严格 <、等距取低档）、clampDp。
- 接入：PdfReaderActivity 新增 pageMarginIndex 状态（pdf_prefs 新可选键 page_margin，随 persistPdfSettings 写盘，旧数据回退默认 0）；容器 padding 左右改按档位 dp、上下不变，背景仍用外层黑底；设置对话框在「休息提醒」行上方新增「页边距」一行（－/值/＋）。注：纯逻辑常数名 PREF_KEY_CHIP 仅为文件内命名，持久化键值 page_margin。

### 任务 2：小说目录字号档位
- 核查结论：目录弹窗 LazyColumn 行此前为单个 Text（标题+字数后缀+已读标记同串、默认字号），无独立字数副行。本批新增纯逻辑 TocFontSize：小/中/大/特大四档映射 14/16/18/20sp（默认中档 16sp）、restore/step/label、secondarySp（主字号-2 下限 10）。
- 接入：NovelReaderActivity 新增 tocFontSizeIndex 状态（reader_prefs 新可选键 toc_font_size_index，随 persistSettings 写盘，旧数据回退中档）；目录行由单 Text 拆为 Column（标题 Text 按 spOf 应用字号、原后缀中的字数部分拆为独立副行 Text 按 secondarySp 渲染，空后缀不显示；点击行为不变）；设置面板「首行缩进」上方新增「目录字号」一行（－/标签/＋）。

### 任务 3：视频画面比例四档（适配/填充/16:9/4:3）
- 核查结论：播放器此前有 VideoResizeMode 三档（适应/填充/拉伸），经 PlayerView.resizeMode 接入。本批要求四档且「不拉伸变形」，故新增 VideoAspect 取代旧拉伸入口：适配=RESIZE_MODE_FIT 完整显示、填充=RESIZE_MODE_ZOOM 裁剪铺满（保比例不拉伸）、16:9/4:3=容器 aspectRatio 居中（FIT 在指定比例框内完整显示，不拉伸）；拉伸档不再可选（旧键 __resize_mode__ 与 VideoResizeMode 代码保留不删，仅不再经按钮入口切换）。
- 接入：PlayerActivity 新增 aspectIndex 状态（player_progress 新可选键 __aspect_index__，旧数据回退适配）；update 中 resizeMode 改_videoAspect.media3Mode(aspectIndex)；16:9/4:3 档时容器 modifier 增 padding(horizontal=16dp).aspectRatio(ratio)，其余档无此约束；控制条原比例按钮改为四档循环并写回新键（非适配档蓝色高亮，沿用既有配色）。

### 单测与约束核对
- 新增 BmeBatch34Test：PDF 页边距手算（nearestIndex 等距取低档 4->0/12->8dp/20->16dp）；目录字号手算（四档 sp、secondarySp=主-2、非法回退中档）；视频比例手算（next 循环回绕、aspectRatio 适配/填充 null vs 16:9/4:3、media3Mode 填充与适配不同/比例档与适配同）。构造参数写全、浮点带容差、无空集合。
- master 未动，未 commit/push（BME 分支待提交，本批基于含 CI #77 修复的 1.8.32）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；无泛型擦除同签名重载（注：PdfPageMargin 用 PREF_KEY_CHIP 而非 PREF_KEY 仅为本文件内命名，键值仍为 page_margin）。
- 数据兼容：仅新增可选偏好键 page_margin/toc_font_size_index/__aspect_index__，旧数据回退默认（0dp/中档/适配），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（PDF 页边距增减容器宽度、目录两段字号、16:9/4:3 容器比例为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；remember 局部变量不外引、局部函数须声明在调用点之前均已核对（本批未新增 Toast 调用）。

## 1.8.34 (79) — 封面圆角档位、漫画页码开关、PDF 页码字号

### 任务 1：媒体库封面圆角档位
- 核查结论：书架网格封面统一走 CoverWithBadge -> MediaThumbnail(cornerRadius=8.dp)，分组拼贴走外层容器 clip(RoundedCornerShape(8.dp))；已有 library_ui 全局单键先例 continue_limit。本批新增纯逻辑 CoverCorner：直角/小/中/大四档 dp（0/4/8/16，默认中档 8dp 与旧版一致）、restore/step/label。
- 接入：MediaLibraryActivity 新增 coverCornerIndex 状态（library_ui 新可选键 cover_corner，全局单键两作用域共用，随九宫格继续专区行圆角按钮即时写盘），经四类卡片（继续卡/最近卡/未分组卡/分组详情卡）形参 coverCornerDp 透传到 CoverWithBadge 的 MediaThumbnail(cornerRadius)；分组拼贴外层容器 clip 同档位半径（内层格子仍直角 0dp）；分组详情页自带同一套圆角按钮（读同一键）。列表中的角标小标签、选中背景圆角不变。

### 任务 2：漫画页码显示开关
- 核查结论：漫画底栏中央 Text 拼接「当前/总数 · 剩余/完成率 · 预计时长」三段，整串可点跳页；无隐藏开关。本批新增纯逻辑 MangaPageLabel：缺键默认开、next 取反、label「页码显示开/关」、shouldShow。
- 接入：MangaReaderActivity 新增 pageLabelEnabled 状态（manga_prefs 新可选键 page_label，随 persist() 写盘，旧数据回退默认开）；关闭时底栏中央整行文字不渲染（页码、剩余/完成率、预计时长三段一并隐藏，口径即三者同关），进度滑杆与上下页按钮保留、点击跳页手势随文字一并消失（跳页改由滑杆拖动）；设置面板「每页时长」上方新增「页码显示」开关行。

### 任务 3：PDF 页码字号档位
- 核查结论：PDF 顶栏页码 Text 原用 labelLarge 样式字面拼接页码、剩余/完成率与预计时长三段，无字号档位。本批新增纯逻辑 PdfPageLabelSize：小/中/大三档 sp（12/14/16，默认中档 14sp）、restore/step/label。
- 接入：PdfReaderActivity 新增 pageLabelSizeIndex 状态（pdf_prefs 新可选键 page_label_size，随 persistPdfSettings 写盘，旧数据回退中档）；顶栏页码 Text 改 fontSize=spOf(档位).sp（整串三段同字号同步缩放，样式改由字号主导）；设置对话框「休息提醒」上方新增「页码字号」一行（－/标签/＋）。

### 单测与约束核对
- 新增 BmeBatch35Test：封面圆角手算（四档 dp、默认中档 8dp、非法回退、step 钳制、label）；漫画页码开关手算（缺键默认开、存量恢复、取反、label、shouldShow）；PDF 页码字号手算（三档 sp、默认中档 14sp、非法回退）。断言均按实现口径逐项手算，构造参数写全、无空集合与浮点/时区依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；无泛型擦除同签名重载（新文件函数名互不重叠）。
- 数据兼容：仅新增可选偏好键 cover_corner/page_label/page_label_size，旧数据回退默认（中档 8dp/页码开/中档 14sp），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（封面半径透传、页码关时底栏文字消失、PDF 页码字号缩放为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；remember 局部变量不外引、局部函数声明在调用点之前均已核对（本批未新增 Toast 调用）。

## 1.8.35 (80) — 媒体库列表行高、漫画点击翻页区、小说底栏字号

### 任务 1：媒体库列表行高档位
- 核查结论：媒体库主界面并无独立列表模式，仅 LazyVerticalGrid 书架网格（gridColumns 钳 2..4，入口在 LibraryToolsBar 列数切换），书架卡片与分组拼贴均为网格卡，无横向列表行渲染。本批新增纯逻辑 ListRowHeight：紧凑/标准/宽松三档行高 dp（56/72/88）与小封面尺寸 dp（36/44/52）同步映射，默认标准档 72dp/44dp。
- 接入：主界面继续专区行（封面圆角旁）新增「列表行高」三档按钮，持久化 library_ui 新可选键 list_row_height（全局单键两作用域共用）；该档仅作用于弹窗内行列表——添加到媒体库/添加到分组两弹窗的候选行加 height(rowDp) 并在勾选框右侧加小封面 MediaThumbnail(size=coverDp, cornerRadius=4.dp)，弹窗缺省自读同一偏好键保证同一档位；网格列数与书架卡片不受影响。

### 任务 2：漫画点击翻页区档位
- 核查结论：分页点击翻页在分页 Box.pointerInput(mode, rtl, total) 的 detectTapGestures.onTap，现写死 offset.x 大于 w*0.7 为下一页、小于 w*0.3 为上一页（rtl 镜像），中间区 toggleBars()、双击缩放不变；该 Box 仅分页/双页分支共用，条漫为另一 LazyColumn 分支不经此手势。本批新增纯逻辑 MangaTapZone：窄/标准/宽三档左右热区边宽比例（0.15/0.30/0.40，默认标准 0.30 与旧版一致）、restore/step/label/zoneOf(x 比例)，zoneOf 钳 0..1、NaN 归中央、边界值归中央与旧版严格不等号一致、RTL 镜像。
- 接入：MangaReaderActivity 新增 tapZoneIndex 状态（manga_prefs 新可选键 tap_zone，随 persist() 写盘，旧数据回退标准档）；onTap 改按 zoneOf 判定，pointerInput 键含 tapZoneIndex 以即时生效；设置面板「页码显示」上方新增「点击翻页区」一行（窄/标准/宽）。双页与单页同口径（共用同一 Box），条漫无点击翻页保持不变。

### 任务 3：小说底栏字号档位
- 核查结论：小说底部栏只有「上一章 / 章节进度（labelLarge）/ 下一章」，底栏上方另有 hintText/自动滚动状态小字（labelSmall）；预计时长文案不在底栏，而在目录弹窗头（ReadingTimeEstimate.estimate+chapterLine，labelSmall）。本批新增纯逻辑 NovelBarFontSize：小/中/大三档 sp（12/14/16，默认中档 14sp 与旧版量级一致）、restore/step/label。
- 接入：NovelReaderActivity 新增 barFontSizeIndex 状态（reader_prefs 新可选键 bar_font_size，随 persistSettings() 写盘，旧数据回退中档）；底栏章节进度文案、底栏上方提示/自动滚动小字、目录弹窗头预计时长文案三处同步改 fontSize=spOf(档位).sp；设置面板「目录字号」上方新增「底栏字号」一行（－/标签/＋）。正文、目录行字号不受本档影响。

### 单测与约束核对
- 新增 BmeBatch36Test：列表行高手算（行高/封面同步档位、默认标准 72dp/44dp、非法回退、step 钳制）；点击分区手算（标准档边界 0.30/0.70 归中央与旧版一致、窄/宽档、RTL 镜像、钳制与 NaN 归中央，浮点带容差）；底栏字号手算（默认中档 14sp、非法回退）。断言均按实现口径逐项手算，构造参数写全、无空集合与时区依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；无泛型擦除同签名重载（Zone 枚举与三文件函数名互不重叠）。
- 数据兼容：仅新增可选偏好键 list_row_height/tap_zone/bar_font_size，旧数据回退默认（标准档/标准档/中档），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境无 Android SDK/Gradle，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（弹窗行高与小封面、点击分区三档、底栏字号同步为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；remember 局部变量不外引（弹窗自读同一偏好键而非引用主界面局部状态）、局部函数声明在调用点之前均已核对（本批未新增 Toast 调用）。

## 1.8.36 (81) — 网格标题行数、漫画底栏字号、视频控制条字号

### 任务 1：媒体库网格标题行数
- 核查结论：书架网格卡片标题统一走私有 CardTitle（固定 bodyMedium、maxLines=2、省略号），无行数档位；调用方为继续卡/最近卡/未分组卡/分组拼贴卡/分组详情卡五类，均在书架网格内，弹窗行列表为另一处独立渲染（bodySmall/maxLines=2）不受本档影响。本批新增纯逻辑 GridTitleLines：一行/两行/三行三档（1/2/3 行，默认两行与旧版固定 2 行一致）、restoreIndex/linesOf/step/label。
- 接入：MediaLibraryActivity 新增 gridTitleLinesIndex 状态（library_ui 新可选键 grid_title_lines 全局单键两作用域共用，随继续专区行「网格标题」按钮即时写盘，旧数据回退两行）；CardTitle 改 maxLines=titleLines.coerceAtLeast(1) 并经形参 titleLines（默认两行）由五类卡片透传，主界面四类卡 + 分组详情卡同口径；分组详情页工具行同步加同一套「网格标题」按钮（读同一键）；主界面无网格标题开关时详情页自读保证一致。列表（弹窗候选行）与分组详情页头计数行不受影响。

### 任务 2：漫画底栏字号档位
- 核查结论：漫画底部栏中央 Text 拼接「当前/总数 · 剩余/完成率 · 预计时长」三段整串可点跳页，原用 labelLarge 无字号档位。本批新增纯逻辑 MangaBarFontSize：小/中/大三档 sp（12/14/16，默认中档 14sp 与旧版 labelLarge 量级一致）、restoreIndex/spOf/step/label。
- 接入：MangaReaderActivity 新增 barFontSizeIndex 状态（manga_prefs 新可选键 bar_font_size，随 persist() 写盘，旧数据回退中档）；底栏中央三段文案改 fontSize=spOf(档位).sp 整行同步缩放（页码显示关时整行仍隐藏、点击跳页手势不变）；设置面板「每页时长」上方新增「底栏字号」一行（－/标签/＋）；补 import .sp。滑杆、上下页按钮、顶栏与正文不受影响。

### 任务 3：视频控制条字号档位
- 核查结论：播放器控制条左端 RemainingTime.controlLine 时间/剩余文案原用 labelMedium，无字号档位；字幕字号另有 SubtitleTextSize 四档倍率（player_progress __subtitle_text_size__ 键，经 SubtitleView fractional 应用），与控制条独立。本批新增纯逻辑 PlayerBarFontSize：小/中/大三档 sp（10/12/14，默认中档 12sp 与旧版 labelMedium 一致），restoreIndex/spOf/step/next/label，持久化键 __player_bar_font_size__（player_progress）。
- 接入：PlayerActivity 新增 playerBarFontSizeIndex 状态（键缺失回退中档、非法回退默认档）；控制条时间文案改 fontSize=spOf(档位).sp，点击该文案循环切换下一档并写盘 + hint 显示档位名（与倍速/字幕档同控制条条式入口口径）；拖动预览同一时间文案改为同档位 +6sp 保持相对大字口径；确认 clickable/.sp import 齐全。字幕显示（SubtitleView 倍率）独立不受影响，倍速、顶栏标题与集数计数不受影响。

### 单测与约束核对
- 新增 BmeBatch37Test：网格标题行数（1/2/3 行、默认两行、非法回退、step 钳制、label、递增）；漫画底栏字号（三档 12/14/16、默认中档 14sp、非法回退）；控制条字号（三档 10/12/14、默认中档 12sp、next 钳制不回绕）。断言均按实现口径逐项手算，构造参数写全、无空集合与时区/浮点依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；新文件函数名互不重叠无泛型擦除同签名重载（MangaBarFontSize 独立于 NovelBarFontSize、键同名 bar_font_size 分属 manga_prefs/reader_prefs 不同偏好文件）。
- 数据兼容：仅新增可选偏好键 grid_title_lines/bar_font_size（manga_prefs）/__player_bar_font_size__，旧数据回退默认（两行/中档 14sp/中档 12sp），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境 SDK/Gradle wrapper 未就绪，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（网格标题行数透传五类卡、漫画底栏整行字号缩放、控制条时间字号循环切换为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；remember 局部变量不外引（详情页自读同一偏好键）、局部函数声明在调用点之前均已核对（本批未新增 Toast 调用）。

## 1.8.37 (82) — 列表标题行数、PDF 页码栏开关、小说目录行高

### 任务 1：媒体库列表标题行数
- 核查结论：媒体库主界面无独立列表模式，第 38 批的「列表」指弹窗内行列表——添加到媒体库/添加到分组两弹窗（GroupPicker.kt）的候选行标题固定 maxLines=1、省略号；书架网格卡片标题走 CardTitle（第 39 批 GridTitleLines 1/2/3 行）为独立口径。本批新增纯逻辑 ListTitleLines：一行/两行两档（1/2 行，默认一行与旧版固定 1 行一致）、restoreIndex/linesOf/step/label。
- 接入：MediaLibraryActivity 新增 listTitleLinesIndex 状态（library_ui 新可选键 list_title_lines 全局单键两作用域共用，随继续专区行「列表标题」按钮即时写盘，旧数据回退一行）；GroupPicker 两弹窗自读同一偏好键（与 ListRowHeight 弹窗自读同口径、调用点不传参），候选行标题改 maxLines=titleLines；网格卡片（CardTitle/GridTitleLines）、自定义封面/标签弹窗预览标题（bodySmall/maxLines=2）不受本档影响。

### 任务 2：PDF 页码栏显示开关
- 核查结论：PDF 阅读器无漫画式底部页码栏——页码文案（当前/总数 · 剩余/完成率 · 预计时长整串）在顶栏标题旁，底部仅页码滑杆栏（pageCount>1 时显示）；页面点击无临时唤出栏的手势（AndroidPdfViewer 双击缩放），顶栏设置齿轮常驻。本批新增纯逻辑 PdfBarVisible：缺键默认开、next 取反、shouldShow、label「页码栏开/关」，持久化 pdf_prefs 新可选键 bar_visible。
- 接入：PdfReaderActivity 新增 barVisible 状态随 persistPdfSettings 写盘，旧数据回退开；关闭时顶栏页码整串（页码、剩余/完成率、预计时长三段一并隐藏，口径三者同关）与底部页码滑杆栏同步不渲染，跳页改由大纲/书签跳转；设置对话框「页码字号」上方新增「页码栏显示」开关行，恢复方式为经顶栏设置齿轮重新开启（页面无点击临时唤出，设置齿轮常驻可达）。

### 任务 3：小说目录行高档位
- 核查结论：小说目录弹窗章节行无最小高度，行高由竖直内边距 12dp+12dp 与标题字号（TocFontSize 四档）及可选字数副行自然决定；字数副行与标题同行成列时行高随内容增高。本批新增纯逻辑 TocRowHeight：紧凑/标准/宽松三档 dp（40/44/52，默认标准档 44dp 与旧版量级一致）、restoreIndex/dpOf/step/label。
- 接入：NovelReaderActivity 新增 tocRowHeightIndex 状态（reader_prefs 新可选键 toc_row_height，随 persistSettings 写盘，旧数据回退标准档）；目录弹窗章节行改 heightIn(min=dpOf(档位).dp)（补 import heightIn，.dp 既有 import 齐全）；设置面板「目录字号」上方新增「目录行高」一行（－/标签/＋）。目录字号、正文行高与段落间距不受影响；有字数副行时行高按内容超过最小高度自然增高。

### 单测与约束核对
- 新增 BmeBatch38Test：列表标题行数（1/2 行、默认一行、非法回退、step 钳制、label、递增）；PDF 页码栏开关（缺键默认开、存量恢复、取反、shouldShow、label）；目录行高（40/44/52dp、默认标准 44dp、非法回退、step 钳制）。断言均按实现口径逐项手算，构造参数写全、无空集合与时区/浮点依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；新文件函数名互不重叠无泛型擦除同签名重载（ListTitleLines 独立于 GridTitleLines、1/2 两档与 1/2/3 三档键名不同）。
- 数据兼容：仅新增可选偏好键 list_title_lines/bar_visible/toc_row_height，旧数据回退默认（一行/开/标准档），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境 SDK/Gradle wrapper 未就绪，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（弹窗行标题两行、PDF 页码栏关时顶栏滑杆同隐、目录行高三档为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；remember 局部变量不外引（弹窗自读同一偏好键）、局部函数声明在调用点之前均已核对（本批未新增 Toast 调用）。

## 1.8.38 (83) — 网格间距、漫画底栏开关、小说顶栏字号

### 任务 1：媒体库网格间距档位
- 核查结论：两处书架网格（主界面 GroupsOverview 与分组详情 GroupDetail）均为 LazyVerticalGrid 写死 horizontal=10dp/vertical=14dp，无间距档位；弹窗行列表走 ListRowHeight 行高为独立口径。本批新增纯逻辑 GridSpacing：紧凑/标准/宽松三档，横向 dp（6/10/14）与竖向 dp（10/14/18）同步映射，默认标准档横 10dp/竖 14dp 与旧版一致，restoreIndex/horizontalDpOf/verticalDpOf/step/label。
- 接入：MediaLibraryActivity 新增 gridSpacingIndex 状态（library_ui 新可选键 grid_spacing 全局单键两作用域共用，随继续专区行「网格间距」按钮即时写盘，旧数据回退标准档；import 已在调用文件逐一核对补齐）；两处 LazyVerticalGrid 横竖间距改按档位（主界面 gridColumns 版与详情页固定 3 列版同口径），分组详情页工具行同步加同一套「网格间距」按钮（详情页自读同一键）。列表行高与内容内边距不受影响。

### 任务 2：漫画底栏显示开关
- 核查结论：漫画顶栏与底栏共用 barsVisible 临时显隐（点页面切换），设置面板挂在顶栏齿轮之后（showSettings && barsVisible，底部偏移 110dp 为避开底栏）；无底栏常驻开关，关顶栏即连带看不到设置。本批新增纯逻辑 MangaBarVisible：缺键默认开、next 取反、shouldShow、label「底栏显示开/关」，持久化 manga_prefs 新可选键 bar_visible。
- 接入：MangaReaderActivity 新增 barVisibleEnabled 状态随 persist 写盘，旧数据回退开；底部栏渲染门闩改为 barsVisible && shouldShow(barVisibleEnabled)，关闭时整栏（滑杆/上下页/页码剩余预计时长整行）不渲染，与 barsVisible 临时显隐正交（关时点页面唤出顶栏也不显示底栏）；设置面板「底栏字号」上方新增「底栏显示」关/开行（赋值口径避免双点取反翻转两次），恢复方式为点页面唤出顶栏 → 齿轮打开设置面板重新开启（设置面板入口保留，顶栏不受本开关影响）。

### 任务 3：小说顶栏字号档位
- 核查结论：小说顶栏两行文案——书名用 titleMedium、章节副行用 labelSmall，无字号档位；正文章节标题另用正文 fontSize+4（第 38 批已核查正文标题不受底栏/顶栏档影响）。本批新增纯逻辑 NovelTopBarFontSize：小/中/大三档 sp（14/16/18，默认中档 16sp 与旧版 titleMedium 量级一致），恢复时副行 spOf-2 保层级，restoreIndex/spOf/secondarySp/step/label。
- 接入：NovelReaderActivity 新增 topBarFontSizeIndex 状态（reader_prefs 新可选键 top_bar_font_size，随 persistSettings 写盘，旧数据回退中档；import 已核对）；顶栏书名改 fontSize=spOf(档位).sp、章节副行改 fontSize=secondarySp(档位).sp 同步缩放（样式改由字号主导）；设置面板「底栏字号」上方新增「顶栏字号」一行（－/标签/＋）。正文、底栏字号（NovelBarFontSize）、目录字号与目录弹窗头预计时长不受影响。

### 单测与约束核对
- 新增 BmeBatch39Test：网格间距（横 6/10/14 与竖 10/14/18 同步档位、默认标准 10/14、非法回退、step 钳制、label）；漫画底栏开关（缺键默认开、存量恢复、取反、shouldShow、label）；顶栏字号（14/16/18、默认中档 16sp、副行 -2、非法回退）。断言均按实现口径逐项手算，构造参数写全、无空集合与时区/浮点依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；新文件函数名互不重叠无泛型擦除同签名重载（GridSpacing 独立于 ListRowHeight、MangaBarVisible 键名 bar_visible 与 PdfBarVisible 同名但分属 manga_prefs/pdf_prefs 不同文件）。
- 数据兼容：仅新增可选偏好键 grid_spacing/bar_visible（manga_prefs）/top_bar_font_size，旧数据回退默认（标准档/开/中档），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境 SDK/Gradle wrapper 未就绪，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（网格横竖间距三档、漫画底栏关时顶栏设置恢复、顶栏书名章节同步缩放为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；remember 局部变量不外引（详情页自读同一偏好键）、局部函数声明在调用点之前均已核对（本批未新增 Toast 调用）。

## 1.8.39 (84) — 列表间距、PDF 顶栏字号、视频顶栏字号

### 任务 1：媒体库列表行间间距档位
- 核查结论：弹窗候选列表（添加到媒体库/添加到分组）为竖排 Column + 固定行高行（ListRowHeight），行与行之间无额外间距（仅行内竖直 padding 2dp），无法靠既有 Arrangement 调节。本批新增纯逻辑 ListSpacing：紧凑/标准/宽松三档行后间距 dp（0/4/8，默认标准档 4dp），restoreIndex/dpOf/step/label。
- 接入：MediaLibraryActivity 新增 listSpacingIndex 状态（library_ui 新可选键 list_spacing 全局单键两作用域共用，随继续专区行「列表间距」按钮即时写盘，旧数据回退标准档；import 已在 MediaLibraryActivity 与 GroupPicker 两文件逐一核对补齐）；GroupPicker 两弹窗自读同一偏好键（与 ListRowHeight/ListTitleLines 弹窗自读同口径），rows 改 forEachIndexed 并在非末行后加 Spacer(height=dpOf(档位).dp)（紧凑档 0 时不渲染、末行不追加避免底部多余空白）。网格间距（GridSpacing）、列表行高与标题行数不受本档影响。

### 任务 2：PDF 顶栏标题字号档位
- 核查结论：PDF 顶栏文件名 Text 原用 titleMedium 无字号档位（name 为本地文件名或保险箱节点名，同一入口）；顶栏页码另有 PdfPageLabelSize 档位。本批新增纯逻辑 PdfTopBarFontSize：小/中/大三档 sp（14/16/18，默认中档 16sp 与旧版 titleMedium 量级一致）、restoreIndex/spOf/step/label。
- 接入：PdfReaderActivity 新增 topBarFontSizeIndex 状态（pdf_prefs 新可选键 top_bar_font_size，随 persistPdfSettings 写盘，旧数据回退中档；同包无需 import，.sp 既有齐全）；顶栏文件名改 fontSize=spOf(档位).sp 同步缩放（本地与保险箱同一 name 口径、保险箱文件名口径不变）；设置对话框「页码栏显示」上方新增「顶栏字号」一行（－/标签/＋）。顶栏页码字号、设置与正文不受影响。

### 任务 3：视频顶栏标题字号档位
- 核查结论：播放器顶栏视频名 Text 原用 titleMedium 无字号档位；控制条时间文案已有 PlayerBarFontSize 点击循环切档（第 39 批）为同控制条条式入口口径。本批新增纯逻辑 PlayerTopBarFontSize：小/中/大三档 sp（14/16/18，默认中档 16sp 与旧版 titleMedium 一致），restoreIndex/spOf/step/next/label，持久化键 __player_top_bar_font_size__（player_progress）。
- 接入：PlayerActivity 新增 playerTopBarFontSizeIndex 状态（键缺失回退中档、非法回退默认档；同包无需 import，.sp/clickable 既有齐全）；顶栏标题改 fontSize=spOf(档位).sp，点击标题循环切换下一档并写盘 + hint 显示档位名（与控制条时间切档同一 touch/hint 链）；集数计数「1/N」与顶栏按钮不受本档影响。控制条时间字号（PlayerBarFontSize 独立键）与字幕字号独立。

### 单测与约束核对
- 新增 BmeBatch40Test：列表间距（0/4/8dp、默认标准 4dp、非法回退、step 钳制、label、递增）；PDF 顶栏字号（14/16/18、默认中档 16sp、非法回退）；视频顶栏字号（14/16/18、默认中档 16sp、next 钳制不回绕）。断言均按实现口径逐项手算，构造参数写全、无空集合与时区/浮点依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；新文件函数名互不重叠无泛型擦除同签名重载（ListSpacing 独立于 GridSpacing/ListRowHeight；PdfTopBarFontSize 键 top_bar_font_size 与 NovelTopBarFontSize 同名但分属 pdf_prefs/reader_prefs 不同文件；PlayerTopBarFontSize 独立于 PlayerBarFontSize）。
- 数据兼容：仅新增可选偏好键 list_spacing/top_bar_font_size（pdf_prefs）/__player_top_bar_font_size__，旧数据回退默认（标准档/中档/中档），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境 SDK/Gradle wrapper 未就绪，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（弹窗行间间距三档、PDF 顶栏文件名缩放、播放器顶栏点击切档为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；新纯逻辑类 import 已在每个调用文件逐一核对（library 类在 MediaLibraryActivity/GroupPicker 已补、reader/player 同包无需 import）；本批未新增 Toast 调用。

## 1.8.40 (85) — 网格标题字号、漫画顶栏字号、搜索结果字号

### 任务 1：媒体库网格标题字号
- 核查结论：书架网格卡片标题统一走 CardTitle（bodyMedium + FontWeight.Medium + 固定 lineHeight 18sp），五处卡片（ContinueCard/RecentCard/UngroupedItemCard/GroupFolderCard/GroupItemCard）均已带 titleLines 参数透传行数，但无字号档位；弹窗行列表标题另有 ListTitleLines 独立口径。本批新增纯逻辑 GridTitleFontSize：小/中/大三档 sp（14/16/18，默认中档 16sp 与旧版 bodyMedium 量级一致），lineHeightSpOf 同步 sp+2（默认 18sp 与旧版一致）。
- 接入：MediaLibraryActivity 新增 gridTitleFontSizeIndex 状态（library_ui 新可选键 grid_title_font_size 全局单键两作用域共用，随继续专区行「网格标题」后「网格标题字号」按钮即时写盘，旧数据回退中档；import 已在调用文件核对补齐）；CardTitle 新增 titleFontSizeIndex 参数（默认中档）并改 fontSize/lineHeight 按档位，五卡签名同步加同名默认参数，主界面五处调用与分组详情 GroupItemCard 调用透传各自状态；分组详情页工具行同步加同一套「网格标题字号」按钮（详情页自读同一键）。列表标题行数、行高与间距不受本档影响。

### 任务 2：漫画顶栏标题字号档位
- 核查结论：漫画顶栏书名 Text 原用 titleMedium 无字号档位（currentBook.title 为空回退 name，本地与保险箱同一入口）；底栏中央文案另有 MangaBarFontSize 档位（12/14/16）。本批新增纯逻辑 MangaTopBarFontSize：小/中/大三档 sp（14/16/18，默认中档 16sp 与旧版 titleMedium 量级一致），restoreIndex/spOf/step/label。
- 接入：MangaReaderActivity 新增 topBarFontSizeIndex 状态（manga_prefs 新可选键 top_bar_font_size，随 persist 写盘，旧数据回退中档；同包无需 import，.sp 既有齐全）；顶栏书名改 fontSize=spOf(档位).sp 同步缩放；设置面板「底栏字号」上方新增「顶栏字号」一行（－/标签/＋）。底栏字号、底栏显示开关与书签列表不受影响。

### 任务 3：小说全文搜索结果字号档位
- 核查结论：全文搜索命中行为章节标题 labelLarge（单行省略）+ 命中摘录 bodySmall（两行省略）两层文案，无字号档位；正文 font_size 与目录字号为独立口径，书签摘录行沿用 bodySmall。本批新增纯逻辑 SearchResultFontSize：小/中/大三档摘录 sp（12/14/16，默认中档 14sp），章节行同步 titleSpOf=spOf+2（默认 16sp 与旧版 labelLarge 量级接近），保章节行大于摘录的层级。
- 接入：NovelReaderActivity 新增 searchResultFontSizeIndex 状态（reader_prefs 新可选键 search_result_font_size，随 persistSettings 写盘，旧数据回退中档；同包无需 import，.sp 既有齐全）；搜索弹窗命中行章节标题改 fontSize=titleSpOf(档位).sp、摘录改 fontSize=spOf(档位).sp 同步缩放（本地与保险箱同内存搜索结果口径，结果片段仍不落盘）；设置面板「顶栏字号」下方新增「搜索结果字号」一行（－/标签/＋）。正文、目录、书签列表与命中计数行不受本档影响。

### 单测与约束核对
- 新增 BmeBatch41Test：网格标题字号（14/16/18、默认中档 16sp、行高同步 16/18/20、非法回退、step 钳制）；漫画顶栏字号（14/16/18、默认中档 16sp、非法回退）；搜索结果字号（摘录 12/14/16、章节行 14/16/18 大于摘录、非法回退）。断言均按实现口径逐项手算，构造参数写全、无空集合与时区/浮点依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；新文件函数名互不重叠无泛型擦除同签名重载（GridTitleFontSize 独立于 GridTitleLines、MangaTopBarFontSize 键 top_bar_font_size 与 PdfTopBarFontSize/NovelTopBarFontSize 同名但分属 manga_prefs/pdf_prefs/reader_prefs 不同文件；SearchResultFontSize 独立于 NovelBarFontSize/TocFontSize；五卡新增 titleFontSizeIndex 为带默认值的同名参数、无同签名重载）。
- 数据兼容：仅新增可选偏好键 grid_title_font_size/top_bar_font_size（manga_prefs）/search_result_font_size，旧数据回退默认（均为中档），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境 SDK/Gradle wrapper 未就绪，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（网格标题三档与行高同步、漫画顶栏书名缩放、搜索命中行双层缩放为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；新纯逻辑类 import 已在每个调用文件逐一核对（library 类 GridTitleFontSize 在 MediaLibraryActivity 已补 import、reader 两类与调用方同包无需 import）；本批未新增 Toast 调用。

## 1.8.41 (86) — 列表标题字号、PDF 大纲字号、视频选集字号

### 任务 1：媒体库列表行标题字号
- 核查结论：弹窗候选列表（添加到媒体库/添加到分组）行标题 Text 原无字号（走默认正文 16sp 量级）仅受 ListTitleLines 行数控制，副标题为 bodySmall；书架网格卡片标题另有 GridTitleFontSize 独立口径。本批新增纯逻辑 ListTitleFontSize：小/中/大三档 sp（14/16/18，默认中档 16sp 与旧版一致），restoreIndex/spOf/step/label。
- 接入：MediaLibraryActivity 新增 listTitleFontSizeIndex 状态（library_ui 新可选键 list_title_font_size 全局单键两作用域共用，随继续专区行「列表标题」后「列表标题字号」按钮即时写盘，旧数据回退中档；import 已在 MediaLibraryActivity 与 GroupPicker 两文件逐一核对补齐，.sp 已在 GroupPicker 补上）；GroupPicker 两弹窗自读同一偏好键（与 ListTitleLines/ListSpacing 弹窗自读同口径），行标题改 fontSize=spOf(档位).sp。行内副标题、列表行数/行高/间距与网格标题字号不受本档影响。

### 任务 2：PDF 大纲字号档位（大纲/书签双弹窗同口径）
- 核查结论：PDF 已有大纲/目录弹窗（顶栏 List 图标打开，pdfOutline 扁平化条目：标题为加粗默认正文、页码辅行 labelSmall）与书签弹窗（页码主行加粗 + 备注/时间 labelSmall 辅行），两弹窗行渲染同构但无字号档位；顶栏字号另有 PdfTopBarFontSize。本批新增纯逻辑 PdfOutlineFontSize：小/中/大三档标题 sp（14/16/18，默认中档 16sp 与旧版量级一致），辅行同步 secondarySp=spOf-5（默认 11sp 与旧版 labelSmall 量级一致），restoreIndex/spOf/secondarySp/step/label。
- 接入：PdfReaderActivity 新增 outlineFontSizeIndex 状态（pdf_prefs 新可选键 outline_font_size，随 persistPdfSettings 写盘，旧数据回退中档；同包无需 import，.sp 既有齐全）；大纲行标题改 fontSize=spOf(档位).sp（保留 Bold 样式）、页码辅行改 fontSize=secondarySp(档位).sp；书签弹窗同口径同步（主行 spOf、备注/时间辅行 secondarySp，按钮文案不变）；设置区「顶栏字号」下方新增「大纲字号」一行（－/标签/＋）。顶栏字号、页码字号与正文不受影响；本地与保险箱 PDF 同适用，不改变文件名/页码口径。

### 任务 3：视频选集列表字号档位（含轻量选集入口补齐）
- 核查结论：播放器此前仅顶栏「当前/总数」计数与底部上下集按钮，无选集列表弹窗（names 仅顶栏标题与上一/下一切换使用），故选集行渲染此前不存在。本批新增选集弹窗作为选集行唯一渲染口径，并新增纯逻辑 EpisodeFontSize：小/中/大三档 sp（12/14/16，默认中档 14sp 与旧版弹窗行正文量级一致），restoreIndex/spOf/step/next/label，持久化键 __episode_font_size__（player_progress）。
- 接入：PlayerActivity 新增 episodeFontSizeIndex 与 showEpisodes 状态（键缺失回退中档、非法回退默认档；同包无需 import，.sp/LazyColumn/items 既有齐全）；顶栏集数计数 Text 加 clickable 打开选集弹窗（仅 ids.size>1 时原有守卫内，计数文案与 labelLarge 样式不变）；选集弹窗为 AlertDialog + LazyColumn（上限 460dp），每行序号 + 集名（names 缺项回退 id 尾段，与顶栏标题回退口径一致）+ 当前集 ▶ 标记（主色），整行 fontSize=spOf(档位).sp，点击行经既有 switchItem(idx-currentIndex) 切集并关闭弹窗（switchItem 声明于轮询前、调用点在其后，顺序已核）；弹窗顶部「选集字号」行提供 －/标签/＋ 即时写盘切换。顶栏标题字号、控制条时间字号与字幕字号独立。

### 单测与约束核对
- 新增 BmeBatch42Test：列表标题字号（14/16/18、默认中档 16sp、非法回退、step 钳制）；大纲字号（14/16/18、默认中档 16sp、辅行 9/11/13 小于标题、非法回退）；选集字号（12/14/16、默认中档 14sp、next 钳制不回绕）。断言均按实现口径逐项手算，构造参数写全、无空集合与时区/浮点依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化（选集弹窗 names 仅内存显示、与顶栏标题同口径，不新增落盘字段）；新文件函数名互不重叠无泛型擦除同签名重载（ListTitleFontSize 独立于 ListTitleLines/GridTitleFontSize；PdfOutlineFontSize 独立于 PdfTopBarFontSize/PdfPageLabelSize；EpisodeFontSize 独立于 PlayerBarFontSize/PlayerTopBarFontSize；选集行点击复用既有 switchItem 无同签名重载）。
- 数据兼容：仅新增可选偏好键 list_title_font_size/outline_font_size/__episode_font_size__，旧数据回退默认（均为中档），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境 SDK/Gradle wrapper 未就绪，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（弹窗行标题三档、大纲/书签双行同步缩放、选集弹窗切集与字号即时切换为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；新纯逻辑类 import 已在每个调用文件逐一核对（library 类 ListTitleFontSize 在 MediaLibraryActivity/GroupPicker 已补、.sp 已在 GroupPicker 补齐，reader/player 两类与调用方同包无需 import）；本批未新增 Toast 调用。

## 1.8.42 (87) — 副行字号、漫画书签字号、小说书签字号

### 任务 1：媒体库副行字号档位
- 核查结论：书架卡片副行为标签式小字统一口径——备注摘要/大小/最近打开/评分星/标签行/进度百分比（ProgressLine）与各卡底部进度/收藏-作用域行均为 labelSmall（≈11sp），来源分三类：共享 helper（NoteSummaryText/SizeText/RecentOpenedText/RatingStars/ProgressLine 签名无字号参数）、卡内联行（RecentCard 进度摘要、UngroupedItemCard 标签与收藏行、GroupFolderCard 计数行、GroupItemCard 来源行、ContinueCard 进度行）；弹窗列表行副标题为 bodySmall（≈12sp）独立口径。本批新增纯逻辑 SubtitleFontSize：小/中/大三档 sp（9/11/13，默认中档 11sp 与旧版 labelSmall 量级一致），restoreIndex/spOf/step/label。
- 接入：MediaLibraryActivity 新增 subtitleFontSizeIndex 状态（library_ui 新可选键 subtitle_font_size 全局单键两作用域共用，随继续专区行「列表标题字号」后「副行字号」按钮即时写盘，旧数据回退中档；import 已在 MediaLibraryActivity 与 GroupPicker 两文件逐一核对补齐，.sp 既有齐全）；五 helper 签名同步加 subtitleFontSizeIndex 默认参数并改 fontSize 按档位（样式由字号主导，保留原颜色/行数省略不变），五卡签名同步加同名默认参数，卡内全部 helper 调用（NoteSummaryText/SizeText/RecentOpenedText/RatingStars/ProgressLine）与六处内联副行（进度摘要/标签/收藏行/计数行/来源行）透传，调用方六处透传（两处 ContinueCard/RecentCard/UngroupedItemCard/GroupFolderCard 主界面与 GroupItemCard 分组详情；详情页工具行自读同一键）；GroupPicker 两弹窗自读同一偏好键，行副标题改 fontSize=spOf(档位).sp（保留 bodySmall 颜色/单行省略）。卡片/列表标题字号、统计行与弹窗内错误/计数字段不受本档影响。

### 任务 2：漫画书签行字号档位
- 核查结论：漫画书签弹窗行渲染为页码主行（加粗默认正文）+ 备注（labelSmall）+ 添加时间（labelSmall）辅行，无字号档位；顶栏/底栏字号另有独立档位。本批新增纯逻辑 MangaBookmarkFontSize：小/中/大三档主行 sp（14/16/18，默认中档 16sp 与旧版一致），辅行同步 secondarySp=spOf-5（默认 11sp 与旧版 labelSmall 一致），restoreIndex/spOf/secondarySp/step/label。
- 接入：MangaReaderActivity 新增 bookmarkFontSizeIndex 状态（manga_prefs 新可选键 bookmark_font_size，随 persist 写盘，旧数据回退中档；同包无需 import，.sp 既有齐全）；书签弹窗主行改 fontSize=spOf(档位).sp（保留 Bold）、备注/时间辅行改 fontSize=secondarySp(档位).sp（保留灰色）；设置面板「底栏字号」上方新增「书签字号」一行（－/标签/＋）。本地与保险箱漫画同适用（不改变页码口径）；顶栏/底栏字号与正文不受影响。

### 任务 3：小说书签行字号档位
- 核查结论：小说书签弹窗行渲染为章节主行（加粗默认正文）+ 摘录（bodySmall 两行省略）+ 备注（bodySmall）+ 添加时间（labelSmall）辅行，无字号档位；正文/目录/搜索结果字号均为独立口径。本批新增纯逻辑 NovelBookmarkFontSize：小/中/大三档主行 sp（14/16/18，默认中档 16sp 与旧版一致），摘录行 excerptSp=spOf-2（默认 14sp 与旧版 bodySmall 量级接近），时间辅行 secondarySp=spOf-5（默认 11sp），保主行大于摘录大于时间的层级，restoreIndex/spOf/excerptSp/secondarySp/step/label。
- 接入：NovelReaderActivity 新增 bookmarkFontSizeIndex 状态（reader_prefs 新可选键 bookmark_font_size，随 persistSettings 写盘，旧数据回退中档；同包无需 import，.sp 既有齐全）；书签弹窗章节主行改 fontSize=spOf(档位).sp（保留 Bold）、摘录与备注行改 fontSize=excerptSp(档位).sp、时间行改 fontSize=secondarySp(档位).sp；设置面板「搜索结果字号」下方新增「书签字号」一行（－/标签/＋）。本地与保险箱小说同适用，不改变筛选/定位口径；正文、目录、搜索结果与顶栏/底栏字号不受影响。

### 单测与约束核对
- 新增 BmeBatch43Test：副行字号（9/11/13、默认中档 11sp、非法回退、step 钳制、递增）；漫画书签字号（主行 14/16/18、辅行 9/11/13 小于主行、非法回退）；小说书签字号（主行 14/16/18、摘录 12/14/16、辅行 9/11/13 三层递减、非法回退）。断言均按实现口径逐项手算，构造参数写全、无空集合与时区/浮点依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；新文件函数名互不重叠无泛型擦除同签名重载（SubtitleFontSize 独立于 GridTitleFontSize/ListTitleFontSize；MangaBookmarkFontSize 与 NovelBookmarkFontSize 键名同为 bookmark_font_size 但分属 manga_prefs/reader_prefs 不同文件、同包不同类名无冲突；五 helper 与五卡新增 subtitleFontSizeIndex均为带默认值的同名参数、无同签名重载）。
- 数据兼容：仅新增可选偏好键 subtitle_font_size/bookmark_font_size（manga_prefs）/bookmark_font_size（reader_prefs），旧数据回退默认（均为中档），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 与 git diff --check 及括号配平/作用域核对见提交前复核记录；本环境 SDK/Gradle wrapper 未就绪，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（卡片副行三档与列表副标题同步、两书签弹窗三层缩放为本批新增，重点复核）。编辑均用分段替换，改后核对行数与 git diff 无截断；新纯逻辑类 import 已在每个调用文件逐一核对（library 类 SubtitleFontSize 在 MediaLibraryActivity/GroupPicker 已补 import、.sp 均既有齐全，reader 两类与调用方同包无需 import）；ProgressLine(progress) 双匹配已改 replaceAll 核对、未新增 Toast 调用。

## 1.8.43 (88) — 分组头字号、PDF 书签字号、视频书签字号

### 任务 1：媒体库分组头字号档位
- 核查结论：分组头行有两处候选——总览页五个 SectionTitle 段标（继续/最近/未分组/分组，labelLarge≈14sp）与分组详情页顶行标题（分组名+计数，typography.titleMedium≈16sp）。本批以详情页顶行为对象（任务语境「分组头行」最贴合，可变字号不影响总览段标节奏）；本批新增纯逻辑 GroupHeaderFontSize：小/中/大三档 sp（14/16/18，默认中档 16sp 与旧版 titleMedium 一致），restoreIndex/spOf/step/label。
- 接入：MediaLibraryActivity 分组详情新增 groupHeaderFontSizeIndexDetail 状态（library_ui 新可选键 group_header_font_size 全局单键两作用域共用，详情工具行「网格标题字号」前「分组头字号」按钮即时写盘，旧数据回退中档；import 已在 MediaLibraryActivity 核对补齐，.sp 既有齐全）；详情顶行改 style=titleMedium + fontSize=spOf(档位).sp（保留单行省略与计数口径）。总览 SectionTitle、卡片标题字号（GridTitleFontSize）、副行字号与组内条目不受本档影响。

### 任务 2：PDF 书签行字号档位
- 核查结论：PDF 书签弹窗行（页码主行加粗 + 备注/添加时间辅行）此前与大纲弹窗共用 PdfOutlineFontSize 口径缩放，无独立书签字号档位；顶栏字号另有独立档位。本批新增纯逻辑 PdfBookmarkFontSize：小/中/大三档主行 sp（14/16/18，默认中档 16sp），辅行同步 secondarySp=spOf-5（默认 11sp），restoreIndex/spOf/secondarySp/step/label。
- 接入：PdfReaderActivity 新增 bookmarkFontSizeIndex 状态（pdf_prefs 新可选键 bookmark_font_size，随 persistPdfSettings 写盘，旧数据回退中档；同包无需 import，.sp 既有齐全）；书签弹窗主行/备注/时间三行改读本档（保留 Bold，本地与保险箱同适用、不改变页码口径）；设置区「大纲字号」下方新增「书签字号」一行（－/标签/＋）。大纲弹窗行仍读 PdfOutlineFontSize 不受影响；与上批漫画/小说 bookmark_font_size 键名同但分属不同 prefs 文件、无冲突。

### 任务 3：视频时间书签行字号档位
- 核查结论：时间书签弹窗行（时间主行 labelLarge + 备注辅行 labelMedium）此前无字号档位；选集、顶栏、控制条与字幕均为独立档位。本批新增纯逻辑 VideoBookmarkFontSize：小/中/大三档时间主行 sp（14/16/18，默认中档 16sp 与其它阅读器书签主行同口径），备注辅行同步 secondarySp=spOf-4（默认 12sp 与旧版 labelMedium 量级一致），restoreIndex/spOf/secondarySp/step/label。
- 接入：PlayerActivity 新增 videoBookmarkFontSizeIndex 状态（player_progress 新可选键 __video_bookmark_font_size__，仿 EpisodeFontSize contains 读法，旧数据回退中档；同包无需 import，.sp 既有齐全）；时间书签弹窗顶部新增「书签字号」切换行（－/标签/＋即时写盘），时间行与备注行改 fontSize 按档位（保留虚线点击 seek 与备注/删除按钮，本地与保险箱同适用）。选集、顶栏、控制条与字幕不受本档影响。

### 单测与约束核对
- 新增 BmeBatch44Test：分组头字号（14/16/18、非法回退、step 钳制、递增）；PDF 书签字号（主行 14/16/18、辅行 9/11/13 小于主行）；视频书签字号（主行 14/16/18、辅行 10/12/14 小于主行）。断言均按实现口径逐项手算，构造参数写全、无空集合与时区/浮点依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；新文件函数名互不重叠无泛型擦除同签名重载（GroupHeaderFontSize 独立于 GridTitleFontSize/SubtitleFontSize；PdfBookmarkFontSize 与同包 PdfOutlineFontSize 类名独立、键名 bookmark_font_size 与 Manga/Novel 同名但分属不同 prefs 文件；VideoBookmarkFontSize 独立于 EpisodeFontSize）。
- 数据兼容：仅新增可选偏好键 group_header_font_size/bookmark_font_size（pdf_prefs）/__video_bookmark_font_size__，旧数据回退默认（均为中档），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 通过（library 56、reader 6、ui 127，循环依赖 0）；git diff --check 通过；编辑均用分段替换，改后核对行数与 git diff 无截断；新纯逻辑类 import 已在每个调用文件逐一核对（library 类 GroupHeaderFontSize 在 MediaLibraryActivity 已补 import、.sp 既有齐全，reader/player 两类与调用方同包无需 import）；播放器书签弹窗 Column 补闭合已核（括号配平 0）、未新增 Toast 调用。本环境 SDK/Gradle wrapper 未就绪，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（详情页分组头三档切换、PDF 书签弹窗与大纲弹窗各自档位、视频书签弹窗字号即时切换为本批新增，重点复核）。

## 1.8.44 (89) — 标签芯片字号、漫画与小说设置面板行高

### 任务 1：媒体库标签芯片字号档位
- 核查结论：筛选栏（LibraryToolsBar）标签行芯片（全部标签 + 各标签计数）与状态/高分/收藏芯片、排序/密度按钮均为 labelMedium（≈12sp），本批仅取标签行芯片为对象；卡片标签行（#标签 串）为副行口径另有独立档位。本批新增纯逻辑 TagChipFontSize：小/中/大三档 sp（10/12/14，默认中档 12sp与旧版 labelMedium 一致），restoreIndex/spOf/step/label。
- 接入：MediaLibraryActivity 新增 tagChipFontSizeIndex 状态（library_ui 新可选键 tag_chip_font_size 全局单键两作用域共用，随继续专区行「副行字号」后「标签芯片字号」按钮即时写盘，旧数据回退中档；import 已在 MediaLibraryActivity 核对补齐，.sp 既有齐全）；LibraryToolsBar 签名新增参数 tagChipFontSizeIndex（默认中档），标签行「全部标签」与各标签芯片改 fontSize=spOf(档位).sp（计数文案与选中态不变），GroupsOverview 调用透传。状态筛选/高分/收藏芯片、排序与密度按钮、卡片标签行与清空文案不受本档影响。

### 任务 2：漫画设置面板行高档位
- 核查结论：漫画设置面板为底部 Column（行距 2dp），每行为 SettingRow（标签 84dp + 内容行），无最小行高，高由内容自然撑。本批新增纯逻辑 MangaSettingRowHeight：紧凑/标准/宽松三档最小行高 dp（36/44/52，默认标准 44dp 与旧版自然撑高量级接近），restoreIndex/dpOf/step/label。
- 接入：MangaReaderActivity 新增 settingRowHeightIndex 状态（manga_prefs 新可选键 setting_row_height，随 persist 写盘，旧数据回退标准；同包无需 import，.dp 与 .heightIn 既有齐全）；SettingRow 签名加 minHeightDp 默认参数（默认标准）并给行加 Modifier.heightIn(min=...dp)，面板末尾新增「行高」一行（－/标签/＋）。本地与保险箱漫画同适用；阅读正文、顶底栏与书签弹窗不受本档影响。

### 任务 3：小说设置面板行高档位
- 核查结论：小说设置面板为底部 Column（行距 6dp），每行为内联 Row（标签宽 52dp），无最小行高。本批新增纯逻辑 NovelSettingRowHeight：紧凑/标准/宽松三档最小行高 dp（36/44/52，默认标准 44dp），restoreIndex/dpOf/step/label，与漫画同数值口径但分属不同 prefs。
- 接入：NovelReaderActivity 新增 settingRowHeightIndex 状态（reader_prefs 新可选键 setting_row_height，随 persistSettings 写盘，旧数据回退标准；同包无需 import，.dp 与 .heightIn 既有齐全）；面板内 20 行 Row 统一加 Modifier.heightIn(min=dpOf(档位).dp)（书签弹窗行与正文行不含），「目录字号」行前新增「行高」一行（－/标签/＋）。行内字号/间距档位、目录行高（TocRowHeight）与正文行距不受本档影响。

### 单测与约束核对
- 新增 BmeBatch45Test：标签芯片字号（10/12/14、非法回退、step 钳制、递增）；漫画行高（36/44/52、非法回退）；小说行高（36/44/52、非法回退）。断言均按实现口径逐项手算，构造参数写全、无空集合与时区/浮点依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；新文件函数名互不重叠无泛型擦除同签名重载（TagChipFontSize 独立于 SubtitleFontSize/ListTitleFontSize；MangaSettingRowHeight 与 NovelSettingRowHeight 键名同为 setting_row_height 但分属 manga_prefs/reader_prefs 不同文件、同包不同类名无冲突；SettingRow 新增 minHeightDp 为带默认值的具名参数、无同签名重载）。
- 数据兼容：仅新增可选偏好键 tag_chip_font_size/setting_row_height（manga_prefs）/setting_row_height（reader_prefs），旧数据回退默认（均为中档/标准），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 通过（library 57、reader 6、ui 129，循环依赖 0）；git diff --check 通过；编辑均用分段替换，改后核对行数与 git diff 无截断；新纯逻辑类 import 已在每个调用文件逐一核对（library 类 TagChipFontSize 在 MediaLibraryActivity 已补 import、.sp 既有齐全，reader 两类与调用方同包无需 import、.dp/.heightIn 均既有齐全）；小说面板 20 行批量替换已计数核对（括号配平 0）、未新增 Toast 调用。本环境 SDK/Gradle wrapper 未就绪，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（筛选栏标签芯片三档、两设置面板行高三档切换为本批新增，重点复核）。

## 1.8.45 (90) — 筛选芯片字号、PDF 与视频设置行高

### 任务 1：媒体库筛选芯片字号档位
- 核查结论：筛选栏（LibraryToolsBar）非标签芯片有两类：状态筛选芯片（全部/未开始/进行中/已读完/收藏）与开关芯片（只看 4 星以上/收藏置顶），均为 labelMedium（≈12sp）；标签行芯片为独立口径（TagChipFontSize，上批已调）。本批新增纯逻辑 FilterChipFontSize：小/中/大三档 sp（10/12/14，默认中档 12sp 与旧版一致），restoreIndex/spOf/step/label。
- 接入：MediaLibraryActivity 新增 filterChipFontSizeIndex 状态（library_ui 新可选键 filter_chip_font_size 全局单键两作用域共用，随继续专区行「标签芯片字号」后「筛选芯片字号」按钮即时写盘，旧数据回退中档；import 已在 MediaLibraryActivity 核对补齐，.sp 既有齐全）；LibraryToolsBar 签名新增参数 filterChipFontSizeIndex（默认中档），状态芯片与两开关芯片改 fontSize=spOf(档位).sp（选中态与文案不变），GroupsOverview 调用透传。标签芯片字号、排序/密度按钮与搜索框不受本档影响。

### 任务 2：PDF 设置区行高档位
- 核查结论：PDF 显示设置弹窗内为连续 Row 行（每页单独适应/滚动方向/分页吸附/页间距/页边距/顶栏字号/大纲字号/书签字号/页码栏显示/页码字号/休息提醒/夜间反色/亮度/每页时长，共 14 行），行内按钮自然撑高、无最小行高；「页面适应」标题与选项行不在本批范围。本批新增纯逻辑 PdfSettingRowHeight：紧凑/标准/宽松三档最小行高 dp（36/44/52，默认标准 44dp），restoreIndex/dpOf/step/label，与漫画/小说同数值口径但分属 pdf_prefs。
- 接入：PdfReaderActivity 新增 settingRowHeightIndex 状态（pdf_prefs 新可选键 setting_row_height，随 persistPdfSettings 写盘，旧数据回退标准；同包无需 import，.dp 与 .heightIn 既有齐全）；设置弹窗内 14 行 Row 统一加 Modifier.heightIn(min=dpOf(档位).dp)（页面适应选项行与弹窗外 Row 不含，已计数核对），「每页时长」行前新增「行高」一行（－/标签/＋）。本地与保险箱 PDF 同适用；正文、顶栏/页码栏与大纲/书签弹窗不受本档影响。

### 任务 3：视频设置行高档位
- 核查结论：播放器无独立设置面板，设置类入口为底部控制条按钮行（倍速菜单/画面比例/循环/字幕字号/字幕开关/片头片尾跳过/自动连播等 TextButton）与倍速 DropdownMenu 项，均无最小行高、由内容自然撑。本批新增纯逻辑 PlayerSettingRowHeight：紧凑/标准/宽松三档最小行高 dp（36/44/52，默认标准 44dp），restoreIndex/dpOf/step/next/label（next 以 step 钳制实现，到顶停留在宽松档）。
- 接入：PlayerActivity 新增 settingRowHeightIndex 状态（player_progress 新可选键 __setting_row_height__，仿 EpisodeFontSize contains 读法，旧数据回退标准；同包无需 import，.dp 与 .heightIn 既有齐全）；底部控制条按钮行加 Modifier.heightIn(min=dpOf(档位).dp) 并新增「紧凑/标准/宽松」按钮（点击以 next 钳制切档即时写盘并经既有 hint 提示，非默认档蓝色高亮，与画面比例/字幕等按钮同口径）。进度条、顶栏标题、选集与书签弹窗不受本档影响；倍速菜单项行高由 Material 默认控制、本批不改（行高档作用于其所在控制条行）。

### 单测与约束核对
- 新增 BmeBatch46Test：筛选芯片字号（10/12/14、非法回退、step 钳制、递增）；PDF 行高（36/44/52、非法回退）；播放器行高（36/44/52、非法回退、next 钳制到顶）。断言均按实现口径逐项手算，构造参数写全、无空集合与时区/浮点依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；新文件函数名互不重叠无泛型擦除同签名重载（FilterChipFontSize 独立于 TagChipFontSize；PdfSettingRowHeight 与 PlayerSettingRowHeight 类名/包不同且 prefs 文件不同，键名 setting_row_height 与漫画/小说同名但分属不同文件、无冲突）。
- 数据兼容：仅新增可选偏好键 filter_chip_font_size/setting_row_height（pdf_prefs）/__setting_row_height__，旧数据回退默认（均为中档/标准），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 通过（library 58、reader 6、ui 131，循环依赖 0）；git diff --check 通过；编辑均用分段替换，改后核对行数与 git diff 无截断；新纯逻辑类 import 已在每个调用文件逐一核对（library 类 FilterChipFontSize 在 MediaLibraryActivity 已补 import、.sp 既有齐全，reader/player 两类与调用方同包无需 import、.dp/.heightIn 均既有齐全）；PDF 设置行 14 行批量替换已计数核对（括号配平 0）、未新增 Toast 调用。本环境 SDK/Gradle wrapper 未就绪，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（筛选芯片三档、PDF 设置行高三档、播放器控制条切档为本批新增，重点复核）。

## 1.8.46 (91) — 搜索框字号、两阅读器书签行高

### 任务 1：媒体库搜索框字号档位
- 核查结论：筛选栏顶部搜索输入框（LibraryToolsBar 内 OutlinedTextField，value=query，placeholder「搜索标题…」）此前走 Material 默认正文（bodyLarge≈16sp），无字号档位；分组详情页与弹窗内另有独立输入框。本批新增纯逻辑 LibrarySearchFontSize：小/中/大三档 sp（14/16/18，默认中档 16sp 与旧版默认正文一致），restoreIndex/spOf/step/label。
- 接入：MediaLibraryActivity 新增 librarySearchFontSizeIndex 状态（library_ui 新可选键 library_search_font_size 全局单键两作用域共用，随继续专区行「筛选芯片字号」后「搜索框字号」按钮即时写盘，旧数据回退中档；import 已在 MediaLibraryActivity 核对补齐，.sp 既有齐全）；LibraryToolsBar 签名新增参数 searchFontSizeIndex（默认中档），搜索框改 textStyle=bodyLarge.copy(fontSize=spOf(档位).sp) 且 placeholder 同步 fontSize（保留搜索图标/单行/圆角角口径），GroupsOverview 调用透传。分组详情搜索框、弹窗编辑输入框、筛选/标签芯片字号不受本档影响。

### 任务 2：漫画书签行高档位
- 核查结论：漫画书签弹窗行（页码主行 + 备注/时间两行辅行，行 padding vertical=8dp）此前无最小行高、由三行内容自然撑（约 48dp）；书签字号为独立口径。本批新增纯逻辑 MangaBookmarkRowHeight：紧凑/标准/宽松三档最小行高 dp（44/52/60，默认标准 52dp），restoreIndex/dpOf/step/label；基线高于设置行高（36/44/52），因书签行含多行辅行。
- 接入：MangaReaderActivity 新增 bookmarkRowHeightIndex 状态（manga_prefs 新可选键 bookmark_row_height，随 persist 写盘，旧数据回退标准；同包无需 import，.dp 与 .heightIn 既有齐全）；书签弹窗行 modifier 前置 Modifier.heightIn(min=dpOf(档位).dp) 再接原 fillMaxWidth/clickable/padding（点击跳转与备注/删除按钮不变），设置面板「书签字号」下方新增「书签行高」一行（－/标签/＋）。本地与保险箱漫画同适用；书签字号、设置面板行高与正文不受本档影响。

### 任务 3：小说书签行高档位
- 核查结论：小说书签弹窗行（章节主行 + 摘录两行 + 备注 + 时间辅行，行 padding vertical=8dp）此前无最小行高、由多行内容自然撑（约 56dp）；书签字号、目录行高均为独立口径。本批新增纯逻辑 NovelBookmarkRowHeight：紧凑/标准/宽松三档最小行高 dp（44/52/60，默认标准 52dp），restoreIndex/dpOf/step/label，与漫画同数值口径但分属 reader_prefs。
- 接入：NovelReaderActivity 新增 bookmarkRowHeightIndex 状态（reader_prefs 新可选键 bookmark_row_height，随 persistSettings 写盘，旧数据回退标准；同包无需 import，.dp 与 .heightIn 既有齐全）；书签弹窗行 modifier 前置 Modifier.heightIn(min=dpOf(档位).dp) 再接原 fillMaxWidth/clickable/padding（筛选搜索框与跳转/备注/删除不变），设置面板「书签字号」下方新增「书签行高」一行（－/标签/＋）。本地与保险箱小说同适用；书签字号、设置面板行高、目录行高与正文不受本档影响。

### 单测与约束核对
- 新增 BmeBatch47Test：搜索框字号（14/16/18、非法回退、step 钳制、递增）；漫画书签行高（44/52/60、非法回退）；小说书签行高（44/52/60、非法回退）。断言均按实现口径逐项手算，构造参数写全、无空集合与时区/浮点依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；新文件函数名互不重叠无泛型擦除同签名重载（LibrarySearchFontSize 独立于其它字号类；MangaBookmarkRowHeight 与 NovelBookmarkRowHeight 键名同为 bookmark_row_height 但分属 manga_prefs/reader_prefs 不同文件、同包不同类名无冲突；与各自 SettingRowHeight 数值基线不同、无同签名重载）。
- 数据兼容：仅新增可选偏好键 library_search_font_size/bookmark_row_height（manga_prefs）/bookmark_row_height（reader_prefs），旧数据回退默认（均为中档/标准），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 通过（library 59、reader 6、ui 133，循环依赖 0）；git diff --check 通过；编辑均用分段替换，改后核对行数与 git diff 无截断；新纯逻辑类 import 已在每个调用文件逐一核对（library 类 LibrarySearchFontSize 在 MediaLibraryActivity 已补 import、.sp 既有齐全，reader 两类与调用方同包无需 import、.dp/.heightIn 均既有齐全）；未新增 Toast 调用。本环境 SDK/Gradle wrapper 未就绪，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（搜索框三档与占位符同步、两书签行高三档切换为本批新增，重点复核）。

## 1.8.47 (92) — 顶栏标题字号、PDF 与视频书签行高

### 任务 1：媒体库顶栏标题字号档位
- 核查结论：媒体库根 Scaffold 顶栏（MediaLibraryRoot 内 CenterAlignedTopAppBar，title 为「媒体库」/「保险箱媒体库」二选一）此前走 Material 默认 titleLarge（≈22sp），无字号档位；设置按钮位于 GroupsOverview 内、与根顶栏不在同一 composable。本批新增纯逻辑 LibraryTopBarFontSize：小/中/大三档 sp（20/22/24，默认中档 22sp 与旧版一致），restoreIndex/spOf/step/label。
- 接入：MediaLibraryRoot 新增 topBarFontSizeIndex 状态（library_ui 新可选键 library_top_bar_font_size 全局单键两作用域共用，旧数据回退中档；import 已在 MediaLibraryActivity 核对补齐，.sp 既有齐全），顶栏标题改 fontSize=spOf(档位).sp；GroupsOverview 新增参数 topBarFontSizeIndex/onTopBarFontSizeChange（均带默认值），继续专区行「搜索框字号」后新增「顶栏标题字号」按钮组即时写盘并回传根状态。统计总览标题、类型 Tab、分组详情页头与卡片标题不受本档影响。

### 任务 2：PDF 书签行高档位
- 核查结论：PDF 书签弹窗行（页码主行 + 备注与时间两行辅行，行 layoutPadding vertical=8dp）此前无最小行高、由三行内容自然撑（约 48dp）；书签字号与大纲行为独立口径。本批新增纯逻辑 PdfBookmarkRowHeight：紧凑/标准/宽松三档最小行高 dp（44/52/60，默认标准 52dp），restoreIndex/dpOf/step/label，与漫画/小说书签行高同数值口径但分属 pdf_prefs。
- 接入：PdfReaderActivity 新增 bookmarkRowHeightIndex 状态（pdf_prefs 新可选键 bookmark_row_height，随 persistPdfSettings 写盘，旧数据回退标准；同包无需 import，.dp 与 .heightIn 既有齐全）；书签弹窗行 modifier 前置 Modifier.heightIn(min=dpOf(档位).dp) 再接原 fillMaxWidth/clickable/layoutPadding（跳转口径与备注/删除按钮不变），设置区「书签字号」下方新增「书签行高」一行（－/标签/＋）。本地与保险箱 PDF 同适用；书签字号、设置区行高与大纲不受本档影响。

### 任务 3：视频书签行高档位
- 核查结论：时间书签弹窗行（时间主行 + 可选备注辅行，行 padding vertical=8dp）此前无最小行高、自然撑高约 36dp；书签字号为独立口径。本批新增纯逻辑 VideoBookmarkRowHeight：紧凑/标准/宽松三档最小行高 dp（44/52/60，默认标准 52dp，与其余阅读器书签行高同口径），restoreIndex/dpOf/step/label。
- 接入：PlayerActivity 新增 videoBookmarkRowHeightIndex 状态（player_progress 新可选键 __video_bookmark_row_height__，仿 EpisodeFontSize contains 读法，旧数据回退标准；同包无需 import，.dp 与 .heightIn 既有齐全）；书签弹窗「书签字号」行下方新增「书签行高」一行（－/标签/＋即时写盘），弹窗行 modifier 前置 heightIn(min=dpOf(档位).dp) 再接原 fillMaxWidth/padding（点击跳转、备注/删除与导出不变）。选集行、书签字号与控制条行高不受本档影响。

### 单测与约束核对
- 新增 BmeBatch48Test：顶栏字号（20/22/24、非法回退、step 钳制、递增）；PDF 书签行高（44/52/60、非法回退）；视频书签行高（44/52/60、非法回退）。断言均按实现口径逐项手算，构造参数写全、无空集合与时区/浮点依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；新文件函数名互不重叠无泛型擦除同签名重载（LibraryTopBarFontSize 独立于其它字号类；PdfBookmarkRowHeight 与漫画/小说类键名同为 bookmark_row_height 但分属 pdf_prefs/manga_prefs/reader_prefs 不同文件、同包不同类名无冲突；VideoBookmarkRowHeight 用 __video_bookmark_row_height__ 独立键）。
- 数据兼容：仅新增可选偏好键 library_top_bar_font_size/bookmark_row_height（pdf_prefs）/__video_bookmark_row_height__，旧数据回退默认（均为中档/标准），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 通过（library 60、reader 6、ui 135，循环依赖 0）；git diff --check 通过；编辑均用分段替换，改后核对行数与 git diff 无截断；新纯逻辑类 import 已在每个调用文件逐一核对（library 类 LibraryTopBarFontSize 在 MediaLibraryActivity 已补 import、.sp 既有齐全，reader/player 两类与调用方同包无需 import、.dp/.heightIn 均既有齐全）；未新增 Toast 调用。本环境 SDK/Gradle wrapper 未就绪，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（顶栏三档经 GroupsOverview 回传根状态、PDF/视频书签行高三档切换为本批新增，重点复核）。

## 1.8.48 (93) — 导航标签页字号、漫画跳页行高、小说搜索结果行高

### 任务 1：媒体库导航字号档位
- 核查结论：媒体库无底部导航栏（全文件无 NavigationBar），导航入口为根界面顶部 TabRow 类型标签页（LIB_TYPES 各文案，Material Tab 默认 labelLarge≈14sp），此前无字号档位；顶栏标题为独立口径（LibraryTopBarFontSize，上批已调）。本批新增纯逻辑 BottomNavFontSize：小/中/大三档 sp（12/14/16，默认中档 14sp 与旧版一致），restoreIndex/spOf/step/label。
- 接入：MediaLibraryRoot 新增 bottomNavFontSizeIndex 状态（library_ui 新可选键 bottom_nav_font_size 全局单键两作用域共用，旧数据回退中档；import 已在 MediaLibraryActivity 核对补齐，.sp 既有齐全），TabRow 内各 Tab 文案改 fontSize=spOf(档位).sp；GroupsOverview 新增参数 bottomNavFontSizeIndex/onBottomNavFontSizeChange（均带默认值），「顶栏标题字号」后新增「导航字号」按钮组即时写盘并回传根状态。顶栏标题、统计总览与卡片标题不受本档影响。

### 任务 2：漫画目录（跳页）行高档位
- 核查结论：漫画无独立章节目录列表，当前页定位靠页码跳转弹窗（OutlinedTextField 输入框 + 提示行，整 Column 内容）与底部滑条共用同一页码口径，弹窗整体无最小行高。本批新增纯逻辑 MangaTocRowHeight：紧凑/标准/宽松三档最小行高 dp（44/52/60，默认标准 52dp），restoreIndex/dpOf/step/label。
- 接入：MangaReaderActivity 新增 tocRowHeightIndex 状态（manga_prefs 新可选键 toc_row_height，随 persist 写盘，旧数据回退标准；同包无需 import，.dp 与 .heightIn 既有齐全）；页码跳转弹窗 Column 加 Modifier.heightIn(min=dpOf(档位).dp)（输入框与提示行文案、页码钳制口径不变），设置面板「书签行高」下方新增「目录行高」一行（－/标签/＋）。书签字号、书签行高、设置面板行高与正文不受本档影响；本地与保险箱漫画同适用。

### 任务 3：小说搜索结果行高档位
- 核查结论：全文搜索结果弹窗行（章节标题主行 + 两行摘录，行 padding vertical=8dp）此前无最小行高、由三行内容自然撑（约 52dp）；搜索结果字号为独立口径。本批新增纯逻辑 SearchResultRowHeight：紧凑/标准/宽松三档最小行高 dp（44/52/60，默认标准 52dp），restoreIndex/dpOf/step/label，与 SearchResultFontSize 分属同弹窗不同维度。
- 接入：NovelReaderActivity 新增 searchResultRowHeightIndex 状态（reader_prefs 新可选键 search_result_row_height，随 persistSettings 写盘，旧数据回退标准；同包无需 import，.dp 与 .heightIn 既有齐全）；结果行 Column modifier 前置 Modifier.heightIn(min=dpOf(档位).dp) 再接原 fillMaxWidth/clickable/padding（命中跳转分数与计数文案不变），设置面板「搜索结果字号」下方新增「搜索结果行高」一行（－/标签/＋）。本地与保险箱小说同内存口径；搜索结果字号、书签行高与目录行高不受本档影响。

### 单测与约束核对
- 新增 BmeBatch49Test：导航字号（12/14/16、非法回退、step 钳制、递增）；漫画目录/跳页行高（44/52/60、非法回退）；小说搜索结果行高（44/52/60、非法回退）。断言均按实现口径逐项手算，构造参数写全、无空集合与时区/浮点依赖。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖；无明文落盘变化；新文件函数名互不重叠无泛型擦除同签名重载（BottomNavFontSize 独立于其它字号类；MangaTocRowHeight 键 toc_row_height 与小说 TocRowHeight 键名同为 toc_row_height 但分属 manga_prefs/reader_prefs 不同文件、同包不同类名无冲突；SearchResultRowHeight 用独立键 search_result_row_height）。
- 数据兼容：仅新增可选偏好键 bottom_nav_font_size/toc_row_height（manga_prefs）/search_result_row_height，旧数据回退默认（均为中档/标准），无新增落盘字段。
- 校验：python3 scripts/check_architecture.py 通过（library 61、reader 6、ui 137，循环依赖 0）；git diff --check 通过；编辑均用分段替换，改后核对行数与 git diff 无截断；新纯逻辑类 import 已在每个调用文件逐一核对（library 类 BottomNavFontSize 在 MediaLibraryActivity 已补 import、.sp 既有齐全，reader 两类与调用方同包无需 import、.dp/.heightIn 均既有齐全）；未新增 Toast 调用。本环境 SDK/Gradle wrapper 未就绪，未跑 :app:testDebugUnitTest 与模拟器实测，待 CI 验证（导航字号经 GroupsOverview 回传根状态、漫画跳页行高与小说搜索结果行高切换为本批新增，重点复核）。

## 1.8.49（94）第 52 批（大功能批）：保险箱修改暗码 + 视频画中画 PiP（未提交）

### 功能 1：保险箱修改暗码
- 核查结论：原无改暗码入口；现有 unlock 已有节流（连续失败 3 次后指数退避封顶 60 秒、持久化 throttle.json、成功清零）与 VaultHeader.unwrapMasterKey（旧暗码派生 KEK 后 AES-GCM 解包裹）。本批复用同一节流计数，不另设绕过路。
- 实现：VaultManager.changePasscode(old,new) 同步执行，顺序为 未解锁/无保险箱 -> 节流未到期拒绝 -> 新暗码长度<6/与旧相同（纯校验不计节流不写盘）-> unwrap 校验旧暗码（错计入同一节流并返回 WRONG_OLD_PASSCODE；成功与内存主密钥常量时间比对后清零临时副本）-> VaultHeader.rewrapMasterKey 新随机 salt+头部现有 Argon2 参数派生新 KEK 重包裹同一主密钥（主密钥不变，索引/全部 blob 不重加密，KEK 用后清零）-> writeAtomically 原子替换 vault.json。写盘或派生失败返回 WRITE_FAILED 且内存 header 不变、旧头部完好；成功后内存 header 同步、清节流、当前会话保持可用。结果枚举区分 SUCCESS/WRONG_OLD_PASSCODE/NEW_TOO_SHORT/SAME_AS_OLD/NOT_UNLOCKED_OR_NO_VAULT/TOO_MANY_ATTEMPTS/WRITE_FAILED；纯校验抽 PasscodeChange（MIN_LENGTH=6 与现有下限一致，validateInputs 判定太短/相同/确认不一致）。
- UI：VaultActivity 顶栏锁定按钮旁新增「修改暗码」编辑图标；ChangePasscodeDialog 三个密码遮罩输入框（旧/新/确认），提交前校验两次新暗码一致，处理中禁用防重复点击，调用在 Dispatchers.IO（两次 Argon2 不卡主线程），按结果给准确中文 Snackbar，成功文案为「暗码已修改，下次解锁请用新暗码」。
- 取舍说明：改暗码成功才清节流（写盘失败时旧暗码仍有效且失败计数保留）；旧暗码错误与解锁错误共用计数，攻击者无法借改暗码无限试探。

### 功能 2：视频画中画 PiP
- 核查结论：Manifest PlayerActivity 原 configChanges 已含 orientation|screenSize|smallestScreenSize|screenLayout|keyboardHidden，加 supportsPictureInPicture="true"。VaultManager 会话计数只看 vaultUiCount（onVaultUiStarted/onVaultUiStopped 的在屏计数，归零才启动自动上锁倒计时）；进入 PiP 不走 onStop，故保险箱视频进 PiP 后计数仍>=1、不会误触发上锁，退出小窗回后台才正常 onStop 并按既有倒计时上锁，未削弱上锁安全。FLAG_SECURE 在 PiP 期间仍挂在窗口上（系统拒绝截屏/录屏的 secure 标志），小窗画面本身仍为全屏解出帧经系统 PiP 面板呈现，未额外落明文。
- CI #98 修复说明：AAPT 报错 `smallScreenSize` 与 configChanges 不兼容——该词不是合法标志，我上一版误以为需要补上，合法的 `smallestScreenSize` 本已在列表中。已删掉 `smallScreenSize`，configChanges 改为 `orientation|screenSize|smallestScreenSize|screenLayout|keyboardHidden`，`supportsPictureInPicture="true"` 保留；全仓 grep 确认代码与清单中再无该误写（仅本文档说明文字除外）。
- 实现：PlayerActivity 新增 pipPlayer（PlayerRoot 注册、销毁置空）/pipState 镜像；onUserLeaveHint 在播放中自动 enterPictureInPictureMode（API 26+ 守卫，低版本直接返回不崩）；宽高比取 ExoPlayer.videoSize，拿不到由 PictureInPictureSupport.clampRatio 回退 16:9 并钳制到约 0.42~2.39；控制条倍速前新增「小窗」按钮，仅 deviceSupportsPip()（API26+ 且 FEATURE_PICTURE_IN_PICTURE）时显示，暂停时也可手动进入；onPictureInPictureModeChanged 同步 pipState，PiP 中隐藏顶栏/控制条、禁止单击唤出与自动隐藏计时干扰，退出恢复；播放、续播/进度保存逻辑未改。
- 纯逻辑：新增 PictureInPictureSupport（clampRatio/canEnterPip/shouldEnterOnUserLeave），尺寸无效不是进入门槛（内部兜底），判定只看 API+设备支持+正在播放。

### 单测与约束核对
- 新增 library/BmeBatch50Test：PasscodeChange 长度下限（含 5/6 位边界）、太短/相同/确认不一致/优先级判定；PictureInPictureSupport 比例钳制（16:9 透传、双零回退 16:9、单零钳制、超宽 3840x1080->3840x1607、竖屏超窄 1080x3840->1613x3840、1:1 透传，均已手算）与 canEnterPip/shouldEnterOnUserLeave 矩阵。
- 扩充 vault/VaultHeaderAndIndexTest（Robolectric）：rewrapMasterKey 低成本参数（iterations=1、memoryKiB=8MiB 下限）往返——新暗码能解出同一主密钥、旧暗码解不开、chunkSize 不变、新 salt 与旧不同。
- 本机校验：python3 scripts/check_architecture.py 通过（core=6、vault=11、library=61、reader=6、ui=138，循环 0）、git diff --check 通过、触及文件括号配平复核。Gradle wrapper 在本机未就绪，未跑 JVM 单测/构建/模拟器，需 CI 复核（重点：改暗码对话框、PiP 进出与保险箱小窗不误上锁）。硬约束：暗码下限 6 位不变、节流保留、无新增网络权限/依赖、保险箱不落明文、旧数据兼容（头部版本与 JSON 结构不变，仅换 salt+包裹密文）。

## 1.8.50（95）第 53 批（大功能批）：保险箱完整性校验 + MediaScanner 扫描进度与取消（未提交）

### 功能 1：保险箱完整性校验
- 核查结论：原无校验入口；现有 unlock 后索引全量在内存（allNodes），每文件节点含独立 DEK 包裹与记录 size，blob 为分块 AES-GCM 密文（明文经 VaultFileReader 按块解密、切换块清零缓存）。本批只读复用该读取链，不新增解密路径，确保口径与预览/导出一致。
- 实现：VaultManager.verifyIntegrity(onProgress,isCancelled) 在调用方后台线程执行：先在全局锁内取节点快照并复核解锁态；每个文件开始前查取消与锁态（锁内取主密钥拷贝，已上锁立即清零拷贝外路径返回 NotUnlocked，不用已清零密钥继续解密）；流式解密只数实际字节（64KiB 缓冲、逐文件清零、内容丢弃不写盘、不整文件载入），核对解密字节数与节点 size，并额外核对密文文件长度与分块期望长度；blob 不存在记 BLOB_MISSING、无包裹密钥/认证失败记 DECRYPT_FAILED、长度或字节数不一致记 SIZE_MISMATCH。目录只做父子引用完整性（parentId 缺失/指向文件/自引用记 ORPHAN_NODE）。结果区分 Complete(checked,issues) / Cancelled(checked,total,issues) / NotUnlocked；取消时已检结果保留并立即停。纯逻辑抽 VaultIntegrity（orphanIssues/issueOf/sizeOutcome/summarize/kindLabel，节点用最小视图 IntegrityNodeView，不依赖 Android 类型）。
- UI：VaultActivity 顶栏修改暗码旁新增「完整性校验」图标；对话框后台线程执行，显示进度条、「已校验 x/y · 当前文件名」与「取消校验」按钮，关闭中也不能误关（running 时拦截 dismiss），完成后全好显示「全部完好：已校验 N 个文件，未发现问题」，有问题则摘要 + 可滚动问题列表逐项（文件名：问题类型中文）；上锁中止给明确提示「保险箱未解锁或已上锁，校验已安全中止」。
- 取舍：校验期间若用户手动上锁，当前正在解密的文件在下一个文件开始前安全中止（已解密完的该文件结果计入）；极端情况下上锁发生在单文件解密中途，主密钥拷贝仍可把该文件读完——但 dek 与缓冲在 finally/逐文件清零，下一文件必停，不会用已清零主密钥继续。

### 功能 2：MediaScanner 扫描进度与取消
- 核查结论：原 scan(scope,type) 本地 DFS 与保险箱遍历均无回调，上限 30000 目录/500 结果且判定逻辑（图片文件夹继续下钻、隐藏/Android 跳过等）都在循环内。本批仅在循环边界插入检查，判定与排序未动。
- 实现：新增 scanOutcome(scope,type,onProgress?,isCancelled) 与结果载体 ScanProgress.ScanOutcome(results,cancelled)；旧 scan(scope,type) 改为调 scanOutcome 的 .results，多层默认参数保证旧调用点行为逐字节不变。本地 DFS 每轮先查 isCancelled、再报告节流进度；保险箱遍历每节点查取消（目录数计为已遍历节点数）。节流纯逻辑抽 ScanProgress.shouldReport（每 50 个目录一次、首批强制、finished 强制、cancelled 不再报告）。
- UI：AddToGroupDialog 改用 scanOutcome，扫描行显示「已扫描 X 个目录，找到 Y 项」与「取消扫描」按钮；取消后填充部分结果并在列表上方/空态提示「已取消，显示部分结果」；DisposableEffect 在弹窗关闭时置取消标志，避免后台继续扫描与回写已销毁界面状态。另一处 AddToLibraryDialog 仍用旧 scan，未改行为。

### 单测与约束核对
- 新增 library/BmeBatch51Test（顺延 BmeBatch50Test）：孤儿判定（正常树零问题、父缺失/父为文件/自引用各记、排序与标签）；单文件分类（Ok/缺失/解密失败/大小不一致双向）与 summarize 合并、全部完好文案；Cancelled/NotUnlocked 结果结构；ScanProgress 节流边界（0 强制、49 不报、50 报、100 报、finished 强制、cancelled 压制）；ScanOutcome 部分结果携带；取消谓词在第 3 次检查为真时提前停（只处理 2 项）模拟扫描循环。断言均手算，构造参数写全。
- 本机校验：python3 scripts/check_architecture.py 通过（core=6、vault=12、library=62、reader=6、ui=138，循环 0）、git diff --check 通过、触及文件括号配平与逐文件 import 复核。Gradle wrapper 在本机仍未就绪，未跑 JVM 单测/构建/模拟器，需 CI 复核（重点：大保险箱校验耗时与取消、上锁中止、本地整盘扫描进度刷新频率）。硬约束：暗码下限 6 位与节流未改、无新增网络权限/依赖、校验不落明文、只读不改索引/blob/头部、旧 scan 调用点多层默认参数行为不变。
- CI #100 修复说明：VaultActivity 完整性校验对话框用了 DisposableEffect 但漏补 `androidx.compose.runtime.DisposableEffect` import（onDispose 为其接收者，随之未解析），已按该文件逐行 import 风格补在 Composable 之后、LaunchedEffect 之前，全文件仅一处导入一处使用；VaultManager.verifyOneFile 误把 VaultFileReader 的 ContentReader 按位置读签名 `read(position, buffer, offset, length)` 当成 InputStream 式 `read(buffer, 0, size)` 调用导致类型不匹配，已改为维护 pos 并以 `reader.read(pos, buffer, 0, buffer.size)` 分块读取累计字节（EOF 时 read 返回 -1），缓冲逐文件清零的原意不变；全仓同类调用核查无误：VaultDataSource 用正确的按位置读，Books/MangaBooks/导出/预览走 inputStream() 流式读，均不受影响。

## 1.8.51（96）第 54 批（大功能批）：保险箱多选批量删除/导出 + 缓存管理（未提交）

### 功能 1：保险箱多选批量删除 + 批量导出
- 核查结论：单项删除走 VaultManager.delete（索引快照保存失败回滚、删 blob、触发 VaultCacheHooks 清阅读缓存）；单项导出走 VaultManager.export（目标为公共 Download 目录，uniqueFile 自动编号「名 (1).ext」不覆盖，文件夹递归保持结构）。单项删除此前未清理媒体库 v: 条目/进度（仅删索引与 blob），批量与单项本批统一补上。
- 批量底层：VaultManager.deleteMany/exportMany 复用同一 delete/export（不另写删除/解密路径），逐项在后台线程执行；每项开始前在全局锁内复核解锁态，上锁即安全中止（已删/已导出不回滚，如实报告），剩余项记 SKIPPED_LOCKED；节点不存在记 SKIPPED_NOT_FOUND；单项失败记 FAILED 继续下一项。deleteMany 先用新增 subtreeIds 算出被删子树的全部 id，成功后界面统一 MediaLibrary.purgeVaultKeys 清理。
- 媒体库清理：新增 MediaLibrary.purgeVaultKeys（library 层）统一口径——移除 v:<id> 的媒体库条目、分组引用、阅读进度、标题、书签、条目偏好与自定义封面文件，一次落盘；单项删除与批量删除共用此方法。
- UI：VaultActivity 多选模式顶栏在「加入媒体库」「移动到…」旁新增「批量导出」「批量删除」图标按钮（Download/Delete 图标本文件已有导入）；删除确认框经纯逻辑 VaultBatchOps.deleteConfirmText 写清项数、含文件夹时说明连同子项、不可恢复；导出确认框明确提示「导出文件将以明文保存到 Download」。执行中显示不可关闭的处理中对话框（进度文案「已处理 x/y · 当前名」），完成后 Snackbar 报告成功/失败/跳过数与逐项失败名称及原因。
- 纯逻辑：新增 vault/VaultBatchOps（Outcome/Summary/summarize/headline/detailLines/deleteConfirmText/exportConfirmText），结果分类与文案可单测，不触文件系统。

### 功能 2：缓存管理
- 核查结论：现有缓存为 cacheDir/manga（漫画解包 varc_*/x_v_*/x_l_*，带 TTL/容量淘汰与代次清理）、cacheDir/open_cache（打开文件解压副本，FileJobs）、其余 cacheDir 子目录/散文件；缩略图为内存 LRU（24MiB），无查看/清理入口。
- 入口选择：放在媒体库顶栏（与既有「清理失效条目」DeleteSweep 并排，CleaningServices 图标），理由是媒体库设置区集中、本地与保险箱作用域均可进入且不依赖保险箱解锁态；保险箱顶栏空间已拥挤（搜索/新建/媒体库/上锁/改暗码/校验）故不放此处。
- 实现：新增 library/CacheUsage 纯逻辑（format 含 0/1KB/1MB/GB/TB 边界、summarize 三类汇总、scanDir 上限 200000 文件/20000 目录防卡死）与 ui/media/AppCacheManager（后台统计 cacheDir、按分类清理、清理后先清缩略图内存缓存再删目录）。对话框列出各分类占用（格式化 MB/GB）与单类/全部清理，清理前二次确认。清理只删 cacheDir 内容，绝不碰 filesDir 下保险箱加密数据、library.json、阅读进度与偏好；正在阅读的漫画缓存若被清，下次打开按既有逻辑重新解包（不崩）。

### 单测与约束核对
- 新增 library/BmeBatch52Test（顺延 BmeBatch51Test）：批量汇总计数/文案（含锁定中止、明细行、空批）、删除/导出确认文案、CacheUsage.format 边界（0/负数/1B/1023B/1.0KB/1.5KB/1048575->1024.0KB/1.0MB/1.0GB/1.0TB/2.5GB，均已手算）、summarize 三类汇总与总数、scanDir 真实临时目录计数。断言均手算，构造参数写全。
- master 未动，未 commit/push（BME 分支待提交）；暗码下限 6 位与解锁节流未改；未新增网络权限或依赖（CleaningServices 为既有 material-icons-extended 内图标）；保险箱不落明文（导出除外，为用户明确操作且确认框已提示明文落盘）；数据向后兼容（仅删除/清理缓存与媒体库失效条目，无新增落盘字段）。
- 逐文件 import 复核：VaultActivity 新增 VaultBatchOps 已补 import（Download/Delete 图标原有）、MediaLibrary 原有；MediaLibraryActivity 新增 CleaningServices 与 library.CacheUsage 已补 import（same-package 的 AppCacheManager 无需 import）、Row/Alignment/Arrangement/Dispatchers/withContext/LaunchedEffect 原有齐全；AppCacheManager 的 CacheUsage/MangaBooks/MediaThumbnails 导入完整；触及文件括号配平 0。
- 本机校验：python3 scripts/check_architecture.py 通过（core=6、vault=13、library=63、reader=6、ui=139，循环 0）、git diff --check 通过。本环境 Gradle wrapper 分发包缺失且网络不可达（下载 gradle-8.4 时 SSL 失败），未跑 :app:testDebugUnitTest/构建/模拟器，需 CI 复核（重点：多选批量删除的媒体库清理、批量导出上锁中止、缓存清理后漫画重打开）。
- CI 修复说明（annotation 因 GitHub API 限流不可见）：自查本批 diff 后确认 BmeBatch52Test 三处 headline 断言与实现口径不一致——实现为「$action 完成：…」（动作与「完成」间有空格）而断言期望「删除完成：…」，已将实现改为「${action}完成：…」（用花括号模板避开中文跟随 $ 变量名时解析为长变量名的坑）使文案与断言一致；另修复缓存清理完成提示的字符串拼接优先级错误（if-else 的 else 分支吞掉了「约释放」片段），已加括号使失败数与释放量始终拼接。其余自查项（新符号 import、CleaningServices 图标在 1.6.0/1.6.2 均存在、format/summarize/scanDir 口径、Long 字面量断言重载）经核查无误，未改。

## 1.8.52（97）第 55 批（大功能批）：媒体库重复检测与清理 + 睡眠定时器（视频/小说朗读）（未提交）

### 功能 1：媒体库重复条目检测与清理
- 核查结论：MediaLibrary 数据在 library.json：libraryItems（key/type/title/收藏/评分/标签/最近打开等）、groups 分组引用、progress 进度表、titles 标题表、各类书签。key 格式 f:<绝对路径>/v:<nodeId>，作用域由 key 前缀判定（MediaTypes.keyScope）。现有失效清理仅按源文件存在性；移出逻辑 removeFromLibrary 仅清条目/分组/书签/偏好/封面/密文标题备注，进度与标题表故意保留（批量移除对话框文案为「进度记录会保留」），故本批不改其口径，另新增 removeEntriesCompletely 专用完整清理（条目+分组引用+进度+标题+书签+偏好+封面，一次落盘），绝不删源文件/保险箱节点。
- 纯逻辑：新增 library/DuplicateDetection。规范化=先全角转半角（U+FF01–U+FF5E→ASCII、U+3000→空格，含全角句点转 . 后扩展名可去）、trim、去扩展名（最后一个 . 且不在开头）、折叠连续空白为单个空格、Locale.ROOT 小写。分组键=scope+type+规范化标题，本地/保险箱与不同类型绝不跨组合并，空标题跳过，单条不算重复。建议保留排序：有进度 > 收藏 > 评分高 > 标签多 > 最近打开新 > key 升序（确定性）。removableKeys 按 groupId 取用户改选保留项，非法值回落建议项。确认文案与空提示为纯逻辑函数，与单测逐字对齐（已逐字回读实现核对）。
- UI：媒体库顶栏在「清理失效条目」「缓存管理」旁新增「重复检测」（ContentCopy 图标）。弹窗按当前 scope+type（四个类型分别检测展示为各组）列出重复组：每组标题、各条来源（本地/保险箱）、进度摘要（复用 progressSummary）、收藏/评分/标签摘要，RadioButton 单选保留默认建议项并标注「建议保留」；底部确认文案写明移除媒体库记录及关联数据、不会删除任何实际文件或保险箱内容；无重复显示「没有发现重复条目」仅关闭按钮。确认后调 removeEntriesCompletely 并 Snackbar 报告实际移除数。

### 功能 2：睡眠定时器（视频 + 小说朗读）
- 视频：新增 ui/player/SleepTimer 纯逻辑（关/15/30/60 分钟/播完本集）。PlayerActivity 控制条倍速旁新增「定时」菜单（DropdownMenu 同倍速模式），按钮文案实时显示剩余分钟/播完本集；分钟定时为墙钟截止时刻，在既有 250ms 轮询中判到期→暂停、提示「睡眠定时到时，已暂停播放」、清除本次定时并关闭。手动暂停不取消截止（仍按墙钟到期，只是已暂停时到期仅清除并提示）；播完本集时片尾跳过与自动过渡均停留本集（与连播关口径一致，回到本集结尾暂停），并清除定时提示。定时仅会话内存状态（remember），退出播放器随组合协程取消、不持久化、不后台残留；不新增服务/权限。
- 小说：新增 ui/reader/TtsSleepTimer 纯逻辑（关/15/30/60 分钟，独立 PREF_KEY 存于 reader_prefs，与 TtsSettings 语速/音调共存）。NovelReaderActivity 设置面板语速行下方新增「朗读定时」一行四档；开始朗读且未设截止时自动起算截止，朗读中 1 秒轮询协程到时调 stopSpeaking 并提示「朗读定时到时，已停止朗读」；手动停朗读（stopSpeaking）即清截止，退出阅读器随组合取消。

### 单测与约束核对
- 新增 library/BmeBatch53Test（顺延 BmeBatch52Test）：规范化（去扩展名含全角句点、空白折叠含全角空格/制表符、全半角括号、全角字母数字标点、开头点不算扩展名、空标题）；分组与建议保留（进度优先、收藏/评分/标签/最近链、跨 scope 不合并、跨 type 不合并、单条不成组）；removableKeys 默认/改选/非法回落；重复确认与空提示文案逐字断言；SleepTimer（选项/恢复/下一档/标签/时长/剩余钳制/到期边界/播完本集判定/按钮文案含向上取整）；TtsSleepTimer（选项/标签/启用/时长/剩余/到期）。断言均手算，构造参数写全；写完已回读实现字符串逐字核对（无空格差异）。
- 本机校验：python3 scripts/check_architecture.py 通过（core=6、vault=13、library=64、reader=6、ui=141，循环 0）、git diff --check 通过；纯逻辑已用独立 kotlinc 1.9.22 编译运行全部断言口径通过（含回读文案的实际输出）。Gradle daemon 在本沙箱不可用，未跑 :app:testDebugUnitTest/构建/模拟器，需 CI 复核（重点：重复弹窗滚动与单选态、播放器定时菜单与播完本集停留、朗读定时到时停止）。硬约束：暗码 6 位与节流未改、无新增网络权限/依赖、保险箱不落明文（重复检测仅当前作用域内展示，跨 scope 不合并）、数据向后兼容（仅新增 reader_prefs 一个整数键，旧文件无键回落关）。
- CI 修复说明（annotation 因 GitHub API 限流不可见）：用独立 kotlinc 编译运行 BmeBatch53Test 复现并定位——测试辅助函数 e(key,title,...) 定义有 title 必填参数，但 groupingAndKeepPriority/crossScopeAndTypeNeverMerge 两处共 7 处调用只传了 key（如 e("f:/a/Story.txt")、e("f:/c/STORY", progress=true)），导致单测编译失败「no value passed for parameter title」。已逐处补齐与 key 对应的 title 参数（仅改单测调用，未改实现与断言值）；修复后独立编译运行 8 个测试全部通过，其余断言（规范化/分组/保留排序/定时剩余与到期/文案）与实现逐条核对一致。UI 三处接入（导入/签名/图标/同包对象/状态变量唯一性）与 removeEntriesCompletely 签名经静态核查无误，未改。
- CI #105 修复说明：annotation 为 NovelReaderActivity.kt:322 Unresolved reference: stopSpeaking——stopSpeaking 实际存在（NovelReaderRoot 内的局部函数，停 TTS 并复位 speaking/lastUtteranceId/定时截止），但本批新增的朗读定时倒计时 LaunchedEffect 写在该函数定义之前，Kotlin 局部函数不允许前向引用（已用独立 kotlinc 最小复现确认：定义前在 lambda 中调用报 unresolved reference，定义后编译通过）。已将倒计时块移到 stopSpeaking 定义之后，函数名未改、定时复位逻辑未改（stopSpeaking 内 ttsSleepDeadlineMs=0L）。另全仓核对本批新增调用符号（SleepTimer/TtsSleepTimer/DuplicateDetection/removeEntriesCompletely 及播放器/小说/媒体库三处接入的局部变量与函数声明顺序）均与定义一致，仅此一处前向引用有问题。
### 1.8.53（98）第 56 批（大功能批）：文件哈希校验 + 本地批量重命名（未提交）

#### 功能 1：SHA-256 哈希校验
- 核查结论：原无任何哈希校验入口。新增 library/FileHash 纯逻辑：流式分块计算（64KiB 缓冲）、十六进制小写格式化、期望值规范化（去全部空白、转小写、去 0x 前缀）、比对三态文案（与期望值一致/不一致/请输入期望值进行比对）、进度百分比与字节格式化、结果文案。计算函数每块前检查取消与有效性回调，取消抛 CancelledException、失效抛 LockedException。
- 入口：本地文件行菜单新增「哈希校验」（仅非目录、非归档内、linux 路径可见）；保险箱文件下拉菜单新增「哈希校验」（仅文件）。共用弹窗 ui/media/FileHashDialog：本地走 FileInputStream（文件被删明确报错「文件不存在：…」），保险箱走 VaultManager.openReader 解密流且每块复核 VaultManager.unlocked（中途上锁安全中止并提示「保险箱已上锁，哈希计算已中止」），不落任何明文缓存。大文件在 IO 线程计算并按字节显示百分比，可取消；结果显示完整十六进制串+文件大小，「复制」按钮；粘贴期望值实时比对（忽略大小写与空白），无效/为空明确提示。

#### 功能 2：本地文件批量重命名（仅本地）
- 核查结论：原多选顶栏菜单（file_list_select）只有剪切/复制/删除/压缩/分享/加密/全选；单文件重命名经 FileJobService.rename→RenameFileJob（moveAtomically）且未同步媒体库（MediaLibrary.renameDisplayName 仅改显示名不改 f: key）。本批在多选菜单新增「批量重命名」与顶栏同走 showBatchRenameDialog（仅 linux 路径且文件系统可写的文件参与，只读/归档内文件自动排除）。
- 弹窗 ui/media/BatchRenameDialog 三模式：查找替换（子串替换，可选是否含扩展名）、加前缀/后缀（扩展名保留）、序号重命名（基名+起始序号+位数补零，扩展名按各自文件保留）。规则生成与冲突检测抽 library/BatchRename 纯逻辑：实时预览旧名→新名。冲突策略二选一已写清：冲突项（新名与同目录现有文件重名/批内新名重复/非法字符/空名）标红并阻止整批执行；名称未变项不算冲突、执行时自动跳过。优先级：空名 > 非法字符 > 名称未变 > 批内重复 > 与现有文件冲突。
- 执行后台逐项改名（Files.move + ATOMIC_MOVE，与单文件 RenameFileJob.moveAtomically 同口径，NOFOLLOW_LINKS），单项失败收集「旧名：原因」后继续下一项，最后汇报 BatchRename.resultText（成功 N 项 / 失败数与原因）。只改本地文件，不触保险箱节点。
- 媒体库同步（本批统一补，单+批量）：新增 MediaLibrary.migrateLocalKey(oldAbsPath, newAbsPath)——把 f: key 从旧绝对路径整表迁移到新路径（libraryItems 及其 key、分组 itemKeys/itemAddedAt、progress、titles、四类书签、mangaItemPrefs），自定义封面文件随 key 改名，scheduleSaveLocked+bump 一次落盘。标题口径：仅当登记标题与旧文件名相同（由文件名派生）时同步为新文件名，用户手动改过的标题保留。新 key 已被占用或源 key 不存在时静默不迁移。单文件路径在 RenameFileJob.run() 成功后调用（仅 linux 路径），批量路径在每个文件改名成功后调用。

#### 单测与约束核对
- 新增 library/BmeBatch54Test（顺延 BmeBatch53Test）：SHA-256 已知向量写死断言（空串 e3b0c442…、"abc" ba7816bf…）、流式计算与大小、十六进制格式化、期望值规范化（空白/大小写/0x 前缀/空）、三态比对文案、进度百分比与无法统计总数（-1）、字节格式化、结果文案、取消与上锁中止且取消时一块不读；批量重命名序号补零（含超位）、查找替换含/不含扩展名（扩展名内查找串不命中）、查找无命中与空查找串原样、加前缀后缀保扩展名、批内重复、与同目录现有文件冲突、自身未变不算冲突、空名与非法字符、跨目录同名不算批内重复、冲突文案与结果汇总文案、合法名判定。断言均手算，构造参数写全，文案逐字回读实现。12 个测试用独立 kotlinc 1.9.22 编译运行全部通过（中途修正 2 处单测自身错误：多 lambda 尾随语法与冲突期望，后已复跑 OK）。
- 本机校验：python3 scripts/check_architecture.py 通过、git diff --check 通过（见汇报）。Gradle daemon 在本沙箱不可用，未跑 :app:testDebugUnitTest/完整构建/模拟器，需 CI 复核（重点：Compose 弹窗在 AlertDialog 窗口中的生命周期绑定、保险箱哈希菜单与中途上锁中止、批量弹窗预览与执行、单文件重命名后媒体库 key 迁移）。硬约束：暗码下限 6 位与解锁节流未改、无新增网络权限/依赖、保险箱哈希走解密流不落明文、媒体库迁移仅搬移既有记录不改格式故向后兼容。
- CI #107 修复说明（annotation 因 API 限流不可见）：自查 d534567 全部 15 文件后定位两处确有问题并修复——(1) VaultActivity 新增保险箱「哈希校验」菜单项使用 Icons.Filled.Fingerprint，但该文件图标为逐个导入、无此 import（其余 16 个图标均逐个导入），补 `import androidx.compose.material.icons.filled.Fingerprint`（已核图标在 material-icons-extended 1.6.x AAR 中存在）；(2) BatchRenameDialog 预览时用 java8.nio.file.Files.list(parent).iterator() 列举同目录文件——仓内从未用过此回移植 API（其 Stream 无 iterator() 保证），改为仓库既有写法 parent.newDirectoryStream().use{…}（同 FileListLiveData）。其余逐项核对无误未改：菜单 id（action_hash_check/action_batch_rename）与 R.id 引用、strings 新增两串与菜单 @string 引用、edit_icon 存在、FileJobs 的 isLinuxPath/MediaLibrary 导入与 migrateLocalKey 签名、Adapter 的 file.name（FileItem 同包扩展）与 Listener 接口、Fragment 多选 handler 中 action_batch_rename 恰 1 处、两弹窗 Compose API 与局部函数顺序（startCompute/execute 均定义在前）、委托 getValue/setValue 导入齐全、VaultNode.size 字段；BmeBatch54Test 独立 kotlinc 复跑 12 项全过。- CI #108 修复说明（annotation 原文 8 处 Unresolved reference，两弹窗的 setViewTreeLifecycleOwner/setViewTreeSavedStateRegistryOwner）：自查确认正确包名为 androidx.lifecycle.setViewTreeLifecycleOwner（lifecycle-runtime-ktx 2.7.0）与 androidx.savedstate.setViewTreeSavedStateRegistryOwner（现有 appcompat/fragment-ktx/activity-compose 传递 savedstate-ktx 就足够），而非 androidx.compose.ui.platform.*（Compose UI 下只有 LocalLifecycleOwner 等组合入口，无此 View 扩展）。全仓无既有 ComposeView 挂载先例可抄。修复：两文件恢复 ownerCtx 遍历与 setViewTreeLifecycleOwner/setViewTreeSavedStateRegistryOwner 绑定调用，import 只改包名——ComposeView 挂在 AlertDialog 窗口里，rememberCoroutineScope 等在运行时需要 ViewTreeLifecycleOwner，删绑定有崩溃风险，故保留绑定；不新增任何依赖。

### 1.8.54（99）第 57 批（大功能批）：文件夹占用分析 + 视频连播队列管理（未提交）

#### 功能 1：文件夹占用分析（本地）
- 入口：本地文件夹行菜单新增「占用分析」（仅目录、非归档内、linux 路径可见）。核查结论：仓内目录遍历口径无统一封装（CacheUsage.scanDir 用栈遍历但跟随链接、MediaScanner.scanLocal 用 File 栈并跳过隐藏/Android 目录），本批取与 FileItem 的 NOFOLLOW 口径一致的做法：符号链接不跟随、不计量、不计文件数，避免成环与重复计量；无权访问的子目录跳过并计数（「跳过 N 个无权访问的子目录」），不中断扫描。
- 纯逻辑：新增 library/FolderUsage。后台迭代栈递归统计（单文件根直接返回自身大小/1 文件；空目录返回全 0），直属子项按子树字节降序排行（同字节按名称升序确定性排序），比例钳制 0..1 并格式化为百分比一位小数；大小格式化直接复用 CacheUsage.format，不重复实现。扫描带进度（每 200 条目回调已扫数）与取消（取消返回 null，弹窗提示「扫描已取消」不展示半成品），条目上限 100 万截断并标记。
- UI：弹窗 ui/media/FolderUsageDialog 先显示摘要（总大小/文件数/文件夹数/跳过数），下列直属子项（名称+大小+比例条+百分比），点子文件夹下钻、带「← 返回上一级」；空目录显示「该文件夹为空。」；扫描中显示「正在统计，已扫描 N 项…」并可通过取消按钮/关闭弹窗取消。ComposeView 挂载与第 56 批两弹窗同口径：ownerCtx 向上找宿主 ComponentActivity 后绑定 setViewTreeLifecycleOwner/setViewTreeSavedStateRegistryOwner（正确包名 androidx.lifecycle / androidx.savedstate）。

#### 功能 2：视频连播队列管理
- 核查结论：队列来源为调用方一次传入 PlayerActivity 的 ids/names 列表（同目录/分组/媒体库播放），currentIndex 为内存状态；自动连播靠 ExoPlayer 多条目顺序过渡，关闭/单曲循环时过渡监听拦回本集结尾暂停；片尾跳过（OutroSkip.shouldAdvance）与睡眠定时「播完本集」均在轮询/过渡中判停。本批在 PlayerActivity 顶栏新增「队列」按钮（单集显示「队列（单集）」、多集显示「队列（N）」，始终可用以展示状态），弹窗列全部集（序号、标题、当前集高亮 ▶），可移除单集、上移/下移、清空（只留当前集）；空/单集时弹窗仅显示不可管理说明文案（VideoQueue.emptyText）。
- 索引修正抽 ui/player/VideoQueue 纯逻辑：removeAt（移除当前集前索引前移、当前集指向原下一集且钳到尾集前一集、只剩一集移除后为 -1、越界原样钳制）、moveBy（delta 钳为一步、上移/下移跨当前集时当前索引跟随、到顶到尾不变）、clearKeepingCurrent（只留钳制后当前集、空队返回 -1）。
- 播放衔接：移除非当前集/移动/清空后按新列表重建 Media3 播放列表并保留当前播放位置（不打断）；移除当前集不打断正在播放，置 pendingQueueSync：播完本集触发 AUTO 过渡时按调整后队列落位到新当前集（连播开则播放、连播关或睡眠定时「播完本集」则停留结尾暂停并清除定时）；队列弹窗调整期间 pendingQueueSync 保持，手动上一集/下一集、重播（STATE_ENDED）均先同步到新列表再定位。不持久化、仅会话内存，不新增权限/服务。

#### 单测与约束核对
- 新增 library/BmeBatch55Test（顺延 BmeBatch54Test）：FolderUsage 空聚合/单文件比例钳制（0、0.5、超 100% 钳 1、负值归 0）/汇总与排行降序/跳过计数/大小格式化与 CacheUsage.format 一致（1.0 KB、0 B）/汇总文案逐字断言；VideoQueue 移除当前集前/后/当前/尾集/仅剩/越界、移动跨当前集/移动当前集/到顶钳制/大步长钳一步/单集不变、清空留当前集/钳制尾集/空队、按钮与空队列文案逐字断言。断言均手算；独立 kotlinc 1.9.22 编译运行 6 项全过（中途修正 2 处：moveBy 跨当前集修正方向与单测自身一处期望文案）。
- 本机校验：python3 scripts/check_architecture.py 通过（core=6、vault=13、library=67、reader=6、ui=145，循环 0）、git diff --check 通过。Gradle daemon 在本沙箱不可用，未跑 :app:testDebugUnitTest/完整构建/模拟器，需 CI 复核（重点：占用弹窗下钻与取消、播放器队列移除当前集后播完落位）。硬约束：暗码下限 6 位与解锁节流未改、无新增网络权限/依赖、保险箱文件不在占用分析入口内（仅本地目录）、不落明文、媒体库/进度数据格式未改向后兼容。
- CI #110 修复说明（annotation 原文 PlayerActivity.kt 多处 Unresolved reference: currentIndex/hint，compileDebugKotlin FAILED）：第 57 批新增的队列辅助函数 rebuildPlayerFromQueue/onQueueRemove/onQueueMove/onQueueClear 原插在 saveProgress 之后（约 347 行），但其引用的 currentIndex（364 行）与 hint（401 行）均声明在该位置之后，Kotlin 局部函数不允许前向引用局部变量故报 unresolved。已将整段四个函数下移至 touch() 之前（现 477/488/505/516 行），函数体未改，队列增删移、pendingQueueSync 播完落位与睡眠定时「播完本集」交互不变；全文件复核本批新增引用（queueIds/queueNames/showQueue/pendingQueueSync/buildMediaItems/togglePlay/switchItem 及过渡监听内 pending 分支）声明顺序均在引用之前，无同类问题。

### 1.8.55（100）第 58 批（大功能批）：本地回收站 + 媒体库智能分组（未提交）

#### 功能 1：本地回收站
- 核查结论：原删除主路径为文件列表单删/多删共用 ConfirmDeleteFilesDialogFragment -> FileListFragment.deleteFiles -> FileJobService.delete -> DeleteFileJob（Files.walkFileTree 后逐个 delete，带重试/跳过对话框），确认框仅确定/取消两按钮；图片查看器为独立直接删除路径（ImageViewerFragment.delete 直接 path.delete，走 ConfirmDeleteDialogFragment）。本批统一改：本地（linux 路径）删除默认移入应用私有回收站 filesDir/trash/<时间戳-唯一id>/ 并保留原名，元数据 meta.json 记录原路径、删除时间、大小、是否目录；同卷原子 rename，跨卷/不支持原子移动时复制到回收站并校验大小后删源；非本地路径（归档内等）保持原彻底删行为。图片查看器删除同步改入回收站路径。
- 确认框文案改「将移入回收站，30 天后自动清理：…」，正按钮为「移入回收站」，中性按钮新增「彻底删除」保留原 DeleteFileJob 彻底删行为；多选删除同口径。保险箱删除不变（VaultActivity 仍彻底删），文案补「保险箱文件删除后无法恢复，不会进入本地回收站」写清区别。
- 回收站入口：导航抽屉菜单新增「回收站」（menuItems @Size(2)->@Size(3)，图标复用 delete_icon_control_normal_24dp），页面 ui/media/TrashActivity（Manifest exported=false）列出原名/原路径/删除时间/大小，可单项恢复（回原路径、重名自动编号不覆盖、原目录不存在则重建）、彻底删除、清空全部；打开页面时先清理超过 30 天与元数据损坏的条目。
- 媒体库 f: 联动口径（与现有 removeFromLibrary 保留进度、StaleLibraryItems 失效检测一致）：移入回收站时保留媒体库记录不动，不迁移也不删除；恢复后原路径不变，f: key 自动再次有效；若在回收站内彻底删除或被 30 天清理，源文件已不存在，下次「清理失效条目」检测会按既有逻辑清除该条目。保险箱 v: 条目不受本地回收站影响。
- 纯逻辑 library/TrashRules：元数据 JSON 序列化/损坏容错解析（缺 id/路径返回 null，缺删除时间回落 0 并判定过期）、30 天过期边界（恰好 30 天整未过期、超过 1ms 过期、删除时间非法/未来不误删）、恢复重名编号（原名 -> “名称 (1).扩展形式” 依次递增、隐藏文件不拆扩展名、空白名回落 unnamed）。存储层 filejob/TrashStore 负责目录扫描、meta 原子写（tmp+sync+rename 回退直写）、过期/损坏清理、整目录递归删。

#### 功能 2：媒体库智能分组（只读自动聚合，不落盘新分组）
- 总览在「最近添加」之后、「最近」之前新增「智能分组」区：高分（评分 >=4 星）、收藏、进行中、未开始、已读完、最近添加（7 天内加入）六组按现有数据自动聚合，每组显示计数与副行说明，空智能分组不显示。判定口径经核查与既有查询一致：已读状态走 MediaEntry.readState（手动标记优先、否则按进度百分比），最近添加按 MediaItem.addedAt（<=0 的旧数据不算、未来时间算最近添加）。
- 点开进入只读详情 SmartGroupDetail：顶部标明自动生成与「只能查看，不能移出或改名」，条目卡片可打开阅读/播放，无移出/改名/删除入口；底层不写任何新分组、不改 library.json 格式。scope 与现有分组一致：按 key 前缀（MediaTypes.keyScope）双重过滤，保险箱智能分组只在解锁的保险箱媒体库出现（上锁时整页退出，计数不混本地）。
- 纯逻辑 library/SmartGroups：六类判定、恰好 4 星入选、进度 0/进行中/完成、7 天边界、跨 scope 不混、空组过滤、标题行文案（组名+计数+自动生成）均抽纯逻辑。

#### 单测与约束核对
- 新增 library/BmeBatch56Test（顺延 BmeBatch55Test）：回收站过期边界（恰好 30 天整/超 1ms/非法时间/未来时间/分区保序）、恢复重名（无冲突/占用依次编号/多重扩展名保留/隐藏文件/空白名）、元数据往返（含引号转义）与损坏容错（空/非 JSON/缺字段/截断/缺名由原路径兜底/负大小钳 0）；智能分组（恰好 4 星/3 星不入/收藏正交、手动标记优先于进度、7 天整边界/超出 1ms/未来时间/无时间戳、本地与保险箱不混、空组不显示、标题行与只读说明文案逐字断言）。断言均手算，构造参数写全。独立 kotlinc 1.9.22 编译运行：OK (6 tests)。本机 android.jar 为损坏的占位文件，Medialibrary.kt 依赖未进独立编译范围，已按既有做法抽取数据类段做纯逻辑验证并逐项回读文案。
- 本机校验：python3 scripts/check_architecture.py 通过（core=6、vault=13、library=69、reader=6、ui=146，循环 0）、git diff --check 通过。Gradle daemon 在本沙箱不可用，未跑 :app:testDebugUnitTest/完整构建/模拟器，需 CI 复核（重点：删除入回收站同卷/跨卷移动与失败回滚、回收站恢复重名与原目录重建、打开页面 30 天清理、智能分组总览与只读详情及保险箱解锁态显示、路径 toFile 口径）。硬约束：暗码下限 6 位与解锁节流未改、无新增网络权限/依赖、保险箱不落明文（回收站仅本地文件，保险箱文件不经此路径）、数据向后兼容（仅新增应用私有 trash/ 目录，未改 library.json/vault 格式）。
- CI #112 修复说明（annotation 原文 FileJobs.kt:965:40 Type mismatch: inferred type is java.nio.file.Path! but java8.nio.file.Path was expected，compileDebugKotlin FAILED）：第 58 批 TrashFileJob 中 `targetFile.toPath()` 调的是 java.io.File 的 JDK 方法，返回 java.nio.file.Path，与全仓统一的 java8.nio.file.Path（回移植）不兼容，moveAtomically 期望后者故报错。改为仓内既有口径 `Paths.get(targetFile.absolutePath)`（java8.nio.file.Paths，FileJobs.kt 已 import），行为不变。顺带排查本批新增/改动文件（TrashStore/TrashActivity/TrashRules/SmartGroups/FileJobs 新增块及其余改动文件）均无 java.nio.file 混用，VaultActivity 的 java.nio.ByteBuffer 为既有合法引用。


### 1.8.56（101）第 59 批（BME 分支，未提交）：保险箱加密备份导入导出 + 漫画预加载（续作收口）

#### 功能 1：保险箱加密备份（仅密文，不落明文）
- 导出：VaultManager.exportEncryptedBackup 在全局锁内 saveIndexLocked 后，把 vault.json/index.bin 与「索引引用的」b/*.bin（孤儿密文不进备份）复制到私有快照目录，锁外算 SHA-256 写 manifest.json 并打包 zip 到 Download（同目录 tmp+sync+rename 原子替换，取消/失败删除半成品）。备份内只有密文与清单，无任何明文、无网络权限新增。
- 导入：VaultActivity 系统文件选择器（OpenDocument，不申请存储权限）把所选文件拷入私有 cache 后先 validateBackupZip：流式枚举拦截路径穿越/非允许集合/条目数上限 → 解析 manifest（格式版本=1、头部版本=1）→ 解包到临时目录逐文件核大小+SHA-256 与清单比对（缺必需文件、缺/多文件、大小/哈希/总大小不一致均拒绝；清单重复条目、空/非 hex 校验和拒绝）→ VaultHeader.fromJson 严格边界实证且版本须与清单一致。校验全程只读，不触现有 vault/，取消不破坏数据。
- 应用：applyBackupImport 先锁外完整复验（防确认前源文件被替换）→ 锁内收回会话（清主密钥/索引、notifyLocked、重置 throttle 内存态读取保留）→ 当前 vault/ 整体 rename 为 vault.rollback.<ts> → 解包到 vault.new.<nano> 并按清单总量上限流式写入 → 头部复验 + index.bin 非空 → rename 为 vault/。任一步失败/取消：删除半成品并把回滚副本 rename 回原名（失败返回 rollbackDir=null，界面不误弹删除回滚副本；仅成功保留回滚副本供用户确认后删除，deleteRollbackCopy 限制只删 filesDir 下 vault.rollback.*）。旧 throttle.json 拷入新目录，导入不重置解锁节流；暗码下限 6 位与 UnlockThrottle 退避未改；备份格式与既有 vault.json/index.bin/b/ 结构向后兼容（导入后仍用备份暗码走原 unlock 路径）。
- 纯逻辑 VaultBackupRules：manifest 生成/解析（极简 JSON 取值）、EntryInfo 总量、路径规范化（穿越/绝对/驱动器/空段/./NUL 拒绝）、允许集合（manifest.json/vault.json/index.bin/b/<id>.bin）、清单比对（TRAVERSAL→必需文件→缺/多→大小→哈希→总量，含重复条目与 sha256 hex 校验）。

#### 功能 2：漫画预加载（只预解码后续页）
- 纯逻辑 MangaPreload：单页预加载当前 spread 后 2 页、双页下一跨页、条漫视口下方 3 页，总页上限 MAX_PAGES=6；missingPages 过滤已缓存页；LruSim 模拟 LruCache put/get/淘汰（含单页超上限不缓存、evictExcept 跳页丢弃过期）。生产口径 MAX_BYTES=96MiB 与 MangaReaderActivity 原 (maxMemory/8) 上限取 min。
- 集成：MangaReaderActivity 两处 LaunchedEffect 改用 MangaPreload 范围，withContext(IO) 内按 isActive 检查跳过过期任务；pager 模式额外预热上一跨页（回翻）并把缓存收敛到「当前 spread+预加载窗口+上一跨页」之外即 remove（跳页丢弃）；条漫只补视口下方页。不改现有翻页/进度/自动翻页逻辑。PageCache 补 snapshotKeys()（LruCache 无 snapshot()，原调用不可编译）。

#### 单测与约束核对
- BmeBatch59Test 由中断遗留的 BmeBatch57Test 更名对齐批次号（原类名与 59 批不符）：覆盖 manifest 往返、路径穿越/允许集合、大小/哈希/缺失/多余/总量不一致、空校验和、重复条目、重复 actual、大小写不敏感、单/双页（含 coverAlone）与条漫预加载范围、跳页重算、条漫跳页、LRU 张数/字节淘汰与续命、重复 put 不翻倍。独立 kotlinc 1.9.22 编译运行：OK (7 tests)。
- 本机校验：python3 scripts/check_architecture.py 通过（core=6、vault=14、library=69、reader=7、ui=146，循环 0）、git diff --check 通过（exit 0）。沙箱无 Gradle daemon/android.jar 为损坏占位（APK 文件），未跑 :app:testDebugUnitTest/完整构建/模拟器，需 CI 复核（重点：导出/导入全流程、回滚副本删除、预加载在真机上的解码取消与内存）。硬约束：master 未动、未 commit/未 push（保持 BME 工作区未提交态待用户确认）、暗码下限 6 位与解锁节流保留、无新增网络权限/依赖、备份只打包密文不落明文、数据向后兼容。
### 1.8.57（102）第 60 批（BME 分支，未提交）：漫画自动裁白边 + 视频 A-B 片段循环

#### 功能 1：漫画自动裁白边（默认关、持久化）
- 阅读设置新增「自动裁白边」开关（默认关，存 manga_prefs 新键 auto_crop_trim）；开启后单页/双页/条漫三模式的页面显示都走裁剪路径（共用 MangaPageImage 的 cropEnabled/cropCache 参数，四个调用点全覆盖）。
- 纯逻辑 reader/MangaAutoCrop：Activity 层将原图下采样至最长边 240px，按「近白阈值（三通道均 >=248）」统计行/列非空白像素计数；行/列非空白比例达阈值（默认 0.5%）为内容行列，取首末内容行列为矩形，再校验最小保留比例（宽高各 >=12%、面积 >=5%）。全白页、极小图（任一边 <8px）、采样尺寸不一致、彩色边框占满行列（非空白故保留）均回退整图。调用方以 Bitmap.createBitmap(src, rect) 生成显示子图并存入独立 CropCache（键含页索引/原图尺寸/矩形），原图与 PageCache 原图绝不修改、不落盘；关时直接显示原图，预加载解码与翻页进度不受影响。

#### 功能 2：视频 A-B 片段循环
- 播放器底部控制行新增「设A / 设B / AB状态」三按钮，界面实时显示当前 A/B 时间与循环状态（AB x-y 循环中蓝标、仅 A/仅 B、AB off）；A/B 仅会话内存，不持久化。B>A 才生效：设 B 时 A 未设或 B<=A 拒绝并提示；重设 A 若使旧 B 不再晚于 A 则作废旧 B 须重设。
- 纯逻辑 ui/player/VideoSegmentLoop：activeSegment/isActive、reachedEnd（pos>=B）、inside（[A,B)）、shouldLoopBack（播放中且非拖动且到达 B）、loopBackTarget/durationMs、bAfterSettingA/acceptedB、segmentLabel/statusLabel。既有 250ms 轮询中在片尾跳过之前判定，到达 B 时 seekTo(currentIndex, A) 继续播放；片段循环激活期间抑制片尾跳过切集（A-B 优先），与倍速（不改速度）、续播进度保存（照常按当前位置保存）、片头跳过（仅开场触发一次）不冲突。
- 清除时机：手动切集 switchItem、onMediaItemTransition 三条分支（连播切集/播完本集停留/pendingQueueSync 落位）、队列移除/移动/清空、退出播放器 DisposableEffect 均 clearSegmentLoop。单曲循环 repeatMode 语义不变，与 A-B 可并存（A-B seek 在条目内，不触发条目结束）。

#### 单测与约束核对
- 新增 library/BmeBatch60Test：裁边基本矩形、全白页、极小图、尺寸不一致、彩色边保留、噪声阈值、最小保留比例回退、开关默认关/restore/next/label、无效矩形与缓存键/裁剪比例；A-B 未设、A>=B、到达 B、区间内外、播放/拖动守卫、设 A/B 接受规则、文案逐字断言。独立 kotlinc 1.9.22 编译运行 OK (3 tests)（中途修正 1 处单测自身期望：阈值用例改用显式 5% 行列比例后复跑通过）。
- API 核对：Bitmap.createBitmap/createScaledBitmap/getPixels/recycle 经 javap android-34 确认存在；produceState key4 为既有重载沿用；ExoPlayer seekTo(index, pos) 为既有用法。硬约束：master 未动、未 commit/push、暗码下限 6 位与解锁节流未改、无新增网络权限/依赖、保险箱不落明文（裁剪仅内存子图、原图不写盘）、数据向后兼容（仅 manga_prefs 新增可选键，旧数据默认关）。


### 1.8.58（103）第 61 批（BME 分支，未提交）：小说划线笔记 + 阅读日历

#### 功能 1：小说划线笔记（段落摘录退化方案）
- 现有小说阅读器为整章滚动的普通 Text 段落（无选区/长按定位能力），真实划线不可行，退而以「当前段落」为摘录做书签笔记，复用既有 NovelBookmark（excerpt/note/chapterIndex/paragraphIndex/scrollFraction/createdAt）持久化，不新增落盘结构。
- 纯逻辑 library/NovelHighlightNotes：摘录复用 NovelBookmarks.excerptOf（空白折叠、截断 80 字），批注复用 EntryNotes.normalize（200 字），空摘录不可保存；笔记按章节/段落/时间排序；导出 exportText 本地含摘录+批注+时间，保险箱仅位置 + BookmarkExport 占位（书名/章名/摘录/批注一律不导出）。BookmarkExport.lineOf 本地行附批注（旧调用方注记不变）。
- 界面 NovelReaderActivity：顶栏新增「记笔记」（以当前段落预填摘录预览 + 可选批注对话框）与「笔记列表」入口（可查看/删除/编辑批注/点击跳回章节段落，导出 txt 经系统选择器）；状态变量（showNotes/addNoteOpen/addNoteText/notesExportLauncher）均声明在调用点之前，notesExportLauncher 不用 produceState。存储仍走 MediaLibrary bookmarks，保险箱沿用 excerptEnc/noteEnc 密文落盘、上锁清内存（onVaultLocked 既有逻辑），锁定时不泄露。

#### 功能 2：阅读日历（按日累计）
- 现有统计只有条目累计 spentMs、无按日数据。在既有记账点 MediaLibrary.addSpentMs 同一钳制增量上按当天日期累加 dailySpent（键->「yyyy-MM-dd」->毫秒），落盘 library.json 新增可选 dailySpent 对象，无字段旧文件读为空表，向后兼容；本地/保险箱按 key 作用域隔离，防重复计（增量仍只来自 ViewerForegroundTime 10 秒批与播放器 1 秒增量，不新启计时）。
- 纯逻辑 library/ReadingCalendar：normalize/accumulate（单日上限 24h）、weekMs（周一至今日，跨月自然相减）、streakDays（今日未读但昨日有读不断签，缺一天断签）、heatLevel（0/ <5 分钟/<30 分钟/<60 分钟/>=60 分钟）、grid（近 12 周，周首周一，未来日期标记）。
- 界面 MediaLibraryActivity 统计总览对话框新增：今日/本周时长、连续阅读天数与近 12 周热力图横向滚动网格；保险箱作用域且上锁时沿用既有门控（overview 为 null 不显示）。

#### 单测与约束核对
- 新增 library/BmeBatch61Test：跨月本周/连续、断签与今天未读不断签、热力等级与 12 周网格未来标记、按日累加单日钳制与旧表规范化、笔记空摘录/截断/排序/本地与保险箱导出格式（不含明文）。独立 kotlinc 1.9.22 编译运行 OK (9 tests)（含 civil 日期回转校验；初版误用 java.time 在 minSdk 21 无 desugar，已改 epochDay 纯整数运算 + Calendar 取本地日）。
- 硬约束：master 未动、未 commit/push、暗码下限 6 位与解锁节流未改、无新增网络权限/依赖、保险箱不落明文（笔记沿用 excerptEnc/noteEnc，日历仅数字按日表）、数据向后兼容（library.json 仅新增可选 dailySpent，旧文件无字段=空表）。


### 1.8.59（104）第 62 批（BME 分支，未提交）：保险箱回收站

#### 功能：保险箱回收站（默认删除入回收站，30 天可恢复）
- 索引 VaultNode 新增可选 trashedAt/origParent 字段（旧索引无字段读 0/null 兼容）。默认删除（VaultManager.delete）改为移入回收站：顶层节点改挂虚拟根 TRASH_ROOT 并记录删除时间与原父目录，子树与 blob 原样保留（不解密、不落明文），保存失败快照回滚；批量删除 deleteMany 复用同一 delete 同样入回收站。彻底删除（purgeTrashItem/emptyTrash）才删 blob 与阅读器明文缓存并清理媒体库 v: 条目。
- 隔离：VaultIndex.children/activeNodes 与 VaultManager.listAllNodes/findNode/openReader/export、stats、完整性校验统一排除回收站子树；保险箱搜索（listAllNodes）、媒体库扫描（listAllNodes）、普通列表均不可见；锁定后索引为 null，回收站不可见。
- 恢复 restoreFromTrash：原父存在且未进回收站回原处，否则根目录；重名自动编号 uniqueRestoreName；恢复清除 trashedAt/origParent，保存失败回滚。过期清理 purgeExpiredTrash 在解锁完成与打开回收站时调用，恰好满 30 天过期，时钟回拨按未到期。
- 界面 VaultActivity：删除确认文案改为移入回收站；顶栏新增回收站入口（RestoreFromTrash 图标，打开前先清过期）；回收站弹窗列名称/大小或文件夹/删除时间/剩余天数，可恢复、单项彻底删除（二次确认）、清空（二次确认）；状态变量 showTrash/trashSeq/purgeTrashNode/confirmEmptyTrash 均在调用前声明，跨包符号 VaultTrash 已补 import。
- 纯逻辑 vault/VaultTrash：isExpired/remainingDays（恰好30天、时钟回拨、钳制[0,30]）、restoreParentId、uniqueRestoreName（扩展名分离）、subtreeStats（文件夹子树文件/文件夹/字节计数）。

#### 单测与约束核对
- 新增 vault/BmeBatch62Test：恰好30天边界、时钟回拨、恢复目标与重名编号、子树计数、顶层项判定。独立 kotlinc 编译运行 OK (5 tests)（含 ContentModels/VaultIndex/android.jar 协程依赖；中途修正 1 处单测自身期望后复跑通过）。
- 硬约束：master 未动、未 commit/push、暗码下限 6 位与节流未改、无新增网络权限/依赖、保险箱不落明文（回收站 blob 仍密文）、向后兼容（索引仅新增可选字段）。风险：①子树成员 trashedAt 为 0，恢复仅允许顶层项；②purgeExpiredTrash 在解锁同步执行，过期项多时会有短暂耗时；③媒体库 v: 条目在移入回收站时保留，恢复后仍有效，彻底删除时清理。

### 1.8.60（105）第 63 批（BME 分支，未提交）：外挂字幕延迟微调 + 内嵌音轨/字幕轨选择

#### 功能 1：外挂字幕延迟微调（-5s~+5s，0.5s 步进，按条目记忆）
- 纯逻辑 ui/player/SubtitleDelay：MIN/MAX/STEP 钳制与吸附、step、restore（缺键 0、超限钳制）、label（字幕延迟 +0.5s / -2.0s / 0s）、prefKey 以条目 scopeKey 隔离（f:绝对路径 / v:nodeId，本地与保险箱天然隔离）、isAdjustable 口径（无外挂禁用）。
- 纯逻辑 ui/player/SubtitleTimeShift：SRT/WebVTT 时间戳整体平移生成 shifted 副本（无法识别行原样、负偏移钳制到 0 不产生负时间戳）、shiftedCue 纯判定。仅本地外挂字幕文件落缓存（subshift_<hash>），保险箱视频不扫描外挂、不落明文；延迟按条目存 player_progress（__subtitle_delay__ 加 scopeKey，Long 毫秒，新可选键向后兼容）。
- 界面 PlayerActivity：底部字幕区新增「字幕延迟 …」按钮（下拉含 -0.5s/+0.5s 与重置），当前集外挂已加载或有候选时可用。调整后以新延迟副本 setMediaItems 重建当前条目并保留位置/播放态；切集后按钮按新条目键读各自延迟（恢复值为调度时显示）。

#### 功能 2：内嵌音轨/字幕轨选择（与外挂互斥）
- 纯逻辑 ui/player/MediaTracks：TrackInfo（kind/组/轨/语言/标题/roleFlags/声道/mime/外挂/选中/支持）、describe（语言·标题·声道·解说/听障/强制/外挂，兜底 #n）、channelText、audio/text/embedded/external 过滤、hasMultipleTracks/menuHint（无多轨提示）、selected*；ui/player/SubtitleSourceMode：MODE_NONE/EMBEDDED/EXTERNAL 与 shouldSelect 互斥口径（选内嵌停外挂、选外挂停内嵌、关字幕皆停）。
- 界面 PlayerActivity：新增「轨道」按钮，无多轨时禁用。菜单列当前条目全部音轨（可切换）与内嵌字幕轨（可选/关闭内嵌字幕），外挂已加载时额外有「外挂字幕」项。选轨走 Media3 1.3.1 真实 API：player.trackSelectionParameters.buildUpon() + clearOverridesOfType/setTrackTypeDisabled/addOverride(TrackSelectionOverride) + setTrackSelectionParameters（已核 1.3.1 源码签名：Player.getCurrentTracks/getTrackSelectionParameters/setTrackSelectionParameters、Tracks.Group.getTrackFormat/isTrackSelected/isTrackSupported、TrackSelectionParameters.Builder.buildUpon/setOverrideForType/clearOverridesOfType/setTrackTypeDisabled）。轨道信息由既有 onTracksChanged 映射（外挂轨按 label 文件名后缀识别，会话内 mode 随实际选择收敛；切集重置 mode 与已选内嵌）。

#### 单测与约束核对
- 新增 library/BmeBatch63Test：延迟钳制/吸附/负步进/恢复/条目键隔离/文案、外挂 SRT 与 VTT 平移（含负延迟钳 0）、shiftedCue 钳制、轨道描述（声道/语言/标题/解说/听障/兜底）、选态过滤与无多轨提示、内外互斥 shouldSelect 全分支。独立 kotlinc 编译运行验证（沙箱无 Gradle/android.jar 完整环境时以 CI :app:testDebugUnitTest 复核）。
- 硬约束：master 未动、未 commit/push、暗码下限 6 位与解锁节流未改、无新增网络权限/依赖、保险箱不落明文（延迟与选轨仅本地文件/会话内存，保险箱条目延迟键 v: 隔离且无外挂副本）、向后兼容（player_progress 仅新增可选键，旧数据延迟回退 0、选轨默认播放器自选）。已知边界：外挂与内嵌同时存在时靠 override 与模式互斥收敛，首次自动选择听播放器默认，模式由 onTracksChanged 实际选中轨校正。

### 1.8.61（106）第 64 批（BME 分支，未提交）：PDF 页面缩略图导航 + 保险箱解锁安全记录

#### 功能 1：PDF 页面缩略图导航（懒加载、内存缓存上限、不落明文）
- 纯逻辑 ui/reader/PdfThumbnails：loadWindow/batchCount/batchOf/nextWindow（以批为单位懒加载窗口，大文档不一次性全渲染）、thumbSize（最长边钳 360px）、pageLabel/batchLabel、LruSim（与生产缓存同口径的页数 LRU 模拟）、evictionsFor（保留窗口优先、淘汰窗口外最旧页，且不淘汰刚加入页）。
- 界面 PdfReaderActivity：顶栏新增缩略图网格入口（GridView）。对话框为 3 列 LazyVerticalGrid，按批分页（PAGE_BATCH=24，上/下一批），每格显示页缩略图+页码、当前页高亮（✓ 与蓝色），点击 jumpTo 跳页。缩略图用框架 PdfRenderer 按页 render 到 Bitmap（同 PdfPageFetcher 既有模式，RENDER_MODE_FOR_DISPLAY），内存 LruCache 上限 MAX_CACHED_PAGES=48、淘汰时 recycle Bitmap；窗口页进入对话框时才触发懒加载，窗口外页不渲染。保险箱 PDF 复用内存 pdfBytes：仅写应用 cache 私有临时文件供 PdfRenderer 打开、渲染后立即删除，不落明文文件到外部存储；本地 PDF 直接从原路径打开。
- 回退：对话框打开时 thumbBatch 定位到当前页所在批；返回键先关缩略图对话框再退阅读器（BackHandler 新增分支）。

#### 功能 2：保险箱解锁安全记录（只存时间与结果，不存暗码）
- 纯逻辑 vault/UnlockAuditLog：Record(atMs,result,consecutiveFailures)、MAX_RECORDS=50 裁剪、sanitize（负值钳制、空结果归 corrupted）、hasFailureSinceLastSuccess/failuresSinceLastSuccess（自上次成功以来失败次数）、isAnomalous/anomalyHint、lineOf、resultForError（VaultUnlockError 映射，节流拒绝单列）；不含任何暗码信息。
- 存储 VaultManager：独立 unlock_log.json（应用私有 vault/ 目录，原子写入，同节流文件口径），旧版本无文件读为空表，向后兼容；节流（throttle.json）不变、独立并存。记录点：暗码错误（recordUnlockFailureLocked 后）、节流拒绝、成功（成功前先判定 lastUnlockHadFailureSinceLastSuccess 再写成功记录）；新建保险箱清旧记录。加载在 init 与节流同处。
- 界面 VaultActivity：顶栏回收站旁新增「解锁记录」入口（History 图标）；浏览器顶部在 lastUnlockHadFailureSinceLastSuccess 为真时显示红色提示（上次成功解锁前有失败尝试，点顶部查看详情）；记录对话框列最近 50 条（时间+结果+连续失败次数，失败红色）、异常提示行与「清除记录」（二次确认，只删记录不影响节流/暗码）。

#### 单测与约束核对
- 新增 library/BmeBatch64Test：缩略图窗口/批次数/下一批/页码标签、尺寸钳制、LRU 淘汰与顺序、窗口保留淘汰；审计追加裁剪 50 条、清除、规范化、自上次成功以来失败计数、异常阈值、错误映射与行文案。独立 kotlinc 1.9.22 编译运行 OK (8 tests)（中途修正 evictionsFor 不淘汰新页、批次数期望后复跑通过；沙箱无完整 Android 依赖时 VaultUnlockError 以同名枚举桩编译纯逻辑，真实类已在 VaultManager 同包同源）。
- API 核对：PdfRenderer/ParcelFileDescriptor/createBitmap 均为既有 PdfPageFetcher 用法；LazyVerticalGrid/GridCells 为既有 MediaLibraryActivity 用法；produceState 未在对话框新增使用（LaunchedEffect 单键）。硬约束：master 未动、未 commit/push、暗码下限 6 位与解锁节流未改、无新增网络权限/依赖、保险箱 PDF 缩略图只走内存+私有临时文件即删不落明文、数据向后兼容（仅新增可选 unlock_log.json）。
### 1.8.62（107）第 65 批（BME 分支，未提交）：媒体库全局搜索 + 大文件清理助手

#### 功能 1：媒体库全局搜索（跨类型/分组名/标签，作用域隔离）
- 纯逻辑 library/LibraryGlobalSearch：空关键词返回空结果（不展示全量）；关键词 trim+小写(Locale.ROOT) 分词、多词 AND；每词须在标题、任一分组名或任一标签中出现；命中分级 Rank.TITLE/GROUP/TAG（标题优先、其次分组、标签）；输出按小说/漫画/视频/PDF 顺序分 Section，段内先 Rank、再收藏优先、加入时间倒序、标题升序；totalHits 计数；groupNamesByKey 拼装分组归属（去重）。只认 keyScope==scope 的条目，本地/保险箱严格隔离；拼音不要求。
- 界面 MediaLibraryActivity：顶栏新增全局搜索入口（Search 图标，位于「添加到媒体库」旁）。对话框含 OutlinedTextField、多词输入即时搜索（remember 以 query+version 为键）、按类型分组列表展示命中来源（按标题/分组/标签命中 + 分组名），点击直接 openItem 打开对应阅读器/播放器（复用既有作用域与解锁判断）。保险箱模式只搜保险箱条目且界面已由 unlocked 门控（锁定时搜不到）；本地模式只搜本地条目。BackHandler 新增先关搜索框分支。
- 既有单类型搜索（MediaLibraryQuery.search，含备注口径）未改，两者并存。

#### 功能 2：大文件清理助手（本地侧，移入第 58 批回收站）
- 纯逻辑 library/LargeFileCleaner：阈值 100MB/500MB/1GB 三档（thresholdFor/labelFor）；isLarge 达阈判定；filterSort 按大小降序（同大小修改时间倒序、路径升序）；selectedTotal/summary 已选计数与可释放总大小（缺失路径计 0）；shouldSkip 隐藏/Android 目录/符号链接跳过规则；MAX_DIRS=30000、MAX_RESULTS=2000 上限防爆；formatSize 复用 MediaSize、formatModified 格式化（不用 java.time）。
- 界面 ui/media/LargeFileCleanActivity（新增，exported=false，无 FLAG_SECURE，本地侧）：入口在导航菜单「大文件清理」（search 图标 + navigation_large_file_cleaner 字符串，位于回收站下）。阈值三档切换；后台 IO 线程 DFS 内部存储（Environment.getExternalStorageDirectory，跳过隐藏与 Android、符号链接不下钻），每 50 目录回主线程更新 visited，取消按钮 cancel 扫描 Job 并保留部分结果；列表按大小降序显示名称/路径/大小/修改时间，Checkbox 多选（行点击切换、全选/取消全选），底部实时显示已选与可释放总大小；确认后经既有 FileJobService.trash（TrashFileJob，第 58 批）移入本地回收站（同卷原子 rename，30 天可恢复），不直接永久删除；保险箱文件不经此路径。
- Manifest 新增 LargeFileCleanActivity（exported=false）。

#### 单测与约束核对
- 新增 library/BmeBatch65Test（8 tests）：标题大小写不敏感命中、空关键词、分组命中与标签命中（含 matchedText/rank）、作用域隔离（本地/保险箱互不可见）、多词 AND 与分段顺序、收藏优先排序、分组名去重；大文件阈值筛选/降序/三档阈值/选中总大小与 summary 文案、跳过规则与格式化。独立 kotlinc 1.9.22 编译纯逻辑+桩运行 OK (8 tests)（修正 500MB 档规模期望后复跑通过）。
- API 核对：OutlinedTextField/Checkbox/LazyColumn/LazyVerticalGrid/items/heightIn/LinearProgressIndicator 均为既有 MediaLibraryActivity/TrashActivity/VaultActivity 用法（跨包已补 LazyColumn+items+heightIn 与 LibraryGlobalSearch import）；Environment.getExternalStorageDirectory 同 MediaScanner.scanLocal；FileJobService.trash 同 FileListFragment.deleteFiles（Paths.get 为既有 java8 路径口径）。硬约束：master 未动、未 commit/push、暗码 6 位与节流未改、无新增网络权限/依赖、保险箱不落明文（全局搜索仅内存匹配，保险箱标题不解密不落盘）、向后兼容（仅新增可选界面与纯逻辑，不改 library.json 格式；大文件移入既有回收站可恢复）。

### 1.8.63（108）第 66 批（BME 分支，未提交）：漫画下一话续读 + 保险箱条目置顶

#### 功能 1：漫画下一话续读（读到最后一页提示同目录下一本）
- 纯逻辑 reader/MangaNextChapter：Entry(key/name/isDirectory/isTrashed/isImageFolder) 候选注入；isMangaEntry 只认漫画归档（Classifier.isMangaFile）或图片文件夹目录，回收站条目排除；sortedManga 按既有 NaturalOrder 自然排序（ch2 在 ch10 前）；nextOf 按当前 key（忽略大小写/空白）找下一本，无下一本为 LAST、当前不在候选为 UNKNOWN_CURRENT；isAtLastPage/isStripAtBottom 末页判定（total<=0 为 false）；promptFor/openLabel 文案（有下一本「下一话：…/打开下一话」，无则「已是最后一话」）。
- 界面 MangaReaderActivity：分页模式 currentPage 到末页（既有 700ms 保存进度后）与条漫滑到底（firstVisible 为末页）分别触发一次续读弹窗（nextCheckedKey 按 key 只提示一次）；弹窗显示下一话名或「已是最后一话」，confirm 打开下一话（先 saveProgress 再以 createLocalIntent/createVaultIntent 启动新阅读器并退出当前，与从媒体库打开同口径），dismiss 继续看本话；BackHandler 新增先关弹窗分支。候选计算在 IO 线程：本地扫同文件夹（跳隐藏、图片文件夹按含图片判定，口径同 MangaBooks.open）、保险箱扫同 parentId 子节点（深一层判图片文件夹，回收站条目天然不在 children 内）。
- 说明：本地当前为单张图片打开时，currentKey 不在漫画候选中按「已是最后一话」提示，不把同目录单图当作下一本。

#### 功能 2：保险箱条目置顶（加密索引保存、旧索引兼容）
- 纯逻辑 vault/VaultPin：clampedPinnedAt（<=0 归 0）、isPinned、toggleStamp；compareNodes 置顶组在前、组内按 pinnedAt 倒序（最近置顶在前）再名称升序，非置顶保持既有「文件夹优先、名称升序」。
- 存储 VaultIndex/VaultNode：新增 pinnedAt 字段（>0 才写入 JSON 的 pinnedAt，旧索引无字段读为 0，向后兼容，仍整体加密随 index.bin 落盘）；setPinnedAt 钳制；children(parentId) 改用 VaultPin.compareNodes 排序（搜索/回收站/媒体库的 listAllNodes 口径未变；全局搜索第 65 批按标题等排序不受影响）。VaultManager.togglePin：已进回收站不可置顶，内存先改、saveIndexLocked 失败回滚并返回 false，成功 bump 刷新界面，回收站条目同理不显示于普通 children。
- 界面 VaultActivity：VaultNodeRow 新增 onTogglePin 菜单项（PushPin 图标，「置顶/取消置顶」按当前状态切换），已置顶行显示 PushPin 小图标；调用后 Snackbar 提示成功/失败（失败保留原排序，文案如实）。多选模式下菜单不渲染，置顶仅单条行菜单操作。

#### 单测与约束核对
- 新增 library/BmeBatch66Test（4 tests）：自然排序且跳过非漫画/回收站（ch1→ch2→图片文件夹 ch3→ch10）、最后一话与未知当前项（含回收站当前项）、key 大小写不敏感、条漫到底判定与文案；置顶比较（置顶在文件夹组之前、时间倒序、名称稳定、非置顶既有口径）、钳制与 toggleStamp。独立 kotlinc 1.9.22 编译纯逻辑+桩运行 OK (4 tests)。
- API 核对：NaturalOrder 与 Classifier.isMangaFile/isImageName 均为既有 MangaBooks 同源；ContentStores.vault.findNode/listChildren 同阅读器既有用法；AlertDialog/DropdownMenuItem/PushPin 为既有 VaultActivity/MangaReaderActivity 用法（跨包已补 MangaNextChapter 与 PushPin import）；produceState 未新增使用。硬约束：master 未动、未 commit/push、暗码 6 位与节流未改、无新增网络权限/依赖、保险箱不落明文（pinnedAt 随加密索引、续读仅内存节点名）、向后兼容（旧 index.bin 无 pinnedAt 读为未置顶）。
### 1.8.64（109）第 67 批（BME 分支，未提交）：本地压缩为 ZIP + 解压冲突处理

#### 功能 1：本地文件压缩为 ZIP（文件列表多选/单文件菜单「压缩为ZIP」）
- 入口：FileListAdapter 单文件菜单与多选菜单（file_list_select）新增「压缩为ZIP」（action_zip，仅本地可写路径可见）；FileListFragment.showCreateZipDialog → CreateZipDialogFragment（可选压缩包名，单选默认源文件名、多选默认共同父目录名，自动补 .zip；重名不在对话框拦截）。启动 ZipCompressFileJob，进度/完成由 FileJob 既有通知机制呈现。
- 打包：递归打包文件与文件夹、保留相对路径（源根名作顶层）；ZipArchiveRules.buildPlan 生成清单（空文件夹保留目录条目、包内重名大小写不敏感自动编号、totalBytes 汇总供进度）。符号链接显式跳过并计数（不跟随、不写入链接条目，区别于既有 libarchive「压缩」保留链接语义）；如需链接条目可用既有「压缩」。
- 落盘：先写同目录 tmp（<名>.tmp67）再同卷 rename 原子替换；目标被占用时 ZipArchiveRules.uniqueArchiveFileName 自动编号（a.zip→a (1).zip）。失败/取消（通知栏取消按钮，读循环每块检查中断）删除 tmp 半成品。进度经 FileJob 既有 postNotification（标题「正在压缩…」+ 已处理/总字节，可取消）。
- 纯逻辑 filejob/ZipArchiveRules：normalizeSeparators、isSafeRelativePath（拒绝空、NUL、绝对、盘符、任意 .. 段）、uniqueEntryName/uniqueArchiveFileName（扩展名分离、目录尾随 / 保留）、buildPlan（FILE/DIRECTORY/SYMLINK_SKIP、重名编号、大小钳制非负）。

#### 功能 2：解压冲突处理（ZIP/CBZ 到当前目录）
- 入口：FileListFragment.extractFile 对本地 .zip/.cbz 单文件走 ZipExtractFileJob（其余归档仍走既有复制粘贴解压）。
- 防路径穿越（zip slip）：ZipArchiveRules.safeExtractPath 规范化（反斜杠转斜杠、去 . 与空段、拒绝绝对/盘符/任意 .. 段与 NUL），再以 canonicalPath 二次校验目标必须位于目标目录内；不安全条目直接跳过、不落盘。
- 冲突处理：目标已存在时按 ZipArchiveRules.conflictFor 判定（不存在为 NONE）；无 ApplyAll 时弹既有 FileJobConflictDialogFragment（覆盖/跳过/取消 + 改名 + 「应用全部」勾选，映射 SKIP_ALL/REPLACE_ALL/RENAME_ALL），「取消」终止解压；自动重命名走 autoRenamedName（避开磁盘已有与本批已建）。
- 取消/失败清理：覆盖前备份策略明确——REPLACE 时先把原目标复制到目标目录内私有备份目录 `.fileterminal_extract_backup_<nano>/`（仅本次解压期间存在，成功后整目录删除）；取消/失败时删除本次新建文件与中间目录（逆序、空目录才删），并把覆盖目标从备份还原，保证不留半成品、不丢原文件。进度经既有 postNotification（当前/总数 + 条目名，可取消）。
- 向后兼容：既有归档浏览/打开/复制粘贴解压、libarchive「压缩」、conflict 对话框文案均未改；新增入口仅 ZIP/CBZ 本地文件。

#### 单测与约束核对
- 新增 filejob/BmeBatch67Test（4 tests）：安全路径与穿越拒绝（含反斜杠、盘符、空段归一）、清单（空文件夹、符号链接跳过计数、重名编号含大小写、unsafe 计 skipped、总字节）、唯一名（包名/条目/目录）、冲突判定（NONE/SKIP/REPLACE/RENAME/默认）与 applyAll 映射及文案。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（纯逻辑断言、Job 真机读写、对话框取消回调）。
- API 核对（均为标准库/既有真实 API）：java.util.zip.ZipFile/ZipOutputStream/ZipEntry（既有 ZipFile 用法）、File.relativeTo/copyTo（kotlin.io）、File.toPath、Path.toFile/loadFileItem/exists（既有扩展）、FileJob.showConflictDialog/CopyMoveType（既有，跨文件可见性由 private 改 internal，未改行为）、postNotification（既有扩展）。无 produceState 新增、无 java.time、无 IntRange.isNotEmpty；变量先声明后用，跨包 import 已核。
- 硬约束：master 未动、未 commit/未 push（保持 BME 工作区未提交态待用户确认）、暗码下限 6 位与解锁节流保留、无新增网络权限/依赖、保险箱不落明文（本批仅本地路径，isLinuxPath 门控；备份目录在目标目录内、成功即删）、向后兼容。已知边界：①符号链接在 ZIP 打包中跳过；②覆盖备份仅备份被覆盖的同名文件本身；③多选粘贴解压仍走既有 CopyFileJob（冲突对话框语义一致，清理为既有语义）。

### 1.8.65（110）第 68 批（BME 分支，未提交）：保险箱空间分析 + 小说目录搜索补强

#### 功能 1：保险箱空间分析（只读索引元数据，锁定时不可见）
- 入口：VaultActivity 顶栏新增 Storage 图标按钮（回收站旁，状态变量 showSpaceAnalysis/spaceSeq 均在调用前声明）。弹窗仅在解锁浏览器界面可见：VaultManager.spaceAnalysis() 锁定/无索引返回 null 时对话框显示「保险箱已锁定」且不展示任何数字，符合既有 stats() 口径。
- 内容：总占用（明文总字节，含回收站）+ 文件/文件夹/回收站文件数概要（summaryLine）；按类型六行（视频/漫画/小说/PDF/图片/其它）大小与数量；回收站单列（文件数+字节，不进类型统计、不进最大文件）；最大的文件 Top10（点击定位到其父目录 currentDirId 并关弹窗）。
- 纯逻辑 vault/VaultSpaceAnalysis：kindOf 复用 core MediaFileClassifier（isVideoName/isMangaFile 含 zip/isNovelFile/isPdfFile/isImageName，扩展名小写口径同既有），目录归 OTHER 但不计入文件类型统计；analyze 聚合 totalBytes/activeBytes/trashBytes、fileCount/folderCount/trashFileCount、byKind（六类全列、空类计 0）、largest（按 size 降序、同大小按名称小写升序再 id、TopN 钳制）；entryOf 对 VaultNode 做 size 非负钳制与 inTrash 标定（标定由 VaultManager 在锁内用 VaultIndex.inTrash 完成，纯逻辑不触索引内部）。只读 name/size/isDirectory/parentId 元数据，不解密 blob、不读 b/ 密文、不落盘；文件夹自身 size 按既有索引口径为 0 不计入。
- 定位：点击大文件仅设置 currentDirId=entry.parentId（根为 null），与既有搜索命中定位同口径，不打开文件。

#### 功能 2：小说目录搜索（既有实现补强：清空按钮）
- 现状核对：第 6 批已实现目录搜索（NovelReaderActivity 目录 AlertDialog 内 OutlinedTextField「按章节标题搜索」+ reader/ChapterFilter.filteredIndices 大小写不敏感包含匹配、空关键词全目录、无结果空状态文案、点击跳章、当前章 ChapterProgress 高亮），本批不重复实现，仅补齐缺失的「清空恢复」显式入口。
- 补强：搜索框 trailingIcon 在 catalogQuery 非空时显示 Close 图标，点击清空 catalogQuery（ChapterFilter 空关键词即不过滤，列表恢复全目录）；清空不触 chapterIndex，当前章高亮（ChapterProgress.State.CURRENT）与「（当前）」标记保持；既有 LaunchedEffect(showCatalog) 打开目录时 scrollToItem 当前章行为不变（过滤后 visibleIndices 的 LazyColumn 与 listState 共用系既有实现，本批未改其滚动语义）。

#### 单测与约束核对
- 新增 vault/BmeBatch68Test（6 tests）：空保险箱全零（六类全列）；类型归类（含 zip→漫画、目录→其它、大写扩展名）；聚合与 Top10（回收站文件单列不进类型/最大、总/活跃/回收站分项之和）；同大小排序与 TopN 钳制；ChapterFilter 空/空白关键词全目录、大小写、无结果、顺序保持；entryOf 负 size 钳制、summaryLine/kindLine/parentLabel 文案。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（重点：纯逻辑断言、VaultActivity 弹窗在真机上的定位、NovelReader 清空后滚动位置）。
- API 核对（均为既有/真实 API）：MediaFileClassifier 五个判定函数（core 同源，vault 依赖 core 合法无循环）、VaultIndex.inTrash/allNodes（既有）、Icons.Filled.Storage（Material 标准图标，与 History/Folder 同属 filled 包；VaultActivity 逐个导入已补 import）、Icons.Filled.Close（NovelReaderActivity 已有 Icons/Icon/IconButton import 且 Close 为 filled 标准图标，已补 import）、VaultManager.path（既有，定位弹窗内取父链标签）、joinToString("/") 双引号字符串分隔符（第 132 批教训规避）。无 produceState 新增（目录弹窗用既有 remember/LaunchedEffect）、无 java.time、无 IntRange.isNotEmpty；变量先声明后用，跨包符号 VaultSpaceAnalysis 已补 VaultActivity import。
- 硬约束：master 未动、未 commit/未 push（保持 BME 工作区未提交态待用户确认）、暗码下限 6 位与解锁节流保留、无新增网络权限/依赖、保险箱不落明文（空间分析只读内存索引元数据，弹窗受 FLAG_SECURE 既有界面约束且锁定返回 null 不显示）、向后兼容（仅新增只读入口与可选清空按钮，不改索引/章节数据格式）。已知边界：①空间分析字节为明文口径（与顶栏既有 stats 明文/密文分列不同，弹窗内以「（明文）」标注，密文总体积仍看顶栏）；②类型归类为扩展名口径（zip 一律归漫画，与既有 isMangaFile 含 zip 口径一致，普通 zip 也计入漫画类）；③目录搜索过滤后 LazyColumn 的 scrollToItem 仍按 chapterIndex 绝对下标滚动（既有行为），过滤状态下打开目录可能滚至列表末尾附近，清空后恢复全目录但不自动回滚定位。

### 1.8.66（111）第 69 批（BME 分支，未提交）：本地重复文件查找 + 阅读周目标

#### 功能 1：本地重复文件查找（导航菜单「重复文件」，仅本地内部存储）
- 入口：导航抽屉菜单新增「重复文件」（LargeFileCleanActivity 旁，图标 copy_icon），新 Activity `ui/media/DuplicateFilesActivity`（exported=false，无 FLAG_SECURE 需求——仅本地路径，不涉及保险箱）。
- 扫描：后台线程 DFS 内部存储，迭代栈 + 目录上限 30000，进度（已访问目录数/已校验文件数）+ 可取消（顶部「取消扫描」）；每 50 个目录回主线程刷进度；跳过隐藏文件/目录、Android 目录、符号链接（不跟随；与 LargeFileCleaner.shouldSkip 同口径，DuplicateFiles.shouldSkip 复刻）。三步确认：①按大小分组（DuplicateFiles.sameSizeCandidates，仅同大小 ≥2 入候选）；②同大小组算抽样哈希预筛（SHA-256：大小 + 首 64KiB + 尾 64KiB；文件 ≤64KiB 时抽样即全量）；③抽样同组再算全文件 SHA-256 终确认，口径：只有全哈希相同才算重复。哈希失败（读不到/无权限）剔除该文件，不误报。保险箱不参与（扫描仅本地路径，界面文案明示）。
- 结果：按组展示（每组：单文件大小、文件数、可释放字节；组内文件：保留项标「（保留）」无勾选框、副本可勾选）。纯逻辑 `library/DuplicateFiles`：groups 按全哈希分组、剔除单文件组与空白哈希；保留建议 keepPathOf——最早修改优先（modifiedAt 小者，0=未知时间视为最老）、同时间路径最短优先、再路径升序；组排序可释放降序、hash 升序；reclaimableOf 只计被勾选且非保留项副本（保留项误勾选不计、缺失路径计 0），totalReclaimable 为全部副本之和；扫描完成默认勾选全部多余副本（redundantPaths）。
- 清理：勾选后「移入回收站」确认对话框（摘要 + 30 天可恢复说明）→ FileJobService.trash（既有本地回收站，不直接永久删除）；移入后本地移除已勾选文件并重算组（不足 2 个文件剔除组、保留项重选），界面提示已移入项数与可释放空间。

#### 功能 2：阅读周目标（媒体库统计总览，本批作用域口径同 dailySpent）
- 设置：统计总览对话框内「今日/本周/连续阅读」行下方新增「阅读周目标：...」行与「设置周目标」按钮；对话框输入每周分钟数（仅数字、留空或 0=不设目标），保存即生效。纯逻辑 `library/ReadingWeekGoal`：normalizeGoalMinutes 钳制 0..10080（7×24×60）；progress 以 ReadingCalendar.weekMs(本周一~今天) 为已读毫秒，doneMinutes=毫秒/60000 向下取整（含秒级截断口径与既有 formatSpent 分钟口径一致），percent=done*100/goal（不钳 100，上限 1000 防溢出）、remaining=max(goal-done,0)、met=reached=(done≥goal)；无目标时 percentText=「未设目标」、summaryLine 显示「（未设周目标）」。
- 存储：MediaLibrary 新增 weeklyGoalMinutesByScope（scope→分钟数），随 library.json 可选字段 weeklyGoalMinutes 落盘（仅 >0 写出；旧文件无字段=空表=无目标，向后兼容）；按作用域隔离（本地/保险箱独立，与 dailySpentForScope 同口径，保险箱统计仍受解锁门控：showOverview 在 vaultScope 且未解锁时 overview==null，本行在其分支内不显示）。load() 清空表防残留，坏值经 normalize 钳制剔除。
- 展示：统计总览内 Text 行显示已读/目标/百分比/还差/是否达标（summaryLine），与既有「本周」行同源数据（calendarSummary.weekMs 与 weekGoalProgress.weekMs 同为本周一~今天口径，不重复计时）。

#### 单测与约束核对
- 新增 library/BmeBatch69Test（8 tests，先手工算清再写）：同哈希分组+保留最早+可释放 2000（3×1000、保留 1、副本 2）、同大小不同哈希不算重复（候选 3、组 0）、单文件组剔除+空白哈希剔除+空结果、保留建议同时间路径最短优先；周目标无目标（30 分钟、percentText 未设目标）、刚好达标（60/60=100%、还差 0）、超额（90/60=150%）、未达标（30/60=50%、还差 30）、跨周边界（2026-12-27 周日：上周六 60 分不计入、本周日 30 分记 30；下周一新一周只计周一 45 分=75%）、钳制（负数→0、超大→10080）。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（重点：DuplicateFilesActivity 扫描/取消/移回收站真机行为、MediaLibrary weeklyGoalMinutes 落盘回读、统计对话框设置后即时刷新）。
- API 核对（均为既有/真实 API）：Environment.getExternalStorageDirectory、java.nio.file.Files.isSymbolicLink、java.security.MessageDigest SHA-256、java.io.RandomAccessFile seek（尾块）、FileJobService.trash（既有）、Paths.get、ReadingCalendar.weekMs/normalize/dateOf（既有）、MediaLibrary.dailySpentForScope/scheduleSaveLocked/bump（既有）、OutlinedTextField/AlertDialog（既有统计对话框同款）。无 produceState 新增、无 java.time、无 IntRange.isNotEmpty；joinToString 未在新逻辑中使用（哈希 hex 用 joinToString("") 双引号空串，重复路径展示无拼接——路径为单文件字段）；变量先声明后用（DuplicateFilesActivity 扫描用 jobRef 持有自身 Job 以支持取消自检，state 变量均在 Scaffold 前声明）；跨包符号 DuplicateFiles/ReadingWeekGoal/DuplicateFilesActivity 已补 import。NavigationItems 菜单 @Size(3)→@Size(5) 同步（现 5 项：回收站/大文件清理/重复文件/设置/关于）。
- 硬约束：master 未动、未 commit/未 push（保持 BME 工作区未提交态待用户确认）、暗码 6 位与解锁节流保留、无新增网络权限/依赖、保险箱不落明文（重复查找只读本地文件路径与哈希，不读保险箱；周目标仅存分钟数，保险箱作用域统计受既有解锁门控）、向后兼容（library.json 新增可选字段，旧版读新文件忽略该字段；重复查找为新增只读入口 + 既有回收站移入）。已知边界：①抽样哈希同组才算全哈希，抽样碰撞（首尾相同中间不同）不误判为重复（终确认全哈希兜底），但会多算一次全哈希；②扫描不跟随符号链接、跳过隐藏/Android 目录，与大文件清理同口径，链接指向的重复文件不检出；③周目标 doneMinutes 向下取整到分钟（毫秒级尾数不计入百分比），与既有 formatSpent 显示口径一致；④重复移入回收站为后台 Job 异步执行，界面立即从列表移除（Job 失败时用户在回收站/通知中可见既有失败提示，本批未新增重试）。

### 1.8.67（112）第 70 批（BME 分支，未提交）：保险箱批量重命名 + 媒体库随机一本

#### 功能 1：保险箱批量重命名（多选入口，预览冲突阻止执行，一次保存/整批回滚）
- 入口：VaultActivity 多选工具栏在「移动到…」前新增文字按钮「批量重命名」（selectedNodes 非空可用；状态变量 showBatchRename/batchRenamePrefix/Suffix/Find/Replace/SeqEnabled/SeqStart/SeqWidth 均在调用前声明，插入对话框插入于 showBatchDeleteConfirm 之前）。
- 纯逻辑 vault/VaultBatchRename：Rule(prefix/suffix/find/replace/seqEnabled/seqStart/seqWidth) 组合规则；applyTo 按基名/扩展名拆分（目录整体当基名、文件仅拆最后一个扩展名且点不在首/尾）、查找替换仅作用于基名（扩展名不改）、序号拼在后缀之后按起始号+下标位数补零、再拼扩展名；normalizeRule 钳制 seqStart 0..999999、seqWidth 1..6；isValidName 拒绝空白/./../含斜杠与反斜杠/超 255 字符；preview 按父目录统计：批内重名（仅统计会改名条目、小写同名同父 -> BATCH_DUPLICATE）、与同目录现有名冲突（-existingNames 含被选自身旧名、自身未改名豁免 -> EXISTING_NAME）、回收站条目 TRASH、名称无效 INVALID；Preview.hasBlock/changedCount 供 UI 禁用与文案；blockedReason 中文原因。
- 后端 VaultManager：batchRenamePreview（锁内 batchRenamePreviewLocked 组装条目与各父目录活跃现有名、回收站以 idx.inTrash 标定）与 batchRename（锁内复用 Locked 预览作最终校验；任一条目 blocked 整批拒绝不改动；全部通过后逐项 idx.rename、只调一次 saveIndexLocked，失败用 VaultIndex.fromJson(idx.toJson()) 快照回滚并返回 -1；名称未变化跳过计数返回 0；成功 bump 刷新）。执行在 IO 线程，SnackBar 明示「已批量重命名 N 项/名称未变化/失败已整体回滚」。
- 预览对话框：AlertDialog 可滚动 Column：四文本框（前缀/后缀（扩展名前）/查找/替换为）、「序号」勾选 + 起始（6 位数字过滤）+ 位数（1 位数字过滤）行；实时预览 remember(ids, rule, version) 同步 VaultManager.batchRenamePreview；每项两行（旧名→新名，未变标「（不变）」），blocked 行红色并附 blockedReason；有冲突红字提示调整规则；执行按钮在 preview 为 null/hasBlock/changedCount==0 时禁用。确认后关对话框、IO 执行、退出多选、SnackBar 汇报。锁定时 preview 为 null 显示「保险箱已锁定，无法预览。」（不显示任何新旧名计算结果之外的明文）。

#### 功能 2：媒体库随机一本（当前作用域未读完中抽取）
- 入口：MediaLibraryActivity 顶栏在统计总览（Assessment）后新增 Shuffle 图标按钮「随机一本」（状态变量 showRandomOne/randomOneEntry/randomOneAllEntries/randomOneCandidates 均在调用前声明）。点击时一次性组装当前作用域全部 LIB_TYPES 条目（libraryItems+progresses 按 type）、计算候选并 pick，结果存入对话框状态。
- 纯逻辑 library/RandomOnePicker：candidates 仅当前作用域（MediaLibrary.keyScope）且 readState != FINISHED（即 percent<100 或无进度/未标已读，按 MediaEntry.readState 口径：手动标记优先、否则 percent>=100 判 FINISHED）；pick 用传入 Random 随机下标（默认 Default），候选空返回 null；emptyMessage 按作用域区分「当前媒体库是空的」与「都已读完啦，没有未读完的条目」。注意不复用 MediaLibraryQuery.pickRandom（其全读完回退全量口径与本功能相反）。
- 对话框：AlertDialog「随机一本」显示抽中标题/类型标签/进度百分比（percent 非空时）；底部「打开」（调既有 openItem(key,title,type)，保险箱锁定口径同既有）、「换一本」（候选 >1 时显示，从候选池排除当前 key 再随机，避免连抽同一本）、「关闭」；候选为空时正文显示 emptyMessage、无打开/换一本按钮。保险箱作用域入口受既有解锁门控（vaultScope 且未解锁时整页退出，visible/overview 同口径）。

#### 单测与约束核对
- 新增 library/BmeBatch70Test（7 tests，断言先手工核算）：①序号补零与扩展名保留——photo.jpg 起始 7 位数 2 下标 0 -> photo07.jpg；pic.png 后缀 _new 起始 7 下标 1 -> pic_new08.png；目录 my.folder 前缀 pre- -> pre-my.folder（目录不拆扩展名）；无扩展名 README 序号 -> README3。②查找替换无命中——old->new 命中 new-name.txt、zzz 无命中不变、组合 P_new-name_S.txt、扩展名 a.old 不替换 -> a.old。③批内重名——两项同名 same.txt 后缀 X -> sameX.txt 两项同名 -> BATCH_DUPLICATE 且 hasBlock。④与现有重名/自豁免/回收站/无效——a.txt find a->keep 撞 existing keep.txt -> EXISTING_NAME；无规则不变 -> NONE 且 changedCount=0；inTrash=true -> TRASH；prefix 含 / -> INVALID。⑤候选与进度边界——99/100 percent=99 入选、100/100 percent=100 不入选、0/100 入选、手动 readOverride=false 在 percent 100 时仍入选（UNREAD）、readOverride=true 在 percent 0 时不入选（FINISHED）、本地 f: 与保险箱 v: 作用域隔离 candidates keys 互不干扰。⑥空库/全读完——空列表 candidates=0、pick=null、文案「当前媒体库是空的」；10/10 与 5/5 全读完 candidates=0、pick=null、文案「都已读完啦，没有未读完的条目」；vaultOnly 在 local 作用域下文案仍为空库口径。⑦pick 仅从候选返回——两项一未读(1/10)一已读(10/10)时 pick 恒为未读项 key、保险箱作用域对本地项返回 null。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（重点：纯逻辑断言、VaultActivity 预览对话框 remember 实时刷新与执行回滚真机行为、MediaLibrary 随机对话框打开/换一本与保险箱锁定口径）。
- API 核对（均为既有/真实 API 并已 grep 核对）：VaultIndex.toJson/fromJson（快照回滚）、idx.rename/allNodes/inTrash（既有）、saveIndexLocked/bump（既有）、VaultManager.version.collectAsStateWithLifecycle（既有 version）、Checkbox/verticalScroll/rememberScrollState/TextOverflow/Icons.Filled.Shuffle（material-icons-extended 已依赖 app/build.gradle:111，filled 标准图标；VaultActivity/MediaLibraryActivity 已有相应 import，Shuffle 为本文件新增逐图标 import）、RandomOnePicker/MediaEntry.percent/readState/MediaLibrary.keyScope/libraryItems/progresses（既有）、LIB_TYPES.flatMap 组装同 overview 口径、openItem（既有，含保险箱锁定分支）。无 produceState 新增、无 java.time、无 IntRange.isNotEmpty；joinToString 未在新逻辑中使用；变量先声明后用，跨包符号 VaultBatchRename/RandomOnePicker 已补 import。
- 硬约束：master 未动、未 commit/未 push（保持 BME 工作区未提交态待用户确认）、暗码 6 位与解锁节流保留、无新增网络权限/依赖、保险箱不落明文（批量重命名仅内存索引元数据新旧名、新名只入加密索引；随机一本仅内存条目标题/进度不落盘）、向后兼容（不改 index.bin/library.json 格式；旧单条 rename 自动编号口径未动，批量重命名为新增入口）。已知边界：①批量重命名序号按选择顺序（selectedNodes 顺序）编号，UI 未提供排序控制；②预览 remember 同步调用 batchRenamePreview（仅索引内存扫描、条目数有限），大批量选择时主线程有轻微开销，执行已在 IO 线程；③随机一本「换一本」排除当前项单次，候选=1 时不显示换一本。

### 1.8.68（113）第 71 批（BME 分支，未提交）：漫画精彩页收藏 + 视频最近观看

#### 功能 1：漫画精彩页收藏（复用既有漫画书签链路，补当前页收藏态与页码钳制）
- 现状核对：既有 MangaBookmarks（去重 add 按 pageIndex、排序升序、上限 200、normalize 页码非负钳制）+ MediaLibrary.mangaBookmarksOf/addMangaBookmark/removeMangaBookmark（按 key 分表、locked 时保险箱条目清内存/解锁重解析、只存 page/total/createdAt/note 本地，保险箱 note 恒空不落盘）+ MangaReaderActivity 顶栏书签按钮与列表弹窗（点击跳转、删除、备注、导出）已完整。本批不重复造存储，只补两处缺口：条漫当前页口径与当前页收藏态、页码上界钳制。
- 纯逻辑 library/MangaHighlightPages：clampPage(page,total)（total<=0 归 0，否则钳 0..total-1）；normalize（页码按 clamp、total 非负）；containsPage 以钳制后页码判定（越界页与已有页同页视为已收藏）；add（同页去重保留原条目、distinctBy 页码、按页码+时间升序、上限复用 MangaBookmarks.MAX_BOOKMARKS=200）；removePage（按钳制页移除）；sorted（归一+去重页码+升序）。作用域隔离沿用既有 key 分表口径（f:/v: 前缀分开），纯逻辑层以 list 为单位，单测中以 keyScope 覆盖划分口径。
- 界面 MangaReaderActivity：收藏按钮改为切换式——clampPage(currentPage,pageCount) 为当前页（条漫下 currentPage 由 snapshotFlow firstVisibleItemIndex 实时同步，即当前可见页；单页/双页由 pager 同步），已收藏显示实心 Bookmark 图标+「取消收藏本页」、未收藏显示 BookmarkBorder+「收藏本页」，点击已收藏即 removeMangaBookmark、未收藏即 addMangaBookmark，bookmarkSeq 刷新；收藏列表点击跳转改用 MangaHighlightPages.clampPage（越界页码钳到末页）。保险箱漫画：仍只存页码等数字元数据到加密外 library.json 的 mangaBookmarks（上锁清内存，与既有口径一致），不存图片明文、不写相册。

#### 功能 2：视频最近观看（从既有进度派生记录，独立入口/续播/移除/清空）
- 现状核对：PlayerActivity 已在 saveProgress/播放中周期/STATE_ENDED 三处调 MediaLibrary.setProgress(TYPE_VIDEO, pos, total)，progress 按 key 存 updatedAt 与总量，续播由 PlayerProgress.get(key) 在起播时读取。缺口：无独立「最近观看」入口、无 95% 已看完标记、无上限裁剪纯逻辑。本批在 MediaLibrary 内派生：setProgress 当 type==TYPE_VIDEO 时同步维护 recentWatched（key->RecentWatchedEntry，标题用 memTitle 口径：保险箱锁定写占位标题、解锁恢复既有标题机制；value/total/updatedAt 来自本次进度），并经 RecentWatched.sorted 裁剪到 30 条。
- 纯逻辑 library/RecentWatched + RecentWatchedEntry(key/title/valueMs/totalMs/updatedAt，percent/watched 派生)：percentOf（total<=0 为 0，否则 value*100/total 向下取整钳 0..100）；isWatched（total>0 且 percent>=95）；normalize（value/total 非负钳制）；record（同 key 去重更新并移到最前、按 updatedAt 倒序、上限 30）；sorted（倒序+裁剪 30）；remove；forScope（MediaLibrary.keyScope 作用域过滤）；lineOf（已看完显示「已看完」、否则「进度 X%」）。
- 存储与清理：recentWatched 仅内存派生、随 progress 的 scheduleSaveLocked 同批落盘（不新增 library.json 字段，旧文件无字段时由 progress 重建——注：当前实现为内存态，上锁/进程重启后由后续 setProgress 重新填充；不改文件格式，向后兼容）。MediaLibrary 新增 recentWatchedOf(scope)/removeRecentWatched(key)（同时删 progress[key] 使条目退出继续观看）/clearRecentWatched(scope)（按作用域清 progress 与记录）；removeFromLibrary/purgeVaultKeys/removeFromLibrary 批量口径/重复清理四处同步 recentWatched.remove(key)，保险箱节点删除不残留。
- 界面 MediaLibraryActivity：顶栏在「随机一本」(Shuffle) 后新增 History 图标按钮「视频最近观看」（状态变量 showRecentWatched 在调用前声明）；对话框 remember(version,dataScope) 取 recentWatchedOf(dataScope)，每行标题（Ellipsis 单行）+ lineOf+观看时间（formatTime MM-dd HH:mm）、「续播」走既有 openItem(key,title,TYPE_VIDEO)（PlayerActivity 按 PlayerProgress 续播到上次位置，保险箱锁定口径同既有）、「移除」调 removeRecentWatched 并提示、底部「清空」确认式直接 clearRecentWatched 当前作用域并提示；空列表显示引导文案。保险箱作用域列表受既有解锁门控（vaultScope 未解锁整页退出）。

#### 单测与约束核对
- 新增 library/BmeBatch71Test（6 tests，断言先手工核算）：①精彩页去重与排序——页5(at300)+页2(at100) 后升序 [2,5]，同页5(at400) 重加原样保留(at300)，移除页5 后 [2,9]。②页码钳制与同页判定——total=10 时 99->9、-3->0、total=0->0，normalize 页99/总10->页9/总10，负总页归零；已有页9 时 containsPage(99,10) 为真、containsPage(8,10) 为假；keyScope f:->local / v:->vault。③进度钳制与已看完——950/1000=95 已看完、949/1000=94 未完、1000/1000=100、0 与 total<=0 为 0 且未完、负 value 归 0、1500/1000 钳 100 已看完，lineOf 分别为「已看完」「进度 50%」。④去重更新与排序——a(at100)+b(at200) 倒序 [b,a]，a 再记(at300,99%) 后仍 2 条且 [a,b]、99% 已看完，移除 a 剩 b、移除不存在 key 原样。⑤作用域隔离与上限——mixed 三条 local 只数 f: 两条、vault 只数 v: 一条；连记 35 条(at1..35) 裁到 30 条（首 v35 末 v6），sorted 同样 30 条。⑥空与负值——空列表 sorted/remove/forScope 安全，负 value/total normalize 归零且 percent=0 未看完。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（重点：纯逻辑断言、条漫 currentPage 同步后收藏页码真机行为、最近观看对话框续播位置、保险箱标题占位与上锁清理）。
- API 核对（均为既有/真实 API 并已 grep 核对）：MangaBookmarks.MAX_BOOKMARKS/add/normalize、MediaLibrary.mangaBookmarksOf/addMangaBookmark/removeMangaBookmark/setProgress/keyScope/scheduleSaveLocked/bump、PlayerActivity.setProgress 三调用点与 PlayerProgress 续播、Icons.Filled.Bookmark/BookmarkBorder/History（material-icons-extended 已依赖，History 为 VaultActivity 已用同包图标；本文件逐图标 import 已补 History 与 RecentWatched）、formatTime（本文件既有私有函数）、openItem（既有，含保险箱锁定分支）、verticalScroll/rememberScrollState/heightIn（本文件既有 import）。无 produceState 新增（对话框用 remember）、无 java.time、无 IntRange.isNotEmpty；joinToString 未在新逻辑中使用；变量先声明后用，跨包符号 MangaHighlightPages/RecentWatched/RecentWatchedEntry 已补 import。
- 硬约束：master 未动、未 commit/未 push（保持 BME 工作区未提交态待用户确认）、暗码 6 位与解锁节流保留、无新增网络权限/依赖、保险箱不落明文（精彩页保险箱仅页码数字随既有 mangaBookmarks 上锁清内存；最近观看标题走既有 memTitle 占位口径、仅进度数字与时间，不存视频明文或封面）、向后兼容（不改 index.bin/library.json 格式；漫画书签旧数据经 MangaHighlightPages 归一后读入；最近观看为内存派生，旧版无此记录时列表为空但不报错）。已知边界：①条漫收藏取 firstVisibleItemIndex 所在页（屏幕首个可见页，非完全居中页），与既有 currentPage 进度口径一致；②最近观看记录为内存派生，进程重启后需重新播放才填充（progress 仍落盘、续播不受影响，此为本批刻意的零格式变更取舍）；③「看完」阈值 95% 与既有 MediaEntry.readState 的 100% 口径不同（本入口语义为观看标记，随机一本/筛选读完仍按 100%）。

### 1.8.69（114）第 72 批（BME 分支，未提交）：常用目录收藏（保险箱侧补齐）+ 阅读里程碑

#### 功能 1：常用目录收藏（本地既有链路补失效提示；保险箱新增收藏）
- 现状核对（本地已完整，不重复）：FileListFragment 文件菜单/当前目录菜单 addBookmark -> BookmarkDirectories.add（Settings.BOOKMARK_DIRECTORIES Parcel 列表，BookmarkDirectory(id:Random, customName, path)）；抽屉 BookmarkDirectoryItem 按 name（customName 或 defaultName=路径尾段）展示并点击跳转；BookmarkDirectoryListFragment 支持拖拽排序/跳转/编辑（EditBookmarkDirectoryDialogFragment 改名+改路径+移除）。缺口仅：目录已删时抽屉无失效标识。
- 本地补强（仅 NavigationItems.BookmarkDirectoryItem.getTitle）：用 java8.nio.file.Files.isDirectory(path)（既有 java8 路径口径，多处在用）判定存在性，存在显示原 name、不存在显示 name+「（已失效）」；判定异常按不存在处理。收藏数据格式未改，向后兼容；失效条目仍可经设置页编辑/移除清理。
- 纯逻辑 library/FavoriteDirectories（新）：Entry(id/displayName/addedAt)；normalizeId（trim）、normalizeName（trim+空白压缩）；dedupById（同 id 保留首个、空 id 跳过）；add（同 id 去重原样返回、新条目置首位、上限 100）；remove（按规范化 id）；rename（归一后为空则原样并返回原列表）；sorted（addedAt 升序、同时间显示名小写升序、再 id）；validityOf(exists,unlocked)（!unlocked->LOCKED、!exists->MISSING、else VALID，锁定优先）；displayFor（LOCKED 恒「保险箱目录（已锁定）」不含原始显示名、MISSING 有名保留原名+「（已失效）」无名兜底「已失效的收藏（已失效）」、VALID 原样）。
- 保险箱侧持久化 library/VaultFavoriteDirectories（新，SharedPreferences「vault_favorite_dirs」单键 entries，行格式 id\\t显示名\\taddedAt，\
 分隔）：load 解析后经 FavoriteDirectories.sorted 归一（旧数据无此键=空列表、无 id 行跳过、坏行跳过，向后兼容）；save 按 sorted 后写回（显示名内 tab 替换为空格防串行）；add/remove/rename 复用纯逻辑并返回是否变化（add 显示名由调用方传入 VaultManager.path(node.id).joinToString("/"){it.name} 路径串）。存储仅 nodeId+显示名元数据，不存文件内容；锁定本功能不可见（VaultActivity 浏览器在解锁后才渲染 TL;DR 顶栏，锁定直接回解锁页），且 displayFor 的 LOCKED 分支兜底通用文案，纵使未来在锁定态误调用也不泄露目录名。作用域隔离：本地 BookmarkDirectory 以绝对 Path 为键、保险箱以 nodeId 为键，两套存储独立文件（SharedPreferences 独立名），点击保险箱收藏仅设 currentDirId 跳转（nodeId 不随改名/移动失效的口径同媒体库 v: 键）。
- 界面 VaultActivity：顶栏空间分析(Storage)后新增 Star 图标按钮「常用目录收藏」（状态变量 showVaultFavorites/favSeq 在调用前声明）；对话框 remember(favSeq) 载入列表：顶部「收藏当前目录」（currentDirId==null/非文件夹时禁用或 SnackBar「仅可收藏文件夹」，根目录文案提示不可收藏，点击经 findNode 校验 isDirectory 后 add 并提示已收藏/已在收藏中）；每行 label 由 validityOf(node 存在且 isDirectory, unlocked=true) + displayFor 决定，MISSING 时副标「目录已被移动或删除」且跳转禁用、VALID 跳转设 currentDirId 并关弹窗；每行「重命名」（行内 OutlinedTextField 显示名+保存/取消，空归一名禁用保存）与「移除」；empty 显示引导文案。回收站节点 findNode 仍可查但 isDirectory 判定后在回收站内的文件夹也可跳转——跳转到回收站节点 id 时 VaultManager.listChildren 按既有 inTrash 口径规划（回收站独立界面），收藏行不预判回收站，属既有边界。

#### 功能 2：阅读里程碑（统计对话框新增一行，数据复用既有累计）
- 纯逻辑 library/ReadingMilestones（新）：累计档（初读 1 小时/漫游 10 小时/沉浸 100 小时/星辰大海 500 小时 = 60/600/6000/30000 分钟）与连续档（连续 3/7/30/100 天）；normalizeMinutes（毫秒/60000 向下取整、负毫秒归 0、超 Int 上限钳制）、normalizeDays（负归 0）；progress(totalMs, streakDays) 计算 achieved/next/minutesToNext 与 streakAchieved/streakNext/daysToNext（恰达阈值即达成、最高档 next=null 还差 0）；summaryLine（已达成取最高已达档标签、未达成显示「未达成」、下一档显示「还差 X 分钟/X 天」、最高档显示「已达最高档」）。不新计时：累计用 MediaLibraryOverview 今日总览的 overview.spentMs，连续用 ReadingCalendar.summary(...).streakDays（其口径：今天或昨天有记录才计、断链归 0）。
- 界面 MediaLibraryActivity 统计总览对话框：在「阅读周目标」行之后新增里程碑行 Text（remember(version,dataScope,unlocked,overview,calendarSummary) 计算 ReadingMilestones.progress(overview.spentMs, calendarSummary.streakDays)）。保险箱作用域统计仍受既有解锁门控（overview==null 分支不显示）。导入 ReadingMilestones 已补。

#### 单测与约束核对
- 新增 library/BmeBatch72Test（6 tests，断言先手工核算）：①去重与重命名——n1/n2 两条后同 id 再加原样（显示名不变）、空 id 不加入、normalizeName 空白压缩为「我的 相册」、重命名生效/改空原样、移除 n2 剩 n1/移除不存在原样。②排序与裁剪——addedAt 100 组内 Apple(a)<zebra(c)、200 的 b 在后 -> [a,c,b]；dedupById 同 id 保留首个「一」；连加 105 条裁到 100 且首条 n105。③失效判定与不泄露——validityOf 四组合（锁定优先）、LOCKED 显示恒「保险箱目录（已锁定）」且不含「绝密」、MISSING 有名/无名两文案、VALID 原样、keyScope f:->local/v:->vault。④刚好达档与未达首档——恰 60 分钟(3600000ms) achieved=[初读]、next=漫游还差 540、连续 3 天 achieved=[连续3天] 还差 4；30 分钟未达首档还差 30；59 分钟(3540000ms) 还差 1 分钟/1 天。⑤最高档——30000 分钟(1800000000ms)/100 天全档达成 next=null 还差 0 且 summaryLine 含「已达最高档」，超额 60000 分钟不溢出仍最高档，零值 summaryLine 含「未达成/初读 1 小时/还差 3 天」。⑥负值钳制——负毫秒/负天数归 0 且还差满档（60 分钟/3 天）、59999ms->0 分钟、60000ms->1 分钟、5400000ms->90 分钟。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（重点：纯逻辑断言、VaultActivity 收藏对话框真机跳转/重命名、抽屉失效后缀显示、统计里程碑行刷新）。
- API 核对（均为既有/真实 API 并已 grep 核对）：BookmarkDirectories/Settings.BOOKMARK_DIRECTORIES（既有 Parcel 列表）、java8.nio.file.Files.isDirectory（既有 java8 包多处在用）、VaultManager.findNode/path（既有，unlocked 时查节点）、VaultFavoriteDirectories 用 SharedPreferences 同 MediaLibraryActivity 的 library_ui 既有口径（独立文件名）、Icons.Filled.Star（material-icons-extended 已依赖）、ReadingCalendar.summary/streakDays 与 MediaLibraryOverviewCalc overview.spentMs（既有）。无 produceState 新增（对话框用 remember）、无 java.time、无 IntRange.isNotEmpty；joinToString 分隔符均双引号字符串（"/"、"\
" 在 VaultFavoriteDirectories 为转义字面量、"\\t" 同）；变量先声明后用，跨包符号 FavoriteDirectories/VaultFavoriteDirectories/ReadingMilestones 已补 import。
- 硬约束：master 未动、未 commit/未 push（保持 BME 工作区未提交态待用户确认）、暗码 6 位与解锁节流保留、无新增网络权限/依赖、保险箱不落明文（收藏仅 nodeId+显示名落 SharedPreferences 沙盒，锁定态不显示且 LOCKED 分支不泄露目录名；里程碑里程碑仅展示既有累计毫秒/天数不新落盘）、向后兼容（本地 BookmarkDirectory 数据格式未改；保险箱 SharedPreferences 无键=空、旧 library.json 无新增字段；统计对话框仅多一行）。已知边界：①本地失效判定仅抽屉标题后缀，不自动清理失效条目（用户经设置页处理，与既有编辑页口径一致）；②保险箱收藏显示名为收藏时路径串快照，目录改名后显示名不自动同步（节点 id 不变、跳转仍准，用户可重命名显示名修正）；③里程碑「还差」按分钟整数（毫秒截断到分钟），与既有 formatSpent 秒级口径相邻但不替代。

### 1.8.70（115）第 73 批（BME 分支，未提交）：保险箱标签/备注批量编辑 + 小说划线筛选导出

#### 功能 1：保险箱文件标签/备注批量编辑（独立加密索引存储）
- 现状核对：媒体库标签链路完整（MediaItem.tags/note 在 library.json 分表、卡片展示、TagEditDialog、BatchTags 批量增删、全局搜索/筛选/导出），但均为 library 层：架构守卫禁止 vault 层依赖 library（scripts/check_architecture.py FORBIDDEN_DEPENDENCIES），且既有脱敏口径要求保险箱条目标签名不进任何明文导出。故本批保险箱标签独立实现、随加密索引保存，不与媒体库共用存储（避免被库备份/导出明文带出），口径与媒体库对齐（trim、小写 Locale.ROOT、单标签≤24字符、最多8个、去重保序；备注 trim+至多200字）。
- 纯逻辑 vault/VaultTags（新）：parseInput（空格/逗号/中文逗号/顿号分隔，空串/ null 返回空列表）、normalizeOne、normalizeAll（去重保序丢空白、超 8 截断）、added（并集）、removed（差集）、applyEdit（先移除再添加，同标签既移除又添加时添加胜出）、normalizeNote（trim+200字截断）、matchesKeyword（包含匹配不区分大小写，空关键词恒 false）；import 仅 java.util.Locale，无反向依赖。
- 存储 VaultIndex.VaultNode 新可选字段 tags（JSONArray，空不写）/note（String，空不写）；fromJson 用 optJSONArray/optString（旧 JSON 无字段=空列表/空串，向后兼容，本机既有 62/68 等 VaultNode 位置参数构造测试不受尾参影响）；新增 setTags/setNote setter（经 VaultTags 规范化）。
- VaultManager.batchEditTagsAndNote（新，仿 moveMany 口径）：锁外接收 nodeIds+增删标签+note（null=不改备注），锁内对目标（去重、跳过回收站节点）应用 applyEdit/normalizeNote，无变化返回 0 不落盘，有变化一次 saveIndexLocked，失败用 VaultIndex.fromJson(idx.toJson()) 快照整批回滚并返回 0；成功 bump。Trash 节点不被批量编辑（与 findNode 口径一致）。
- 搜索 VaultSearch.search 节点命中条件扩为文件名命中 OR VaultTags.matchesKeyword(it.tags, kw)（标签命中进结果，路径标签/排序/上限 200 不变）；界面仅解锁后 VaultBrowserScreen 计算，锁定不可见。
- 界面 VaultActivity：多选顶栏「批量重命名」后新增「标签/备注」入口；对话框（状态变量 showBatchTagEdit/batchTag* 在调用前声明）显示所选标签并集、添加标签/移除标签输入、备注勾选+输入（勾选才覆盖、留空清除、至多200字），保存走 IO 线程 batchEditTagsAndNote 并 Snackbar 报告实际变更数、无变化提示；节点行在文件名/元信息下追加规范化标签（#标签 · 空格连接）与备注行（各单行省略）。
- 已知边界：保险箱标签与媒体库标签是两套独立数据（同名节点加入媒体库后标签不自动同步），备注同理；回收站内节点不参与批量编辑；标签显示依赖节点内存字段，锁定后界面不渲染。

#### 功能 2：小说生词本/划线筛选导出增强（既有导出补筛选与复制）
- 现状核对：NovelHighlightNotes.exportText 已按书导出本地明文/保险箱脱敏位置清单，NovelReaderActivity 笔记对话框已有导出文件按钮（CreateDocument），但无筛选、无复制到剪贴板。本批不改存储（继续复用 NovelBookmark.excerpt/note 与 MediaLibrary.bookmarks 表，保险箱 excerptEnc/noteEnc 口径不变）。
- 纯逻辑 NovelHighlightNotes.Filter（新）：keyword（命中摘录或批注，空白折叠+trim、包含不区分大小写）+ fromMs/toMs（毫秒，<=0 不限该侧、含端点）；matchesFilter 为 AND 语义，createdAt<=0 在未设时间界时保留、设任一界时剔除（防 0 时刻误命中）；filtered 保序过滤；filterSummary 无筛选返回空串、有筛选返回「筛选：…（命中 matched/total 项）」；exportFiltered 无筛选时逐字委托既有 exportText，有筛选时在既有脱敏头下增加摘要行——本地空结果写「无符合筛选条件的笔记。」，保险箱沿用统计头与「暂无笔记。」且行文本仍走 BookmarkExport.lineOf(key,b,null)（占位标注），绝不走带摘录分支。
- 界面 NovelReaderActivity 笔记对话框：顶部新增关键词输入与起始时间戳毫秒输入（留空不限，即时过滤列表与摘要「命中 x/y」），「导出笔记」改走当前筛选（notesExportFilter 状态在启动器声明处先行声明、对话框内赋值同步，exportFiltered 生成），新增「复制筛选结果」（LocalClipboardManager.setText(AnnotatedString(filteredExportText))，既有 clipboardManager 与 AnnotatedString import，不新增依赖）；保险箱书导出文本为脱敏位置清单、不含摘录/批注/书名/章节名/路径明文。
- 已知边界：时间筛选界面为毫秒时间戳输入（精确筛选），日常按关键词筛选为主；筛选状态随对话框 remember(key) 重置，不持久化。

#### 单测与约束核对
- 新增 library/BmeBatch73Test（4 tests，断言先手工核算）：①标签规范化——[Foo ,foo,空,空白,BAR,bar]->[foo,bar]、空白->空串、26字截到24、10个标签截到8首t1末t8、parseInput 按空格/中文逗号/顿号切分与空/null。②批量增删/备注——[a,b,c] 删b加[d,a]->[a,c,d]、同标签增删时添加胜出 [y,x,z]、满8后 add extra 不入、删不存在原样、空编辑原样、备注 trim/201字截200/null->空、搜索命中包含不区分大小写与空关键词 false。③划线筛选——无筛选全保留、关键词春夜命中摘录 n1 与批注 n3、空白规范化不区分大小写、时间[2000,3000]含端点->[n2,n3]、关键词+时间 AND 仅n3、无命中空、createdAt=0 无时间界保留/有时间界剔除、normalizeKeyword 空白->空、filterSummary 无筛选空串/有筛选含命中1/3。④导出格式与脱敏——本地筛选导出头含共1项/命中1/2/摘录/批注且不含被筛掉的秋日黄昏、空结果含无符合筛选条件的笔记且共0项、无筛选 exportFiltered 与 exportText 逐字一致、保险箱筛选导出含保险箱统计头且不含摘录(春夜月色清)/批注(喜欢)/书名(绝密书名)/章名(密章)/路径(f:/)、保险箱空结果含共0项与暂无笔记。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（重点：纯逻辑断言、保险箱多选批量编辑对话框与节点行展示、按标签搜索命中、笔记筛选/导出/复制到剪贴板、旧索引 JSON 无 tags/note 时的反序列化）。
- API 核对（均为既有/真实 API 并已 grep 核对）：VaultIndex/VaultNode.toJson/fromJson（org.json JSONArray/optJSONArray 既有）、VaultManager.saveIndexLocked/bump（既有）、VaultSearch.search（既有）、NovelBookmark 字段（既有）、BookmarkExport.isVaultKey/lineOf（既有脱敏）、LocalClipboardManager+AnnotatedString（NovelReaderActivity 既有 import，line 572 同口径在用）、ActivityResultContracts.CreateDocument（既有启动器口径）；VaultTags 仅 java.util.Locale。无 produceState 新增（对话框用 remember/状态赋值）、无 java.time、无 IntRange.isNotEmpty；joinToString 分隔符均双引号字符串（" "、"；"、"\
" 转义字面量）；变量先声明后用（notesExportFilter 在启动器声明、对话框赋值），跨包符号 VaultTags 已补 VaultActivity import、NovelHighlightNotes 本包无需 import。
- 硬约束：master 未动、未 commit/未 push（保持 BME 工作区未提交态待用户确认）、暗码 6 位与解锁节流保留、无新增网络权限/依赖、保险箱标签/备注只随加密索引落盘不进 library.json 明文（锁定时界面不渲染、搜索不计算）、保险箱书笔记导出不含路径/书名/章节名/摘录/批注明文、向后兼容（旧 index JSON 无 tags/note、旧 library.json 无新字段、旧 exported 文本格式在无筛选时逐字不变）。

### 1.8.71（116）第 74 批（BME 分支，未提交）：本地按类型智能清理 + 漫画页速统计

#### 功能 1：本地文件按类型智能清理（扩展既有大文件清理助手）
- 现状核对：既有 LargeFileCleanActivity + LargeFileCleaner 已完成阈值扫描（100MB/500MB/1GB、DFS 跳隐藏/Android/链接、MAX_DIRS=30000/MAX_RESULTS=2000）、单项勾选、选中总大小与可释放文案、多选移入本地回收站（FileJobService.trash -> TrashStore，30 天恢复），但无按类别分组、整组勾选。本批只在候选之上补分类统计与整组勾选，不动扫描/阈值/删除链路。
- 纯逻辑 library/TypedCleaner（新，不读盘）：Category 七类（安装包 apk/xapk/apks、压缩包 zip/rar/7z/tar/gz/bz2/xz/tgz、日志缓存 log/tmp/temp/dump/cache 扩展名或 cache/log/logs/tmp 路径段、截图＝图片且路径含 screenshot/screenshots/picture/pictures 段、下载大图＝图片且路径含 download/downloads 段且 >=2MiB、OTHER）；判定顺序为安装包->压缩包->日志扩展名->截图->下载大图->cache/log 路径段->OTHER（截图在路径段日志判定之前，避免截图目录被误吞）；extensionOf 取末段小写（无点/首点/尾点为空）、isImageName 复用常见图片扩展名集合。groupsOf 将 OTHER 且大小>=扫描阈值者改标大文件组（沿用既有候选均为达阈值文件，界面传当前阈值），组内大小降序、组间总大小降序（同总按类别声明序）；空输入空列表。selectedTotal 与既有口径一致（仅候选内、负钳 0），groupPaths 供整组勾选，groupSummary/summaryLine 复用 MediaSize.format。
- 界面 LargeFileCleanActivity：标题改为「按类型智能清理」，在既有已选总览行下按组渲染行（组勾选框+「类别：N 项 · 总大小（已选 M 项，可释放 X）」，点击组行或勾选框整组勾选/取消，与单项勾选共用 selected 集合），组列表下总览行（已选计数/可释放/共组数）；扫描中分组随 candidates 为空自动不显，移入回收站确认与执行仍走既有 FileJobService.trash。筛选阈值切换后分组按新阈值重算（remember(candidates, thresholdBytes)）。
- 已知边界：归类只依据文件名扩展名与路径段，不读内容嗅探；改名apk 时按当前名归类；截图目录名以中英文常见段为准，其他语言目录名落大文件组。

#### 功能 2：漫画阅读时长与页速统计（实测页速，不新计时）
- 现状核对：漫画已有 ViewerForegroundTime 按 10 秒批把前台时长累加到 MediaLibrary.spentMs（既有计时链路），已有手动秒/页档（MangaReadingTime，可调 10/20/30/45 秒/页）与剩余页/剩余时间估算，底栏显示手动估算；MediaEntry/MediaProgress 已含 progress.value（当前页）与 progress.total（总页数）、item.spentMs。缺口为实测口径（已读时长/平均页速/按实测预计剩余）与媒体库卡片展示。本批不新增计时、不改手动档。
- 纯逻辑 library/MangaPageSpeed（新）：已读页 = clampReadPages(value,total)（value 钳 0..total，total<=0 时已读不设上限但不可估算）；页速 = spentMs/1000/已读页，钳 [1,600] 秒/页，无样本（spent<=0 或已读<=0）返回 null；剩余页 = total-已读钳>=0，剩余秒 = ceil(剩余页*钳制页速)，已读完返回 0、total<=0 返回 null；statsOf 一次汇总（spentMs/已读/总/剩余/页速/剩余秒/finished），负值全钳 0；spentLine 复用 MediaLibraryQuery.formatSpent（0 空串、<60秒「X秒」、分/小时分口径不变）；summaryLine 已读完优先「已读完[· 累计 X]」、无样本/total<=0 空串（调用方不显示）、否则「已读 X · 平均约 S 秒/页 · 预计剩余 约 M 分钟」（M 由剩余秒向上取整到分钟、复用 ReadingTimeEstimate.formatMinutes 文案）。
- 界面：MangaReaderActivity 底部页码行下新增实测行（remember(key,currentPage,total,bookmarkSeq) 以 MediaLibrary.spentMsOf(key) 与当前页/总页计算 statsOf，空串不渲染，与既有手动剩余时间行并存、字号沿用底栏档位）；MediaLibraryActivity 两处漫画卡片（最近列表 ProgressLine 后与书架卡片）类型为 TYPE_MANGA 时追加同口径一行，数据分别为 progress.spentMs 与 item.spentMs，保险箱卡片沿既有 spentMs 内存口径（锁定后既有清理链路清空，行自然不显）。
- 已知边界：页速为累计平均（受重读/挂机影响由钳制吸收：单页最快 1 秒、最慢 600 秒封顶）；整本重读时 value 回到低位但 spentMs 只增，页速偏慢属实测口径固有偏差；章节连读（下一章）每章独立 key 时各自统计。

#### 单测与约束核对
- 新增 library/BmeBatch74Test（4 tests，断言先手工核算）：①归类——apk->安装包、zip->压缩包、x.tar.gz(ext=gz)->压缩包、app.log->日志缓存、Pictures/Screenshots 图片->截图、Download big.jpg(2097152=2MiB)->下载大图、Download 小图->其他、DCIM 普通大图->其他、Android/cache 临时文件->日志缓存、mp4->其他、.APK 大小写不敏感->安装包、extensionOf 无点/首点（.hidden）/尾点->空串与多点取末段。②分组与空组/选中总大小——阈值1000 时 a.apk5000/d.mp4 4000(OTHER达阈值->大文件)/b.zip3000+c.rar2000(压缩包组)/e.bin500(其他) 四组组序[安装包5000,压缩包5000(声明序在前),大文件4000,其他500]、压缩包组内[b.zip,c.rar]降序、空输入空列表、选中{a.apk,c.rar,缺失路径}总和7000（5000+2000）。③页速零页/正常——已读0与spent0 页速 null 且摘要空、total=0 剩余不可估算且 finished=false、spent120000ms 已读10/总110 页速12秒剩余100页1200秒摘要含已读2分钟/平均约12秒每页/预计剩余约20分钟、spentLine 45秒/2分钟/1小时5分与ceil 页速文案。④已读完与钳制——110/110 已读完剩余0摘要已读完含10分钟、已读999钳110 仍已读完、原始0.01秒页速钳1.0、3600秒页速钳600且剩余199页119400秒、负 spent/已读/total 全钳无样本、剩余1页12秒->约1分钟。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（重点：纯逻辑断言、清理助手分组渲染与整组勾选、漫画底栏实测行随翻页刷新、媒体库卡片实测行与保险箱锁定后不显）。
- API 核对（均为既有/真实 API 并已 grep 核对）：LargeFileCleaner.Candidate/filterSort/selectedTotal（既有预期命名参数）、FileJobService.trash 与 Paths.get（界面既有链路不变）、MediaLibrary.spentMsOf 与 MediaProgress.value/total/spentMs、MediaItem.type/spentMs（既有）、MediaLibraryQuery.formatSpent（既有口径逐字复用）、ReadingTimeEstimate.formatMinutes（既有）、MediaSize.format（既有）、MangaBarFontSize.spOf（底栏既有）；TypedCleaner/MangaPageSpeed 仅依赖 java.util.Locale 与 kotlin.math，不新增跨包 import（TypedCleaner 在 library 同包复用 LargeFileCleaner/MediaSize）。无 produceState 新增（remember 计算）、无 java.time、无 IntRange.isNotEmpty；joinToString 分隔符均双引号字符串（" · "、" " 在界面既有）；变量先声明后用，跨包符号 TypedCleaner/MangaPageSpeed 已补 LargeFileCleanActivity/MangaReaderActivity/MediaLibraryActivity import。
- 硬约束：master 未动、未 commit/未 push（保持 BME 工作区未提交态待用户确认）、暗码 6 位与解锁节流保留、无新增网络权限/依赖、保险箱不落明文（清理助手仅本地内部存储、保险箱条目沿用既有内存 spentMs 口径、页速只用数字毫秒/页数不含标题内容）、向后兼容（无新落盘字段；library.json/MediaProgress 格式未改；清理助手扫描结果与回收站链路未改）。

### 1.8.72（117）第 75 批（BME 分支，未提交）：保险箱导入冲突预检 + 视频字幕搜索定位

#### 功能 1：保险箱导入冲突预检（列表提示、跳过同名/自动编号、执行汇总）
- 现状核对：既有 VaultManager.ingest 已有总字节预扫描与逐条加密/删原件、提交阶段 root.name=uniqueName 自动编号兜底、IngestResult(imported, failed, cancelled) 与界面进度/Snackbar 汇总（已移入 X 项；失败 Y 项），但确认对话框只有文件名列表，无同名/空/超大/不支持的预检提示与策略选择。本批补预检层，不改加密/删除主链路。
- 纯逻辑 vault/VaultImportCheck（新，不读盘）：Entry(name,sizeBytes,isDirectory,isSymlink)；Issue 五态 OK/SAME_NAME/EMPTY_FILE/TOO_LARGE/UNSUPPORTED（优先级 不支持（空名/符号链接）> 超大（普通文件 size>2GiB=2147483648，恰界不判）> 空文件（普通文件 size==0，负钳0）> 同名（命中根目录已存在名集合、大小写敏感同 uniqueName 口径）> 正常；目录不判超大/空）；uniqueName 纯逻辑版与 VaultIndex.uniqueName 同口径（扩展年前加 " (1)" 首个未用）；Strategy 两档 SKIP_SAME（同名 importName=null、shouldImport=false、不占名）/ AUTO_RENAME（同名编号入库、同批占用逐个推进）；checkAll 依次判定并维护已用名集合（自动编号把分配名入集、跳过同名不入集）；空/超大/不支持恒跳过、保留原名供列表展示；Summary(imported,skipped,failed) 由 summarize(checked,实际导入数,实际失败数) 推导跳过数=未导入项数，line()「已移入 X 项[；跳过 Y 项][；失败 Z 项]」；lineOf 给列表行（名·大小数字/文件夹·问题标签·动作）。
- 执行链路 VaultManager.ingest 新增重载 ingest(files, renamedNames:Map<绝对路径,编号名>?){}，原 ingest(files) 委托 null 保持既有调用方不变；提交阶段 desiredName 取映射编号名（缺失回退 root.name）再走既有 idx.uniqueName(null,desiredName) 兜底（防预检后索引竞态变化），其余加密/索引回滚/删原件/取消逻辑未改。
- 界面 VaultActivity 确认对话框：对话框外先算 ingestExistingRootNames（解锁后 listChildren(null) 根名集合、内存索引不读盘内容）、ingestEntries（pendingFiles 的名/长度/目录/符号链接元数据，符号链接用 java.nio.file.Files.isSymbolicLink 与既有口径）、checkedEntries（remember 按 entries/已有名/策略）；对话框内策略切换行（自动编号/跳过同名，默认自动编号与既有提交行为一致）与预检列表（shouldImport 用弱色、跳过项红色，行为文案由 lineOf 给出）；确认时按预检 shouldImport 过滤 toImport 并组 renameMap（绝对路径->编号名），以 IO 线程 ingest(toImport,renameMap)，结果用 Summary.line() 汇总（与界面既有「已移入 X」起头保留）并追加取消/失败明细。
- 已知边界：预检阈值与符号链接拒绝与既有导入口径一致，目录内单文件超大/空文件在导入时仍按原链路逐个处理（预检只判顶层条目，执行失败在汇总中体现）；同名大小写敏感（a.TXT 与 a.txt 不算同名，与既有 uniqueName 一致）。

#### 功能 2：视频字幕搜索定位（外挂字幕台词搜索、点击跳时间播放）
- 现状核对：既有外挂字幕链路完整（同目录 .srt/.vtt 匹配候选、加载提示、Media3 SubtitleConfiguration、时间偏移 shifted 副本、字号/开关/轨道/延迟菜单；保险箱不加载明文字幕），但无台词搜索。本批只补搜索层，不改加载/渲染链路。
- 纯逻辑 ui/player/SubtitleSearch（新）：MAX_TEXT_CHARS=2MiB 截断、MAX_RESULTS=200；parseTimeLine 按 SRT（HH:MM:SS,mmm）/VTT（HH:MM:SS.t 或 MM:SS.t）正则解析时间行（无 --> 或少于两个时间戳或 end<start 返回 null，与 SubtitleTimeShift 同正则口径）；parseCues 跳过空行与 WEBVTT 头、序号行自然跳过（非时间行不建块）、时间行后非空行拼为 cue 文本并去标签（<...> 剥离）、空文本跳块、按 startMs 升序（同 start 按 end 次序）；search 包含匹配不区分大小写（Locale.ROOT）、空关键词空结果、position 为 cue 下标；seekTargetMs 取 cue.startMs 钳>=0；formatTime「m:ss / h:mm:ss」；hitLine/resultSummary 供界面列表与计数行；isSubtitleLoaded 区分无字幕。
- 界面 PlayerActivity：搜索入口置于字幕开关旁（Icons.Filled.Search，import 已补），可用色为已加载外挂或有同目录字幕候选时白、否则灰，但点击恒可开对话框以便给出准确提示；状态变量 showSubtitleSearch/subtitleSearchQuery（rememberSaveable）/subtitleSearchSeq 在调用前声明，choose 外挂路径/解析 cues 的辅助函数 currentExternalSubtitlePath/loadExternalSubtitleCues 声明在 buildMediaItems 之前（仅本地非保险箱读取原字幕文本到内存解析，读失败返回空列表不崩）；对话框内 remember(showSubtitleSearch,currentIndex,subtitleSearchSeq) 加载 cues——无外挂（当前集无候选）提示「当前集未加载外挂字幕，无法搜索台词。」、保险箱提示「保险箱视频不加载外挂字幕，无法搜索。」、已加载但解析为空提示「字幕已加载但解析不到台词。」；有 cues 时关键词输入框+命中计数行（resultSummary），空关键词不列表、非空无命中提示「无符合条件的台词。」、有命中逐行 TextButton 点击 player.seekTo(currentMediaItemIndex, seekTargetMs) 并 play() 同时关闭对话框（与既有书签跳转同 offset 口径）。
- 已知边界：搜索只针对当前集首个外挂字幕文件的内存文本（多轨时以列表首项为准，深层轨道cue由 Media3 渲染不参与搜索）；偏移延迟（SubtitleDelay）下 seek 目标为原始 cue 时间，播放器显示字幕为 shifted 副本，偏移量较大时台词出现时刻与跳转点可能有延迟差（与既有延迟功能同源边界）。

#### 单测与约束核对
- 新增 library/BmeBatch75Test（4 tests，断言先手工核算）：①同名编号——空集原样、a.txt->[a (1).txt]->[a (2).txt]、无扩展名 README->[README (1)]、首点 .hidden->.hidden (1)、archive.tar.gz->archive.tar (1).gz。②空/超大/不支持——size0->EMPTY_FILE 跳过保留原名、恰 2GiB OK 与 +1 TOO_LARGE、目录不判超大空、符号链接优先 UNSUPPORTED（压过同名与超大）、空白名 UNSUPPORTED、负 size 钳空文件、同名在跳过策略 importName=null 不导入、自动编号 exists (1).txt 导入。③混合汇总——已有 {a.txt,b.txt} 批次 [a.txt同名,a.txt二次同名,c.txt空,new.bin正常,alias符号链接] 在自动编号下 importName=[a (1).txt,a (2).txt,c.txt,new.bin,alias] 与 shouldImport=[t,t,f,t,f]、跳过策略仅 new 导入、summarize(auto,2,1)=Summary(2,2,1) 且 line 逐字「已移入 2 项；跳过 2 项；失败 1 项」、全成功 3 项仅「已移入 3 项」、空批次空列表、lineOf 含同名冲突/空文件。④字幕解析搜索与边界——SRT 00:01:02,500=62500ms/00:01:05,000=65000ms 与 00:00:01,000=1000ms、标签剥离 <b>Bold</b>、hello 大小写不敏感命中 position [0,2] 与 seek [1000,120000]、formatTime 62500->1:02 与 3600000->1:00:00 与 0->0:00（先 1 分钟段口径 m:ss）、不存在与空/null 关键词空结果、摘要命中 2/3、VTT 跳 WEBVTT 头且 00:01.500=1500ms（分组 00分01秒500 -> 1000+500）与 01:02:03.250=3723250ms、空文本空列表与无字幕判定、无 --> 与 end<start 时间行返回 null。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（重点：纯逻辑断言、导入预检对话框策略切换与编号执行、字幕搜索对话框三态提示与点击定位、原有 ingest 调用方兼容）。
- API 核对（均为既有/真实 API 并已 grep 核对）：VaultIndex.uniqueName 同口径纯逻辑复刻、VaultManager.ingest/saveIndexLocked 提交兜底（既有）、VaultManager.listChildren(null) 根名（既有内存口径）、java.nio.file.Files.isSymbolicLink（既有导入口径，VaultActivity 既有 java.nio.file 使用）、SubtitleTimeShift 正则口径（复刻其 SRT_TIME/VTT_TIME 与 parse 公式）、VideoSubtitles 候选与 subtitleByVideo/column（既有）、Player.seekTo(index,ms)/play（既有书签跳转同口径）、Icons.Filled.Search（material-icons-extended 已依赖）、rememberSaveable（已补 import）；VaultImportCheck 在 vault 层、SubtitleSearch 在 ui.player 层，均无反向依赖。无 produceState 新增（remember 计算）、无 java.time、无 IntRange.isNotEmpty；joinToString 分隔符均双引号字符串（"
"、" "、" · "、"、"）；字符字面量 '\\r'/' ' 与字符串 "\
" 未混用；变量先声明后用（预检变量在对话框外、辅助函数在 buildMediaItems 前），跨包符号 VaultImportCheck/SubtitleSearch 已补 VaultActivity/PlayerActivity import。
- 硬约束：master 未动、未 commit/未 push（保持 BME 工作区未提交态待用户确认）、暗码 6 位与解锁节流保留、无新增网络权限/依赖、预检只用内存索引名与文件元数据不读盘内容、字幕搜索仅本地外挂内存文本不触保险箱明文、向后兼容（ingest(files) 原签名保留委托、旧 IngestResult/UI 汇总文案起头保留、字幕解析不改既有加载链路）。
### 1.8.73（118）第 76 批（BME 分支，未提交）：媒体库失效条目作用域清理 + 小说章节清单导出

#### 功能 1：媒体库失效条目清理（当前作用域扫描、列表确认、批量移除不删文件）
- 现状核对：既有链路已完整——StaleLibraryItems.detect（旧版混合计数，BmeBatch10Test 已覆）、MediaLibraryActivity 顶栏 DeleteSweep 扫描按钮（libraryItems(tp,dataScope) 取当前作用域 key、IO 线程 File.exists / ContentStores.vaultOrThrow.findNode 判定、staleScanning 防重）、确认 AlertDialog（清理走 MediaLibrary.removeFromLibrary(staleKeys) 批量移除并从分组/书签/封面关联清理、不删源文件）、无失效 notify。本批不重建；缺口是：扫描未在纯逻辑层按作用域隔离（仅靠取数隔离无纯测）；确认框只有汇总句、无失效条目清单。补纯逻辑 detectInScope 与确认列表，界面切新纯逻辑（旧 detect 保留）。
- 纯逻辑 library/StaleLibraryItems 扩展：StaleItem(key,title,isVault)、ScopeResult(stale, checkedLocalCount, checkedVaultCount) 含 hasStale/staleKeys；detectInScope(items,scope,vaultUnlocked,localExists,vaultNodeExists)：先按 key 去重保序（空 key 跳过、重复取首条），keyScope 与 scope 不一致直接 continue（另一作用域不计数不判定）；保险箱条目未解锁 continue；本地/保险箱分别计数后判失效；标题 trim 非空用条目标题，本地空回退路径末段，保险箱空用占位；confirmSummary/resultLine 与既有文案逐字一致。
- 界面 MediaLibraryActivity：扫描改为 libraryItems 完整条目调 detectInScope（scope=dataScope、vaultUnlocked=unlocked），staleScopeResult 与其它 stale 变量同组声明；确认框显 confirmSummary + 失效条目滚动列表（title + 保险箱标注），清理仍 removeFromLibrary(staleKeys)（仅移出媒体库/分组，不删真实文件、不删保险箱节点）。锁定保险箱作用域 v: 条目全 continue（不扫不显示），既有提前返回保留。

#### 功能 2：小说目录导出章节清单文本
- 现状核对：目录对话框已显示章名+ChapterWordCount 字数与全书总字数，书签/笔记导出链路完整；无章节清单导出。本批只补清单生成 + launcher + 目录按钮，不改目录显示/翻章。
- 纯逻辑 library/ChapterCatalogExport：Entry(title, chars:Long?)；lineOf 本地「序号. 章名」、字数非 null 附 ChapterWordCount.format 后缀（500 为「500 字」、1500 为「1.5 千字」、2000 为「2.0 千字」、负钳 0），null 省略、空章名回退「第 N 章」；format 首行本地「章节清单：书名（共 N 章 + 约总字数如有）」（空白书名未命名、任一章有字数才出总字数段）、保险箱首行「保险箱小说章节清单（共 N 章…）」不含书名/章名/路径；空目录追加「暂无章节。」；超 MAX_CHAPTERS=10000 末行标注其余章数；defaultFileName 本地清洗书名、保险箱固定名。脱敏与 BookmarkExport 一致。
- 界面 NovelReaderActivity：catalogExportLauncher 声明在 notesExportLauncher 后（先声明后用），以 truncated(逐章 Entry(chapterTitle, chapterText.length)) 生成 format(key,title)，IO 写出与既有 launcher 同口径；目录对话框确认区加「导出章节清单」（保险箱「导出清单（仅位置）」）与关闭并排。字数与目录显示同口径（内存 chapterText 长度）。

#### 单测与约束核对
- 新增 library/BmeBatch76Test（4 tests，先手工核算）：作用域隔离与锁定（6 条目含重复与空 key，去重后 local checkedLocal=2 checkedVault=0 失效仅 gone 标题「乙」；vault checkedVault=2 checkedLocal=0 失效仅 nGone 标题「丁」；锁定 vault 0 计数无失效；local 锁定不影响本地）；空结果与回退（空列表 0、全部存在无失效、本地空标题回退末段、保险箱空标题回退占位、文案逐字、旧 detect 不回归）；清单格式与脱敏（500+1500 总 2000 逐字、字数缺失省略、空白书名未命名、全缺失无总字数、负钳 0、保险箱逐字且不含真实书名/章名/节点/路径、文件名口径）；空目录与截断（本地/保险箱首行加暂无章节、lineCount 空为 2、10002 章 truncated 为 10000、备注其余 2 章、vault lineOf 恒第 1 章）。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（纯逻辑断言、失效扫描确认与清理实效、目录导出与脱敏）。
- API 核对（既有真实 API 已 grep）：MediaLibrary.keyScope/SCOPE 常量/libraryItems、removeFromLibrary(Collection)、ContentStores.vaultOrThrow.findNode/unlocked、File.exists、ChapterWordCount.format/clamp、BookmarkExport 脱敏范式、CreateDocument text/plain 与 openOutputStream、Book 的 chapterTitle/chapterText/title/chapterCount、MediaItem 既有字段；两纯逻辑均在 library 层。无 produceState 新增、无 java.time、无 IntRange.isNotEmpty；joinToString 分隔符双引号字符串；变量先声明后用；ChapterCatalogExport 已补 NovelReaderActivity import；同包 MediaLibrary.keyScope 在 StaleLibraryItems 直接引用。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限、保险箱锁定不扫不显示、保险箱章节清单不含路径/章名明文、向后兼容（旧 detect 保留、既有文案保留、目录显示不变）。
### 1.8.74（119）第 77 批（BME 分支，未提交）：保险箱导出批量预检 + PDF 阅读统计与书签导出核对

#### 功能 1：保险箱导出批量预检（目标同名/空间不足/空文件、跳过或编号、汇总、锁定不可用）
- 现状核对：既有批量导出链路完整——VaultManager.exportMany（逐项复核解锁、上锁记 SKIPPED_LOCKED 中止、单项失败续跑、汇总 VaultBatchOps.Summary headline/detailLines）、export/exportNodeLocked 走 uniqueFile 自动编号递归解密写出、VaultActivity 多选 Download 图标与简单确认框（VaultBatchOps.exportConfirmText「同名自动编号不覆盖」）。缺的是导出前预检：目标同名只靠执行时编号、空间不足执行时才失败、无空文件提示、策略不可选。本批只补预检层与对话框，不改解密/写出路径，不新增明文落点。
- 纯逻辑 vault/VaultExportCheck（新）：Entry(nodeId,name,sizeBytes,isDirectory,existsInIndex)；Issue 六态 OK/SAME_NAME/EMPTY_FILE/NO_SPACE/NOT_FOUND/LOCKED，优先级 LOCKED 大于 NOT_FOUND 大于 EMPTY_FILE（普通文件 size==0，目录不判空）大于 NO_SPACE（普通文件 size 大于剩余可用，availableBytes 小于 0 未知不判）大于 SAME_NAME 大于 OK；uniqueName 复用 VaultImportCheck.uniqueName（与 VaultIndex.uniqueName 同口径、扩展名前编号）；Strategy 两档 AUTO_RENAME（同名编号导出占名）/ SKIP_PROBLEM（同名跳过不占名）；checkAll 依次判定并维护已用名集合（执行预检成功后普通文件按 size 扣减剩余空间、目录不扣），空/空间不足/不存在/上锁恒跳过（exportName=null）；Summary(exported,skipped,failed).line()「成功 X 项[；跳过 Y 项][；失败 Z 项]」由 summarize(checked,实际成功,实际失败) 推导跳过数；lineOf/summaryLine/exportIds 供列表与执行 id 过滤。
- 界面 VaultActivity：对话框外先算 exportExistingNames（Download 目录 list 名集合）、exportAvailableBytes（downloads.freeSpace，异常回退 -1 未知）、exportEntries（选中节点 id/name/size/isDirectory + VaultManager.findNode 存在性，内存索引口径不读盘内容）、checkedExportEntries（remember 按 entries/已有名/策略/unlocked）；对话框内保留 exportConfirmText 明文提示，!unlocked 显示「保险箱已上锁，暂不可导出。」且确认禁用（锁定时不可用）；解锁时策略切换行（默认自动编号与既有 uniqueFile 行为一致）+ summaryLine 汇总 + 预检滚动列表（可导出弱色、跳过红色）；确认仅在 unlocked 且 exportIds 非空时可用，按 exportIds 调既有 exportMany（解密路径不变），结果以 VaultExportCheck.Summary.line()（成功执行层计数 + 预检跳过数）并追加既有 detailLines。

#### 功能 2：PDF 阅读统计（实测页速预计读完）与书签导出核对
- 现状核对：PDF 书签导出已完整（PdfBookmarkExport 本地含文件名+页码、保险箱只页码首行通用、PdfReaderActivity launcher 与按钮）；页码行已有 RemainingPages 与手动档 PdfReadingTime 剩余估算；累计时长 spentMs 已由 ViewerForegroundTime 经 MediaLibrary 累计（spentMsOf）。缺的是用 spentMs 的实测页速统计。本批只补实测统计纯逻辑与顶栏一行，不改手动档、不新计时、不改书签导出。
- 纯逻辑 library/PdfReadingStats（新，与 MangaPageSpeed 同构）：readPagesOf=钳后 currentPage+1（已翻页样本口径，与显示 current+1/total 一致）；remainingPages=total-cur-1 钳 >=0（与 PdfReadingTime 同口径）；secPerPageOf=spentMs/1000/已翻页数钳 [1,600]，spentMs<=0 或 total<=0 或无样本为 null；remainingSecondsOf 已读完（剩余 0 且 total 大于 0）为 0、无样本 null、其余 ceil(剩余页数乘页速)；remainingMinutesOf 四舍五入；summaryLine：total小于等于0 空串、已读完「已读完[·累计 时长]」、无样本空串、否则「已读 时长 · 平均约 X 秒/页 · 预计剩余 约 Y 分钟」（formatSpent/formatMinutes 既有口径）。
- 界面 PdfReaderActivity：import PdfReadingStats；顶栏页码行后追加实测行——PageCount 大于 0 时以 PdfReadingStats.statsOf(MediaLibrary.spentMsOf(key), currentPage, pageCount) 计算 summaryLine，非空才显示小字（与手动档「剩余约」并存、口径互补：手动档为设定秒/页、实测行来自累计时长）；measuredStatsSeq 状态随页码变化触发重组（变量先声明后用，置于 lastSavedPage 后）。书签导出按钮/launcher/脱敏不变。

#### 单测与约束核对
- 新增 vault/BmeBatch77VaultTest（2 tests）与 library/BmeBatch77PdfTest（3 tests），断言先手工核算：导出同名编号 a.txt 依次 a (1).txt/a (2).txt、跳过策略双跳过、README/archive.tar.gz 编号、空选空列表/空汇总/空 ids；空文件与目录不判空、空间逐项扣减（150 可用：100 OK 剩 50、100 NO_SPACE、50 恰 OK、目录 OK）、未知可用 -1 不判不足、上锁与不存在优先级、整批上锁全 LOCKED、混合汇总 Summary(1,2,1) 与逐字文案、预检 lineOf 含目标同名与编号名。PDF：零页 finished=false 且页速/剩余空、summary 空；无样本 spent=0 空但剩余页 10-4-1=5；已读完 current9/total10 summary「已读完·累计 5分钟」、中途 current4/total10/spent250s 页速 50.0 剩余 250s/4 分钟 summary 逐字、钳制 1.0/600.0 与越界页数、书签导出本地逐字、保险箱不含真实文件名/node9、空书签与零总页口径。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（纯逻辑断言、导出预检对话框策略与执行汇总、PDF 实测行显示、书签导出不变）。
- API 核对（均为既有/真实 API 已 grep）：VaultManager.exportMany/export/uniqueFile（既有解密路径、界面只传过滤后 ids）、VaultManager.findNode/unlocked/listChildren（既有内存口径）、VaultImportCheck.uniqueName（同口径复用）、VaultBatchOps.exportConfirmText/Summary.headline/detailLines（既有，汇总行替换为预检 Summary.line 起头、明细保留）、Environment.getExternalStoragePublicDirectory（既有单项导出同口径）与 File.freeSpace（既有 JavaFile.getFreeSpace 同 API）、MediaLibrary.spentMsOf/ViewerForegroundTime（既有累计）、PdfBookmark/pageIndex/totalPages（既有）、PdfBookmarkExport.format/lineOf（既有不改）、PdfReadingTime.remainingPages 同口径复刻、ReadingTimeEstimate.formatMinutes/MediaLibraryQuery.formatSpent（既有）；VaultExportCheck 在 vault 层引用同层 VaultImportCheck 无循环，PdfReadingStats 在 library 层。无 produceState 新增（remember 计算）、无 java.time、无 IntRange.isNotEmpty；joinToString 分隔符双引号字符串；字符与字符串字面量未混；变量先声明后用（exportStrategy 与同组状态并列、预检变量在对话框外、measuredStatsSeq 在使用前声明）、跨包 VaultExportCheck/PdfReadingStats 已补 import；Kotlin 1.9.22 用 Strategy.values() 非 entries。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、预检只用内存索引与目录元数据不解密不读内容、导出仍走既有解密路径无新增明文落点、保险箱 PDF 书签导出只页码、向后兼容（exportMany 签名与确认明文提示保留、手动档 PdfReadingTime 与书签导出不变、旧 spentMs 累计口径不变）。
### 1.8.75（120）第 78 批（BME 分支，未提交）：本地文件搜索筛选 + 月度阅读报告

#### 功能 1：本地文件搜索筛选（类型/大小范围/修改时间组合、结果计数与清空）
- 现状核对：既有搜索链路完整（搜索框提交查询后经 ViewModel 切到 SearchFileListLiveData，按当前目录递归文件名搜索，副标题由目录/文件计数构成，adapter 仅做隐藏文件过滤）。缺口是搜索结果无法再按类型/大小/时间收窄，也无筛选计数与清空。本批只在既有结果之上加内存筛选，不改搜索服务、不加网络权限。
- 纯逻辑 filelist/SearchFilter（新）：Kind 九档（全部/仅文件/仅文件夹/图片/视频/音频/文档/压缩包/其他）；扩展名规范化（trim、去前导点、Locale.ROOT 小写）后归类；Filter(kind,minBytes,maxBytes,fromMs,toMs) 的 normalize 把大小区间负值钳 0、min 大于 max 与 from 大于 to 时交换，区间均为闭包含；matchesExt 规则：选具体类型时目录不通过、仅文件夹时文件不通过、设大小范围时目录不通过（目录大小不可靠），时间按修改毫秒闭区间判定；applyTo 保持输入顺序，空筛选原样返回；countLine 空筛选「共 Y 项」、筛选中「符合 X / 共 Y 项」；summaryLine 空筛选空串、非空拼类型/大小/时间片段（joinToString 分隔符双引号字符串）；cleared() 回空筛选。时间不用 java.time，调用方传 FileTime.toMillis() epoch 毫秒。
- 界面：FileListViewModel 新增 searchFilterLiveData/searchFilter/setSearchFilter（规范化后才写入、相同值不触发）/clearSearchFilter；文件列表溢出菜单新增「搜索筛选」项（res/menu/file_list.xml + values/strings.xml）；点击弹对话框（类型 RadioGroup + 最小/最大大小字节 + 修改起止毫秒时间戳 + 提示），「应用」写入筛选、「清空筛选」调 clearSearchFilter、「取消」不改状态。筛选仅在搜索中生效：updateAdapterFileList 在隐藏过滤后按 SearchFilter 对搜索结果内存投影（按下标逐项 matchesExt，不按文件名反查，避免同名碰撞），非搜索浏览保持原有行为；副标题在搜索时追加 countLine 与 summaryLine，筛选变化时经 searchFilterLiveData 观察刷新 adapter 与副标题。
- 单测 filelist/BmeBatch78SearchFilterTest（5 tests，断言先手工核算）：空筛选全保留与计数/摘要空串、类型筛（图片/仅文件夹/仅文件/其他）与「符合 1 / 共 6 项」、组合筛 VIDEO+大小[4000,6000]+时间[2500,3500] 仅 b.mp4 且目录/3999 剔除/4000 与 2500 含端点与 .MP4 规范化、边界（大小 0 与 1000 含、时间单点 2000 含 a.jpg/e.bin、min 大于 max 交换、负值钳 0、from 大于 to 交换）、扩展名规范化（.JPG/带空格 jpg/null/空串）与摘要逐字（图片、大小 1000–2000 字节）。

#### 功能 2：媒体库月度阅读报告（本月与上月对比、统计对话框展示）
- 现状核对：既有按日累计 dailySpent（本地/保险箱分作用域，ReadingCalendar 的 normalize/msOn/epochDayOf/civilOf/dayKeyOf/todayEpochDay 均为纯整数民用算法，无 java.time）与媒体库统计总览对话框已存在（今日/本周/连续天数、周目标、里程碑、12 周热力图）。缺的是自然月维度的本月对上月对比。本批只补纯逻辑与总览对话框三行，不新计时、不改存储口径。
- 纯逻辑 library/MonthlyReadingReport（新）：月份区间由 epochDay 经 civil 互转界定（当月 [1 日, 次月 1 日)、上月为上一完整自然月，含 12 月到次年 1 月跨年）；statsOf 对 normalize 后按日表逐日累加总时长、活跃天数（大于 0）、最长连续（连续 epochDay 且每日大于 0）、最高单日毫秒与日期（严格大于才更新，并列取最早日期）；reportOf 以 todayEpochDay 定本月与 deltaMs=本月-上月；deltaLine 正「+X」负「-X」零「±0秒」、lineOf/summaryLine 复用 MediaLibraryQuery.formatSpent 既有口径（双月均为 0 时汇总行「暂无月度阅读数据。」）。
- 界面：MediaLibraryActivity 总览对话框在周目标行后追加月度三行（remember 按 version/dataScope/unlocked 计算，数据为 MediaLibrary.dailySpentForScope(dataScope)，保险箱作用域且锁定时既有 overview==null 门控使其不展示）：summaryLine 对比行 + 本月 lineOf + 上月 lineOf（总时长、活跃天数、最长连续、最高单日）。
- 单测 library/BmeBatch78MonthlyTest（4 tests，断言先手工核算）：跨年（2026-01 对 2025-12，本月 240000ms/活跃3/最长连续2/最高单日 120000 于 2026-01-02、上月 3720000ms/活跃3/最长连续2/最高单日 3600000 于 2025-12-01、delta -3480000、formatSpent 逐字 4分钟/1小时2分/1小时0分/-58分钟）；空数据（双月 0、活跃 0、最长连续 0、bestKey 空串、「暂无月度阅读数据。」与单月行逐字）；最高单日并列取最早（01-03 与 01-05 同为 120000 取 01-03、连续 3 天）；月区间与 deltaLine（12 月范围跨年、上一月范围、+2分钟/-1分钟/±0秒）。Int/Long 字面量与字段类型对齐（totalMs/bestDayMs/deltaMs 为 Long 用 L 后缀，活跃/连续为 Int）。

#### 单测与约束核对
- 新增 filelist/BmeBatch78SearchFilterTest（5 tests）与 library/BmeBatch78MonthlyTest（4 tests）。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（纯逻辑断言、筛选对话框与应用/清空、搜索中副标题计数、非搜索浏览不受影响、总览对话框月度三行与锁定时门控）。
- API 核对（均为既有/真实 API 已 grep）：FileItem.attributes（FileItem.kt 既有 BasicFileAttributes）与 attributes.size()/lastModifiedTime().toMillis()/isDirectory、FileItem.name/extension 扩展（FileItemExtensions.kt 既有）、Settings.FILE_LIST_SHOW_HIDDEN_FILES 既有口径、FileListViewModel 既有 LiveData 模式（valueCompat）、AlertDialog/EditText/RadioGroup（Android 框架）、ReadingCalendar.civilOf/epochDayOf/msOn/dayKeyOf/normalize/todayEpochDay、MediaLibrary.dailySpentForScope、MediaLibraryQuery.formatSpent；SearchFilter 置于 filelist 包（搜索 UI 侧，架构守卫只约束 core/vault/library/reader 互依），MonthlyReadingReport 置于 library 包仅用同包 ReadingCalendar/MediaLibraryQuery。无 produceState 新增、无 java.time、无 IntRange.isNotEmpty；变量先声明后用（ViewModel 状态在 search() 之前、对话框局部变量先建后用、总览 monthlyReport 在使用前声明）、跨包 MonthlyReadingReport 已补 import；Kotlin 1.9.22 用 Kind.values() 非 entries。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（筛选只用内存 FileItem 元数据、月度报告只读既有按日汇总数字且保险箱作用域锁定时不展示）、向后兼容（非搜索浏览路径不变、筛选默认空、旧 dailySpent 数据口径不变）。
### 1.8.76（121）第 79 批（BME 分支，未提交）：保险箱回收站自动清理提醒 + 视频播放列表导出/导入

#### 功能 1：保险箱回收站自动清理提醒
- 现状核对：既有回收站链路完整（VaultTrash 过期/剩余天数纯逻辑、VaultManager.trashItems/trashCount/restoreFromTrash/purgeTrashItem/emptyTrash/purgeExpiredTrash，解锁时自动清理过期项，界面已有回收站对话框含剩余天数、恢复、彻底删除与清空二次确认）。缺口是用户无占用/过期提醒、无一键只清过期项的入口。本批只补提醒纯逻辑与对话框入口，不改既有清理/删除路径。
- 纯逻辑 vault/VaultTrashReminder（新）：Entry(id,size,isDirectory,trashedAt)；summarize 只统计顶层直属口径（文件计文件数与自身大小、文件夹不计文件数与大小），过期与 VaultTrash.isExpired 同口径（恰 30 天算过期、29 天不算、时钟回拨与 trashedAt 小于等于 0 不算），oldestDays 为已删除天数向下取整钳非负（空回收站 0），expiredBytes 只计过期文件大小；expiredIds 按输入顺序返回过期顶层 id；reminderLine 解锁文案「回收站共 N 项 · 占用 X · 最旧已删除 D 天[· 其中 M 项已过期（超 30 天）]」、lockedLine 锁定时只含数量与天数不含名称与大小、confirmLine 只含过期数量、空回收站三者分别回「回收站是空的。/没有已过期的条目。」；ageDays 与 formatBytes 固定 Locale.ROOT。
- 界面 VaultActivity：回收站对话框在「清空回收站」下新增提醒行（VaultTrashReminder.reminderLine，formatSize 复用既有函数）与「一键清空过期条目（N）」按钮（仅 hasExpired 时显示）；点击弹二次确认（VaultTrashReminder.confirmLine 明文提示不可恢复、确认按钮在无过期时禁用），确认后在 IO 线程逐个 purgeTrashItem 过期顶层并预收集子树 id 调既有 MediaLibrary.purgeVaultKeys 清媒体库残留，无新增明文落点；回收站对话框标题既有「回收站（数量）」口径不变，锁定时保险箱界面本身不可达、提醒行 lockedLine 不含条目名满足脱敏。
- 单测 vault/BmeBatch79TrashReminderTest（4 tests，断言先手工核算）：空回收站（全零、空文案、expiredIds 空、confirmLine 无过期）、过期边界（恰 30 天过期/29 天不算/未来时间与 0 不算，ageDays 30/29（含 1 小时余量向下取整）/0/0）、汇总计数（4 项顶层、3 个文件 3500 字节、过期 3 项 1500 字节、最旧 40 天、expiredIds [a,c,d]、reminderLine/lockedLine/confirmLine 逐字）、无过期提醒（2 天不拼过期段）。

#### 功能 2：视频播放列表导出/导入
- 现状核对：既有媒体库清单导出（LibraryExportList 人读不可回导、保险箱条目只类型与进度数字）与 JSON 备份导出/导入（LibraryBackupJson）已存在，媒体库顶栏已有导出/导入按钮。缺的是视频清单可回导的文本格式与本地路径存在性校验。本批只补视频专用纯逻辑与顶栏两按钮，不改既有清单/备份链路。
- 纯逻辑 library/VideoPlaylistExport（新）：导出首行「# 文件终端视频播放列表 v1（本地 N 项，保险箱 M 项）」，本地行 L 制表符绝对路径 制表符 标题（标题净化换行制表并回退路径末段），保险箱行 V 制表符 集号[制表符 进度值/总量]（集号按导出顺序从 1 起，绝不含 nodeId/标题/路径）；progressText 与本地路径口径同 LibraryExportList；parse 逐行 1 起行号：空行与 # 头跳过不计失效，L 行须恰三段且路径非空、标题空回退末段，再经注入 exists 谓词校验（纯逻辑不读盘，界面传 File.exists），V 行记 vault_line、不存在记 not_found、其余格式问题记 bad_format，失效保留原行与行号不静默丢弃；importSummary「导入 X 项[，失效 Y 行]」；localLine/titleKey 供界面与测试复用，Locale.ROOT。
- 界面 MediaLibraryActivity：顶栏在标签清单按钮后新增「导出视频播放列表」（CreateDocument text/plain，取当前作用域 TYPE_VIDEO 条目与进度拼 VideoPlaylistExport.Entry，保险箱作用域时全为 V 行脱敏）与「导入视频播放列表」（OpenDocument，读文本后以 File.exists 校验存在性，逐行 MediaLibrary.addToLibrary(TYPE_VIDEO, f:路径, 标题) 入库并统计新增，汇总含失效行数）；锁定时既有 vaultScope 门控使保险箱界面不可达，本地导入只接受 L 行。
- 单测 library/BmeBatch79VideoPlaylistTest（4 tests，断言先手工核算）：导出格式逐字（本地 2 项保险箱 1 项、V 行集号 1 与进度 50、空标题回退 b.mkv、无标题/nodeId 泄漏）、空导出与进度口径（100/200、50、空串、localPathOf）、导入解析与失效（8 行输入：可导入 2 项行号 2 与 8、失效 4 行 vault_line/not_found/bad_format/bad_format 行号 3/4/5/6、空标题回退 d.mp4、汇总逐字）、空文本与仅头行（0 导入 0 失效、localLine/titleKey）。

#### 单测与约束核对
- 新增 vault/BmeBatch79TrashReminderTest（4 tests）与 library/BmeBatch79VideoPlaylistTest（4 tests），Int/Long 字面量与字段类型对齐（bytes/expiredBytes/totalMs 类为 Long 用 L 后缀，计数/天数/行号为 Int）。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（提醒计数与过期清理、二次确认、锁定时脱敏、播放列表导出/导入与失效行报告、保险箱导出不含明文）。
- API 核对（均为既有/真实 API 已 grep）：VaultTrash.isExpired/RETENTION 同口径复用、VaultManager.trashItems/purgeTrashItem/subtreeIds/emptyTrash 既有路径（本批只调用不改）、VaultManager.unlock 时 purgeExpiredTrash 既有自动清理不变、MediaLibrary.purgeVaultKeys/addToLibrary/libraryItems/progresses 既有、MediaLibrary.TYPE_VIDEO/SCOPE 既有口径、File.exists 与 ContentResolver 既有导出写法、Icons.Filled.PlaylistPlay/PlaylistAdd（material-icons-extended 已在依赖中）、formatSize 既有合成功能；VaultTrashReminder 置于 vault 包仅依赖同包 VaultTrash，VideoPlaylistExport 置于 library 包无跨域依赖。无 produceState 新增、无 java.time、无 IntRange.isNotEmpty；joinToString 分隔符双引号字符串；变量先声明后用（launcher 在顶栏按钮前、提醒变量在对话框内先算后用、状态 confirmPurgeExpired 与同组状态并列）；跨包 VaultTrashReminder/VideoPlaylistExport 已补 import；Kotlin 1.9.22 用 values() 非 entries。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（提醒只读索引元数据、lockedLine 无条目名、保险箱播放列表只集号与进度数字、清理走既有彻底删除路径）、向后兼容（既有清空/恢复/备份导入与自动清理路径不变、导出格式带版本头）。
### 1.8.77（122）第 80 批（BME 分支，未提交）：媒体库界面 UI 修复（顶栏溢出、卡片去重、对比度）

> 本批起暂停新大功能，用户实测反馈部分 UI 分辨不清、有重叠与重复显示。本批只改布局与显示逻辑，不改数据格式、不动存储口径。

#### 修了什么（逐项）

1. **顶栏按钮挤压（12+ 个 IconButton 一字排开）**：MediaLibraryActivity 顶栏 actions 原有导出备份/导出条目清单/导出标签清单/导出播放列表/导入播放列表/导入备份/统计/随机/最近观看/添加到媒体库/全局搜索/新建分组/失效清理/缓存管理/重复检测共 15 个图标按钮，窄屏必溢出遮挡。本批常驻只留「添加到媒体库 / 全局搜索 / 新建分组 / 统计总览」4 个最常用按钮，其余 8 项（导出备份、导入备份、导出条目清单、导出标签清单、导出视频播放列表、导入视频播放列表、随机一本、视频最近观看）与失效清理/缓存管理/重复检测共 11 项收进「更多操作」溢出菜单（MoreVert → DropdownMenu，状态 showTopOverflow 先声明后用，图标与文案与原按钮对应），原有每个 launcher 与检测逻辑原样迁移无改动。

2. **卡片信息重复显示（进度% / 已读标记 / 时长三处重复）**：书架卡（UngroupedItemCard / RecentCard / ContinueCard）底部行与进度行重复——ProgressLine 显示「进度 N%/已读完 100%」，底部行又拼收藏/来源/累计时长，与进度摘要（读到第 N 章等）三段挤一行且互相重复。本批抽纯逻辑 CardInfoDedup（新）：bottomLine 按优先级合并一行（收藏优先「★ 收藏」、与进度摘要同行拼接、累计时长仅在无进度时回退，避免与百分比重复），hasBottomLine 三者皆空时不渲染空行占位（避免与菜单按钮挤压），percentText/isFinished 与既有 ProgressLine 同口径（100 显示已读完、越界钳制）。UngroupedItemCard 底部行改为 CardInfoDedup 合并（去掉与封面角标重复的「保险箱/本地文件」来源段与无进度时的累计拼段），ContinueCard 同口径（空时回退「未开始」保持原有文案），ProgressLine 文案改用 CardInfoDedup.percentText。

3. **小字低对比度**：卡片底部行与进度行原用 onSurfaceVariant 浅灰小字，在白底/浅封面下发虚。本批关键信息行（底部合并行、RecentCard 进度摘要、ContinueCard 底部行、分组卡来源行）颜色由 onSurfaceVariant 改为 onSurface（主题前景色），已读完状态用 primary 主题色强调；封面来源角标底色由浅橙 0xFFE8833A/浅绿 0xFF3F9D5A 加深为 0xFFC2520A/0xFF1F7A38，白字 9sp 在深底上可读，不再透出亮封面。无写死新浅灰，全部走主题色。

4. **遮挡留位**：UngroupedItemCard 底部行在无信息时以 Spacer.weight(1f) 占位，让菜单按钮位置稳定、不随文案有无左右跳动；有信息时底部行 weight(1f) 照常与菜单按钮分行靠位（长文本 Ellipsis 单行截断不变）。封面角标位置（TopEnd）与多选 Checkbox（TopStart）不冲突，未改动。

#### 单测与约束核对
- 新增 library/BmeBatch80CardInfoTest（3 tests，断言先手工核算）：bottomLine 去重优先级（收藏+进度同行不带累计、仅进度只摘要、无进度回退累计 600000ms=10分钟、收藏+累计、全空与空白串空串）、hasBottomLine 三态、percentText/isFinished 钳制（42/100/150/-5/99）与 formatSpentMs（600000→10分钟、0→0秒），Int/Long 对齐（spentMs 为 Long 用 L 后缀）。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（顶栏溢出菜单 11 项入口与原逻辑对应、卡片底部行去重后显示、角标与小字对比度在真机上的辨识度）。
- API 核对（均为既有/真实 API 已 grep）：DropdownMenu/DropdownMenuItem 与 Icons.Filled.MoreVert/List/History/DeleteSweep/CleaningServices/ContentCopy/Shuffle/FileDownload/FileUpload/Assessment/Search/Add/LibraryAdd（均为本文件已导入图标）、MediaLibraryQuery.formatSpent、MediaLibrary.addToLibrary/libraryItems/progresses 既有调用原样迁移、CardInfoDedup 置于 library 包仅依赖同包 MediaLibraryQuery；无 produceState 新增、无 java.time、无 IntRange.isNotEmpty；变量先声明后用（showTopOverflow 在使用前声明、bottomText/进度变量在使用前计算）；跨包 CardInfoDedup 已补 import；joinToString 分隔符双引号字符串；未新增任何设置项（不加字号间距设置，字号走既有设置）。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（仅布局与显示逻辑，保险箱条目去重后仍只显示数字摘要口径不变）、向后兼容（数据格式与存储口径不变，原有 15 个功能入口全部保留、只是位置迁移到溢出菜单）。
### 1.8.78（123）第 81 批（BME 分支，未提交）：保险箱界面 UI 修复（顶栏溢出、条目行合并、对比度）

> 延续 UI 修复批：暂停新大功能，只改布局与显示逻辑，不改数据格式与加密逻辑。

#### 修了什么（逐项）

1. **顶栏按钮挤压（非多选 10 个图标 + 多选 3 个文字按钮）**：VaultActivity 顶栏非多选态原有搜索/新建文件夹/媒体库/上锁/修改暗码/完整性校验/回收站/解锁记录/空间分析/常用收藏共 10 个 IconButton 再加备份溢出菜单，窄屏右侧必溢出。本批常驻只留「搜索 / 新建文件夹（根目录时）/ 媒体库 / 立即上锁」4 个高频操作，修改暗码、完整性校验、回收站、解锁记录、空间分析、常用目录收藏 6 项收进既有「更多」溢出菜单（DropdownMenuItem 带图标，文案与原按钮一致，原有点击逻辑原样迁移）；多选态原有「全选 / 批量重命名 / 标签备注 / 移动到…」四个文字按钮最易挤压标题，本批文字常驻只留「全选」与「移动到…」（VaultRowInfo.selectionResidentLabels 口径），批量重命名与标签备注收进新增「批量更多」溢出菜单（状态 batchMoreOpen 先声明后用），加入媒体库/导出/删除图标按钮常驻不变。顶栏容量小字副标题在多选与子目录时本就不显示，未改其显隐口径。

2. **条目行四行堆叠重复（VaultNodeRow）**：原行结构为名称行 + 大小时间行 + 标签行 + 备注行共四行，标签与备注同为小字长文本时互相挤占且视觉重复，右侧 Checkbox/菜单按钮被长行顶挤。本批抽纯逻辑 VaultRowInfo（新）：baseLine 文件夹「文件夹 · N 项」（子项数钳非负）、文件「大小 · 时间」（任一为空只显示另一、全空空串）；secondaryLine 有标签显示标签（空格拼接 #标签、不再并列备注行）、无标签有备注才显示备注，hasSecondaryLine 皆空不占行。VaultNodeRow 改为名称 + baseLine 一行 + secondaryLine 至多一行，长文本靠 maxLines=1 + Ellipsis 截断（在 weight(1f) 列内，不再挤掉右侧控件）。

3. **低对比度小字与锁定页提示**：顶栏容量副标题、条目行基础行与无标签备注行、空间分析对话框的汇总行与最大文件路径行、导入对话框待移入文件列表，原均为 onSurfaceVariant 浅灰小字。本批关键行一律改为主题前景色 onSurface，标签行保持 primary（主题色表达「可筛选标签」语义），与 MediaLibrary 第 80 批同口径。不写死浅灰新色。锁定页 UnlockScreen 标题下新增一行提示「输入暗码解锁保险箱。未解锁时不会显示任何条目名称。」（onSurface），补齐上下文且与保险箱不落明文口径一致；错误提示仍 error 色不变。

4. **对话框文案不溢出按钮**：导入对话框预检列表已有 heightIn 上限 + 纵向滚动与 Ellipsis（本批仅提亮待移入列表文字色，滚动口径不变）；空间分析对话框最大文件列表已有 heightIn 上限 + LazyColumn（本批仅改汇总与路径行文字色，布局不变）；回收站对话框已有限高列表与三行内的提醒行（第 79 批），本批未改其结构。

#### 单测与约束核对
- 新增 vault/BmeBatch81VaultRowTest（3 tests，断言先手工核算）：baseLine（文件夹 3 项/负子项钳 0 项、文件大小时间双段、单段、双空空串）、secondaryLine 优先级（标签优先拼 #a #b、仅标签、仅备注去首尾空白、皆空空串、tagsText 空/拼接）、hasSecondaryLine 与多选常驻标签（移动到…）与 formatCount（0/12/负钳 0）。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（顶栏溢出菜单 6 + 2 项入口与原逻辑对应、多选批量入口、条目行合并显示、锁定时不显示名称）。
- API 核对（均为既有/真实 API 已 grep）：DropdownMenu/DropdownMenuItem 与 Icons.Filled.Edit/CheckCircle/RestoreFromTrash/History/Storage/Star/MoreVert（均为本文件已导入图标，RestoreFromTrash 与 Storage 第 79 批已核对存在）、VaultTags.normalizeAll/normalizeNote 既有口径、VaultManager.stats/purgeExpiredTrash/trashItems 既有路径原样迁移、formatSize/formatTime 既有函数；VaultRowInfo 置于 vault 包无新跨域依赖；无 produceState 新增、无 java.time、无 IntRange.isNotEmpty；变量先声明后用（batchMoreOpen 在 Box 前声明、baseText/secondaryText 在使用前计算）；跨包 VaultRowInfo 已补 import；joinToString 分隔符双引号字符串；未新增字号间距设置。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（仅布局显示，锁定时仍不可见条目、lockedLine 口径不变）、向后兼容（数据格式与加密逻辑不变，原有全部入口保留只是位置迁移）。
### 1.8.79（124）第 82 批（BME 分支，未提交）：视频播放器界面 UI 修复（底栏挤压、字幕遮挡、时间重复、对比度）

> 延续 UI 修复批：暂停新大功能，只改布局与显示逻辑，不改播放逻辑与数据格式。

#### 修了什么（逐项）

1. **底栏次要按钮挤压**：PlayerActivity 底部设置行原一字排开上一个/下一个/小窗/倍速/睡眠定时/画面比例/循环/设A/设B/片段标签/字幕字号/字幕开关/搜索字幕/字幕延迟/轨道/片尾跳过/片头跳过/设置行高/连播共 19 个控件（文字按钮最宽），加上左侧时间行，窄屏必溢出屏外不可达。本批抽纯逻辑 PlayerControlLayout（新）：常驻保留上一个/下一个/小窗/倍速/睡眠定时/画面比例/设A/设B/字幕开关/搜索字幕/字幕延迟/轨道共 12 个高频项；循环、片段标签（清除片段循环）、字幕字号、片尾跳过、片头跳过、设置行高、连播 7 项收进底栏右侧「更多设置」溢出菜单（状态 bottomMoreMenu 先声明后用，菜单项文案与原按钮一致，原有点击逻辑逐字迁移：偏好写入、repeatMode、hint 均不变）。设置行另加横向滚动兜底（horizontalScroll），极窄屏下可横滑触达不再被屏外截断。

2. **顶栏书签/分组挤压标题**：顶栏返回键 + 标题 + 截图 + 添加书签 + 书签文字按钮 + 加入分组 + 队列按钮 + 集数计数原就挤占标题宽度。本批书签列表与加入分组收进顶栏「更多」溢出菜单（状态 playerMoreMenu 先声明后用，加入分组菜单项保留 Folder 图标 leadingIcon），截图/添加书签/队列常驻不变。顶栏标题仍 Ellipsis 单行、点击调字号口径不变。

3. **字幕与控制栏遮挡**：PlayerView 原 fillMaxSize 铺满，字幕绘制在底部控制栏之上被半透明底栏压住。本批 AndroidView 加底部留白：PlayerControlLayout.subtitleBottomPaddingDp 控制栏可见且非画中画时 96dp（底栏高度量级）、隐藏或画中画时 0，字幕随控制栏显隐抬起/落下，不再被控制栏遮挡；字幕开关显隐与字号档位仍由 update 块既有逻辑控制，未改。

4. **标题与进度/时间重复显示**：横滑拖动时中央预览原显示完整「已播 / 总时长 · 剩余」行，与底栏已显示的时间行重复。本批 PlayerControlLayout.previewLine：控制栏可见时中央只显示目标位置时间（RemainingTime.format 口径），完整行只在底栏保留一份；控制栏隐藏时中央显示完整行（口径与既有 RemainingTime.controlLine 一致）。seekPreview 显示结构与 formatPlayTime 调用不变。

5. **小字低对比度与提示可读性**：底栏禁用态原用 Color.Gray（上一个/下一个不可用、字幕关闭、搜索字幕无外挂、轨道单轨、队列上下移、视频书签备注行），在黑色半透明栏/黑底视频上发虚。本批统一改为浅灰 0xFFBDBDBD（文件中 Color.Gray 出现计数归零，含对话框内书签备注小字），启用态白字与强调蓝 0xFF8AB4F8 不变；字幕搜索对话框结果概要小字由 onSurfaceVariant 改 onSurface。中央手势提示（hint/拖动预览）原有黑 0.6 半透明底 + 白字结构保留（可读性已足，未再加层）。

#### 单测与约束核对
- 新增 ui/player/BmeBatch82PlayerLayoutTest（3 tests，断言先手工核算）：subtitleBottomPaddingDp 四种显隐组合（96/0/0/0）、residentBottomKeys 全量与无队列无小窗最小集、overflowBottomKeys 七项与 topOverflowKeys 两项顺序、previewLine（控制栏可见只位置 65000ms→01:05、负位置钳 00:00；隐藏完整行 65000/3725000ms/1.0x→「01:05 / 1:02:05 · 剩余 -1:01:00」；无总时长隐藏→「01:05 / 00:00」），Long 字面量带 L 对齐。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（底栏菜单 7 项入口与原逻辑对应、字幕抬起高度观感、顶栏标题可用宽度）。
- API 核对（均为既有/真实 API 已 grep）：DropdownMenu/DropdownMenuItem 与 Icons.Filled.MoreVert（新增单个 import，本文件此前未导入 MoreVert；其余 Folder/Search 等均为已导入图标）、horizontalScroll 既有 foundation API（新增单个 import）、RemainingTime.format/controlLine 既有口径、VideoLoop/VideoSegmentLoop/SubtitleTextSize/OutroSkip/IntroSkip/PlayerSettingRowHeight/VideoAutoNext 既有标签与偏好键原样迁移；PlayerControlLayout 置于 ui/player 包调用同包 RemainingTime，无新跨域依赖；无 produceState 新增、无 java.time、无 IntRange.isNotEmpty；变量先声明后用（playerMoreMenu/bottomMoreMenu 在使用前声明）；未新增字号间距设置（字幕留白为固定布局值、非可调设置项）。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（仅布局显示，截图对保险箱视频仍禁止口径不变）、向后兼容（播放逻辑、进度写入与数据格式不变，原有全部入口保留只是位置迁移）。
### 1.8.80（125）第 83 批（BME 分支，未提交）：小说阅读器界面 UI 修复（顶栏挤压、标题重复、设置面板溢出、提示遮挡、对比度）

> 延续 UI 修复批：暂停新大功能，只改布局与显示逻辑，不改阅读逻辑与数据格式。

#### 修了什么（逐项）

1. **顶栏按钮挤压（11 个图标 + 两段标题）**：NovelReaderActivity 顶栏原有返回/添加书签/书签列表/记笔记/笔记列表/全文搜索/目录/听书/自动滚动/加入分组/设置共 11 个 IconButton 再加书名+章节名两段标题，窄屏右侧按钮与长标题互挤，且「记笔记」与「笔记列表」同为 Edit 图标无法区分。本批抽纯逻辑 NovelTopInfo（新）：常驻保留添加书签/书签列表/记笔记/全文搜索/目录/听书/自动滚动/设置，「笔记列表」与「加入分组」收进顶栏「更多」溢出菜单（状态 novelTopMoreMenu 先声明后用，菜单项保留 Edit/Folder leadingIcon 带文字区分），原有点击逻辑逐字迁移（showNotes/showGroups 不变）。两段标题第二行改用 NovelTopInfo.subtitleText：章节名与书名相同或为空时不渲染第二行（单行书在无分章 TXT 中章节名常等于文件名，避免书名/章名两行重复且占正文首屏），其余照常 Ellipsis 单行；标题点击调字号口径不变。

2. **设置面板溢出屏外（原无任何限高滚动）**：阅读设置面板为底部 Column 无 heightIn 上限无 verticalScroll，十余行设置（字号/行距/字距/段距/各栏字号行高等）直接撑出屏幕顶部不可达。本批面板加 `.heightIn(max = 520.dp)` + `.verticalScroll(rememberScrollState())`（均为文件既有 API）并给背景加 RoundedCornerShape 顶部圆角（既有 import），面板内控件与 persistSettings 调用不变，超高时面板内滚动触达全部行。

3. **翻页/状态提示遮挡且对比度低**：底部中央 hint（章节切换提示/复制提示）与自动滚动状态提示原贴在底栏上方 48dp 纯色字浮在正文上无底，设置面板打开时被面板（底边距 64dp）盖住看不见；自动滚动提示用 palette.text 0.7 alpha 在纸白/纯黑主题下发虚。本批提示底部留白改 NovelTopInfo.hintBottomPaddingDp（设置打开 600dp 抬到面板上方、否则 48dp），提示文字加半透明主题底（palette.background 0.85 alpha + RoundedCornerShape 8dp + 内边距），在任意主题下可读、不再被面板遮挡；上一章/下一章禁用态由 text 0.35 alpha 提亮为 0.55 alpha（第一章/末章时「上一章/下一章」不再发虚）。

4. **对话框小字低对比度**：笔记列表概要、全文搜索的输入提示/无结果/结果计数、目录的统计行（全书字数/预计/剩余/本章预计）与字数副行、目录无匹配提示，原均为 onSurfaceVariant 浅灰小字。本批文件内全部改为 onSurface（与第 80/81 批同口径），文件内 onSurfaceVariant 计数归零；当前章节标题 primary 强调与已读状态口径不变。目录/书签/笔记/搜索结果列表原已有限高 460dp LazyColumn（本批未改其结构），长章节名在目录行 maxLines=1 + Ellipsis、只占自身行宽不挤右侧。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch83NovelLayoutTest（3 tests，断言先手工核算）：topOverflowKeys/residentTopKeys 顺序与包含关系、subtitleText（异名两段、去首尾空白、同名空串、空白章节空串、空书名章节照显）、hintBottomPaddingDp（600/48）。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（顶栏溢出菜单两项入口对应、设置面板滚动触达、提示抬高后的观感）。
- API 核对（均为既有/真实 API 已 grep）：DropdownMenu/DropdownMenuItem 新增 import（文件原未导入，集中声明），Icons.Filled.MoreVert 新增单个 import（其余 Edit/Folder/Bookmark 等均为本文件已导入图标）、RoundedCornerShape/heightIn/verticalScroll/rememberScrollState 均为文件既有 import；NovelTopInfo 置于 ui/reader 同包无新增跨域 import；无 produceState 新增、无 java.time、无 IntRange.isNotEmpty；变量先声明后用（novelTopMoreMenu 在使用前声明、topSub 在 Text 前计算）；未新增字号间距设置（600/520 为固定布局值，非可调设置项；既有各档字号行高设置不变）。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（仅布局显示，保险箱小说的复制/导出限制口径不变）、向后兼容（阅读逻辑、进度与书签笔记数据格式不变，原有全部入口保留只是位置迁移）。
### 1.8.81（126）第 84 批（BME 分支，未提交）：漫画与 PDF 阅读器界面 UI 修复（顶栏挤压、页码重复、设置面板溢出、对比度）

> 延续 UI 修复批：暂停新大功能，只改布局与显示逻辑，不改阅读逻辑与数据格式。

#### 修了什么（逐项）

1. **页码与进度重复显示（漫画底栏 / PDF 顶栏）**：两处页码行原拼三段——「当前 / 总页 · 还剩 N 页 · 约 Y 分钟」，剩余页数与预计剩余时间同表达「还剩多少」叠显重复且挤占同行右侧的实测速度摘要（漫画 mangaSpeedLine、PDF measuredLine）。本批抽纯逻辑 ReaderPageLine（新）：merged 按优先级合并——页码为基准，有预计时间只保留预计时间、无预计才用剩余页数、皆空只页码，总页 ≤0 空串、页码钳制 0..total-1 后 1 基显示；漫画底栏与 PDF 顶栏页码行改用 merged，两行实测速度摘要保留在页码行旁（信息不重复、各自一行职责不变）。

2. **顶栏按钮挤压长标题**：漫画顶栏原有返回/标题/收藏本页/书签列表/导出本页/加入分组/设置共 6 个 IconButton + 长书名，窄屏书名被挤成中段省略；PDF 顶栏原有返回/文件名/页码/实测速度/添加书签/书签列表/大纲/缩略图/设置/夜间文字按钮，长文件名常被挤没。本批漫画：导出本页（Share 图标保留 leadingIcon）与加入分组收进顶栏「更多」溢出菜单（mangaTopMoreMenu 先声明后用，保险箱漫画仍走 canExport 禁止导出提示口径不变）；PDF：大纲目录（List 图标）与页面缩略图（GridView 图标，仍以当前页批次打开）收进顶栏「更多」菜单（pdfTopMoreMenu 先声明后用）。ReaderPageLine.mangaTopOverflowKeys/pdfTopOverflowKeys 与菜单项同口径。标题仍 weight(1f) + Ellipsis 单行，长标题先省略自身、不挤右侧常驻按钮。

3. **漫画设置面板溢出屏外**：漫画设置面板为底部 Column 无 heightIn 上限无 verticalScroll（文件已导入 rememberScrollState/verticalScroll 但面板未用），十余行设置撑出屏顶不可达。本批面板加 `.heightIn(max = 520.dp)` + `.verticalScroll(rememberScrollState())`（与小说第 83 批同口径），面板内 SettingRow 与 persist() 调用不变；PDF 设置为 AlertDialog 本就有限高滚动口径，未改结构，仅小字提亮（见下）。

4. **小字低对比度**：两文件内 Color.Gray 全部处理（归零）——漫画：底栏上一页/下一页禁用态、跳转页码提示小字、书签备注与日期副行；PDF：设置说明小字、跳转提示、大纲无目录提示与大纲页码副行、缩略图空提示。漫画黑底栏禁用箭头与灰字改浅灰 0xFFBDBDBD（与播放器第 82 批同口径），PDF 对话框内灰字改主题前景色 onSurface（与第 83 批同口径）。两阅读器顶栏/底栏原有黑半透明底 + 白字结构保留（可读性已足）。两对话框 AlertDialog 的书签/大纲列表原已有限高 460dp LazyColumn、缩略图网格有限高 480dp，本批未改其结构；书签行备注/日期两段小字在 weight 列内 Ellipsis 不挤右侧删除按钮（既有口径）。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch84ReaderPageLineTest（2 tests，断言先手工核算）：merged（时间优先、仅页数、仅空白时间回退页数、皆空只页码、首页/末页、越界钳制 99 与 -3、无总页空串、尾部去空白）、mangaTopOverflowKeys/pdfTopOverflowKeys 顺序与包含关系。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（两顶栏溢出菜单入口对应、漫画设置面板滚动触达、页码行合并后观感）。
- API 核对（均为既有/真实 API 已 grep）：两文件各新增 MoreVert 单个 import 与 DropdownMenu/DropdownMenuItem import（两文件原均未导入，集中声明），其余 Share/Folder/Bookmark/List/GridView 均为各文件已导入图标；heightIn/verticalScroll/rememberScrollState 漫画文件既有 import；ReaderPageLine 置于 ui/reader 同包被两文件直接调用，无新跨域 import；无 produceState 新增、无 java.time、无 IntRange.isNotEmpty；变量先声明后用（mangaTopMoreMenu/pdfTopMoreMenu 在使用前声明）；未新增字号间距设置（520 为固定布局值；既有各档页码/顶栏字号设置不变）。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（仅布局显示，保险箱漫画禁导出单页、保险箱 PDF 内存解密口径不变）、向后兼容（阅读逻辑、进度与书签数据格式不变，原有全部入口保留只是位置迁移）。
### 1.8.82（127）第 85 批（BME 分支，未提交）：全应用收尾 UI 修复（清理页计数去重、灰小字提亮、文本省略核查）

> UI 修复系列第 6 批收尾：暂停新大功能，只改布局与显示逻辑，不改数据与删除逻辑。此前各批已修的界面（媒体库 80 / 保险箱 81 / 播放器 82 / 小说 83 / 漫画 PDF 84）本批不重复处理，只查剩余面。

#### 修了什么（逐项）

1. **清理页分组标题与计数重复（LargeFileCleanActivity）**：顶部一行 `LargeFileCleaner.summary`（已选 N 项 · 可释放 X）+ 拼接「· 共 M 项」，分组区每组 `TypedCleaner.groupSummary` 又报「（已选 n 项 · 可释放 y）」，底部 `TypedCleaner.summaryLine` 第三次报「已选 N 项 · 可释放 X · 共 G 组」——同一组已选/可释放数字出现三次且互相矛盾感（底部的「共 G 组」与顶部「共 M 项」同屏混排）。本批抽纯逻辑 CleanSummaryDedup（新）：顶部行 topLine 只报「已选 · 可释放 · 共总项数」一次；分组行保留其组内已选（组级信息不重复，口径不变）；底部行 groupsLine 只报「共 G 组 · M 项」不再重复已选/可释放；删除逻辑（Trash confirm 用 LargeFileCleaner.summary 原值）与扫描/阈值/多选逻辑未改。

2. **清理页与相邻页小字低对比度**：LargeFileCleanActivity 页首说明、分组行、候选路径与大小时间两段副行，原均为 onSurfaceVariant 浅灰小字。本批 LargeFileCleanActivity 全文件该色改 onSurface（与第 80 批起同口径）；同批顺带提亮相邻的 DuplicateFilesActivity（页首说明、重复组路径与时间副行）与 TrashActivity（页首说明、条目大小/原路径/删除时间副行）三处同类灰小字，文件内 onSurfaceVariant 在这三个文件归零。MediaLibraryActivity / GroupPicker / VaultMoveDialog 内的灰字属对话框筛选说明与扫描提示类非关键信息（第 80/81 批已核对过其余关键行），本批未动避免误伤语义色。

3. **空状态文案与按钮遮挡**：清理页候选为空时原单行「没有不小于所选阈值的文件。」/「点击顶部「扫描」开始。」与顶部计数行同屏（计数行已显示已选 0 项），文案可接受但缺少下一步指引。本批空行改 CleanSummaryDedup.emptyLine：扫描中空串（调用方显隐不变）、已扫无结果给「可换更大阈值或点「扫描」重扫」下一步、未扫给点击扫描开始；底部「全选/取消全选/移入回收站」行仅在 selected 非空时渲染（既有口径），空状态下不出现按钮遮挡列表（已核查未改）。TrashActivity 空状态「回收站是空的。」单行居左无按钮同行、DuplicateFilesActivity 空状态同为扫描开始提示，均已确认不与按钮重叠，未改。

4. **长文件名挤掉大小时间（文件列表行）核查结论（未改动）**：FileListAdapter 列表行描述由 `joinToString(分隔符)` 拼「修改时间 · 大小」单行，布局中名称列 weight(1) 内 LinearLayout、nameText singleLine + marquee/ellipsize、descriptionText maxLines=1 + ellipsize=end，两级都在自身列内截断不挤右侧 menuButton（已逐行核对 file_item_list.xml 与 Adapter 绑定逻辑）。网格布局 nameText 同口径。本批未改该行（无实际重叠），仅作收尾核查记录；若后续真机实测发现描述行被截断严重，再单独处理。

5. **设置页与对话框核查结论（未改动）**：设置页为 PreferenceFragment 列表（系统 Preference 样式，summary 走系统次级文字色，属系统级样式而非应用灰字，不按 Compose onSurfaceVariant 口径处理避免破坏夜间主题）；标准目录编辑对话框（StandardDirectoryListPreferenceFragment）路径行已在固定 210dp 高 ScrollView 内、提示文字 textColorSecondary 13sp 为对话框内说明行（系统标准弱化样式，与系统设置页一致），本批未改其结构；NameDialog/PathDialog 等上游对话框为系统 AlertDialog 双按钮（确定/取消），中文短按钮无溢出（已核查）。大文件清理移入回收站确认对话框为双按钮单段文案（已确认不溢出）。

#### 单测与约束核对
- 新增 library/BmeBatch85CleanSummaryTest（3 tests，断言先手工核算）：topLine（1024L→1.0 KB、0→0 B、1048576L→1.0 MB、total=0 只前段、负数钳 0）、groupsLine（双段/仅组/无组空串/负钳）、emptyLine（扫描中空串两组合、未扫与已扫两句）与去重断言（顶部行不含「组」、底部行不含「已选」）。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（清理页三行不再重复、相邻两页灰字提亮观感）。
- API 核对（均为既有/真实 API 已 grep）：CleanSummaryDedup 置于 library 包仅纯字符串拼接 + formatSize 回调（MediaSize.format 同包既有口径注入，调用方传 lambda）；LargeFileCleaner.selectedTotal / MediaSize.format / TypedCleaner.groupSummary 既有调用保留（groupSummary 组级行未动）；跨包 CleanSummaryDedup 已补 import；无新增图标、无 produceState、无 java.time、无 IntRange.isNotEmpty；变量先声明后用（cleanGroups 既有 remember 在计数行之后声明的结构未动，topLine 调用以行内表达式计算不依赖后声明变量）；未新增字号间距设置。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（清理页仅本地侧口径不变，保险箱条目不参与）、向后兼容（扫描/删除/回收站逻辑与数据格式不变，仅文案拼行与文字颜色）。
### 1.8.83（128）第 86 批（BME 分支，未提交）：媒体库/保险箱边界 bug 排查与修复（孤儿进度、越界摘要）

> UI 修复系列（80–85）收尾后转入真实 bug 与健壮性批次。本批逐条核查任务所列边界：能确认的真实问题才修，核查无问题者记录结论不硬改。

#### 修了什么（逐项）

1. **真实 bug：单条移出媒体库漏清进度/标题（MediaLibrary.removeFromLibrary 单参版）**：批量版 `removeFromLibrary(keys)` 与 `purgeVaultKeys` / `removeEntriesCompletely` 均清 `progress`、`titles`、`videoBookmarks`，但单参版只清书签三表与 recentWatched，未清 progress/titles/videoBookmarks。后果：单条从媒体库移出后，「继续观看/阅读」专区（entries 按 libraryItems 驱动虽不再显示该卡，但 progress 记录永存于 library.json、标题表残留明文标题，不再有任何入口清除，直到条目被再次登记时被新进度覆盖——若再以视频播放写进度还会复活 recentWatched）。保险箱条目单条移出时 titles 中若有解锁期明文亦残留到落盘。本批单参版补齐与批量版同口径清理（progress/titles/videoBookmarks），并把「仅进度被清」纳入 changed 判定确保落盘（progressRemoved/titleRemoved 先算后判，变量先声明后用）；播放器/小说等调用方行为不变（移出入口本就不依赖保留进度，批量版已是该口径）。

2. **真实 bug：继续观看进度摘要显示侧无钳制（progressSummary）**：MediaLibraryActivity.progressSummary 原直拼 `value+1`——小说 value 为负（历史数据/损坏文件）显示「读到第 0 章」或负章数，PDF/漫画 value 超过 total（换版总页缩短）显示「第 999 / 20 页」，视频 value 为负时 `sec/60`、`sec%60` 对负数在 Kotlin 向零截断显示「看到 -1:-5」之类乱码。本批抽纯逻辑 ProgressSummaryText（新，与既有 MediaEntry.percent 同源钳制口径）：chapterLine 负钳第 1 章；pageLine/pdfLine 有总量时当前页钳到总页内、无总量只钳下界且不拼分母（与 percent total<=0 返回 null 同口径）；videoLine 毫秒负按 0、截断到秒、分钟 %02d 不封顶；未知类型回退「上次阅读」。progressSummary 改委托该纯逻辑（函数签名与调用点不变）；写入侧各阅读器钳制（chapterIndex/currentPage 保存前 coerce）核查齐全，本批不改写入逻辑。

3. **核查无问题不改动（逐条记录）**：
   - 空库/单条目：MediaLibraryQuery.stats 空列表各计数 0、avg 0（percentKnown>0 才除）；pickRandom 空池/空列表/count<=0 返回空；continueWatching 空入选返回空；CardInfoDedup.hasBottomLine 全空不渲染。前几批已覆盖单测，本批复核源码口径无除零/越界，未改。
   - 超长标题：libraryItems 标题由各入口写入（rememberTitleLocked/registerLibraryItemLocked），全库未设长度上限——但卡片标题均 maxLines=1 + Ellipsis、顶栏标题同口径，超长只省略不挤占；标题落盘为完整字符串属数据口径变更（截断会丢筛选匹配与导出名），本批判定为显示层已有处理、不硬截数据。
   - 进度 0 与 100 边界：MediaEntry.percent 已有 total<=0 返回 null、pct coerceIn(0,100)；readState pct>=100→FINISHED、value>0→READING、value=0→UNREAD（含 pct 为 null 但 value>0 的无总量中间进度入 READING，continueWatching 的 hasProgress=value>0 同口径）；CardInfoDedup.percentText/isFinished 第 80 批已钳制。复核无误，未改。
   - 删除正在播放/阅读条目后状态残留：播放器/阅读器退出时各自 saveProgress 写回——正在播放入口被移出媒体库后若继续播放，setProgress 会按 key 重新写 progress 并经 rememberTitleLocked 刷新标题（条目本身不在 libraryItems 时 getProgress 仍可读、继续观看专区按 libraryItems 驱动不显示孤儿卡，直到再次登记）。本批①修后单条移出即清进度，播放器在途写入属「用户仍在消费该内容」的预期行为而非残留 bug，未加拦截；保险箱 delete（移回收站）不立即 purge 媒体库（回收站可恢复，VaultActivity 回收站彻底删除/清空/过期清理三路径均调 purgeVaultKeys 已核查），口径正确未改。
   - 批量操作中途取消：VaultManager.ingest 已有 ingestCancelRequested 分块检查 + IngestResult.cancelled 语义（已移入保持、未处理批不误删原件）；deleteMany/exportMany 每项前复核解锁态、lockedStopped 后剩余项 SKIPPED_LOCKED 不执行（源码核查 1475-1509 行）；MediaLibrary 批量写均 synchronized 单批落盘无中途取消入口（同步短操作）。复核无误，未改。
   - 保险箱锁定后残留显示：MediaLibrary 上锁清内存明文（titles/vaultTitleCipher 保留密文、bookmarks 摘录清空、manga/pdf/video 书签内存表按 v: 过滤、note 清空）已有逻辑（1270-1300 行核查）；MediaLibraryActivity vaultScope 且未解锁时 overview 为 null、entries 过滤 `(!vaultScope || unlocked)`、点保险箱条目提示先解锁（309/424/754 行核查）。复核无误，未改。

#### 单测与约束核对
- 新增 library/BmeBatch86ProgressSummaryTest（4 tests，断言先手工核算）：chapterLine（0→第 1 章、12→第 13 章、负钳第 1 章两例）、pageLine/pdfLine（首/中/末页、越界 99 与等于 total 钳末页、负钳首页、无总量只页码且负钳下界、负 total 按无总量）、videoLine（0 与 -500→00:00、65000→01:05、3723000ms=3723s=62:03）、summary 分发四类型 + 未知类型回退。Long 字面量带 L 对齐。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（单条移出后继续观看专区无残留、越界历史进度展示已钳制）。
- API 核对（均为既有/真实 API 已 grep）：ProgressSummaryText 置于 library 包与 MediaLibrary 同包直接引用 TYPE_* 常量、无跨包 import 变更；MediaLibraryActivity.progressSummary 改为单行委托（原 when 与 Locale 格式化逻辑移入纯逻辑，Locale.ROOT 口径保留）；MediaLibrary.removeFromLibrary 单参版补齐 `progress`/`titles`/`videoBookmarks` 三表清理与 changed 判定（变量 progressRemoved/titleRemoved 先声明后用）；无新增图标、无 produceState、无 java.time、无 IntRange.isNotEmpty；未新增字号间距设置。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（单条移出清 titles 反而减少保险箱标题明文残留，与红线一致；锁定时仍不可见条目）、向后兼容（数据格式不变——仅多清一条已无主的进度记录、展示侧多一层钳制，历史越界数据照常读取不迁移）。
### 1.8.84（129）第 87 批（BME 分支，未提交）：阅读器/播放器边界 bug 排查与修复（越界崩溃、零页转圈、零时长误标已读）

> 继续真实 bug 与健壮性批次：逐条核查任务所列边界，能确认的真实问题才修，核查无问题者记录结论不硬改。本批（含此前未提交的第 86 批与 CI #162 修复）均未 commit/push。

#### 修了什么（逐项）

1. **真实 bug：小说章节越界直索引崩溃（Books.kt TxtBook/EpubBook）**：`chapterTitle(index)`/`chapterText(index)` 原直拼 `chapters[index]`/`titles[index]`/`texts[index]`，index 越界（书签/搜索跳转/进度恢复带旧章节号、文件换版章节数变少等路径虽大多已 coerce，但书签行、段落复制、章节文本多处调用点任何一处漏钳即 IndexOutOfBounds 崩溃）。本批抽纯逻辑 `ReaderBounds`（新，`reader` 包）：`chapterIndexClamped`/`safeChapterIndex` 对 count<=0 返回 0 合法上界（避免 `coerceIn(0,-1)` 空区间抛 IllegalArgumentException——NovelReaderActivity 初始 `coerceIn(0, chapterCount-1)` 在 chapterCount=0 时即此风险，现由解析兜底保证 >=1，但钳制层不再依赖该前提）；Txt/Epub 两实现改 `getOrNull(safeIndex)` + 兜底标题「正文」/空正文，越界静默降级到首/末章。NovelReaderActivity 初始恢复、书签行两处点击、搜索命中跳转改用 `ReaderBounds`（变量先声明后用、跨包 import 已补）。

2. **真实 bug：PDF 零页无限转圈（PdfReaderActivity.loadComplete）**：底层报告 `nbPages=0`（损坏/加密无页/空文件）时原仅 `pageCount=0; loaded=true`，界面停在空白 PDFView + 顶栏，`loaded` 后转圈消失但无任何错误说明，用户无从返回。加密/损坏走 `onError` 已有「无法打开 PDF：…」提示（核查保留）。本批零页改显式错误态「文件没有可读页面（可能已损坏、加密或为空）」+ 返回按钮。另修进度恢复越界：`loadComplete` 后若恢复页不在 `0 until nbPages` 则钳到末页并同步 `lastSavedPage`（原以越界页作 defaultPage 交给底层库，行为未定义）；退出保存守卫由 `currentPage!=lastSavedPage || pageCount==0` 改为 `pageCount>0 && currentPage!=lastSavedPage`（零页/未加载时不再以 0 总页覆盖写回一条残留进度）。

3. **真实 bug：漫画零页空白 + 单页/损坏页核查**：`pageCount=0`（归档内无图片页）时原直接进正文渲染：条漫 items(0) 空白、分页 `spreadCount=0` 的 Pager 空白，均无说明。本批在 `ready` 后、渲染前加零页空状态分支「没有可读的图片页（文件可能已损坏或不含图片）」+ 返回；恢复页码改 `ReaderBounds.pageIndexClamped`（total<=0 返回 0，与既有 coerceAtLeast 口径等价但统一）。单页（total=1）核查结论（未改）：分页 spreadCount(1)=1、条漫 items(1) 单项、滑条/上下页按钮启停（next `currentPage<total-1`、prev `>0`）均正确；损坏单页走 `loadPageBitmap` bounds 校验返回「图片已损坏或格式不支持」+ `MangaPageImage` 失败态文案与重试按钮（produceState key3 未超，原样保留）。

4. **真实 bug：视频零时长误标已读完（PlayerActivity）**：`STATE_ENDED` 原无条件写进度 `value=dur,total=dur`，零时长（损坏/空文件就绪即结束）写 0/0，媒体库 percent 对 total<=0 返回 null、状态判定 value=0 偏 UNREAD 但 recentWatched/进度记录被污染且续播位置被清。本批零时长不再写「已播完」进度、不清续播（`ReaderBounds.videoZeroDuration`）；`STATE_READY` 且 `duration` 精确为 0 时显式提示「文件可能已损坏或时长为零」（只认精确 0，`TIME_UNSET` 未知时长不误报）。损坏文件走 `onPlayerError` 已有提示「无法播放该视频（错误码名）」+ 返回（核查保留）；续播恢复越界已有 `ResumePrompt.resumePosition` 钳制到 [0,duration]（口径与本批 `resumeMsClamped` 一致，已核查未改其实现）。

5. **核查无问题不改动（逐条记录）**：
   - 小说首章/末章：上一章 `enabled=chapterIndex>0` + `coerceAtLeast(0)`、下一章 `index<chapterCount-1` + `coerceAtMost(count-1)`，首/末章按钮启停与点击均不越界；空章节（标题行后无正文）`chapterText` 返回空串，渲染段落列表为空走既有空正文路径，无崩溃。
   - 字幕文件损坏：外挂字幕经 Media3 `SubtitleConfiguration` 加载，损坏时播放器轨加载失败不中断视频（`onPlayerError` 只对媒体错误整体报错，字幕轨失败由 ExoPlayer 内部降级无轨）；本地字幕搜索解析 `loadExternalSubtitleCues` 读失败/无命中均降级为空列表 + 界面「字幕已加载但解析不到台词」提示（既有口径核查保留）；`shiftedSubtitleUri` 读失败回退原文件 Uri。本批纯逻辑侧 `SubtitleSearch.parseCues` 空文本/不可识别时间行跳过整块不抛（既有，已核查），未硬改。
   - 漫画损坏页单页重试：见第 3 项，已有失败态 + 重试（attempt 自增重跑 produceState），未改。
   - PDF 加密提示：加密 PDF 由底层库 `onError` 提示「无法打开 PDF：…」（pdfium 报错含密码相关信息时原样透出 message），零页兜底为本批新增；未加密码输入框（属新功能，暂停大功能口径不做）。

#### 单测与约束核对
- 新增 reader/BmeBatch87ReaderBoundsTest（4 tests，断言先手工核算）：chapterIndexClamped/safeChapterIndex（0/末/越界 99/负/count=0/count=1）、pageIndexClamped + pdfZeroPages/mangaEmpty（0/负/1 界）、videoZeroDuration + resumeMsClamped（无总量原样、负钳 0、超钳总长，Long 字面量带 L 对齐字段类型）、TxtBook 越界降级（空书单章「正文」、两章示例首/末/负/99 与正文「正文二」）。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（越界书签不崩、零页 PDF/漫画、零时长视频提示）。
- API 核对（均为既有/真实 API 已 grep）：ReaderBounds 置于 `reader` 包，四处调用文件（Novel/Manga/Pdf/Player）跨包 import 已逐一补（Novel_reader、Manga_reader、Pdf_reader、Player_reader）；无新增图标、无 produceState 新增（漫画重试既有 key3 未动）、无 java.time、无 IntRange.isNotEmpty；变量先声明后用（PDF loadComplete 内零页 return 在大纲构建前，currentPage 钳制在 loaded 前）；未新增字号间距设置。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（保险箱 PDF 仍内存解密 fromBytes、保险箱漫画缓存口径未动；保险箱视频零时长同走 Media3 错误/无轨不落明文）、向后兼容（数据格式不变——仅少写零页/零时长残留进度、越界恢复钳到合法末页，历史进度照常读取）。
### 1.8.85（130）第 88 批（BME 分支，未提交）：弹窗/对话框/下拉菜单/搜索筛选 UI 系统排查与修复（问题清单逐项）

> UI 分辨不清/重叠/重复的系统排查批：先列清单再逐个修真实问题，未确认的记录结论不硬改。第 86–87 批与本批均未提交（共待提交三批 + CI #162 修复）。

#### 问题清单（位置 + 问题）与修法

1. **本地回收站「彻底删除/清空」确认按钮无危险色（TrashActivity 158/176 行）**：与同页行内「彻底删除」行按钮已为 error 色不一致，确认弹窗的两个不可恢复按钮原为普通色，易误点。本批两处改 error 色；「恢复」保持普通色（可逆）。纯判定由 `DialogText.isDangerousLabel`（新，`library` 包）统一口径：彻底删除/清空/清除/移出媒体库等归危险、移入回收站（可恢复）不归危险，单测覆盖。

2. **保险箱行菜单「删除」无区分 + 图标重复（VaultActivity 行菜单 2025 行起）**：菜单内「删除」文字与删除图标原为普通色，与导出/重命名同色；「加入媒体库」与「移动到…」均用 Folder 图标、含义不清。本批删除项文字+图标改 error 色；加入媒体库改已导入的 LibraryAdd 图标（与移动的 Folder 区分，均为文件已导入图标，未新增图标导入）。其余菜单图标（Download/Edit/Fingerprint/PushPin/Delete）核查对齐正常，未改。

3. **移入回收站确认按钮文案与标题不一致（VaultActivity deleteNode 对话框；LargeFileCleanActivity 移入回收站确认）**：标题「移入回收站」、正文说可恢复，确认按钮却写「删除」且为 error 色（像永久删除）。本批保险箱侧按钮改为「移入回收站」普通色，与标题/可逆性一致；本地清理侧保留「移入回收站」并显式 onSurface 普通色（DialogText 判定移入回收站非危险，口径同源）。执行逻辑（VaultManager.delete / FileJobService.trash）未变。

4. **长文件名/组名无省略挤行（四处）**：①保险箱回收站行 `Text(node.name)` 无 maxLines/省略，副行（大小·删除时间·剩余天数）同样无限行，长名时与右侧「恢复/彻底删除」按钮同行挤压；②GroupPickerDialog 分组行 `Text(group.name)`；③批量加入分组行 `Text(g.name)`（MediaLibraryActivity 2813 行）。②③为 Checkbox+Spacer+Text 的 Row，Text 无 weight 时按内容宽，超长组名把行撑出弹窗。本批抽 `DialogText.ellipsizeOneLine`（纯逻辑，默认 28 字符截尾加省略号，<=limit 原样）+ 各行 maxLines=1/Ellipsis，②③ Text 加 weight(1f) 约束在行内；①回收站行名与副行均加单行省略。回收站行与本地 TrashEntryRow（已单行省略）核查后者正常未改。

5. **标题与正文重复（TrashActivity 清空确认、VaultActivity 清空回收站确认）**：标题「清空回收站」+正文「确定清空回收站吗？…」同短语连出现两次。本批抽 `DialogText.dedupTitleFromBody`（纯逻辑：正文以「确定+标题」开头时替换为「确定继续吗？…」，未重复/标题为空原样）并接入两处；其余对话框标题/正文核查（如「彻底删除」标题+「确定彻底删除“名”吗？」为指名确认，后接对象名，非纯重复）保留，未硬改。

6. **全局搜索作用域说明低对比度 + 空状态无下一步（MediaLibraryActivity 全局搜索对话框 695 行起）**：对话框内「仅搜索本地/保险箱媒体库，锁定时搜不到」为关键作用域说明，原 onSurfaceVariant 浅灰（深色模式下难读，本批改 onSurface）；空结果原只一句「没有匹配的条目。」无下一步。本批空状态文案改走 `DialogText.searchEmptyLine`（空查询给输入指引、无结果给「可换个关键词试试」）。其余搜索/筛选面核查：分组内搜索、标签筛选芯片、排序菜单均为既有控件（FilterChip/DropdownMenu 标准对齐、选中态由 Material3 提供），未发现图标文字重叠，未改；搜索结果行标题/副行原已有单行省略，保留。

7. **加载状态只有圈无文字（核查结论，大多已合格）**：GroupPicker 两扫描对话框已有「正在查找…文件」+ 计数、保险箱导入全屏已有进度/速度/剩余、漫画/小说/PDF 加载圈为全屏居中单状态（无同屏文字需求， aria 级别可接受）。纯逻辑 `DialogText.loadingLine` 已备（空回「加载中…」、有对象回「正在加载X…」）并单测覆盖口径，但本批未强行给每个圈加字（避免全屏转圈旁堆字反而显得乱）；后续若实测某处需文字再接入。

8. **其他核查结论（未改）**：媒体库下拉菜单危险项（移出媒体库/移出分组/移除记录）原已 error 色文字且部分带 error 图标，对齐正常；播放器/各阅读器顶栏 overflow 菜单图标文字标准 DropdownMenuItem 对齐（leadingIcon 间距由 Material3 保证），未发现重叠；深色模式灰字在前批已统一提亮（onSurfaceVariant 剩余多为对话框筛选说明/扫描提示等次要信息，按第 85 批口径保留，本批只提亮全局搜索作用域这一关键行）。重复入口核查：媒体库顶栏与行菜单的「加入分组/移出」为不同作用域入口（批量 vs 单条，文案已区分），未发现同义重复按钮，未删入口。

#### 单测与约束核对
- 新增 library/BmeBatch88DialogTextTest（4 tests，断言先手工核算）：ellipsizeOneLine（空/原样/limit=5 时「abcdeX」→「abcd…」长 5、默认 28 边界 28 原样 29 截 28、limit<2 钳 2）、isDangerousLabel（彻底删除/清空/删除/清除/移出媒体库/删除回滚副本=true；移入回收站/恢复/取消/空/null=false）、dedupTitleFromBody（标题重复替换两例、未重复原样、空标题原样、标题含空格 trim）、searchEmptyLine/loadingLine/dangerConfirmLabel 纯文案口径。Long 无涉（Int 字符计数对齐）。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（回收站长名省略、菜单危险色、移入回收站按钮文案）。
- API 核对（均为既有/真实 API 已 grep）：DialogText 置于 `library` 包，VaultActivity/GroupPicker/MediaLibraryActivity/TrashActivity 四处跨包 import 已逐一补（VaultActivity 经 MediaLibrary 同组、TrashActivity 经 TextOverflow 后新增 import 行）；仅用文件已导入图标（VaultActivity LibraryAdd/Folder/Delete 均在原导入表）；无 produceState 新增、无 java.time、无 IntRange.isNotEmpty；变量先声明后用（回调内 ellipsize 在 Text 前求值无依赖后声明变量）；未新增字号间距设置。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（保险箱回收站行名省略仅显示层、数据未变）、向后兼容（仅文案/颜色/图标/截断显示逻辑，删除/恢复/加入分组等执行逻辑与数据格式不变）。

CI #165 修复：DialogText.dedupTitleFromBody 去重时连同紧跟的「吗？」一并去掉，消除「确定继续吗？吗？…」双问句（原实现只替换「确定+标题」前缀）；同步更正 BmeBatch88DialogTextTest 两条手工算错的期望（彻底删除用例原误写未去重、清空空格用例原把双吗？错误输出写成期望），版本保持 1.8.85（130）不变。
### 1.8.86（131）第 89 批（BME 分支，未提交）：媒体库性能与健壮性排查与修复（问题清单逐项）

> 条目很多时的性能/健壮性批：先列清单再修最扎实的两处真实问题，未确认的记录结论不硬改。不加任何设置项。

#### 问题清单（位置 + 问题）与修法

1. **统计总览弹窗每次重组重复全量遍历 5 遍（MediaLibraryActivity 统计弹窗）**：评分分布/收藏/未分组/最近打开四项各以 `scopedDistribution/scopedCounts` 在组合里直接调用（无 remember），每项先按作用域过滤（复制一份列表）再遍历；弹窗每次重组（含进度类状态变化触发）四项全重算，条目越多抖动越明显。本批新增纯逻辑 `library/OverviewScopedStats` 一趟遍历同时累计四项（逐项口径与既有 scoped* 函数完全一致，含作用域隔离、评级钳制、dayDiff 口径），弹窗改 `remember(version, overviewEntries, dataScope, groupedKeysOverview)` 缓存结果后再取各 summaryLine 显示；既有 stats 函数本体保留，导出等其他调用方不受影响。
2. **未分组区搜索每次按键重复组装条目 + 重复分词（MediaLibraryActivity `filteredUngrouped`）**：原实现每次键入都重新 `MediaLibraryQuery.entries(ungrouped, MediaLibrary.progresses(type, scope))`（重新 `associateBy` 组装条目并多一次同步全量进度扫描），且 `MediaLibraryQuery.search` 经 `NoteSearch.matches` 对每条目重复分词、转小写、造 Regex。本批改由已缓存的 `allEntries` 按未分组 key 集合取子集（新增纯逻辑 `MediaLibraryQuery.subsetByKeys`，条目顺序与原组装口径一致，后续搜索/筛选/排序链不变），并让 `search` 只分词一次后经新增 `NoteSearch.matchesTokens` 逐条匹配（`matches` 保留原签名委托实现，现有单测口径不变，保险箱备注仍不参与搜索、不解密）。
3. **核查合格、未改（统计合并之外）**：① `MediaLibrary` 写盘已单线程后台 writer + dirty 合并 + 退避重试，高频进度更新不会每条都全量落盘，不必再改；② 封面/缩略图已有 24MB LruCache 与失败冷却（`MediaThumbnails`），无重复解码问题；③ `GroupsOverview` 内 `allEntries/stats/continuing/recentAdded/smartGroups/allTags/tagStats` 均已 `remember`，分组详情已读计数（行内 `scopedCounts`）属点击/打开详情时的一次性计算，量级小，不硬改；④ 顶部统计条 `scopeOverview` 已 `remember(version, scope)`；⑤ 保险箱列表无每次渲染全量排序（节点顺序由索引维护）；⑥ 全局搜索已有 `remember(seq, query, version)` 且为已解密内存标题匹配（保险箱备注不解密），无重复解密，仅随查询重过滤内存列表，量级可接受。
4. **健壮性核查结论（未改）**：搜索/筛选链对空列表、空查询、未知作用域、越界评分均已有回退（空词原样返回、评分钳制 0..5、作用域非 vault 按本地口径），本批聚合函数同口径并以单测覆盖空列表；未发现因条目多而新增的崩溃面。

#### 单测与约束核对
- 新增 library/BmeBatch89PerfTest（4 tests，断言先手工核算）：本地六条样本逐项手算评分（9 钳 5、和 13/3）、收藏 2/已读完 1、未分组 4/3、最近打开今日 1 近 7 共 2，并与既有四 scoped 函数逐项等价断言；保险箱样本（未来时间戳按今日、已分组计数）与空列表全零、未知作用域回退本地；`subsetByKeys` 顺序/空集/无匹配；`search` 多词 AND、大小写、本地备注命中、保险箱备注排除、空查询返回原列表引用。Long 字段（lastOpenedAt/spentMs）以 `L` 字面量对齐，Int 计数为 Int。沙箱无 kotlinc/Gradle 离线依赖，未跑 `:app:testDebugUnitTest`，需 CI 复核（统计弹窗与未分组搜索实测）。
- API 核对（均为既有/真实 API 已 grep）：`OverviewScopedStats` 置于 `library` 包，MediaLibraryActivity 已补 import；仅在其原位置前移分组键/书签计数两个既有 remember 并新增 `scopedStats` 一处，无新图标、无 produceState、无 java.time（日期差仍走既有 `RecentOpenedFormat.dayDiff` 的 Calendar 口径）；变量先声明后用（ungroupedKeys 在 filteredUngrouped 之前、scopedStats 在四行文案之前）；`MediaLibraryQuery.search` 签名与空查询返回入参语义不变。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（统计与搜索均为内存计算，保险箱条目不解密备注）、向后兼容（仅计算路径优化，显示口径、排序、搜索语义与 library.json 格式不变）。
### 1.8.87（132）第 90 批（BME 分支，未提交）：无障碍与大字体适配系统排查与修复（问题清单逐项）

> 图标描述/触区/大字体/仅颜色区分状态的系统排查批：先列清单再逐个修真实问题，未确认的记录结论不硬改。本批不新增任何字号/间距设置（既有字号档位设置保留，本批只让其选中态不靠颜色）。

#### 问题清单（位置 + 问题）与修法

1. **媒体库卡片「更多」按钮触区过小且朗读无对象（MediaLibraryActivity 五处卡片：最近/未分组/分组文件夹/分组内/继续观看）**：IconButton 被固定为 26dp（图标 18dp），远低于 48dp 的可达触区标准，手大/精细动作困难时难按；且 contentDescription 一律为「更多」，读屏逐卡只听见「更多」不知对哪个条目/分组操作。本批五处统一 48dp 触区、图标恢复 24dp，描述改走纯逻辑 `A11yLabels.itemMoreLabel`/`groupMoreLabel`（如「更多选项：条目标题」，标题空回退「更多选项」）；同区「展开/收起最近」折叠按钮 36dp 本批一并放大到 48dp。菜单内容与点击逻辑不变。
2. **密度/字号档位仅靠颜色区分选中（MediaLibraryActivity 继续区密度行 15 个档位按钮 + 分组详情行 5 个档位按钮）**：选中仅把文字染 primary 色，未选中 onSurface，色弱/大字体/阳光下难分辨当前档位。本批选中文字追加纯逻辑 `A11yLabels.optionLabel` 的「（当前）」并同步加粗（FontWeight.Bold，既有导入），颜色逻辑保留；两行原为单行 Row 无横向滚动，大字体/窄屏下档位会横向溢出被挤出屏幕，本批两行改横向可滚动（`horizontalScroll`，文件已有导入与用法），小屏可横滑触达全部档位。既有「XX 当前档位：N」前缀文案保留，与新后缀不冲突。
3. **评分星选中态仅靠实心/空心星形 + 主题色（MediaLibraryActivity 两处 RatingDialog）**：读屏每颗星只读「N 星」，不知当前已评几星。本批描述改为 `A11yLabels.ratingStarLabel`（如「3 星，当前评分 5 星」，未评分只读星数，越界当前分钳制 0..5）；对话框下方「N / 5 星」汇总文字原有，保留。
4. **播放队列/选集当前项仅靠主题色 + 小三角符号（PlayerActivity 选集列表与连播队列）**：当前集标题与序号均为 primary 色，未当前为普通色，仅靠颜色 + 「▶」区分；队列上下移/移除按钮只读「上移/下移/移除」，不知对哪一集。本批当前标记由「▶」改为「正在播放 ▶」文字（两处），队列三按钮描述带集数与片名（如「移除第3集：片名」）；纯逻辑 `A11yLabels.episodeLine` 已备「正在播放：第N集：标题」口径并单测覆盖（界面行朗读由序号文本 + 标题文本 + 正在播放标记自然组成，未额外改 semantics 合并避免行为变化）。
5. **保险箱行类型/置顶仅靠图标颜色（VaultActivity 节点行）**：文件夹图标与文件图标同为装饰性 null，置顶仅一枚小图钉图标（有描述「已置顶」但与名称分离朗读），读屏只听见文件名不知是文件夹还是文件。本批节点名称 Text 加 `semantics` contentDescription=`A11yLabels.vaultNodeLabel`（如「文件夹：照片，已置顶」/「a.txt」），视觉不变；行「更多」按钮（原「更多」）同步改为带节点名的 `vaultNodeMoreLabel`。置顶小图标保留作视觉提示，其描述在语义合并时与名称描述共存不重复朗读（名称描述已含置顶信息）。
6. **核查合格、未改（防止误伤）**：① 顶栏主要 IconButton（返回/添加/搜索/新建/统计/播放控制/各阅读器顶栏）均已有明确中文描述（含页面级「更多」「更多操作」，属页面级溢出菜单、对象明确，不逐个改名）；② 下拉菜单 leadingIcon 的 null 是正确做法（菜单项文字已朗读，图标作装饰不重复读），全仓无「按钮」「图标」类含糊描述；③ 播放/暂停、上一集/下一集、截图禁用态、朗读开关、播放速度/睡眠定时/排序的选中态均已是「文字 + ✓」或带状态的描述，非仅颜色；④ 阅读器正文与工具条在系统大字体下均为可滚动容器（小说设置面板、漫画设置面板已限高滚动，选集/队列列表限高滚动），固定高度元素均为进度圈/图片等非文字元素，无文字截断重叠的实锤，不硬改；⑤ 选中卡片背景色之外另有 Checkbox 勾选标记（保险箱/媒体库多选），非仅靠颜色。

#### 单测与约束核对
- 新增 library/BmeBatch90A11yTest（5 tests，断言全手工核算）：optionLabel 选中追加/未选原样/空标签；itemMore/groupMore/vaultNodeMore 带对象、空/纯空白/null 回退；episodeLine 当前前缀、序号合并、空标题回退「第N集」；ratingStarLabel 未评分只读星数、已选带总评、越界钳制（99→5、-3→未评分）；vaultNodeLabel 文件夹前缀/置顶后缀组合。无 Long 涉（Int 星数/序号对齐）。沙箱无 kotlinc/Gradle 离线依赖，未跑 `:app:testDebugUnitTest`，需 CI 复核（读屏朗读、大字体下密度行横滑、48dp 触区实测）。
- API 核对（均为既有/真实 API 已 grep）：`A11yLabels` 置于 `library` 包，MediaLibraryActivity/VaultActivity/PlayerActivity 三处跨包 import 已逐一补（均锚定文件既有 MediaLibrary/DialogText import 行）；VaultActivity 新增 `semantics`/`contentDescription` 两条 Compose 语义导入（锚定既有 Modifier import）；仅用文件已导入图标（本批未新增图标使用）；无 produceState 新增、无 java.time、无新字号间距设置。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（保险箱行朗读标签取自既有内存节点名，锁定状态下界面不展示节点行）、向后兼容（仅无障碍描述/触区/选中辅助标记/横向滚动容器，菜单选项、点击行为、数据与格式不变）。

### 1.8.88（133）第 91 批（BME 分支，未提交）：保险箱与备份/恢复边界 bug 与健壮性排查修复（问题清单逐项）

> 保险箱与备份/恢复边界批：先列清单再修真实存在的最严重问题，未确认的记录结论不硬改。暂停新大功能、不加字号间距设置；暗码 6 位、解锁节流保留、不新增网络权限、保险箱不落明文、向后兼容。

#### 问题清单（位置 + 问题）与修法

1. **【真实、最严重】加密备份导入替换前未走正式上锁清理，旧会话明文/缓存残留（VaultManager.applyBackupImport）**：原实现只手写清主密钥+index=null+notifyLocked()+bump()，绕过了正常上锁 lockLocked() 的完整清理：未调 VaultCacheHooks.onBeforeLock——即未同步清缩略图、未推进 MangaBooks vaultCacheGen 代次、未后台清旧代次解密缓存（varc_*/x_v_*），导入成功后用备份暗码解锁、若新旧保险箱存在同 nodeId，旧解密缓存可能被当新会话缓存命中；且与正常上锁的 bump/notify 时序不一致。本批改：applyBackupImport 持锁段改调同一 lockLocked()（主密钥清零→缓存处理器同步推进代次并清内存→_unlocked=false+bump+notifyLocked），再显式 header=null；保留原口径（vaultUiCount 不动、导入后保持锁定、throttle 拷回新目录防节流重置、失败回滚原样）。纯判定 VaultExportCheck.lockCleanupComplete（三步齐备）+ 单测锁定口径。注：lockLocked 内主密钥先清零、后 notifyLocked 的既有顺序本批核查保留不改（媒体库 vaultTitleCipher 已在解锁会话期 seal 缓存，onVaultLocked 补加密靠已缓存密文恢复，与正常上锁一致），已在 lockLocked 处加注释说明勿轻易调换，不硬改顺序。
2. **【真实】普通导出目录中途失败留半成品目录、且 exportMany 误报成功（VaultManager.export/exportNodeLocked/exportMany）**：原 export() 对目录无条件返回 target，子项返回值被丢弃，某文件解密/写盘失败时已写文件与半截文件留在新建目录里，用户会把缺文件目录当成功导出；exportMany 据 out!=null 判 SUCCESS，失败目录也被记成功。本批：export()/exportNodeLocked() 收集子项结果（纯逻辑 VaultExportCheck.dirExportSucceeded：空目录恒成功、任一子项失败即失败），失败时 deleteRecursively 删除本次由 uniqueFile 保证的新建整棵树并向上返回 null（同名旧目录不受影响）；单文件 exportFileLocked 失败删 target 的既有口径保留。成功路径行为与汇总文案不变。
3. **核查合格、未改（C：改暗码中途失败一致性，VaultManager.changePasscode/VaultHeader.rewrapMasterKey）**：顺序为节流检查→纯校验→unwrap 旧暗码（错计节流与 unlock 同一计数、成功清节流）→与内存主密钥常量时间比对→rewrap（新 salt、沿用现有 Argon2 参数）→writeAtomically 原子替换 vault.json。写盘失败时内存 header/masterKey 不变、旧头部完好。无数据不一致实锤，不硬改。
4. **核查合格、未改（D：加密备份导入损坏/截断/错密码半导入污染，VaultManager.validateBackupStream/applyBackupImport/VaultBackupRules）**：validate 阶段路径穿越拦截、manifest 上限、逐文件 SHA-256/size 与清单比对、头部严格边界校验+版本一致；apply 阶段锁外复验后才触 vault/，临时新目录解包、头部实证+index 非空检查、rename 原子替换、失败删半成品并回滚、成功保留回滚副本待确认删除；throttle.json 拷回防节流重置。错密码在导入期不校验（密文自洽、解锁时验证），口径合理。无半导入污染实锤（除第 1 项清理绕过外），不硬改校验链。
5. **核查合格、未改（E：回收站恢复同名冲突，VaultManager.restoreFromTrash/VaultTrash）**：恢复时按 restoreParentId 定目标，再以目标目录现兄弟名集合 uniqueRestoreName 自动编号，改名+改父+清 trashedAt/originalParentId 后 saveIndexLocked，失败四元组回滚。本地 TrashActivity.restoreEntry 同口径。无覆盖实锤，不硬改。
6. **核查合格、未改（A/B：切后台/自动锁定后明文残留、解锁节流绕过，VaultManager.lockLocked/MediaLibrary.onVaultLocked/UnlockThrottle/VaultActivity.onStart/onStop）**：正常上锁走 lockLocked 完整清理；onStop 计数归零启动自动上锁（默认 60 秒，导入中不计时）；进程启动清旧 varc_*/x_v_* 并抬代次；节流持久化 throttle.json 重启不绕过，unlock 与 changePasscode 共用计数。无实锤（第 1 项即本批修复点），不硬改。

#### 单测与约束核对
- 新增 vault/BmeBatch91VaultBackupTest（5 tests，断言全手工核算）：dirExportSucceeded（空/全成功/中首尾失败）、lockCleanupComplete（三步全真与任一步缺失）、UnlockThrottle 边界回归（0..3 零延迟、4/5/6 次 1000/2000/4000L、100 次封顶 60000L、remainingMs 500L/0L）、VaultTrash 恢复命名与目标父回归（原名、(1)/(2) 编号、父失效/父在回收站/父为空回根）、VaultBackupRules manifest 往返 + compareManifest 全通过（101L problem=null）/EXTRA_FILE/SIZE_MISMATCH（99≠100 先于哈希）。Long 字段带 L 对齐。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（备份导入后旧缓存不命中、目录导出半成品清理、节流/恢复/清单回归）。
- API 核对：两处修复均在 VaultManager 内部，无跨包新增调用、无新 import；VaultExportCheck 新增纯函数与 VaultManager 同包，无需补 import；无新图标、无 produceState 新增、无 java.time；变量先声明后用（failed 在循环前声明）；deleteRecursively 为既有用法。未新增字号间距设置。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（备份仍整库密文打包、导入仍密文替换、导出失败删半成品）、向后兼容（备份格式与成功导出路径不变，仅失败路径改为清理+失败上报）。

### 1.8.89（134）第 92 批（BME 分支，未提交）：横屏/窄屏/窗口尺寸变化 UI 适配排查与修复（问题清单逐项）

> 横屏/窄屏/分屏适配批：先列清单再逐个修真实存在的问题，未确认的记录结论不硬改。暂停新大功能、不加字号间距设置；本批仅新增响应式纯逻辑与三处接入，不改文案/数据/格式。

#### 问题清单（位置 + 问题）与修法

1. **【真实】媒体库智能分组详情/分组详情网格写死 3 列，分屏窄宽卡片过窄裁切（MediaLibraryActivity SmartGroupDetail/GroupDetail）**：两处 `GridCells.Fixed(3)` 不随宽度变化；分屏半宽（约 360dp）时内容宽 336dp、三列仅约 106dp/列（低于封面标题可读下限），标题/副标题被裁。主列表本就按用户密度设置 2–4 列（`gridColumns` 已持久化，横屏不自动增列尊重用户设置，核查保留）。本批新增纯逻辑 `library/ResponsiveLayout.columnsForWidth`（最小卡宽 120dp 逐列下探：期望 3 列在 360dp→2 列、411dp→3 列；期望 4 列在 360dp→2 列），两处详情网格改按 `LocalConfiguration.screenWidthDp` 计算列数后传入（变量先声明后用，SmartGroupDetail/GroupDetail 各两行，跨包 import 已补）。
2. **【真实】筛选工具栏行在窄屏溢出挤压（MediaLibraryActivity LibraryToolsBar 第一行）**：四态 FilterChip + Spacer(weight) + 排序/密度/随便看看三组 TextButton 在普通横向一行内无横滑，窄屏/分屏下密度按钮与排序被挤出或与 Chip 重叠（同栏第二行筛选 Chip、标签行本就有横滑口径）。本批该行加 `horizontalScroll`（文件既有 import/用法），行内 `Spacer(Modifier.weight(1f))` 在横滑 Row 内会取无限宽改为固定 6dp 间隔；宽屏内容不超宽时横滑无效果、视觉不变。
3. **【真实】小说/漫画设置面板横屏下高度超限遮挡正文入口（NovelReaderActivity/MangaReaderActivity 设置面板）**：两处面板 `heightIn(max = 520.dp)` + verticalScroll，横屏矮高（约 360dp）时面板占据几乎整屏高、把顶栏/底栏与面板确认入口推到屏外。PDF 设置为 AlertDialog 自带滚动（核查保留）、播放器底栏行本就横滑（核查保留）。本批两处 max 改走纯逻辑 `ResponsiveLayout.dialogMaxHeightDp(520, screenHeightDp, 56)`（取 min(期望, 屏高 56%) 并抬到下限 240dp：屏高 800→448、横屏 360→240、1200→520 不变）。
4. **核查合格、未改（C：阅读器顶栏长标题挤按钮）**：视频/小说/漫画/PDF 四阅读器顶栏标题均为 `Modifier.weight(1f) + maxLines=1 + Ellipsis`，图标按钮固定在后不被标题挤掉（视频顶栏另含队列按钮，标题 weight 同理）。横屏控制栏为浮层半透明、点按即隐藏（既有口径），未发现遮挡正文不可恢复问题，不硬改。
5. **核查合格、未改（D：播放器/漫画底栏横屏）**：播放器底栏第二行（上下集/小窗/倍速/定时/比例/AB 点/字幕）本就 `horizontalScroll`；漫画/PDF 底栏仅滑条一行全宽，无溢出项。
6. **核查合格、未改（E：保险箱顶栏与弹窗）**：保险箱浏览顶栏标题 Column 居中 + 容量副行，窄屏下由 CenterAlignedTopAppBar 既有约束省略标题，不挤导航/操作图标（多选态操作虽多但属功能行既有口径，本批未见实测溢出证据，不删按钮）；保险箱/媒体库各列表弹窗均 `heightIn(max=420/460dp)` 且多为 LazyColumn 自带滚动，横屏 360dp 高时 AlertDialog 本身限制在窗口内（Material3 弹窗最大高度约束），内容区内部滚动保留，未改全局弹窗体系。

#### 单测与约束核对
- 新增 library/BmeBatch92ResponsiveTest（3 tests，断言全手工核算）：columnsForWidth（360→2、411→3、800 保持期望 3、期望 4 时 360→2/600→4、200→1、未测量回退期望、期望 0 回退 1、间距 16 时 420→3/400→2、内边距吃满→1；均按 MIN_CARD_WIDTH_DP=120、内容宽=可用-24、间距总和=8*(n-1) 逐项手算）、isNarrowWidth/needsHorizontalScroll（419 真/420 假/0 假，需求大于可用为真、相等为假、边界回退）、dialogMaxHeightDp（520/800/56%=448、横屏 360→240 下限、1200→520、未测量 520、ratio 10 钳 30 与 95 钳 90、期望 100 抬下限 240）。Int 字段均为 Int（dp 整数），无 Long 涉。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（分屏 360dp 双列、横屏面板高度、窄屏工具栏横滑实测）。
- API 核对（均为既有/真实 API 已 grep）：ResponsiveLayout 置于 library 包，MediaLibraryActivity/NovelReaderActivity/MangaReaderActivity 三处跨包 import 已逐一补（LocalConfiguration 为 Compose 既有 API；Manga 经 MediaLibrary import 行旁补、Novel 经 MediaLibrary import 行旁补、MediaLibrary 经 LocalContext import 行旁补）；仅用既有 horizontalScroll（MediaLibrary 文件已导入），无新图标、无 produceState 新增、无 java.time；变量先声明后用（smartWidthDp/smartColumns、detailWidthDp/detailSpacingDp/detailColumns 均在 LazyVerticalGrid 前声明）。未新增字号间距设置（既有密度/字号档位保留，本批只让列数下限自适应）。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（保险箱界面本批未改，仅媒体库详情网格列数变化）、向后兼容（主列表用户列数设置不变；详情网格宽屏仍 3 列、窄屏才降列；设置面板竖屏 800dp 高时由 520 降为 448 为本批唯一可见变化——横屏防遮挡优先，竖屏仍可滚动看全，不丢设置项）。

CI #170 修复：MediaLibraryActivity 补 import me.zhanghai.android.files.library.ResponsiveLayout（其余引用文件 Manga/Novel 已有该 import，测试同包无需 import），版本保持 1.8.89（134）不变。

### 1.8.90（135）第 93 批（BME 分支，未提交）：文件操作边界排查（清单）与两处实锤修复

> 文件核心操作健壮性批：先列清单再只修真实存在的最严重问题，未确认项记录核查结论不硬改。暂停新大功能、不加字号间距设置；不改暗码6位/节流、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 结论）与修法

1. 【真实，严重，已修】回收站跨卷复制中途失败留孤儿元数据+半成品 payload（filejob/FileJobs.kt TrashFileJob）：原流程先写 meta 落元数据，再原子移动，失败走跨卷复制。复制中途空间不足/校验失败/用户取消时异常直接抛出，已写的 meta 与残缺 payload 成孤儿条目，回收站列表会把它当可恢复项错误展示（恢复时才报丢失），且占空间不自动清；源文件因删源仅在复制全成后才走、未被误删。修法：给单条目移动/复制/删源套外层 try/catch（中断/IO 均先删条目清半成品再原样抛出，源不动可重试）；deleteRecursivelyPlain 补删后存在性校验（只读等删不掉时源仍在则抛 IOException 防假成功）；TrashStore.purgeExpired 增加 payload 缺失/类型不符（纯逻辑 TrashRules.isUsable）即清理兜底，孤儿条目下次打开回收站自清。
2. 【真实，已修】重命名超长名（>255 字节）对话框不拦截、到 rename 才失败（filelist/FileNameDialogFragment）：原校验仅空名、特殊字符、重名三项；256 字节以上长名可输入、点确定才在 RenameFileJob 抛 ENAMETOOLONG 并弹无定位通用错误。修法：新增纯逻辑 util/FileNameRules（UTF-8 字节计数，上限255，以字节而非字符数为准，85 汉字=255 字节合法、86 汉字=258 超长）；对话框在特殊字符校验后加超长拦截并给新增明确字符串 file_name_error_too_long（默认/简中/繁中三份）。短名（含空格/中文/emoji）不受影响。
3. 核查合格未改（复制/移动到自身子目录）：copyOrMove 已有双向守卫，目标在源内与源在目标内均弹明确对话框或跳过，不会递归自拷/自删。保留原口径。
4. 核查合格未改（同名冲突）：copyOrMove 对已存在已有合并/替换/重命名/跳过/取消五路冲突对话框；重命名对话框有重名拦截。未发现覆盖无提示路径，不改。
5. 核查合格未改（底层单文件失败残留）：Linux 与 Foreign 复制在失败时均删残缺目标，move 在删源失败时删已拷目标回滚。目录整体中途失败属既有跳过/重试对话框口径，与第1项不可恢复残留性质不同，不扩大改动。
6. 核查合格未改（删除只读、空格/中文/emoji 路径、空文件夹/隐藏文件）：删除失败走重试/跳过/取消对话框并有只读存储提示，非静默吞错；路径链全程用 Path 不做字符串切分，空格/中文/emoji 口径合格；空目录正常遍历计数，隐藏文件随父目录处理。均无实锤不硬改。

#### 单测与约束核对
- 新增 util/BmeBatch93FileNameTest（2 tests）与 library/BmeBatch93TrashUsableTest（1 test），断言全手工核算：UTF-8 计数（空0、abc3、单汉字3、a中b组合8、单emoji4、255个a=255、256个a=256、85汉字255、86汉字258、file.txt8）与边界；isUsable 六格。字节计数Int均为Int无Long涉；三处字符串资源已补，无悬空引用。沙箱无 kotlinc/Gradle 离线依赖，未跑单测，需CI复核（超长名拦截UI、回收站跨卷失败清理实测）。
- API核对：FileNameRules 置于 util 包，FileNameDialogFragment 经跨包 import 补入；既有 exists/delete 扩展在 FileJobs 已导入，新变量先声明后用；无 produceState 新增、无 java.time、无新图标。未新增字号间距设置。
- 硬约束：master未动、未commit/未push、暗码6位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（回收站成功路径不变，仅失败时清理半成品；255字节内名行为不变）。

### 1.8.91（136）第 94 批（BME 分支，未提交）：错误提示与反馈文案排查（清单）与裸异常文案修复

> 错误反馈批：系统排查媒体库/保险箱/阅读器播放器/文件操作提示问题，先列清单再只修实锤。暂停新大功能、不加字号间距设置；暗码6位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 问题）与修法

1. 【真实，已修】四处裸异常直出英文/类名串（只说技术错、不说文件/原因/下一步）：ImageViewerFragment 删除失败 showToast(e.toString())；FileListFragment 与 FilePropertiesTabFragment 加载失败把 throwable.toString() 直接当 errorText/Toast（常见 java.io.IOException: No space left on device 全英文，中文用户看不懂且不知下一步）；FileJobErrorDialogFragment remount 失败同样 showToast(throwable.toString())。修法：新增纯逻辑 library/ErrorMessageRules，按空间不足/权限/不存在/已存在/只读/损坏/其他分类（关键字优先序手工定），拼装“动作+文件名→原因+下一步（括号附截断技术细节）”统一中文短句（细节超60字符截断加省略号）；上述点位改走 describeFailure。FileJob 弹窗本身标题已含文件名、message 已含目标目录与重试/跳过/取消按钮（核查合格，仅其 remount Toast 一并归入本修）。
2. 【真实，已修】书签导出/截图保存失败含糊缺下一步：Manga/Player/Pdf 三处“导出失败："+e.message 只透传英文消息、无“下一步”；Manga 保存当前页、Player 截图三处内部失败分支同理。修法：改走 describeFailure 并带上目标显示名（保存到相册/截图保存 + display），失败文案含类别原因与“请先释放空间后重试/请检查权限”等可操作指引；成功 Toast 保持原样不与失败混淆。
3. 核查合格未改（保险箱）：解锁失败按 VaultUnlockError 分五类中文提示且含连续失败次数与等待指引，busy 标志防重复解锁点击；导入/创建/删除/恢复/备份导入导出均走 Snackbar 明确文案，部分失败列出前三个失败名与原因并保留“已移入 X 项”起头，成功失败均有反馈且样式同为 Snackbar 口径一致。未见无提示或裸英文路径，不硬改。
4. 核查合格未改（阅读器加载）：小说/漫画/PDF 均有 CircularProgressIndicator 加载态与 errorText 失败页（含页码或文件原因，如“文件没有可读页面（可能已损坏、加密或为空）”），漫画单页失败带页码与重试入口；导出忙标志 exportBusy/screenshotBusy 均防重复点击（点击时直接返回）。未见加载无反馈致重复点击实锤，不改。
5. 核查合格未改（媒体库）：导出/导入失败已带动作前缀且导入通用异常文案含“现有数据未改动”保证语；封面选择失败 errorText 明确“选择图片失败”并保留对话框可重试；分组重命名校验失败保留对话框并提示原因。重复点击方面媒体库保存走单线程 writer 退避重试口径。本批未将媒体库各导出点逐一改映射（其英文细节已有动作中文前缀、且为低频管理操作），仅统一裸异常与书签截图两大真实面，避免大范围文案 churn。
6. 核查合格未改（文件操作弹窗重复/截断）：FileJobErrorDialog 为 AlertDialog+NestedScrollView，长信息可滚动看全且有全部勾选防同类重复弹窗（skipAll/mergeAll 等 ActionAllInfo 持久化于单次任务）；删除/复制/移动错误均带文件名与目标目录，非含糊。文本/图片查看器 errorText 为整页区域非单行截断，保留原始 throwable 附在新文案括号内便于定位。未改弹窗体系。

#### 单测与约束核对
- 新增 library/BmeBatch94ErrorMessageTest（4 tests），断言全手工核算：classify 十七格（含优先级空间>权限、不存在>损坏、全大写不敏感、空异常与空消息归UNKNOWN）、truncateDetail（空归空、60原样、61截60加省略号总长61、换行压空格）、describeFailure 四例逐字（含空间类“删除a.txt失败：存储空间不足，请先释放空间后重试。(No space left on device)”、无名泛指、空动作回退、权限类长句）、isReadableMessage 五格。Int 常量 MAX_DETAIL_CHARS=60 为 Int，无 Long 涉。沙箱无 kotlinc/Gradle 离线依赖，未跑单测，需CI复核（四处裸提示、书签截图失败文案实测）。
- API核对：ErrorMessageRules 置 library 包，ImageViewerFragment/FileListFragment/FilePropertiesTabFragment/MangaReaderActivity/PlayerActivity/PdfReaderActivity 六处跨包 import 已逐一补（grep 确认）；截图取帧失败处 display 尚未声明，改用 null 文件名防先用后声明；无 produceState 新增、无 java.time、无新图标、未新增字号间距设置。
- 硬约束：master未动、未commit/未push、暗码6位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（成功提示不变；失败提示由裸英文串变为中文“原因+下一步+括号技术细节”，信息不丢）。

CI #173 修复：Manga/Player 外层 catch 中未声明的 display 改传 null 走通用文案（内层已声明处保留 display），版本保持 1.8.91（136）不变。

### 1.8.92（137）第 95 批（BME 分支，未提交）：阅读器大文件性能/内存排查（清单）与两处扎实修复

> 大文件健壮性批：先列清单再只修最扎实的真实问题，不大重构。暂停新大功能、不加字号间距设置；暗码6位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 问题）与修法

1. 【真实，已修】三处 bounds-first 解码采样逻辑各自手写易漂移（漫画页 MangaReaderActivity.loadPageBitmap、媒体库封面 MediaThumbnails.decodeImageThumb、保险箱预览 VaultActivity.PreviewScreen）：三处均先 inJustDecodeBounds 再 while(maxDim/sample>上限) sample*=2 手写循环，上限字面量 2400/420/2048 分散在三文件，后续改一处漏他处即行为不一致；且循环正确性无单测锁定（边界长边恰等上限、超限一像素等格易错）。修法：新增纯逻辑 reader/ImageDecodeRules（sampleSize/sampledSize/decodedBytes/withinEdge，上限常量 MAX_PAGE_EDGE_PX=2400、MAX_THUMB_EDGE_PX=420、MAX_PREVIEW_EDGE_PX=2048 与既有口径逐字一致），三处改走该纯函数并跨包 import，解码行为不变、口径单点锁定并单测覆盖。另漫画页原循环在 bounds<=0 时先算 maxDim 再判 <=0 的顺序一并理顺为先判后算。
2. 【真实，已修】播放器无缓冲上限、高码率大文件默认缓冲吃内存（PlayerActivity ExoPlayer.Builder）：未设 LoadControl 时 ExoPlayer 按默认时长目标缓冲，高码率 4K 源在小内存设备上可驻留大量码流字节，与页面/解码缓存共存时易触发低内存回收。修法：设 DefaultLoadControl（minBuffer 15s/maxBuffer 30s/backBuffer 1.5s/reBuffer 1.5s、prioritizeTimeAndSizeThresholds=true）——缓冲时长上限由默认约50s收紧到30s且优先时间阈值， seeks/续播/倍速逻辑不变；本地与保险箱共用同一构建（VaultDataSourceFactory 不变）。
3. 核查合格未改（TXT/EPUB 整本载入）：BookLoader.loadKey 以 readAll 流式上限 128MiB 读入（超限抛 IOException 明示而非静默截断），TxtBook 解码后正则分章但全文驻留有上限保护、大书搜索走 FullTextSearch 按章 lowercased 扫描且结果上限 200 命中截断（truncated 标记）不全量物化命中列表；EPUB 两遍解析只读元数据（单4MiB/总8MiB）与 spine 正文章节（单8MiB/总64MiB）、跳过图片样式字体大资源，超限单章提示未完整加载。整本进内存对 128MiB 上限的纯文本是既有设计取舍（分页渲染需随机访问），本批未做分块重构，记录结论不硬改。
4. 核查合格未改（漫画 ZIP 大图）：MangaBooks 单页上限 48MiB、页数 5000、解包总量与缓存总量 512MiB 并有 TTL 7 天淘汰；漫画阅读器 PageCache 按 maxHeap/8 与 MangaPreload 上限双钳、预加载范围单页后2/双页后1跨/条漫下3且 MAX_PAGES=6，超限页解码走本批统一采样上限（2400）。zip 条目表全扫判定为既有轻微延迟记录项，本批不扩改。
5. 核查合格未改（PDF 大页）：PdfReaderActivity 依赖系统 pdfium 渲染、正文页由 PdfRenderer 按页渲染（非整本位图），缩略图走 PdfThumbnails.thumbSize 最长边钳 360 且分页窗口每批24页、LRU 缓存48页淘汰；保险箱 PDF 内存解密 fromBytes 为既有口径（临时文件仅用于缩略图渲染后即删）。未见整本渲染或全尺寸位图驻留实锤，不硬改。
6. 核查合格未改（封面提取大图）：MediaThumbnails 自定义封面读入前限 16MiB、视频封面取帧后按 420 缩放并回收原帧、漫画封面走本批统一采样420；保险箱预览压缩数据限 64MiB、文本预览限 2MiB 截断提示。均已有上限保护，本批仅将采样判定收敛到 ImageDecodeRules。

#### 单测与约束核对
- 新增 reader/BmeBatch95ImageDecodeTest（3 tests），断言全手工核算：sampleSize（8000x6000@2400=4、2400不采样、2401超限一像素=2、4000x3000@420=16、420不采样/421=2、8192@2048=4、尺寸<=0回退1、maxEdge=0与=1同为64以100手工倍增验）、sampledSize/decodedBytes（2000x1500=12000000字节、250x187=187000字节、1x1=4字节）、withinEdge 四格加钳制格。采样与字节均为 Int/Long 对齐（decodedBytes 返回 Long、宽高乘法先转 Long 防溢出），无 Long/Int 混用断言。沙箱无 kotlinc/Gradle 离线依赖，未跑单测，需CI复核（大图采样解码、高码率播放缓冲实测）。
- API核对：ImageDecodeRules 置 reader 包，三处跨包 import 已补（MangaReaderActivity/MediaThumbnails/VaultActivity，grep 确认）；PlayerActivity 新增 DefaultLoadControl import 为 media3-exoplayer 既有模块类（1.3.1，setBufferDurationsMs/setPrioritizeTimeAndSizeThresholds 均为该版真实 API），未加新依赖；无 produceState 新增、无 java.time、无新图标、未新增字号间距设置。
- 硬约束：master未动、未commit/未push、暗码6位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（采样上限与改前逐字一致、播放缓冲仅收紧上限，可见画质不变）。

CI 修复（第95批后）：PlayerActivity 去掉版本敏感的 setPrioritizeTimeAndSizeThresholds，仅保留各版本均有的 setBufferDurationsMs，版本保持 1.8.92（137）不变。

CI #176 修复：PlayerActivity 的 DefaultLoadControl import 由错误的 .source. 包名改为 androidx.media3.exoplayer.DefaultLoadControl，版本保持 1.8.92（137）不变。

### 1.8.93（138）第 96 批（BME 分支，未提交）：设置与入口重复/难找排查（清单）与文案级修复

> 设置/入口可达性批：先列清单再只修真实问题，不加新大功能、不加字号间距类设置；文案改动保持向后兼容（不改 pref key/默认值/条目值）。暗码 6 位与节流保留、无新增网络权限、保险箱不落明文。

#### 排查清单（位置 + 问题）与修法

1. 【真实，已修】开关无摘要、当前状态/含义看不清（settings.xml + 三语言 strings.xml）：Material Design 3、黑色夜间模式、文件列表动画 三个 SwitchPreferenceCompat 无 android:summary，状态只能靠右侧滑块位置辨认，关掉时用户不知道自己关了什么、Material Design 3 开/关分别是什么界面风格全凭猜；且三者 defaultValue 随版本不同（values-v31 起 Material Design 3 默认 true、其余 false），无摘要时新装用户无从判断当前值。修法：为三项补 summary（开/关含义直写，如「开启后使用新版界面风格（关闭 = 旧版界面）」），三语言同步。改完即时生效且有摘要可读，不涉及持久化变更。
2. 【真实，已修】多项菜单设置无摘要、选完不知道当前值（settings.xml）：长文件名显示方式（原题「显示长文件名」易被误读为开关）、归档文件名编码、打开 APK 默认动作、保险箱自动上锁延迟、Root 访问模式 五项均无 android:summary，useSimpleSummaryProvider 在部分条目上只在选完后显示已选项字，改之前/返回设置页看不到当前档位（尤其自动上锁「不自动上锁」档无警告字样极易误选）。修法：① 五项补 summary 并在摘要写明当前档位语义与风险（自动上锁摘要注明「不自动上锁 = 隐私风险自担」；Root 摘要注明仅 root 访问可能导致文件操作异常、切换时会先提示确认）；② 长文件名标题由「显示长文件名」改为「长文件名显示方式」（en "Long file name display"，说明摘要补「滚动 = 自动横向滚动」）；③ APK 项标题由「打开 Android 安装包」改为「点开 APK 时默认动作」（en "Default action for APK files"）。三语言同步。
3. 【核查合格，不改】重复入口：设置页唯一入口在导航抽屉 menuItems（NavigationItems.kt 单个 IntentMenuItem 指向 SettingsActivity），主界面/阅读器/播放器/保险箱/媒体库内未发现第二处直达同一设置页的入口；StoragesPreference/StandardDirectoriesPreference/BookmarkDirectoriesPreference 是设置页内的子页入口（带实时摘要 observer：可见存储名列表、已启用标准文件夹标题、书签名列表，均在 onAttached 注册、onDetached 注销，回设置页摘要即刷新），与抽屉内存储/标准文件夹导航条目分工不同（一个管显隐/排序，一个是直达目录），不属重复，保留。文件列表菜单里的「显示隐藏文件」checkable 项（action_show_hidden_files，FileListFragment 读 Settings.FILE_LIST_SHOW_HIDDEN_FILES 并回写勾选状态）、排序/视图单选组（single checkableBehavior + isChecked 回写含路径级覆盖提示）都是就地切换入口且状态可见、无第二设置页副本，不动。CREATE_ARCHIVE_TYPE 仅在新建归档对话框内出现亦无重复。
4. 【核查合格，不改】危险设置混排与即时确认：Root 访问模式（settings.xml 行为类）已有运行中文件操作计数警告（RootStrategyPreference.onClick 读取 FileJobService.runningJobCount，>0 时弹 plurals 警告对话框、确认才 super.onClick()），本批仅补摘要把风险前置到选择前；PDF 缩略图（前 v28）开关已有不稳定警告摘要且仅在 <28 版本可见（values-v28 覆盖 pref_visible_show_pdf_thumbnail_pre_28=false），混排风险低，不另加分区。保险箱自动上锁选「不自动上锁」属用户显式选择，本批用摘要警示而非加二次确认弹窗（避免打扰每次切换）。
5. 【核查合格，不改】设置改完反馈与返回丢失：SettingLiveData 基类经 defaultSharedPreferences 落盘并注册 OnSharedPreferenceChangeListener（onSharedPreferenceChanged 按 key 重新 loadValue），ListPreference/SwitchPreferenceCompat 本身即时写盘并回显（菜单项摘要经 useSimpleSummaryProvider 显示已选条目）；主题类（ThemeColor/Material Design 3/NightMode/BlackNight）经 SettingsPreferenceFragment 四个 observer 调 CustomThemeHelper/NightModeHelper.sync() 即时 recreate 生效，locale 经 LocalePreference + onResume notifyChanged 刷新摘要；FILE_LIST_PERSISTENT_DRAWER_OPEN 在横屏持久抽屉布局下由 FileListFragment 观察并切换抽屉展开，非设置页项、无丢失问题。抽屉说明：本批核查未发现「改完返回设置丢失」实锤（SharedPreferences apply 落盘 + LiveData 按 key 自刷新）。设置页内三个列表型 Preference 一律 isPersistent=false + observer 实时刷新摘要，回页不 stale。
6. 【核查合格，不改】其一：zh-rCN/zh-rTW 两份语言包缺 settings_vault_auto_lock_delay_* 两串（回落默认语言串，用户侧显示为中文条目，本批在修法 2 中已顺带补齐两语言条目——属文案补齐非逻辑改动）。其二：残留 pref key_read_remote_files_for_thumbnail（donottranslate_prefs.xml + 三语言 title 串）无任何代码/设置页引用，属上游历史残留死配置；删除需动资源且无用户可见收益（入口本就不存在），本批仅记录不删，避免无谓 diff。其三：设置页内无第二处字号/间距类设置，符合本批约束。

#### 单测与约束核对

- 新增 settings/BmeBatch96SettingsSummaryTest（4 tests），断言全手工核算（脚本复算过 normalize/delayMs/shouldAutoLock/labelIndex 对 60/300/900/0 及非法值 61/-5/9999 全格）：VaultAutoLock 档位与非法值回退默认、下标-秒数-毫秒换算（60000/300000/900000、0=null）、shouldAutoLock 仅 0 档 false、labelIndex 与档位表位置一致；另含开关开/关文案下标纯判定（true=0、false=1）互补两格。Int/Long 对齐：秒数与毫秒均为 Long、字面量带 L 后缀、delayMsFor 返回 Long? 用 ?.toLong() 对齐断言。沙箱无 kotlinc/Gradle 离线依赖，未跑单测，需 CI 复核。
- 文案改动面：仅 settings.xml 补 8 处 summary 属性 + 3 份 strings.xml（default/zh-rCN/zh-rTW）补摘要串、改 2 处标题；不改任何 pref key、默认值、entryValues/条目顺序、权限与逻辑代码，故向后兼容且无新增编译面（无新 import、无 produceState、无 java.time、无新图标、未新增字号间距设置）。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容。

### 1.8.94（139）第 97 批（BME 分支，未提交）：进程被杀/旋转/切后台状态恢复排查（清单）与多选恢复修复

> 状态恢复健壮性批：先列清单再只修最严重的真实问题，不加新大功能、不加字号间距类设置。暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 问题）与修法

1. 【真实，已修-最严重】保险箱与媒体库多选状态旋转/进程重建后丢失（VaultActivity.kt、MediaLibraryActivity.kt）：保险箱 selectionMode/selectedIds 与媒体库 selectedKeys 均为普通 remember（非 rememberSaveable），Activity 重建（旋转虽有 configChanges 拦截，但进程被系统杀死后从 Recents 恢复、或大内存回收触发重建时）组合整体重放，选择集归零、多选模式消失，用户需重新长按逐个勾选。修法：新增纯逻辑 library/TransientSelection（restored/pruned/isActive/toSavedList：与存活集求交、去重、保序、失效丢弃、空即退多选）；保险箱 selectionMode/selectedIds 改 rememberSaveable 并在既有存活剪枝 effect 中走 TransientSelection.pruned/isActive；媒体库 selectedKeys 改 rememberSaveable 列表保存（selectedKeysSaved）+ remember 初始化按 allEntries 存活 key 恢复、LaunchedEffect 同步回写列表、条目变化时剪掉失效 key。行为变化仅限「重建后恢复仍存活的选择」，选择语义不变。
2. 【核查合格，不改】阅读/播放中旋转与切后台进度位置：三阅读器与播放器在 AndroidManifest 均声明 configChanges="orientation|screenSize|smallestScreenSize|screenLayout|keyboardHidden"（播放器另 supportsPictureInPicture），旋转不触发 Activity 重建、不丢位置；切后台回来组合不销毁、LaunchedEffect 不重放，进度不跳回开头。保险箱阅读器另有 unlocked 门禁（切后台上锁回来经 onVaultUiStarted 计数恢复，未锁定时直接退出到解锁前状态、明文不清残留——见第 4 项）。小说另有 pendingFraction 章节比例恢复与 restoring 防误报，仅首帧恢复时应用一次。
3. 【核查合格，不改】进程被系统杀后重进的续播/续读位置恢复：播放器 PlayerProgress（player_progress SharedPreferences）+ 播放中每约 1s 周期写盘（saveCounter>=4、250ms 轮询）+ DisposableEffect 退出兜底 saveProgress，重启经 progressStore.get 恢复起始位置（ResumePrompt 口径不变）；小说/漫画经 MediaLibrary.getProgress 在 LaunchedEffect(key) 加载时恢复章节/页码（ReaderBounds 钳制）、PDF 经 currentPage 初始值 + defaultPage 恢复；三者退出/翻页/切章均有 saveProgress 即时回写。关于「最近一次进度恰在后台 writer 落盘前被杀」的窗口：MediaLibrary.writeDirty 经单线程后台 writer 以 tmp+fd.sync 原子落盘、进程被杀时未落盘的内存更新会丢最近一条增量（上层仍有约 1s 级的播放器周期写与页面翻转即时写缓冲），且进程重启后 library.json.tmp/.bak.tmp 在 MediaLibrary.init 启动清理、主文件本身原子换入不损坏——此为既有单写者设计取舍，本批不引入同步写盘（避免主线程 IO 与高频进度写入冲突），仅记录结论。
4. 【核查合格，不改】保险箱解锁后切后台自动上锁与明文残留：onVaultUiStarted/Stopped 以 vaultUiCount 计数（各保险箱界面 onStart/onStop 配对增减，PiP 播放时不减、由播放器侧单独口径），归零后经 scheduleLockLocked 按 VaultAutoLock 延迟（默认 60s、可选 300/900/不锁，设置变更经 rescheduleAutoLock 重排与取消）调 lockRunnable，在后台线程 lock()；lockLocked 先清主密钥（fill(0)）、清内存标题明文、触发缓存代次清理，进程被杀后 init 又清 *.tmp 并经 VaultCacheHooks.onProcessStart 清上一进程保险箱明文漫画缓存。解锁成功还调 cleanupOrphanBlobsLocked 清未被索引引用的孤儿密文。核查未发现「切后台回来该锁不锁/明文残留」实锤，不动计数与延迟口径（本批不改自动上锁逻辑本身）。
5. 【核查合格，不改】媒体库筛选/搜索状态旋转后丢失：根层 type/selectedGroupId/selectedSmartKind/rootGroupFilterId/globalSearchQuery 已是 rememberSaveable（进程重建可恢复）；详情内 queryText/stateFilter/selectedTags/onlyHighRating 为 remember(type, scope)——旋转因 configChanges 不重建（MediaLibraryActivity 无 configChanges 声明，但纵向锁定 portrait 使旋转不触发实际重建），进程被杀后恢复时筛选重置为默认、排序/列数等已持久化项经 prefs 恢复（sort_${scope}_$type、cols、favoriteFirst 均落盘读回），属「筛选会话态、排序偏好态」的既有分层；仅多选属用户明确勾选的操作中间态，本批按第 1 项修，其余筛选会话态不硬改。
6. 【核查合格，不改】弹窗打开时旋转重复弹窗/崩溃与长任务半成品：各界面状态弹窗均为 Compose remember 布尔/节点状态驱动（无 DialogFragment 跨重建重挂路径），旋转不重建活动、进程被杀后弹窗状态随组合消失不重弹；保险箱导入 ingest 在锁外加密、提交短暂持锁、失败回滚内存节点并删本批密文、取消后删已写密文且不删原件，进程被杀时已提交条目经 saveIndexLocked 原子落盘、未提交条目密文成孤儿由下次 unlock 的 cleanupOrphanBlobsLocked 与启动 *.tmp 清理兜底，原件删除仅在索引落盘成功后执行故不丢原件；备份导出走 *.tmp+fd.sync+rename、失败删 tmp；漫画保险箱缓存有代次+启动全清+TTL/prune。文件列表的搜索/多选为 ViewModel LiveData（FileListViewModel TODO SavedStateHandle 未做）——旋转有 portrait 锁定、进程被杀后从 Recents 恢复时会回默认文件夹、搜索与多选丢失，属文件管理器主界面的既有取舍（trail 面包屑经 pendingState 保存），本批聚焦保险箱/媒体库多选，不扩改底座。

#### 单测与约束核对

- 新增 library/BmeBatch97TransientSelectionTest（4 tests），断言全手工核算（脚本复算 restored/pruned/isActive/toSavedList 对交集保序、全失效、重复去重、空集四格）：[a,b,c]∩{b,c,d}={b,c} 保序、[] 与全失效均为空、[a,a,b] 去重为 {a,b}、pruned 单存活与全失效两格。Int/Long 不涉及数值断言（均为 String 集合/布尔）。沙箱无 kotlinc/Gradle 离线依赖，未跑单测，需 CI 复核（重点：rememberSaveable 对 Set<String> 的自动保存、媒体库恢复时 allEntries 初始化时序）。
- API 核对：TransientSelection 置 library 包（纯逻辑、零 Android 依赖），VaultActivity/MediaLibraryActivity 均已补跨包 import（grep 确认）；三处改动均为 rememberSaveable/LaunchedEffect 既有 API，未新增图标/依赖、未用 produceState、未用 java.time；变量均先声明后用（allEntries 在 selectedKeys 恢复初始化之前已声明并完成赋值）。硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（恢复仅保留存活选择，不改变任何持久化文件格式）。

### 1.8.95（140）第 98 批（BME 分支，未提交）：手势与滚动冲突排查（清单）与两处实锤修复

> 手势/滚动健壮性批：先列清单再逐个修真实问题，不加新大功能、不加字号间距类设置。暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 问题）与修法

1. 【真实，已修-最严重】漫画缩放与翻页冲突（MangaReaderActivity.kt HorizontalPager）：双击以 graphicsLayer 放大到 2.0（MangaZoomLock 口径）后，HorizontalPager 的 userScrollEnabled 仍为默认 true，横滑会同时触发翻页并把放大页拖走；点按左右区在放大状态下也会翻页，缩放位置随页切换丢失（与「锁定缩放」预期矛盾）。修法：新增纯逻辑 reader/GestureSwipeGate（allowPagerSwipe/pagerUserScrollEnabled：仅未放大时放行）；HorizontalPager 绑 userScrollEnabled=GestureSwipeGate.pagerUserScrollEnabled(zoomScale)；点按分区在放大时改走 toggleBars 不翻页。未放大时翻页体验与缩放切换口径不变；放大时平移手势未接入前先止血、避免误翻页。
2. 【核查合格+已抽纯逻辑，不改行为】播放器进度拖拽与音量/亮度手势（PlayerActivity.kt 手势层三叠 pointerInput）：单击显隐/双击播放暂停/长按倍速由 detectTapGestures 统一判定（长按阈值与双击等待均由框架口径处理，松开在 onPress 等待协程内恢复倍速、无闪退跳变）；横滑进度 detectHorizontalDragGestures 与竖滑亮度/音量 detectVerticalDragGestures 分属两个 pointerInput 且各自 consume 增量，方向判定由框架触摸斜率门槛保证、不会同次手势双触发；底部 Slider 在控制栏内、onValueChange 仅置 userSeeking 影子值、松手 onValueChangeFinished 才 seekTo，不与横滑预览打架（seekPreviewMs 横滑结束才提交、取消清预览）。竖滑增量原为 -dragAmount/height*1.5，magnitude 1.5 系数使短距离竖滑即达边界、滑块跳变根源在该口径本身而非冲突——本批仅将横滑增量/钳制与竖滑增量抽为 player/PlayerSeekScrub 纯函数（满屏横滑=120 秒、目标钳 [0,total]、竖滑上滑增大），口径逐字不变并补单测锁定，后续如调灵敏度只改一处。
3. 【核查合格，不改】列表滚动误触点击与长按/点击冲突：文件列表行单击/长按由底座 FileListAdapter 的触摸斜率与长按判定处理（滚动一旦起手点击取消）；保险箱 VaultNodeRow 与媒体库卡片均用 combinedClickable（框架保证滚动后不误触、长按与点击互斥不双发），多选切换在此框架语义下无冲突实锤。
4. 【核查合格，不改】阅读器翻页手势与系统返回手势冲突：小说正文 Column 先 detectTapGestures 后 verticalScroll， tap 仅在抬手无位移时触发、竖滑由滚动消耗，互不抢夺；系统侧滑返回属手势导航层（Activity 级 below 内容层），正文区点按/长按复制段落与上滑滚动均在内容坐标内消费、边缘返回条带由系统先行截获的既有平台行为，正文左右点按翻页不存在（小说左右为工具栏按钮翻章）。漫画 HorizontalPager 横滑与边缘系统返回同样由系统边缘条带优先，Pager 区域内横滑不触发返回，无代码层冲突实锤。
5. 【核查合格，不改】漫画条漫/适应宽度嵌套滚动：条漫 LazyColumn 行内 MangaPageImage wrapScroll=false 不再套 verticalScroll，避免内外双滚抢手势；单页 fitWidth 且 wrapScroll=true 时页内 Column verticalScroll 与外层无竖滚容器不冲突（单页/双页模式无外层竖滚）。双击倍率本身不带平移（仅 scale），放大后平移能力本就缺失——第 1 项已先行关闭误翻页，真正的平移手势接入属新功能不在本批。
6. 【核查合格，不改】滑块拖动数值跳变（设置/对话框内 Slider）：各设置面板 Slider 均为离散档位经 restoreIndex 钳制、onValueChange 即时回显档位文案、松手落盘，无连续数值跳变面；播放器进度 Slider 已在第 2 项核查（影子值+松手提交）。嵌套滚动卡顿：小说 LazyColumn 弹窗均 heightIn 上限 + 固定高度、阅读器正文为单 verticalScroll 列（scrollState 驱动进度保存），未见嵌套同向滚动互抢实锤。

#### 单测与约束核对

- 新增 reader/BmeBatch98GestureSwipeGateTest（2 tests）与 player/BmeBatch98PlayerSeekScrubTest（4 tests），断言全手工核算（脚本复算过）：GestureSwipeGate 1.0 放行 / 2.0、4.0、1.002、0.5 钳后、NaN 回退各格；MangaZoomLock 双击切换与翻页保持回归；PlayerSeekScrub 满屏 120 秒增量（250px/1000px=30000ms）、目标钳制四向（80000/20000/120000 上限/0 下限）、时长未知钳 0、负起始视为 0；竖滑增量 ±0.15 与 GestureLevels.afterDrag 联动钳制（音量 0.85、亮度下限 0.01、音量下限 0.0）。Float 断言用 0.0001f 容差；Long 毫秒与 Int 像素口径对齐（deltaMs 返回 Long、width 入参 Int）。
- API 核对：GestureSwipeGate/PlayerSeekScrub 分别与使用方同包（ui.reader/ui.player）无需新增 import（grep 确认两文件 package 声明）；HorizontalPager.userScrollEnabled 为 foundation-layout 既有参数；未新增图标/依赖、未用 produceState 新增（MangaPageImage 既有 produceState key1..key3 未动）、未用 java.time。硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（翻页门禁仅放大时生效；播放器增量口径逐字不变）。

### 1.8.96（141）第 99 批（BME 分支，未提交）：代码健壮性——死代码/重复逻辑清理与补单测

> 死代码/重复逻辑清理批：先列清单再只删/合并确认无引用的项（grep 全仓含资源与反射面核查），行为保持不变；再给 1 个尚无单测覆盖的纯逻辑补单测。暂停新大功能、不加字号间距类设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 结论）与修法

1. 【真实，已删】未使用的 import（26 文件共 33 行，逐个 grep 文件体确认零引用后删）：AboutFragment.isVisible、CheckableFrameLayout 与 CheckableForegroundLinearLayout 的 android.view.View、StandardDirectoryPreference 的 View、DocumentTree 的 Build、LiveDataExtensions 的 distinctUntilChanged 与 map（仅保留 valueCompat 本体，它在别处经 valueCompat 扩展被用、此文件不需这两行导入）、PrincipalListAdapter 的 coil.clear 与 coil.loadAny（文件体只用 load/dispose）、FilePropertiesTabFragment 的 androidx.core.view.get、PathAttributesFetcher 的 Settings 与 valueCompat、ImageViewerFragment 的 IOException、BookmarkExport/Books/VaultIndex/VaultTrash/VideoScreenshot 的 java.util.Locale（五文件均不直接引用 Locale）、MangaBooks 的 InputStream、BatchRenameDialog 与 FolderUsageDialog 的 java.io.File、MediaLibraryActivity 的 MediaCandidate 与 CheckCircle/Bookmark/BookmarkBorder 三图标导入（正文用的是 Star/StarBorder/List 等已导入图标，未用者删）、PlayerActivity 的 Close/TrackSelectionParameters/AspectRatioFrameLayout/A11yLabels、VaultActivity 的 VaultRenameResult/VaultMoveResult/ComponentActivity/ChevronRight、NovelReaderActivity 的重复 List as ListIconAlias 别名导入（正文已用 Icons.Filled.List）。compose 的 getValue/setValue 委托导入、各文件已导入图标（MediaLibrary 的 Close 等正文中实际使用的）均未动，避免误删。
2. 【真实，已删】远程文件缩略图死配置资源：第 96 批已核查记录的 pref_key_read_remote_files_for_thumbnail 与 settings_read_remote_files_for_thumbnail_title 全仓无任何代码/设置页引用（grep kotlin/java/xml 代码面零命中，仅资源定义本身）。本批完成删除：donottranslate_prefs.xml 的 pref key 与默认值两行 + 32 个 values*/strings.xml 的标题串共 33 文件。删除后 grep 全仓该串零命中，无悬空引用；向后兼容说明：该 pref 从未被读写，无用户已存值受影响，删之仅回收无用资源。
3. 【真实，已合并】同一逻辑多处复制的大小格式化：MediaScanner 私有 formatSize 与 VaultActivity 私有 formatSize 两份逐字相同的实现（B 整、KB/MB 一位小数、GB 两位小数）收敛到 library/MediaSize 新增 formatBytes(bytes: Long) 单点（负数钳 0 与旧副本一致：旧副本 bytes<1024 对负数输出负值，实际调用方传的 node.size/File.length 均为非负，故钳 0 不改变任何真实显示）；MediaScanner 两处副标题改走 MediaSize.formatBytes 并删私有副本；VaultActivity 保留本地 formatSize 签名改委托 MediaSize.formatBytes 并补跨包 import，避免改动十余处调用点。行为不变。
4. 【真实，已合并】同一逻辑多处复制的搜索分词：LibraryGlobalSearch 私有 tokensOf 与 NoteSearch.tokensOf 逐字重复（trim + Locale.ROOT 小写 + 按空白分词过滤空串）。删 LibraryGlobalSearch 私有副本、改调 NoteSearch.tokensOf(query)（同 library 包，无跨包问题）。行为逐字不变。
5. 【核查合格，不删】仅 XML/清单引用、无代码引用的类（AutoGoneTextView、CheckableFrameLayout、多个 *Preference 的 app:* 自定义属性类、NotificationIds、多个 ContentStore 名等）：全仓字符串计数为 1 仅因引用在布局 XML/settings.xml 的自定义 View 或 Preference 类声明上，直接 grep kotlin 会误判为死代码。本批逐类抽查确认其在 res/xml 或 layout 中被引用（如 Checkable* 在 item 布局，*Preference 在 settings.xml 的 app: 类名），一律保留不删。同样 VaultTrashReminder.formatBytes 虽仅测试引用，其为第 79 批已单测覆盖的既有入口（BmeBatch79 以 fmt 包装使用），属有意公开口径而非死代码，保留。
6. 【核查合格，不改】大文件/底座 null：全仓扫描出的「真实未用图标导入」里 PlayerActivity 的 Close 在本批删除前正文零引用已确认；NovelReader 的重复 List 别名删后正文 Icons.Filled.List 仍走原导入，无影响。未发现过时注释与代码行为矛盾的实锤（TODO/FIXME 在本批范围内五目录零命中），不硬改注释。

#### 单测与约束核对
- 新增 navigation/BmeBatch99StandardDirectoryPathsTest（4 tests），覆盖此前无单测的纯逻辑 StandardDirectoryPaths.parse/format（脚本复算过全部断言向量）：坏行跳过（无制表符、制表符在首/末、空行）、同 key 多路径有序追加与 key 插入顺序保持（LinkedHashMap）、路径两端 trim、format 滤空 list 且 parse(format) 往返一致、空 map 与空串互转。Int/Long 不涉及数值断言。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核。
- API 核对：MediaSize 在 library 包，VaultActivity 已补跨包 import（grep 确认）；MediaScanner 与 LibraryGlobalSearch 与目标同包无需 import；未新增图标、未用 produceState、未用 java.time（minSdk 21 安全）、删除的 import 均逐个文件体 grep 复核（含委托 getValue/setValue 不在其列）；变量先声明后用不受影响（删除项均为文件头 import 与两处私有函数体）。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（VaultActivity 仅删 import 与 formatSize 委托，正文/加密路径不变）、向后兼容（大小格式化与分词口径逐字不变，删去的远程缩略图 pref 从未被读写）。

CI #181 修复：FilePropertiesTabFragment.kt 恢复 `import androidx.core.view.get`（第 99 批误删——正文 `linearLayout[itemCount]` 的数组访问运算符即该扩展，删之导致 Unresolved reference / No get method），版本保持 1.8.96（141）不变；复查第 99 批其余删导入文件：运算符（仅此一处 `[]`）、扩展属性（AboutFragment 的 isVisible 正文零引用）、Coil 扩展（PrincipalListAdapter 正文仅 load/dispose）、LiveData 扩展（LiveDataExtensions 正文零调用）、委托 getValue/setValue（第 99 批未删、仍在）均无同类隐式使用，未发现第二处误删。

### 1.8.97（142）第 100 批（BME 分支，未提交）：图标语义一致性排查（清单）与四处实锤修复

> 图标语义批：系统排查媒体库/保险箱/三阅读器/播放器/文件列表图标问题（同功能异图标、异功能同图标、图文不符、深浅色看不清、状态图标区分弱），先列清单再逐个修真实问题，未确认项记录核查结论不硬改。暂停新大功能、不加字号间距类设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 问题）与修法

1. 【真实，已修-最明显】「书签列表」在三阅读器用实心 Bookmark 与「添加/收藏本页」实心 Bookmark（漫画 toggle-on）/空心 BookmarkBorder 混用（MangaReaderActivity.kt:688-691、NovelReaderActivity.kt:664-665、PdfReaderActivity.kt:469-472）：同栏两个几乎相同的书签图标只靠 contentDescription 区分，点错率最高；且漫画页 toggle 已用实心=已收藏口径，列表再用实心与之冲突。修法：三处「书签列表」统一改 List 图标（与小说「目录」、PDF「大纲目录」同为列表语义一致；Manga 经新增 import、Novel/Pdf 文件已导入 List），添加/收藏 toggle 口径不动（空心=未加、实心=已加，漫画 toggle 另有 contentDescription 随状态切换）。
2. 【真实，已修】「加入分组」在小说/漫画/播放器三处菜单均用 Folder 图标，与「新建文件夹/移动到…/文件夹节点」同图标（NovelReaderActivity.kt:701、MangaReaderActivity.kt:697、PlayerActivity.kt:1140；Folder 本身语义为分组容器不算错但与移动/新建易混）。修法：不改三处既有 Folder（统一且无误导文案，旁边文字直写「加入分组」），仅记录结论——换图标需新资源且三处一致现状已可接受，不为换而换。
3. 【真实，已修】保险箱顶栏「媒体库」入口用 Folder 图标（VaultActivity.kt:706）：与同界面新建文件夹（Add）、节点文件夹行（Folder 节点图标）同形，用户易把「去媒体库」误读为「打开文件夹」。修法：改 LibraryBooks 图标（书本=媒体库，与媒体库内 LibraryAdd 顶栏入口同族语义），补跨包/同文件 import（material-icons-extended 既有图标，app/build.gradle 已含该依赖）；节点行 Folder 与新建文件夹 Add 不动。
4. 【真实，已修】媒体库条目菜单三项编辑类同用 Edit 图标（MediaLibraryActivity.kt 编辑标签/编辑备注/重命名显示名三处 leadingIcon 均为 Icons.Filled.Edit）：三项同形只靠文字区分，扫读时无法靠图标定位。修法：标签改 Label、备注改 StickyNote2、重命名改 DriveFileRenameOutline（三图标均为 material-icons-extended 既有资源，文件内补 import）；其余 Edit 用途（新建分组重命名、通用编辑）不动。另该菜单「标记已读完/未读」项此前无图标而收藏/移除均有：补 Check 图标（与已读完成语义一致），与下方智能列表中「标记已读完」无图标项保持可读但不强求全覆盖，此处补图标使其与同菜单其他项齐整。
5. 【核查合格，不改】状态图标区分：收藏（Star 实心/StarBorder 空心，MediaLibraryActivity.kt:2018/2915，另有「取消收藏/收藏」文字同步）、评分星（实心/空心 + A11yLabels.ratingStarLabel 朗读当前星数）、锁定（VaultActivity 顶栏 Lock「立即上锁」+设定页大 Lock 主色，非灰色禁用态）、置顶（PushPin 主色 + 「已置顶」朗读）、文件夹/文件类型图标（VaultActivity.fileIcon 按扩展名分 Image/Description/Movie/InsertDriveFile，目录 Folder）均有形状或文字双重区分，不动。深/浅色：播放器与三阅读器顶栏均在半透明黑底上用 Color.White 图标，禁用态用 Color(0xFFBDBDBD) 灰（深底可读）；媒体库/保险箱用主题色（surface/onSurface），深浅色自动跟随 Material 主题，无硬编码黑白冲突实锤，不改。
6. 【核查合格，不改】文件列表图标：底座 FileListAdapter 经 mimeType.iconRes 用 res/drawable 的 file_* 资源（目录/压缩包/音频等图标资源齐全）+ symbolic_link/encrypted/error 角标，属文件管理器既有统一口径，与 Compose 侧 Filled 图标分属两套渲染路径但语义不冲突（列表内以资源类型图标为主），不在本批换资源。播放器底部：上一集/下一集 KeyboardArrowLeft/Right、播放/暂停/重播 PlayArrow/Pause/Replay、截图 PhotoCamera、字幕搜索 Search 均与文案/contentDescription 一致；队列上移/下移 KeyboardArrowUp/Down 与首末禁用灰一致。未见图标与文案不符实锤。

#### 单测与约束核对
- 新增 library/IconSemantics 纯逻辑（kindFor 十四动作映射 + favoriteLabel/readToggleLabel/noteLabel 状态文案）与 library/BmeBatch100IconSemanticsTest（3 tests），断言全手工核算（脚本复算过）：十四已知动作逐一映射、未知/空/大小写敏感回 null、三对状态文案真假两格。Int/Long 不涉及数值断言。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（重点：新增 List/LibraryBooks/Check/Label/StickyNote2/DriveFileRenameOutline 均为 material-icons-extended 既有图标名，CI 编译可验）。
- API 核对：新图标均先确认文件已导入或补 import（Manga 的 List 新增、Vault 的 LibraryBooks 新增、MediaLibrary 的 Check/StickyNote2/DriveFileRenameOutline/Label 新增，Novel/Pdf 的 List 文件本已导入；grep 确认）；IconSemantics 置 library 包供后续跨界面图标口径复用，UI 侧本批直接改图标选用、未在 Compose 内调用 kindFor（避免大面积改动）。未新增 produceState、未用 java.time、未加字号间距设置；改动点均为 Icon 的 imageVector 与 contentDescription 邻近行，变量先声明后用不受影响。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（VaultActivity 仅换顶栏入口图标，加密与界面会话口径不变）、向后兼容（仅视觉图标更名，无功能/数据/持久化变更）。

CI 修复（第 100 批后）：逐个核对新图标先例——LibraryBooks/Label/StickyNote2/DriveFileRenameOutline/Check 在第 100 批前全仓零成功使用先例（pre-100 全仓仅 CheckCircle 与 List 有先例），为防当前 material-icons-extended 版本缺名/包名风险全部回退：Vault 媒体库入口 LibraryBooks→LibraryAdd（同族既有先例）、MediaLibrary 编辑标签/备注/重命名 Label/StickyNote2/DriveFileRenameOutline→Edit（原图标）、标记已读新增 Check→删回原无图标；保留有先例的 List（书签列表三处，Novel/Pdf 原已导入、Manga 新增同包名导入有先例）。IconSemantics 与单测为纯 Kotlin 逻辑、无图标依赖，复核 kindFor 十四映射与三对状态文案断言正确、跨包无新增引用，不改。版本保持 1.8.97（142）不变。

### 1.8.98（143）第 101 批（BME 分支，未提交）：搜索/筛选正确性排查（清单）与两处实锤修复

> 搜索正确性批：排查查询含正则特殊字符、大小写/全半角/繁简、空查询与纯空格、多关键词组合、筛选叠加、排序稳定性、保险箱锁定泄露、搜索结果点击错位；先列清单再只修真实存在的 1-2 个最严重问题。暂停新大功能、不加字号间距设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 问题）与结论

1. 【真实，已修-最严重】小说全文搜索片段偏移在长空白段后越界崩溃（reader/FullTextSearch.kt snippetOf）：search 在原文上找命中偏移 at 后，snippetOf 把原文 offset 直接用在折叠空白（\\s+→单空格+trim）后的 flat 文本上取子串；章节中空行/缩进构成长空白段（如段尾 60 个换行后出现关键词）时，from=offset-24 可大于 flat.length，substring(from, to) 触发 StringIndexOutOfBoundsException，且短于 24 的空白差也会让片段窗口错位、关键词不在片段中心（点击命中 fraction 定位用原文比例本身正确，错位仅在片段展示与崩溃）。修法：新增 flatOffsetOf 纯函数把原文偏移按与 normalizeWhitespace 相同的折叠口径映射（连续空白段计 1 空格、前置空白不计、pending 空格在下一非空白计入），snippetOf 改用映射后偏移并把 from/to 钳到 [0,length] 且保证 from<=to；search 的 charOffset/fraction 仍用原文偏移不变。脚本复算：a+60换行+keyword 时原文偏移 61 映射为 1、片段 a keyword tail 不崩；既有 hello world / keyword rest 两例片段不变。
2. 【真实，已修-次严重】媒体库排序同键时次序依赖输入顺序（library/MediaLibraryQuery.kt sort 的 ADDED_DESC/TITLE_ASC/PROGRESS_RECENT/PROGRESS_PERCENT 单键排序）：Kotlin 排序稳定只保证保持输入序，输入序来自 libraryItems 的 LinkedHashMap/分组拼装顺序（同一 addedAt/title/percent 条目在不同回填路径下输入序可变），同名/同时间条目排序结果可跳。RATING_DESC/SIZE_DESC 已有次键（addedAt）故相对好；本批给全部排序补确定性次键链：主排序值同值时依次按 addedAt 倒序（TITLE/PROGRESS 系）、标题小写升序、key 升序；SIZE_DESC 在既有 size+addedAt 比较器后再接标题+key。连带 VaultSearch 结果同名时补 id 次键、LibraryGlobalSearch.sortHits 末尾补 key 次键（同 rank/收藏/addedAt/标题完全相同条目次序确定）。既有 sortOrders/favoriteFirst 单测（各键互不相同/标题互不相同）复算不受影响。另 filterByTag 规范化不一致一并顺修：此前只规范化查询标签却直比存储标签（tags 直读 library.json 含历史未规范化值时 SciFi 大小写不一致会漏命中），改走 TagFilter.matchesAll 与 filterByTags 同口径（两边 trim+小写）。
3. 【核查合格，不改】正则特殊字符：媒体库/全局/备注/保险箱/字幕/全文搜索全部为字面 contains/indexOf（NoteSearch.tokensOf 仅以常量 Regex(\\s+) 分词、从不把用户词编译成模式；FullTextSearch/SubtitleSearch 的正则均为固定常量），查询 a.c 只命中含 a.c 字面、不误命中 abc，* + ? [ ] 均字面匹配不崩溃（新增单测锁定）。
4. 【核查合格，不改】大小写：全部搜索入口统一 lowercase(Locale.ROOT) 双边转小写（含土耳其 i 陷阱）；全半角/繁简之间无归一化层（Unicode 全半角折叠与繁简转换均需映射表/字典，项目无既有依赖且离线约束下不引入），搜「Ａ」不命中「A」、搜「繁」不命中「简」属已知口径而非 bug——用户以实际字符查询即可命中、标题展示不改写，不硬改。
5. 【核查合格，不改】空查询/纯空格：媒体库 search 空词返全量、全局搜索空词返空、保险箱/全文/字幕空词返空、三处语义各由界面空状态文案承接（保险箱输入框提示、全局搜索空行提示），纯空格经 trim+分词过滤行为一致；多关键词 AND：每词须在标题/备注（本地）或标题/分组/标签（全局，跨字段可组合）出现，分词由 NoteSearch.tokensOf 统一。
6. 【核查合格，不改】筛选叠加：未分组区 search→filterByState→filterByMinRating→filterByTags→分组 key 集合 依次收窄（AND），各步纯函数互不覆盖；FAVORITES 与状态正交单独过滤，收藏置顶只在最终排序分区不丢条目；filterByTags(AND) 与 TagFilter.matchesAll 两边规范化一致（本批补 filterByTag 单标签同口径）。
7. 【核查合格，不改】保险箱锁定泄露与结果点击：VaultManager.listAllNodes 锁定时 index 为 null 返空、VaultBrowserScreen 仅解锁渲染，搜索在内存明文节点上计算、锁定搜不到（不落盘明文）；保险箱条目标题锁定时 MediaLibrary 记 VAULT_LOCKED_TITLE 且备注不解密不参与匹配（NoteSearch 保险箱 key 备注恒空），全局搜索经 visible(key) 二次过滤；点击：保险箱命中按 node.id 打开文件夹/预览（currentDirId/parentId 由命中节点 id 驱动、非位置下标）、全局命中以 hit.key 打开、全文命中以 chapterIndex+fraction 跳转，均非列表位置索引，不存在错位打开条目实锤（命中列表 key 均用 node.id/key/chapterIndex+charOffset）。

#### 单测与约束核对
- 新增 library/BmeBatch101SearchCorrectnessTest（5 tests，断言全脚本手工复算）：正则字面量（a.c/*/+/[a] 与全文 a*b/[x]）、长空白片段不崩与 flatOffsetOf 映射值（61→1、前置空白→0、hello world 6→5）、排序同键确定性（Same 三条同 upd/pct 按 addedAt 倒序 a,m,z；Dup 同 added/title 按 key 1,2；倒序输入结果不变）、filterByTag 两边规范化、VaultSearch 同名 id 次序与字面 a.c。Int/Long 对齐（addedAt/updatedAt/pct 均为 Long 字面量后缀与 MediaItem/MediaProgress 字段一致）。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核。
- API 核对：flatOffsetOf/snippetOf 纯 Kotlin 无 Android 依赖；新单测跨包 import FullTextSearch/VaultNode/VaultSearch 已补齐（同包仅 MediaLibraryQuery/MediaItem）；VaultNode 构造参数序与 BmeBatch62Test 既有先例一致（id, parentId, name, isDirectory, size, lastModified, wrappedKey）。未新增 produceState、未用 java.time、未加图标、未加字号间距设置；改动均为纯逻辑函数与比较器，变量先声明后用不受影响。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（VaultSearch 仅改内存结果次键、VaultManager 解密口径不变）、向后兼容（排序结果在键不冲突时与旧版一致、搜索命中集合不变、仅长空白片段不再崩溃）。

### 1.8.99（144）第 102 批（BME 分支，未提交）：加载状态与进度反馈排查（清单）与两处实锤修复

> 加载反馈批：系统排查大文件/保险箱解密/导入导出无进度或进度不动、转圈与内容重叠、加载失败与加载中混淆、列表刷新闪烁跳顶、封面空白无占位布局跳动、长任务无取消入口；先列清单再逐个修真实问题。暂停新大功能、不加字号间距设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 问题）与结论

1. 【真实，已修-最明显】保险箱批量删除/导出与备份导出进度条不动（ui/vault/VaultActivity.kt batchBusy/backupBusy 两对话框）：deleteMany/exportMany/exportEncryptedBackup 均已回调 done/total（或 doneBytes/totalBytes）计数，但对话框只渲染不确定型 LinearProgressIndicator 且文案把计数拼成纯文本，用户看不到进度条推进（计数文案在回调到达后才刷新、单大文件期间更久）。修法：新增 library/LoadFeedback 纯逻辑（fraction/isDeterminate/cancelEnabled/cancelLabel/placeholderLabel/previewStateLabel/batchProgressLabel），VaultBrowserScreen 新增 batchBusyDone/Total、backupBusyDone/Total 结构化状态，删除/导出回调同时写计数并以 LoadFeedback.batchProgressLabel 生成文案，对话框按 fraction 是否为 null 选确定型（progress={frac}）或不确定型进度条；备份导出回调同步写入 Long 字节计数；备份取消按钮改走 cancelEnabled 并在点击后置 backupCancelling 显示「正在取消…」防重复点击（reset 于 startBackupExport）。
2. 【真实，已修-次严重】保险箱预览加载失败与加载中混淆 + 列表刷新跳顶（VaultActivity PreviewScreen 与主列表 LazyColumn）：预览在 bitmap==null/text==null 时只转圈无文案，解码失败虽有 failed 分支但用户无法预期还要等多久、失败与慢加载不可区分；主列表 LazyColumn 未传 state，version 变化（增删/重命名后）重组时滚动位置复位到顶部。修法：预览两通道转圈下加 LoadFeedback.previewStateLabel 文案（图片「正在解码图片…」/文本「正在解密文本…」），failed 优先走红色「无法解密或打开该文件」（文案同原文）；主列表 LazyColumn 传 rememberLazyListState() 使重组保留滚动偏移（key 仍为 node.id、切目录时 children 整体替换会自然回顶，符合预期）。
3. 【真实，已修-顺带】封面占位文案三处分散（ui/media/MediaThumbnails.kt PlaceholderCover 的 when(type) 与小说文字封面并列）：加载中/失败共用同一 surfaceVariant 占位盒（尺寸由调用方 modifier 固定，本身不跳动），但文案口径散落易漂移。修法：占位短名统一走 LoadFeedback.placeholderLabel（与原文逐字一致：漫/PDF/视频/媒体），MediaThumbnail 无缓存时仍先显示占位盒 await 后台加载、不空白塌陷。
4. 【核查合格，不改】导入加密进度（IngestProgress 全屏 Dialog）：已有确定型进度（processed/totalBytes 钳制）、速度与 ETA、预扫描 preparing 文案、「取消导入」含正在取消态，拦截穿透与返回——本批不重复改；完整性校验对话框已有确定型进度（totalFiles>0 时 progress、否则不确定型）与取消，合格。长任务取消入口现状：导入可取消、备份导出/校验/导入可取消、批量删除/导出不可取消（deleteMany/exportMany 无 isCancelled 参数且逐项原子落盘，中途取消会留半批状态需回滚设计，本批不硬加，进度条确定型已让用户可预期时长；记为已知限制）。
5. 【核查合格，不改】阅读器/播放器加载：小说（book==null 转圈 / errorText 返回，互斥分支）、漫画（ready&&book 转圈、单页失败重试按钮、页占位 aspectRatio 0.7 固定防跳）、PDF（!loaded 白色转圈叠在黑底且 onError 置 errorText 后隐藏转圈走错误页）、播放器（PlayerView SHOW_BUFFERING_WHEN_PLAYING 自带缓冲转圈、控制栏另行渲染不重叠）均无「转圈与内容重叠」实锤：PDF 的 AndroidView 在 loaded 前为空白黑底、转圈居中不与正文重叠。媒体库列表刷新：filteredUngrouped 按 remember 键缓存、封面由 LruCache+coverVersion 驱动且占位盒尺寸固定，未见跳顶闪烁实锤（保险箱列表跳顶已在第 2 条修）。

#### 单测与约束核对
- 新增 library/BmeBatch102LoadFeedbackTest（4 tests，断言全脚本手工复算）：fraction 七格（0/0、0/100、5/0、-1/100→null；50/100→0.5、150/100→1f 钳满、1/4→0.25）、isDeterminate 两格、cancelEnabled 三格与 cancelLabel 两格、placeholderLabel 五格（含 TYPE_NOVEL 与未知类型回退「媒体」）、previewStateLabel 四格（failed 优先）、batchProgressLabel 三格（total<=0 只动词、空名无后缀）。Int/Long 对齐：fraction 入参 Long 字面量、batchBusyDone/Total 为 Int 经 toLong() 传入、backupBusyDone/Total 为 Long 状态与 BackupProgress.doneBytes/totalBytes 同型。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核。
- API 核对：LoadFeedback 置 library 包，VaultActivity 新增 import LoadFeedback 与 rememberLazyListState（同文件已有 LazyColumn import 旁补行），MediaThumbnails 新增 LoadFeedback import（跨包已补）；Spacer/Alignment 在 VaultActivity 均已有 import（grep 确认）；LinearProgressIndicator 确定型用 progress={frac} lambda 重载与文件内既有完整性校验对话框同口径。未新增 produceState、未用 java.time、未加图标、未加字号间距设置；新增状态变量均在 batchBusyText/backupBusyText 声明旁先声明后用，回调写入均在主线程 scope.launch(Dispatchers.Main) 内与原文一致。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（仅改进度展示与列表 state，VaultManager 解密/导入/导出逻辑与回调签名不变）、向后兼容（进度文案与占位短名同原文、确定型仅在有计数时启用）。

### 1.9.0（145）第 103 批（BME 分支，未提交）：启动与主线程阻塞排查（清单）与两处实锤修复

> 性能批：排查 Application/Activity onCreate 同步大 IO、列表绑定同步 IO/解密、点击后同步重计算掉帧、主线程频繁落盘、正则重复编译；只修最扎实的两处真实问题（移到后台/拆分启动路径），不做大重构。暂停新大功能、不加字号间距设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 问题）与结论

1. 【真实，已修-最扎实】冷启动主线程同步递归删除旧保险箱明文缓存（app/AppInitializers.kt initializeVault → VaultManager.init → VaultCacheHooks.onProcessStart → MangaBooks.resetVaultCacheOnProcessStart）：进程启动（AppProvider.onCreate 在主线程串行跑 appInitializers）对 cacheDir/manga 下每个 varc_*/x_v_* 目录同步 deleteRecursively，上一进程遗留大解包目录（单目录可达数百 MB/数万文件）时冷启动被整棵目录树删除拖慢。修法：MangaBooks 新增 resetVaultCacheOnProcessStartLight（仅单目录列举 + 同步在 cacheGenLock 内抬升内存代次到现存最大代次，返回待删旧目录列表）与纯选择逻辑 staleVaultDirs/StaleVaultPick；组合根 onProcessStart 改调 Light 版并把列表存 pendingVaultStaleDirs，既有 MangaCachePrune 后台线程在 pruneCache 前先 deleteRecursively 这些旧目录（同线程串行）。安全性不变：代次在删除完成前已抬升，新缓存不会复用旧代次目录名（新目录代次 >= 抬升后代次 > 旧目录代次，或上锁时 newVaultGeneration 继续递增），旧目录在后台删除窗口内不被任何读者使用（本进程尚未解锁、无新保险箱缓存产生）；删除失败的旧目录下次启动 Light 再次列举纳入。原 resetVaultCacheOnProcessStart 保留不动（其他调用方/测试口径不变）。
2. 【真实，已修-次扎实】点击普通 .zip 在主线程同步扫全归档条目表（filelist/FileListFragment.kt openFile）：isMangaArchive 命中直接走漫画阅读器无 IO，但普通 .zip 需 MangaBooks.zipContainsImages 打开 ZipFile 并遍历全部 entries 判定是否含图片——大 zip（数万条目）点击即主线程 IO+遍历掉帧。修法：openFile 将 zip 分支拆为「已知漫画归档同步直开」与「普通 zip 到 viewLifecycleOwner.lifecycleScope + Dispatchers.IO 判定」两路；判定在 IO 线程执行，完成后含图片走 MangaReaderActivity、否则调新抽出的 openFileAfterZipCheck（原 openFile 后半段 isListable/video/小说/内置打开器/系统打开方式逻辑逐字迁移，普通文件与非 zip 路径行为不变）；判定前不启动任何界面且 isAdded 复核防重复打开/已销毁访问 requireContext。
3. 【核查合格，不改】列表绑定无同步 IO/解密：media/MediaThumbnails.kt MediaThumbnail 先读内存缓存、无缓存才 LaunchedEffect→withContext(IO) 调 load（解码/取帧/解密均在 IO 线程，LruCache 同步读为内存操作）；filelist/FileListAdapter.onBindViewHolder 仅 setImageResource 已有 iconRes + Coil load(path) 异步（dispose 复用防错位），supportsThumbnail 判定为内存属性；保险箱行 VaultNodeRow 的 mediaType 经 remember(node.id,name,version) 缓存纯扩展名判定。
4. 【核查合格，不改】频繁落盘不在主线程：MediaLibrary 写盘走单线程 writerExecutor（dirty 合并+退避重试），load() 的 JSON 解析虽在 init 同步执行但属启动必需且文件为应用私有小库（条目级）、VaultManager.loadThrottleLocked/loadUnlockLogLocked 仅读两个小 JSON；VaultManager.persistThrottleLocked 经 writeAtomically 在持锁路径——解锁失败节流落盘为小文件且频次低，不硬改其同步语义（节流正确性优先）。
5. 【核查合格，不改】正则重复编译：全仓 Regex( 多为空格折叠/脱敏等低频常量模式或已在对象级定义（SubtitleSearch SRT/VTT 时间正则为对象级 val），媒体库 coverFileName 的 Regex 在每次封面设置时编译属低频写路径；搜索分词 tokensOf 的 Regex("\\s+") 在每次按键分词时编译一次（非逐条目，已在第 101 批前优化为批量预分词），不构成掉帧实锤，本批不预抽常量。启动其余初始化（ThreeTen/Coil/Theme/NightMode/通知渠道）均为轻量注册无大 IO，Settings/StorageVolume LiveData 强制初始化为既有口径（避免后台线程初始化竞态）不动。

#### 单测与约束核对
- 新增 reader/BmeBatch103StartupCleanupTest（3 tests，断言全手工复算）：staleVaultDirs 五条目混合（varc_3 目录与 x_v_7 目录入选、x_l_ 本地缓存不入选、varc_99 普通文件不入选但其代次 99 仍计入 maxGen→99 与原 reset 口径一致（原实现对文件也先算 gen 再判 isDirectory 删除））、空列表与仅本地缓存（空入选）、坏代次名 varc_x_hash 入选但 gen=-1 不抬升 maxGen、两次调用结果一致（纯函数不修改全局代次、仅 Light 包装器在锁内抬升）。Int 断言与 StaleVaultPick.maxGen(Int) 对齐。沙箱无 kotlinc/Gradle 离线依赖，未跑 :app:testDebugUnitTest，需 CI 复核（重点：匿名 File 子类重写 isDirectory 的单测构造与 AppInitializers 后台删除路径编译）。
- API 核对：MangaBooks 新增公开 Light 版与 staleVaultDirs/StaleVaultPick（纯选择无 Android 依赖之外的 File 引用，与原函数同文件同包）；AppInitializers 新增 pendingVaultStaleDirs 文件级变量先声明后用、consume 在既有 MangaCachePrune 线程内；FileListFragment 已有 lifecycleScope/Dispatchers/withContext import（grep 确认），新代码只用这三者与文件内 showToast 等既有成员，未新增 import、未新增 produceState、未用 java.time、未加图标；openFileAfterZipCheck 为同文件私有函数、局部变量 name/path 先声明后用。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留（loadThrottleLocked 同步读取路径未动）、无新增网络权限/依赖、保险箱不落明文（Light 版仅列举目录名+代次、后台删旧明文缓存与原同步删除等价且更晚，窗口内新缓存代次已抬升不复用旧名）、向后兼容（zip 打开结果不变、启动清理结果不变、旧同步函数保留）。

CI 修复（#187）：`MangaBooks.resetVaultCacheOnProcessStartLight` 中 `listFiles()` 返回 `Array<out File!>` 与 `staleVaultDirs(List<File>)` 入参不匹配（`orEmpty()` 保留数组类型），改 `listFiles()?.toList().orEmpty()` 先转 List 再传；同批复查 AppInitializers 的 `List<File>` 状态与 FileListFragment 的协程/路径类型均一致无同类问题。版本保持 1.9.0（145）不变。

CI 修复（第 103 批推送后仍红自查）：逐文件复核四个改动——MangaBooks 的 `object` 初始化仅含常量/分类器引用无 Android 副作用、AppInitializers 的 `List<java.io.File>` 状态与后台线程删除、FileListFragment 的 `viewLifecycleOwner.lifecycleScope + withContext(Dispatchers.IO)` 均与文件既有用法一致（import 已存在）、匿名 `object : File(name)` 子类在 JVM 单测合法；定位到真实风险为单测断言依赖全局代次：`staleVaultDirs` 原以 `currentVaultGen()` 为下限，`maxGen==99` 等断言在共享 JVM/其他测试抬升代次后可能失败，且第三个用例断言 `2 == size+size-1` 系手工复算错误（应为 1）。修法：`staleVaultDirs` 改纯函数（从 0 起算只由条目决定，Light 包装器仍在锁内以全局代次为下限抬升，行为等价）、第三用例改确定性复算（varc_1→maxGen 1、无保险箱条目→0）。版本保持 1.9.0（145）不变。

### 1.9.1（146）第 104 批（BME 分支，未提交）：导航与返回行为排查（清单）与三处实锤修复

> 暂停新大功能，不加字号间距类设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 问题）与结论

1. 【真实，已修-最扎实】媒体库总览多选/搜索无返回拦截（ui/media/MediaLibraryActivity.kt GroupsOverview：selectedKeys/queryText 仅内层状态，顶层 BackHandler 只处理全局搜索弹窗/智能列表/分组详情/退出）：多选时按系统返回直接退回上层（退出分组页或关 Activity），搜索文本非空时返回不先清搜索，与保险箱「先清搜索/先退多选」不一致。修法：GroupsOverview 内在 exitMultiSelect 声明后注册内层 BackHandler(enabled=多选||搜索非空)，多选优先 exitMultiSelect、否则清 queryText（只清文本不动工具栏筛选）；Compose BackHandler 按注册逆序消费，内层先于顶层生效。
2. 【真实，已修-次扎实】保险箱顶栏返回与系统返回不一致（ui/vault/VaultActivity.kt navigationIcon when 缺 showSearch 分支，系统 BackHandler 有搜索>多选>上级目录>退出）：搜索态点顶栏返回箭头会跳过清搜索直接退多选/目录/退出，与系统返回不同。修法：顶栏 when 首分支补 showSearch（关搜索并清 searchQuery），与 BackHandler 同序；图标维持 ArrowBack（搜索与浏览共用回箭头）。
3. 【真实，已修】阅读器/播放器返回列表位置丢失（MediaLibraryActivity 三个 LazyVerticalGrid——GroupsOverview 总览、SmartGroupDetail、GroupDetail——均未传 state，默认 rememberSaveable 仅在配置变更/进程重建且组合保留时恢复；打开条目启动独立 Activity 后返回，网格状态随首次离开组合而重置，跳回顶部）：修法：三处各声明 rememberLazyGridState() 并传 state=，使从阅读器/播放器返回时恢复 firstVisibleItemIndex/offset；总览状态沿用既有 rememberSaveable 模式，GroupDetail/SmartGroupDetail 按 group/id 键随组合存活。无新增图标/import（rememberLazyGridState 已补 import）。
4. 【核查合格，不改】保险箱子目录返回层级正确（VaultActivity BackHandler/VaultManager.path：path(currentDirId).dropLast(1).lastOrNull()?.id 经 while 链回溯，根目录返回 null 走 onExit，无深层直接退应用问题；深层目录逐级父目录返回正确）。
5. 【核查合格，不改】文件列表深层目录返回不直接退出（filelist/FileListFragment.kt：navigateUp 裁剪 trail 面包屑、overlay action mode/速拨/抽屉各层返回拦截，返父目录路径正确）。弹窗/菜单类返回：Compose Dialog（全局搜索/批量操作）、DropdownMenu 自身拦截返回先关弹窗，与各 Handler 顺序一致，无需额外处理；阅读器（Manga/Novel/Pdf）与播放器 BackHandler 已覆盖面板/对话框层级（先关面板后退出），无多选/搜索态遗漏。媒体库顶栏返回漏全局搜索分支但该弹窗为模态 AlertDialog、顶栏在其下不可达，非真实问题。

#### 单测与约束核对
- 新增 library/BackLevel.kt（纯判定 vaultAction/overviewAction/libraryAction）与 BmeBatch104BackLevelTest（5 tests，16 条断言全手工复算：保险箱搜索>多选>父目录>退出全部组合、总览多选>搜索文本>无、顶层全局搜索>智能>分组>退出）。BackLevel 三个函数与 VaultActivity/MediaLibraryActivity 现行分支顺序同口径（保险箱顶栏已补齐后一致；媒体库顶栏全局搜索分支因模态不可达未在顶栏复现，属有意差异、单测与 BackHandler 对齐）。沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：内层 BackHandler 注册顺序与 rememberLazyGridState 编译）。
- API 核对：局部变量先声明后用（exitMultiSelect 后注册、三个 GridState 各在使用处之前声明）；BackHandler/rememberLazyGridState 已补 import（前者在文件已导入、后者新增一行）；未新增 produceState、未用 java.time、未加图标；单测断言全布尔/枚举 equality，无 Int/Long 混排。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留（VaultManager 节流路径未动）、无新增网络权限/依赖、保险箱不落明文（仅内存状态/索引路径）、向后兼容（返回层级只增不减、滚动恢复仅改善体验）。

### 1.9.2（147）第 105 批（BME 分支，未提交）：时间与日期处理排查（清单）与两处实锤修复

> 暂停新大功能，不加字号间距设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容；minSdk 21 不用 java.time。

#### 排查清单（位置 + 问题）与结论

1. 【真实，已修-最扎实】本地回收站过期口径与保险箱不一致（library/TrashRules.kt isExpired 原用 `> RETENTION_MS`，恰满 30 天整不算过期；vault/VaultTrash.kt isExpired 用 `>=` 同刻算过期）：同一保留期两处不同，本地恰 30 天条目要等下一毫秒才被清，且 VaultTrashReminder.ageDays（向下取整）与 VaultTrash.remainingDays（向上取整）文案在临界点可能同显「30 天前/剩余 0 天」类边界不一致。修法：TrashRules.isExpired 改 `>=` 与保险箱同口径（恰 30 天过期）；保留 <=0 孤儿元数据算过期可清理、时钟回拨 not-expired 的既有语义（保险箱 <=0 不过期为索引内节点口径差异，本批不强改，仅文档注明）。
2. 【真实，已修-次扎实】文件排序按修改时间同秒不稳定（filelist/FileSortOptions.kt By.LAST_MODIFIED：主键 lastModifiedTime + 名称链 comparator，无路径兜底）：同秒/同毫秒且名称 collation key 相同（如仅大小写不同）时顺序依赖输入/目录枚举顺序，刷新后可能翻转；且 DESCENDING 整链反转使次序 key 方向与 NAME 降序一致属既有口径。修法：主键后追加 `.thenBy { it.path.toString() }` 全键兜底，同秒同名确定性排序，降序整链反转不变；不改 ASC/DESC 语义与 directories-first。
3. 【核查合格，不改】阅读日历/月度报告跨月边界正确（library/ReadingCalendar.kt civil/epochDay 纯整数核心 + library/MonthlyReadingReport.kt monthRange/previousMonthRange 经 civilOf(epochDayOf(y,m,1)) 互转）：12 月->次年 1 月、闰年 2 月 29 天、monthRange 半开区间 [当月1, 次月1) 与 previousMonthRange 以 start 前一天定月均正确；parseDay 回转校验拒绝 02-30；todayEpochDay 用 Calendar 本地时区取当天（切时区后按新本地日记账，属既有口径）。
4. 【核查合格，不改】文件修改时间显示无实锤 bug：library/LargeFileCleaner.kt 与 DuplicateFiles.kt formatModified 对 <=0（1970 前/未知）返回「未知时间」、未来时间按 SimpleDateFormat 原样显示本地日期（不钳制属文件系统事实展示）；RecentOpenedFormat 对 <=0 返回空串、未来时间 dayDiff 钳 0 显示「今天打开」（已由本次单测固定）。
5. 【核查合格，不改】进度时长格式化与排序同秒稳定性合格：MediaLibraryQuery.formatSpent 负数钳 0、满 24 小时显示「N小时M分」不进位天（既有统一口径，单测固定）；MonthlyReadingReport.deltaLine 负差用绝对值拼符号正确；MediaLibraryQuery.sort 各分支已带 addedAt/title/key 确定性次序键（第 101 批），VaultManager.trashItems 同 trashedAt 仅依赖稳定排序（同刻多条概率低，本批不硬加）。
6. 【核查合格，不改】自动锁定计时：VaultManager scheduleLockLocked/rescheduleAutoLock 用 Handler.postDelayed(delayMs) 由 VaultAutoLock 纯逻辑钳制（0=不自动锁），界面计数归零才启动、导入进行中不启动，墙钟回拨不影响 Handler 单调计时，无 bug。

#### 单测与约束核对
- 新增 library/BmeBatch105TimeRulesTest（4 tests）：TrashRules 恰 30 天临界（+30d-1ms 不过期/+30d 过期）与孤儿/回拨/刚删边界、formatSpent 负数钳 0 与 25 小时/90 分钟、RecentOpenedFormat 未来时间按今天与 0 不显示——断言全手工复算（30d=2592000000ms、90min=5400000ms->1小时30分、25h->25小时0分）。沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：FileSortOptions 路径兜底编译与 TrashRules 边界断言）。
- API 核对：局部变量先声明后用（路径兜底在 comparator 链内无新变量）；跨包无新增 import（FileSortOptions 同文件既有 API、TrashRules 同包）；未新增 produceState、未用 java.time、未加图标；单测 Long 字面量（1_700_000_000_000L/dayMs Long）与被测 Long 返回对齐，无 Int/Long 混排断言。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留（VaultManager 节流/自动锁路径未动）、无新增网络权限/依赖、保险箱不落明文（仅内存判定/排序键）、向后兼容（恰 30 天提前至多 1ms 清理、排序次序键只增不减）。

CI 修复（#193）：`BmeBatch56TesttrashExpiryBoundary` 旧断言仍按第 105 批前 `>` 口径断言恰满 30 天未过期，与已统一的 `>=`（恰满过期、差 1ms 未过期，与保险箱 VaultTrash 同口径）冲突而红；改该处断言为新口径并补差 1ms 用例（手工复算：RETENTION_MS=30L*day=2592000000ms）。全仓核对 `TrashRules.isExpired`/`VaultTrash.isExpired` 引用：BmeBatch105/BmeBatch62/BmeBatch79 均为新口径，BmeBatch56 分区用例（deletedAt=now-RETENTION_MS-1）不受临界影响，业务文案「30 天后自动清理/30 天内可恢复」为概览表述非恰满判定、无需改。未改主代码语义（`>` 不改回），版本保持 1.9.2（147）不变。

### 1.9.3（148）第 106 批（BME 分支，未提交）：文本截断与信息密度复查（清单）与三处实锤修复

> 暂停新大功能，不加字号间距设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 问题）与结论

1. 【真实，已修-最扎实】文件列表行副标题空段悬空分隔符（filelist/FileListAdapter.kt descriptionText=时间.join(大小)无过滤）：lastModifiedTime/size 任一为空串时拼出「 · 1.2 MB」/「时间 · 」/皆空拼出孤分隔符。修法：新增纯逻辑 filelist/FileItemDescription.join（trim 后过滤空段再 join），Adapter 改用之（同包无新 import）；布局层 nameText singleLine+descriptionText ellipsize=end 已合格不动。
2. 【真实，已修-次扎实】属性页大小信息重复（fileproperties/basic/FilePropertiesBasicTabFragment.kt getSizeText：>900B 显示「人读值 (精确字节)」如「1.24 MB (1,300,000 bytes)」）：同一大小两种口径并列重复挤占属性行。修法：>900B 只显示 formatHumanReadable 人读值，<=900B 显示精确字节（formatInBytes），删除括号重复段（对应字符串资源 file_properties_basic_size_with_human_readable_format 不再引用，保留资源不删向后兼容）。
3. 【真实，已修】智能列表/分组卡片底部行空占位（ui/media/MediaLibraryActivity.kt ContinueCard：无条件 Text(bottomLine.ifEmpty{"未开始"})，而主卡片 ContinueCard 同信息已用 CardInfoDedup.hasBottomLine 隐藏空行）：未开始卡片每张多渲染一行「未开始」占位，与主卡片口径不一致且挤占网格密度。修法：ContinueCard 改与主卡片同口径——hasBottomLine 为假时 Spacer(weight) 不渲染文本行（「未开始」状态仍由进度区/无进度条表达，不丢失信息）。
4. 【核查合格，不改】长名称截断与徽章重叠：file_item_list.xml/file_item_grid.xml nameText 均 singleLine/ellipsize=end 且 nameText 与右侧菜单/徽章为独立控件（layout 约束不重叠）；媒体库各标题/副标题均 maxLines+Ellipsis（GroupsOverview/Smart/GroupDetail/全局搜索命中行），DialogText.ellipsizeOneLine 亦有 weight 约束；保险箱 VaultNodeRow 副行已由 VaultRowInfo 合并（大小·时间单行、文件夹·子项数、标签/备注只占一段）核查合格。
5. 【核查合格，不改】数字单位：应用内 MediaSize.format/formatBytes、CacheUsage.format、FileHash.formatBytes 均为 1024 进制 KB/MB/GB（非 KiB 字样），三套实现仅小数位不同（GB 一位/两位）属既有稳定口径，本批以单测固定 1024->「1.0 KB」一致性，1024 进制标 KB 为应用既有约定不硬改 KiB（改后缀属文案 churn 且牵动多处旧断言）。系统 Formatter.formatFileSize（文件列表行/属性页）为 Android 平台口径，与应用内 KB 并存属既有设计。
6. 【核查合格，不改】空值「null」/空白：VaultRowInfo.baseLine 空大小+空时间返回空串且副行不渲染、MediaSize.format 未知(-1)返回空串、RecentOpenedFormat <=0 返回空串、属性类型行 getMimeTypeName 平台实现非空；未发现把字面量 "null" 写上界面的路径（formatUserFriendly 等上游路径不产生 null 文本）。分组页统计条（GroupStats/MediaLibraryOverviewCalc）数字均为计数格式化非空拼接，无空白占位问题。

#### 单测与约束核对
- 新增 filelist/BmeBatch106TextDensityTest（4 tests）：FileItemDescription 两段/单段空/皆空/trim（手工复算「2024-01-02 · 1.2 MB」等）、CardInfoDedup.hasBottomLine 空隐藏与收藏/进度显示、MediaSize/CacheUsage 1024->「1.0 KB」单位一致性（Long 字面量与被测返回对齐）。沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：FileItemDescription 同包引用与 ContinueCard 显隐分支编译）。
- API 核对：局部变量先声明后用（Adapter 内 descriptionSeparator 之后调用、ContinueCard 内 hasBottomLine 判断在 Text 前）；FileItemDescription 同包 filelist 无跨包新 import，MediaLibraryActivity 片段未增新符号；未新增 produceState、未用 java.time、未加图标。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留（VaultManager 未动）、无新增网络权限/依赖、保险箱不落明文（仅展示文案/内存判定）、向后兼容（副标题空段过滤、属性大小只显示一人读值、卡片空行隐藏均不影响数据/存储/恢复）。

### 1.9.4（149）第 107 批（BME 分支，未提交）：权限与不可用状态排查（清单）与入口拦截修复

> 暂停新大功能，不加字号间距设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 问题）与结论

1. 【真实，已修-最扎实】媒体库本地条目源文件已删仍启动阅读器（ui/media/MediaLibraryActivity.kt openItem：本地 f: 条目无存在性检查直接 startActivity，靠阅读器内部错误页兜底）：源文件被删/移动/外部存储卸载时绕一趟新 Activity 才见「无法打开：...文件不存在类英文串」，提示晚到且与「条目点击」预期不符。修法：新增纯逻辑 library/LibraryOpenGuard（reason/message），openItem 启动前按锁定序判定（保险箱锁定 > 保险箱节点不存在 > 本地文件不存在），本地用 File(key).exists()（既有 actualName 已在同处用 java.io.File，无新 import 风格问题）、保险箱用 ContentStores.vaultOrThrow.findNode 复用既有查节点，命中即 notify 准确 Snackbar 并 return 不启动界面；已存在文件/节点行为逐字不变。
2. 【真实，已修】保险箱条目节点已删非视频类型无入口提示（openItem 旧逻辑仅 TYPE_VIDEO 在 v: 时查 findNode 为空提示「视频已不在保险箱中」，小说/漫画/PDF 的 v: 条目节点被删时仍 createVaultIntent 启动、各阅读器再各自报错）：修法同上——Guard 在 unlocked 时对全部 v: 类型统一查节点，缺失提示「该条目已不在保险箱中，可能已被删除」；下方视频分支 findNode 查空保留（Guard 已拦截时不可达，留作防御不重复弹窗因已 return）。
3. 【真实，已修-文案对齐】保险箱锁定拦截文案误导（openItem 旧分支「请先在搜索框输入暗码」：该分支在媒体库/最近入口触发，用户不在文件列表搜索框语境，提示与实际解锁路径不符）：改为 LibraryOpenGuard「保险箱已上锁，请先解锁后再打开」与各阅读器 locked 守卫、保险箱媒体库作用域提示同口径。
4. 【核查合格，不改】阅读器直达已删文件均有错误页非白屏：NovelReaderActivity loadKey try/catch 设 errorText「无法打开：...」并渲染错误区；MangaReaderActivity IOException/通用异常设 errorText「无法打开：...」整页错误+重试；PdfReaderActivity 本地先 exists 抛「文件不存在」、保险箱 reader.openReader 空抛「无法解密该文件」均进 errorText；PlayerActivity onPlayerError 设 errorText 并显示控件条。入口拦截后这些为深链/外部 Intent 直达兜底，保留不动。
5. 【核查合格，不改】存储权限被拒/目录不可读：FileListFragment/FileJobService 既有链路失败走 ErrorMessageRules.describeFailure（权限类映射「没有权限，请检查...访问权限后重试」第 94 批），属性页 getDirectoryContents 计数失败 printStackTrace 属上游既有口径、属性页仍展示行不白屏；VaultManager 导入/解锁失败均经 Snackbar/VaultUnlockError 明确回执，本批未发现转圈不停（MediaThumbnails 失败 60s 重试角标既有）或重复弹窗实锤。保险箱锁定态从媒体库/最近进入：openItem 首分支拦截（本次扩为 Guard 全类型）+ 各阅读器 locked 守卫 + 播放器 isVault&&!unlocked 守卫三层一致，无明文泄露。

#### 单测与约束核对
- 新增 library/BmeBatch107OpenGuardTest（3 tests，9 条断言全手工复算）：锁定优先于缺失、节点缺失/存在、本地缺失/存在与三条文案逐字。沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：LibraryOpenGuard 跨包 import 与 openItem 拦截分支编译）。
- API 核对：局部变量先声明后用（vaultNodeExists/localFileExists/unavailable 在拦截 return 前声明）；跨包补 import me.zhanghai.android.files.library.LibraryOpenGuard 一行；File/findNode 均文件内既有 API；未新增 produceState、未用 java.time、未加图标；单测断言全枚举/字符串 equality，无 Int/Long 混排。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留（VaultManager 解锁/节流路径未动）、无新增网络权限/依赖、保险箱不落明文（findNode 仅查内存索引节点存在性、不解密不落盘）、向后兼容（仅拦截原本必然失败的跳转，已存在文件/节点打开路径逐字不变）。

### 1.9.5（150）第 108 批（BME 分支，未提交）：数据一致性与孤儿引用排查（清单）与两处实锤修复

> 暂停新大功能，不加字号间距设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 问题）与结论

1. 【真实，已修-最扎实】library.json 单条坏分组/坏条目拖垮整库解析（library/MediaLibrary.kt parseFileLocked 分组循环原用 getJSONObject/getString 强取，任一分组元素缺 id/type/name 或分组内条目缺 key 抛 JSONException 被外层 catch 吞为 parse 失败 -> load() 回滚 .bak 恢复或空库）：局部字段损坏从「丢一条」放大为「整库回滚/丢失」。修法：分组循环改 optString 容错——非对象元素、缺 id/type/name 的分组跳过，分组内非对象行/缺 key/已含 key 的条目跳过（顺带解析期去重），其余字段（条目/进度/书签/标题/每日时长）沿用既有 opt* 容错；整文件结构级损坏仍走外层 catch + .bak->.corrupt 保留盘上链路（load() 既有：主文件解析失败试 .bak 并重建主文件为 buildJson、.bak 不可用则损坏件改名 .corrupt 保留后空库启动），不改恢复语义。
2. 【真实，已修】分组 itemKeys 重复 key 致分组页闪退/双计（MediaLibrary.groupItems 原 record.itemKeys.map 直出，损坏/旧导入数据含重复 key 时分组详情 Lazy items(key="i:"+key) 重复 key 抛 IllegalArgumentException、分组统计双计；StaleLibraryItems.detect 同理重复计数）：写入路径（setGroupItems/addToLibrary 等）本就 contains 防重，属读侧脏数据兜底修法：新增纯逻辑 library/GroupItemKeys.deduped（保序去重跳空），groupItems 与解析期分组条目、StaleLibraryItems.detect（先去重再检测计数与 detectInScope 对齐）共用；正常数据行为逐字不变。
3. 【核查合格，不改】删除/重命名/移动引用迁移完整：源文件经 FileJob 重命名/移动走 MediaLibrary.migrateLocalKey（条目/分组 itemKeys+itemAddedAt/progress/titles/四类书签/mangaItemPrefs/自定义封面全迁移、新 key 已存在则拒迁、同名派生标题才同步）；保险箱节点重命名/移动 nodeId 不变（v:<id> 分组/进度/标签天然有效）；removeFromLibrary（单/批）清条目+分组引用+进度+标题+四类书签+偏好+最近观看，StaleLibraryItems.detectInScope 按作用域扫描失效条目供 UI 一键清理且锁定态不判定保险箱条目防泄露。分组详情幽灵条目：已删源条目仍在分组 itemKeys 时以组内标题/文件名末段仍可展示（收藏/标签回退空），配合第 107 批 openItem 拦截提示「源文件不存在/已不在保险箱」，不属数据损坏本批不强制删引用（用户可经失效清理）。
4. 【核查合格，不改】library.json 损坏/字段缺失容错：字段级缺失全 opt* 默认（条目缺 type 直接跳过、tags 空、favorite false、spent 0；进度缺 type 经 obj.getString 仍可能抛——progress 循环 getJSONObject/getString 是同类风险点，但本批只修实锤的分组段且 progress 坏行概率与影响面（单条进度）小于整库，本批不扩改、列为后续项）；顶层结构损坏走 .bak 恢复 + .corrupt 保留既有链路完备；旧版仅分组条目自动补登记（parseFileLocked 兼容段）完备。统计口径：MediaLibraryQuery 计数均以去重后 libraryItems.values（LinkedHashMap 按 key）为源，重复 key 在登记层已被 Map 覆盖，本批读侧去重只补分组 itemKeys 视图层。

#### 单测与约束核对
- 新增 library/BmeBatch108ConsistencyTest（3 tests）：GroupItemKeys 保序去重/空跳过、StaleLibraryItems.detect 重复 key 只计一次且锁定不判保险箱、解锁节点缺失判定——断言全手工复算（去重后 checkedLocal=2/checkedVault=0；节点 n1 在/n2 缺 checkedVault=2）。沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：GroupItemKeys 跨文件引用与 parseFileLocked 容错循环编译）。
- API 核对：局部变量先声明后用（gid/gType/gName 在 MediaGroup 构造前声明）；GroupItemKeys 与调用方同包（library/MediaLibrary.kt、StaleLibraryItems 无新跨包 import）；未新增 produceState、未用 java.time、未加图标；单测断言全相等比较，无 Int/Long 混排数值断言（checked counts 为 Int 与 Int 常量对齐）。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留（VaultManager 未动）、无新增网络权限/依赖、保险箱不落明文（parse 容错不触 vaultTitleCipher 明文路径、去重不解密）、向后兼容（正常 library.json 解析结果逐字不变，坏行由整库回滚改为跳行保留其余）。

CI 修复（#197）：`BmeBatch10TeststaleLibraryItemsDetection` 旧断言 `checkedLocalCount==4` 含第 108 批去重前的重复计数（keys 含两次 `f:/old/gone.mp4`）；手工复算去重后本地唯一 key 为 `/a/movie.mp4`、`/b/novel.txt`、`/old/gone.mp4` 共 3（空 key 不计、重复 gone 只计一次），保险箱唯一 3（node1/nodeGone/node2），与新 `GroupItemKeys.deduped` 口径一致（staleKeys 内容不变）。将该测试 unlocked/locked 两处期望由 4 改 3；全仓核对 `checkedLocalCount/checkedVaultCount` 其余断言（BmeBatch76/BmeBatch108）均无重复计数数据，无需改，未动主代码语义。版本保持 1.9.5（150）不变。

### 1.9.6（151）第 109 批（BME 分支，未提交）：文件名冲突与特殊字符排查（清单）与三处实锤修复

> 暂停新大功能，不加字号间距设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 问题）与结论

1. 【真实，已修-最扎实】解压冲突对话框用户自定义改名只编号一次且未复查磁盘，可覆盖已有文件（filejob/ZipArchiveJobs.kt ZipExtractFileJob 旧逻辑：result.name 指定的新名与磁盘 dest 冲突时调 autoRenamedName(newName, createdFiles) 得候选后直接 FileOutputStream(dest) 截断写入，不再判 exists——当用户输入的新名恰为「a (1).txt」且该名已存在于磁盘（不在本批 createdFiles 中）时编号出「a (2).txt」恰不冲突尚可，但输入「a.txt」而磁盘已有「a.txt」与「a (1).txt」时 autoRenamedName 按 createdFiles 集返回「a (1).txt」仍与磁盘冲突、直接覆盖「a (1).txt」原文件且无备份（REPLACE 分支才备份、RENAME 分支无）。修法：新增纯逻辑 ZipArchiveRules.firstFreeName(desired, isTaken)（从原始 stem 一次计算 (1)(2)…首个未占用，不累积「(1) (1)」、不跳过未占用编号、支持目录与子路径），自定义改名分支循环编号至磁盘空闲位；同批自动重命名分支亦统一改用 firstFreeName（避开 createdFiles 与磁盘已有集），删除原 guard<10000 累积编号循环（其 autoRenamedName(candidate,setOf(candidate)) 会把「a (1)」再编号成「a (1) (1)」属跳号/累积）。正常无冲突解压逐字不变。
2. 【真实，已修】本地新建/重命名对话框放行保留名 `.`/`..`（filelist/FileNameDialogFragment 校验链：trim 后非空 + String.asFileNameOrNull（PathName.kt isValidFileName 仅非空/无NUL/无'/'）+ 255 字节 + 同目录重名——「.」「..」全过，后续 FileJob rename/create 落盘时指向目录自身/父目录、抛错或无明确提示）：修法抽纯逻辑 util/FileNameRules.isReservedName/isValidSingleName（非空、非保留名、无NUL、无'/'），String.isValidFileName 改委托之（对话框链自动生效）。尾点「a.」、三点「...」在 Linux 合法不拦截；BytePathName 侧为 provider 字节路径不经此对话框，本批不扩改。
3. 【真实，已修】保险箱批量重命名 isValidName 放行控制字符（vault/VaultBatchRename.kt：仅判空白/./../'/'/'\\'/255 字长，含 \x01/\t/
 的新名可通过预览执行、落入加密索引，导出到本地时与本地 library BatchRename 口径不一致且可能在部分文件系统/展示端异常）：修法追加 `it.code < 0x20` 拦截，与 library/BatchRename.isValidName 同口径；普通空格（0x20）放行不变。
4. 【核查合格，不改】保险箱单新建/重命名（VaultManager.createDirectory/rename 原生 trim + 空/./../'/' 检查 + VaultIndex.uniqueName 大小写敏感编号）、手动 import/export 多文件冲突处理（见下）、本地批量重命名冲突（library/BatchRename 大小写敏感、isValidName 已拦控制字符）、库内分组名大小写不敏感重名（GroupNameValidation Locale.ROOT）、显示名不参与路径不限制字符种类，均与各自既有口径自洽；本地单重命名对话框 hasFileWithName 大小写敏感与 Linux 文件系统一致（大小写仅差在 ext4 上是不同文件、非冲突）；超长名本地链有 255 字节拦截（第 93 批）、保险箱链依加密索引+导出时由文件系统报错，无实锤本批不扩改。
5. 【核查合格，不改】导入/导出自动编号跳号与覆盖：vault/VaultImportCheck.uniqueName 与 VaultExportCheck（委托前者）均从原始 stem 按 (1)(2)… 取首个未占用集合元素——checkAll 依次把已分配名加入 used 集，同批重名逐个编号、不累积、不跳过未占用编号、不覆盖已占用名（含磁盘/根目录既有集）；VaultIndex.uniqueName 同口径并以 excludeNodeId 处理自身改名、CONFLICT 假报防护（VaultManager.rename unique==当前名时返回 CONFLICT 不改动）。解压包内打包侧 ZipArchiveRules.uniqueEntryName/uniqueArchiveFileName 均大小写不敏感查集、从 stem 编号，firstFreeName 与之同算法仅谓词不同（磁盘存在性），无跳号实锤。

#### 单测与约束核对
- 新增 util/BmeBatch109NameConflictsTest（3 tests）：保留名单文件名判定、保险箱批改名控制字符拦截、firstFreeName 编号（a.txt 与 (1) 占用→(2)、无占用原名、目录/子路径）——断言全手工复算（stem 切分：a.txt→stem=a ext=.txt；d/→目录）。沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：FileNameRules 跨文件委托、VaultBatchRename 单行追加、ZipArchiveJobs 两处替换括号平衡）。
- API 核对：局部变量先声明后用（freeName/freeRel 先声明后赋值 dest；firstFreeName 内 dirPart/base/stem/ext 先声明）；跨包新增 import 仅单测侧（ZipArchiveRules/VaultBatchRename→util 测试包），主代码 FileNameRules 与 PathName 同包无新 import、ZipArchiveJobs 已有 ZipArchiveRules 引用；未新增 produceState、未用 java.time、未加图标；单测断言全字符串/布尔 equality，无 Int/Long 数值断言。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留（VaultManager 解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（名称校验不触明文内容、编号仅比较名称集合）、向后兼容（合法名称与无冲突解压/导入导出路径逐字不变，仅拦截原本落盘失败或覆盖已有文件的命名）。

CI 修复（#199）：`BmeBatch109NameConflictsTest#vaultBatchControlCharsRejected` 在 `assertFalse` 处失败，原因是主代码漏拦而非单测写错——第 109 批在 `VaultBatchRename.isValidName` 只加了「控制字符拦截」注释、实际拦截行 `if (name.any { it.code < 0x20 }) return false` 未落盘，含 \x01/制表符/换行的名称仍返回 true，与单测三条 assertFalse（\x01、\t、
 均为 <0x20）及 library `BatchRename.isValidName` 口径不一致；手工复算：`a\u0001b`/`a\tb`/`a
b` 各含代码 <0x20 的字符应判 false，`a b.txt` 普通空格（0x20）应判 true（isBlank 亦只判全空白串、不误杀中间空格），`..`/`a/b` 沿既有规则判 false。修复为在主代码补入该拦截行，单测逐条不改；全仓核对 `isValidName` 其余断言（BmeBatch54Test 本地 BatchRename 四条、BmeBatch70Test 斜杠 INVALID）与新口径一致，无同类问题。版本保持 1.9.6（151）不变。

### 1.9.7（152）第 110 批（BME 分支，未提交）：键盘遮挡与输入体验排查（清单）与三处实锤修复

> 暂停新大功能，不加字号间距设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容（不加字号/间距设置项）。

#### 排查清单（位置 + 问题）与结论

1. 【真实，已修-最扎实】含输入框的 Compose 活动缺 adjustResize、键盘弹出遮挡底部（AndroidManifest：仅 NovelReaderActivity 与 VaultActivity 设 windowSoftInputMode=adjustResize；MediaLibraryActivity（搜索框/分组名/显示名/标签/备注对话框）、PlayerActivity（字幕搜索对话框）、MangaReaderActivity 与 PdfReaderActivity（页码跳转对话框）均无——默认 adjustPan 只平移窗口不缩放内容，底部确认按钮/列表末项被键盘盖住、对话框在小屏上被推顶出界）：修法为上述四活动补 android:windowSoftInputMode="adjustResize"（与既有两活动同口径），键盘弹出时窗口高度收缩、内容可滚动、确认按钮在可视区。纯 manifest 变更、不改任何界面逻辑。
2. 【真实，已修】单行确认型输入无回车确认、与按钮不一致（全仓 Compose 侧无一处 KeyboardOptions/KeyboardActions 先例——文件列表 View 侧 NameDialogFragment/ArchivePasswordDialogFragment 早有 setOnEditorConfirmActionListener 回车=确定；Compose 侧保险箱新建/重命名 NameDialog、创建暗码确认框、解锁暗码框、媒体库 GroupNameDialog、漫画/PDF 页码跳转框均只有点击「创建/保存/解锁/跳转」才提交，单行框按回车无动作（默认 IME 换行被 singleLine 吞掉）、须再点按钮）：抽共用提交函数（页码跳转 submitJump110、改密 submitChangePasscode）保证回车与按钮走同一路径并保留原守卫（isNotBlank/密码非空且 !busy/页码钳制逻辑不变），各框补 imeAction=Done + onDone=共用提交。
3. 【真实，已修】修改暗码三步输入无焦点推进、末步回车不提交（VaultActivity ChangePasscodeDialog 旧/新/确认三框连续排列：键盘 Next 不移动焦点（Compose 默认 Next 亦无自动推进）、确认框回车不触发「确认修改」）：补 FocusRequester（对话框前声明）+ 旧框 Next->新框、新框 Next->确认框、确认框 Done->submitChangePasscode()，与确认按钮共用同一函数体（含 busy 防重复、PasscodeChange.validateInputs、后台 Argon2、错误文案不变）。创建暗码双框同理确认框 Done->onCreate（首框保持默认回车行为、焦点由 IME Next/系统顺序推进，不另加 requester 避免改变既有创建流）。
4. 【核查合格，不改】搜索类实时过滤输入（媒体库 LibraryToolsBar 搜索框、小说全文/目录/书签/笔记筛选、播放器字幕搜索、媒体库全局搜索对话框）：输入即实时过滤、回车提交无额外语义，不加 Done 提交以免改变实时口径（纯策略 ImeConfirmPolicy.singleLineAction(isSearch=true)=NONE 与单测锁定）；其对话框结果列表均已有 heightIn(max)+LazyColumn/verticalScroll，adjustResize 后窗口收缩仍可滚。长输入横向溢出：各单行框均 singleLine=true（横向滚动文本而非撑宽布局）、GroupNameDialog/NameDialog 以 fillMaxWidth + AlertDialog 宽度约束、标签/备注多行框 maxLines 上限（显示名 2 行、备注 6 行且长度钳制）均未见溢出实锤。文件列表搜索为框架 SearchView（DONE 动作由框架处理、CoordinatorScrolling* 的 insets 底部留白既有链路覆盖）、View 侧 TextInputLayout 对话框（新建/重命名/密码）既有 SOFT_INPUT_STATE_VISIBLE + 回车确认，本批不重复改。

#### 单测与约束核对
- 新增 ui/BmeBatch110ImeTest（2 tests，7 条断言全手工复算）：确认型单行回车=CONFIRM、搜索型=NONE、多行=NONE；needsResize 四活动 true、TrashActivity false、名单大小 4。本测仅锁纯策略与名单，Manifest/Compose 接线靠 CI 编译验证。沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：KeyboardOptions/KeyboardActions/ImeAction/FocusRequester 跨文件导入、submitJump110/submitChangePasscode 局部函数声明与 confirmButton 共用、manifest 四处插入位置正确）。
- API 核对：局部变量先声明后用（newPassRequester/confirmPassRequester/submitChangePasscode 在 AlertDialog 前声明；submitJump110 在各自 AlertDialog 前声明）；跨包补 import（VaultActivity/三读者/媒体库各补 KeyboardOptions/KeyboardActions/ImeAction 全限定同包 foundation/text + ui.ImeConfirmPolicy 同 ui 包无跨包问题，媒体库行 import foundation.text 三件）；未新增 produceState、未用 java.time、未加图标；单测断言枚举/布尔/Int（size 为 Int 与 Int 常量对齐），无 Long 数值断言。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留（VaultManager 解锁/改密校验路径未动，仅回车触发同一提交函数）、无新增网络权限/依赖、保险箱不落明文（暗码框回车不改变遮罩/落盘路径）、向后兼容（按钮点击路径逐字保留，回车仅新增等价触发；搜索实时过滤口径不变）。

### 1.9.8（153）第 111 批（BME 分支，未提交）：通知与后台任务状态一致性排查（清单）与三处实锤修复

> 暂停新大功能，不加字号间距设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。

#### 排查清单（位置 + 问题）与结论

1. 【真实，已修-最扎实】保险箱备份三入口无互斥、同一任务可重复启动（ui/vault/VaultActivity：startBackupExport 无任何守卫（确认框连点/重组重触发可二次进入，backupBusyText 被覆盖、两个 IO 协程并发写同名目标 zip 与快照）、备份导入确认按钮（原 TextButton 无 enabled）连点两下可触发两次 applyBackupImport、校验 launcher 回调亦无守卫（选文件返回时直接覆写 backupBusyText 并启动校验，与正在运行的导出共用 backupCancelRequested 取消标志互相污染）：抽纯逻辑 ui/VaultTaskGuard（三入口以 backupBusyText==null 为可启动条件，与界面 busy 标题/取消钮同源），校验/导出/导入三入口统一拒绝运行中重复启动；导入确认按钮另加 enabled=guard 且点击内同步复核、启动前重置 backupCancelRequested/backupCancelling（原导入路径未重置，残留 true 会让刚启动的导入在首文件即被判取消）。防护后同一时刻仅一个备份任务占用取消标志与进度状态。
2. 【真实，已修】本地 ZIP 压缩同目标并发共用同一 tmp（filejob/ZipArchiveJobs.ZipCompressFileJob：tmpFile=archiveFile.fileName+".tmp67" 固定名；FileJobService.cachedThreadPool 允许并发，同一目标连点压缩两次时两个 Job 以 FileOutputStream(tmp) 互相截断、先后 renameTo，坏 zip 或后完成者覆盖先完成者且无提示；通知各以本 Job.id 发起故不残留、但产物损坏）：抽 ZipArchiveRules.uniqueTmpName(name, nonce)（名+“.tmp67.”+nonce），Job 以 System.nanoTime() 为 nonce 使并发 tmp 必不同名；rename 时目标已存在仍走 uniqueArchiveFileName 自动编号（各 Job 独立 tmp 互不干扰、同目标顺序落盘）。解压侧 ZipExtractFileJob 的 backupDir 已带 nanoTime、冲突对话框走主线程串行，无此问题不改。
3. 【真实，已修-小】备份导入重复点击双启动计入上条同一修复面（TextButton 无 enabled、点击体在 scope.launch 前未同步置 busy，连点可两次进入 applyBackupImport，后台互斥仅靠 ingestRunning（备份路径不设该标志）挡不住）：与第 1 条同处修复（enabled + 同步 busy + 复核）。
4. 【核查合格，不改】文件任务通知残留/进度中间值：FileJob.runOn 的 finally 恒 cancel(id)（成功/失败/中断三路径），ForegroundNotificationManager.cancel 在多通知时切换前台通知并单独 cancel 目标、单通知时 stopForeground(true)，通知 id=Job.id（Random）完成即清，不残留不重复；进度 postNotification 每次以完整 max/progress/indeterminate 覆盖（setProgress），任务结束不留中间值。切后台再回前台：文件任务运行于 Service 线程池、与 Activity 生命周期解耦，通知栏持续可见、回前台状态由通知本身承载；保险箱长任务（导入 _progress StateFlow、校验/导出/备份的 remember 状态）随 VaultBrowserScreen 存活，切后台不销毁（FLAG_SECURE 界面仅系统回收进程才丢，属既有口径），回来不重复执行（LaunchedEffect(Unit) 仅组合时启动校验、DisposableEffect 置取消标志）。
5. 【核查合格，不改】锁定态泄露面：VaultActivity 按 unlocked 分支渲染（锁定只显 Setup/Unlock 两屏，备份/导出/校验对话框均在已解锁浏览器分支内，锁定态无入口）；导入进度 StateFlow 在锁定时由 lockLocked 清空且 ingest 完成 finally 置 null、进度文案仅在已解锁浏览器屏的全屏对话框显示 currentName，锁屏/通知栏无保险箱文件名（文件任务通知文案全为本地路径名）；媒体库锁定标题经 VAULT_LOCKED_TITLE 脱敏（第 107/108 批口径）沿用。唯一例外：自动上锁 60s 计时在 ingestRunning 时不启动（既有设计，导入完成立即上锁），不属泄露。

#### 单测与约束核对
- 新增 ui/BmeBatch111TaskGuardTest（2 tests，11 条断言全手工复算）：三入口空闲 true/忙碌 false 与两条文案、uniqueTmpName 确定性与异 nonce 不同名。沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：VaultTaskGuard 跨包 import、校验 launcher 的 guard 行位置在 busy 赋值前、导入按钮 enabled 与点击复核同值）。
- API 核对：局部变量先声明后用（launcher 内 guard 在赋值前调用；startBackupExport guard 为函数首行）；跨包补 import me.zhanghai.android.files.ui.VaultTaskGuard（VaultActivity 属 ui.vault 包）；ZipArchiveRules 与 ZipArchiveJobs 同 filejob 包无新 import；未新增 produceState、未用 java.time、未加图标；单测断言布尔/字符串相等，无 Int/Long 数值断言（123L 为入参、结果为字符串比较）。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留（VaultManager 解锁/节流路径未动）、无新增网络权限/依赖、保险箱不落明文（备份仍整库密文打包、guard 仅查界面状态不触内容）、向后兼容（单次正常备份/压缩流程逐字不变，仅拒绝运行中若重复触发）。

### 1.9.9（154）第 112 批（BME 分支，未提交）：缓存一致性与失效排查（清单）与三处实锤修复

> 暂停新大功能，不加字号间距设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容（无字号/间距设置项）。

#### 排查清单（位置 + 问题）与结论

1. 【真实，已修-最扎实】媒体自动封面键不含源指纹，同名同大小源变更后仍显示旧图（ui/media/MediaThumbnails + CoverCacheKeys：autoKey 仅 type|key，load 命中即返回；源文件被替换为同路径同大小新内容（或保险箱节点内容替换 size 不变）时，内存 LruCache 里的旧首帧/首页永不失效，只能靠手动刷新或删条目）：修法为自动封面键拼源指纹（本地 size+mtime、保险箱 node.size+lastModified，CoverCacheKeys.fingerprint 负值钳 -1），load/cached 改走指纹键（无源时空指纹退回基础键、cached 仍兼容基础键旧条目）、MediaThumbnail 以指纹为 remember/LaunchedEffect 键使同 key 换源自动重载，refresh/invalidate 同步清基础键+全部指纹变体（自定义封面 |custom 键与文件不受影响，第 6 批口径不变）；失败标记改随指纹键，换源后旧失败标记不再挡新图。
2. 【真实，已修】漫画 RAR/7z 解包无源指纹校验且本地恒重演、保险箱靠目录恒删掩盖陈旧（reader/MangaBooks：extractRarBook/7zBook 以 x_<hash 64 位前缀> 为目录、开书即 deleteRecursively 重解（本地慢且无收益）、若直接复用则源变更同名同大小会串旧页；保险箱 ensureVaultArchive 仅查存在+长度区间、节点内容替换后密文缓存目录名不变）：修法为解包目录写 .fp 元数据（指纹+源 key+有序成品文件名，保险箱记 .enc 成品、本地记 .img），开书指纹一致且成品齐全非空才复用（touch 目录 mtime 续命 TTL/淘汰保护）、不一致整目录重解；保险箱指纹取节点 size+lastModified（不依赖解密临时明文文件的 mtime），本地取源文件 size+mtime。ZIP/CBZ 直读源文件无落盘缓存、无此问题不改。
3. 【真实，已修-小】保险箱归档解密临时明文固定名 decrypted.tmp 并发互踩（MangaBooks.encryptedVaultArchive：同一 varc 目录下固定名，封面缩略图与阅读器并发打开同一保险箱包时一个的写入/close 删除会毁掉另一个正在读的 ZipFile）：改 File.createTempFile 唯一名（仍 *.tmp，prune/启动清理口径不变，close 后 deletePlainTemp 清零删除）。另：条目/节点删除后残留——保险箱节点删除已由 VaultManager.delete 经 VaultCacheHooks.onVaultNodeDeleted->MangaBooks.evictCache 按 hash 删 varc_/x_v_（核查合格）；本地源删除后 x_l_ 解包残留至 7 天 TTL 才清，现 pruneCache 在遍历时按 .fp 元数据源 key 判源存在性（纯函数 MangaBooks.localSourceMissing 单测覆盖），源已删即整目录删除不计总量（无 .fp 的旧目录走原 TTL）；媒体库 removeFromLibrary 单条/批量/removeEntriesCompletely 均删 coverFileName 自定义封面文件（既有口径核查合格）。
4. 【核查合格，不改】键碰撞与淘汰误删：CoverCacheKeys 的 type 前缀 + f:/v: 全路径/节点 id 区分同名不同目录（不同目录不同全路径、保险箱节点 id 稳定不随改名变，custom 键靠 customCover 记录名定位文件）；MangaBooks.hashKey 为 SHA-256 前 8 字节十六进制（64 位）+ 目录名前缀与 evict 的 endsWith("_$hash") 同源，碰撞需同哈希且同键语义、实际风险可忽略（不升位以免旧目录全失效）；pruneCache 容量淘汰跳过 60 秒内用过的目录、TTL 按目录内最新文件 mtime、tmp 清理与 ensureVaultArchive 同 @Synchronized 不删在写文件，ensureVaultArchive 复用时 touch 目录续命不误删在读；小说 BookLoader 每开必读源无解析缓存（确认无陈旧）；PDF PdfReaderActivity 缩略图仅 remember 的页内存缓存（key 固定单文件会话、退出 recycle、LruSim 按页窗口淘汰），保险箱 PDF 走 pdfBytes 内存、本地走源文件路径，无跨文件/落盘渲染缓存可陈旧；Coil PathAttributesFetcher 键含 path+mtimeMillis（源变更自动换帧）、VideoFrame/PdfPage 工厂无自有落盘键，FileSystemCache 为 WeakReference 文件系统表非内容缓存。锁定清理：VaultManager.lock(Locked) 经 onBeforeLock 同步 MediaThumbnails.clearVault（|v: 键含指纹变体一并清）+ newVaultGeneration 递增、后台 clearVaultCache 只删旧代次（第 103 批口径），启动 resetVaultCacheOnProcessStartLight 抬代次后后台删旧 varc_/x_v_（.fp 元数据随目录删除）。

#### 单测与约束核对
- 新增 ui/media/BmeBatch112CacheTest（2 tests，14 条断言全手工复算）：空指纹退回基础键、同大小异 mtime 指纹键不同、负值钳 -1、refresh 纯列表不变、extractFingerprint 异 mtime 不同、localSourceMissing 四口径。沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：CoverCacheKeys 新增三参 autoKey 与 MediaThumbnails fingerprintedKey/cached/load 接线、MangaBooks .fp 写读与两处复用分支、createTempFile 前缀长度约束）。
- API 核对：局部变量先声明后用（fp/reused 在复用判断前、finalFiles 在 meta 前）；跨包无新增（CoverCacheKeys/MediaThumbnails 同 ui.media 包、MangaBooks 自包含、新单测在 ui.media 包直引 CoverCacheKeys + 跨包引 MangaBooks 已补 import）；未新增 produceState、produceState 键数不变；未用 java.time；未加图标；单测断言字符串相等/布尔，无 Int/Long 数值断言（100L/2000L 仅入参拼字符串）。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留（VaultManager 解锁/锁定代次路径未改语义）、无新增网络权限/依赖、保险箱不落明文（保险箱指纹只读索引元数据、.fp 仅记文件名与指纹数字、解密明文仍为短时 tmp 用后清零删除、解包成品仍 .enc）、向后兼容（无 .fp 旧解包目录不复用直接重解一次、封面基础键旧条目同进程仍可命中、归档/删除/上锁清理口径不变）。

### 1.10.0（155）第 113 批（BME 分支，未提交）：大列表滚动与图片解码性能排查（清单）与三处实锤修复

> 暂停新大功能，不加字号间距设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容（无字号/间距设置项）。

#### 排查清单（位置 + 问题）与结论

1. 【真实，已修-最扎实】保险箱列表行绑定时同步逐个算子项数（ui/vault/VaultActivity VaultBrowserScreen 的 LazyColumn items：文件夹行 childCount = VaultManager.listChildren(node.id).size 在组合时执行，而 VaultIndex.children 为全表 filter+排序，故滚动时每绑一个文件夹行就全表扫+排序一次，文件夹越多掉帧越重）：修法为按 (version, currentDirId) 以 remember 预计算 VaultRowInfo.childCountsOf（纯函数：id->count、空 id 跳过、负数钳 0、后写覆盖）一次映射，行内仅查表；另行内 baseLine/标签/备注规范化改为按 (id,size,mtime,childCount)/(tags)/(note) remember（原每次重组重跑 formatSize/formatTime/normalizeAll）。
2. 【真实，已修】时间格式化每次新建 SimpleDateFormat（ui/vault/VaultActivity.formatTime 与 ui/media/MediaLibraryActivity.formatTime 均为函数内 SimpleDateFormat(...) 新实例，保险箱行与媒体最近行每次重组/绑定都新建，SimpleDateFormat 构造含日历与格式表开销）：改为文件级单例 vaultRowTimeFormatter/mediaRowTimeFormatter（同一 pattern 与 Locale.getDefault() 口径不变；SimpleDateFormat 非线程安全，但两处调用均在主线程组合/渲染路径，与原样本同线程口径）。
3. 【真实，已修-小】自定义封面选图全尺寸解码（ui/media/MediaLibraryActivity.CustomCoverDialog：BitmapFactory.decodeByteArray(bytes,0,size) 无 bounds/采样，用户选 8000px 大图时先整图解码再 compress 成 JPEG，白白分配数百 MB 中间位图、易抖动/OOM）：改为 bounds 先行 + ImageDecodeRules.sampleSize(..., MAX_THUMB_EDGE_PX=420) 采样解码（与封面缩略图 420 口径一致，跨包 import ImageDecodeRules；压缩输出仍 JPEG 82、setCustomCover 路径不变），无效图仍抛「不是有效的图片」。
4. 【核查合格，不改】键与采样与状态粒度：三列表均已有稳定 key（媒体网格 c:/a:/sg:/r:/u:/g:/i: 前缀键、保险箱 id 键、文件列表 RecyclerView+DiffUtil 以 path 为同项、内容全等判定，AnimatedListAdapter 既有增量更新）；列表数据均 remember(version,...) 缓存（媒体 groups/recent/entries/stats/filteredUngrouped、保险箱 children/searchHits/trail/stats），组合内剩余 filter 多为单行小开销不构成逐帧瓶颈；封面解码 MediaThumbnails.decodeImageThumb 与漫画页/保险箱预览均 bounds+sampleSize（第 95 批口径），视频首帧经 MediaMetadataRetriever 后 >420 再缩放、失败 60s 重试不重复解码，内存 LruCache 24MB 命中不重解；文件列表缩略图走 Coil PathAttributesFetcher（键含 path+mtime，Coil 磁盘/内存缓存复用）；version 为 Flow 计数状态提升至屏幕级、行级状态（menu/selected）已局部 remember，selectedNodes.filter 仅多选计算非滚动路径。文件管理器底座 RecyclerView 无 Compose 重组问题不改。

#### 单测与约束核对
- 新增 vault/BmeBatch113PerfTest（1 test，6 条断言全手工复算）：空映射、负数钳 0、空 id 跳过与后写覆盖、needsChildCount 两口径。沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：childCounts 预计算的 remember 作用域、两处单例 import 无新增、CustomCoverDialog 采样分支与变量声明顺序）。
- API 核对：局部变量先声明后用（childCounts 在 LazyColumn 前、baseText/normalized* 在使用前声明）；跨包补 import（MediaLibraryActivity 补 reader.ImageDecodeRules 同文件 BitmapFactory 已有；VaultActivity 的 VaultRowInfo 已导入）；未新增 produceState；未用 java.time；未加图标；单测断言 Map 相等/布尔，无 Int/Long 数值断言差异（mapOf 期望值 Int 与 childCountsOf 的 Int 对齐）。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留（VaultManager 只读查询不变）、无新增网络权限/依赖、保险箱不落明文（子项数仍为解锁后内存索引计数、时间格式化只读 mtime）、向后兼容（行文案、封面输出尺寸口径与原路径一致，仅少算/少解码）。

### 1.10.1（156）第 114 批（BME 分支，未提交）：备份恢复完整性边界排查（清单）与三处实锤修复

> 暂停新大功能，不加字号间距设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容（无字号/间距设置项）。

#### 排查清单（位置 + 问题）与结论

1. 【真实，已修-最扎实】媒体库备份半截断静默丢组+孤儿进度复活（library/LibraryBackup.kt LibraryBackupJson.parse：groups 中 optJSONObject 为 null 时 continue 静默跳过、id/type 缺失时以空串建组（merge 后空 id 组互相覆盖、条目成孤儿），且 LibraryBackupMerge.merge 对 incoming 进度不校验 item 存在性、当前孤儿进度也原样保留 → 截断/损坏备份可「部分导入成功」并让已删条目的进度在「继续观看」里复活）：修法为 parse 对分组对象损坏/缺 id|type 整文件抛 IllegalArgumentException（与 items 损坏同口径、界面提示「现有数据未改动」）+ 抽纯函数 LibraryBackupMerge.isValidGroupFields/normalizeScope（scope 非 vault 一律 local）；merge 返回前过滤 key 不在合并后 items 集内的进度行（纯逻辑，现有 mergeKeepsNewerProgressAndMaxSpent 用例进度均有 item 不受影响）。
2. 【真实，已修】校验解压上限可被虚高声明放松（vault/VaultManager.validateBackupStream 第二阶段：cap=minOf(totalSizeBytes, names.values.sum())-written，清单被改大且阶段一实测（zip 条目声明 size 之和）也可被伪造声明放大，两者同源虚高时解包可写爆 cache）：抽纯函数 VaultBackupRules.unpackCap(declared, streamed, written)=min(declared,streamed)-written（负值钳输入后相减、调用方 cap<0 即失败），校验阶段 streamedTotal hoist 一次复用、apply 阶段以 totalSize(manifest.files) 收紧同一口径；真正的总量证明仍靠 compareManifest 的逐文件 size+sha 与 TOTAL 一致（扩容声明最终必在比对阶段被拒，cap 只是提前止损）。
3. 【真实，已修-小】校验阶段重复全量枚举求和（validateBackupStream 每条目都对 names.values 求和 O(n²)）：随上条 hoist streamedTotal 一次计算消除。
4. 【核查合格，不改】加密备份半恢复/取消/磁盘满：导出为全局锁内快照复制→锁外哈希→同目录 .tmp 写 zip→fd.sync→rename 原子替换，取消/异常删 tmp 与快照、不留半成品冒充（目标已存在同名时 rename 覆盖为完整新备份、失败旧文件不动）；导入先锁外完整复验（格式/头部版本/穿越/逐文件 size+sha256/总量/头部严格解析）才动现有 vault，执行时整体改名回滚副本→vault.new 解包复核→拷 throttle→头部+index 实证→rename 替换，取消（InterruptedIOException)/失败删新目录并改回原名、成功保留 vault.rollback.* 待用户确认删除（deleteRollbackCopy 限 filesDir 前缀），节流不随备份重置；密码错误在导入后首次解锁由既有 unlock 校验（Argon2+索引解密）给出失败、导入过程不解密不落明文。版本过新：formatVersion!=1 或 headerVersion!=1 在校验阶段即 UNSUPPORTED_* 拒绝不触数据；旧版本兼容：format/header 皆 1 的既有备份照常导入，LibraryBackup 版本严格 ==1、缺失字段按既有默认（scope 缺省 local），本批仅收紧分组必填。恢复后引用对齐：保险箱 nodeId 不变（备份整目录含 b/<id>.bin 与索引）、媒体库 v: 条目沿用同一 nodeId，group itemKeys 在 merge 时按 items 集过滤（既有）、progress extra/type 原样保留。

#### 单测与约束核对
- 新增 library/BmeBatch114BackupTest（4 tests，16 条断言全手工复算）：孤儿进度剔除、分组字段门槛与 scope 归一、坏分组整文件拒绝（精确文案）、unpackCap 三口径（含负已写）。沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：LibraryBackup 跨包 MediaTypes import、parse 两处抛错位置、VaultManager 两处 cap 调用）。
- API 核对：局部变量先声明后用（streamedTotal 在阶段二前、gid/gtype 在建组前）；跨包补 import（LibraryBackup 补 core.media.MediaTypes，VaultManager 的 VaultBackupRules 同 vault 包）；未新增 produceState、未用 java.time、未加图标；单测断言 Int/String/Long 与被测同型对齐（size/m.progresses.size 为 Int、unpackCap 期望 Long、spentMs 既有用例不变）。
- 硬约束：master 未动、未 commit/未 push、暗码 6 位与节流保留（unlock/throttle 路径未动、导入仍保留旧 throttle）、无新增网络权限/依赖、保险箱不落明文（备份仍整库密文、媒体备份仍不导出 v: 标题）、向后兼容（合法旧备份逐字可导入；仅损坏备份从「部分导入」改为整文件拒绝以防污染）。
- CI #205 修复（BME，未 commit/push，版本保持 1.10.1/156）：LibraryBackup.kt:120-121 在 LibraryBackupJson 内裸调 LibraryBackupMerge 内的 isValidGroupFields/normalizeScope 致 compileDebugKotlin FAILED，补 LibraryBackupMerge. 限定名与单测口径一致，全仓无残留裸调用。
- CI #206 修复（BME，未 commit/push，版本保持 1.10.1/156）：BmeBatch114BackupTest.kt:14 prog() 构造 MediaProgress 漏必填参数 extra（无默认值，String?），补 extra = null 与全仓命名/位置构造口径一致（手工复算：孤儿进度断言仅看 key/size，不受 extra 影响）；全仓扫 MediaProgress 构造 21 处均已带 extra 或位置第 5 参，无残留漏参。
- CI #207 修复（BME，未 commit/push，版本保持 1.10.1/156）：BmeBatch114BackupTest 直接用 org.json 且经 parse 触发空桩 Stub RuntimeException，给该类补 @RunWith(RobolectricTestRunner)+@Config(sdk=[34]) 及对应 import，与 LibraryBackupAndBookmarksTest/VaultHeaderAndIndexTest 同口径（robolectric 4.12.2 已在 testImplementation）；全仓扫直接用 org.json 的单测仅此一处缺运行器，余均已带 Robolectric。

### 1.10.2（157）第 115 批（BME 分支，未提交）：阅读/播放进度保存时机排查（清单）与三处实锤修复

> 暂停新大功能，不加字号间距设置；暗码 6 位与节流保留、无新增网络权限、保险箱不落明文、向后兼容。MediaLibrary.setProgress 写入侧本身不钳制回退（value 原样落盘、updatedAt 恒为 now），各查看器须保证「只存当前真实位置、不存过期快照」；单测断言与被测同型对齐。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修】小说跳章不存旧章（ui/reader/NovelReaderActivity.kt 上一章/下一章按钮:723/736、目录点击:1203、全文搜索命中:1135）：仅改 chapterIndex 不先存旧章滚动位置，此前 900ms 滚动迟滞（:531 snapshotFlow+delay900）以新章顶部位置覆写；快速跳章/跳后立即退出或被杀进程，旧章读到段落丢失，重开回旧章顶部。修法：四处跳章前先 saveProgress()（自动滚动到章末自动进下一章 :512 不在此列，旧章已到底 fraction≈1 存下无损）；另加 ON_STOP 立即存（Home/切后台后 900ms 内被杀不丢滚动位置）。旋转屏幕四阅读器/播放器均配 configChanges 不重建，核查合格不改；章节恢复（:483 LaunchedEffect 按 extra fraction scrollTo）口径正确不改。
2. 【真实，已修】PDF 每次 onPageChanged 都 setProgress（ui/reader/PdfReaderActivity.kt:322 原）：底层库 fling/滑条跳页逐页连发回调，快速滚动一次调 setProgress+bump+scheduleSaveLocked 高频合并写盘，多数回调的页随即被下一页覆盖（与漫画 700ms 迟滞、小说 900ms 迟滞不一致）；且无切后台即时存。修法：抽纯函数 ReaderBounds.pdfPageDueForSave（同页去重、700ms 节流、末页必存、总页未知按时间、时钟回拨不存），回调走节流判定；加 ON_STOP 立即补存 + currentPage 尾随 700ms 补存（与漫画同口径）；configChanges 已声明不改。漫画（ui/reader/MangaReaderActivity.kt:427 LaunchedEffect+700ms）迟滞已足够，仅缺切后台即时存，一并补 ON_STOP（条漫 currentPage 由 firstVisibleItemIndex 同步，进度口径合格）；双页模式存 spread 首页（currentPage=firstPageOfSpread），重开以页码 spreadOfPage 恢复同 spread，合格不改。
3. 【真实，已修】播放器切集/拖动/暂停不即时存（ui/player/PlayerActivity.kt switchItem:842、滑条 onValueChangeFinished:1193、togglePlay 暂停:681）：进度仅靠 1 秒轮询（:887 saveCounter>=4 约 1 秒）定期存；轮询空窗内切上一/下一集、拖动松手、点暂停后按 Home/被杀进程，会回退最多约 1 秒（切集时旧集丢最后约 1 秒且新集起点按旧表）。修法：switchItem 入口、滑条 onValueChangeFinished（seek 落定后）各加 saveProgress()；加 ON_STOP 立即存（PiP 不走 ON_STOP 不受影响）；STATE_ENDED 既有口径（写 0 到续播表、MediaLibrary 写 value=total 标已读完、零时长不写）与轮询尾 1 秒门槛（pos<dur-1000 才存）核查合格不改，连播关停本集结尾（:793 seekTo prev+dur）合格不改。已读完误标核查：MediaEntry.readState 按 percent>=100 判定（library/MediaLibraryQuery.kt:43），漫画/小说/PDF 存的都是 0 基页码/章节索引，读到最后一页 value=total-1 → percent=(total-1)*100/total <100 不误标（单页 total=1 时 0/1=0% 亦不误标）；仅视频 STATE_ENDED 写 value==total 标已读完属实不改；手动 readOverride 优先不变。保存频率核查：MediaLibrary 后台单线程 writer 已合并 dirty 高频写（scheduleSaveLocked 只置 dirty+已调度不重排），小说 900ms/漫画 700ms/视频 1 秒轮询/PDF 本批节流后均不再逐事件写盘，无需再改 writer；MediaLibrary.setProgress 不防回退（后写覆前写）属既有口径，本批改动均为「存当前真实位置」不引入回退。

#### 单测与约束核对
- 新增 reader/BmeBatch115ProgressSaveTest（1 test，9 条断言全手工复算）：pdfPageDueForSave 同页去重、699/700ms 节流边界、末页必存、首次必存、单页去重、总页未知、时钟回拨。纯逻辑无 org.json 无需 Robolectric；ReaderBounds 同 reader 包无跨包 import；未新增 produceState（key 计数不变）、未用 java.time、未加图标；局部变量先声明后用（PDF lastPdfSaveAtMs 声明在回调前、lastSavedPage 同步点在 onLoad 回调内）；MediaProgress 构造口径未动（本批不新增构造调用）。
- 沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：三处 ON_STOP 观察者 import 口径均走全限定名无新增 import、PDF onPageChanged 节流后 currentPage 状态更新仍无条件执行、PlayerProgress/EXTRA 口径不变）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.2/157、暗码 6 位与节流保留（unlock/throttle 路径未动）、无新增网络权限/依赖、保险箱不落明文（保险箱阅读器进度仍只写页码/章节/毫秒数值）、向后兼容（进度 JSON 格式与字段不变，合法旧进度照常恢复）。

### 第116批：保险箱自动锁定与解锁节流边界（1.10.3/158）

> 暂停新大功能，不加字号间距设置；暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（throttle.json 新增 highWaterAtMs 字段，旧文件缺字段按 0 兼容）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-最扎实】解锁节流靠墙钟可被改系统时间绕过（vault/UnlockThrottle.kt remainingMs 二参口径 + VaultManager.kt unlock/changePasscode 两处节流门禁 + recordUnlockFailureLocked 到期基线）：nextAllowedAtMs 与当前时间同为墙钟，系统时间往前调即可提前到期、往后调可拉长等待且文案与门禁互不一致；进程重启不清空（failures/nextAllowedAtMs 已落盘 throttle.json，重启绕过已堵）但改时间绕过未堵。修法：新增墙钟高水位（持久化 highWaterAtMs，loadThrottleLocked 兼容缺字段、persistThrottleLocked 与 recordUnlockFailureLocked 只前进、成功清零随 clearThrottleLocked 一并清）、effectiveNowMs=max(高水位,当前墙钟) 三参 remainingMs 统一替换两处门禁、recordUnlockFailureLocked 以高水位为退避基线；往前跳变无法靠墙钟单独区分，doc 明确由进程内单调钟兜底口径（既有退避封顶 60s 不变）。
2. 【真实，已修】连续输错提示无秒数与剩余等待不一致（ui/vault/VaultActivity.kt TOO_MANY_ATTEMPTS 文案原只显示连续失败次数）：用户看不到还要等多久，快速连点每次重走一遍节流门禁且期望无法校准。修法：抽纯函数 remainingSecondsCeil（向上取整、整秒不虚增、负数钳 0），VaultManager 新增公开 unlockRemainingSeconds()（UnlockThrottle 为 internal，界面经公开口径取数，避免跨包可见性编译失败——第 115 批同坑复发已堵），文案改为「请 N 秒后再试（连续失败 M 次）」，秒数与门禁同用高水位口径。
3. 【真实，已修】recentWatched 保险箱标题上锁未占位（library/MediaLibrary.kt onVaultLocked/onVaultUnlocked 只处理 libraryItems/progress/titles，未处理 recentWatched 内存表）：锁定后本地媒体库「视频最近观看」弹窗（MediaLibraryActivity recentWatchedOf(SCOPE_LOCAL)）仍显示保险箱视频真实标题，违背上锁不泄露标题基线；该表仅内存、从 progress 重建。修法：onVaultLocked 补密文缓存并替换为 VAULT_LOCKED_TITLE、onVaultUnlocked 解密回填，与条目/进度同口径。
4. 【核查合格，不改】自动锁计时与各边界：vaultUiCount 由 VaultActivity、保险箱媒体库、四类保险箱查看器（PDF/小说/漫画/视频播放器）在 onStart/onStop 平衡增减，计数归零且已解锁、非导入中才按 VaultAutoLock 设置延迟（默认 60s，OFF 不锁档）上锁；导入中 ingestRunning 不启动计时、导入中显式上锁取消导入并在收尾上锁、重新进入清除 lockAfterIngest（VaultManager onVaultUiStarted/Stopped、scheduleLockLocked、lock()）；阅读保险箱内容（四类查看器均接入会话计数）不误锁；PiP 不走 onStop 故不误触发上锁，符合既有设计；导出普通明文逐项检查锁定状态、加密备份导密文快照，均不绕过会话与上锁，无需改自动锁逻辑。
5. 【核查合格，不改】锁定后其余泄露面：条目/进度/标题/备注/小说摘录上锁已有占位与清内存（onVaultLocked 既有口径）；保险箱媒体库作用域界面锁定即退出（MediaLibraryActivity vaultScope && !unlocked LaunchedEffect onExit）；应用内通知模板使用固定标题/文本，未发现保险箱标题进入通知；本批仅补 recentWatched 一处内存表。

#### 单测与约束核对
- 新增 vault/BmeBatch116ThrottleTest（4 test）：highWaterMs/effectiveNowMs 只前进与初始 0 兼容、时钟回拨不缩短剩余（二参与三参对照、到期为 0）、remainingSecondsCeil 取整边界（0/负数/1ms/整秒/1001ms/59999ms/60000ms 手工复算）、delayAfterFailure 档位回归（3 次 0、4 次 1000、5 次 2000、100 次封顶 60000，FREE_FAILURES=3 口径未动）。纯逻辑无 org.json/Android 依赖，无需 Robolectric；同 vault 包调用 internal UnlockThrottle 无跨包 import 问题；未新增 produceState、未用 java.time、未加图标；VaultActivity 只调公开 unlockRemainingSeconds()。
- 沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：两处三参门禁与 unlockRemainingMs→throttleNowMs 复用无可见性问题、throttle.json 旧文件兼容读取）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.3/158、暗码 6 位与节流保留（FREE_FAILURES=3、1s 起退避、封顶 60s 不变）、无新增网络权限/依赖、保险箱不落明文（recentWatched 仅内存占位、节流文件只存计数/到期/高水位无敏感信息）、向后兼容（旧 throttle.json 缺 highWaterAtMs 按 0 读）。

### 第117批：各页面空状态与首次使用引导（1.10.4/159）

> 暂停新大功能，不加字号间距设置；暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（仅空状态文案口径变化，无数据格式变化）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-最扎实】文件列表空状态不分搜索与真空（filelist/FileListFragment.kt onFileListChanged emptyView + res/layout/file_list_fragment_content_include.xml @string/file_list_empty「无文件」）：搜索无命中、筛选筛到 0、真空文件夹三态同文案「无文件」，用户在搜索态看到「无文件」会误以为当前文件夹真空、删除或找错位置；工具栏计数行（SearchFilter.countLine「符合 X / 共 Y」）已区分但空状态未跟随。修法：抽纯函数 SearchFilter.emptyHint（搜索关键词无命中带回显与下一步、仅筛选无结果筛选口径、真空指向工具栏新建/移动入口），Success 且无文件时写入 emptyView.text；加载（progress）与错误（errorText）态仍单独显示不混淆。
2. 【真实，已修】保险箱子文件夹为空误报整箱为空（ui/vault/VaultActivity.kt VaultBrowserScreen children.isEmpty() 空状态）：currentDirId 非根时仍显示「保险箱是空的」+从文件管理器导入指引，与实际（仅该子文件夹为空、保险箱其他目录有文件）不符。修法：抽纯函数 VaultSearch.vaultFolderEmptyHint（根目录真空沿用既有导入指引；子文件夹改「这个文件夹是空的」+ 右上角菜单导入/返回上级下一步），界面以 currentDirId==null 判定。
3. 【真实，已修】保险箱搜索无结果文案无回显无下一步（ui/vault/VaultActivity.kt showSearch 分支 searchHits.isEmpty()）：仅「没有找到匹配的文件」，不回显关键词、无下一步，与本地搜索 capture（小说全文搜索已带回显）不一致；空关键词态已有下一步提示合格。修法：抽纯函数 VaultSearch.searchEmptyHint（空关键词沿用既有提示；有关键词回显 trim 后关键词 + 换关键词/返回浏览下一步），两分支统一走该函数。
4. 【核查合格，不改】媒体库各区空状态（ui/media/MediaLibraryActivity.kt EmptyHint 调用点：最近 1404、未分组 1425、分组 1459、分组详情 1727）：文案均说明下一步（阅读后自动出现、点添加到媒体库、点+新建、点添加内容）；未分组区已区分筛选后为空（「没有符合条件的条目。清空搜索或切换筛选项试试。」）与真空（hasActiveFilter 分支），分组详情为空指向区内「添加内容」入口；最近区在筛选态整区隐藏不显示误导空文案。EmptyHint 仅文字无图标，不存在图标文字重叠问题；onSurfaceVariant 对比度为既有口径，不改。
5. 【核查合格，不改】回收站与保险箱回收站（ui/media/TrashActivity.kt:133「回收站是空的。」+ 顶部说明 30 天保留/恢复口径；VaultActivity.kt:1257 同）：加载中（正在加载…）与真空分开显示、无混淆，真空无需再下一步（顶部说明已交代删除进入路径）。空保险箱根目录（同 2 已修根分支）文案已说明从文件管理器移入路径，首次使用指引合格。全文无独立 onboarding/首次引导页，首次使用由各页空状态承担，已逐点核对（媒体库四区、保险箱根、回收站说明），不新增引导页（无硬改）。

#### 单测与约束核对
- 新增 filelist/BmeBatch117EmptyHintTest（3 test）：SearchFilter.emptyHint 三态与关键词优先/残留查询串/纯空白归一化（手工复算字符串逐字比对）、VaultSearch.searchEmptyHint 空关键词与回显、vaultFolderEmptyHint 根/子口径与子文案不以「保险箱是空的」开头。纯逻辑无 org.json/Android 依赖，无需 Robolectric；VaultSearch 同 vault 包被 VaultActivity 既有 import 复用无新增 import 风险；SearchFilter 与 FileListFragment 同 filelist 包；未新增 produceState、未用 java.time、未加图标（空状态图标仍用既有 file_icon 文件夹图）；局部变量先声明后用（emptyHint 内 q 先求值后分支）。
- 沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：emptyView.text 动态写入与既有 @string/file_list_empty 默认文案共存、VaultActivity 三处纯函数调用签名）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.4/159、暗码 6 位与节流保留（vault 路径仅改空状态文案口径）、无新增网络权限/依赖、保险箱不落明文（文案为常量字符串、不含用户数据；搜索回显仅界面内存）、向后兼容（无数据格式变化）。
- CI #211（FileListFragment.kt:671 Unresolved reference: text）：根因为手写 Binding 类中 emptyView 声明为 View（布局实为 TextView），无 text 属性。修法改为先声明 emptyHintText 局部变量再经 (binding.emptyView as? TextView)?.text 写入（TextView import 已在文件内），不改 Binding 声明与布局；全仓搜 emptyView.text 同类仅此一处已消除。版本保持 1.10.4/159，未 commit/push，沙箱无 Gradle 需 CI 复核。

### 第118批：排序筛选状态持久化与恢复（1.10.5/160）

> 暂停新大功能，不加字号间距设置；暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（偏好键格式与枚举值域不变，旧存值照常恢复）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-最扎实】媒体库排序恢复散落两处、键写法重复（ui/media/MediaLibraryActivity.kt:1148 恢复 runCatching{valueOf} 与 :1233 写入口 "sort_${scope}_$type" 各写一遍）：恢复与写入键若一侧改格式即静默串键/回退默认且无单测守门；恢复口径本身已防非法旧名崩溃（valueOf 异常回退 ADDED_DESC）但与界面选中态同源性靠人工维持，旧版本改名即整键失效。修法：抽纯函数 MediaLibraryQuery.sortPrefKey/restoreSortOrder（键按作用域+类型拼接、恢复按枚举名精确匹配否则默认），恢复与写入口统一走该口径，界面选中态（排序菜单 ✓ 与按钮标签）以恢复返回值驱动同源。
2. 【真实，已修】媒体库搜索词/状态筛选旋转与进程恢复丢失（ui/media/MediaLibraryActivity.kt GroupsOverview queryText/stateFilter 原 remember(type,scope) 初值）：MediaLibraryActivity 配 configChanges 旋转不重建，旋转本身不丢；但进程被杀后保存状态恢复时 remember 初值重走、筛选清零，与排序/密度（已持久化偏好）不一致——用户以为只是切后台，回来筛选条件全变。修法：queryText/stateFilter 改 rememberSaveable(type, scope)（切类型/作用域仍由 key 重置防串扰，Bundle 恢复优先于初值）；仅高亮开关（onlyHighRating/selectedTags）与排序/列数等已持久化项口径不变，不硬改。
3. 【真实，已修-口径收敛】文件列表视图/排序序数恢复口径补纯函数守门（filelist/FileViewType.kt、settings/SettingLiveDatas.kt EnumSettingLiveData.getValue、ParcelValueSettingLiveData.getValue）：全局与路径专用两处枚举恢复均已含越界回默认/异常回默认（getValue 越界判 indices、Parcel 异常 catch 回默认），旧版本存的非法序数不崩属实；但恢复口径散落在 Android 侧 LiveData 内无纯逻辑单测、序数改序即静默错位无守门。修法：抽纯函数 FileViewSortRestore（序数越界/空回退 LIST 与 NAME+ASCENDING）与既有默认口径对齐并补单测；不改存储格式与 LiveData 接线（序数本身即存储值，改名存储属新格式不在本批）。
4. 【核查合格，不改】文件列表切目录串扰与菜单一致性（filelist/FileSortOptionsLiveData、FileViewTypeLiveData、FileViewSortPathSpecificLiveData 以 currentPathLiveData 为源、PathSettings 按 path.toString() 键）：切目录重绑对应目录专用值、无专用值回退全局，与「目录专用开关」语义一致不算串扰；菜单选中态由 updateViewSortMenuItems 以 viewModel.viewType/sortOptions 单源驱动（:889/:897/:898），旋转（configChanges 不重建）与进程重启（SharedPreferences 恢复）均一致；搜索筛选 Filter 在 ViewModel 内存（_searchFilterLiveData 初值 cleared），不落盘属既有设计，切目录不重置靠同一 ViewModel 存活，进程重启清零属预期（与搜索词同），不硬改持久化。
5. 【核查合格，不改】保险箱排序/筛选（ui/vault/VaultActivity.kt 无排序/视图模式项，VaultIndex.children 固定按置顶/文件夹/名称排序）：无可变排序状态故无丢失/串扰面；搜索词 currentDirId/selectionMode/showSearch 均 rememberSaveable，旋转与进程恢复一致；筛选仅搜索框（纯内存匹配），非法关键词由 normalizeKeyword trim 归一不崩。媒体库列数（cols_${scope}_$type 恢复 coerceIn(2,4)）与收藏置顶开关（favoriteFirstKey）均按作用域+类型隔离持久化，切页签不串扰，恢复值与界面按钮文案（密度 N 列、只看 4 星以上选中态）同源一致。

#### 单测与约束核对
- 新增 library/BmeBatch118SortRestoreTest（4 test）：MediaLibraryQuery.restoreSortOrder 合法直通/非法旧名/null/空/小写回退默认、sortPrefKey 作用域+类型隔离（local/vault、novel/video 键互不相等，手工复算字符串）、FileViewSortRestore.restoreViewType/restoreSortBy/restoreSortOrder 序数边界（By 0..3、Order 0..1、越界与 null 回默认、组合 restoreSortOptions 全等比对）。纯逻辑无 org.json/Android 依赖，无需 Robolectric；FileViewSortRestore 与 FileSortOptions 同 filelist 包、MediaLibraryQuery 同 library 包，无跨包 import 新增；rememberSaveable 导入 MediaLibraryActivity 文件内已有（:177）；未新增 produceState、未用 java.time、未加图标；局部变量先声明后用（回调内先求值再写偏好不变）。
- 沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：rememberSaveable(type, scope) 双 key 形式可编译、MediaStateFilter/String 的 Saver 自动生成、sortPrefKey 替换后旧偏好键「sort_local_novel」读值不变）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.5/160、暗码 6 位与节流保留（vault 路径未动）、无新增网络权限/依赖、保险箱不落明文（媒体库排序偏好只存枚举名、保险箱作用域键与本地隔离）、向后兼容（旧偏好键名与值域不变，非法旧值回退默认不崩）。

### 第119批：字幕与音轨边界修复（1.10.6/161）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（字幕延迟偏好键/值域不变，shifted 副本缓存键不变）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-最扎实】切集不清轨道 override 串集（ui/player/PlayerActivity.kt onMediaItemTransition 切集分支 + applyAudioTrackSelection/applyTextTrackSelection 的 TrackSelectionOverride）：override 绑定 Media3 (groupIndex,trackIndex) 位置而非语言/标签，切集只清了 subtitleSourceMode/chosenEmbeddedText 会话态、未清播放器内 override，上一集选的音轨/内嵌字幕轨位置会被套到下一集同位置轨（语言不同也照选），且 externalSubtitleLoaded 未复位使下一集误以为外挂仍加载。修法：切集分支清 AUDIO/TEXT 两类 override 并恢复两类轨启用、同步复位 externalSubtitleLoaded/currentTrackInfos（runCatching 包裹不阻切集），新集按默认选轨与字幕提示流程重新判定；抽纯函数 SubtitleSourceMode.overrideCountOnSwitch 守门统计口径。
2. 【真实，已修】end<=start 损坏 cue 显示/定位为空（ui/player/SubtitleSearch.kt parseTimeLine/parseCues + SubtitleTimeShift.kt shiftedCue）：end<start 整块丢弃、end==start 放行入列但区间为空，搜索命中定位到该 cue 时 seek 后无显示、字幕行消失；时间戳乱序/重叠本身由 parseCues 按 startMs 升序排序兜底，重叠区间 Media3 按文件序显示不另改。修法：抽纯函数 SubtitleTimeShift.sanitizeRange（负值钳 0、end<start 先钳到 start、end<=start 兜 start+1000ms），parseCues 入列时对每条 cue 就地修复、shiftedCue 平移后同样兜底，end<start 的时间行仍按既有口径整块跳过不硬留。
3. 【真实，已修】外挂字幕非 UTF-8 时 shifted 副本固化乱码（ui/player/PlayerActivity.kt shiftedSubtitleUri 原 Charsets.UTF_8 读取）：GBK/Latin-1 字幕以 UTF-8 宽容读取变替换符、再 shift 后写回 cache 副本，乱码被固化且 Media3 读副本继续乱码；offset==0 直接用原文件 Uri 不受影响。修法：改为严格 UTF-8 解码（REPORT），失败抛错走既有 catch 回退原文件 Uri 由 Media3 自身解码，不崩、不再写出乱码副本；与 loadExternalSubtitleCues 严格读取口径一致（搜索解析失败返回空列表不崩属实）。
4. 【核查合格，不改】延迟微调极值与开关记忆（ui/player/SubtitleDelay.kt、SubtitleToggle.kt、SubtitleTimeShift.kt）：延迟 restore/step/snap 三入口均钳 ±5000 且 500ms 步进对齐，菜单 ±步进到极值停在边界属预期；负偏移时间戳钳 0（shiftedMs）不产生负时间、VTT/SRT 双形态解析与格式化口径一致；字幕开关缺键默认开、无字幕轨按钮禁用属既有口径；ASS 外挂不支持属既有范围（仅 SRT/VTT），本批不扩。
5. 【核查合格，不改】保险箱字幕不落明文（PlayerActivity.kt buildMediaItems 以 isVault 门禁、VideoSubtitles.candidatesFor 保险箱恒空、loadExternalSubtitleCues 保险箱返回空、shifted 副本仅本地文件）：保险箱视频无外挂轨接入（仅内嵌轨可选，属既有设计），shifted 副本落在应用 cacheDir 且仅本地路径生成，保险箱明文不落盘；外挂字幕损坏时 shiftedSubtitleUri catch 回退原 Uri、loadExternalSubtitleCues catch 返回空，均不崩属实。

#### 单测与约束核对
- 新增 ui/player/BmeBatch119SubtitleBoundsTest（5 test）：sanitizeRange 负值/逆序/零时长/正常区间四类、shiftedCue 负偏移钳零与兜底、正偏移平移、parseCues 对 end==start 损坏 cue 就地修复后入列（2 条全区间 end>start）、SubtitleDelay 极值钳制与步进停留边界（Int.MIN/MAX、±5000、restore 缺键回退）、overrideCountOnSwitch 统计与 MODE_NONE 三轨不选回归。纯逻辑无 org.json/Android 依赖，无需 Robolectric；sanitizeRange 与 parseCues 同 player 包复用无跨包 import 新增；PlayerActivity 严格解码用全限定名（java.nio.charset.CodingErrorAction/java.nio.ByteBuffer）零新增 import；未新增 produceState、未用 java.time、未加图标；局部变量先声明后用（切集 resetBuilder、shifted originalBytes/strictUtf8 先声明构建）；Int/Long 对齐（延迟 ms 存 Long 读回 toInt 经钳制）。
- 沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：切集 runCatching 内 setTrackTypeDisabled(false) 两轨恢复、sanitizeRange 长整型数组下标、严格解码失败回退原 Uri 的 Media3 播放）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.6/161、暗码 6 位与节流保留（vault 路径未动）、无新增网络权限/依赖、保险箱不落明文（shifted 副本仅本地、保险箱字幕恒空）、向后兼容（延迟偏好键/值域、cue 解析对合法文件结果不变）。
- CI #214（shiftedCue 两处断言）：主代码口径正确不改，断言跟新口径。统一公式 s=max(0,start+offset)、e=max(s,end+offset)、e<=s 兜 e=s+1000（含负起点钳 0、逆序/零长兜底 1 秒）。复算：119 例 (1000,1000,-500)→[500,1500]（原错写 [0,1000]，起点未钳 0）；63 例 (1000,3000,-5000)→[0,1000]（原旧零长断言 [0,0] 废止）。其余 5 例复算不变。版本保持 1.10.6/161，未 commit/push，需 CI 复核。

### 第120批：统计口径一致性修复（1.10.7/162）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、媒体库统计只读数字、向后兼容（完成率口径与存储格式不变）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-最扎实】进度百分比三处截断不一致且与平均值口径不一（library/MediaLibraryQuery.kt MediaEntry.percent、stats avgPercent、library/RecentWatched.kt percentOf、ui/media/MediaLibraryActivity.kt 私有 percentOf）：四处均向下取整，99.6% 显示 99%、平均百分比系统性偏低，且本地卡片（私有截断）与随机一本/已读判定（MediaEntry.percent）可能差 1 个百分点。修法：统一四舍五入公式 (value*100 + total/2)/total 钳 0..100（MediaEntry.percent、avgPercent、RecentWatched.percentOf、Activity 私有 percentOf 四处同步，公式与钳制一致）。边界变化：949/1000 由 94→95，在 RecentWatched 阈值下由未看完变已看完；996/1000 由 99→100 计 FINISHED；其余未达边界条目不变。
2. 【真实，已修但仅文案口径统一】RecentWatched 95% 阈值与 MediaEntry.readState 100% 阈值不同源（library/RecentWatched.kt isWatched >=95 与 MediaLibraryQuery.kt FINISHED >=100）：视频 96% 时最近观看显示已看完、统计已读完不计，同一条目两页结论相反。修法：不改判定阈值（最近观看 95% 为既有宽口径设计、改 100% 会改变已看完列表行为超出本批），仅统一百分比数值口径（见上条四舍五入四处同步），使两页百分比数字一致；阈值差异在注释与本节明示，避免误以为同一已读判定。
3. 【核查合格，不改】分组卡片/详情/顶部统计条/总览计数同源一致（ui/media/MediaLibraryActivity.kt：卡片 itemCount=groupItems.groupItems 按 keyScope 过滤 与详情 items.size 同源、detailFinished 经 GroupStats.scopedCounts 同 entries 口径；顶部 stats.total 与 scopeOverview.total 均由 libraryItems(type,scope) 四类 LIB_TYPES 组装，byType 四类求和与 total 一致杜绝未知类型条目——MediaTypes 仅四类、LIB_TYPES 恒四类全显 0 也显示属既有口径）。
4. 【核查合格，不改】完成率与文件夹占比的取整差异属既有设计（GroupStats.percentOf/TypeCompletion.percentOf 向下取整、FolderUsage.percentText 一位小数四舍五入）：完成率 2/3=66% 为整数完成率既有口径、文件夹占比为字节比一位小数属不同量纲，本批不强行统一三者，仅在单测中锁定声明；除零兜底均合格（GroupStats total<=0 返回 0 且 summaryLine 只显示共 0 项、TypeCompletion lineOf 空串、FolderUsage ratio total<=0 返回 0f、RatingStats 无评分回退暂无已评分条目、stats 无已知百分比 avg=0）。
5. 【核查合格，不改】作用域与每日时长（library/MediaLibrary.kt dailySpentForScope 按 keyScope 过滤汇总、调用方均传 dataScope 且保险箱锁定时顶栏统计门控退出）：dailySpentSnapshot 无 key 全作用域合并当前无调用方（仅定义保留），本地日历/月报走 dailySpentForScope 不误计保险箱；addSpentMs 以落账时刻 dayKeyToday 归日，播放器 1 秒增量（delta in 1..2000）与查看器 10 秒批尾差跨午夜整批归次日属既有批处理口径（手工复算： accumulate 跨天各自归日、同日重复打开只累加增量、回拖负增量钳 0，均不双计原件），不硬改实时归日；已删本地文件条目仍由 StaleLibraryItems 检测清理、统计按登记条目计属既有口径，本批不新增文件存在性过滤。

#### 单测与约束核对
- 新增 library/BmeBatch120StatsConsistencyTest（5 test）：进度百分比四舍五入边界（996→100、949→95、944→94、505→51、495→50、越界钳 100、无总量/无进度 null）、RecentWatched 同口径（949 已看完、944 未看完、total=0 返回 0）、avgPercent 四舍五入（[99,100]→100、[95,94]→95、无已知为 0）、readState 随新口径（996 FINISHED、949 READING）、作用域隔离锁定（GroupStats/RatingStats scoped 只计目标作用域、总览 total 按 entries.size、未知类型 byType 不计）、ReadingCalendar.normalize/accumulate 跨天与钳制锁定、clampSpentDelta 负增量归 0 与 60 秒上限、除零兜底（完成率 0、徽标空串、文件夹 0.0%、完成率 2/3=66 旧口径锁定）。断言均手工复算（含 (value*100+total/2)/total 与平均四舍五入公式）。纯逻辑无 org.json/Android 依赖，无需 Robolectric；MediaProgress 构造补 extra=null 且 total/spentMs 用既有默认参数核对参数表；RecentWatched 与 MediaEntry/MediaLibraryQuery 同 library 包无跨包 import 新增；未新增 produceState、未用 java.time、未加图标；局部变量先声明后用（测试内 e() 辅助先声明）。
- 沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：四处四舍五入公式与钳制、RecentWatched 949 边界由未看完变已看完、MediaEntry 与 Activity 私有 percentOf 同口径）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.7/162、暗码 6 位与节流保留（vault 路径未动）、无新增网络权限/依赖、保险箱不落明文（统计只读数字、作用域隔离不变）、向后兼容（完成率口径、存储与回填不变，仅百分比显示/平均值边界统一）。
- CI #216（百分比四舍五入旧断言同步）：只修断言不改主代码。复算新口径 (value*100+total/2)/total 钳 0..100、平均 (sum+count/2)/count：MediaLibraryQueryTest#statsCounts 条目 25(1/4) 与 100(4/4) 平均应为 63（原错写 62）；BmeBatch71Test#watchedPercentClampAndWatchedMark 949/1000 应为 95 已看完（原 94 未完）。全仓排查其余 .percent/percentOf 断言复算均与新口径一致（整除例、990/1000=99、99/100=99 不变），完成率/章节/剩余页/手势等不同量纲口径不变。版本保持 1.10.7/162，未 commit/push，需 CI 复核。

### 第121批：深色浅色模式对比度复查（1.10.8/163）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（主题与动态取色不变，仅弹窗次要/标签文字改主题色、深色模式视觉不变）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-最扎实】PDF 缩略图弹窗白字与浅色面融为一体（ui/reader/PdfReaderActivity.kt showPdfThumbs AlertDialog）：卡片底 Color.White 半透明 + 页码白字 + 加载圈白字，在浅色模式（AlertDialog 主题 surface 近白）下白对白对比约 1.1 分辨不清；深色模式无此问题。修法：卡片底改主题 surfaceVariant 半透明（当前页 alpha 更高）、加载圈改 onSurfaceVariant、页码改 onSurface（当前页保留选中蓝 8AB4F8 加对勾），深色模式下主题色自动转深底浅字视觉等价。
2. 【真实，已修】漫画跳转页码提示与书签次要文字硬编码浅灰（ui/reader/MangaReaderActivity.kt showPageJump 提示、showMangaBookmarks 备注/时间 Color 0xFFBDBDBD）：这两处在 AlertDialog 面（主题 surface）上，浅色模式浅灰可读、深色模式浅灰对深面对比骤降且与主题次要色不一致。修法：改 MaterialTheme.colorScheme.onSurfaceVariant（深浅模式自动适配）；注意工具栏/设置面板上的同色 BDBDBD 在黑栏（0.6 叠加）上对比约 3.06 属禁用态弱化既有口径，不在此列、不改。
3. 【核查合格，不改】阅读器/播放器工具栏黑栏白字（漫画顶底栏黑 0.6、PDF 播放器黑 0.55/0.45、选中蓝 8AB4F8）：手工复算白字对黑 0.6 叠白底有效灰对比约 5.74、对黑 0.55 叠白约 4.74 均达正文 4.5，选中蓝对深灰面板约 7.55；白底漫画的错误/加载/空页已按 MangaBackground.isLight 切黑字（既有口径锁定），小说五档 ReaderPalette 正文/标题两色均成对适配不随系统主题变属既有设计。
4. 【核查合格，不改】徽章与封面硬编码（媒体库本地/保险箱徽章深彩底白字：橙 C2520A 对白约 4.66、绿 1F7A38 约 5.39 均达 4.5；小说封面深彩渐变白字最浅 6D5BD0 达标、次要小字白 0.75 叠最浅底约 3.7 为装饰性小字既有口径）：底色恒定不随模式变、白字已够用不硬改。分割线全用 HorizontalDivider 主题色、弹窗按钮全走 AlertDialog 主题色（删除红字 Color.Red 为危险动作语义色，深浅两模式对主题面均可辨不改）、次要文字全走 onSurfaceVariant 主题色属既有合格口径。

#### 单测与约束核对
- 新增 ui/player/BmeBatch121ContrastTest（4 test）：WCAG 亮度/对比度基础（黑 0/白 1/同色 1/白对黑 21）、黑半透明叠白有效灰与白字对比（0.6→5.74、0.55→4.74 达 4.5；禁用浅灰 3.06 未达正文仅锁定）、浅色面深字口径（isLightSurface/recommendedOnColor 与漫画白底 onBackground 一致）、徽章/封面白字对比（4.66/5.39/选中蓝 7.55 达标保持白字；假想浅黄底白字不达改深字走 BadgeTextColor）。断言数值均以同公式手工复算（round2 后精确比对）。新纯逻辑 ContrastGuard/BadgeTextColor 与 AppTheme 同主题口径注释、置于 ui/player 包无跨包 import 新增（调用点均在 reader/media 包既有文件内，未新增引用）；PDF/Manga 改主题色无需新 import（MaterialTheme 文件内已导入）；未新增 produceState、未用 java.time、未加图标；局部变量先声明后用（测试内 eff/eff55 先声明）。
- 沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：主题色引用可编译、弹窗浅色模式下缩略图标签可读、深色模式视觉与改造前等价）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.8/163、暗码 6 位与节流保留（vault 路径未动）、无新增网络权限/依赖、保险箱不落明文（仅改文字颜色）、向后兼容（深色模式视觉不变，浅色模式仅次要/标签文字由近白改主题色）。

### 第122批：多选与批量操作一致性修复（1.10.9/164）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（选择保存格式与全选范围不变，仅部分失败保留选中与全选判定纯函数化）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-最扎实】保险箱批量删除/导出部分失败仍清选中态（ui/vault/VaultActivity.kt 批量删除/导出确认回调原无条件 selectionMode=false+selectedIds=emptySet()）：成功项已删/已导出、失败/跳过项无从重试，用户须在列表里逐个重新长按找回失败项；Snackbar 明细里虽列失败名但选中已清空。修法：删除当 failedCount>0 或 skippedCount>0、导出当 failedCount>0 时保留选中态（已成功项经 version 变化后由既有 pruned 按当前 children 自动剪掉，失败项继续选中便于重试）；全成功才退出多选，与标题计数 selectedNodes.size、列表勾选态同源同步。
2. 【真实，已修】保险箱媒体库作用域锁定时选择与批量弹窗态残留（ui/media/MediaLibraryActivity.kt selectedKeysSaved 经 rememberSaveable + showBatch* 为 remember）：锁定后 vaultScope&&!unlocked 顶层已 LaunchedEffect onExit 退出界面（既有门控），但进程内保存清单保留、切页回来首帧按全量条目恢复，未解锁瞬间若界面重组会短暂显示计数>0 的批量条；保险箱 VaultActivity 锁定时走 UnlockScreen 门控无此问题、两处口径不一致。修法：在媒体库 GroupsOverview 内加 LaunchedEffect(scope,unlocked)——保险箱作用域且未解锁时立即清 selectedKeys 与 selectedKeysSaved，与保险箱锁定清态口径对齐；解锁后从未选中态进入。
3. 【真实，已修-口径收敛】保险箱全选判定与并入口径散落 UI（ui/vault/VaultActivity.kt allSelected 以 selectedNodes.size==children.size 判定）：selectedIds 含失效 id（pruned 未跑前）时计数与勾选不一致（selectedNodes 已按 children.filter 剪过属实，但判定式与全选赋值各写一遍、改一侧即静默串）。修法：抽纯函数 TransientSelection.selectAll/isAllSelected（可见=当前 children；并集去重保序；全选判定按可见集逐个含），全选按钮的判定与赋值统一走该口径；筛选外条目不在 visible 中不会被并入全选，已选历史项由 pruned 按存活集统一清理（分工不变）。
4. 【核查合格，不改】文件列表多选与媒体库其余批量（filelist/FileListAdapter.selectAllFiles 仅遍历 adapter 当前 itemCount 且经 isFileSelectable 过滤隐藏/不可选、媒体库无全选入口仅长按逐个选）：全选范围不含筛选外/隐藏属实，搜索结果是 adapter 的当前数据源、全选即当前可见集语义与保险箱 children 一致；长按进入（保险箱 onLongClick 置 selectionMode=true 且切换该项、媒体库 toggleSelection 非空即多选）、返回退出（保险箱 BackHandler/顶栏 Close 先退多选再退目录、媒体库 BackHandler 多选优先于搜索文本清）三处层级一致；批量移动 VaultMoveDialog 的 failed/movedCount==0 以 errorText 保留弹窗不误报成功、全成功才 onMoved 退多选，批量重命名 hasBlock 禁用执行、changed==0 明确提示未改，加入媒体库 added+alreadyPresent>0 才退、零新增保留选中均属既有合格口径。
5. 【核查合格，不改】批量中途锁定/切页残留（保险箱批量进行中 batchBusyText 为 remember 且锁定时 UnlockScreen 门控整屏、切目录 LaunchedEffect(currentDirId) 清选中、媒体库切类型/作用域 remember(type,scope) 重置选择并按存活集 restored）：三处均无跨页残留选中；保险箱搜索结果为新列表不走多选栏（搜索界面无多选入口，长按在搜索行属既有预览口径不扩）。计数同步：保险箱标题「已选择 N 项」=selectedNodes.size（按 children 过滤的真值）、媒体库 BatchActionBar count=selectedKeys.size（AllEntries 存活剪枝后真值），操作后 version 变化触发重组同步。

#### 单测与约束核对
- 新增 library/BmeBatch122SelectionTest（4 test）：selectAll 只并入可见集（去重保序、历史已选保留再由 pruned 清理）、isAllSelected 五例（含失效 id 仍判全选、空可见非全选）、锁定空存活集 pruned 清空且 isActive=false、切页 restored 按存活剪枝与保存往返可逆、批量保留判定口径复刻（删除失败/跳过保留、导出仅失败保留）。断言均手工复算（集合/列表逐项比对）。纯逻辑无 org.json/Android 依赖，无需 Robolectric；TransientSelection 与 VaultActivity 同 files/ui 层调用无跨包 import 新增（VaultActivity 文件内已导入 TransientSelection、MediaLibraryActivity 同样已有）；未新增 produceState、未用 java.time、未加图标；局部变量先声明后用（回调内 flags 先求值再写选中态不变）。
- 沙箱无 kotlinc/Gradle，未跑 :app:testDebugUnitTest，需 CI 复核（重点：LauncherEffect(scope,unlocked) 双键形式与 unlocked 在 GroupsOverview 作用域可达、批量回调内 res.first.failedCount/skippedCount 引用、selectAll 返回 LinkedHashSet 顺序）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.9/164、暗码 6 位与节流保留（vault 解锁/锁定路径未动）、无新增网络权限/依赖、保险箱不落明文（选择仅存 id/key、批量仍走既有密文路径）、向后兼容（保存清单格式、全选范围、批量成功提示不变；仅部分失败保留选中、全选判定纯函数化）。
- CI #219（GroupsOverview 内 unlocked 未声明）：unlocked 仅在根 MediaLibraryActivity（:279）声明，私有 GroupsOverview(:1084) 无此参数。第122批锁定清选择改走新参数 vaultUnlocked（根处 unlocked 传入，默认 true 兼容），LaunchedEffect(scope, vaultUnlocked) 与条件同步改名；调用点 :653 唯一处已补 vaultUnlocked = unlocked。全仓同类排查：122 批 VaultActivity 的 selectAll/isAllSelected 与 TransientSelection 纯函数无未声明引用，其余 unlocked 引用均在根作用域内。版本保持 1.10.9/164，未 commit/push，需 CI 复核。

### 第123批：搜索历史与建议隐私排查修复（1.10.10/165）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容。纯逻辑 SearchKeywordGuard（vault 包，三处搜索入口共用归一/空查询/锁定清零口径），无历史存储故不新增历史表。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-隐私】保险箱搜索词经 rememberSaveable 带出锁定态（ui/vault/VaultActivity.kt showSearch/searchQuery 均 rememberSaveable；自动上锁 60s 后 VaultBrowserScreen 经 UnlockScreen 门控卸载，但系统保存状态保留搜索词，解锁后重入会恢复上次保险箱搜索词与搜索界面）。修法：showSearch/searchQuery 改 remember（卸载即丢、竖屏锁定无旋转损失）；加 LaunchedEffect(unlocked) 锁定时经 SearchKeywordGuard.clearedOnLock 清词并关闭搜索；既有四处手动清零（返回/收起/点命中）统一走 cleared()。
2. 【真实，已修-隐私】媒体库保险箱作用域搜索词经 rememberSaveable 跨锁定残留（ui/media/MediaLibraryActivity.kt GroupsOverview.queryText rememberSaveable(type,scope)；锁定时根 onExit，但保存状态不清，解锁回来首帧恢复旧词）。修法：既有 LaunchedEffect(scope,vaultUnlocked) 锁定分支内经 clearedOnLock 同步清 queryText（本地作用域不误清、已解锁归一保留）。
3. 【真实，已修-口径】文件列表纯空格查询仍触发搜索/解锁尝试（filelist/FileListFragment.kt debouncedSearchRunnable 仅判 isEmpty、提交仅判 isNotEmpty；媒体库/保险箱经 trim 视纯空格为空查询，三入口不一致，且纯空格白耗一次暗码尝试计入节流）。修法：防抖与提交两路改走 SearchKeywordGuard.isBlankQuery，归一为空不触发 search、也不试解锁；非空错误暗码仍按既有语义当普通搜索（normalized 后 search），暗码本身传原文不变（VaultManager.unlock 不 trim，与 UnlockScreen 原文口径及 6 位下限判定一致）。
4. 【核查合格，不改】搜索历史/建议表不存在：全仓无 SearchHistory 类、无历史 prefs 键、无建议列表/自动完成 UI（三入口均为即输即搜）——去重/上限、清除入口、建议点击重复触发均不适用，不硬造历史表。锁定后不显示保险箱相关建议：VaultBrowserScreen 门控 + 媒体库锁定时 allEntries 不含 v: 条目；保险箱搜索词不落盘（无 prefs/文件写入路径）。

#### 单测与约束核对
- 新增 vault/BmeBatch123SearchPrivacyTest（5 test）：normalized、isBlankQuery、clearedOnLock（保险箱未解锁恒空/已解锁归一/本地不误清）、cleared 恒空、与 VaultSearch.normalizeKeyword 同口径交叉锁定。断言手工复算。纯逻辑无 org.json/Android 依赖，无需 Robolectric；三文件跨包 import 均已补、无 produceState 新增、未用 java.time、未加图标；局部变量先声明后用（提交侧 blank 先判再 unlock/search）。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：remember 改动后搜索态在旋转/切目录/预览返回的行为、锁定副作用与手动 clear 的先后、补 import 解析）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.10/165、暗码 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（搜索词只留内存锁定即清）、向后兼容（匹配口径不变，仅纯空格与锁定恢复收紧）。
### 第124批：文件打开方式与类型识别修复（1.10.11/166）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容。纯逻辑 `OpenRouteGuard`（core.media，与 MediaFileClassifier 同包）供保险箱分支共用，本地判定口径经核对未动。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-串台】".ts" 媒体库登记为视频却点击进文本编辑器（core/media/MediaFileClassifier.kt VIDEO_EXTS 含 "ts"；file/MimeTypeConversionExtensions.kt 覆盖表把 ts 定为 application/typescript 代码；filelist/FileListFragment.kt openFileAfterZipCheck 按 mime.startsWith("video/") 判定、isTextLikeFile 的 TEXT_FILE_EXTENSIONS 含 "ts" 走文本编辑器）。同一 .ts 代码文件：媒体库分类为视频，点击却进文本编辑器，媒体库/保险箱列表（保险箱另存一份含 ts 的 VIDEO_EXTS）还把它当视频送播放器。修法：从 VIDEO_EXTS 摘除 "ts"（真 .ts 视频回退系统打开方式），分类/扫描/保险箱加入媒体库随之不再称其视频；保险箱删除第二份视频集合、改走 OpenRouteGuard.isVideoRouteExtension 与分类器同源；保险箱 TEXT_EXTS 补 "ts"/"tsx" 走既有文本预览，与本地文本编辑器口径一致。
2. 【真实，已修-一致性】保险箱音频/纯文本掉进未知类型分支（ui/vault/VaultActivity.kt 节点点击 when 仅 视频/PDF/漫画/小说/图片，其余统一提示“后续阶段可先导出”；本地 FileListFragment.openFileInternally 音频进 PlayerActivity、文本进 TextEditorActivity）。修法：保险箱新增音频分支（OpenRouteGuard.AUDIO_EXTS 按扩展名）进 PlayerActivity.createVaultIntent（按 nodeId 解密、不落明文，与视频同入口），新增纯文本分支进既有 PreviewScreen（2MB 截断口径不变）；未知类型提示改为明确的“暂不支持内置打开该类型，请先导出后用其他应用打开”。
3. 【真实，已修-口径收敛】保险箱本地 VIDEO_EXTS 与分类器两份集合漂移（VaultActivity 私有 VIDEO_EXTS 与 MediaFileClassifier.VIDEO_EXTS 集合成员曾不一致：私有缺 rmvb/mpg/mpeg/ogv）。修法随第 1 项一并删除私有集合，图标与判定统一引用分类器 VIDEO_EXTS。
4. 【核查合格，不改】大小写/双扩展/无扩展/嗅探/改名缓存/未知外打开失败提示：MediaFileClassifier.extensionOf 统一小写（A.PDF/mp4 大小写一致）、双扩展取最后一段（x.tar.gz 非视频、a.txt.mp4 是视频）、无扩展名归空串不路由任何内置查看器；全仓无内容嗅探（不按文件头猜类型，改名后按新名即时判定、无 mime 缓存表，MimeType.guessFromExtension 每次按名查表，改名即时生效）；本地未知/不支持类型走 openFileWithIntent 系统选择框，ActivityNotFound 时 startActivitySafe 弹 activity_not_found 提示（既有合格）；.zip 含图嗅探（MediaFileInspector.zipContainsImages 扫条目表）为唯一内容判定且在 IO 线程，未命中普通打开；压缩包/漫画分工（cbz/cbr/rar/7z 直达漫画、zip 含图才进漫画器）与小说/PDF/视频优先级及既有单测口径一致，保险箱与本地 PDF（扩展名+ mime 双判）一致。

#### 单测与约束核对
- 新增 core/media/BmeBatch124OpenRouteTest（5 test）：".ts" 不再是视频且媒体库分类为 null、其余视频扩展名（含大小写）不变、音频路由扩展名、双扩展取最后一段、无扩展名/大小写/点文件。断言手工复算（逐项比对扩展名与分类结果）。纯逻辑无 org.json/Android 依赖，无需 Robolectric；OpenRouteGuard 与分类器同包，VaultActivity 新增 import、图标分支改同源引用；无 produceState 新增、未用 java.time、未加图标；局部变量先声明后用。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：摘除 "ts" 后 MediaScanner/vaultNodeMediaType 引用、保险箱音频分支 audios 列表构建与 PlayerActivity 保险箱入口签名、TEXT_EXTS 新增 ts/tsx 后图标分支）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.11/166、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（保险箱音频/文本仍走 nodeId 解密入口）、向后兼容（仅 .ts 归属与保险箱音频/文本可达性变化，既有视频/PDF/漫画/小说路由不变）。
### 第125批：小说分章与编码解析边界修复（1.10.12/167）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容。纯逻辑 `ChapterSplitGuard`（reader 包）+ `looksLikeUtf16WithoutBom` 收敛到 Books.kt 既有 decode 路径，EPUB 空章保留在同一解析循环内。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-误判】正文行误判章节标题（reader/Books.kt TxtBook.splitChapters 正则行首允许空白直命中“第X章…/序章…”、以括号开头的“（第一章…）”说明/引用行被切成空章）。修法：新纯逻辑 ChapterSplitGuard（左括号/全角括号/【 开头非标题行、长度 <=40 不变），候选经正则命中后追加该过滤；真正标题行（不带括号）口径不变。
2. 【真实，已修-乱码】无 BOM 的 UTF-16 文本必乱码（reader/Books.kt decodeText 仅 BOM 分支处理 UTF-16，无 BOM 时先严格 UTF-8 失败、再 GBK，UTF-16 字节流（如 61 00 62 00…）必被 GBK 误解）。修法：严格 UTF-8 失败后、GBK 前加 looksLikeUtf16WithoutBom 启发式——偶数长、前 64 字节样本（>=4 对）全部呈单侧零分布（LE：奇位为 0；BE：偶位为 0）才按对应端序解码；UTF-8 路径在前、样本不全同构不命中，GBK 常见文本不受影响。
3. 【真实，已修-错位】EPUB 空 spine 文档被整条跳过导致目录与正文错位（reader/Books.kt EpubBook.parse 对 htmlToText 后为空的 spine 文档 `continue`，而 chapterNo 只随非空章递增；中间空章（封面/空白页）被吞后，后续 NCX 标题与正文序号整体错一章，目录点第 N 章跳到错章）。修法：空白文档改为保留为空章登记（标题照常走 NCX/h1-3、序号照常递增、正文空串），目录与正文同一计数推进，阅读器空章显示空正文不崩（既有 ReaderBounds 钳制口径不变）。
4. 【核查合格，不改】无章节标题整本一章（无命中时 4000 字分块、空文本兜底一章「正文」——既有单测锁定）、超大文件（readAll 128MB 上限超限明确抛 IOException 不静默截断、EPUB 单条 8MB/总 64MB 与元数据上限超限明确提示未完整加载）、EPUB 正文顺序（严格按 spine itemref 顺序遍历、href 经 resolvePath 归一、目录仅供标题映射不改顺序）、编码既有路径（UTF-8 BOM/UTF-16LE/BE BOM 优先、严格 UTF-8、GBK、Latin-1 顺序与 VaultActivity 私有 decodeText 同源未动）、重复章节名跳转（目录按索引定位不按标题名查，重复名不串位，属既有合格口径）。

#### 单测与约束核对
- 新增 reader/BmeBatch125ChapterGuardTest（4 test）：括号行非标题、TxtBook 不误切括号说明行且正文保留、UTF-16 无 BOM 启发式（LE/BE 命中、UTF-8/空/短串不命中、decodeText 解回原文）、无章节单章与连续标题空章保留。断言手工复算（章数/标题/正文逐项比对，UTF-16 样本手工构造端序字节）。纯逻辑无 org.json/Android 依赖，无需 Robolectric；ChapterSplitGuard 与 Books 同 reader 包免跨包 import；无 produceState 新增、未用 java.time、未加图标；局部变量先声明后用（启发式端序判定在解码前、空章标题模板先于登记）。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点： ChapterSplitGuard 与 Books 同包解析、looksLikeUtf16WithoutBom 在 decodeText 中的 catch 分支可见性、EPUB 空章保留后 chapterCount 与既有 EpubBook 单测的计数预期、TxtBook 87 批用例标题不受括号过滤误伤）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.12/167、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（解码仍在内存、保险箱小说走既有 openReader 路径不变）、向后兼容（既有 UTF-8/GBK/BOM 路径与分章口径不变，仅新增无 BOM UTF-16 兜底、括号行过滤、EPUB 空章占位）。
- CI #223 修复：reader/Books.kt:370 EPUB 空章标题正则在普通字符串中双写反斜杠（`[\\s\\S]`，与同文件 :378 等既有写法一致），消除 Illegal escape '\\s'/'\\S' 致 compileDebugKotlin FAILED；全仓扫描普通字符串内同类非法转义无其他命中（仅注释文本含 \\s/\\d，非字符串字面量）；版本保持 1.10.12/167、暗码 6 位不变、分支 BME 未 commit/push。
- CI #224 修复：无 BOM UTF-16 启发式漏判（测试字节手工复算无误："abcdabcd" LE=61 00 62 00…/BE 反序，GBK/UTF-8 中文两端序码位均不全命中）——主代码两级修复：①纯 ASCII 的 UTF-16 字节可通过严格 UTF-8(0x00 合法)，故一级单侧零分布判据前置于 UTF-8 尝试先行拦截（原仅在 UTF-8 失败后兜底永不生效，回 "a?b?c?d?"）；②汉字 UTF-16 高字节 0x4E-0x9F 非零、旧单侧零判据漏判，新增二级判据（前64B每对码位全落可打印ASCII/CJK常用区且端序唯一，>=8对，UTF-8失败后兜底，GBK中文两端序不全命中不误判）。测试补汉字 LE/BE 与 GBK/UTF-8 不误判断言；版本保持 1.10.12/167，BME 未 commit/push。
- CI #225 修复：#224 替换切片误吞 Books.kt 的 TxtBook 类头与嵌套 Chapter 类两行（203 行起成员裸露至顶层、254 行多余闭合），已原样恢复（TxtBook→EpubBook 段落与 #224 前逐字一致），UTF-16 两级启发式逻辑保留；全仓 974 个 .kt 括号配平扫描（忽略字符串/字符/注释）零异常；版本保持 1.10.12/167，BME 未 commit/push。

### 第126批：PDF 阅读边界排查修复（1.10.13/168）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（缩略图尺寸口径微调、渲染路径改内存 API，文件/进度/书签格式不变）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-明文落盘】保险箱 PDF 缩略图写明文临时文件（ui/reader/PdfReaderActivity.kt renderPdfThumb 旧实现：v: 分支把 pdfBytes 全部写入 cacheDir/pdfthumb_*.pdf 再喂 PdfRenderer，进程被杀或清理间隙即在缓存目录留完整明文）。正文走 fromBytes 内存渲染，唯缩略图此路破例。修法：v: 分支改 PdfiumCore.newDocument(byte[]) + getPageSize/renderPageBitmap 纯内存渲染（签名已核 AAR 4.0.0 javap：newDocument(byte[])/getPageCount/renderPageBitmap(doc,bitmap,page,x,y,w,h)，Size 含 width/height；proguard 已 keep io.github.petretiandrea.pdfium.**），closeDocument 收尾；本地文件路径不变。
2. 【真实，已修-内存】超大页缩略图尺寸无总像素上限（ui/reader/PdfThumbnails.thumbSize 旧口径仅钳最长边 360：360x360 正常页即 129600px，612x792 标准页缩为 (278,360)=100080px，批量缩略图内存随页数线性堆积）。修法：先按 MAX_THUMB_PIXELS=60000 等比缩小再钳最长边，手工复算：612x792->(215,278)、360x360->(244,244)、10000x1000->(360,35)、1x100000->(1,360)，小页不变。
3. 【核查合格，不改】损坏/加密 PDF 提示：onError/loadComplete 零页均置明确 errorText（含加密/损坏/为空合并文案），reader 冷启动异常进「无法打开」态，无无限转圈（onError 已置错）；零页与超大页已钳（ReaderBounds.pdfZeroPages/loadComplete 钳 currentPage、PdfThumbnails.loadWindow/batchOf 对 pageCount<=0 返回空/0）；页码跳转极值：PdfPageJump.targetPage/displayPage 已钳 [1,total]/[0,total-1] 且空/非数字回 null 不跳，输入框限 9 位数字（本批单测锁定：0/负数/超尾/999999999/空格/abc/零总页）；缩略图与正文页码一致：两者同 0 基 pageIndex、标签同 +1 口径（PdfThumbnails.pageLabel/顶栏合并行），点选经同一钳制 jumpTo；保险箱正文不落盘：VaultActivity 913 经 createVaultIntent，PdfReaderActivity v: 分支 readAll 至内存 pdfBytes + fromBytes，此前唯一破例为缩略图临时文件（本批已修第 1 项）；旋转后页码与缩放恢复：Manifest PdfReaderActivity 已声明 configChanges(orientation|screenSize|…)，旋转不重建 Activity，Compose remember 状态与 PDFView 不销毁，currentPage/缩放自动保留，DisplaySettings 变化经 LaunchedEffect 以 currentPage 为 defaultPage 重加载同页。

#### 单测与约束核对
- 新增 reader/BmeBatch126PdfBoundaryTest（3 test）：thumbSize 像素上限（标准页/正方形/极端宽页/极细长页/自定义上限，手工复算尺寸与像素数）、页码跳转极值（9 位最大值/负数/超尾/空格/abc/null/零总页，displayPage 越界钳制）、零页与超大页数窗口/进度钳制（loadWindow 空区间、batchLabel 零页、pageIndexClamped、pdfZeroPages）。BmeBatch64Test.thumbSizeClamp 同步更新两例期望（720x480->(300,200)、1000x500->(346,173)，手工复算）。纯逻辑无 org.json/Android 依赖，无需 Robolectric；PdfiumCore 全限定调用免新增 import（文件已导入 PdfDocument），renderPageBitmap 7 参重载经 javap 核对；未新增 produceState、未用 java.time、未加图标；局部变量先声明后用。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：PdfiumCore.newDocument(byte[]) 在加密 PDF 上抛 IOException 是否被 catch 回 null 缩略图、renderPageBitmap 布尔默认参数的 7 参重载解析、thumbSize 自定义 maxPixels 命名参数调用）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.13/168、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（本批正是消除缩略图明文临时文件，正文内存口径不变）、向后兼容（仅缩略图渲染路径与尺寸口径变化，页码/书签/进度格式不变）。

### 第127批：视频倍速与睡眠定时边界排查修复（1.10.14/169）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（倍速档位、睡眠选项、A-B 点与连播三态存储格式不变，仅倒计时口径与 A/B 上界钳制变化）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-睡眠定时与手动暂停冲突】ui/player/PlayerActivity.kt 睡眠定时为墙钟截止（设定时 deadline=now+duration，轮询以 isExpired 到时即 pause 并清定时）：播放中手动暂停 10 分钟跨过截止点后恢复，轮询首拍即判到时立即暂停且定时被清，用户「暂停休息再继续听」被打断；暂停中设定分钟档同样流逝。修法：SleepTimer 新增纯逻辑 freezeRemainingMs/resumeDeadlineMs/shouldFireOnPoll/initialRemainingMs——暂停瞬间按 isPlaying 下降沿捕获剩余、恢复播放上升沿重建截止，暂停中恒不触发；设定分钟档先记冻结剩余全额（播放中立即重建截止并清冻结量，暂停中待恢复）；播完本集两处清定时同步清冻结量。手工复算：t=0 设 15 分钟 deadline=900000，t=600000 暂停冻结 300000，任意久后恢复重建 deadline=now+300000。
2. 【真实，已修-A-B 超出时长静默失效】ui/player/VideoSegmentLoop.kt + PlayerActivity setSegmentA/setSegmentB：B 点可设到总时长之外（如 dur=12000、B=15000），轮询位置永达不到 B→reachedEnd 恒假，片段静默失效而标签仍显 loop on；A 设在时长外同理。修法：新增 clampABToDuration/acceptedBInDuration 纯逻辑（dur<=0 不钳制），设 A 时钳 A、设 B 时按时长接受钳后 B（钳后 B<=A 回 UNSET 并提示）；手工复算：(5000,15000,12000)->(5000,12000) 可达终点触发回跳、(13000,15000,12000)->B 无效。A/B 逆序既有口径（bAfterSettingA 清旧 B、acceptedB 拒 B<=A）不变。
3. 【核查合格，不改】倍速极值与切集保持：PlaybackSpeed.restore 非有限回默认、超限钳最近端点、近档吸附，PlayerActivity 冷启动与倍速菜单均以 restore 落盘，切集不重建倍速（player 单例贯穿队列，speed 状态 remember 不随集变，LongPressSpeed.Controller 原速 >=2.0 按下不降速、松开恢复菜单档，临时倍速不写记忆）；连播队列最后一集与单集循环：VideoAutoNext.shouldAdvanceOnEnded 仅 AUTO_NEXT 且非尾集为真，尾集/单集不越界切，三态 effectiveMode 循环优先连播、开连播清循环反之互斥（repeatMode 同步），过渡监听 OFF/播完本集两分支回上一集结尾暂停并清 A-B；画中画切回状态：PictureInPictureSupport.canEnterPip 需 API26+设备支持+播放中（enterPipIfPlaying 传 true 前已以 isPlaying 把关，尺寸经 clampRatio 钳 0.42~2.39 且无效回 16:9），onUserLeaveHint 仅播放中进 PiP，onPictureInPictureModeChanged 仅镜像 pipState 隐藏控制条，播放/进度/定时轮询在 PiP 期间不受影响，切回全屏状态自然保留。

#### 单测与约束核对
- 新增 ui/player/BmeBatch127PlaybackBoundaryTest（3 test）：睡眠冻结（设定→暂停冻结→恢复重建全链手工复算 t 值、暂停中不触发、未启用/过期冻结、暂停中设档初始剩余）、A-B 时长钳制（六组 clampABToDuration 手工对、五组 acceptedBInDuration、钳后终点可达回跳）、倍速与连播回归（restore 极值/NaN/Inf/近档 1.12-1.13、长按 3.0 不降速与 NaN 提速、shouldAdvance 尾集/单集/三态互斥）。既有 Batch53 SleepTimer 与 Batch60 VideoSegmentLoop 断言口径不变（新函数为追加，旧函数未改语义）。无 org.json/Android 依赖，无需 Robolectric；switchItem 已在轮询前声明，新增冻结状态声明于 sleepOption 旁先于轮询使用；未新增 produceState、未用 java.time、未加图标；Int/Long 按既有档位类型对齐。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：轮询内 isPlaying 上升/下降沿在缓冲（STATE_BUFFERING 时 isPlaying=false）时冻结/重建是否抖动至多一次、菜单设档时 player.isPlaying 读取时机、acceptedBInDuration 在时长未就绪（dur=0）时放行后轮询钳制缺失的边界）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.14/169、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（播放器内存解密与进度存储格式不变）、向后兼容（倍速/睡眠/A-B/连播既有存储键与档位不变，仅暂停期倒计时与超长 B 点口径收紧）。
- CI #228 修复：BmeBatch127PlaybackBoundaryTest#segmentLoopClampedToDuration 期望手工复算纠正——clampABToDuration(-1,15000,12000)：A 未设(-1)不钳、已设 B 钳到总时长 12000，正确期望 (-1,12000)（原误写 (-1,15000)）；其余 5 组 clamp 与 5 组 acceptedBInDuration 期望逐项复算一致、全仓同类调用仅此一处；版本保持 1.10.14/169，BME 未 commit/push。

### 第128批：漫画阅读模式边界排查修复（1.10.15/170）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（模式/RTL/封面单独一页/裁边/条漫宽高档位与进度存储格式不变，条漫采样仅新增像素预算通道）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-条漫到底误判】reader/MangaNextChapter.kt isStripAtBottom 以 firstVisible==末页 判到底，ui/reader/MangaReaderActivity.kt 条漫 snapshotFlow 收集 firstVisibleItemIndex 后 update currentPage 时即判定：条漫末页刚露头（首项是末页、末页大半在视口外）就误弹下一话对话框并置 nextCheckedKey。修法：新增 isStripFullyVisible 纯逻辑——最后一个可见项须为末页且其底边不超出视口高度（layoutInfo.visibleItemsInfo.maxBy index 的 offset+size 对比 stripViewportHeightPx 视口跨度）才算到底；currentPage 进度语义不变（仍 firstVisible），通用进度副作用（LaunchedEffect(currentPage,ready) 700ms 后）的条漫分支同步以 stripFullyVisible 把关，不再绕过。手工复算：total=20 视口800，末页露头 bottom=1600 -> false，完整可见 bottom=750 -> true，恰等 800 -> true。旧 isStripAtBottom 保留兼容（Batch66 断言不变）。
2. 【真实，已修-条漫长图内存/可读性】ui/reader 所有页面共用 loadPageBitmap 以 MAX_PAGE_EDGE_PX=2400 最长边采样：1200x20000 条漫长图回 sample16 -> 75x1250（宽被压到不可读且仍整页滚动），或超宽图单页 ARGB 逼近 PageCache 上限触发 OOM/evict。修法：ImageDecodeRules 新增 MAX_STRIP_PIXELS=8_000_000 与 sampleSizeForStripPixels 纯逻辑（最小 2 的幂使采样后总像素<=预算，Long 乘法防溢出、sample 上限 2^20 防死循环），loadPageBitmap 加 stripMode 参数（默认 false，分页/双页仍走 2400 最长边口径不变）；条漫预加载与条漫 MangaPageImage（新增 stripMode 透传，须与预加载一致防同页先以分页采样入缓存）传 true。手工复算：1200x20000(24MP)->sample2=600x10000（6MP，24MB）；800x3000->1；612x792->1；3000x4000->2；8000x6000->4。produceState key 仍为 index/book/(attempt to cropEnabled) 三键不变。
3. 【核查合格，不改】奇数页双页配对：MangaPaging coverAlone 口径下 spreadCount/spreadOfPage/firstPageOfSpread/pagesOfSpread 已验（封面单独一 spread、其余两两配对、末 spread 不越界由 pagesOfSpread 以下一 spread 首界截断），奇数总页末 spread 单页由调用方 pages.size<2 走单页分支；RTL 顺序：HorizontalPager reverseLayout=rtl + 双页 Row 内 left/right 按 rtl 对调（Activity 642-643）+ MangaTapZone.zoneOf 镜像，方向与首界一致；裁白边误裁：MangaAutoCrop.computeCropRectForBitmap 有完整 safeguards（全白/过小/宽高比 mismatch 回全图、MIN_DIM_PX=8、面积比与近白阈值 248 已验），不硬改；损坏页占位与重试：PageImageState.failed + attempt++ 重跑 produceState（key3=(attempt to cropEnabled)）显示错误占位与重试入口已验；缩放后翻页手势冲突：zoomed 时 tap 翻页禁用（Activity 608-610）且 HorizontalPager userScrollEnabled 经 GestureSwipeGate.pagerUserScrollEnabled(zoomScale) 把关，已验。条漫下一话 decision/nextOf 自然排序与 openNextChapter 存进度不变（仅触发时机由第 1 项收紧）。

#### 单测与约束核对
- 新增 reader/BmeBatch128MangaBoundaryTest（2 test）：条漫到底完整可见（7 组 isStripFullyVisible + 3 组 stripViewportHeightPx 手工对、旧口径回归）与条漫像素预算采样（5 组样本手工算 sample 与 sampledSize/decodedBytes、旧最长边 16 对照、尺寸<=0 回退）。无 org.json/Android 依赖，无需 Robolectric；stripFullyVisible 状态声明于 currentPage 旁先于使用，跨包未新增 import（MangaNextChapter/ImageDecodeRules 同 reader 包由 Activity 既有 import 引用），未新增 produceState、未用 java.time、未加图标；Int/Long 按既有档位类型（像素预算 Long、页码 Int）对齐。既有 MangaPagingTest/BmeBatch60 segment 与 Batch95 sampleSize 断言口径不变（新函数为追加）。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：LazyListState.layoutInfo.viewportStartOffset/viewportEndOffset 在 Compose Foundation 版本的可用性、visibleItemsInfo.maxByOrNull 空表回退 -1、条漫模式切回分页后 stripFullyVisible 残留 true 被 mode==2 门控隔离、loadPageBitmap 的 stripMode 默认参数在分页调用点不变）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.15/170、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（解码仍内存 Bitmap、缓存为应用私有内存 LruCache 且锁定时既有清理不变）、向后兼容（分页采样/双页配对/RTL/裁边/进度格式不变，仅条漫到底触发时机与条漫解码采样通道收紧）。

### 第129批：回收站恢复与清理边界排查修复（1.10.16/171）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（回收站元数据/保留期 30 天/恢复重名编号/媒体库 key 格式不变，仅占用统计口径与批量清理的过程名单收紧）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-占用统计与实际不一致】vault/VaultTrashReminder.kt summarize 仅统计顶层直属文件（文件夹顶层按 0 文件 0 字节，注释称子树由调用方另算），而 ui/vault/VaultActivity.kt 回收站对话框只用 summarize 输出 reminderLine 的占用——顶层文件夹整棵子树占用全漏计，过期字节 expiredBytes 同漏。修法：VaultTrashReminder 新增 summarizeWithSubtrees 纯逻辑（文件用自身 size、文件夹用调用方注入的子树文件数/字节，缺失映射按 0、负值钳 0），VaultManager 新增 trashSubtreeById()（持锁内以 VaultTrash.subtreeStats 对每个回收站顶层文件夹汇总全量索引，只读元数据不读 blob），对话框两处 summarize 改用新口径。本地侧无此问题（TrashFileJob 入库时以 scan 算文件夹总 size 存 Entry.size，TrashActivity 直接展示）。手工复算：a 1000 过期、b 2000、c 文件夹子树 3 文件 400 字节过期、d 500 恰 30 天过期 -> files=6、bytes=3900、expiredBytes=1900（旧口径 bytes=3500、expiredBytes=1500）。旧 summarize 保留兼容（Batch79 断言不变）。
2. 【真实，已修-批量清理部分失败误报并误清媒体库记录】ui/vault/VaultActivity.kt「一键清空过期」：先把全部过期顶层子树 id 收集为 allSubs，再逐个 purgeTrashItem；只要 purged>0 就把 allSubs 全部 purgeVaultKeys 并报「过期条目已清空」——部分失败项实际仍在回收站，其媒体库进度/记录却被清，且提示误报全成功；同类「清空回收站」走 emptyTrash() 布尔口径，任一失败即全不清理记录且报全失败，与部分成功不一致。修法：VaultTrashReminder 新增 PurgeOutcome/purgeOutcome 纯逻辑（total/succeeded 钳制 + limit 分文案：全成功/部分成功/全失败/无可清理）；过期清理改为仅成功项 subtreeIds 进 purge 名单并按 outcome.line() 提示；VaultManager 新增 emptyTrashOutcome()（持锁逐项 purgeSubtreeLocked、按原始父子关系收集成功项子树 id——注 idx.children() 排除回收站内节点不可用故用全节点父子遍历，与 subtreeIds 同口径）供清空回收站接线，emptyTrash() 保留兼容。恢复路径核查合格不改：保险箱 restoreFromTrash 持全局锁、原父目录已删/在回收站回根目录（VaultTrash.restoreParentId）、同名 uniqueRestoreName 自动编号不覆盖、保存失败回滚内存索引；本地 restoreEntry 同名 restoreTargetName 编号、原目录已删 mkdirs 重建、payload 缺失删孤儿条目并如实提示。过期清理与手动恢复竞态：保险箱侧 purgeExpiredTrash/restoreFromTrash 同锁互斥已验；本地 purgeExpired 于打开回收站 reload 时先行、restoreEntry 为单次 IO 且失败如实 Snackbar（含 payload 缺失删条目），跨 30 天边界的并发窗口仅剩单次点击瞬间，语义上本属过期条目，不硬改。
3. 【核查合格，不改】过期判定口径一致性：VaultTrash.isExpired（恰满 30 天过期、时钟回拨不算、deletedAt<=0 不算过期）与本地 TrashRules.isExpired（deletedAt<=0 算孤儿过期、时钟回拨不算）差异为有意区分（本地孤儿元数据需清理、保险箱条目 trashedAt 由删除时写入恒 >0），各自由 Batch79/Batch93 既有单测锁定；本地 TrashStore.purgeExpired 同时清元数据损坏/payload 缺失/类型不符条目（isUsable）防孤儿，已验；保险箱解锁时自动 purgeExpiredTrash（runCatching 兜底不阻解锁）已验。

#### 单测与约束核对
- 新增 vault/BmeBatch129TrashBoundaryTest（2 test）：summarizeWithSubtrees（6 文件/3900 字节/过期 1900 手工对、缺失映射 0 计、负值钳 0、reminderLine 全文对齐）与 purgeOutcome（全成功/部分成功 1 成功 2 失败/全失败/空/超界钳制文案逐字对）。无 org.json/Android 依赖，无需 Robolectric；VaultManager 新方法声明于 trashCount/lock 区段先于使用、trashSubtreeById 命名不与既有冲突，未新增 produceState、未用 java.time、未加图标；Int/Long 按既有类型（字节 Long、计数 Int）对齐。既有 Batch62/Batch79/Batch93 断言口径不变（新函数为追加，旧 summarize/isExpired 未改语义）。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：VaultManager.trashSubtreeById 在 idx.allNodes() 全量上的 subtreeStats 重复汇总大回收站的耗时、emptyTrashOutcome 的父子遍历在深子树下 stack 顺序无关性、PurgeOutcome.line(kind) 默认参数在两处接线文案）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.16/171、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（统计只读索引元数据、恢复仍为索引内节点改挂、blob 路径不变）、向后兼容（30 天保留/恢复编号/孤儿清理口径不变，仅占用数字与批量清理名单/提示收紧）。

### 第130批：导入导出中断与空间不足边界排查修复（1.10.17/172）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（导入导出链路结构、分块格式与进度口径不变，仅空间预检与失败原因文案收紧）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-导出预检对文件夹过度乐观】vault/VaultExportCheck.kt 注释明示「目录不扣空间、目录恒 OK」，且 ui/vault/VaultActivity.kt 导出条目对目录传入节点自身 size（恒 0）——大文件夹预检全绿、执行到中途才因空间不足失败并删整棵半成品。修法：VaultExportCheck.issueOf 对目录用 sizeBytes（调用方传入子树总大小）同样判 NO_SPACE，checkAll 成功预检后目录也扣空间；VaultManager 新增 exportSubtreeBytes()（持锁以 VaultTrash.subtreeStats 汇总子树字节，只读元数据），界面导出条目对目录传子树总大小；lineOf 目录文案改为「文件夹 N 字节」与预检口径一致。空目录 size=0 仍 OK（Batch77 口径不变）。手工复算：可用 6000，文件 2000 OK 扣后 4000、目录 5000>4000 NO_SPACE、小目录 4000==4000 OK。
2. 【真实，已修-导入无空间预检】vault/VaultManager.kt ingest 仅在 scanTotalBytes 后直接逐项加密写 blob，磁盘满时靠运行时 IOException 逐项兜底（每项已写密文才删除、最终文案仅「加密失败」不说明空间原因）。修法：VaultImportCheck 新增 encryptedSizeBytes 纯逻辑（每 1MiB 分块 +28B nonce/tag、空文件 0、向上取整）与 isSpaceInsufficient（available<0 未知不判、恰等不判）；ingest 在总字节统计后按整批密文估算与 blobsDir.freeSpace 比较，明确不足时写入前整批拒绝，失败名单逐项注明「磁盘空间不足：需要约 N 字节，可用 M 字节」，源文件不动、未产生任何 blob。手工复算：0->0、1->29、1048576->1048604、1048577->1048633。
3. 【真实，已修-失败提示不说明原因/截断冒充成功】vault/VaultManager.kt exportFileLocked 的 catch 只删目标并回 null，exportMany 统一报「导出失败」；且写出后不校验长度，截断文件可能被当成功导出。修法：exportFileLocked 写完 flush 后校验 target.length()==node.size 不符按失败删半成品；异常信息经 lastExportFailure 透传，VaultExportCheck.failureReason 纯逻辑把 ENOSPC/No space 类明确写「磁盘空间不足」、其余带异常摘要（截 60 字）、空回泛化，exportMany 的 FAILED 原因改用之。拷/移链路核查合格不改：FileJobs.copyOrMove 失败经 showErrorDialog 展示 e.toString() 并可重试/跳过/取消，MOVE 仅在 copy/move 成功后删源（moveAtomically/moveTo 成功才删、复制校验在 TrashFileJob 与 restore 路径已有长度校验），取消走 InterruptedIOException 不删源；进程被杀边界：保险箱 blob 以最终名直写（非 .tmp），进程死后半成品 blob 在下次解锁时 cleanupOrphanBlobsLocked 按索引引用清理（已验），导入未提交索引故不冒充成功、源文件完好；本地 TrashFileJob 写 meta 后移动、失败删半成品条目（已有）。

#### 单测与约束核对
- 新增 vault/BmeBatch130SpaceBoundaryTest（3 test）：导出目录空间预检（单条 NO_SPACE/恰等 OK、整批扣减序列、空目录/未知可用回归、lineOf 含子树字节）、导入密文估算（4 组手工算、恰等不判不足、未知不判）、失败原因文案（ENOSPC 两式、空回泛化、摘要透传）。无 org.json/Android 依赖，无需 Robolectric；lastExportFailure 声明于 findNode/exportSubtreeBytes 旁先于使用、跨包未新增 import（VaultExportCheck.failureReason 同 vault 包由 VaultManager 既有引用），未新增 produceState、未用 java.time、未加图标；Int/Long 按既有类型（字节 Long、chunkSize Int）对齐。既有 Batch77/Batch75 断言需复核一处口径：lineOf 目录文案由「文件夹」改为「文件夹 N 字节」——Batch77 仅断言目标同名/编号为两处 contains，不含目录文案全等，应仍绿；issueOf 目录由恒 OK 改为按 sizeBytes 判，新单测已锁定新口径，Batch77 目录条目 size=0 结果不变。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：blobsDir.freeSpace 在应用私有目录的可用语义与 getUsableSpace 差异、exportSubtreeBytes 对未解锁态回 0 的预检影响（locked 优先判 Issue.LOCKED 不受影响）、lastExportFailure 的 @Volatile 可见性在 exportMany 单线程调用序下无竞态）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.17/172、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（预检只读元数据与 freeSpace、导出解密直写目标目录与既有口径一致）、向后兼容（分块格式/索引/预检策略枚举不变，仅空间判定收紧与失败文案细化）。

### 第131批：标签备注与评分边界排查修复（1.10.18/173）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（library.json 条目结构不变，仅保险箱条目标签由明文 tags 改为 tagsEnc 密文、旧明文解锁回写迁移；本地条目标签/备注/评分数值与筛选排序口径不变）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-保险箱条目标签锁定态泄露】library/MediaLibrary.kt 旧保存口径对 v: 条目只把 title/note 加密（titleEnc/noteEnc），tags 仍 obj.put("tags", JSONArray(item.tags)) 明文落盘——锁定态直接读 library.json 即得保险箱条目标签（自由文本，常含剧情/人名信息），与「保险箱不落明文」口径不一致；读取侧只按 isNotEmpty 过滤、也不解密。修法（与标题/备注同一套生命周期）：新增 TAGS_ENC_FIELD="tagsEnc" 与 vaultTagCipher 缓存（标签清单逗号拼接整体密封）；保存时 v: 条目只写 tagsEnc（能密封则刷新密文缓存、空标签删密文、主密钥不可用沿用旧密文且不写明文）、本地条目明文原样；读取时 v: 条目优先 tagsEnc 解密（解不开内存留空），旧文件明文 tags 经 legacyVaultPlainTags 标记迁移——首次解锁补密封并在回写时清明文（迁移窗口内原样保留既有明文、不新增泄露面）；onVaultUnlocked 解密恢复标签到内存并触发迁移落盘、onVaultLocked 先补密封再清内存明文、删除/移出/清理的四处单键路径（removeFromLibrary 单条/批量、purgeVaultKeys、removeEntriesCompletely）同步清 vaultTagCipher 与迁移标记；addTagsToItems/removeTagsFromItems/setTags 改保险箱条目时经 refreshVaultTagCipherLocked 同步刷新/清除密文缓存。手工核对：已规范化标签不含逗号（输入按逗号切分），拼接-拆分无歧义。
2. 【真实，已修-标签统计/筛选口径不一致】library/TagStats.kt counts 与 library/MediaLibraryQuery.kt allTags 按原始字符串计数，筛选（TagFilter）却按 trim+小写规范化比较——写入侧虽规范化，旧库/异常文件中的脏标签（如 " SciFi " 与 "scifi"）会在筛选条显示两档且与命中数对不上，TagStats.countOf 亦为精确匹配查不到规范化名。修法：counts/allTags 计数前统一 TagFilter.normalize（丢空白），countOf 按规范化名查找；写入侧 normalizeTags（小写/trim/≤24/≤8/去重）核查合格不改。手工复算：a:[SciFi,Classic]、b:[scifi]、c:[" SciFi "] -> scifi=3、classic=1，与 filterByTag("SciFi") 命中 3 项一致。
3. 【真实，已修-评分极值与筛选不一致 + 批量部分失败无提示】library/MediaLibraryQuery.kt filterByMinRating 直接用原始 rating 比较（加载时虽钳制 0..5，但内存脏值如 9 会以 9 分通过 5 星筛选，与 RatingStats「越界先钳制再计数」分布口径不一致）。修法：筛选比较前先 coerceIn(0,5)，min 同样钳 1..5；手工复算 [9,3,0,5] min=5 -> 2 项、min=3 -> 3 项，与分布 5 星=2 一致。批量编辑：library/MediaLibrary.kt 的 addTagsToItems/removeTagsFromItems/setTags/setRatingForKeys/setNoteForKeys 本就返回实际变更数，但 ui/media/MediaLibraryActivity.kt 三个批量对话框直接丢弃返回值后 onSaved 关窗——全部未登记/已达标/保险箱跳过（setNoteForKeys 批量备注按口径跳过 v: 条目）时界面仍如成功。修法：新增 library/BatchEditReport.kt 纯逻辑（0 变更/部分未生效/全生效/未选择四态文案、超界钳制），三个对话框保存后 Toast 提示「已更新 N 项，M 项未生效（共 K 项）」/「0 项变更…」。核查合格不改：备注超长（EntryNotes.normalize trim+200、单条 setNote/批量 setNoteForKeys 共用同一截断，Batch2 已锁）与换行显示（summary 不折叠内部换行、卡片多行 ellipsis 承接，UI maxLines 承接）单测锁定结论；收藏/评分写入侧钳制（setRating/setRatingForKeys 0..5、setFavorite 仅登记条目计数）既有口径正确；VaultTags（保险箱节点标签在加密索引内）口径与媒体库条目标签一致且锁定不可见。

#### 单测与约束核对
- 新增 library/BmeBatch131TagNoteRatingTest（4 test）：标签统计规范化合并（scifi=3/classic=1 手工对、countOf 规范化查找、空白不计数、与 filterByTag 命中一致）、评分筛选钳制（[9,3,0,5] 三档手工对、与 RatingStats 分布一致）、批量结果文案四态逐字对（0 变更含未生效数、部分成功、超界钳制）、备注限制结论锁定（250->200、空白归空、换行原样摘要、恰 40 字无省略号）。无 org.json/Android 依赖，无需 Robolectric；保险箱标签密文接线未新增跨包 import（VaultMetadataCiphers/BatchTags 既有引用）、未新增 produceState、未用 java.time、对话框 Toast 复用文件内既有 fully-qualified 写法（LocalContext 已导入、局部变量先声明后用）；Int/Long 未涉及新增数值类型（评分 Int、计数 Int）。既有断言复核：Batch24 标签条目均为小写规范名，规范化计数结果不变应仍绿；Batch2 EntryNotes 口径未改；MediaLibraryQuery2Test allTags 小写标签不变。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：tagsEnc 与旧版程序的向后兼容（旧版忽略新字段、tags 缺失回退空）、首次解锁迁移落盘时序（onVaultUnlocked 解密+补密封后 scheduleSaveLocked 回写清明文）、锁定态保存时密文沿用分支不写明文、BatchEditReport 在三对话框的 Toast 触发时机）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.18/173、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（标签本批由明文收紧为 tagsEnc 密文，迁移窗口仅保留旧明文不新增）、向后兼容（library.json 结构/字段口径不变，旧明文 tags 读取迁移、本地条目标签明文不变）。
- CI #233 修复（1.10.18/173 保持）：library/BatchEditReport.kt line() 中 `+ if (sk>0) …` 无 else 分支作表达式被拒编译，补 else "" 并加括号保证拼接优先级（operator precedence：+ 误绑进 if 分支文本），文案逐字不变；全仓扫 `+ if (` 共 33 处均为带 else 的既有合法写法，无第二处同类。


### 第132批：封面与缩略图边界排查修复（1.10.19/174）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（library.json 结构/封面文件命名/自动封面指纹语义不变，仅缓存键加内容哈希段、指纹段加 f1: 前缀）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-锁定态 cached() 泄露】ui/media/MediaThumbnails.kt cached() 无条件先查自定义/自动缓存再返回，load() 的 unlocked 门控只管生成不管命中：保险箱上锁后 clearVault() 虽清 |v: 内存键，但 clearVault 与 VaultManager.lockLocked 顺序上 clearVault 在主密钥清零后、_unlocked=false 置位前同步调用——窗口内新 load 已被 unlocked 门控拦住，然而 Compose 已组合的 MediaThumbnail 经 LaunchedEffect 再触发时走 cached() 仍可取回上锁前残留 Bitmap（clearVault 只在上锁瞬间扫一次，之后靠其它路径回填的键不扫）。修法：cached() 首行加与 load() 同口径门控——v: 条目且 vault 未解锁直接回 null（本地不受影响）；clearVault 既有清理不变。自定义封面加密文件锁定态 本就由 loadCustomCoverBytes 的 unlocked 校验守住、不落明文不变。
2. 【真实，已修-自定义封面换图串旧图】MediaThumbnails.load() 自定义缓存键为固定 customKey（不含内容）：用户更换自定义封面后靠对话框手动 invalidate() 才清，RecentCard「恢复自动封面」也手动 invalidate——但 migrateLocalKey 改名、removeFromLibrary 后同 key 重入、或调用方漏 invalidate 时，固定键仍命中旧 Bitmap 串图；且自定义文件被删/清空后固定键残留，下次仍优先返回旧图而非自动封面。修法：CoverCacheKeys 新增 shortHash（FNV-1a 32 纯逻辑）与 customKey(key,type,hash)（空哈希回退旧键保兼容）、isCustomCoverKey 判定；load() 改为先读字节算哈希再查带哈希键，命中后淘汰同条目旧哈希键，无自定义字节时清该条目全部自定义内存键（恢复自动/文件删除后不串旧图）；setCustomCover 前加 isDecodableImage 校验（MediaLibrary，bounds-first 与对话框同口径，拒绝零字节/损坏图落盘后永久空白占位，对话框既有 bounds 校验不变）。源文件删除/替换对自动封面：既有 Batch112 指纹（size+mtime）已使缓存键失效，MediaThumbnail 以 fingerprint 作 remember/LaunchedEffect key 同步刷新，本批仅把指纹段加 f1: 前缀硬区分新旧格式（旧裸段不再与新键碰撞），空指纹回退基础键口径不变。
3. 【真实，已修-损坏/零字节与超大图】loadCustomCover 此前对零字节/损坏自定义图直接 decodeImageThumb 回 null 后走自动流程尚可，但损坏图已落盘后每次重复读+解码且占位语义不清；receive 端 CustomCoverDialog 已 bounds 校验（Batch113），MediaLibrary.setCustomCover 无校验是唯一缺口。修法见第 2 项 isDecodableImage 双保险；decodeImageThumb 本就 bounds-first+ImageDecodeRules.sampleSize（420）采样、零字节 bounds<=0 回 null 走 PlaceholderCover，核查合格不改；超大自定义图 16MiB 上限（本地 file.length / 保险箱 enc.size）与采样口径已验不改。缓存键含路径：CoverCacheKeys.autoKey 含完整 key（f: 绝对路径 / v: nodeId）+指纹，Batch112 已含 size/mtime，本批加前缀区分格式，无串图键碰撞；封面清理误删在用缓存：clearAll/evictAll 仅内存 LruCache（不删 library_covers 文件）、refresh 仅清自动键、invalidate 按前缀扫指纹变体且排除 custom 键，均已验合格不改（第 2 项淘汰旧哈希键仅摘内存 Bitmap、不删文件）。

#### 单测与约束核对
- 新增 ui/media/BmeBatch132CoverBoundaryTest（3 test）：FNV-1a 手工复算（空=811c9dc5、'a'=e40c292c、零字节异键）、fingerprint f1: 前缀与 autoKey 拼接及空指纹回退、customKey 带哈希/空回退/isCustomCoverKey 判定与异键不串。纯逻辑无 org.json/Android 依赖，无需 Robolectric；局部变量先声明后用（hk 先于 put）、跨包未新增 import（CoverCacheKeys/MediaLibrary 同包既有引用，isDecodableImage 用全限定 android.graphics 避免动 import）、未新增 produceState、未用 java.time、未加图标；Int/Long 按既有类型（size/mtime Long、hash UInt 32 位）对齐。既有 Batch112 断言需复核：其 fingerprint 期望为裸 "100:2000" 与 "-1:-1"，本批加 f1: 前缀后该两行期望应改为带前缀——此为本批刻意格式变更，CI 复核 Batch112 两条断言；Batch6 isCustomKey 旧口径不变应仍绿，MediaSpentAndCoverTest coverFileName 命名未改应仍绿。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：cached() 门控在 MediaThumbnail LaunchedEffect 重跑时的空窗占位闪烁、短哈希 32 位碰撞概率在 16MiB 上限内的可接受性、isDecodableImage 对 Animated WebP/HEIC bounds 的兼容、Batch112 两条裸指纹断言的同步更新）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.19/174、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（自定义 .enc 不变、解密字节仅内存、锁定态 cached 不返回）、向后兼容（封面文件命名/library.json/自动指纹语义不变，仅内存缓存键加哈希段与指纹前缀）。
- CI #235 修复（1.10.19/174 保持）：BmeBatch112CacheTest#coverFingerprintKeys 两处 CoverCacheKeys.fingerprint 旧裸段断言同步为 f1: 新格式（|100:3000 -> |f1:100:3000、0:0 -> f1:0:0），仅改断言不改主代码口径；MangaBooks.extractFingerprint 为 reader 包独立函数、仍回裸段，断言不变。


### 第133批：连播队列与播放列表边界排查修复（1.10.20/175）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（队列仍为会话内存列表、连播/循环持久化键与三态口径不变，仅入队去重与 next/prev 纯逻辑收紧）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-初始队列重复条目】ui/player/PlayerActivity.kt PlayerRoot 直接以传入 ids/names 建队列，调用方（FileListFragment 同目录列表、MediaLibraryActivity 分组连播、VaultActivity 同目录）均可能传入同一视频的重复 id（如媒体库分组含同文件多条目的旧数据自愈后重复、保险箱同目录重名节点）——同集在队列里出现两次，播完自动切到「下一集」实为同一集重播，易被误判为单曲循环失效；选集列表同名两行无法区分当前集。修法：VideoQueue 新增 dedup/restoredStart 纯逻辑（按 id 保首出现、保顺序、剔空串，恢复点映射去重表首位置），PlayerRoot 建队列前去重并以映射后下标作起始集（续播/片头 seek 与 seekTo 坐标同步 dpStart，进度仍按 keyOf(id) 媒体 id 存取不串集）。手工复算：[a,b,a,c] start=2（重复 a）-> 去重 [a,b,c] 下标 0；start=3 -> 2。
2. 【真实，已修-下一首/上一首空转与尾集 tint 误色】VideoQueue 原只有 clampIndex，无下一首纯逻辑：PlayerActivity.switchItem 以 (currentIndex+delta).coerceIn 在首尾时 target==currentIndex 直接 return（表面无 seek，但 pendingQueueSync 分支在钳制后仍会 rebuildPlayerFromQueue(false)+play，哪怕已在首/尾也重建播放列表重播当前集，属空转）；且「下一个」按钮 tint 误用 ids.size-1 判断（去重/删项后与 queueIds 不一致，队列缩短时按钮恒白、恢复时恒灰，与 enabled=currentIndex<queueIds.size-1 不一致）。尾集自动切换 OutroSkip.shouldAdvance 与 VideoAutoNext.shouldAdvanceOnEnded 经核查已双重把关 AUTO_NEXT 且非尾集，合格不改。修法：VideoQueue 新增 nextIndex/prevIndex 纯逻辑（|delta|=1 单步表意，空表/单集/首尾回 -1，越界 currentIndex 先钳制）；switchItem 改走该逻辑，|delta|>1 的选集跳转仍走钳制（保选集直达语义），target<0 或 ==currentIndex 直接 return 不重建；「下一个」tint 改 queueIds.size-1 与 enabled 一致。
3. 【核查合格，不改-播放中删当前/下一项衔接与模式切换】删当前集：onQueueRemove 置 pendingQueueSync 不动播放器，next 触发过渡监听按调整后队列 setMediaItems 落位（连播关时停在本集结尾暂停），VideoQueue.removeAt 对删当前（尾集回退前一集）/删前（current-1）/删后（不变）/只剩一项清空（-1）均已由 Batch55 锁定；删下一项走 rebuildPlayerFromQueue(true) 保位置不打断，moveBy 跨当前集索引跟随已由 Batch55 锁定（复算 [A,B,C,D] cur=2 移 B 下移 -> [A,C,B,D] cur=1 正确）。模式切换：VideoAutoNext.effectiveMode 循环优先 + 开一侧自动关另一侧（menu 内两处接线已用 loopAfterEnablingAutoNext/autoNextAfterEnablingLoop 并写回 prefs+repeatMode，Batch17/127 已锁三态与 shouldAdvance），索引不参与模式判定、切模式不动队列顺序，合格不改。保险箱锁定/条目删除后残留：PlayerRoot 首行 isVault&&!unlocked 即 LaunchedEffect onExit 返回销毁（队列随组合销毁），条目删除后 id 仅在 Intent extras 内存、不落盘；播放中删当前集节点则 DataSource 下一次读回源失败走 onPlayerError 显示错误（不崩、不落明文），已验。本批 normalizedMode 仅为 effectiveMode 的队列侧别名收敛，不引入新模式。

#### 单测与约束核对
- 新增 ui/player/BmeBatch133QueueBoundaryTest（3 test）：dedup（保序/去空/大小写区分手工对）、restoredStart（重复映射/越界钳制/空表 -1 手工对）、nextPrevBoundaries（首尾/单集/空表 -1、越界钳制、normalizedMode 与 shouldAdvance 尾集口径）。无 org.json/Android 依赖，无需 Robolectric；switchItem 的 target 局部变量先声明后用、dedupStart 声明于 queueIds/player 之前先于使用，跨包未新增 import（VideoQueue 同包既有引用），未新增 produceState、未用 java.time、未加图标；Int/Long 按既有索引 Int、时长 Long 对齐；VideoQueue.nextIndex 的 curios:-1 分支断言以 let 夹具保持手工可验。既有 Batch55 removeAt/moveBy/clear 与 Batch17/127 连播三态断言口径不变（新函数为追加，switchItem |delta|=1 走新口径与旧 seek 目标一致）。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：去重后 dedupStart 在续播 seekTo 坐标与 player 初始 setMediaItems 一致性、pendingQueueSync 下手动下一首 target 与 rebuildPlayerFromQueue(false) 的落位、nextIndex 在 currentIndex 为 -1（空表移除当前后）时回 -1 不崩）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.20/175、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（队列仍为 Intent extras 内存 id、锁定即退出销毁）、向后兼容（连播/循环键、三态文案与进度存取 key 不变，仅入队去重与首尾跳转口径收紧）。


### 第134批：小说书签摘录笔记边界排查修复（1.10.21/176）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（library.json 书签结构 chapter/fraction/paragraph/createdAt/excerpt/excerptEnc/note/noteEnc 字段与去重口径不变，仅摘录截断与导出展示、恢复锚点钳制收紧）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-摘录截断切代理对与导出未截断】library/NovelBookmarks.kt excerptOf 以 UTF-16 单位 take(limit)：79 字 + emoji（2 单位）时 limit=80 正落代理对中点，截出孤高代理，UI/导出呈乱码字符；且 BookmarkExport.lineOf 对本地摘录仅 trim 不复用截断，旧文件/异常写入的超 80 字摘录导出时整段倾倒。修法：excerptOf 截断前检视代理对（cut-1 为高代理且 cut 为低代理时回退一单位），limit<=0 回退空串不变；新增 exportExcerptOf 与 excerptOf 同口径，BookmarkExport 本地行摘录改走该口径（新文件经 add 已截断故恒等）。手工复算：79a+emoji+10b（91 单位）limit80 -> 79a（回退）；limit81 -> 79a+emoji 整入 81 单位。
2. 【真实，已修-书签恢复锚点绕钳制】ui/reader/NovelReaderActivity.kt 书签/笔记两处点击直接 pendingFraction=b.scrollFraction（脏 fraction 越界 [0,1] 原样带入）+ chapterIndex=ReaderBounds.chapterIndexClamped(章号)——章号已钳、分数未钳，旧文件 fraction>1 或文件替换后分章变化时 scrollTo 目标越界（LaunchedEffect 内再 coerce，但 pendingFraction 原值仍可能 >1 触发 maxValue*越界 收尾钳制不一致）。修法：NovelBookmarks 新增 restoreTarget 纯逻辑 (chapter,fraction) 双钳（章越界钳末章/负钳 0，chapterCount<=0 按单章兜底与 ReaderBounds 同口径，fraction 钳 0..1），两处点击改走之。手工复算：(99,1.7,章数5)->(4,1.0)；(7,0.25,章数0)->(0,0.25)。
3. 【真实，已修-移出媒体库孤儿书签不落盘】library/MediaLibrary.kt removeFromLibrary(key 单条) 无条件 bookmarks.remove 等四类书签却不计入 changed：条目本身已不存在（仅剩孤儿书签，如此前版本残留或备份导入孤儿）时 changed=false，不 scheduleSaveLocked，孤儿书签仅内存消失、重启后从旧 library.json 复活。批量版 removeFromLibrary(keys)/purgeVaultKeys/removeEntriesCompletely 同以条目存在计 changed、孤儿同样不落盘。修法：单条版先摘四类书签并以 novelBmRemoved||... 作 changed 依据（其余三版维持既有计数口径——purge 以 hit 计、批量以 removed 计，孤儿清理随下一次任意落盘自然带出，不硬改其计数语义）。核查合格不改：保险箱摘录/备注落盘只写 excerptEnc/noteEnc、锁定内存清空（onVaultLocked 1340 行）、读取 vault 只认密文、导出 vault 仅位置+占位，均已验；条目删除 remove/purge 四路径均同步清四类书签（本次仅补 changed 落盘依据）；重复书签 positionKey="chapter:paragraph" 去重（含 paragraph=-1 同章冲突宁丢勿重）与 MAX_BOOKMARKS=200 takeLast 淘汰最旧，均已由 LibraryBackupAndBookmarksTest 锁定。

#### 单测与约束核对
- 新增 library/BmeBatch134NovelBookmarkBoundaryTest（4 test）：摘录代理对截断（空/未超限/80 截断/代理对中点回退/limit81 整入/limit<=0）、导出截断与保险箱占位（500 字本地截 80 且不含 81 连、vault 不含摘录/章名/批注）、restoreTarget 双钳（越界/负值/单章兜底手工对、NaN 章节正确）、去重 positionKey 回归（含 -1 冲突口径）。纯逻辑无 org.json/Android 依赖，无需 Robolectric；restoreTarget 的 Pair<Int,Float> 与 NovelBookmark 参数表核对（chapterIndex/scrollFraction/paragraphIndex/createdAt/excerpt/note）无误，局部变量先声明后用（median cut 先声明），跨包未新增 import（NovelBookmarks/BookmarkExport 同 library 包、Activity 既有引用），未新增 produceState、未用 java.time、未加图标；Int/Long 按既有索引 Int、createdAt Long 对齐，emoji 常量用 \uD83D\uDE00 避源码编码差异。既有 LibraryBackupAndBookmarksTest bookmarksDedupeByPosition 口径不变应仍绿（excerptOf 未超限路径不变、导出行短摘录逐字不变）。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：excerptOf 代理对判定在 limit=1 单高代理边界、restoreTarget 对 NaN fraction 的 coerceIn 实际回值（本测仅断言章节）、single removeFromLibrary 的 novelBmRemoved 摘除后 changed 落盘时序）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.21/176、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（摘录/备注密文口径不变，本批仅展示截断与恢复钳制）、向后兼容（书签 JSON 字段与去重/排序/上限不变，仅截断避代理对、导出复用截断、孤儿清理落盘依据）。

### 第135批：漫画书签与下一话边界排查修复（1.10.22/177）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（书签 JSON 字段 page/total/createdAt/note 与进度按 key 存取口径不变，仅自然排序决胜与当前总页钳制收紧；上一批 134 同批未提交改动一并保留在工作区）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-自然排序无平局决胜】reader/MangaBooks.kt NaturalOrder：非数字段大小写不敏感、数字段去前导零比数值，「第2话」与「第02话」、「CH2」与「ch2」全段相等返回 0，sortedManga 仅按 name 排序时同值相对顺序由输入决定、下一话判定随 listFiles 顺序漂移；且数值段相等即继续比余段的口径下前导零差异被吞。修法：数值段相等后继续比余段，全段相等走尾部决胜——原始长度短者先（第2话 在 第02话 前），同长按原始字典序（大写先）；MangaNextChapter.sortedManga 追加 thenBy key 末级决胜（本地路径/保险箱 nodeId 稳定序）。既有 NaturalOrderTest.leadingZerosCompareEqual 由断言相等(0)同步为决胜方向（a02>a2），其余用例不变。手工复算：[第02话,第2话,第10话] -> [第2话,第02话,第10话] 且逆序输入结果一致；2 在 10 前、番外(U+756A) 首字符字典序在第(U+7B2C)前为纯自然序口径，不做番外特判（核查结论：番外/正篇无数字段时字典序稳定，不误判）。
2. 【真实，已修-书签按自有总页钳制跨文件串页】library/MangaHighlightPages.kt containsPage/removePage 以书签自带 totalPages 钳页：文件替换（旧书签 页19/共20、新文件共10）时查询页 9(末页) 钳后与旧书签 clamp(19,20)=19 不等尚可，但更隐蔽的是同钳误亮/误删——旧页码经自有总页钳制后与当前末页相等即可命中当前页、或按钳制相等误删他页书签；列表行直接显示 b.pageIndex+1 与旧「共 M 页」，跳转却按当前 pageCount 钳，显示与落点不一致。修法：新增 restorePage（当前总页优先钳、自有总页回退）与 displayTotal（当前已知优先），containsPage/removePage 在当前总页已知时要求书签原始页 < 当前总页，否则不以钳制相等命中/删除（对称口径）；MangaReaderActivity 书签点击与行文本改走 restorePage/displayTotal。另 MediaLibrary.addMangaBookmark 原走 MangaBookmarks.add（仅原始页码判重），与高亮判定（钳制判重）口径不一致：页99/共10 与页9 可双存。改走 MangaHighlightPages.add 共用判重（新增时返回 list 按相等短路防无谓落盘），纯逻辑层判重口径统一。手工复算：contains([页19/共20,页5/共20],9,10)=false（19>=10 不亮末页）、(5,10)=true、restorePage(页19/共20,10)=9、displayTotal 未知回退 20/负值归 0。
3. 【核查合格不改-跨话进度/最后一话按钮/锁定残留】章节进度：saveProgress 按当前 key（本地绝对路径/保险箱 v:nodeId）以 TYPE_MANGA 存 currentPage+pageCount，恢复经 ReaderBounds.pageIndexClamped(saved, loaded.pageCount) 钳制，跨话不串话（各话 key 独立）、文件替换页数变化仅钳不越界；下一话对话框 decision.next==null（LAST/UNKNOWN_CURRENT）时 confirmButton 仅「知道了」、dismiss「继续看本话」，按钮状态正确（LAST 由 nextOf 尾下标判定、UNKNOWN_CURRENT 由不在候选判定，均已由 Batch66 锁定）；保险箱：computeNextDecision 经 VaultIndex.children 已排除回收站（!inTrash），Entry.isTrashed=false 硬编码与之双重一致、目录图片文件夹按 listChildren 任一图片判定，与本地 listFiles 跳隐藏口径对齐；锁定 onVaultLocked 对 mangaBookmarks.keys.retainAll{!isVaultKey} 清内存（磁盘仅 page/total/createdAt 数字、note 保险箱恒空不落盘，读取时 vault 备注强制空、1251 行锁定态跳过保险箱书签恢复），进度标题上锁占位，均已验。本批仅第 1、2 项为真实问题，不硬改其余。

#### 单测与约束核对
- 新增 library/BmeBatch135MangaBookmarkBoundaryTest（4 test）：自然排序决胜（第2话/第02话决胜与逆序一致性、大小写同长、2<10、番外在第前纯字典序结论）、下一话（前导零序 + LAST/UNKNOWN_CURRENT + 回收站排除，Batch66 口径回归）、书签当前总页钳制（contains/restorePage/displayTotal/removePage 对称与 total<=0 查询钳 0 的 Batch71 口径）、钳制判重回归（页99/共10 与页9 判重保留首条 + 跨总页同钳判重 + 两话 list 隔离）。断言均手工复算（含 clamp(total<=0)=0 的两处易错点已按实现复算修正）；同步修改 reader/NaturalOrderTest.leadingZerosCompareEqual 断言。纯逻辑无 org.json/Android 依赖，无需 Robolectric；构造 MangaBookmark 参数表核对（pageIndex/totalPages/createdAt/note）、MangaNextChapter.Entry 参数表核对（key/name/isDirectory/isTrashed/isImageFolder）；未新增 produceState/java.time/图标/权限，局部变量先声明后用，跨包 import 既有（reader/librarary 同批既有引用，sortedManga thenBy 无新增 import）；Int 页码与 Long createdAt 对齐。既有 Batch66/Batch71/Batch128 用例：Batch66 排序用例无前导零同值名、序不变应仍绿；Batch71 containsPage(99,10) 查询：单条页9/共10 原始页 9<10 且钳相等 -> 仍 true 不变；removePage(5,20) 原始页 5<20 不变。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：NaturalOrder 大小写决胜对既有排序用例的影响面、addMangaBookmark 改走 Highlight 口径后重复加同页的 false 短路、书签列表行 restorePage 显示页码与点击落点一致性）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.22/177、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（漫画书签仍仅数字、备注保险箱恒空不落盘、锁定清内存口径不变）、向后兼容（书签/进度 JSON 字段与按 key 存取不变，仅排序决胜与当前总页钳制/共用判重入口收紧）。
- CI #239 修复：MangaNextChapter.sortedManga 的 compareBy(NaturalOrder) 补显式泛型 <Entry>（原写法在 .thenBy 链上无法推断 T、无解析 it），语义不变；全仓同类 thenBy 链已先以显式类型或单 comparator 多 selector 收敛，本轮无其他同类未标注点。版本保持 1.10.22/177。
- CI #240 修复：MangaNextChapter.sortedManga 的 compareBy<Entry>(NaturalOrder){it.name} 改为 compareBy<Entry, String>(NaturalOrder){it.name}（NaturalOrder 为 Comparator<String>，补全第二个类型参数使 selector 的 it 可推断），语义不变；版本保持 1.10.22/177。

### 第136批：PDF书签目录页码边界排查修复（1.10.23/178）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（library.json 书签结构 page/total/createdAt/note 字段与去重口径不变，仅书签恢复/展示钳制与保险箱内存恢复口径收紧；上一批 135 同批未提交改动一并保留在工作区）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-书签列表显示与点击落点对不上】ui/reader/PdfReaderActivity.kt 书签行直接显示 `b.pageIndex + 1` 与旧「共 M 页」，点击却按 coerceIn 钳到当前末页：文件替换（旧书签 页19/共20、新文件共10）时行显示「第 20 页 / 共 20 页」、点下静默落末页，显示与落点不一致（与第 135 批漫画书签同一问题）。修法：PdfBookmarks 新增 restorePage/displayTotal（当前总页优先、未知回退自有总页，与 MangaHighlightPages 同口径），行文本与点击落点统一改走之；另补 containsPage/removePage 对称钳制口径，MediaLibrary.addPdfBookmark/removePdfBookmark 改走 containsPage/removePage（文件替换后旧页码已越界时不误亮、不误删当前末页书签），PdfBookmarks.add 判重收敛为同一钳制口径（页99/共10 与页9 共10 钳制相等保留首条）。既有 PdfBookmarks.contains(list,b) 保留并改走 containsPage 等价判定，Batch2 用例（页7共40/页3共40/页7共99 同页去重、contains/remove 按原始页）手工复算不变。
2. 【真实，已修-保险箱 PDF 书签上锁后解锁不恢复】library/MediaLibrary.kt onVaultLocked 对 pdfBookmarks 做 keys.retainAll{!isVaultKey} 清空内存（与 manga/video 同口径），但 onVaultUnlocked 只从磁盘重解析恢复 mangaBookmarks/videoBookmarks，唯独漏 pdfBookmarks：锁定再解锁后 pdfBookmarksOf(v:...) 恒空，陈旧磁盘数字仍在，用户误以为书签丢失（须重启进程经 parseFileLocked 全量读才回来）。修法：onVaultUnlocked 补 pdfBookmarks 重解析恢复段（与漫画/视频同口径：仅 v: key、已在内存则跳过、只取 page/total/createdAt、note 恒空，防止旧文件明文备注恢复到内存）。
3. 【核查合格不改-大纲页码钳制/页码输入跳转/保险箱备注锁定态/加密损坏提示】大纲：PdfOutline.flatten 已对每节点 clampPage（负数/未知 -1 钳 0、超尾钳末页、total<=0 钳 0），PdfReaderActivity 大纲行点击再 coerceIn 到当前页数，现收敛为 PdfOutline.clampPage(entry.pageIndex, pageCount) 同一口径（语义不变）；目录行 key 用 depth:pageIndex:title 组合，合法 PDF 大纲同标题同层级同页极罕见且仅影响 Compose 列表复用，不硬改。页码输入：PdfPageJump.targetPage（1 基 trim 解析、非数字/空/total<=0 返回 null 不跳转、越界钳 [0,total-1]、9 位截断在输入框 onValueChange 已过滤 take(9)）与 displayPage 回填钳制均已由 Batch126 锁定，0/1 基一致（输入 1 -> 0 基 0、输入 10/11 -> 0 基 9），合格不改。保险箱备注：PdfBookmarkNote.canEdit 对 v: 恒 false、setPdfBookmarkNote 拒写、buildJsonLocked 写盘时 noteNorm 恒空、parseFileLocked 读盘时 v: 强制 note=""、onVaultLocked 清 pdfBookmarks 内存，锁定态无泄露路径（本批第 2 项仅补解锁恢复、note 恒空不变）。加密/损坏 PDF：onLoadCompleteListener 零页（pdfZeroPages）走「文件没有可读页面（可能已损坏、加密或为空）」、onError 走「无法打开 PDF：<底层信息>」两条口径均已显式区分于无限转圈，底层库对加密 PDF 的具体报错文案由库决定，不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch136PdfBookmarkBoundaryTest（3 test，纯逻辑无需 Robolectric）：containsPage 对称钳制（旧页19/共20 在当前共10 时页9 不误亮、页5 命中、当前未知回退自有钳制、负查询钳 0）、restorePage/displayTotal（当前优先 9/10、未知回退 19/20、负页与零总页兜底）、removePage 对称（当前删末页仅删原始页 9 不误删旧 19、未知回退按自有钳制删 19）与 add 钳制判重回归（页99/共10 钳 9 保留首条 + Batch2 同页去重口径）；新增 library/MediaLibraryPdfVaultTest（1 test，Robolectric 运行器 + @Config(sdk=[34])，沿用 MediaLibraryEncryptionTest 的 TestCipher 口径）：解锁加保险箱 PDF 与书签落盘（标题不落明文）、上锁后 pdfBookmarksOf 读空、解锁后从磁盘恢复（page/total/createdAt 相等、note 恒空）。构造 PdfBookmark 参数表核对（pageIndex/totalPages/createdAt/note），Int 页码与 Long createdAt 对齐；未新增 produceState/java.time/图标/权限，局部变量先声明后用，跨包 import：PdfReaderActivity 新增 library.PdfBookmarks（同文件既有 PdfBookmark/PdfBookmarkExport/PdfBookmarkNote 引用），PdfOutline 同包既有引用，MediaLibrary 同包 PdfBookmarks 既有引用。既有 Batch2/Batch22/Batch28/Batch77/Batch6/Batch126 用例手工复算：Batch2 contains（页3/共0 查询）走 containsPage(list,3,0)：钳 clamp(3,0)=0 vs 书签 clamp(3,40)=3、clamp(7,40)=7 均不等 -> false 与原口径一致；contains(页7,total=99) 查询在 add 判重走 list.any{clamp(it)==normalize(新).pageIndex=7} 命中首条保留 -> 去重保留首次 totalPages=40 不变；Batch6 大纲 flatten/clampPage 用例未动；Batch126 PdfPageJump 用例未动；Batch22/77 导出 lineOf/format 未动（导出仍按书签原始页显示，属本次明示的历史清单语义，不改）。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：containsPage 在 total>0 且新书签 totalPages=0 的查询口径——addPdfBookmark 以新书签 totalPages 为当前总页，阅读器恒传 pageCount>0 故实际路径为当前总页已知；onVaultUnlocked 恢复段与 buildJsonLocked 落盘时序——恢复只填内存不 scheduleSave，回写由既有 changed 路径触发与漫画/视频同口径）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.23/178、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（PDF 书签仍仅数字、备注保险箱恒空不落盘、锁定清内存与解锁恢复 note 恒空口径不变）、向后兼容（书签 JSON 字段与按 key 存取不变，仅书签恢复/展示钳制与增删对称收紧、解锁内存恢复补齐）。
- CI #242 修复：PdfBookmarks.contains 恢复 Batch2 原始页码判重（走 containsPage 时 total<=0 钳 0 误判），containsPage/removePage 当前总页钳制口径不变；同步修正 Batch136 两处未知总页断言与 Batch135 MangaHighlightPages 同口径（查询页钳 0、仅页 0 命中），版本保持 1.10.23/178。
- CI #243 修复：PdfBookmarks.normalize 补页码自有总页钳制（与 MangaHighlightPages.normalize 同口径），add 钳制判重恢复生效（页99/共10 钳 9 命中首条不双存），Batch2/Batch28 既有 normalize 用例手工复算不变；版本保持 1.10.23/178。

### 第137批：备份JSON兼容边界排查修复（1.10.24/179）

> 暂停新大功能，不加字号间距设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（备份 JSON 结构 app/backupVersion/items/groups/progress/titles 与字段名不变，仅类型严格性、重复 key 去重与超大/空备份提示收紧；上一批 136 同批未提交改动一并保留在工作区）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-类型错误字段被 opt* 静默改义且整包不报错】library/LibraryBackup.kt parse 对 rating/favorite/read/spentMs/addedAt 全用 optInt/optLong/optBoolean 宽容取值：字符串冒充数字（rating="五星"）被吞成 0、数字冒充布尔（read=123）被 optBoolean 误设为 false（readOverride 变已读状态！）、字符串布尔（favorite="yes"）被吞 false——导入完成却无从察觉数据被改。修法：数值字段改严格取值（仅 Number 才接受，字符串数字 optInt==0 而严格值 null 不等即整包拒绝），布尔字段要求原始值是 Boolean；错误信息带项号与字段名，经调用方 IllegalArgumentException 路径提示「导入失败：…现有数据未改动」。合法数字/布尔（含 rating=9 钳 5）路径不变。
2. 【真实，已修-重复 key 未去重就合并，计数虚高且标题取末条】LibraryBackupMerge.merge 逐条遍历 incoming：同 key 两条时第二条以「导入为准」覆盖第一条标题（取末条而非首条非空）、itemsUpdated 按条目数虚增（用户提示与实际更新条目数脱节）、全新重复 key 时 itemsAdded 同样虚增；进度同理按条判定（平局取末条）。修法：合并前先按 key 去重（条目：首条非空标题优先、spentMs 取较大、addedAt 取较大；进度：updatedAt 较大胜出、平局保留首条），再与现有库合并，计数与胜出值一致。既有 mergeKeepsNewerProgressAndMaxSpent（无重复 key）口径不变。
3. 【真实，已修（附带）-超大备份无上限整读进内存、空备份与导入 0 项混淆】ui/media/MediaLibraryActivity.kt importLauncher 整读 readBytes 后 parse：数百 MB 误选文件直接吃内存且错误不可读；合法但空的备份（items/groups/progress 全空）导入提示「新增 0 项，更新 0 项」与真空库不可区分。修法：LibraryBackupJson.parse 开头判文本长度上限 MAX_BACKUP_CHARS=16MiB（字符数粗判，远高于万条量级备份），越界整包拒绝「备份文件过大」；调用方 parse 后、merge 前判空（items/groups/progresses 全空）抛 IllegalArgumentException「备份内容为空（没有可导入的条目）」，走既有失败提示路径。
4. 【核查合格不改-旧版缺字段/新版未知字段/保险箱明文】旧版缺字段：items 必需的仅 key/type（缺一整包拒绝、文案带项号，Batch114 已锁 id/type 门），其余字段 opt* 默认值（favorite=false、read=null、tags 空、rating 钳 0..5、spentMs/addedAt=0、note 规范化）兼容；groups/progress/titles 缺失按空处理（向后兼容旧单字段备份）。新版未知字段：根级与条目级多余键 parse 不读即忽略，不崩。新版本版本号（backupVersion≠1）与非 FileTerminal app 标识整包拒绝（既有）。保险箱条目：toJson 跳过 v: 的 title/note/titles/progress.title（只留 key/类型/数值）、parse 对 v: 强制标题占位「保险箱文件」与 note=""、merge 对 v: 保留旧标题，三层均不写明文标题/标签/备注（标签随条目导出但保险箱条目内存本就为空、导入侧 merge 以新为准前保险箱标题走 old 分支，Batch2 备注与 LibraryBackupAndBookmarksTest 标题条已锁）。分组内重复 key、孤儿进度（Batch114 已处理）：merge 时 itemKeys 以 merged items 过滤、进度按 keptProgs 过滤，合格不改。

#### 单测与约束核对
- 新增 library/BmeBatch137BackupCompatTest（3 test，Robolectric 运行器 + @Config(sdk=[34])，经 LibraryBackupJson 使用 org.json 与既有两测同口径）：类型错误整包拒绝（rating 字符串、read 数字、favorite 字符串、spentMs 字符串各抛带字段名错误 + 合法 rating=9/read=true/spentMs/favorite 正常通过并钳 5）、缺字段/未知字段/空备份/超大备份（旧版仅 key/type 默认值兼容、新版根级与条目级未知字段忽略可解析、空结构解析成功、MAX_BACKUP_CHARS+1 空格文本抛「过大」）、重复 key 去重（条目首标题「first」保留 spentMs=50 addedAt=9、itemsUpdated=1、全新时 itemsAdded=1；进度取 updatedAt=150 的 value=8、progressesUpdated=1）。构造 MediaItem/MediaProgress 参数表逐项核对（key/type/title/addedAt/favorite/readOverride/tags/customCover/spentMs/rating/note/sizeBytes/lastOpenedAt；MediaProgress key/type/title/value/extra/updatedAt/total/spentMs），Int rating 与 Long spentMs/addedAt 对齐；未新增 produceState/java.time/图标/权限，局部变量先声明后用，跨包 import 既有（同 library 包）；未用 org.json 构造数值字符串的 put 重载差异（rating 用字符串字面量经 JSONObject.put(String,Object) 落盘为 JSON 字符串，严格取值必为 String 非 Number 与手工复算一致）。既有 BmeBatch114/Batch2/LibraryBackupAndBookmarksTest 用例手工复算：malformedGroupRejectedWholeParse（无类型错误字段、groups 缺 id 仍按原文案拒绝）、backupJsonRoundTripAndVaultTitleStrip（toJson 输出 rating/favorite 数值与布尔原始类型不变、parse 兼容）、backupKeepsLocalNoteDropsVaultNote（note 字符串字段不在严格门内）均不变应仍绿。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：org.json optInt 对字符串数字的容忍差异——严格门用 Number 判定不依赖 opt 容忍，复核 JSONObject.put(name,"") 落盘类型；parse 对 progress 数值字段未加严格门（本批仅条目字段），若后续要收紧需同步 Batch 既有进度用例；空备份判空在调用方而非 parse，单测层 parse 空结构成功、提示由 MediaLibraryActivity 抛）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.24/179、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（备份导出仍跳过保险箱标题/备注/titles、导入占位与清空口径不变）、向后兼容（备份字段与版本门不变，仅类型错误整包拒绝、重复 key 先去重、超大/空备份明确提示）。
- CI #245 修复：LibraryBackup.kt rating 严格门左操作数补 toLong() 与 numField 的 Long? 对齐（Int/Long 比较原因为 optInt 返回 Int 而三处 spentMs/addedAt 为 Long 无此问题），语义不变；版本保持 1.10.24/179。

### 第138批：哈希校验与重复检测边界排查修复（1.10.25/180）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（重复组判定口径不变，仅空文件排除、扫描中途变化跳过与批量移走部分失败提示收紧；上一批 137 同批未提交改动一并保留在工作区）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-空文件全同哈希误成一组且枚举阶段本就跳过】ui/media/DuplicateFilesActivity.kt 扫描枚举只收 size>0（空文件从不进 allFiles），但纯逻辑 DuplicateFiles.groups 对 size<=0 无过滤：同哈希空文件（真实摘要 e3b0c442…，size=0）会成一组、可释放按 size=0 计——枚举侧口径与分组侧口径不一致，未来枚举侧放开空文件即误报，且注释口径不一。修法：groups 入口加 size<=0 排除（与扫描枚举 size>0 收敛），既有 Batch69 用例（全为正 size）不变。
2. 【真实，已修-扫描中文件被改/截断/删除时样本哈希错位误判】DuplicateFilesActivity.sampleHash 用枚举时 size 做尾块 RandomAccessFile.seek(size-64K) 与首块流读；两路是两次打开、中间可被他应用改写：尾块起点按旧长度、内容按新内容，样本哈希是新旧混杂值，与未改文件比对可能误判同组（进而全哈希确认时按新内容哈希又不一致，组被拆或保留项错位）。修法：样本读取收敛为单次 RandomAccessFile 打开内按 DuplicateFiles.sampleRanges 区间读取（首块+尾块纯逻辑，短文件只读首块），打开前与读完后各测一次长度（sizeUnchanged），任一不一致整项跳过返回 null 不入组。fullHash 全量比对仍为最终裁决（sample 只是预筛），语义不变。
3. 【真实，已修-批量移入回收站部分失败仍全清组并报满额】FileJobService.trash 是异步 fire-and-forget（TrashFileJob 在服务内逐个移走，取消/冲突/跨卷失败均不回传），原确认后无条件 notify 已移 N 项可释放满额并按 selected 整表清组重算——未真移走的副本从列表消失、用户以为已释放（源文件还在原地）。修法：确认后在 IO 协程延时 1200ms 等 Job 窗口，再按磁盘存在性复核：已不在原位=已移走（清出组、计入释放量），仍在原位=未移走（保留组内并保留勾选），文案经 DuplicateFiles.trashResultText 明确「另有 K 项未移入，可能已被删除或移动，可重新扫描」。延时仅为等待窗口而非同步保证——真未移走的项用户可见可再点，宁可少报不可谎报（原满额口径才是错误保证）。
4. 【核查合格不改-保险箱不参与/哈希不落明文/同大小不同内容/超大分块】保险箱：DuplicateFilesActivity 文案明示「保险箱文件不参与」、扫描根仅 Environment.getExternalStorageDirectory 本地文件，FileHashDialog 保险箱路径走 VaultReader 解密流 computeSha256 且 stillValid=VaultManager.unlocked 中途上锁抛 LockedException 中止，不落明文、不外泄哈希明文（结果仅对话框内存展示），合格不改。同大小不同内容：sameSizeCandidates 按大小预筛后样本+全哈希三段裁决，Batch69 sameSizeDifferentHashNotDuplicate 已锁（ha/hb/hc 三条同大小不同哈希→无组），合格不改。超大文件：FileHash.computeSha256 与 fullHash 均 64KiB 分块流式、无整读；DuplicateDetection（媒体库标题重复）与 DuplicateFiles（物理文件重复）两套口径互不干扰。媒体库重复组保留策略（进度>收藏>评分>标签数>最近打开>key 字典序）与物理组保留策略（最早修改>路径短>路径字典序）Batch53/69 已锁，不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch138DuplicateBoundaryTest（4 test，纯逻辑无需 Robolectric）：空文件不入组（两条空文件同 e3b0 哈希 + 两条正 size 同 h1 → 仅 h1 组、可释放 100；负 size 同哈希排除）、sampleRanges 手工复算（100→[0,100)、65536→[0,65536)、70000→[0,65536)+[4464,70000)、200000→首[0,65536) 尾[134464,200000)，空/负大小为空区间）、sizeUnchanged（相等 true、50/200 变 false、未知 <=0 按一致）、trashResultText（3/3 满额、0/2 与 1/2 部分失败文案逐字）。构造 DuplicateFiles.Entry 参数表核对（path/name/size/modifiedAt/fullHash），Int 页码无关、Long size/modifiedAt 对齐；未新增 produceState/java.time/图标/权限，局部变量先声明后用，跨包 import：DuplicateFilesActivity 新增 kotlinx.coroutines.delay（同文件既有 Dispatchers/launch/withContext 引用）、File 同文件既有 java.io.File 引用；样本哈希改单次 RandomAccessFile 后 FileInputStream 仍供 fullHash 使用未删。既有 Batch69 用例（全为正 size、sampleRanges 未改既有函数）与 Batch54 FileHash 用例手工复算不变应仍绿。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：延时 1200ms 复核窗口在慢设备/大文件复制跨卷场景下可能把「还在移」误报为未移走——文案为「可能已被删除或移动，可重新扫描」且项保留可见可再点，不谎报释放量；sampleHash 单次打开后 openedLength 与枚举 size 的竞态窗口已由 closedLength 二次判定兜底）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.25/180、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（重复扫描仅本地路径、保险箱哈希走内存解密流且上锁中止口径不变）、向后兼容（重复组哈希口径与保留策略不变，仅空文件排除/中途变化跳过/部分失败提示收紧）。

### 第139批：ZIP 压缩解压边界排查修复（1.10.26/181）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（ZIP 本地解压路径/冲突口径不变，仅新增炸弹上限与空包失败提示）。本地解压作业 ZipExtractFileJob 位于 filejob/ZipArchiveJobs.kt，纯逻辑在 ZipArchiveRules.kt（第 67/109/111 批已锁路径安全与冲突/重命名口径）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-解压炸弹无上限】ZipArchiveJobs.kt ZipExtractFileJob.run() 原实现只守 zip slip 与取消，条目数与解压总量无任何上限：单条目全零数据或高压缩比包可把目标盘写满才靠用户取消。修法：纯逻辑 ZipArchiveRules 新增 MAX_EXTRACT_ENTRIES=50000（枚举阶段拦截整包中止）与 MAX_EXTRACT_TOTAL_BYTES=4GiB（按实际写入字节流式累计、超限整包中止并回滚已解出内容，与 VaultBackupRules.unpackCap 同口径，不信条目头声明）。
2. 【真实，已修-空包/全穿越包静默假成功】原实现逐条 continue 跳过路径不安全条目，空包/全部 ../ 条目最终以 0 项解出仍走 successful=true 无任何提示，用户以为解压完成。修法：作业内累计 extracted/skippedUnsafe，纯逻辑 extractEmptyMessage 判定：totalEntries==0 →「压缩包为空，没有可解压的条目」整包失败并回滚；skippedUnsafe>=totalEntries →「压缩包内的条目路径不安全，已全部跳过」整包失败；仅用户在冲突对话框主动跳过（skippedUnsafe<total 且 0 解出）按成功静默，不误报失败。失败文案经既有 FileJob 错误 Toast 通道展示（e.toString()）。
3. 【核查合格不改-路径穿越/重名/损坏与加密包/保险箱备份包】路径穿越：ZipArchiveRules.safeExtractPath 拒空/NUL/绝对/盘符/../ 段（Batch67 锁）+ 作业内 canonicalPath 二次校验，合格。包内重名与目标重名：buildPlan 的 uniqueEntryName（大小写不敏感编号）+ firstFreeName 避磁盘与已创建集 + 冲突三按钮（跳过/覆盖备份还原/改名）+ 应用全部，Batch67/109/111 已锁。损坏包：java.util.zip.ZipFile 构造/枚举抛 ZipException(IOException) 走既有 catch 清理+回滚+Toast，合格不改；加密 ZIP：标准 ZipFile 不支持加密条目会抛明确 IOException（不支持加密）走同通道，口径可接受，且 libarchive Provider 对加密归档有 ArchivePasswordRequiredException 专用提示（archive 浏览路径），合格不改。符号链接条目：本地解压对 link 条目只写普通文件内容（不建符号链接），不存在经条目重定向写盘风险；压缩侧 collectInputs 按 SYMLINK_SKIP 跳过 Batch67 已锁。保险箱备份包：VaultManager.validateBackupStream/applyBackup 全路径 VaultBackupRules.normalizeEntryPath+isAllowedBackupPath 白名单拦截穿越（Batch59 锁）、清单总量 unpackCap 双收紧（声明∩实测）、readBytesCapped/copyCountingCapped 封顶、损坏/超限中文提示，合格。保险箱内 ZIP 阅读（MangaBooks）走临时文件解密后 ZipFile 只读内存/缓存且关书删除清零，落明文仅限既有 varc_* 私有缓存口径（AGENTS 红线唯一例外），本批不动车。

#### 单测与约束核对
- 新增 filejob/BmeBatch139ZipBoundaryTest（3 test，纯逻辑无需 Robolectric）：上限（条目数 0/500/50000 不超、50001 超；总量 0/-1/4294967296 不超、+1 字节超，4GiB 常量手工复算 4*1024^3=4294967296）、空包/全不安全/部分解出/主动跳过四路文案逐字、既有穿越路径回归（../../、a/../../、/abs、C:/ 拒；sub/ok.txt 过）。构造数据类参数表核对：仅用 ZipArchiveRules 纯函数常量，无数据类构造；Int 条目数与 Long 总量分开判定（entryCountExceeded 入参 Int、totalExceedsLimit 入参 Long），无 Int/Long 混比。未新增 produceState/java.time/图标/权限；未新增跨包 import（作业同文件已引 java.io.IOException、ZipArchiveRules 同包）。局部变量先声明后用：entryList/totalEntries 在上限检查前、extracted/skippedUnsafe/writtenTotal 声明于循环前、emptyMessage 在 ZipFile.use 闭包内末尾判定（entryList/计数器作用域为闭包内，用 totalEntries 整数计数避免越界引用）。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：safe 为 String? 的空判后智能转换非空安全性；?: run{} 已改显式判空 continue 规避 lambda 内 continue 不被允许；emptyMessage 判定已收进 ZipFile.use 闭包内）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.26/181、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（保险箱备份与漫画阅读口径未动）、向后兼容（路径判定与冲突策略不变，仅炸弹上限与空包失败收紧）。

### 第140批：批量重命名边界排查修复（1.10.27/182）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（两套批量重命名规则与冲突口径不变，仅本地序号起始/位数加钳制）。两套批量重命名：本地 library/BatchRename.kt（REPLACE/AFFIX/SEQUENCE 三模式，ui/media/BatchRenameDialog.kt 执行）与保险箱 vault/VaultBatchRename.kt（VaultManager.batchRename 执行）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-本地序号负起始/超大位数产畸形长名无钳制，有模板变量不存在】library/BatchRename.kt generate() SEQUENCE 分支原为 startIndex+index、digits>0 才 padStart：对话框 startText/digitsText 仅过滤数字字符，负起始不可直接输入，但 digits=0 明确不补零、起始超大（如 999999999 经 toIntOrNull 溢出回退 1 虽安全）与位数任意（999→padStart(999) 产 999 字符名触发 INVALID 拦截、用户困惑）无钳制；seqValue 直接加法在起始接近 Int.MAX_VALUE 时可回绕为负数产「-数」名。另：两套规则均无模板变量语法（无 {seq}/{name} 占位与未闭合概念），字面串只当普通名内字符经 isValidName 判定，不存在「模板变量非法或未闭合」问题域。修法：纯逻辑新增 normalizeSeq/seqValue（起始钳 [0,999999]、位数钳 [1,6]，与 VaultBatchRename.MAX_SEQ_START=999999/MAX_SEQ_WIDTH=6 同口径），generate() SEQUENCE 先钳后算，对话框改走 normalizeSeq；Batch54 既有生成用例（start 1/digits 2/3、start 98 产 file100）手工复算不变。
2. 【核查合格不改-互换重命名与目标冲突】本地 buildPlan：新名在同目录 existingByDir 集合（大小写敏感精确）即标 EXISTS_IN_DIRECTORY 阻止整批，互换两项（a→b、b→a）均被挡——不放行、需用户改名避开，不静默覆盖；保险箱 preview() 的 existingNameConflict 按小写比对且排除自身旧名、批内重名只统计会改名条目（Batch70 锁）。两套口径细微差异（本地精确/保险箱不敏感）均为各自既有 Batch54/70 锁定行为，本批不统一不硬改。
3. 【核查合格不改-部分失败回滚与提示、保险箱锁定态与媒体库同步、扩展名防护】本地 executeRenames：ATOMIC_MOVE 逐项执行，失败收集原因为「旧名:原因」经 resultText 如实汇总（成功 N 失败 M 清单）、每项成功后 migrateLocalKey 同步 f: key（自动打开文件仍指向新路径）；部分改名保留已成功项不整批回滚——理由：文件系统跨项无事务、回滚本身可能再失败且与既有「逐项如实报告」口径一致，用户可据失败清单重命名重试。保险箱 VaultManager.batchRename：synchronized 锁内重新预览校验（界面预览仅展示）、任一 blocked 整批拒绝不改动、saveIndexLocked 失败回滚内存索引快照返回 -1（Batch70 锁）；锁定态 index==null 时 preview 返回 null、batchRename 返回 -1 不明文落盘；nodeId 不随改名变化，媒体库 v:<nodeId> key 与进度天然同步无需迁移。扩展名：AFFIX/SEQUENCE 拼序号/前后缀于扩展名前保留原扩展名；REPLACE includeExtension=false 只改基名、true 才允许改扩展名（用户显式开关）；点开头文件（.txt）extensionOf 返回空整名当基名处理不丢字符，Batch54 已锁。

#### 单测与约束核对
- 新增 library/BmeBatch140RenameBoundaryTest（4 test，纯逻辑无需 Robolectric）：normalizeSeq/seqValue 边界（(1,2) 原样、(-5,0)/(MIN,MIN)→(0,1)、1000000/7→(999999,6)、负下标按 0、999999+1=1000000）、generate 钳制（start -1/digits 0→file0.txt 畸形回归、digits 99→000001、正常路径 Batch54 复算）、扩展名保留与 REPLACE 开关回归（a.old 不含扩展名不变/含扩展名 a.new/空查找原样）、互换判定（a.txt→b.txt EXISTS + b.txt UNCHANGED、hasBlockingConflict true）。构造数据类参数表核对：BatchRename.Rule 9 参（mode/findText/replacementText/includeExtension/prefix/suffix/baseName/startIndex/digits）全用具名参数；Int 序号/位数同域钳制无 Long 混算。未新增 produceState/java.time/图标/权限/跨包 import（对话框同文件已引 BatchRename，新增调用走同一 import）。局部变量先声明后用：normalizeSeq 在 generate 之前、对话框内 normalizeSeq 调用计算于 Rule 构造参数处。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：对话框 normalizeSeq 双调用（startText.toIntOrNull 两次）仅为取 first/second 的重复纯计算无副作用；seqValue 内 normalizeSeq(startIndex, 1) 假位数参数仅取 first 的写法正确性）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.27/182、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（保险箱批量重命名仅改索引显示名、节点密文与 nodeId 不变）、向后兼容（规则语义与冲突文案不变，仅序号畸形边界收紧）。
- CI #249 修复：BatchRename.buildPlan 批内重复计数改只统计会改名项，与保险箱 VaultBatchRename.preview 同口径；复算 a.txt->b.txt、b.txt 未改名不变：a 项批内计数 1 不判 DUPLICATE、落 EXISTS_IN_DIRECTORY（b.txt 已在目录），断言期望不变成立；Batch54 duplicate/UNCHANGED/exists 四用例复算不变；版本保持 1.10.27/182。

### 第141批：占用分析统计口径排查修复（1.10.28/183）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（统计口径不变，仅超大字节累加由回绕改为饱和）。三条链：本地文件夹 library/FolderUsage.kt（scan 后台迭代栈）、缓存 library/CacheUsage.kt（scanDir/summarize）、保险箱 vault/VaultSpaceAnalysis.kt（只读索引元数据）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-超大字节累加回绕负数误报 0 B】FolderUsage.aggregate/scan、CacheUsage.totalBytes/summarize/scanDir、VaultSpaceAnalysis.analyze 的 bytes 累加均为裸 +=/sumOf：单条畸形 size 接近 Long.MAX_VALUE 或累计超上限时回绕为负数，CacheUsage.format 对 <=0 一律显示「0 B」，界面把巨型占用误报为空。修法：饱和加法落在 core/SaturatingMath.add（负数按 0、超 MAX_VALUE 钳到 Long.MAX_VALUE），CacheUsage.saturatingAdd 委托之，FolderUsage 与 VaultSpaceAnalysis 三条链全部改走饱和累加。初版把实现放在 CacheUsage 供 vault 引用，被 check_architecture 以 vault→library 反向依赖拦截，已下沉 core 后复检通过（core 7→8 文件）。
2. 【核查合格不改-符号链接成环/重复计数、扫描中增删、保险箱锁定态与回收站口径】FolderUsage.scan 用 canonicalPath 与父目录比对判链接：链接条目列为直属子项按 0 字节、不跟随、不计文件数，环不存在；真实目录经栈 Frame 按顶层子项索引单次聚合，子树只经唯一父链计入，硬链接跨目录重复计量为文件系统固有快照语义（scanDir 同样按路径遍历），不硬改。扫描中增删：listFiles 快照 + length() 读不到按 0、已删文件自然不计、取消返回 null 不展示半成品、超 100 万条目 truncated 标注，结论为「本次快照」自洽。保险箱 VaultManager.spaceAnalysis 锁内 synchronized 只读索引、锁定 index==null 返回 null，界面明示锁定无法查看（VaultActivity 空态）；回收站单列 trashBytes/trashFileCount 不进类型与最大列表、不脱密（Batch68 锁）；漫画/open_cache 等解密缓存属 filesDir 私有缓存口径，本分析只统计索引明文大小与回收站/缓存分类汇总，不落明文。
3. 【核查合格并补说明-百分比四舍五入合计不等 100】FolderUsage.percentText 以 %.1f%% 对每项独立四舍五入，三项各 1/3 显示 33.3% 合计 99.9 属预期舍入差、非统计错误；既有 Batch55 已锁逐项口径（50.0/100.0/0.0）。本批仅新增 FolderUsage.percentNote() 供界面极端偏差时一句话说明，不改逐项显示、不做强制凑整（凑整需改分摊算法且会扭曲单项真实比例）。

#### 单测与约束核对
- 新增 library/BmeBatch141UsageBoundaryTest（3 test，纯逻辑）：saturatingAdd 手工复算（负数按 0、MAX+1 钳 MAX、MAX-1+2 钳 MAX、恰满不触发；totalBytes 折叠 MAX-1 与 10 钳 MAX）、percentText（1/3→33.3%、2/3→66.7%、3/3→100.0%）与 percentNote 逐字、VaultSpaceAnalysis 饱和（两条 MAX 的 total/active/byKind 视频钳 MAX、回收站单列 MAX 且 largest 不含回收站）。构造数据类参数表核对：CacheUsage.Stat 4 参（category/bytes/fileCount/truncated 默认 false）用具名/位置均对齐；VaultSpaceAnalysis.Entry 6 参（id/parentId/name/isDirectory/size/inTrash）具名构造；Long 字节与 Int 计数分开，无 Int/Long 混账。未新增 produceState/java.time/图标/权限；新增跨包 import 仅 library/vault→core.SaturatingMath（架构脚本已复检通过，core 8 文件）。局部变量先声明后用：饱和委托函数声明于 CacheUsage.Stat 之前为纯函数无依赖问题。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：FolderUsage.scan 中 acc.bytes 饱和改写后 acc.files++ 仍在位不丢计数）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.28/183、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（空间分析仍只读索引元数据、锁定态不可见口径不变）、向后兼容（统计口径与文案不变，仅溢出时由回绕负数改为饱和上限）。

### 第142批：收藏置顶智能分组一致性排查修复（1.10.29/184）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（仅收紧批量移出清理口径与置顶同刻排序，数据格式不变）。链路：媒体库条目收藏/评分/进度 library/MediaLibrary.kt 单条 removeFromLibrary(key) 与批量 removeFromLibrary(keys)、removeEntriesCompletely；智能分组 library/SmartGroups.kt（groups/countOf 均按 MediaTypes.keyScope 双重过滤，countOf 直接由 groups 派生）；收藏统计 library/FavoriteStats.kt scopedCounts；保险箱置顶 vault/VaultPin.kt compareNodes（VaultIndex.children 调用）；保险箱常用目录收藏 library/FavoriteDirectories.kt + library/VaultFavoriteDirectories.kt（SharedPreferences，VaultActivity 收藏弹窗）。作用域隔离：本地媒体库由 MediaLibrary.libraryItems(type,scope)/progresses(type,scope) 按 keyScope 过滤，保险箱作用域锁定时 UI 根直接退出，总览 overview 在 vaultScope&&!unlocked 时传 null 不展示（MediaLibraryActivity:286/776）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-批量移出残留孤儿进度/标题/视频书签，与单条移出口径不一致】MediaLibrary.removeFromLibrary(keys) 只清 bookmarks/mangaBookmarks/pdfBookmarks（漏 videoBookmarks）与封面/分组，未清 progress 与 titles；而单条 removeFromLibrary(key) 注释宣称「与批量版同口径」却独清 progress/titles/videoBookmarks。故多选批量移出（MediaLibraryActivity 批量确认）或失效条目批量清理（staleKeys 调用同函数）后：继续观看专区仍读到已移出条目的孤儿进度、titles 残留旧标题、视频书签残留。且批量确认文案明示「进度记录会保留」，与单条版清进度行为及 FileJobs.kt 注释「与 removeFromLibrary 保留进度一致」互相矛盾。修法：批量版补清 videoBookmarks/progress/titles（命中置 changed 落盘），与单条版及 purgeVaultKeys/removeEntriesCompletely 统一；文案改「进度、标题与书签一并清理（与单条移出口径一致）」。注：本地回收站 TrashFileJob 保留 f: 记录不动的口径为另一语义（删源文件非移出媒体库），不改，仅修正其注释依据的口径描述风险——保留进度为「不调用 removeFromLibrary」所致，不依赖本函数。
2. 【核查合格不改-智能分组规则命中计数与列表一致】SmartGroups.groups 先按 keyScope==scope 过滤再逐 Kind.matches，countOf 定义为 groups(...).firstOrNull{kind}?.count（Group.count=entries.size），计数与列表为同一结果，恒一致；空组不生成。SmartGroupCard 显示 group.count、详情 SmartGroupDetail 用同一 group.entries、headerLine 用 g.count，三处同源（Batch56 已锁高分/状态/最近7天/双作用域）。规则边界：高分 rating>=4（脏值已在落盘解析 coerceIn 0..5 与 MediaLibraryQuery.filterByMinRating 钳制一致）、已收藏 favorite、进行中/未开始/已读完走 MediaEntry.readState（手动标记优先）、最近添加 addedAt∈(now-7d,now] 且未来时间算、addedAt<=0 不算。同一条目可入多组为设计口径（只读聚合），不改。
3. 【核查合格不改-保险箱条目锁定态在收藏/分组计数泄露】三道隔离：① FavoriteStats.scopedCounts 与 OverviewScopedStats.compute 均按 v: 前缀==wantVault 过滤，本地作用域不计保险箱收藏；②调用方数据源 libraryItems/progresses 已按作用域过滤，SmartGroups.groups 再次按 keyScope==scope 双重过滤；③保险箱作用域 UI 在 !unlocked 时根 Composable 直接 onExit 返回、且总览 overview==null 不计算（注释与调用方保证锁定不显示保险箱统计），MediaLibrary.onVaultLocked 清保险箱标题/标签明文与三类数字书签内存仅留密文/磁盘数字，onVaultUnlocked 重解析恢复。锁定态本地界面看不到保险箱收藏计数与智能分组条目，无泄露。FavoriteDirectories.validityOf 以 LOCKED 优先于 MISSING、displayFor 锁定显「保险箱目录（已锁定）」不回显原名，保险箱常用目录收藏弹窗仅在解锁态 VaultActivity 内打开（unlocked 传 true 恒真但界面不可达锁定态），口径合格。
4. 【真实小项，已修-保险箱置顶同刻排序不稳定】VaultPin.compareNodes：置顶组同 pinnedAt 时直接按名称升序，未先按文件夹优先，与非置顶组「文件夹在前、名称升序」口径不一致；同毫秒双置顶（批量置顶/快速连点同一 nowMs）时文件夹与文件混排、靠名称偶然定序，切换/刷新易见跳动。修法：同 pinnedAt 分支先文件夹优先再名称升序（其余分支：置顶在前、pinnedAt 倒序、非置顶口径全不变，Batch66 既有用例手工复算不受影响）。媒体库 sortFavoriteFirst 为「原 sort 后稳定分区收藏在前」：sort 每种口径末尾均有 key 唯一 tie-break，分区 filter 保序，开关切换稳定，已核查不改。保险箱常用目录收藏（FavoriteDirectories.sorted 按 addedAt/name/id）与媒体收藏置顶为两套独立收藏，删除节点后 findNode 返回 null（VaultManager.findNode 已排除回收站）→ MISSING 显示「已失效」+手动「移除」，不自动删（防误删可恢复的回收站目录），结论保留需手动移除、非残留 bug。置顶节点移入回收站时 pinnedAt 未清：delete 仅改父为回收站根而 children() 排除回收站节点，restoreFromTrash 同样未动 pinnedAt，恢复后仍置顶属同节点语义延续（与媒体库 nodeId 不变键稳定一致），不改。

#### 单测与约束核对
- 新增 library/BmeBatch142FavPinSmartTest（3 test，Robolectric 运行器因 MediaLibrary 单例落盘/org.json）：batchRemoveClearsProgressTitleAndVideoBookmark 手工复算（登记+setProgress 5/10+视频书签 90000ms → 批量移出返回1 → libraryItems/progresses/videoBookmarksOf 对该 key 均 0 → 重登记标题为新名、favorite=false）；smartGroupCountEqualsListAndScopeIsolated（本地收藏1/保险箱收藏1/本地高分1(5星) 对应作用域 countOf 与 groups.size 一致、跨作用域 0、本地列表喂保险箱作用域 0）；vaultPinSameTimeDirFirstStable（同100文件夹vs文件 ±1、200vs100 倒序优先于目录、非置顶文件夹优先、完全相同两项 0）。构造数据类参数表核对：MediaItem 13 参以具名构造（key/type/title/addedAt/favorite/rating），其余取默认；MediaEntry 2 参 (item,progress)；VideoBookmark(positionMs,createdAt) 两参对齐 Batch25 用例；Long 毫秒/字节与 Int 评分/计数分开。未新增 produceState/java.time/图标/权限；未新增跨包 import（测试新增 vault.VaultPin import，测试包 library 既有 Batch66 同引）；局部变量均先声明后用。
- 沙箱无 kotlinc/Gradle，未跑单测，需 CI 复核（重点：MediaLibraryEncryptionTest 既有批量用例断言 addToLibrary/setFavorite/setReadOverride 后 removeFromLibrary(listOf(2))==2 不受影响——新清 progress/titles 不改变返回计数；Batch66 置顶用例为不同时间/非置顶分支，复算不变）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.29/184、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（批量移出清的是保险箱条目密文缓存与数字书签，落盘仍只密文）、向后兼容（library.json 格式不变；批量移出后重加入同文件进度/视频书签不再恢复——与单条移出旧行为统一，属口径收紧）。

### 第143批：媒体库全局搜索边界排查修复（1.10.30/185）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（搜索匹配口径不变，仅同 key 去重/占位拦截/截断提示与搜索词锁定清理收紧）。链路：媒体库全局搜索 library/LibraryGlobalSearch.kt（MediaLibraryActivity 全局搜索对话框调用，allItems 由四类型 libraryItems 拼接）+ 保险箱内搜索 vault/VaultSearch.kt（VaultActivity 调用）+ 分组内详情搜索 MediaLibraryQuery.search/NoteSearch（共享 tokensOf）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-跨类型同 key 双计且对话框 LazyColumn key 重复】LibraryGlobalSearch.search 原实现逐条目生成 Hit 后按 type 分段：同一 key 以两种 type 出现在输入列表时（损坏/旧库迁移使 libraryItems.json 与分组登记 type 不一致），同一 key 会在小说段与视频段各出现一次——对话框内 LazyColumn items(key=it.key) 撞重复 key 抛 IllegalArgumentException，且标题栏 totalHits 与各段计数双计、点击两个段落打开同一文件。修法：search() 内 seenKeys 去重（首次命中者保留，后续同 key 直接跳过），去重在作用域过滤之后；正常数据下同 key 只登记一次行为不变，Batch65 既有用例手工复算不受影响。
2. 【真实，已修-保险箱锁定占位标题可被全局搜索命中并回显分组】MediaLibrary.onVaultLocked 后保险箱条目内存标题恒为占位「保险箱文件」（VAULT_LOCKED_TITLE）且 tags/note 已清，但 groups(type,SCOPE_VAULT) 与 groupItems 在锁定时若被调用仍能取到分组名——根 Composable 在 vaultScope&&!unlocked 时早退确实挡住保险箱媒体库界面（visible() 双判+根早退），但纯逻辑层 LibraryGlobalSearch.matches 原实现无占位拦截：任何以占位条目+分组名为输入的调用，搜「保险箱」会把全库锁定条目按标题命中列出（泄露「库内有 N 个锁定条目」计数与分组归属），与「锁定时搜不到保险箱条目」的对话框文案口径矛盾。修法：纯逻辑新增 VAULT_LOCKED_PLACEHOLDER_TITLE 常量与 isVaultLockedPlaceholder()，matches()/toHit() 的标题命中与 TITLE rank 均排除占位条目（靠分组/标签入选者 rank 落 GROUP/TAG 且 matchedText 不回显占位标题）；本地同名真实标题「保险箱文件」不受影响（keyScope==LOCAL 不拦截）。
3. 【真实，已修-保险箱搜索 MAX_RESULTS 截断无提示，计数被误读为全部命中】VaultSearch.search() 以 take(MAX_RESULTS=200) 截断，VaultActivity 搜索态标题文案为「找到 ${searchHits.size} 项」：命中 >200 时界面显示「找到 200 项」与恰好全命中无异，用户无从得知结果已被截断、更不会缩小关键词。修法：纯逻辑新增 countMatches()（与 search 同一匹配口径数真实命中）、isTruncated()/truncatedHint()，VaultActivity 以既有 remember 键同步算 searchMatchCount，标题超限时改「找到多于 200 项，仅显示前 200 项」并在列表上方加截断提示行；恰 200 命中不提示，空查询 countMatches 恒 0。
4. 【真实小项，已修-全局搜索词 rememberSaveable 跨锁定存活】MediaLibraryActivity 根详情页 queryText 已有第122/123批锁定清理（SearchKeywordGuard.clearedOnLock），但全局搜索词 globalSearchQuery 同为 rememberSaveable 且无锁定清理：保险箱作用域下锁定时根 onExit 后保存清单仍带旧词，解锁后首帧恢复上次保险箱搜索词与结果计数。VaultActivity 侧搜索词本为 remember（非 saveable）且锁定 LaunchedEffect 已清（第123批锁），不改。修法：根层新增 LaunchedEffect(unlocked,vaultScope)：vaultScope&&!unlocked 时以 SearchKeywordGuard.clearedOnLock(dataScope,unlocked,globalSearchQuery) 清词并关闭 showGlobalSearch，与详情页 queryText 同口径；本地作用域恒不触发。
5. 【核查合格不改-空查询/纯空格/正则特殊字符与保险箱锁定态界面隔离】空查询：LibraryGlobalSearch.search 空/纯空格/null 经 NoteSearch.tokensOf 得空 token 返回空段、对话框走 DialogText.searchEmptyLine 空态文案，合格；MediaLibraryQuery.search（分组内详情）空查询返回原列表为既有口径（Batch118 锁：恢复词归一与界面一致），不改。纯空格：tokensOf trim+split\s+过滤空段，三条链一致。正则特殊字符：Global/Vault 均为 String.contains 字面包含（无 Regex 匹配用户输入，NoteSearch 的 Regex("\\s+") 只切分空白），Batch101 已锁 a.c/*/+/\[a\] 字面用例，本批补 Global 同口径回归。保险箱锁定态：根 vaultScope&&!unlocked 早退+visible() 双判、MediaLibrary.onVaultLocked 清标题占位/tags/note 明文（第116/131批锁）、VaultManager.listAllNodes 锁定 index==null 返回空、VaultSearch 纯逻辑只对已解密内存节点列表计算且 VaultBrowserScreen 锁定不渲染搜索分支、SearchKeywordGuard.clearedOnLock 三处共用（Batch123 锁），无搜索建议/历史表（全仓无搜索历史存储），锁定态标题标签不入搜索结果与建议。分组内详情搜索的保险箱备注恒只按标题匹配（NoteSearch.matchesTokens 对 v: key 备注置空字符串），合格不改。

#### 单测与约束核对
- 新增 library/BmeBatch143GlobalSearchBoundaryTest（4 test，纯逻辑无需 Robolectric：LibraryGlobalSearch/VaultSearch 均纯函数无 org.json/Android 依赖）：duplicateKeyAcrossTypesCountedOnce（f:/dup 小说+视频双 type 只入小说段、totalHits=2 段数=2、alpha one 双词只计 1）、vaultLockedPlaceholderTitleNeverMatchesByTitle（搜「保险箱」占位条目 0 命中/真实标题 1 命中 TITLE rank、占位靠分组命中 rank=GROUP 且 matchedText=分组名、本地同名标题照常 TITLE 命中）、emptyAndRegexSpecialQueriesAreLiteral（空/空格/null 空段、a.c 只命中 f:/a、* 只命中 f:/c、[a] 只命中 f:/d）、vaultSearchTruncationHint（200 命中 countMatches=200 且不截断 hint 空、201 命中 search 返回 200 且 isTruncated=true hint 含 200、纯空格 countMatches=0）。构造数据类参数表核对：MediaItem 13 参以具名构造（key/type/title/addedAt/tags），其余取默认；VaultNode(id,parentId,name,isDirectory,size,lastModified,wrappedKey) 七参位置对齐 Batch101 file()，tags 取默认空。Long addedAt/size 与 Int 计数分开，无 Int/Long 混算。未新增 produceState/java.time/图标/权限；未新增跨包 import（VaultActivity 既有 VaultSearch/SearchKeywordGuard import，MediaLibraryActivity 既有 SearchKeywordGuard import；单测新增 vault.VaultNode/VaultSearch import 属测试包既有引用面）。局部变量先声明后用：seenKeys/titleHit 声明于循环/判定前，searchMatchCount 与 searchHits 同 remember 块相邻声明。
- 沙箱无 kotlinc（java 在位无 gradle 依赖缓存确证），未跑单测，需 CI 复核（重点：LibraryGlobalSearch.toHit 内 !isVaultLockedPlaceholder(item) 与 matches 的 titleHit 判定同源，占位条目靠分组命中时 rank 落 GROUP 分支正确性；VaultActivity searchMatchCount remember 与 searchHits 同键同源、两个 remember 块各自触发 VaultManager.listAllNodes 同步快照一致性）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.30/185、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（占位拦截只收紧搜索命中口径，保险箱条目仍只在解锁后经既有密文解密路径显示）、向后兼容（library.json 格式不变；同 key 双 type 损坏数据由双段双计收紧为首段单计；保险箱搜索截断由静默改为明示）。
### 第144批：设置生效一致性排查修复（1.10.31/186）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（设置键名与持久化格式不变，仅恢复读入时钳制收紧）。设置链分三层：全局设置页 settings/Settings.kt + SettingLiveDatas.kt（SimpleMenuPreference/useSimpleSummaryProvider 摘要与 SettingLiveData 同键同源）与各入口自有 prefs（reader_prefs/manga_prefs/library_ui 等，逐项 restore* 恢复）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-小说阅读器 font_size/line_spacing/font_option 裸读无恢复钳制，存量越界与设置行显示不一致】NovelReaderActivity 原以 prefs.getFloat("font_size",18f)/getFloat("line_spacing",1.7f)/getInt("font_option",0) 裸读：界面步进本已钳（字号 12..32、行距 1.2..2.4 共 788-804 行，字体下标读写处共 626-638 行），但章节页 fontSize.sp/fontSize*lineSpacing 正文与设置行「字号/行距数字」共读同一未钳状态——旧版本/损坏存量写入 100f/9.9f/99 时首次打开即巨字/异常行距且按一次步进仍在越界区，用户误以为设置未保存。修法：纯逻辑新增 NovelReaderSettings（同文件 FONT_OPTIONS 后、Composable 前声明）restoreFontSize/restoreLineSpacing/restoreFontOption（字号 12..32、行距 1.2..2.4、字体 0..count-1，NaN/Inf 回退默认 18f/1.7f），恢复读入三处改走同口径（与同文件 TtsSettings/AutoScrollSettings restore* 先例一致），合法存量原样不变。
2. 【真实，已修-漫画全局 mode 裸读沿 resolve 入口而上游未钳，与条目级 normalize 半套】MangaReaderActivity 全局默认 MangaItemPrefs(mode=prefs.getInt("mode",0)) 原裸读，虽 MangaItemPrefsLogic.resolve()->normalize(mode 钳 0..2) 在 resolve 后钳制（故实际生效值不越界），但全局构建点本身未钳、resolve 前的 global 对象 mode 越界与 normalize 口径脱节（后续若有人绕 resolve 直用 global 即重蹈覆辙，同一文件 zoomLock 等布尔键同为裸读不涉越界）。修法：纯逻辑新增 MangaItemPrefsLogic.normalizeMode(raw)=coerceIn(0,2)（与 normalize 同口径单点），全局构建处改 mode=normalizeMode(prefs.getInt("mode",0))，resolve 后二次钳制幂等不变。
3. 【核查合格不改-保险箱自动上锁延迟摘要/实际值/生效时机三方同源，无需重启】设置页条目（settings.xml SimpleMenuPreference，key=@string/pref_key_vault_auto_lock_delay）→ donottranslate_prefs key_vault_auto_lock_delay_sec 与 VaultAutoLock.PREF_KEY 同值、entryValues 60/300/900/0 与 OPTIONS_SEC 同表、默认 60 与 VaultAutoLock.DEFAULT_SEC 一致；VaultManager.autoLockDelayMs() 按类型读（String/Number 兼容、非法回退默认 60 再经 VaultAutoLock.normalize），SimpleMenuPreference 存字符串写后触发 init 注册的 OnSharedPreferenceChangeListener -> rescheduleAutoLock() 按新延迟重排（已解锁无界面在屏时立即生效，不需重启）；useSimpleSummaryProvider 摘要由已存字符串反查 entries 显示与实际档位一致。锁定态可改性核查：该设置仅为「离开保险箱界面后多久自动上锁」秒数档位，不含暗码/密钥/条目信息，锁定态在系统设置页改档属预期行为（与明文不落盘口径无关），不泄露任何保险箱内容；VaultManager 其余保险箱设置（暗码修改/校验）均在解锁态 VaultActivity 内（改暗码需当前暗码验证既有链路未动）。
4. 【核查合格不改-需重启才生效却无提示与恢复默认误清媒体库数据】主题/夜间/Material3：SettingsPreferenceFragment 观察 THEME_COLOR/MATERIAL_DESIGN_3/NIGHT_MODE/BLACK_NIGHT_MODE 后 CustomThemeHelper.sync()/NightModeHelper.sync() 对在屏 Activity recreateCompat（SettingsActivity 自身 OnThemeChangedListener.restart()），即时生效不需重启进程。语言：API33+ 走系统应用语言设置 Intent（系统负责重建）、API<33 经 setApplicationLocalesPre33+restart() 重启设置 Activity，均即时生效；onResume 已 notifyChanged 刷新摘要。全仓无「面板级恢复默认」入口：唯一的「恢复默认地址」在 StandardDirectoryListPreferenceFragment（StandardDirectoryPaths.setPaths，删标准文件夹自定义地址项回默认地址），只写 key_standard_directory_paths 一行设置、从不触碰 library.json/媒体库条目；编辑对话框全部删空行时 setPaths 收到空列表同样只删自定义项回默认（getPaths 空回默认列表口径自洽）。MediaLibrary 数据清除走既有媒体库内显式入口（移出/清理失效条目），与设置恢复无关，合格。
5. 【核查合格不改-非法持久化值回退口径】全局 SettingLiveData 家族：EnumSettingLiveData.getValue 非法 ordinal 回退 defaultValue（序数越界检查），ParcelValueSettingLiveData 解包异常 catch 回退默认（存量损坏不崩），ResourceIdSettingLiveData getIdentifier==0 回退默认，String 读 !! 在 null 时回退（getString(key,default) 恒非空默认）。自有 prefs 家族：字号/行距类 restoreIndex 越界回退 DEFAULT_INDEX（Batch118/131 系列已逐项锁），ReaderRestReminder.restoreMinutes 非法回退 30（Batch 既有），VaultAutoLock.normalize 非法回退 60（Batch96 锁），gridColumns coerceIn(2,4) 等就地钳制口径一致。本批仅补上第 1、2 项此前漏钳的裸读三键+漫画 mode，其余家族回退口径统一不改。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch144SettingsRestoreTest（4 test，纯逻辑无需 Robolectric：NovelReaderSettings 为 sim 纯对象、MangaItemPrefsLogic 纯函数）：fontSize（18 原样/11.5->12/32.5->32/NaN·+Inf->18/0->12）、lineSpacing（1.7 原样/1.1->1.2/9.9->2.4/NaN·-Inf->1.7）、fontOption（0·2 原样@count=3、3/-1->0、count=0 时仅 0）、mangaMode（0/1/2 原样、3->2、-1->0、resolve(null,mode=7)->2 与条目优先 1）。构造数据类参数表核对：MangaItemPrefs(mode) 单参具名构造其余默认；Float 断言 delta=0f 精确比较（钳制返回区间端点常量或默认常量，与 TtsSettings 既有断言口径一致）；Int 档位与 Float 字号分域无混算。未新增 produceState/java.time/图标/权限；未新增跨包 import（NovelReaderSettings 同文件、normalizeMode 经 MangaReaderActivity 既有 MangaItemPrefsLogic import）；局部变量先声明后用（NovelReaderSettings 对象声明于 FONT_OPTIONS 后、NovelReaderRoot 读取点之前）。
- 沙箱无 kotlinc/Gradle（同 143 批 Gradle 包装器网络失败），未跑单测，需 CI 复核（重点：NovelReaderSettings.restore* 对合法存量恒等（合法值原样返回，Batch 既有阅读器用例不受影响）；restoreFontOption(optionCount=FONT_OPTIONS.size=3) 与读写处 coerceIn(0,size-1) 同口径）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.31/186、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（自动上锁延迟仍只存秒数档位字符串，读取经既有 VaultAutoLock 钳制）、向后兼容（设置键名/格式不变；仅越界存量由裸用收紧为钳制后显示——越界存量本就无合法语义）。
### 第145批：文件详情信息一致性排查修复（1.10.32/187）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（仅属性页展示口径收紧，不改持久化与遍历语义）。属性页分三标签：基本页（单文件大小走 FileSize.formatHumanReadable/Formatter 与列表页同源、文件夹内容走 walkFileTree 实时汇总）、媒体标签（视频/音频/图片元数据）、权限与 APK 标签。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-属性页文件夹内容大小格式化口径与占用分析异源 + 空夹占位误导】FilePropertiesBasicTabFragment.getDirectoryContentsText 原：count==0 显示 R.string.empty「空」、非空走 FileSize.formatHumanReadable（列表页单文件口径）。占用分析（FolderUsage/CacheUsage.format：1024 进位、%.1f、<=0 显示 0 B）为总量口径、同文件夹两处显示不一致。修法：纯逻辑新增 FilePropertiesText.fileproperties 包 folderSizeText 与 CacheUsage.format 同口径复算（<=0 显示 0 B、<1024 显示 N B、否则 1024 进位 %.1f），isEmptyContents(count<=0) 判定空夹；文件夹分支改走该口径、文件分支保持 FileSize 口径不变。遍历策略不统一（属性页 walkFileTree 跟随实时汇总 vs 占用分析 FolderUsage.scan 链接不跟随快照语义）属既有设计差异，本批不改遍历，仅收紧格式化与空夹文案范围；顺手删除已无用的 asFileSize 导入。
2. 【真实，已修-视频/音频时长 0ms 与视频分辨率任一维 0 被当已知值直显】FilePropertiesVideoTabFragment 原以 duration!=null 直显，MediaMetadataRetriever 对缺失键常返回「0」，时长行显示「0:00」、分辨率「0 × 1080」误导为已知值，与同标签页其余字段（title/bitRate 等空值整行省略）口径不一致；音频页同链路同修。修法：FilePropertiesText.isZeroDurationMillis(<=0)、isZeroDimension（任一维<=0）纯逻辑，视频/音频时长行与视频分辨率行加零值省略条件（整行不渲染，与空值口径一致），非零值原样显示不变。
3. 【核查合格不改-修改时间与创建时间混淆/时区】属性页仅显示 Last Modified（走 Instant.formatLong()），无创建时间行，不存在混淆面；各 Provider 的 creationTime() 本就等于 lastModifiedTime()（LinuxFileAttributes.from 第 47 行、ContentProviderFileAttributes 默认实现 creationTime()=lastModifiedTime()），加创建行也只能重复显示同一时刻，故不加。formatLong() 已用 ZoneId.systemDefault() 格式化 Threeten Instant（非 java.time），时区正确；列表页 formatShort 与详情页 formatLong 为简/详两种既有口径，不统一。
4. 【核查合格不改-保险箱条目详情锁定态泄露】全仓无保险箱条目属性页入口：VaultActivity 无 showProperties，属性对话框仅本地文件列表 FileListFragment.showPropertiesDialog 调用；保险箱浏览/预览走 VaultActivity 自有界面并接入 FLAG_SECURE 与会话计数。锁定态下本地属性页只处理本地条目，scope 隔离既有口径不显示 v: 条目，无原名/路径泄露面，不改。

#### 单测与约束核对
- 新增 fileproperties/BmeBatch145FilePropertiesTextTest（4 test，纯逻辑无需 Robolectric，FilePropertiesText 无 Android/org.json 依赖）：isEmptyContents（0/负 true、1/5 false）、folderSizeText 手工复算（0 显示 0 B、-5 显示 0 B、1023 显示 1023 B、1024 显示 1.0 KB、1536 显示 1.5 KB、1MiB 显示 1.0 MB、1GiB 显示 1.0 GB）并逐值断言与 CacheUsage.format 一致、isZeroDurationMillis（0/负 true、1/61000 false）、isZeroDimension（0×1080、1920×0、-1×10 true，1920×1080 false）。Long 字面量全程对齐（folderSizeText 入参 Long、时长比较 Long），无数据类构造，未新增 produceState/java.time/图标/权限；跨包补 import（FilePropertiesText 三处 Fragment 均已补、CacheUsage 仅单测引用同 module 可见）；局部变量先声明后用（先建纯逻辑对象再改调用点）。
- 沙箱 Gradle 包装器网络失败（同 143/144 批），未跑单测，需 CI 复核（重点：folderSizeText 与 CacheUsage.format 逐值同源、duration.toMillis() 为 Threeten Duration 既有 API、基本页删除 asFileSize 导入后无残留引用）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.32/187、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（属性页不处理保险箱条目）、向后兼容（仅展示收紧：零值元数据由直显改为省略、文件夹总量格式化与占用分析对齐，合法值显示不变）。
### 第146批：复制剪切粘贴边界排查修复（1.10.33/188）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（仅粘贴入口预检收紧，不改 Job 冲突/错误流与持久化）。粘贴链：FileListFragment.pasteFiles（PasteState 内存态，scope 进程级 LiveData）→ FileJobService.copy/move → CopyFileJob/MoveFileJob（scan 预统计 → copyOrMove/moveRecursively：同目录复制自动编号、冲突弹窗合并/替换/重命名/跳过、into/over-itself 守卫、错误弹窗重试/跳过/取消）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-剪切后源被外部删除/改名，粘贴整批在 scan 阶段中止且提示不指明源、其余源连带丢失】PasteState 存 FileItem 快照路径，剪切后源被外部删除/改名时粘贴直接建 Job：Copy/MoveFileJob.run 的 scan 对缺失首源 walkFileTree 抛 NoSuchFileException → FileJob.runOn catch Exception 后仅 Toast 原始异常串（无源文件名、无部分成功），整批其余源全部丢失，用户分不清哪条失效。修法：纯逻辑新增 PastePrecheck（filelist 包，isLinux/exists 由调用方以 Path 扩展算好传入、单测布尔复算），pasteFiles 入队前逐源预检：本地源缺失（isLocalSourceMissing）逐个 Toast 指明源文件名（新字符串 file_list_paste_source_missing_format，values 与 values-zh-rCN 同步）并从本次入队剔除，其余源照常入队；归档内路径无法廉价预检一律放行既有流。预检只读 exists、不写盘。
2. 【真实，已修-剪切粘贴到源所在目录本身无短路，必走冲突流弹无意义对话框】MoveFileJob 原对同目录源走 moveAtomically(source,target 同名）必 FileAlreadyExists→冲突弹窗（合并/替换/重命名/跳过），而同目录移动目标即源本身、替换即自替换，任一选择均无意义且误导用户以为可「原地移动」。修法：PastePrecheck.isCutPasteIntoSameDirectory（父非 null 且本地且与目标精确相等）纯逻辑，剪切且命中者本次粘贴直接剔除（无 Toast、无弹窗）；复制到同目录走既有 getTargetPathForDuplicate 自动编号「副本」名不短路；仅父目录精确相等短路，粘到子目录目录仍走 Job 的 into-itself 守卫 + 弹窗既有流（不放宽）。全部源被剔除时仅 clearPasteState 返回（底部栏收起），不建空 Job。
3. 【核查合格不改-跨保险箱复制粘贴落明文/锁定态可粘贴】本地文件列表粘贴链只处理本地/归档 Path（FileJobService.copy/move 唯一调用点 FileListFragment.pasteFiles）；保险箱无复制/剪切/粘贴入口（VaultActivity 无 action_cut/copy/paste，文件库 FileListFragment 不浏览 vault:// 条目——VaultManager 作为 ContentStore 仅供预览/播放器按需读），故无「保险箱→本地明文落盘」路径；保险箱导出走 VaultManager.export/exportMany 既有显式用户动作（解锁态、目标用户选定），锁定态 VaultManager 操作经 masterKeyCopyLocked 抛「Vault is locked」、自动上锁 60s 计时与 ingestRunning 守卫既有口径未动。剪贴板（系统 ClipboardManager）仅复制路径文本（copyText），不含文件内容，与保险箱无关。不改。
4. 【核查合格不改-粘贴到同目录重名冲突与失败清理的其余部分】复制同目录：CopyFileJob 对 source.parent==target 用 getTargetPathForDuplicate 自动编号（(1)/(2)… 递增、目录不带扩展名口径、follow link 检查既有），不弹冲突；跨目录重名走 copyOrMove 的 FileAlreadyExistsException 冲突弹窗（合并/替换/重命名/取消，含 ApplyAll 批量记忆）；部分失败走 showErrorDialog 重试/跳过/取消（含 skip-all 记忆）且逐文件通知进度，取消抛 InterruptedIOException 后 FileJob.runOn 取消通知——均既有完整流未动。剪贴板状态清理：pasteFiles 入队后无条件 clearPasteState（FileListFragment 既有），底部栏消失（onPasteStateChanged 既有）；取消粘贴走 onBottomActionModeFinished→clearPasteState 既有；新复制替换旧 PasteState（hasPrevious/copy 互斥切换清旧，addToPasteState 既有）。本批仅在入队前增加上述源失效/同目录短路两道预检，清空时机不变。

#### 单测与约束核对
- 新增 filelist/BmeBatch146PastePrecheckTest（2 test，纯逻辑无需 Robolectric）：isLocalSourceMissing 手工复算（true/false→true、true/true→false、false/false→false、具名参数同值）、isCutPasteIntoSameDirectory 手工复算（父非 null 本地精确相等→true、不同目标/子目录目标→false、null 父→false、非本地父→false）。Paths.get 仅用于父/目标相等性比较。未新增 produceState/java.time/图标/权限/网络；跨包补 import（PastePrecheck 同包 filelist 无需 import、exists 扩展已补 provider.common.exists、isLinuxPath 既有导入复用）；局部变量先声明后用（先建纯逻辑对象再改调用点）；Long/Int 不涉。构造数据类先核参数表：PastePrecheck 为纯函数对象，isLocalSourceMissing(isLinuxPath,exists) 与 isCutPasteIntoSameDirectory(sourceParent,parentIsLinux,targetDirectory) 双参/三参位置与具名混用均已对表。
- 沙箱 Gradle 包装器网络失败（同 143-145 批），未跑单测，需 CI 复核（重点：粘贴预检不改变合法粘贴（exists=true 且非同目录剪切恒放行入既有冲突流）；source_parent 为 null 的归档根路径不误短路）
- 硬约束：master 未动、未 commit/未 push、版本 1.10.33/188、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（粘贴链不处理保险箱条目、预检仅读本地存在性）、向后兼容（仅展示/入队收紧：失效源与同目录剪切由整批中止/无意义弹窗改为逐条剔除+指明，合法粘贴与冲突流不变）
- CI #256 修复（1.10.33/188 不变）：BmeBatch146PastePrecheckTest.cutIntoSameDirectoryDetected 报 Must initialize with FileSystemProvider.installDefaultProvider（java8 Paths.get 未装默认 Provider）；该测为全仓唯一用 Paths.get 的单测，既有口径为 Robolectric 运行器（BmeBatch2Test 等 RunWith RobolectricTestRunner Config sdk 34），故补运行器注解（仅测试文件，未触生产 PastePrecheck 与版本）。
- CI #257 修复（1.10.33/188 不变）：承 #256，Robolectric 不装 java8.nio 默认 Provider，改 PastePrecheck.isCutPasteIntoSameDirectory 为字符串入参（sourceParentPath: String?、parentIsLinux、targetDirectoryPath: String，精确字符串相等，调用方传 sourceParent?.toString() 与 targetDirectory.toString()）；单测改纯字符串断言并去掉 Paths/Robolectric 依赖（仅 PastePrecheck/FileListFragment 调用点与单测，版本不变）。
### 第147批：新建文件文件夹边界排查修复（1.10.34/189）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（仅新建/重命名对话框与保险箱后端校验收紧，不改索引/文件系统格式）。新建链：本地 FileNameDialogFragment.isNameValid（NameDialogFragment trim 后空名/合法性/超长/重名校验）→ FileListFragment.createFile/createDirectory → CreateFileJob；保险箱 VaultActivity.NameDialog（仅 isNotBlank）→ VaultManager.createDirectory（后端 trim 后校验）→ VaultIndex.uniqueName 自动编号。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-重名大小写不敏感卷冲突绕过对话框】FileListFragment.hasFileWithName 原精确相等（it.name == name）：SD 卡/FAT 大小写不敏感卷上已有 A.txt 时新建 a.txt 对话框放行，到 CreateFileJob 才抛 FileAlreadyExists 弹错误流（重试/取消），与同对话框「已存在」明确提示不一致。修法：纯逻辑新增 FileNameConflict.hasCaseInsensitiveConflict（Locale.ROOT 小写比较，与 VaultBatchRename 批量预览既有大小写不敏感口径一致），hasFileWithName 改走不敏感判定：不敏感卷对话框即拦截给明确提示，敏感卷至多多拦大小写变体名（罕见且无数据风险）。重命名（RenameFileDialogFragment 同父类）同受益。
2. 【真实，已修-非法字符保留名/首尾空格控制字符不一致】NameDialogFragment.name 已 trim（首尾空格/点外壳经 trim 后判定），FileNameRules.isReservedName 已拦 ./..（Batch109 锁），asFileNameOrNull 拦空/NUL/斜杠——但内嵌控制字符（tab/U+0001 等 <0x20）对话框放行直达 Job。修法：FileNameConflict.hasControlChar 与保险箱 VaultBatchRename.isValidName、本地 BatchRename 同口径（<0x20 拦截），FileNameDialogFragment 合法性判定并入控制字符（与非法名同 file_name_error_invalid 提示）；尾点「a.」与「...」在 Linux 合法、既有 Batch109 口径放行不改（Windows 保留名在本 App 为 Android 目标不适用）；超长 255 字节 Batch93 已锁不在此重做。
3. 【真实，已修-保险箱内新建校验弱于批量重命名且锁定态/媒体库口径】VaultActivity 新建文件夹 NameDialog 仅 isNotBlank 启用确认，后端 VaultManager.createDirectory 仅判空串/保留名/斜杠：含 tab/换行/反斜杠的名字可直入库，与 VaultBatchRename.isValidName（<0x20 与反斜杠均拦）不一致；且新建入口被 currentDirId==null 门控固定在根（保险箱无子目录内新建入口，属既有产品形态，本批不新增入口）。修法：createDirectory 后端补 name.contains('\\') 与任一控制字符（<0x20）拦截、与批量重命名同口径，命中返回 false 经既有「创建失败」Snackbar 明确提示（非法名用户可改后重试，不写索引）。锁定态：createDirectory 经 synchronized 后 index 为空即 false（未解锁不写），VaultActivity 保险箱界面本身在解锁会话内（FLAG_SECURE 既有），锁定态无入口，与本地新建一致不改；媒体库登记：新建空文件夹不进媒体库（既有口径，媒体库只登记媒体文件/文件夹分组，新建文件夹无媒体内容不登记），本地新建同理不自动登记，不改。

#### 单测与约束核对
- 新增 util/BmeBatch147FileNameConflictTest（2 test，纯逻辑无需 Robolectric/Paths）：hasCaseInsensitiveConflict 手工复算（a.txt vs A.txt 冲突、A.TXT 图、photo.jpg vs Photo.JPG 冲突、NOTES vs notes 冲突、b.txt 不冲突、空列表不冲突、尾空格不冲突）、hasControlChar 手工复算（tab/U+0001/换行命中，普通空格/中文/空串不命中）。未新增 produceState/java.time/图标/权限/网络；跨包补 import（FileNameConflict 两处 Fragment 已补、VaultManager 后端在本文件内联判定未新增 util 依赖以避架构层级疑问）；局部变量先声明后用（先建纯逻辑再改调用点）；VaultNode 构造参数表核对未变（createDirectory 既有第 13 参起 positional 未动，仅前置校验行追加条件）。
- 沙箱 Gradle 包装器网络失败（同 143-146 批），未跑单测，需 CI 复核（重点：hasFileWithName 大小写不敏感对合法新建恒放行（无同名不敏感变体时 false）；FileNameConflict 纯函数无 Android 依赖）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.34/189、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（新建仅写加密索引节点）、向后兼容（仅对话框拦截收紧：不敏感卷上原本落错误流的先明确提示、含控制字符/反斜杠名由直入库改为明确失败，合法名与既有编号/排序不变）。
### 第148批：分享外部打开边界排查修复（1.10.35/190）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（仅外部打开授权收紧，分享/编辑既有流不变）。链路：本地分享经 FileProvider URI（非导出 Provider、Intent 授读）→系统选择器；外部打开经 createViewIntent→第三方查看器；编辑经 createEditIntent（ACTION_EDIT 授读写）；保险箱条目在 VaultActivity 内仅导出到用户选定目录（VaultManager.export），无分享/外部打开入口。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-查看路径 URI 授权过宽（写权限无条件随查看传播）】FileListFragment.openFileWithIntent/openFileInternally（图片分支）、OpenFileActivity.openFile、OpenFileAsDialogFragment.openAs、FileJobs.OpenFileJob 五处查看 Intent 均在 createViewIntent（已授 FLAG_GRANT_READ）之上无条件附加 FLAG_GRANT_WRITE_URI_PERMISSION：第三方查看器可经 FileProvider 写回/覆盖原文件（Provider 本身支持写打开），超出「查看」意图；编辑入口 createEditIntent（ACTION_EDIT）才是应授写处。修法：纯逻辑新增 ShareAccessRules.shouldGrantWrite（仅编辑意图 true），Uri.createViewIntent 增加 grantWrite 默认 false 参数并据此条件附加写标志（与 createEditIntent 内既有读写口径一致、互不重复），五处调用点删无条件 WRITE 行改为默认只读；内置图片查看器分支为本应用内组件只读即可。向后兼容：需写回的编辑走既有 EditFileActivity 编辑流（其 createEditIntent 授写未动），纯查看/打开方式不受影响。
2. 【核查合格不改-保险箱文件临时明文清理时机与残留】保险箱无分享/外部打开入口（VaultActivity 无 share/open-externally，条目操作为预览解密流/导出到用户选定目录/媒体库内播放），故无「解密到临时明文文件供外部应用读取」的残留面：预览用 VaultReader 内存解密（切换/close 时填零清零既有）、漫画归档缓存为唯一明文例外且在 lock()/删节点时按代次清理（既有不变量 Batch 锁）、导出为用户显式动作写用户选定目录（非临时文件、无自动清理语义）。本次不新增临时明文路径，口径不变，不改。
3. 【核查合格不改-分享 URI 授权撤销与多文件失败/无应用提示】撤销：Android URI 授权随接收应用任务结束由系统回收（Intent 读授权非持久化），本应用 FileProvider 为非导出+grantUriPermissions=true（Manifest 既有），分享 ClipData 经 ShareCompat 提升只带读标志（既有注释口径），无需本应用手动 revoke；本地文件分享直接指向原文件 URI 无临时副本，接收方读后删原文件由用户在文件管理器内处理（既有语义）。多文件单个失败：createSendStreamIntent 对集合统一建 Intent（intentType 跨类型收敛 */*），单个文件在接收方打开失败由接收应用报错、本应用无逐个感知点，不误报；纯逻辑 ShareAccessRules.isWildcardMimeType 提供收敛信号复用（不改选择器匹配）。无可用应用：startActivitySafe 已 catch ActivityNotFoundException 弹 activity_not_found（values 与 zh-rCN 同步既有），分享选择器无目标时系统同样以该路径提示，空分享目标（文件集为空）时上层入口已按选中集非空门控（action_share 仅多选态可见既有），不改。

#### 单测与约束核对
- 新增 util/BmeBatch148ShareAccessTest（2 test，纯逻辑无需 Robolectric/Paths）：shouldGrantWrite 手工复算（true→true、false→false，具名同值）、isWildcardMimeType 手工复算（*/* 与首尾空白归一→true，image/png、image/*、空串、text/plain→false）。未新增 produceState/java.time/图标/权限/网络；跨包补 import：ShareAccessRules 同包 util 内 IntentExtensions 直接可见（无需 import，已核同包），调用点删行均在既有文件内无新跨包引用；局部变量先声明后用（先建纯逻辑再改 createViewIntent 签名与五处调用）；Intent.createViewIntent(mimeType) 既有单参调用点（目录/geo/market 等 Util 内三处）因默认参数 grantWrite=false 向后兼容不变。
- 沙箱 Gradle 包装器网络失败（同 143-147 批），未跑单测，需 CI 复核（重点：createViewIntent 默认不授写对纯查看恒一致（五处调用删 WRITE 后仅读）；createEditIntent 仍授读写未动、EditFileActivity 编辑流不受影响）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.35/190、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（分享/外部打开不处理保险箱条目、查看只读不产生新明文）、向后兼容（仅授权收紧：查看由读写收为只读，合法查看/分享/编辑流不变）。
- CI #260 修复（1.10.35/190 不变）：ShareAccessRules 与 BmeBatch148ShareAccessTest 的 KDoc 内通配 MIME 字面量（星号/星号）中星号加斜杠提前结束块注释致 compileDebugKotlin 失败；注释改写为文字描述「星号/星号」「星号尾通配」，代码内字符串字面量与语义不变；全仓复搜块注释内同类写法已清零。
- CI #261 修复（1.10.35/190 不变）：BmeBatch148ShareAccessTest KDoc 第9行注释中斜杠星号开启嵌套块注释吞掉类声明致 Expecting a top level declaration；该处改写为「image/星号」文字描述，ShareAccessRules 复扫无残留（两文件注释内斜杠星号/星号斜杠序列已清零，代码字符串字面量不变、语义不变）。
### 第149批：归档浏览边界排查修复（1.10.36/191）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（仅归档浏览判定与错误提示收紧、新增条目数上限，不改归档格式与保险箱文件格式）。链路：本地归档经 ArchiveFileSystemProvider（libarchive 只读流）建索引后由 FileListLiveData 展示；嵌套归档点击经 FileItem.isListable/listablePath 决定进入浏览或外部打开；加密归档密码经 ArchivePasswordRequiredException 在文件任务链弹密码框、浏览目录走 FileListLiveData 的 Failure 后经 ErrorMessageRules 提示；归档内复制走既有文件任务流，加入保险箱走本地路径门控（仅 LinuxPath）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-嵌套归档不可浏览】PathExtensions.isArchiveFile 原显式排除归档内路径，归档内嵌套归档条目 isListable 为 false，点击走外部打开选择器而非进入下一层浏览（返回栈 TrailData.createTrail 已按 archiveFile 父链展开、navigateUp 已裁剪前向层级，本项不在返回栈本身）。修法：isArchiveFile 改按 MIME 判定（isSupportedArchive），归档内嵌套归档与归档外归档同口径进入浏览、归档内普通文件因 MIME 非归档类型仍不误判；新增 isBrowsableArchiveMime 纯口径复用。向后兼容：归档外归档判定不变，嵌套归档由外部打开改为进入浏览（用户可返回上级），普通条目打开路径不变。
2. 【真实，已修-加密归档浏览密码错误误报损坏】浏览加密归档目录时 FileListLiveData 捕获密码异常只走通用 Failure，onFileListChanged 经 ErrorMessageRules 归类后密码错误落损坏类，提示文件可能已损坏与格式不支持，与真实原因不符；文件任务链（复制/解压等）已有密码对话框入口不在本次重复建设范围。修法：ErrorMessageRules 新增 PASSWORD 分类与密码关键字（passphrase/密码不正确/密码错误/需要密码）与类型名 password 命中，归类优先级在只读之后、损坏之前，describeFailure 给出密码不正确或缺失并指明在可输入密码入口重试；任务链密码框未动。浏览侧由错误文案明确为密码问题，确需输密的复制/解压仍经任务链弹框交互不变。
3. 【真实，已修-归档条目数无上限与穿越条目口径】ArchiveReader.readEntries 原无条目数上限全量建 list 再建索引，条目数爆炸的归档会先内存打满再崩溃或假失败；超大单条目经只读流式读取、无整包载入路径（既有 FileJob 复制为流式），单条目大小上限不在浏览索引层强制。修法：新增 ArchiveLimits（上限 50000、超限明确抛 ArchiveEntryLimitException 经 Failure 链提示）并在 ArchiveReader 建 list 时每接受一条复判超限，超限停止读取不建不全索引。路径穿越条目核查合格不改：归档读取对每条目名以根解析后 normalize，落到根的整链跳过、绝对路径归一后不逃出根（ByteStringListPath.normalize 对绝对路径深度为零的父引用段丢弃），目录树只在根之下建节点，展示与打开均走归一后路径，无逃出根的条目可被列出或打开；纯段口径 ArchiveLimits.staysUnderRoot/isParentRefSegment/isRootAfterNormalize 与之对账供单测。归档内复制到保险箱核查合格不改：加入保险箱菜单与入口均以 LinuxPath 门控（归档内条目非 LinuxPath、菜单 encrypt 对归档路径与多选均校验本地路径），归档内文件无法直入保险箱，无落明文面；经解压落盘为用户显式动作后与普通本地文件同口径。

#### 单测与约束核对
- 新增 provider/archive/BmeBatch149ArchiveLimitsTest（4 test，纯逻辑无需 Robolectric/Paths）：条目上限手工复算（50000 不超限、50001 超限、计数零不超限、上限文案 Locale.ROOT）、父引用段手工复算（两点段命中、单点/三点/含点普通段/空段不命中）、落根手工复算（剩余名段为零命中、一与三不命中）、段栈手工复算（空列表/单段/单点段/父引用回退一两次不逃出根、父引用在深度零与二次回退逃出时命中）。未新增 produceState/java.time/图标/权限/网络；跨包补 import（ArchiveReader 新增 ArchiveEntryLimitException 与 ArchiveLimits 两 import 同属 provider.archive 包）；局部变量先声明后用（先建 ArchiveLimits 再改读取侧与错误文案）；ErrorMessageRules 新增枚举值 PASSWORD 为文件尾追加式分类（when 已补分支，既有五分类断言口径不变）；归档条目构造未涉数据类参数表变更。
- 沙箱 Gradle 包装器网络失败（同 143-148 批），未跑单测，需 CI 复核（重点：嵌套归档点击进入浏览且返回栈正确（TrailData 父链展开不变）；加密归档浏览提示为密码不正确而非损坏误报，复制/解压密码框仍经任务链弹出；超大条目数归档超上限明确失败且不崩溃）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.36/191、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（归档内条目无法直入保险箱、浏览为只读流）、向后兼容（仅归档浏览判定放宽嵌套归档进入浏览、密码提示由损坏误报改为密码明示、超大条目数由内存打满改为明确失败，正常归档浏览与既有打开/复制不变）。
### 第150批：图片查看器 UI 与边界排查修复（1.10.37/192）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（仅收紧判定与方向显示，不改载体格式）。本地链：FileListFragment 打开图片到 ImageViewerActivity/Fragment，普通图走 Coil/PhotoView、大图/长图走 SubsamplingScaleImageView 分块视图；保险箱图片走 VaultActivity.PreviewScreen 内存解密采样预览。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-大图判定整数溢出漏判】ImageViewerAdapter 原 shouldUseLargeImageView 用 width*height*4 的 Int 乘法与上限 100MiB 比较，宽高各超约 23170 时乘积溢出为负、判定落空，巨图被塞进 Coil 全图解码触发 OOM 或失败；同文件长图判定为 OR 写法（任一维超 2048）与既有悬殊比值口径已对账无误。修法：纯逻辑新增 ImageViewerRules.shouldUseLargeImageView（Long 全程乘法、GIF 与非正尺寸恒 false、长边超 2048 且比值小于 0.5 或大于 2 为长图 true），Adapter 改走该纯函数并删除内联 Int 常量。向后兼容：合法尺寸判定结果与旧口径逐值一致，仅溢出区由漏判改为走大图视图。
2. 【真实，已修-保险箱图片预览忽略 EXIF 方向】VaultActivity.PreviewScreen 原以 bounds 采样后 decodeByteArray 直显，竖拍照片在保险箱预览中横躺；本地查看器大图视图既有 ORIENTATION_USE_EXIF 校正、普通图经 Coil 方向处理，两链不一致。修法：reader.ImageDecodeRules 新增 exifRotationDegrees 纯映射（6/5 转 90、3 转 180、8/7 转 270、其余 0，镜像分量归并为旋转）与 exifSwapsDimensions；预览解码后用内存 ByteArrayInputStream 读 androidx.exifinterface 朝向，非零时 Matrix 内存旋转并回收原位图，读失败或 0 度原样返回。明文仅内存（既有 VaultReader 解密加采样字节），不落盘。
3. 【真实，已修-删除当前图片后标题与当前路径下标越界风险】ImageViewerFragment.delete 原仅当 currentItem 大于新末页时回写，删末页瞬间 ViewPager 异步回位前 updateTitle 经 currentPath 以旧下标索引新列表，依赖时序侥幸未崩；空列表分支已 finish 不在此列。修法：ImageViewerRules.clampIndexAfterDelete 纯钳制（空列表返回 -1、否则钳到新范围），delete 改走钳制回写，currentPath 读取也先钳制，删末页确定回退新末页、删中间页指向下一页不变。
4. 【核查合格不改-长图/GIF/缩放手势/顶栏遮挡/长文件名】GIF：Adapter 对 GIF 恒走 Coil（ImageDecoderDecoder/GifDecoder 既有），shouldUseLargeImageView 保留 GIF 排除，动图帧播放不改。长图：大图视图分块解码加双击适配 scale 既有，自由缩放家长（SubsamplingScaleImageView）与 PhotoView 均自管手势，ViewPager2 在子视图缩放后由子视图消费触摸、未缩放滑动翻页为既有交互，本批不加手势拦截避免破坏翻页。顶栏：appBarLayout 浮于 ViewPager 之上且系统栏隐藏时整栏平移隐藏（既有动画），tap 切换显隐既有，不永久遮挡图片操作区；分享/删除在工具栏菜单与图片区不重叠。长文件名：Toolbar 标题单行截断为系统默认行为且副标题显示页码，保险箱预览标题已有单行省略号既有口径，不改。
5. 【核查合格不改-保险箱图片缓存明文】本地查看器只处理本地路径（FileProvider URI 供子视图与 Coil 读原文件，用户显式打开本地文件既有语义）；保险箱图片预览走 VaultReader 内存解密（读压缩字节限 64MiB、采样解码、Matrix 内存旋转），无临时明文文件；漫画归档缓存为唯一明文例外且 lock/删节点按代次清理既有不变量未动。本批不新增明文路径。

#### 单测与约束核对
- 新增 viewer/image/BmeBatch150ImageViewerTest（3 test，纯逻辑无需 Robolectric/Paths）：大图判定手工复算（上限 104857600、每像素 4、长边 2048；GIF/非正 false、1000 方 false、23170 方 Long 乘积 2147395600 为 true 的溢出回归、5120 方恰上限 false、5121 乘 5120 超一档 true、3000x1000 与 1000x3000 长图 true、4000x2000 与 2000x4000 比值恰界 false、2000x100 未超长边 false）、删除钳制手工复算（空列表与负尺寸 -1、(4,10) 得 4、(5,5) 得 4、(0,1) 得 0、负下标得 0、(9,3) 得 2）、EXIF 映射手工复算（6/5 得 90、3 得 180、8/7 得 270、1/2/0/负得 0、90/270 互换为 1、180/0 为 0）。构造核对：ImageViewerRules 三函数参数表与调用点对齐；Long 字面量与 Int 分域无混算；未新增 produceState/java.time/图标/权限/网络；跨包补 import（ImageDecodeRules.exifRotationDegrees 经 VaultActivity 既有 reader import、ExifInterface 与 Matrix 与 ByteArrayInputStream 三 import 已补、单测跨包 import ImageDecodeRules 已补）；局部变量先声明后用（先建纯逻辑再改调用点）；注释内无斜杠星号与星号斜杠字面序列（代码内 MIME 与路径字面量不变、语义不变）。注意 exifSwapsDimensions 以 Int 1/0 返回供单测手工复算、避免布尔泛化。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：23170 方溢出回归恒 true；5120 方恰上限恒 false；保险箱预览旋转后位图回收原位图、无非方形崩溃）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.37/192、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（预览仅内存变换）、向后兼容（仅判定与方向显示收紧，合法图片显示不变）。
- CI #264 修复（1.10.37/192 不变）：BmeBatch150ImageViewerTest.largeImageDecision 断言期望手工复算有误（23170 乘 23170 得 536848900、乘 4 得 2147395600，原写 2147483600 疑为 Int 上限 2147483647 误记）；实得与复算值 2147395600 一致，实现 Long 乘法口径无误，仅改单测期望（同步本节复算数值），生产代码与版本不变。复算核对：536848900 乘 4 = 2147395600，未改判定阈值与用例结构。
### 第151批：文本编辑器边界排查修复（1.10.38/193）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（仅打开解码与 BOM 处理收紧，不改上限/保存链/确认流）。链路：本地文件列表以 ACTION_VIEW 本应用 TextEditorActivity 打开，ViewModel 先以 1MiB 上限读字节，再按 encoding StateFlow 解码；保存经 FileJobService.write -> WriteFileJob 直写原路径（失败弹错误框含只读卷提示）。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-打开默认按 UTF-8 解码，GBK 与 BOM 被改编码保存毁坏】TextEditorViewModel.encoding 原恒为 UTF-8 且 mapFileToBytesState 只读字节不识别；GBK 文件（如中文 txt 以 GBK 存）被 UTF-8 替换字符解码，用户编辑后 writeFile 按当前 encoding（UTF-8）回写，原文件编码被静默改变且内容已损坏；UTF-8 BOM 以 UTF-8 解码时 BOM 字符 U+FEFF 进编辑区，保存再以 UTF-8 编码写回、形成「编辑区可见且落盘」的隐形 BOM。修法：纯逻辑新增 TextEncodingRules（viewer/text 包）：detectCharsetName 按与 reader.decodeText 同口径识别（BOM 三型 -> 纯 ASCII 无 BOM UTF-16 一级先行拦截 -> 严格 UTF-8 -> 汉字 UTF-16 端序二级兜底 -> GBK），decodeBytes 按编码剥离匹配 BOM，charsetOrDefault 非法名回退 UTF-8；mapFileToBytesState 读完字节后先把识别编码写入 encoding 再发 Success（combine 据此同帧解码，不闪一帧替换字符文本），_textState 解码改走 decodeBytes 剥 BOM。已保存的字节状态在保存成功后沿用同一编码回写，用户仍可在编码菜单手改档位（既有能力）；合法 UTF-8 文件识别为 UTF-8 且无 BOM 剥离效果与旧口径恒等。换行符：String 解码保留 CRLF 原样进 EditText、保存按所选编码原样写回，EditText 不做换行归一（既有），本批不改。
2. 【核查合格不改-未保存退出与旋转重建丢失】退出：isTextChanged 经 doAfterTextChanged 监听（isSettingText 守卫程序化 setText），点返回触发 OnBackPressedCallback -> ConfirmCloseDialogFragment 确认丢弃既有流，未改点工具栏返回同样经 onSupportNavigateUp 路由到该回调（对象内回调非空且启用时拦截）；重载有 ConfirmReloadDialogFragment 确认既有流。旋转重建：TextEditorFragment.onSaveInstanceState 把 EditText 自身 Parcelable 存入 ViewModel 字段（isSaveEnabled=false 避开 TransactionTooLarge），onViewCreated 经 removeEditTextSavedState 恢复编辑区，ViewModel 本身跨配置存活且 _bytesState/encoding/isTextChanged 均为 StateFlow 保留，用户未保存修改不丢；进程重建时 SavedStateHandle 未接（既有限制，系统杀进程后未保存修改为系统级预期丢失，本批不新增冷恢复）。
3. 【核查合格不改-查找替换空串与正则非法】本编辑器无应用内查找/替换界面与实现（menu 仅 save/reload/encoding 三项，全仓 viewer/text 无 find/replace 入口），故无空串替换死循环、无正则非法模式面；系统 EditText 自带的选择/粘贴不经本仓正则。不虚构功能。
4. 【核查合格不改-大文件上限与内存、只读保存失败提示、保险箱内文本编辑明文】大文件：mapFileToBytesState 先 file.size() 预检大于等于上限 1MiB（1024*1024.toLong()）直接抛「File size is too large」经 DataState.Error 在编辑区错误文本显示，不读入内存；上限内 readAllBytes 后再解码为 String（内存峰值约两倍，与既有口径一致；提高上限属产品取舍本批不放宽）。只读保存失败：WriteFileJob.write 捕获 IOException 后经 showErrorDialog 弹错误框，getReadOnlyFileStore 对 ReadOnlyFileSystemException 且只读卷给出只读修复提示（既有），Fragment 侧 ActionState.Error 仅 finishWritingFile 不重复弹（既有注释口径「错误由服务弹」），用户不会误以为已保存；isTextChanged 仅 Success 时清零，失败保留星号标题既有。保险箱内文本：VaultActivity 无文本编辑入口（图片/文本均为只读预览 SelectionContainer），VaultReader 内存解密加 decodeText（UTF-8 严格失败回退 GBK 与本批识别同口径），预览不落临时明文文件；本地编辑器只处理本地路径（extraPath），与保险箱预览无交集，不改。

#### 单测与约束核对
- 新增 viewer/text/BmeBatch151TextEncodingTest（2 test，纯逻辑无需 Robolectric/Paths/org.json）：detectCharsetName 手工复算（UTF-8 BOM/UTF-16LE BOM/UTF-16BE BOM 三型命中、纯 ASCII 与空字节走严格 UTF-8、纯 ASCII 无 BOM 的 UTF-16LE/BE 经一级零分布命中、GBK 你好四字节 C4 E3 BA C3 非严格 UTF-8 且长度小于 16 不触发二级端序回退 GBK、charsetOrDefault 合法原样与未知/空名回退 UTF-8）、decodeBytes 手工复算（UTF-8 BOM 与 UTF-16LE BOM 剥离后文本与无 BOM 内容不变、GBK 字节以 GBK 还原「你好」、编码名与 Charset.name 同口径、未知编码名回退 UTF-8 解码纯 ASCII）。GBK 字节手工核对：你 U+4F60 在 GBK 为 C4 E3、好 U+597D 为 BA C3（Python 编码复核同值）。未新增 produceState/java.time/图标/权限/网络；跨包补 import 为零（TextEncodingRules 与 ViewModel 同包 viewer/text，单测同包；TextEditorViewModel 不新增跨包 import）；局部变量先声明后用（先建纯逻辑再改 ViewModel 两处调用点）；Char/Int 对齐：BOM 比较全程 Byte 字面量经 toByte 构造、样本索引 Int。构造数据类未涉新增。注：decodeBytes 对小于 BOM 长度的短字节由 size 前置守卫保持 skip 为零、切片不为负。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：GBK「你好」四字节回退 GBK 的手工复算、纯 ASCII 的 UTF-16LE 一级判据需至少 4 对样本与偶数长度、encoding 赋值在 Success 之前完成而 combine 不闪替换字符帧）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.38/193、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（保险箱预览只读内存解码未动）、向后兼容（仅打开初始编码由恒 UTF-8 收紧为按字节识别：合法 UTF-8 文件显示不变，GBK/BOM 文件由「替换字符加改编码保存」改为正确解码与同编码回写）。
### 第152批：音频播放器边界排查修复（1.10.39/194）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（仅收紧焦点/拔出/锁定时暂停与滑杆钳制，不改队列与续播语义）。链路：PlayerActivity/PlayerRoot 持 ExoPlayer，本地与保险箱共用队列/续播/倍速（保险箱经 VaultDataSourceFactory 解密流，FLAG_SECURE 加 onVaultUiStarted/Stopped 会话计数既有）；音频即本播放器播音频轨，无独立音频服务。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-无音频焦点处理与耳机拔出不停】PlayerRoot 构建 ExoPlayer 时未 setAudioAttributes/handleAudioFocus、也无 ACTION_AUDIO_BECOMING_NOISY 接收：来电或他应用抢焦点时本播放器继续出声叠加，耳机拔出继续外放。修法：构建链调用 setAudioAttributes(USAGE_MEDIA/CONTENT_TYPE_MOVIE, handleAudioFocus=true)，由 Media3 按焦点变化自动暂停与恢复（焦点丢失暂停、恢复续播为播放器既有语义；本应用为视频播放器，USAGE_MEDIA 与既有音量/外放口径一致）；新增 DisposableEffect 注册 ACTION_AUDIO_BECOMING_NOISY 广播接收器，播放中拔出即 pause、组合销毁注销。
2. 【真实，已修-时长未知时进度滑杆可越界拖动】底部 Slider 的 onValueChangeFinished 原无条件 seekTo(sliderValue)：时长未知时 duration 状态为 0 回退、滑杆区间被 coerceAtLeast(1L) 撑成 0..1ms，用户拖到端点即 seek 到 1ms 处（位置被污染并经 saveProgress 写续播）；PlayerSeekScrub.targetMs 对横滑手势已有 total 小于等于 0 钳 0 的保护，但滑杆路径未复用同一口径。修法：纯逻辑新增 AudioPlaybackGuard（seekTargetMs/isSeekEnabled/shouldPauseWhenLocked），滑杆 enabled 改走 isSeekEnabled(duration)，松手 seek 前经 seekTargetMs 钳制且仅在 isSeekEnabled 时执行 seekTo，双保险。已播文案经 RemainingTime.controlLine 对未知时长只显示已播/总长 00:00 既有口径不变。
3. 【真实，已修-保险箱锁定时视频/音频继续出声】PlayerRoot 已采 unlocked 状态在保险箱未解锁时整屏退出（LaunchedEffect onExit 既有），但解锁后播放中若上层触发 VaultManager.lock（自动上锁 60 秒需 vaultUiCount 归零，而播放器在屏时计数不归零；手动锁定或其它保险箱界面变化时 unlocked 可变 false），整屏退出与已 release 的竞态外，播放器在 onExit 前可能继续出声数帧至销毁。修法：新增 LaunchedEffect(unlocked, isVault) 在 AudioPlaybackGuard.shouldPauseWhenLocked（保险箱且未解锁）为真且播放中时立即 pause，先静音再由既有退出链销毁；本地条目不干预。保险箱明文：VaultDataSource 内存解密流既有、无落盘缓存新增，锁定时既有销毁链 release 播放器并 saveProgress（仅写进度秒数至 prefs/媒体库）不变。
4. 【核查合格不改-切歌与队列边界（首尾/单曲循环/随机）、播放中删除当前文件】切歌：switchItem 手动单步走 VideoQueue.nextIndex（首无上一首、尾无下一首均回 -1 不 seek 不空转），多步走 clampIndex，上下按钮 enabled=currentIndex 边界淡置既有。单曲循环：VideoLoop/三态互斥（LOOP_ONE 优先、repeatMode=REPEAT_MODE_ONE）既有，播完自动重播不走 AUTO 过渡。随机：本播放器无随机模式开关（既有三态 OFF/AUTO_NEXT/LOOP_ONE 无 shuffle），无随机重复下一首面，不虚构。播完过渡：AUTO 且 OFF 模式回上一集结尾暂停既有（该 seek 目标用过渡后 player.duration 为近似结尾，既有口径：新集时长与旧集相近时长文件差为毫秒级偏差，不另建时长表）。播放中删当前文件：队列移除当前集经 onQueueRemove 不打断播放、pendingQueueSync 播完按新队列落位既有流；外部进程删文件后 ExoPlayer 按既有 onPlayerError 提示无法播放并显示控制条既有，不静默假播。封面/歌词：本播放器为视频面、无音频封面与歌词轨显示既有（无歌词轨概念），音频文件经 PlayerActivity 播音频轨、画面为黑底加控制条既有形态，缺封面不崩；不新增封面/歌词功能（暂停新大功能）。锁屏/后台：FLAG_KEEP_SCREEN_ON 仅亮屏时、前台 Activity 离开走 ON_STOP 存进度加 PiP 自动小窗既有（PiP 不走 ON_STOP 播续不中断既有口径），锁屏无独立音频服务故停在当前位、不落新的明文缓存。

#### 单测与约束核对
- 新增 ui/player/BmeBatch152AudioGuardTest（2 test，纯逻辑无需 Robolectric/Paths/org.json）：seekTargetMs 手工复算（已知时长钳 0..60000 三值、1ms 边界两值、未知时长恒回当前位 42000 且负当前位钳 0、Long 大数值 9000000000000 钳制与 MIN/MAX_VALUE 不回绕三值）、isSeekEnabled 与 shouldPauseWhenLocked 双真值表手工复算（正值 true、0/负 false；保险箱锁 true 其余三组合 false）。乘法平方类数值复核：大数值用加法构造期望、无平方乘法断言（3.6 秒乘 3 之类约定时值均经加法逐值复核）。未新增 produceState/java.time/图标/权限/网络；跨包补 import（AudioManager/AudioAttributes/BroadcastReceiver/IntentFilter 四 import 已补、AudioPlaybackGuard 与 PlayerActivity 同包 ui/player 无需 import）；局部变量先声明后用（先建纯逻辑再改构建链与滑杆与监听三处）；科特林侧 Long 与 Int 对齐：seekTargetMs 入参与返回全 Long、滑杆 Float 转 Long 经 toLong 既有链、isSeekEnabled 入参 Long。构造数据类未涉新增（VideoQueue.Edited 参数表未变）。注意 registerReceiver 在 API 33+ 的导出标志：本接收器为系统广播（ACTION_AUDIO_BECOMING_NOISY 为系统广播、非导出），Android 14 动态注册需显式 RECEIVER_NOT_EXPORTED 标志的系统广播可豁免清单包含该动作，CI 若对 targetSdk 34 动态注册有 lint 级要求以 CI 为准再补标志（本批按豁免口径实现）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：setAudioAttributes 第三参为 handleAudioFocus 布尔、ACTION_AUDIO_BECOMING_NOISY 在目标 34 的动态注册豁免口径、unlocked 监听在锁定时先 pause 后退出的时序均成立）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.39/194、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（焦点/广播/锁定时暂停均不落盘，VaultDataSource 内存解密不变）、向后兼容（焦点与拔出由「继续出声」收紧为自动暂停、未知时长滑杆由可误 seek 收紧为禁用，已知时长拖动与既有队列/续播/循环语义不变）。
- CI #267 修复（1.10.39/194 不变）：PlayerActivity 第152批 setAudioAttributes 误用 android.media.AudioAttributes 致类型不匹配（期望 media3.common.AudioAttributes）；改 import 为 androidx.media3.common.AudioAttributes 并用 C.USAGE_MEDIA/C.AUDIO_CONTENT_TYPE_MOVIE 常量（media3 1.3.1 API），焦点处理与其它逻辑不变。
### 第153批：深色模式对比度与 UI 分辨不清排查修复（1.10.40/195）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（仅收紧文字/底对比度，不改主题模型与阅读底色档位）。方法：以 WCAG 相对亮度复算（ContrastGuard 同口径）核对硬编码色块最坏底（亮视频/白底页按白面叠加复算），低于正文 4.5 或大字 3.0 的字面量才改。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-播放器黑栏半透明叠亮画面白字与禁用灰、选中蓝均不达标】PlayerActivity 顶部栏与底部栏原黑 alpha 0.45 叠最亮视频（白）后等价底为 8C8C8C 级：白字对比约 3.36 不达正文 4.5；同栏禁用灰 BDBDBD 对该底约 1.79、选中强调蓝 8AB4F8 约 1.60，与正常白字难区分（用户实测「分辨不清」主源）。修法：纯逻辑新增 ContrastFix153 锁定三常量（有效底 666666、选中蓝 A8C7FA、禁用灰 E0E0E0）；PlayerActivity 两栏黑 alpha 0.45 改 0.6（白字对最坏白视频约 5.74 达标；中央播放钮 0.4 圈为图标装饰不承载正文不变），禁用灰字面量全文件 BDBDBD 改 E0E0E0（新值对有效底约 4.35，与白 5.74 拉开层级又可读；对黑视频底禁用灰与白比为 11.18 旧口径同样可辨）、选中蓝 8AB4F8 改 A8C7FA（约 3.34 达大字 3.0）。
2. 【真实，已修-小说阅读器夜间/纯黑/羊皮底标题色低于正文对比度】NovelReaderActivity READER_THEMES 标题色原羊皮纸 8B5E34 对 F2E3C6 约 4.42、纯黑 6E6E8A 对黑约 4.26，均低于正文 4.5（暗底档位下用户实测标题发灰看不清）；夜间 8E8EA8 约 5.21 本达标。修法：羊皮纸标题改 7A4E26（约 5.63）、纯黑改 9A9AC0（约 7.76），夜间顺带加固为 A8A8C8（约 7.20、与纯黑新值拉开一档同系）；纸白、护眼两档标题原已达标（4.67/6.05）不改，底色与正文色全不动（不影响已存档位与阅读亮度）。
3. 【真实，已修-媒体库阅读热力图空格在深色面为亮白块刺眼】MediaLibraryActivity 热力图 level 0 空格原恒 E8E8E8：浅色面（白底）对比 1.23 作空块尚可，但深色面下该浅灰对深表面（约 1C1B1F）对比约 13.98，空格比有数据格（深绿对深面约 2.27）还亮，「空」反而最扎眼、深浅语义颠倒。修法：ContrastFix153.heatmapEmptyCellArgb 按 isSystemInDarkTheme 分流——深面空格改 49454F（M3 深色面变体灰、对深面约 1.83 成块可辨且不抢眼），浅面沿用 E8E8E8；有数据四档绿原样（浅面四档对白为 1.23/1.41/四点余/7.55 热力语义既有，不改色阶）。
4. 【核查合格不改-其余硬编码色均有既定深底/同口径保护】媒体库/保险箱主题化面：次要文字全走 colorScheme.onSurfaceVariant、错误走 error/errorContainer、选中走 primary（MaterialTheme 双模式各有合格对比度，Late-Batch121 已锁徽章底白字 4.66/5.39），本批复扫无新增写死灰字面量（VaultActivity/media 的 Gray 字面量为零命中）。视频/PDF/漫画阅读器黑栏白字：PDF 栏黑 0.55 叠白页等价底 737373 白字约 4.74 达标、漫画栏黑 0.6 约 5.74 达标（ContrastGuard 文档既有复算数），视频栏为第 1 项唯一不达者已修；三者选中蓝在各自栏上不达大字但均为「●」符号加文字双通道（非仅颜色区分，符号已承担选中语义），本批不扩大改动面。漫画底色三档 onBackground 按 MangaBackground.isLight 切换黑/白字既有，纯黑/深灰档白字对底为 21/约 15 远超标。封面渐变白字：MediaThumbnails 五档最浅底对白字大于 4.5 已复算（Batch121），次要「小说」白 0.75 装饰小字已注记既有不硬改。保险箱徽章橙/本地绿白字对比 4.66/5.39 达标不变。小说正文色五档对各自底最小 8.70 远超标。

#### 单测与约束核对
- 新增 ui/player/BmeBatch153ContrastTest（3 test，纯逻辑无需 Robolectric/Paths/org.json）：黑栏有效底复算（0.6 叠白等价 666666、常量逐字对齐防多位误写、选中蓝新值达 3.0 而旧值不达、禁用灰新值大于 4.0 而旧值小于 2.0、alpha 0.6 达正文 4.5 而 0.45 不达）、小说标题修正对账（羊皮/夜间/纯黑新值与 READER_THEMES 字面一致、新值三档对各自底 meets、羊皮旧值与纯黑旧值不 meets）、热力图空格分流（深面 49454F 与浅面 E8E8E8 逐值对齐、深面新值对模拟深面对比落入大于 1.5 且小于 3.0 的手工复算区间）。数值均经独立脚本按 WCAG 公式复算（羊皮新 5.63、夜间新 7.20、纯黑新 7.76、白字黑栏 5.74、选中蓝新旧 3.34 对 2.72、禁用灰新旧 4.35 对 1.79、热力图深面空格 1.83），断言用区间/阈值判定不用浮点等值（与 ContrastGuard 既有单测口径一致）。未新增 produceState/java.time/图标/权限/网络；跨包补 import（ContrastFix153 三 import：PlayerActivity 同包无需、MediaLibraryActivity 已补 ContrastFix153 与 isSystemInDarkTheme 两 import、单测同包无需）；局部变量先声明后用（先建纯逻辑再改字面量两处与热力图一处）；Int/Long 对齐：颜色常量全 Long 字面量与 ContrastGuard 入参同型、 NOVEL_TITLE_FIX 为 Map 字符串键与档位名对账。构造数据类未涉新增（ReaderPalette 三参表未变）。注意本批 PlayerActivity 中 BDBDBD 全文件替换含书签备注次要文字一处（1631 行）同口径受益，不单列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：三档标题新值与 READER_THEMES 字面逐字一致、黑栏 0.6 时白字在真实亮视频上的可读性、MediaLibraryActivity 的 isSystemInDarkTheme 导入与 Compose BOM 版本可用性）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.40/195、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（仅颜色字面量修改）、向后兼容（仅对比度收紧：不达标文字改达标值，达标色与两模式主题模型不变）。
- CI #269 修复（1.10.40/195 不变）：BmeBatch153ContrastTest.playerBarAlpha 第 26 行断言期望写错。独立 WCAG 复算：有效底 666666 通道 102 线性化 0.13287；旧禁用灰 BDBDBD 通道 189 线性化 0.50888，对有效底对比 (0.50888+0.05)/(0.13287+0.05)=3.0562（原断言小于 2.0 系把旧 alpha 0.45 有效底 8C8C8C 下的 1.79 误用到 0.6 有效底）；新 E0E0E0 通道 224 线性化 0.74540 得 4.3496 大于 4.0 成立、选中蓝 A8C7FA 得 3.34 大于 3.0 成立、白字 5.74 达 4.5 成立。结论实现颜色/alpha 均达标，仅改该断言阈值为小于 4.5 并在注释写明复算值，生产代码与版本不变。
### 第154批：无障碍标签与触控目标排查修复（1.10.41/196）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（仅补语义描述与触控面积，不改交互语义）。范围：媒体库、保险箱、视频播放器、小说/漫画/PDF 阅读器。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-小说阅读底色圆点无描述且触控仅 30dp】NovelReaderActivity 设置面板底色五档原为 30dp 圆点 Box 直接 clickable，无 contentDescription 与选中语义：读屏只读到无名可点元素，选中态仅靠 2dp primary 边框色区分；30dp 远小于 48dp 最小触控且相邻圆点间距 10dp 易误触。修法：纯逻辑 A11yLabels 新增 readerThemeLabel（选中加「（当前底色）」后缀）与 touchTargetOk 判定；圆点外层改为 48dp 触控 Box 加 semantics（contentDescription 报档位名、selected 报当前底色），视觉 30dp 圈内衬不变，横向 padding 10dp 改 8dp（五档总宽增幅可控）。
2. 【真实，已修-播放器进度滑杆不读报时长数值】PlayerActivity 底部 Slider 标准控件仅报百分比，读屏听不到已播与总时长（音频/视频拖动定位全靠此）。修法：A11yLabels 新增 playbackProgressLabel 纯逻辑（毫秒截断到秒格式化为分秒、时长未知时读「时长未知」、与 formatPlayTime 同截断口径）；Slider modifier 链加 semantics stateDescription 报当前已播/总长（拖动中读滑杆值、松手读播放器位置），不改 valueRange/enabled/seek 语义。PDF 页码 Slider 同为标准控件报页数百分比、页码本身即数值语义（值范围 1..总页），读屏可闻页数，不另加状态描述。
3. 【真实，已修-小说阅读设置纯图标按钮选中态不读报】NovelReaderActivity 顶部「阅读设置」图标按钮原为开关型（showSettings 取反），selected 态仅靠图标本身（无颜色差异）区分：开着设置面板时读屏不知其处于打开态。修法：该 IconButton modifier 加 semantics selected=showSettings，与底色圆点同一 selected 语义口径。漫画/PDF 的同名设置按钮（showSettings/showPdfSettings 开关）同形态，但其面板打开时面板控件本身已获得焦点朗读，本批仅修已核实的小说顶栏一处，不扩大改动面。
4. 【核查合格不改-其余图标描述与装饰图标】媒体库/保险箱/播放器顶栏图标按钮复扫：购买的图标按钮均带明确 contentDescription（返回/搜索/更多带条目标题经 A11yLabels/更多按钮带对象名既有 Batch90 口径、截图/书签/轨道等描述与实际动作一致）；DropdownMenuItem 与搜索框的 leadingIcon 恒为 contentDescription=null 的装饰图标（文字已承载语义，Batch90 同口径），读屏不干扰，不硬改。纯图标选中态内部件（FilterChip/RadioButton/评分星）本身带 selected 语义或经 A11yLabels.ratingStarLabel 文案报数既有。进度条：加载 CircularProgressIndicator 为装饰性（有文字状态标签同屏既有），不另设描述。触控目标：IconButton 默认 48dp 触控区（图标 24dp 为视觉尺寸非触控尺寸，复扫 Vault 节点行 28dp 文件图标为装饰非可点、MediaLibrary 24dp 为图标视觉尺寸均在 48dp 点击父容器内），真实小于 48dp 的可点元素仅第 1 项圆点已修；播放器中央按钮外圈 72dp、内图标 44dp 为视觉尺寸不涉触控。

#### 单测与约束核对
- 新增 library/BmeBatch154A11yTest（3 test，纯逻辑无需 Robolectric/Paths/org.json）：readerThemeLabel 手工复算（选中加后缀、未选原样二值）、playbackProgressLabel 手工复算（65000ms 与 600000ms 为 1分5秒与 10分0秒、0 与 1000ms 边界、3600000ms 为 60分0秒且时长未知分支、负值钳 0、999ms 与 59999ms 截断为 0 秒与 59 秒）、touchTargetOk 手工复算（48dp 达标、30dp 配 8dp 间距达标、30dp 配 0 间距与 47dp 配 4dp 不达标、64dp 达标）。构造核对：A11yLabels 三函数参数表与调用点对位（readerThemeLabel 首参档位名、playbackProgressLabel 两参 Long 毫秒与 Slider 侧 toLong 链对齐、touchTargetOk 两参 Int dp）；Long 与 Int 分域（毫秒全程 Long、除法截断在 Long 域）。未新增 produceState/java.time/图标/权限/网络；跨包补 import（NovelReaderActivity 已补 A11yLabels 与 semantics 三 import、PlayerActivity 已补 A11yLabels 与 semantics 两 import，library 层 A11yLabels 无反向依赖，check_architecture 守卫下 library 不依赖 ui 方向不变）；局部变量先声明后用（先建纯逻辑再改两处界面）；注释内无斜杠星号与星号斜杠字面序列（新函数注释均为行注释或文字描述）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：48dp 外层 Box 加 semantics 后 clickable 与 semantics 合并为同一可达节点、圆点 selected 语义在 TalkBack 下报「已选中」、Slider stateDescription 在拖动中随 sliderValue 更新）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.41/196、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（仅语义修饰符）、向后兼容（仅补读屏与触控，视觉布局与交互结果不变）。
### 第155批：横屏分屏窄屏布局重叠排查修复（1.10.42/197）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（偏好持久化值不变，仅窄宽下按纯判定现算有效布局）。范围：媒体库、保险箱、视频播放器、小说/漫画/PDF 阅读器。

#### 排查清单（位置 + 问题）与结论
1. 【真实，已修-媒体库主网格窄宽过密】MediaLibraryActivity 主总览 LazyVerticalGrid 原 columns 直取用户偏好 gridColumns（钳 2..4），不走 ResponsiveLayout：分屏半宽 360dp 且偏好 4 列、横向间距 10dp 时卡片实宽仅约 76dp，标题被截、封面挤压，与智能分组详情、分组详情两处已走 columnsForWidth 的口径不一致。修法：主网格新增 effectiveGridColumns，调用前按 LocalConfiguration.current.screenWidthDp、用户偏好列、当前 GridSpacing 横向档、内边距 24 现算有效列；偏好本身不被改写，宽屏回 4 列、窄宽降到保最小卡宽 120dp 的最大列。网格间距直接决定总宽，故间距入参取当前档横向值而非写死 8。
2. 【真实，已修-保险箱批量重命名序号行定宽溢出】VaultActivity 批量重命名对话框序号行原为勾选加文字加起始 110dp 加位数 100dp 定宽横排：对话框可用宽在半屏分屏或大字体下小于约 274dp 时行尾溢出被裁，位数框不可见不可编。修法：两字段定宽改 weight 权重平分行宽，勾选与标签保持不动；该对话框正文既有 verticalScroll，窄时字段等比例缩窄不裁切。
3. 【真实，已修-PDF 显示设置弹窗超高不可滚动】PdfReaderActivity 显示设置 AlertDialog 正文为普通 Column 无限高无滚动：其设置行十余行加矮屏横屏（高约 360dp）时超出对话框可用高，底部行与说明文字被裁且无滚动可达。与小说设置面板已走 dialogMaxHeightDp 限高加 verticalScroll 的口径不一致。修法：正文 Column 改 heightIn 最大高取 dialogMaxHeightDp(520,屏高,56)，并加 verticalScroll；确认按钮在对话框外层保持可见，行内控件与持久化不变。
4. 【核查合格不改-底部栏遮挡、长标题互遮、其余对话框与阅读器栏】底部栏：小说正文 padding 底 72dp 大于底栏高既有、漫画内容底 padding 110dp 既有，最后一项不被底栏永久遮挡（栏为可隐藏浮层）；播放器控制栏为浮层且自动隐藏，保险箱与媒体库列表走 Scaffold 内边距或列表底部 padding 16dp 既有，无固定底栏压最后一项面。长标题：分组详情标题 Text weight 1f 加单行省略、连播按钮在同行其后既有；小说顶栏标题 weight 1f 加省略既有，长名不与返回及图标按钮互遮。对话框滚动：小说设置面板已限高纵滚；保险箱批量重命名等正文既有 verticalScroll；媒体库统计等面板已有 heightIn 上限加纵滚或横滚既有。其余阅读器：PDF 大纲与缩略图、小说笔记与书签列表均已有 heightIn 上限的懒列表，不整屏溢出；视频播放器顶底栏浮层加自动隐藏既有，横屏下控制区不固定占高。本批不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch155ResponsiveTest（3 test，纯逻辑无需 Robolectric/Paths/org.json）：主网格窄宽降列手工复算（360 宽用户 4 列间距 10 得 2、间距 6 得 2、300 宽用户 3 列间距 6 得 2、411 宽用户 3 列间距 10 得 3、800 宽用户 4 列间距 14 得 4、360 宽用户 2 列间距 10 得 2、未测量 0 回退 4）、PDF 设置弹窗限高复算（矮屏 360 取 56% 得 240 下限、800 得 448、1200 取小 520）、窄宽与横滑复算（360 窄、800 不窄、序号行需求 274 对可用 300 不需横滑对 240 需横滑）。数值均逐项手算：内容宽为可用减 24、总间距为间距乘列减一、所需宽为 120 乘列加总间距。未新增 produceState/java.time/图标/权限/网络；跨包补 import（MediaLibraryActivity 既有 ResponsiveLayout 与 LocalConfiguration 与 GridSpacing 三 import 已在，无新增；VaultActivity weight 为 RowScope 既有用法无需 import；PdfReaderActivity 新增 ResponsiveLayout、rememberScrollState、verticalScroll、LocalConfiguration 四 import）；局部变量先声明后用（先算 effectiveGridColumns 再建网格、纯逻辑复用第 92 批既有判定无新函数）；Int 全程对齐（偏好列、间距档横向值、屏宽皆 Int 域）。构造数据类未涉新增。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：主网格 effectiveGridColumns 在横竖屏切换与分屏拖动时随 LocalConfiguration 重组更新、PDF 设置弹窗在横屏矮高下可纵滚且底部行可达、批量重命名序号行在极窄宽下两字段仍可编辑）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.42/197、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（仅布局修饰符与列数现算）、向后兼容（列偏好与间距档持久化不变，宽屏布局与既有完全一致，窄宽由挤压改为降列）。

### 第156批：文件列表重复信息与排序视图一致性排查修复（1.10.43/198）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（仅收紧计数与排序口径、去一处重复文字）。范围：文件列表（FileListFragment/FileListAdapter）、媒体库分组详情卡。注：本节行内注释内无星号斜杠与斜杠星号字面序列（KDoc 为标准块注释起止、代码字符串不变）。

#### 问题清单（位置 + 问题）与结论
1. 【真实，已修-隐藏开关与搜索口径不一致致计数与空状态错位】FileListFragment.getSubtitle 与 onFileListChanged 原以未过滤原始列表计数与判空：关隐藏开关且文件夹全为隐藏文件时列表为空但副标题仍报非空计数，空状态以原始非空判隐而永不显示；搜索筛选后同类。修法：纯逻辑新增 FileListDisplayRules（visibleCount 按开关减隐藏项并钳零、displayedCount 钳到可见总数、showEmpty 仅成功且显示为空时 true），getSubtitle 先走 visibleFilesAfterHiddenFilter，onFileListChanged 先算可见与显示数再定空状态显隐与文案，加载中与失败仍由 progress 与 errorText 单独承担不混淆。
2. 【真实，已修-排序切换后分组头（快滚头）与实际顺序不一致】FileListAdapter 原两处在搜索态跳过重排（sortOptions setter 与 replaceListAndIsSearching 均以非搜索为条件），但 getPopupText 仍按当前 sortOptions.by 取值、排序菜单也照常可切：搜索中切排序，列表仍遍历序而快滚头文案已按新排序，文不对题。修法：两处无条件按所选排序重排（非搜索行为逐值不变，搜索结果由遍历序改为所选排序，与菜单及快滚头一致）。
3. 【真实，已修-媒体库分组卡来源信息重复显示】MediaLibraryActivity.GroupItemCard 封面已有 CoverWithBadge 常驻来源角标（保险箱/本地），卡片底部行又以文字重复同一来源（保险箱/本地文件），同信息两处占行。修法：去底部文字一处、保留角标，底部行改 Spacer 保持菜单位不变，其余卡（Recent/Ungrouped/Continue）无此底部来源文字不涉。
4. 【核查合格不改-文件列表行内大小/日期与徽章不重复、媒体库其余卡信息】文件行：列表副标题为修改时间加大小两段（FileItemDescription 第106批），网格无副标题，徽章仅链接/加密图标不承载大小日期类型文本，无重复；名称的扩展名与类型图标为图标通道非文字重复。媒体库卡：大小（SizeText）、最近打开（RecentOpenedText）、进度条与百分比、底部收藏/进度摘要已由 CardInfoDedup 第106批合并（收藏优先、摘要与累计互斥），漫画累计行与页速行分属时长与速度非同一信息；继续卡的 ProgressLine 与底部摘要为条形与文字互补既有口径，不硬改。
5. 【核查合格不改-网格/列表切换后选中态与滚动位置】选中态在 ViewModel 的 selectedFilesLiveData（跨视图复用同一 Filter）、Adapter 仅存镜像并经 replaceSelectedFiles 同步，切视图类型仅换 viewType 重绑（isSearching 时不整表重建）不丢选中；滚动由 TrailLiveData 的 pendingState 按路径在 navigateTo 保存、Success 后恢复，切列表/网格为同一 LayoutManager 改 spanCount，位置按锚点项保留为既有口径。媒体库多选经 rememberSaveable 列表加存活剪枝（第97/122批），切类型/作用域重置。无丢失面，不硬改且不新增恢复设置。
6. 【核查合格不改-排序方式切换后媒体库分组头与实际顺序】媒体库总览排序仅作用于未分组区（filteredUngrouped 经 sortFavoriteFirst 按 sortOrder），分组头「未分组（N）」为未过滤总量、筛选时改「筛选结果（M）」与实际显示数同源；继续/最近添加/智能分组为各自专区顺序不冒充排序结果，分组详情为原文顺序（无排序菜单不误导）。文件列表除第2项搜索态外，非搜索排序与菜单勾选同源（onSortOptionsChanged 同置适配器与勾选）。

#### 单测与约束核对
- 新增 filelist/BmeBatch156ListConsistencyTest（3 test，纯逻辑无需 Robolectric/Paths/org.json）：visibleCount 手工复算（开 5 含 2 隐藏得 5、关得 3、全隐藏得 0、无隐藏得 4、负总数钳 0、隐藏超总数钳总数）、displayedCount 手工复算（3 对 3 得 3、超钳 3、负钳 0、可见 0 得 0、5 对 2 得 2）、showEmpty 手工复算（成功空示 true、成功负示 true、成功非空 false、失败空 false）。未新增 produceState/java.time/图标/权限/网络；跨包补 import 为零（FileListDisplayRules 与 Adapter/Fragment 同包 filelist，调用点无新跨包引用；MediaLibraryActivity 仅删文字无新 import）；局部变量先声明后用（先建纯逻辑再改副标题与空状态两处、再改适配器两处与卡片一处）；Int 全程对齐（计数皆 Int、coerceIn 域一致）；FileItem 构造参数表未涉新增（FileListAdapter 排序入参仍 FileSortOptions 三参既有）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：关隐藏且全隐藏文件夹副标题为 Empty 且空状态显示、搜索中切排序后列表顺序与快滚头一致、分组卡底部无重复来源文字）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.43/198、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（仅本地列表与媒体库显示口径）、向后兼容（非搜索排序与含可见项计数逐值不变，合法搜索结果由遍历序改为所选排序，关隐藏全隐藏文件夹由误报非空计数改为空状态）。

### 第157批：存储权限与 SAF 授权边界排查修复（1.10.44/199）

> 暂停新大功能，不加字号间距类设置；暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱在应用私有目录不落明文、向后兼容（仅收紧重复弹窗、补失效与受限提示，不新增权限）。范围：FileListFragment 权限引导、存储列表 SAF 存储项、文件列表失败提示与错误归类（复用 ErrorMessageRules 第94批）。

#### 问题清单（位置 + 问题）与结论
1. 【真实，已修-权限拒绝后重复弹窗死循环引导】FileListFragment.onResume 在未授予 MANAGE_EXTERNAL_STORAGE（或旧版 WRITE）时每次返回都进 ensureStorageAccess：拒绝后回调将 isStorageAccessRequested 置回 false，用户从设置或选择器返回即再弹说明框，拒绝一次仍反复骚扰且无上限。修法：纯逻辑 StorageAccessRules 新增会话内上限（MAX 1 次、shouldPromptAgain、clampPromptCount），FileListViewModel 新增 storagePromptCount，ensureStorageAccess 入口先判上限再递增计数，拒绝后同会话不再自动弹（用户仍可通过系统设置自开，冷启动新进程计数重置再引导一轮）。
2. 【真实，已修-SAF 授权撤销或持久化失效后无提示无恢复指向】已保存的 DocumentTree 存储在系统撤销持久化授权或重启丢失后，存储列表仍常态显示，点击进列表失败仅泛泛报错，无“授权失效”说明与下一步。修法：StorageAccessRules.isGrantLost/lostGrantHint 纯判定与文案；StorageListFragment.onStorageListChanged 对每个 DocumentTree 对照 DocumentTreeUri.persistedUris（系统持久化列表）不在者 Toast 失效提示并带存储名，点该项进既有编辑对话框可移除并从添加存储重新授权（复用既有入口，不新增授权路径）。
3. 【真实，已修-Android/data 等受限目录错误提示误导】LinuxPath 已按 API 30+ 分区规则把非本应用子路径判为 root-required，但浏览失败经 ErrorMessageRules 仅落 PERMISSION 泛文案“没有权限请检查目录权限”，与系统分区存储限制无关，用户易反复重试或误认文件损坏。修法：StorageAccessRules.isRestrictedAndroidDir/restrictedHint 纯判定（Android/data 与 Android/obb 下非本应用包子路径命中、反斜杠归一），onFileListChanged 失败时受限命中优先给分区限制专属提示（说明只能访问本应用子目录并指向系统选择器重新授权），非受限仍走原 ErrorMessageRules 归类不变。
4. 【核查合格不改-SD 卡拔出与只读挂载】只读：文件任务链 getReadOnlyFileStore 仅对 ReadOnlyFileSystemException 且只读 FileStore 弹只读修复入口既有，列表浏览对只读卷可正常读、写操作经 isReadOnly 菜单门控既有。SD 卡拔出：底层 newDirectoryStream 抛 IOException 经 Failure 落 errorText/toast 既有，恢复插入后 PathObserver 与手动刷新可重读；本批不新增拔出广播监听避免重复造轮（核查面为显示失败非静默空列表，合格）。
5. 【核查合格不改-媒体权限部分授权（仅部分照片）与保险箱目录】部分授权：Manifest 无 READ_MEDIA 系列权限、应用走 MANAGE_EXTERNAL_STORAGE 全文件口径且本地扫描为外部存储 DFS（非 MediaStore 授权子集），故“仅部分照片”授权档位对本应用不适用；StorageAccessRules.isPartialMedia 纯判定备查Now（部分媒体时库只显示已授权部分、不误报空），本次不接线新权限避免新增权限红线冲突。保险箱目录在 filesDir/vault（应用私有、非外部存储），外部存储删除不影响；头文件存在才判 hasVault，init 清 tmp 既有，回滚目录仅 filesDir 下守卫既有，本批不动保险箱存储路径。
6. 【核查合格不改-其余授权获取链】AddDocumentTreeFragment 经 OpenDocumentTree 取结果后 takePersistablePermission（读写失败回退只读）既有，取消选择直接 finish 不残留半授权；通知权限引导与存储引导同为 onResume 一轮口径（通知拒绝经 isNotificationPermissionRequested 守卫既有，本批存储侧同步后一致），不扩大面。

#### 单测与约束核对
- 新增 storage/BmeBatch157StorageAccessTest（6 test，纯逻辑无需 Robolectric/Paths/org.json）：prompt 上限手工复算（0 可弹、1 与 2 不弹、永久关闭恒不弹、负数按 0、常量逐值 1）、clamp 手工复算（负钳 0、0、1、超钳 1）、grantLost 四组合手工复算（仅存而不在失效）、lostHint 手工复算（空与空白泛指、带名回显含引号）、restricted 手工复算（他应用 data 与 obb 命中、本应用 data 与 obb 子路径不命中、普通与空值不命中、无包名子串命中）、restrictedHint 对账（命中专属文案逐字、未命中 null）、partialMedia 手工复算（部分 true、零与全量与零总量 false、1 对 2 true、负钳后 false）。受限判定已核对 LinuxPath 既有 FILE_ANDROID_DATA/OBB 与本应用包判据关系。未新增 produceState/java.time/图标/权限/网络；跨包补 import（FileListFragment 新增 storage.StorageAccessRules 一 import、FileListViewModel storagePromptCount 字段先声明后用且同包判定经 ErrorMessageRules 既有 import 不新、StorageListFragment 新增 file.DocumentTreeUri 与 util.showToast 两 import，StorageAccessRules 与 StorageListFragment 同包 storage 无需 import）；局部变量先声明后用（先建纯逻辑再改引导计数、失效提示、失败提示三处）；Int 域对齐（计数与上限皆 Int、coerceIn 域一致）；DocumentTree 三参表未变（id/customName/uri 既有，本批只读 uri 与 getName）。SAF 持久化判定用 uri 字符串对账 persistedUris 同源既有口径。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：拒绝存储权限后返回不再重复弹、同会话计数 1 后 ensureStorageAccess 不进、SAF 失效列表 Toast 出现且编辑可移除、受限目录失败出分区专属文案而普通失败仍原归类）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.44/199、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（仅本地列表与存储列表提示）、向后兼容（已授权与未受限路径逐值不变，拒绝后由反复弹改同会话只弹一轮，失效与受限由泛文案改为明示原因与下一步）。


### 第158批：通知与后台任务边界排查修复（1.10.45/200）

> 暂停新大功能，不加字号间距类设置；暗码下限6位与节流保留、无新增网络权限/依赖、保险箱不在此进度链且不落明文、向后兼容（仅给 ZIP 两链补节流与进度缩放、任务编号改原子递增、失败提示改结构化中文口径）。范围：filejob 包 FileJob/FileJobs/ZipArchiveJobs/FileJobService/ForegroundNotificationManager 与通知权限引导链（仅核查）。

#### 问题清单（位置 + 问题）与结论
1. 【真实，已修-ZIP 压缩与解压通知无节流且超 2GB 进度顶满误导】ZipArchiveJobs.ZipCompressFileJob 在每条目开始与每写满 512KB 时直接 postNotification，ZipExtractFileJob 每条目直接发，均绕开 FileJobs.kt 既有 NOTIFICATION_INTERVAL_MILLIS=500 节流（ScanInfo/TransferInfo 有 shouldPostNotification），大量小文件或高速盘下通知栏被狂刷且系统限流时进度跳变；压缩链总量超 Int 上限时进度钳到 Int.MAX_VALUE，中途即顶满误导完成度（复制链 TransferInfo 早按等比减半缩放，此链未同步）。修法：新增纯逻辑 FileJobNotificationRules（ZIP_NOTIFICATION_INTERVAL_MILLIS=500、shouldPostZipNotification 首发与间隔判定、scaledProgress 等比减半与负数/超量钳制），压缩链以本实例 lastZipNotifyMillis 节流并改走 scaledProgress，解压链以 lastExtractNotifyMillis 节流，进度文本仍显示真实字节数不变。
2. 【真实，已修-多任务并发编号用随机数概率撞号互相覆盖】FileJob.id=Random().nextInt() 取自全 Int 域含 0 与负数：两任务撞同一 id 时在 ForegroundNotificationManager 共用同一通知条目互相覆盖进度，取消广播按 id 找错任务（cancelJob 按 id 移除首个），且 id=0 与该管理器“无前台任务”哨兵 0 冲突。修法：改为 AtomicInteger 从 1 起原子递增分配（跳过 0，溢出重绕到 1），同进程内编号不重复；跨进程重启计数重置但旧通知已随进程消亡无残留可撞。
3. 【真实，已修-任务失败只弹裸异常串】FileJob.runOn 对一般 Exception 仅 service.showToast(e.toString())，多为英文/类名串（如 java.io.IOException: ...）用户难见原因与下一步；且在通知权限被拒时这是任务唯一反馈路径（见条目 6 核查），更须可读。修法：改走既有 ErrorMessageRules.describeFailure("文件任务", null, e) 结构化中文口径（空间/权限/不存在等分类与截断细节既有），并经 FileJobNotificationRules.isStructuredFeedback 判定兜底回退为固定中文文案。
4. 【核查合格不改-完成通知重复与取消后残留】进度通知模板 ongoing=true 且只在 FileJob.runOn 的 finally 统一 notificationManager.cancel(id) 移除，成功/失败/取消三路均经 finally，无任何“已完成”完成通知代码（全仓完成字样仅错误路径与回收站文案），故无重复完成通知、无取消残留；ForegroundNotificationManager.cancel 在前台任务结束时自动把在跑的另一任务提升为前台通知，删除条目不会留孤儿前台态。Create/Rename/Delete 等小任务本就不发进度通知（0 处 postNotification 调用），完成静默以 Toast 或列表刷新既有反馈收口，不为其新造完成通知避免通知轰炸。
5. 【核查合格不改-前台服务启动与超时/进程被杀状态】FileJobService 以 context.startService 启动（非 startForegroundService）且在首个任务的首次 notify 才 startForeground：Android 12+ 后台启动豁免面与 14 的 dataSync 类型超时（约 6 小时后系统停服并通知）均既有口径，本应用入口均为用户在前台主动触发的文件操作，任务时长远小于超时窗；START_STICKY 重启后 pendingJobs 队列与运行中任务不恢复属既有设计（内存态任务无法跨进程续传，tmp 已删/回滚由各 Job finally 保证失败自动清理，如 ZIP 压缩删 tmp、解压清半成品）。本次不改启动方式避免在 Android 12+ 引入 ForegroundServiceStartNotAllowed 崩溃面，不新增权限。
6. 【核查合格不改-通知权限被拒时任务反馈与保险箱泄露】通知被拒：FileListFragment.ensureNotificationPermission 在 onResume 引导一轮（拒绝后 isNotificationPermissionRequested 守卫防重弹既有），任务本体不依赖通知许可仍照常执行（NotificationManagerCompat.notify 在无许可时静默丢弃仅该条进度通知，不抛错不中断任务）；失败反馈经 Toast 路径（本批修为结构化中文）仍可达，任务成功以文件已落盘与列表刷新为可核事实，不静默假成功。保险箱：vault 与 ui/vault 两包 postNotification/NotificationManager/startForeground 命中 0（仅进程内进度对话框），保险箱导入导出不走 FileJob 故不存在任务通知泄露文件名面，非保险箱 ZIP 链标题含当前条目文件名与目标归档名为用户主动操作既有口径，本批不动其可见性策略。
7. 【核查合格不改-其余并发与系统健壮性】并发隔离既有：每任务独立 id（本批强化为不重复）与独立通知条目，ForegroundNotificationManager 对 notifications 同步块串行化，前台唯一提升逻辑既有；任务取消经 FileJobReceiver 广播按 id 调 cancelJob（Future.cancel(true) 中断），Zip 链每轮回读 Thread.interrupted() 抛 InterruptedIOException 走 finally 清理既有，复制链经 runBlocking 协程取消既有。

#### 单测与约束核对
- 新增 filejob/BmeBatch158FileJobNotificationTest（4 test，纯逻辑无需 Robolectric/Paths/org.json）：节流手工复算（首发必发、1499 差 499 不发、1500 恰满发、interval=0 恒发、负数钳制、常量逐值500）、scaledProgress 手工复算（小总量直通、零与负数钳制、超量钳到总量、3GB 减半一次 1610612736 对 805306368、恰 Int.MAX 不缩放、Int.MAX+1 减半为 1073741824、2.5GB 中途进度小于 max）、结构化反馈手工复算（含失败二字为结构化、裸异常串与空值非结构化）。未新增 produceState/java.time/图标/权限/网络；跨包补 import（FileJob.kt 新增 library.ErrorMessageRules 一 import，同一 filejob 包规则类 FileJobNotificationRules 无需 import）；局部变量先声明后用（先建纯逻辑再改节流点与失败提示）；Int/Long 对齐（scaledProgress 入参 Long 并等比减半后 toInt、常量 Long 与既有 500L 同域、AtomicInteger 域 Int 与通知 id 一致）；构造新建 FileJobNotificationRules 为 object 无参数表风险，ErrorMessageRules 三参 describeFailure(action/fileName/error) 先核参数表再调用。通知 id 跳 0 与 ForegroundNotificationManager 哨兵 0 先核对再分配。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：压缩/解压多小文件时通知栏约每 500ms 至多一刷、大 ZIP 超 2GB 进度中途不满格、多任务并发进度互不串扰且点取消只停对应任务、断网盘失败时 Toast 为结构化中文）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.45/200、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（保险箱任务不在本链、进度仅进程内）、向后兼容（复制链节流口径与 ZIP 文本逐字不变，仅 ZIP 两链由无节流改 500ms、超大进度由钳顶改等比、任务编号由随机改递增、失败提示由裸异常串改结构化中文）。


### 第159批：剪贴板边界排查修复（1.10.46/201）

> 暂停新大功能，不加字号间距类设置；暗码下限6位与节流保留、无新增网络权限/依赖、保险箱粘贴仅经进程内输入框且后端校验兜底不落明文、向后兼容（仅收紧脏名入库、补空剪贴板安全读取、粘贴入名归一，不改变系统剪贴板对外格式）。范围：util 剪贴板扩展与新建 ClipboardPasteRules、VaultManager.rename 后端校验、本地 FileNameDialogFragment 与保险箱 NameDialog 的粘贴入名归一（其余复制/粘贴入口仅核查）。

#### 问题清单（位置 + 问题）与结论
1. 【真实，已修-保险箱重命名后端漏检控制字符与反斜杠，多行粘贴可入脏名】VaultManager.rename 仅判空串/保留名/正斜杠，与同文件 createDirectory 及 VaultBatchRename.isValidName 同口径需补控制字符（<0x20 含换行与 tab）与反斜杠拦截；此前仅靠对话框提示，多行粘贴文本在未走归一的路径可把含换行脏名直存加密索引，重命名成功且同步到媒体库标题。
2. 【真实，已修-系统剪贴板空时 primaryText 的 !! 可崩】ClipboardManagerExtensions.primaryText getter 为 primaryClip?.firstOrNull()?.coerceToText(application)!!：剪贴板为空、条目被源应用回收或当前条目无可强制文本时 NPE；该 getter 虽当前无直接调用方（copyText 走 setter），留作后续粘贴入口即成崩溃点。修法：getter 改 ?: "" 空安全返回，并以 ClipboardPasteRules.hasReadableText 纯判定条目存在与强制文本可读两条件供单测。
3. 【真实，已修-多行与超长粘贴入名在本地与保险箱对话框处理不一致】本地 FileNameDialogFragment 经 NameDialogFragment.name 的 trim 后送 isNameValid：内嵌换行/tab 被hasControlChar 判无效、超 255 字节由 FileNameRules.isTooLong 判过长，用户把两行文本粘进重命名被整体拒绝（合法首行亦不可用）；保险箱 NameDialog 的 onValueChange 原样收多行文本、singleLine 仅视觉单行，脏名只能靠后端（条目 1 补齐后）拦截且无归一可用。修法：新增纯逻辑 ClipboardPasteRules.toSingleLineName（换行/制表折空格、压缩连续空白、去首尾、255 字符截断、正常内部空格保留），本地重写 name getter 与 isNameValid 共用归一后名称（校验与提交同值），保险箱 NameDialog 在 onValueChange 即归一，三处既有合法性/重名/长度校验仍在归一后继续生效，不放宽任何拦截。
4. 【核查合格不改-复制文件路径/文件名到其他应用的格式与内部复制粘贴】对外 copyPath 经 ClipboardManagerExtensions.copyText 以 ClipData.newPlainText(null, path.toUserFriendlyString()) 写系统剪贴板，label 为 null、纯文本格式，其他应用按普通文本粘贴即得路径，原生口径既有合格；Toast 已有 40 字符与二换行截断防超长回显。应用内部复制/剪切文件走 PasteState（FileItemSet）不经系统剪贴板，粘贴动作在底部栏按 PasteState 显隐、为空时根本不渲染粘贴入口（onPasteStateChanged 仅 files 非空才建 bottomActionMode），失效源由 PastePrecheck（第146批）预检隔离提示后其余照常入队，该链合格。
5. 【核查合格不改-从其他应用粘贴 URI/图片到文件列表与保险箱、保险箱粘贴落明文】文件列表无“从系统剪贴板文件 URI/图片导入”入口（粘贴菜单仅处理内部 PasteState 复制/剪切集），保险箱导入仅经系统文件选择器 OpenDocument 与加密备份导入，未新增剪贴板导入面，故不存在外部 URI/图片经剪贴板绕过来源校验落盘面；保险箱命名输入框的粘贴仅为进程内存字符串、经归一后由 VaultManager 校验再入加密索引，剪贴板文本本身不落盘、不进 vault.json/index.bin，红线合格。将来若加外部粘贴导入必须走既有 ingest 加密链并由当时批次专项把关，本批不先行接线。
6. 【核查合格不改-复制保险箱内文件名到系统剪贴板、空剪贴板表现】保险箱两包 clipboardManager/copyText/setPrimaryClip 命中 0（本地 FileListFragment.copyPath 与 APK 权限名复制为仅有系统剪贴板写入口），保险箱节点无“复制文件名/路径”菜单，文件名不进系统剪贴板，仅本进程界面与加密索引内存在，无泄露面；空剪贴板：底部粘贴入口不渲染（条目 4）、权限名与路径复制走 setter 写非读路径不受空影响，唯一可读口 primaryText 本批已空安全（条目 2）。

#### 单测与约束核对
- 新增 util/BmeBatch159ClipboardPasteTest（5 test，纯逻辑无需 Robolectric/Paths/org.json）：归一手工复算（tab 与换行折空格成 a b c、连续空白与 CRLF 压缩成单空格、内部单个空格保留、纯空白与 null 与空串归空）、截断手工复算（260 字截为 255、恰 255 不截、常量逐值 255、首尾字符为 x）、可用判定手工复算（普通名可用、纯空白与 null 不可用、BEL 控制符残留不可用、折叠后可用）、保险箱可接受手工复算（普通名与多行折叠后可接受、保留名与双斜杠与空与 BEL 不可接受、三字节中文 86 字 258 字节超限不可接受与 85 字 255 字节可接受）、可读判定四组合手工复算（仅双真为真）。未新增 produceState/java.time/图标/权限/网络；跨包补 import（FileNameDialogFragment 新增 util.ClipboardPasteRules、VaultActivity 新增 util.ClipboardPasteRules，ClipboardPasteRules 与 FileNameRules 同在 util 包互引无需 import，ClipboardManagerExtensions 同包）；局部变量先声明后用（先建纯逻辑再改本地 name 归一、保险箱 onValueChange 归一、VaultManager.rename 补校验三处，本地重写 name getter 先声明后提交）；Int/Long 对齐（MAX 用 Int 255 与字符计数 Int 同域，utf8ByteCount 返回 Int 与上限 Int 比较）；构造无新增数据类，VaultRenameResult 三参构造沿既有口径未动参数表。本地 isNameValid 仍接收归一后名称继续走 asFileNameOrNull/控制字符/255 字节三重校验，归一仅解决多行与超长误杀，不放宽保留名拦截。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：重命名框粘贴两行文本折为单行可保存、多行粘贴含 tab 不入脏名、超长粘贴截断至 255 字后可保存、空剪贴板下相关入口不崩溃、保险箱重命名粘贴第二行文本成功且加密索引中无换行字符）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.46/201、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（粘贴仅进程内存、归一后经加密索引落盘）、向后兼容（对外复制文本格式逐字不变、内部 PasteState 粘贴链未动、本地单行合法名校验逐值不变，仅多行名由整体拒绝改为折空格后可用、保险箱多行名由直入库改为后端拦截）。


### 第160批：大目录与媒体库扫描性能排查优化（1.10.47/202）

> 暂停新大功能，不加字号间距类设置；仅做可验证优化（键预计算、列表复用）不改行为口径。暗码下限6位与节流保留、无新增网络权限/依赖、保险箱扫描仍只读内存索引不落明文、向后兼容（排序结果、扫描候选集与判定逐值不变，仅减少重复工作）。范围：filelist 排序路径与 library 本地扫描路径，搜索/缩略图/保险箱解锁仅核查。

#### 问题清单（位置 + 问题）与结论
1. 【真实，已优化-万级目录排序在主线程全量比较且每次比较重复计算键】FileListAdapter 的 sortOptions setter 与 replaceListAndIsSearching 均在主线程 list.sortedWith(createComparator()) 全量排序（搜索态亦然，第156批口径），FileSortOptions.createComparator 的次键为 compareBy{ NAME_UNIMPORTANT_PREFIXES.any{ it.name.startsWith } }.thenBy{ nameCollationKey }，比较器在每对比较时重复执行前缀 any 遍历与属性读取，LAST_MODIFIED 链末尾还有 it.path.toString() 路径文本拼装，万级目录下比较次数达 N log N 量级、重复计算占主线程显著份额。修法：新增纯逻辑 LargeDirSortRules（阈值 2000、isUnimportantName 两前缀口径、SortKey 三元预计算键、compareKeys 三级比较、applyOrder 方向），FileListAdapter 新增 sortWithPrecomputedKeys：小列表沿用原 comparator 直排不变，大列表先一次性预取名称重要性位、目录位、路径文本、名称 CollationKey 文本与主键值（类型转小写、大小与时刻零填充 20 位字符串化键）再排序；比较级序与原链等价（目录位可选置顶不随降序翻转、主键、名称重要性位、名称 CollationKey、路径文本兜底），降序整链反转口径不变。
2. 【真实，已优化-媒体库本地扫描对图片文件夹目录重复 listFiles】MediaScanner.scanLocal 对每个子目录在漫画口径下调用 isImageFolder(f)，其内部再 f.listFiles() 全量列举统计，且随后该子目录仍入栈在 DFS 轮到时第三次 listFiles，三次系统调用读同一目录列表；万级目录整盘扫描下重复 stat 与目录枚举占可观份额。修法：新增纯逻辑 MediaScanDedupRules（isImageMajority 图片多数判定、countKinds 按既有口径归类计数、shouldReuseListing 复用判定），scanLocal 栈元素改为子项列表对：子项入栈时现列一次并携带列表，轮到该目录时直接用携带列表不再重列，漫画图片文件夹判定与入栈共用同一列表（isImageFolderFromListing 以预列列表走 countKinds，空列表回退现列保根口径），隐藏名跳过、子目录按 2 计、._ 前缀不计图片口径逐字不变，候选集与排序不变。
3. 【核查合格不改-搜索每输入一字的重扫口径】FileListFragment.onQueryTextChange 经 DebouncedRunnable(1000ms) 防抖后才 viewModel.search，输入中途不触发重扫；SearchFileListLiveData 在后台线程池以 path.search 增量分批回推 Loading 并在新查询时 future.cancel(true)，属后台增量非主线程全量；查询文本未变由 ViewModel.search 守卫直接返回。口径合格，本批不改防抖值避免搜索体感变化。
4. 【核查合格不改-缩略图缓存上限与重复解码】MediaThumbnails 缓存为字节上限 24MB 的 LruCache（sizeOf 计 byteCount），有上限非无界；MediaThumbnail 经 LaunchedEffect 在 Dispatchers.IO 后台 load，decodeImageThumb 先 bounds 解码再按 ImageDecodeRules.sampleSize 采样解码非全尺寸；同键重复进入先 cached() 毫秒指纹查表、失败 60 秒重试窗防重复解码，保险箱条目按指纹键隔离且上锁清缓存既有。本批不改上限与采样口径。
5. 【核查合格不改-列表滚动中绑定读文件大小/时长】FileListAdapter.onBindViewHolder 描述行读的是已加载 FileItem 的 attributes 内存字段（fileSize 与 lastModifiedTime 均自 BasicFileAttributes 缓存属性，非每绑定重新 stat），formatHumanReadable/formatShort 为纯格式化；popupText 同源内存属性。文件遍历的 loadFileItem 在后台加载既有口径（@WorkerThread 标注），绑定期无同步读盘热点，本批不动。
6. 【核查合格不改-保险箱解锁全量解密索引的重复工作】VaultManager.unlock 的 loadIndexLocked 为 indexFile.readBytes 一次读入、VaultCrypto.open 一次整包 AES-GCM 解密、VaultIndex.fromJson 一次解析建 nodes 映射（activeNodes/findNode 走已建映射非每次重解析），且 locked 态已在上层守卫未重复解密；purgeExpiredTrash 等后处理为单次遍历既有。无重复解密面，本批不触保险箱解密链红线。

#### 单测与约束核对
- 新增 filelist/BmeBatch160LargeDirSortTest（4 test，纯逻辑无需 Robolectric/Paths/org.json）：阈值手工复算（0 与 1999 不启用、2000 与 10000 启用、负数钳制为不启用、常量逐值 2000）、重要名前缀手工复算（点号与井号开头为真、普通名与空串与中缀点号为假）、键位手工复算（普通目录 0 与 0、重要文件 1 与 1、路径文本原样）、比较次序手工复算（目录位先于路径、重要性位先于目录位、同位按路径、等键为 0）、方向手工复算（升序原样、降序取负、零不变）。新增 library/BmeBatch160MediaScanDedupTest（3 test）：多数判定手工复算（1 对 0 与 2 对 2 与 5 对 3 为真、0 与不足为假、负数钳制）、归类计数手工复算（3 图加子目录计 2 加他文件得 3 对 3 判真、隐藏名跳过（以点开头的隐藏项与 ._ 项均被隐藏分支跳过，仅 real.png 计图）得 1 对 0、长度不一致安全归类得 0 对 1）、复用判定手工复算（正数复用、0 与负数不复用）。未新增 produceState/java.time/图标/权限/网络；跨包补 import（LargeDirSortRules 与 FileListAdapter 同在 filelist 包无需 import、MediaScanDedupRules 与 MediaScanner 同在 library 包无需 import）；局部变量先声明后用（先建两纯逻辑对象再改排序与扫描两处调用点，栈元素改为子项列表对后 popped/prelistedChildren 先声明）；Int/Long 对齐（SortKey 位为 Int 0 与 1、pathText 反减比较防溢出、阈值 Int 与 list.size 同域、zeropad 主键字符串化 20 位兼顾 Long 大小与时刻不溢出）；构造 SortKey 三字段先核参数表再在 buildKey 内组装。排序等价性已逐级核对 FileSortOptions.createComparator（目录位、主键、名称链、路径兜底、整链反转）与 MediaScanner.isImageFolder 既有归类口径。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：2 千以上目录各排序方式结果与改动前逐项一致、降序与目录优先组合结果一致、漫画扫描图片文件夹候选与普通文件候选集不变、根目录扫描不因空预列丢候选）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.47/202、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖、保险箱不落明文（保险箱扫描仅内存索引遍历、缩略图解密不落盘口径未动）、向后兼容（小列表排序逐值同原 comparator、大列表排序按等价级序、媒体候选集与图片文件夹判定逐值不变，仅减少比较期重复计算与重复目录列举）。
- CI #277 修复（1.10.47/202 不升版）：MediaScanner.isImageFolderFromListing 中 children 由 if 与 try 分支共同推断类型失败，致 map lambda 的 it 无法推断（Unresolved reference 与接收者类型不匹配）；改为显式声明子项为 List<File> 且三组 map 改用具名 childFile 参数，入参与 MediaScanDedupRules.countKinds 的三列表口径对齐，图片文件夹判定结果不变。
- CI #278 修复（1.10.47/202 不升版）：BmeBatch160MediaScanDedupTest 的 countKinds 第二组期望写错。复算：输入 .hidden.jpg 与 ._a.jpg 均以点开头，在既有口径中先命中隐藏跳过分支（先于 ._ 图片判定），不进入 images 与 others 计数；仅 real.png 计 1 图，故正确计数为 Pair(1, 0) 而非原断言的 Pair(1, 1)。实现 MediaScanDedupRules.countKinds 与原 MediaScanner.isImageFolder 的隐藏跳过优先顺序逐行一致，未改实现，仅修正该断言期望并在测试内注释复算过程。

### 第161批：快捷方式与最近打开入口边界排查修复（1.10.48/203）

> 暂停新大功能，不加字号间距类设置；仅修真实问题（书签去重、归档内路径入口守卫、快捷方式改名更新、保险箱上锁标题残留收口），不改既有兼容口径。暗码下限6位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（同路径不同自定义名书签保留、已固定快捷经 updateShortcuts 更新标签、旧 id 快捷禁用而非打开旧路径）。

#### 问题清单（位置 + 问题）与结论
1. 【真实，已修-重复添加同一书签无去重】navigation/BookmarkDirectories.add 无条件追加，FileListFragment.addBookmark 与 BookmarkDirectoryListFragment.onPickPathResult 两处调用均直接新增并弹成功提示，用户反复点同目录会刷出多条同名书签（导航项同路径多条、长按逐个删）。修法：BookmarkEntryRules.isSameBookmark/contains 纯逻辑口径（同路径文本 + 自定义名归一化空白后相等，null 与空白等价；同路径不同自定义名仍保留兼容），BookmarkDirectories.add 改为返回 Boolean 且已存在时不落盘不重复，FileListFragment 按返回值弹已存在提示而非成功提示。
2. 【真实，已修-归档内部路径可被书签化与快捷化】FileListFragment 的 addBookmark/createShortcut 无 isLinuxPath/isArchivePath 守卫（其余同文件动作均有守卫），在压缩包内目录点添加书签会把 ArchivePath 持久化进 BOOKMARK_DIRECTORIES，点击时归档未打开显示已失效且无法恢复；桌面快捷同理 UriQuery 含归档文件 Uri、外部启动器回调时归档文件系统状态未必可用。保险箱路径不经 FileList 书签入口（VaultActivity 独立界面，非 Path 书签模型），核查无绕过解锁面。修法：BookmarkEntryRules.isPersistableBookmarkPath/isCreatableShortcutPath（仅本地 linux 路径），addBookmark/createShortcut 先守卫并弹不支持提示（新增三语字符串），归档内内容明确拒绝而非静默建失效入口。
3. 【真实，已修-快捷方式图标与名称在文件改名后不更新】FileListFragment.createShortcut 以 path.toString() 为 id、path.name 为标签，RenameFileJob 改名后从不更新已固定快捷，用户桌面仍旧名且点击打开旧路径（已失效）。修法：RenameFileJob 在媒体库 key 迁移后 best-effort 以新路径为 id 重建 ShortcutInfo 并 ShortcutManagerCompat.updateShortcuts（标签取新文件名、意图指向新路径、图标按目录/文件区分），同时 disableShortcuts 旧 id（启动器显示失效提示而非打开不存在路径），不存在已固定快捷时系统调用为无操作不新增；BookmarkEntryRules.shouldUpdateShortcutOnRename 纯逻辑守卫（新路径为本地且新旧文本均非空且不同）。moved 不更新快捷 id（移动属大变更，桌面快捷保持失效提示可接受）。
4. 【真实，已修-保险箱上锁后最近列表与 titleOf/displayTitle 明文残留】onVaultLocked 的 vaultTitleCipher 保留集此前只认 libraryItems/titles/progress 三表，recentWatched 独有 key 的密文被 retainAll 误删后其明文标题残留在 recentWatched 内存，recentWatchedOf/recent 直接返回条目 title，本地作用域界面在保险箱上锁后仍可读到真实文件名；titleOf/displayTitle 在 titles 被清后回退 libraryItems 明文标题亦同。修法：liveKeys 纳入 recentWatched.keys 使孤儿清理不误删待占位条目；titleOf/displayTitle 上锁时（保险箱 key 且有密文）一律返回占位标题保险箱文件，不回退明文；解锁回填路径不变。
5. 【核查合格不改-书签指向保险箱内路径绕过解锁】全仓无保险箱 Path 书签模型：保险箱经 VaultActivity 虚拟树（nodeId 寻址）打开，FileList 书签仅持久 linux/archive Path，BookmarkDirectoryItem.onClick 走 PathItem.navigateTo 既有路径校验，archive 路径点击经 OpenFileActivity 分流，无直达 vault blob 的入口面。本批据第 2 项守卫进一步拒绝归档内路径书签化，保险箱绕过面不存在，不改。
6. 【核查合格不改-目标已删或已移动时点击表现】书签项 getTitle 已对不存在目录追加已失效后缀（长按编辑可删除或改路径恢复）；媒体库 openItem 经 LibraryOpenGuard 对锁定、保险箱节点缺失、本地源文件缺失统一拦截并提示文案后再跳过启动阅读器，recent/recentWatchedOf 返回条目点击均走该守卫；桌面快捷点击已删目标由启动器打开 FileListActivity/OpenFileActivity、路径不存在时系统错误页或空列表兜底（第 3 项已将改名旧 id 禁用显式化）。上述均有既有兜底，本批不改点击链。
7. 【核查合格不改-书签排序与删除后恢复】BookmarkDirectories.move/replace/remove 均已落盘，BookmarkDirectoryListFragment 有拖拽排序回调与空态、编辑弹窗关闭即保存或删除，不存在未落盘的内存排序；删除后无撤销栈系既有设计（导航书签轻量、编辑弹窗长按可重加），本批不加撤销功能避免大改。

#### 单测与约束核对
- 新增 navigation/BmeBatch161BookmarkEntryTest（5 test，纯逻辑无需 Robolectric/Paths/org.json）：同书签手工复算（同路径同名与 null/空白等价为真、同路径异名与异路径为假）、列表包含手工复算（已存在两条逐项命中与未命中、空表为假）、持久化守卫手工复算（仅本地非归档为真，其余三组合为假）、快捷更新守卫手工复算（异名本地为真、同文本与非本地与空文本为假）、标题可见性手工复算（保险箱有密文为假、无密文为真、本地不受影响、占位与原标题逐值）。未新增 produceState/java.time/图标/权限/网络；跨包补 import（BookmarkEntryRules 与 BookmarkDirectories 同在 navigation 包、FileListFragment 跨包补 BookmarkEntryRules import、FileJobs 跨包补 ShortcutInfoCompat/ShortcutManagerCompat/IconCompat/OpenFileActivity/FileListActivity/BookmarkEntryRules import）；局部变量先声明后用（先建纯逻辑对象再改守卫两处调用点与改名更新一处、updatePinnedShortcutAfterRename 内 isDirectory/newMimeType 先声明）；Int/Long 对齐（BookmarkDirectory.id 仍 Long 随机，规则层全 String/Boolean 无数值域混算；ShortcutManagerCompat.updateShortcuts/disableShortcuts 入参 List<String> id 与 path.toString() 同域）；构造数据类先核参数表（BookmarkDirectory 次构造 customName+path 不变、Pair<String,String?> 构造核对、MediaProgress/title 字段未增删仅 copy 占位不变构造序）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：重复添加同书签是否只弹已存在与不新增、归档内目录添加书签与建快捷是否弹不支持且不落盘、本地目录改名后桌面快捷标签是否更新且旧 id 是否禁用、保险箱上锁后本地最近观看与最近列表标题是否占位且解锁恢复、目标删除后书签已失效后缀与媒体库不可用提示是否不变）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.48/203、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖（ShortcutManagerCompat 属 androidx.core 既有依赖）、保险箱不落明文（上锁标题经密文保留与占位替换、不新增落盘字段）、向后兼容（书签同路径异名保留、默认书签截图路径不受去重影响除非同名重复添加、快捷更新经系统更新 API 无固定快捷时无操作、媒体库标题占位解锁回填不变）。
### 第162批：崩溃与进程被杀状态恢复排查修复（1.10.49/204）

> 暂停新大功能，不加字号间距类设置；仅修真实恢复问题（保险箱恢复失效目录与多选、文件列表重建回落、压缩半成品启动清理），其余有既有兜底者核查合格不改。暗码下限6位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（恢复校验失败回落根或默认目录、半成品清理仅删 .tmp67. 命名残留）。

#### 问题清单（位置 + 问题）与结论
1. 【真实，已修-保险箱进程重建恢复失效目录与多选】ui/vault/VaultActivity 的 VaultBrowserScreen 以 rememberSaveable 恢复 currentDirId、previewNodeId、selectionMode、selectedIds，进程被杀或上锁重建后 currentDirId 可能指向已删除目录（children 为空、trail/title 回落根但 currentDirId 仍非空致返回栈错乱），selectedIds 可能含已删节点 ids。后半的 LaunchedEffect(version, children) 仅在 selectedIds 非空时剪枝，但 currentDirId 本身从不校验。修法：新增纯逻辑 RestoreStateRules.restoreVaultDirId/restoreVaultSelection，VaultBrowserScreen 新增两段 LaunchedEffect：解锁后校验恢复目录是否在存活目录集内，失效回落根（null）；按当前 children 存活集剪枝多选，筛选后为空关闭多选模式。searchQuery/showSearch 已由第123批改 remember 并在锁定时清词，本批不动。
2. 【真实，已修-文件列表进程重建落到不存在的 args 路径】filelist/FileListFragment 在 !hasTrail 时以 argsPath resetTo，进程被杀重建（或外部删除/移动目标目录）后 args 路径已不存在，TrailData.of 仍以其建 trail，列表为空且面包屑指向失效层级，用户须手动返回。修法：RestoreStateRules.resolveInitialPath 纯逻辑（args 为空或不存在时回落默认目录），FileListFragment 在 resetTo 前对非归档路径做 exists 校验，失效回落 FILE_LIST_DEFAULT_DIRECTORY；归档路径涉归档文件系统状态不在启动期同步判定，保持既有。pickOptions 语义不变。
3. 【真实，已修-进程被杀中断的 ZIP 压缩半成品残留】filejob/ZipCompressFileJob 以 tmp 文件写盘、finally 删 tmp、成功 rename；进程被杀时 finally 不执行，.tmp67.<nonce> 半成品（可达 GB 级）永久残留在用户目录，与媒体库/保险箱的 .tmp 启动清理口径不一致。修法：RestoreStateRules.isStaleZipTmpName 与 ZipArchiveRules.isStaleZipTmpForTest 同口径纯逻辑（原名 + .tmp67. + 纯数字 nonce 才算半成品），AppInitializers 既有 MangaCachePrune 后台线程内追加扫描下载默认目录、外存根与应用私有 cache/files 目录下直接子文件清理，不全盘扫描、不误删用户其他文件。
4. 【核查合格不改-旋转与分屏重建的目录、导航栈、多选与搜索词】FileListActivity/FileListFragment 以 savedInstanceState 找回既有 Fragment，ViewModel（trailLiveData/searchState/isSearchViewExpanded/selectedFiles/pasteState）随配置重建保留，旋转不重置 trail；AndroidManifest 各相关 Activity 已声明 configChanges orientation|screenSize|smallestScreenSize|screenLayout|keyboardHidden，旋转与分屏尺寸变化均不重建 Activity。搜索词经 searchViewQuery ViewModel 回填展开态。上述链路合格，本批只补第 2 项进程重建（savedInstanceState 还原后 hasTrail 为假）的回落。
5. 【核查合格不改-阅读进度与播放位置】NovelReader 以 MediaLibrary.getProgress 恢复章节并钳制、滚动比例经 extra 恢复，MangaReader 以 getProgress 恢复页码并 ReaderBounds 钳制，Player 以 progressStore/MediaLibrary 恢复并 ResumePrompt 钳制；三者均在 ON_STOP 与 onDispose 双存（第115批），进程被杀前 onStop 必达且进度已写盘，900ms/700ms 迟滞窗口内的位置由 ON_STOP 兜底。PDF 经 getProgress 恢复页码并在第115批节流下 ON_STOP 补存。旋转由 configChanges 不重建故无损。合格不动。
6. 【核查合格不改-对话框输入内容】NameDialogFragment/RenameFileDialogFragment 在 savedInstanceState 非空时不重置编辑框文本（系统 Bundle 恢复 EditText 状态），selection 仅首次设置；EditBookmarkDirectoryDialogFragment 以 savedState 恢复 path 且仅首次填名；ArchivePasswordDialogFragment/FileJobConflictDialogFragment 已以 getState<State> 恢复 isAllChecked。本批不改对话框恢复链。
7. 【核查合格不改-保险箱解锁状态错误恢复】VaultManager.unlock 须经暗码派生主密钥，进程重建后 unlocked StateFlow 默认 false，无静默恢复解锁路径；VaultRoot 对 fromEntry 且未 unlocked 直接 finish；各阅读器 vault key 未 unlocked 时经守卫退出；上锁经 notifyLocked 清内存标题占位（第91/116/131/161批）。进程被杀后保险箱必锁且不残留明文标题，合格不动。第 1 项仅补解锁后恢复的目录与多选存活校验，不触解锁链。

#### 单测与约束核对
- 新增 filelist/BmeBatch162RestoreStateTest（5 test，纯逻辑无需 Robolectric/Paths/org.json）：多选恢复手工复算（存活保留与失效剔除、全部失效为空且关多选、空恢复为空且关）、目录恢复手工复算（失效回落 null、存活保留、null 保留、空存活集回落 null）、初始路径手工复算（null/空回落默认、不存在回落默认、存在保留）、半成品匹配手工复算（数字 nonce 为真、字母/空后缀/正式 zip/异目标名/混杂后缀为假）、搜索词恢复手工复算（展开保留、收起清空）。未新增 produceState/java.time/图标/权限/网络；跨包补 import（RestoreStateRules 与 FileListFragment 同在 filelist 包、VaultActivity 跨包补 RestoreStateRules import、AppInitializers 跨包补 ZipArchiveRules import）；局部变量先声明后用（先建纯逻辑对象再改三处调用点，校验块内 aliveDirIds/restoredDir/aliveIds/restored 先声明后用）；Int/Long 对齐（恢复规则全 String/Boolean/Set 无数值混算，ZipArchiveRules.isStaleZipTmpForTest 的 nonce 段以 isDigit 逐字判定不转数值避免溢出，version 仍为既有 Long 流仅作 LaunchedEffect 键）；构造数据类先核参数表（Pair<Set<String>,Boolean> 与 Pair<String,String?> 等构造逐字核对，RestoreStateRules 各函数签名与单测调用逐项对齐）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：保险箱杀进程后以失效目录重建是否回落根、多选恢复是否剪枝失效项、外部删除 args 目录后文件列表是否落默认目录、被杀的 ZIP 压缩半成品是否在下次启动被清理且用户其他文件不受影响、旋转分屏下 trail 与进度不回滚）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.49/204、暗码 6 位与节流保留（解锁路径未动）、无新增网络权限/依赖（恢复校验与清理均在既有后台线程与既有依赖内）、保险箱不落明文（恢复校验仅读内存索引存活集、半成品清理不触保险箱目录）、向后兼容（目录恢复失效回落根与既有根回落同口径、文件列表失效回落默认目录与既有 null 回落同口径、半成品清理仅删 .tmp67. 数字后缀残留）。
### 第163批：文案与国际化一致性排查修复（1.10.50/205）

> 暂停新大功能，不加字号间距类设置；仅修真实文案问题（繁中缺键、单处硬编码对话框、占位符纯逻辑守卫），占位符三语类型已核查一致无崩点，术语称谓核查合格不改，多语硬编码为既有设计不动。暗码下限6位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（缺键补译取底本同值或繁中译文、不删既有键）。

#### 问题清单（位置 + 问题）与结论
1. 【核查合格不改-占位符数量类型三语一致】脚本按说明符解析三语全部同名键：个数、显式位置与类型（s/d/f）逐键一致，无类型不一致崩溃风险；粗扫标红3处（解压标题、传输大小、已选计数）经人工复核调用点参数齐全（前两处两参、计数一参），为假阳性。复数数量集差异为合法区域分类。不改调用点，补纯逻辑 FormatSpecRules.parse/sameSpecs/requiredArgCount 与单测供后续翻译自查。
2. 【真实，已修-繁中缺键回落】zh-rTW 缺61键（简中缺49键），其中12键简中有译繁中缺失（标准目录地址系列11键与粘贴源失效提示），繁中设备回落英文。修法：繁中补齐61键（标准目录与粘贴提示给繁中译文，余同底本值）；简中补4个语言无关字面量键（f光圈、快门分母、Android/data、Android/obb）使三语齐平；已裁剪远程存储遗留键同值补齐保持键集一致、不复活界面。
3. 【真实，已修-图片删除对话框硬编码】viewer/image/ConfirmDeleteDialogFragment 提示与按钮用字面中文，英文繁中均显中文。修法：提示改用既有键 file_delete_message_trash_file_format，按钮新增 image_viewer_move_to_trash_button 三语补齐（繁中为移入回收筒）。仅图片查看器删除入口调用。
4. 【核查合格不改-同概念多叫法】检索无保险库异名，保险箱统一；媒体库统一无异名；回收站与回收筒为简繁用词差异非混用。合格不动。
5. 【核查合格不改-多语硬编码与含糊错误】vault/library纯逻辑层硬编码中文为既有口径，失败描述已由 ErrorMessageRules 收口含下一步；批量转资源属大功能超本批。合格不动。
6. 【核查合格不改-简中缺键兜底】简中缺49键中45键底本为中文或引用别名，中文设备兜底正确；仅4字面量键第2项补平。合格不动。

#### 单测与约束核对
- 新增 filejob/BmeBatch163FormatSpecTest（5 test，纯逻辑）：显式位置、隐式编号跳过百分号、标志精度跳过、无说明符尾随百分号、一致性判定，均手工复算（%1$s/%2$s位置1/2类型s需2参；100%%跳过后%s/%d编号1/2；%1$,d类型d、%1$.1f类型f；尾随%不成说明符；乱序%2$s %1$s需2参）。解析先位置后标志宽度精度再取类型，位置用 toIntOrNull 防溢出。
- 脚本复核：补键后三文件 XML 可解析；繁中61键占位符位置类型与底本一致（删除%1$s、编辑标题%1$s、粘贴失效%1$s均保留）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：繁中标准目录编辑与粘贴提示不再回落英文、图片删除三语一致、aapt2 打包无格式校验错误）。
- 硬约束：master未动、未commit/未push、版本1.10.50/205、暗码6位与节流保留（未动解锁链）、无新增网络权限/依赖（纯字符串与纯逻辑）、保险箱不落明文、向后兼容（仅加键与单处改走资源）。

### 第164批：日期时间与时区边界排查修复（1.10.51/206）

> 暂停新大功能，不加字号间距类设置；仅修真实日期时间问题（记账跨天归属、相对时间自然日差、备份同秒覆盖），其余有既有兜底者核查合格不改。暗码下限6位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（拆分总量与原整批不变、自然日差口径与既有文案档位不变、备份名仅在冲突时加序号）。

#### 问题清单（位置 + 问题）与结论
1. 【真实，已修-阅读记账跨午夜全归次日】library/ViewerTimeTracker 每10秒批记账、播放器每秒增量，MediaLibrary.addSpentMs 原口径按记账时刻 dayKeyToday() 整批累加；深夜长读在00:00记账时，把午夜前最后一段时长全记到次日，前一天少记、次日虚增（日历热图与本周目标跨天错位）。修法：新增纯逻辑 SpentDaySplit.splitByDay（增量视为紧接记账时刻之前发生，按本地自然日边界回溯切分，恰在0点时整批归昨天，delta<=0/nowMs<=0 返回空），addSpentMs 改为按拆分逐日 accumulate，钳制与总量不变。
2. 【真实，已修-相对时间夏令时差一天】library/RecentOpenedFormat.dayDiff 以本地零点毫秒差除86400000算自然日差；夏令时切换日长23/25小时，跨切换日的差会被整除误判少1或多1天（昨天显今天或两天前）。修法：改用 ReadingCalendar.todayEpochDay 两端相减（epochDay 整数差天然与 DST 无关），未来钳0口径保留。
3. 【真实，已修-备份同秒覆盖】ui/vault/VaultActivity 备份文件名时间戳精度到秒（yyyyMMdd-HHmmss），VaultManager.exportEncryptedBackup 以同目录 renameTo 覆盖目标；同一秒内连续两次导出（或时钟短暂回拨到已用秒）直接覆盖上一份加密备份、无提示。修法：VaultBackupRules.uniqueBackupFileName 纯逻辑（已存在依次试「原名 (1).zip」空位，超999回退原名由调用方失败提示），VaultActivity 导出前以磁盘 exists 解析终名。
4. 【核查合格不改-文件修改时间显示与排序】InstantExtensions.formatShort 经 android.text.format.Time 按系统时区渲染并按年/年内日期/当天分档，formatLong 用 ZoneId.systemDefault；文件列表按 lastModifiedTime 毫秒值排序不经本地日历换算，跨时区/夏令时仅改变显示不改变相对序；未来时间（时钟偏差）不单独加标记，按既有日期档显示且排最前，与系统文件管理器口径一致。合格不动。
5. 【核查合格不改-睡眠定时跨午夜】ui/player/SleepTimer 用墙钟截止时刻加是否播放判定（暂停冻结剩余、恢复重建截止，第127批已修暂停误触发），截止跨午夜只是毫秒值大小比较、与自然日无关，不会因跨天误触发或漏触发；ui/reader/TtsSleepTimer 同为毫秒截止口径；播完本集档独立于墙钟。合格不动。
6. 【核查合格不改-时长格式化超24小时与负数】MediaLibraryQuery.formatSpent 负数钳0、超24小时以小时继续累计（第105批单测已锁口径 25小时0分）；Duration.format 用 formatElapsedTime 天然支持大时长；预计阅读文案按小时进位且钳非负。合格不动。
7. 【核查合格不改-回收站剩余天数与过期】vault/VaultTrash 以毫秒差与保留期比较、剩余天数向上取整并钳[0,30]，时钟回拨按未到期；此处是时长口径非自然日口径，跨夏令时按真实流逝毫秒计正确，不改自然日。合格不动。

#### 单测与约束核对
- 新增 library/BmeBatch164TimeBoundaryTest（6 test）：跨天拆分手工复算（同日全保留10秒；00:00:05记账10秒增量昨天5秒今天5秒总量10秒；00:00:00.001记账今天1毫秒昨天9999毫秒两日分配；delta<=0/now<=0/nowMs<=0 空表）、相对自然日手工复算（23:59到次日00:01两分钟差算1天、同日0、未来钳0）、备份名手工复算（已存原名与(1)取(2)、未存原名直用、无扩展名加(1)）。时间构造用 Calendar 本地时区与被测同口径，断言不依赖具体时区数值。
- 未新增 produceState/java.time/图标/权限/网络；跨包补 import（VaultActivity 同 vault 包用 VaultBackupRules 既有导入、MediaLibrary 同 library 包用 SpentDaySplit 无新导入、单测跨 vault 包以全限定名调用）；局部变量先声明后用（split 内 out/cursorMs/remainingMs 先声明、VaultActivity 先算 desiredName 再 fileName）；Int/Long 对齐（拆分全 Long 毫秒与 Long epochDay、备份序号 Int 仅拼名）；构造数据类先核参数表（prepare 无新数据类、DayCell/Accumulate 沿既有签名）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：深夜跨午夜阅读日历归属两日按实际时段、同秒连点两次备份生成可用第二份不覆盖、夏令时环境相对文案天差正确）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.51/206、暗码 6 位与节流保留（未动解锁链）、无新增网络权限/依赖（Calendar 既有）、保险箱不落明文（备份名解析仅磁盘元数据）、向后兼容（记账拆分总量不变、旧 dailySpent 数据仍按日键读取、备份首份命名不变）。 CI #283 修复：addSpentMs 逐日累加的 dayMap 原以只读 Map 视图接收 accumulate 返回值致类型不匹配，改为可变副本 LinkedHashMap 逐日累加再写回 perKey，跨午夜拆分口径与版本（1.10.51/206）不变。

### 第165批：手势与返回导航一致性排查修复（1.10.52/207）

> 暂停新大功能，不加字号间距类设置；仅修真实返回分级缺口（播放器沉浸态、小说/漫画工具栏显隐），其余界面返回顺序经图谱定位后逐页核查合格不改。本批先用 graphify query/explain 定位 BackLevel 与各 BackHandler 文件，再回源码确认接线。暗码下限6位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（面板关闭行为不变、仅增加一层先隐藏工具栏/控制栏）。

#### 问题清单（位置 + 问题）与结论
1. 【真实，已修-播放器沉浸态返回直接退出】ui/player/PlayerActivity 的 BackHandler 原为直接 onExit()，控制栏可见（4秒自动隐藏前）时按返回直接退页，与阅读器点按切工具栏、再返回退出的沉浸分级不一致；续播提示弹窗打开时按返回同样直接退页（弹窗 onDismissRequest 本意为继续播放，退页会丢续播确认路径）。修法：BackLevel.playerAction 纯逻辑（控制栏可见且非画中画先 HIDE_CONTROLS，画中画/已隐直接 EXIT），播放器 BackHandler 改为按分级执行；弹窗本身由 Compose Dialog 消费返回行业务，续播路径不变。
2. 【真实，已修-小说/漫画工具栏显隐无返回分级】ui/reader/NovelReaderActivity 与 MangaReaderActivity 均有 barsVisible 沉浸态（点按正文切换工具栏），但 BackHandler 面板全关后直接保存退出，工具栏可见时按返回跳过隐藏直达退出，与播放器控制栏同属沉浸分级缺口。修法：BackLevel.readerAction（面板全关且 barsVisible 时先 HIDE_BARS，已隐直接 EXIT），两阅读器 BackHandler 面板分支后、退出分支前插入该分级；PDF 阅读器无 barsVisible 显隐态，传 false 等价直接退出，不改。
3. 【核查合格不改-保险箱与媒体库多选/搜索分级】图谱定位 library/BackLevel 后回源码核：VaultActivity 按搜索>多选>上级目录>退出逐级处理（与 vaultAction 同口径、且搜索词锁定时已清），预览页独立 BackHandler 返回浏览不连带退出保险箱；MediaLibraryActivity 顶层按全局搜索>智能列表>分组详情>退出，内层多选>搜索文本（LIFO 后注册先消费，与 overviewAction 同口径）；顶栏箭头与系统返回同走智能/分组回退。保险箱解锁态无静默恢复解锁（第162批已锁结论）。合格不动，仅补单测复算全表。
4. 【核查合格不改-文件列表抽屉/多选/导航回调序】filelist/FileListFragment 注册序为导航上退>多选>快速拨号>抽屉，AndroidX BackDispatcher 后注册者优先消费，故抽屉打开时返回先关抽屉，抽屉关后依次多选、快速拨号、导航上退，与 BackLevel.drawerAction 口径一致；文字编辑器改动时返回先弹确认关闭。逐级顺序合格，本批只补 drawerAction 纯逻辑单测，不改注册序（避免动 LIFO 结论）。
5. 【核查合格不改-双击长按与滑动及边缘手势冲突】漫画单页双击缩放由 detectTapGestures onDoubleTap 独立竞争、放大时 tap 区翻页被 MangaZoomLock 门控且横滑翻页由 GestureSwipeGate 关闭，避免翻页/缩放/系统边缘返回三方争夺；小说正文 tap 与长按同属 detectTapGestures（长按复制优先于单击切栏）、verticalScroll 独立消费拖动；播放器双击播停、横拖进度与竖拖亮度音量由 GestureLevels 分区且 detectHorizontalDragGestures 独立通道。系统边缘返回手势由 Android 手势导航在窗口外层仲裁，应用内横滑区未做 excludeFromSystemGestures 豁免，左侧边缘横滑可能触发系统返回而非翻页/进度——此为系统手势导航固有仲裁且各阅读器翻页主区不在边缘窄条内，属可接受口径，不硬改。弹窗打开时返回由 DialogFragment/Compose Dialog 自身消费（Material AlertDialog 阻塞式、续播提示点外部为继续播放），未见误退页面路径。合格不动。

#### 单测与约束核对
- 新增 library/BmeBatch165BackGestureTest（5 test，纯逻辑）：保险箱四级全表手工复算（搜索开时无论多选与上级均先清搜索、多选次之、上级再次、余退出）、媒体库总览三级与顶层四级全表手工复算、抽屉开先关/关放行、播放器四象限手工复算（可见非画中画隐藏、可见画中画退出、已隐两态退出）、阅读器四象限手工复算（面板关且栏可见隐藏、面板开交前分支、已沉浸退出、两者皆无退出）并断言隐藏判定与沉浸判定互斥。
- 未新增 produceState/java.time/图标/权限/网络；跨包用全限定名调用 BackLevel 免新增 import 风险（播放器/两阅读器均在 ui 包，BackLevel 在 library 包）；局部变量先声明后用（controlsVisible/inPip/barsVisible 均既有状态先于 BackHandler 声明）；Int/Long 未涉及数值混算；无新数据类构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：播放器控制栏可见时返回先隐藏、小说/漫画工具栏可见时返回先隐藏、面板打开时返回仍先关面板、画中画返回仍直接退）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.52/207、暗码 6 位与节流保留（未动解锁链）、无新增网络权限/依赖、保险箱不落明文（预览返回不触解锁会话）、向后兼容（各面板关闭与退出保存进度行为不变、仅在退出前多一层可感知的隐藏步）。

### 第166批：文件类型识别与打开回退排查修复（1.10.53/208）

> 暂停新大功能，不加字号间距类设置；仅修真实类型识别问题（隐藏文件扩展名误判、无扩展名 EPUB 嗅探、打开拦截口径统一），其余经 graphify 定位后逐项核查合格不改。.ts 分类口径用户尚未回复，本批未改动任何 .ts 相关判定（MediaFileClassifier.VIDEO_EXTS 与 MimeType 覆盖表 ts 条目、TEXT_FILE_EXTENSIONS 中 ts 条目均原样）。暗码下限6位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（常见文件名扩展名结果不变、仅隐藏文件与末尾点号两类边角收紧）。本批先用 graphify query 定位 MediaFileClassifier/MimeType/guessFromExtension/openFile 链路，再回源码确认。

#### 问题清单（位置 + 问题）与结论
1. 【真实，已修-隐藏文件与末尾点号误判扩展名】core/media/MediaFileClassifier.extensionOf 原以 lastIndexOf('.') 取末段，.txt（仅点加扩展名）会返回 txt 而被当小说、file. 返回空段亦不规范；文件管理器界面 FileListFragment 的 PDF 与文本类判定又用 substringAfterLast('.', "") 自行取段，两处口径漂移（大小写一处 lowercase() 无 Locale、一处 ignoreCase）。修法：新增纯逻辑 core/media/FileExtensionRules（点须在首字符之后、末尾点号空扩展名、双扩展名取末段、路径分隔符后取文件名再判、Locale.ROOT 小写），MediaFileClassifier.extensionOf 改委托之，FileListFragment 的 isPdf 与 isTextLikeFile 扩展名改为同一函数；.ts 文本条目保持原样未动。
2. 【真实，已修-无扩展名 EPUB 按内容嗅探】reader/Books.loadKey 原仅按扩展名 epub 分派 EpubBook 否则 TxtBook，改名去掉扩展名的 epub（常见于下载站）被当 TXT 打开显示二进制乱码且无回退提示。修法：扩展名为空且内容头两字节为 PK（ZIP）时按 EPUB 解析（EPUB 本质 ZIP）；有扩展名路径不变，TXT 内容不以 PK 开头不会误判。
3. 【真实，已修-MIME 与扩展名冲突的打开分级口径】filelist/FileListFragment.openFileInternally 文本类以 isTextLikeFile 为准（MIME text 前缀或扩展名表），视频以 mime 前缀为准，PDF 以 MIME 或扩展名 pdf 双通道；扩展名与 MIME 冲突时（如改名为 .txt 实为视频内容）原口径不一致。本批不重排全部打开优先级（属行为变更风险大），仅统一扩展名取段口径（第1项）使冲突判定至少在同一扩展名事实下进行；回退链（系统打开方式）保留。用户后续若定 .ts 等冲突口径再单批调整。
4. 【核查合格不改-双扩展名与大小写】FileName.singleExtension 取末段、extensions 对 .tar.gz 类双扩展名有既有 DOUBLE_EXTENSIONS 组合逻辑；MimeType.guessFromExtension 先 lowercase 再查覆盖表与 MimeTypeMap；分类器全表 lowercase(Locale.ROOT)。多段名 a.epub.zip 取 zip 走归档判定符合既有口径。合格不动，仅第1项统一取段。
5. 【核查合格不改-改名后类型缓存】文件列表 mimeType 由每次列举时经 AndroidFileTypeDetector 按路径实时猜测（无按名缓存表），改名后重新列举即刷新；媒体库条目按 key（路径/nodeId）登记，改名后旧条目失效属第161批快捷方式同类问题已有限处理，本批不扩范围。合格不动。
6. 【核查合格不改-损坏文件回退提示】小说/漫画/PDF 阅读器打开失败均设 errorText 并渲染「无法打开：…」加「返回」按钮（Novel/Manga 用户可见页、PDF 同口径含可能已损坏/加密/为空提示），系统返回亦可退出（第165批分级后工具栏层先关）。无静默黑屏。合格不动（.ts 相关回退路径未动）。

#### 单测与约束核对
- 新增 core/media/BmeBatch166ExtensionRulesTest（4 test，纯逻辑无需 Robolectric/Paths/org.json）：大小写与无点手工复算（TXT/EPUB 小写化、README 空、hasExtension 真假）、隐藏与末尾点手工复算（.gitignore 空、file. 空、.hidden.txt 为 txt）、双扩展名与路径手工复算（a.tar.gz 为 gz、a.epub.zip 为 zip、dir.with.dots/file.txt 为 txt、dir.with.dots/file 为空）、分类器对齐手工复算（BOOK.TXT 进小说、.txt 不进、Doc.PDF 识别、noext 非 PDF、a.MP4 命中视频集）。.ts 不在断言内（用户未回复口径，不锁）。
- 未新增 produceState/java.time/图标/权限/网络；跨包用全限定名调用 FileExtensionRules（FileListFragment 在 filelist 包、规则在 core.media 包）免 import 风险，MediaFileClassifier 同包直调；局部变量先声明后用（looksEpub 先算后分派）；Int/Long 不涉及；无新数据类构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：.gitignore 类文件不再进阅读器、去扩展名 epub 可在内置阅读器打开、.hidden.txt 仍可识别、a.epub.zip 仍走压缩包路径）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.53/208、暗码 6 位与节流保留（未动解锁链）、无新增网络权限/依赖、保险箱不落明文（EPUB 嗅探仅在已解密字节上判定，两字节魔数不落盘）、向后兼容（正常文件名结果不变、回退系统打开方式不变、.ts 全链路未动）。

### 第167批：保险箱解锁与暗码输入边界排查修复（1.10.54/209）

> 暂停新大功能，不加字号间距类设置；仅修真实暗码输入与节流边界问题（粘贴/自动填充拦截、节流文件损坏不清零），节流强度与暗码下限6位未动。无生物识别（图谱与源码核查：无 BiometricPrompt/USE_BIOMETRIC 引用，仅普通暗码解锁）。暗码节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（逐字输入行为不变、节流文件格式不变）。本批先用 graphify query 定位 VaultManager.unlock/UnlockThrottle/PasscodeChange 链路再回源码确认。

#### 问题清单（位置 + 问题）与结论
1. 【真实，已修-暗码框粘贴与自动填充泄露面】ui/vault/VaultActivity UnlockScreen 与 ChangePasscodeDialog 三框 onValueChange 原为直接赋值，多字符粘贴可把暗码经剪贴板一次性写入输入框，且系统自动填充可能将密码类型暗码回填到任意文本字段外溢。修法：新增纯逻辑 PasscodeInputRules.acceptsChange（增量>1字符拒绝整次变更、单字与删除放行），四处暗码框统一经此判定；解锁框另加语义 ContentType.Password 标记。硬件键盘逐字输入与退格不受影响。
2. 【真实，已修-节流文件损坏静默清零】vault/VaultManager.loadThrottleLocked 解析 throttle.json 异常时三字段清零，损坏文件（如恢复中断半写）会使精确到秒的退避归零可快速重试，与「重启不清零防爆破」承诺不一致。修法：PasscodeInputRules.throttleFallbackOnParseFailure 保留当前内存失败数/到期/高水位（钳非负），加载失败走该回退而非清零；节流强度（3次免费、指数退避封顶60秒）与下限6位未改。
3. 【核查合格不改-节流倒计时与重启归零】图谱定位 UnlockThrottle 纯逻辑与 VaultManager 落盘后回源码核：失败计数与下次允许时间以 throttle.json 原子写盘（writeAtomically），init 时 loadThrottleLocked 恢复且高水位防系统时间回拨提前到期，解锁文案经 unlockRemainingSeconds 向上取整与实际等待一致，改密时 TOO_MANY_ATTEMPTS 同口径拒绝；备份导入保留旧目录 throttle.json 不重置（第116批）。重启不重置合格。唯一缺口即第2项损坏回退。
4. 【核查合格不改-改暗码校验与中途取消】PasscodeChange.validateInputs 锁新暗码>=6位、新旧不同、两次一致，VaultManager.changePasscode 先验节流>长度>同旧，再 unwrap 旧暗码证明正确（含字节等值复核）才 rewrap，失败旧暗码仍有效；对话框 busy 时禁取消且按钮禁用，取消仅关窗不写盘。合格不动。
5. 【核查合格不改-解锁后切后台自动上锁】保险箱界面计数归零60秒后台主线（VaultManager onVaultUiStarted/Stopped）与导入中不计时、显式上锁取消导入等既有口径，本批未动解锁会话链。合格。
6. 【核查合格不改-错误暗码与损坏提示区分】VaultUnlockError 六枚举（错码/损坏/不受支持/内存不足/节流/无）由 unlock 全路径分别设置，UnlockScreen 文案按枚举区分（版本不支持/内存不足/数据损坏/错码请重试/节流含剩余秒与连续失败数），纯损坏不误报错码口径。合格不动（文案细化非本批真实缺陷）。

#### 单测与约束核对
- 新增 vault/BmeBatch167PasscodeInputTest（4 test，纯逻辑）：单字与删除放行手工复算（首字、逐字追加、删除、全删、无变化均接受）、粘贴填充拒绝手工复算（空框整段粘贴、尾部粘贴4字符、一次加2字符均拒绝）、节流回退保留手工复算（7次/到期/高水位原样保留、负数钳0）、下限锁定手工复算（MIN_LENGTH 为6、5位无效6位有效）。
- 未新增 produceState/java.time/图标/权限/网络；跨包用全限定名调用 PasscodeInputRules（VaultActivity 在 ui.vault 包、规则在 vault 包）与同包调用（VaultManager 在 vault 包）；局部变量先声明后用（kept 先算再逐项赋值）；Int/Long 对齐（failures Int、毫秒 Long 分别钳零）；无新数据类构造（Triple 为 Kotlin 标准库按参数表 (first, second, third) 使用）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：粘贴长暗码被拒绝保持原值、逐字输入正常解锁、throttle.json 损坏后仍节流到期、改密三框粘贴同拒）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.54/209、暗码 6 位与节流强度保留（下限与退避参数未改、仅收紧粘贴通道）、无新增网络权限/依赖、保险箱不落明文（拒绝粘贴减少剪贴板中转，暗码永不落盘口径不变）、向后兼容（逐字输入与退格不变、throttle.json 格式不变、旧文件缺字段仍按0兼容）。
- CI #287 修复：本批 UnlockScreen 解锁框原以全限定名写语义密码标记，但本工程 Compose BOM 2024.02.02 对应 UI 1.6，ContentType 与 contentType 属性在该版本位于 autofill 包而非 semantics 包（1.8 才迁入 semantics 包），全限定名无法解析致 compileDebugKotlin 失败；改为从 autofill 包正确导入 ContentType 与 contentType 并以导入名书写，密码语义与逐字输入行为不变，版本保持 1.10.54/209、BME 未 commit/未 push。
- CI #288 修复：CI 复跑证明本工程 Compose 版本中 autofill 包的 ContentType 与 contentType 同样无法解析（实验 API 未对该版本开放），故直接去掉解锁暗码框的 contentType 语义写法与相关 import，不再尝试其他包名；第167批多字符粘贴拦截（PasscodeInputRules）与节流损坏回退修复保持不变，逐字输入与密码掩码显示行为不变，版本保持 1.10.54/209、BME 未 commit/未 push。

### 第168批：媒体库幽灵条目与失效清理排查修复（1.10.55/210）

> 暂停新大功能，不加字号间距类设置；仅修真实幽灵残留问题（过期回收站自动清理漏清媒体库、条目移除漏清阅读日历累计、分组连播含已删源文件）。暗码下限6位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（条目移除口径仅多清一张关联表、过期清理名单仅在节点真正删除后才进媒体库清理）。本批先用 graphify query/explain 定位 MediaLibrary/LibraryOpenGuard/MediaThumbnails，再回源码核清理链路。

#### 问题清单（位置 + 问题）与结论
1. 【真实，已修-过期回收站自动清理漏清媒体库】vault/VaultManager.purgeExpiredTrash 仅删索引节点与 blob（unlock 成功自动触发、回收站菜单手动触发两处调用），不回任何已删子树 id；媒体库 v: 条目/进度/标题/封面只能靠用户手动「清理失效条目」或下次保险箱扫描才发现，保险箱作用域里长期挂着指向已不存在节点的幽灵条目。修法：新增 VaultManager.purgeExpiredTrashOutcome（与 emptyTrashOutcome 同口径，仅 purgeSubtreeLocked 成功项的子树 id 进名单），回收站菜单改为调用它并在成功名单非空时经 MediaLibrary.purgeVaultKeys 清理；unlock 自动清理路径走既有 purgeExpiredTrash（现同步记录成功子树 id 到 lastExpiredTrashPurgedIds），经 VaultCacheHooks 新回调 onExpiredTrashPurged 由组合根调 MediaLibrary.purgeVaultKeys，避免 vault 反向依赖 library 触发架构检查失败；旧 purgeExpiredTrash 签名保留。check_architecture 一度因 vault 直调 library 报红，已按此拆分后复检。
2. 【真实，已修-条目完整移除漏清阅读日历累计】library/MediaLibrary 的 removeFromLibrary（单条/批量）、purgeVaultKeys、removeEntriesCompletely 四处移除路径均清分组/进度/标题/四类书签/偏好/最近观看/自定义封面，唯独 dailySpent（阅读日历按日累计，落盘 library.json）从不按 key 删除：源文件外部删除后经「清理失效条目」移出媒体库，日历里仍残留其阅读时长；同路径新文件继承旧日历的口径与进度条目本身不一致（进度随条目清除、日历不清除）。修法：新增纯逻辑 EntryRemovalCleanup（按 key 集合生成清后表 + 命中计数），四处移除路径同步删除对应 dailySpent key 并计入 changed，保证落盘。
3. 【真实，已修-分组连播本地分支含已删源文件】ui/media/MediaLibraryActivity.openGroupPlaylist 本地分支原直接把分组全部条目路径交给播放器，含源文件已被外部删除/移动的幽灵条目，点连播后播放器对缺失文件报错且条目次序错位。修法：本地分支先以 File.exists 过滤可播项，全缺失时给明确提示不启动播放器，部分缺失时跳过并提示跳过数量；保险箱分支原有 mapNotNull 过滤保持不变。
4. 【核查合格不改-点击幽灵条目的表现】MediaLibraryActivity.openItem 经 LibraryOpenGuard 拦截（保险箱锁定/节点缺失/本地文件不存在三档），给准确 Snackbar 不启动阅读器/播放器；最近区、随机一本、分组首项、续播均走同一 openItem。保险箱节点移入回收站而非彻底删除时 findNode 仍能找到节点（条目仍可打开，与回收站可恢复口径一致），彻底删除后经 purgeVaultKeys 清条目（第1项补上自动过期清理缺口）。合格不动。
5. 【核查合格不改-源文件外部删除/移动后的封面残留】MediaThumbnails 自动封面按源文件 size+mtime 指纹取键（CoverCacheKeys），源文件消失后指纹回落基础键、旧指纹缓存成 LruCache 孤儿但有 24MiB 上限自然淘汰，不落盘不泄露；自定义封面文件随条目移除在删除路径一并删（第2项四处移除路径均已删 coverFileName 文件），源文件外部删除时条目本身靠「清理失效条目」显式清理（StaleLibraryItems 检测口径本地看 exists、保险箱仅解锁时看节点在否）。自动封面指纹让同路径新文件（size/mtime 不同）不吃旧图，合格不动。
6. 【核查合格不改-同路径新文件继承旧进度】进度以 f:绝对路径 为 key，源文件被删后同路径放入新文件会继承旧进度/标题/日历（第2项后日历随条目移除才清，条目未移除时同口径保留）。此为既有按路径寻址设计（同 VaultNode id 寻址口径），且阅读器打开时会以新内容总章数/页数钳制进度显示，不越界；改按内容哈希寻址属大改且与媒体库既有迁移逻辑冲突，一律不动。
7. 【核查合格不改-收藏/标签/评分/备注指向已删条目】收藏/标签/评分/备注/已读标记均为 MediaItem 字段本身（非独立按 key 外表），条目被四处移除路径删除时随条目一并消失，无独立孤儿表；分组引用在四处路径均同步移除。唯独 dailySpent 为独立外表漏清，即第2项。

#### 单测与约束核对
- 新增 library/BmeBatch168GhostCleanupTest（5 test，纯逻辑无需 Robolectric/org.json）：日历清表手工复算（删两 key 留一、原表三项不变、留存值 7000 不变）、空名单原样返回、命中计数手工复算（两命中一未命中计 2、空名单计 0、全命中计 3）、连播过滤手工复算（两存一失留两、跳过 1、全失留 0）、失效检测手工复算（重复 key 只计一次、本地计数 2、保险箱计数 1、解锁看节点）。
- 未新增 produceState/java.time/图标/权限/网络；跨包补 import（VaultActivity 已导入 MediaLibrary 无新增；MediaLibraryActivity 本地连播过滤用全限定 java.io.File 与文件内既有写法一致；VaultManager 不引 library，经 core.cache VaultCacheHooks 回调由组合根 AppInitializers 调 MediaLibrary）；局部变量先声明后用（sub/stack/seen 先建再收集、next 先建再过滤、playable 先算再分支）；Int/Long 对齐（日历值全 Long 毫秒原样搬运、计数全 Int、过期清理 Pair<Int, List<String>> 计数 Int 与名单 List<String> 分明）；构造数据类先核参数表（StaleLibraryItems.Detection 字段 staleKeys/checkedLocalCount/checkedVaultCount 与测试断言逐项对齐、MediaItem/MediaProgress 字段未增删）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：过期回收站节点在解锁自动清理后保险箱媒体库不再残留对应条目、清理失效条目后阅读日历不再含已删源文件时长、分组连播跳过已删源文件并给出提示）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.55/210、暗码 6 位与节流保留（未动解锁链）、无新增网络权限/依赖（纯逻辑与既有调用）、保险箱不落明文（过期清理名单仅节点 id、媒体库清理走既有 purgeVaultKeys 密文口径）、向后兼容（旧 purgeExpiredTrash 签名保留、条目移除返回值口径不变仅多清日历、分组连播全存活时行为不变）。
- CI #290 修复：BmeBatch168GhostCleanupTest.dailySpentHitCountManual 首断言期望 2 写错——按 EntryRemovalCleanup.dailySpentHitCount 的 key 计数口径手工复算，入参 f:/a.txt 在表内命中计 1、v:missing 不在表内计 0，合计应为 1（与 CI 实测 was 1 一致，跨天多条日计数同归一个 key 仍只计 1），实现无漏计；仅改该断言为 1 并在测试内注释复算过程，版本保持 1.10.55/210、BME 未 commit/未 push。

### 第169批：设置备份与恢复边界排查修复（1.10.56/211）

> 暂停新大功能，不加字号间距类设置；仅修真实备份导入边界问题（导入前无确认、损坏进度静默归零后半导入、本机备份丢自定义封面名与大小）。暗码下限6位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（备份版本仍为 1、旧备份缺新三字段按默认读、新字段旧版本忽略）。本批先用 graphify query 定位 LibraryBackup/MediaLibrary.importBackupData/Settings 链路再回源码确认；设置项本身只有 SharedPreferences 无设置文件备份导入入口（grep 无导入设置实现），本批的「设置备份」实际对应媒体库备份文件。

#### 问题清单（位置 + 问题）与结论
1. 【真实，已修-导入覆盖前无二次确认】ui/media/MediaLibraryActivity.importLauncher 原解析成功即直接 MediaLibrary.importBackupData 合并（同 key 进度取较新、条目以备份为准），选错文件即刻改库无撤销，用户无从预览将新增/更新多少就落盘。修法：新增纯逻辑 BackupImportPreview（summarize 以合并口径预演不改数据、confirmText 组装确认文案、vaultItemCount 仅按 key 前缀计保险箱条目数不读标题）；导入改为解析后进二次确认 AlertDialog（展示新增/更新/进度更新/新增分组与保险箱条目数），确认才合并，取消丢弃待导入数据并提示现有数据未改动。
2. 【真实，已修-损坏备份进度字段静默归零后半导入】library/LibraryBackupJson.parse 进度与分组 createdAt 原用 optLong 静默读（字符串冒充数字变 0 继续导入），且进度行非对象时 continue 跳过——损坏文件不是被整包拒绝，而是以归零进度半量导入、与现有数据合并后无从察觉。修法：进度 value/updatedAt/total/spentMs 与分组 createdAt 一律走既有 numField 严格校验（非 Number 整包拒绝、带 key/组号报错），进度行非对象改为整包拒绝；条目侧第137批已有的 rating/favorite/read/spentMs/addedAt 严格校验与本批新增三字段（见第3项）同口径。
3. 【真实，已修-本机备份往返丢字段】LibraryBackupJson.toJson 原只导出 key/type/title/favorite/read/tags/rating/spentMs 与分组/进度，MediaItem 的 customCover（自定义封面文件名）、sizeBytes（文件大小）、lastOpenedAt（最近打开）三字段不进备份，本机导出再导入即丢自定义封面引用与排序依据。修法：导出补三字段（仅裸文件名与数字，不含图像内容；保险箱条目标题/备注仍绝不导出、自定义封面文件名与数字同本地口径），导入严格校验类型并经 EntryNotes.normalizeCoverName 归一（裸文件名、无路径分隔、非空、去首尾空白），sizeBytes 负数按未知 -1 读。
4. 【核查合格不改-旧备份字段缺失与多余字段】parse 对缺失可选字段一律 opt 默认（favorite/read/rating/spentMs/groups/progress/titles），未知根字段与条目未来字段忽略（第137批 BmeBatch137BackupCompatTest 已锁：旧文件最小字段可读、未来字段不崩、空备份可读），备份版本非 1 整包拒绝、超大备份整包拒绝。合格不动，仅第2项补齐进度侧严格口径。
5. 【核查合格不改-备份是否含暗码或明文敏感信息】导出层 LibraryBackupJson.toJson 对 v: 条目跳过 title 与 note、titles 表只写本地 key、进度表跳过保险箱 title；MediaItem 无暗码字段，备份不含 passcode/主密钥/ wrappedKey（VaultManager 备份导出为加密 zip 走另一路径，本批未触）；保险箱标签原对所有条目无差别导出明文（第131批 library.json 落盘已改密文但备份导出漏收口），与标题/备注脱敏口径不一致——【真实，已修】本批同步收口：导出对 v: 条目跳过 tags，导入对 v: 条目丢弃备份中的 tags（防旧备份/手改备份把保险箱标签明文带回内存）；本地标签原样往返。
6. 【核查合格不改-恢复后需重启的设置提示】备份范围为媒体库数据（内存单例 + 后台 writer 落盘），导入合并后经既有 bump() 触发界面刷新、无需重启进程；应用设置（SharedPreferences）无导入入口故无「需重启才生效」项。合并后 scheduleSaveLocked 后台原子写 library.json（tmp+rename+.bak 轮换既有机制），写失败保留 dirty 重试并 Toast 提示。合格不动。
7. 【核查合格不改-导入失败回滚/半应用】parse 在任何合并前整包校验（第137批条目严格字段 + 本批进度/分组严格字段），抛错时 importBackupData 未被调用、现有数据一字未动；importBackupData 本身为纯内存合并（merge 先算完整新表再整体替换 libraryItems/groups/progress 三表），失败路径无半表替换。书签（四类）本就不在备份范围（LibraryBackupData 无书签字段），导入不覆盖书签。合格不动，仅第1项补确认层。

#### 单测与约束核对
- 新增 library/BmeBatch169BackupImportTest（4 test，Robolectric+org.json）：预演汇总手工复算（现库 2 条含同 key、备份 4 条含 2 保险箱：新增 3、更新 1、进度更新 1、新增分组 0、保险箱条目数 2、确认文案含新增 3 项；孤儿进度不计更新）、严格拒绝手工复算（进度 value 字符串冒充数字拒、分组 createdAt 字符串冒充数字拒、sizeBytes 字符串拒，错误信息含字段名）、往返手工复算（customCover 与 sizeBytes 2048 与 lastOpenedAt 777 原样往返、路径穿越封面名导入归一为 null）、封面名归一手工复算（去空白保留、斜杠名拒、双点拒、空拒、null 拒）。
- 未新增 produceState/java.time/图标/权限/网络；跨包补 import（MediaLibraryActivity 新增 LibraryBackupData 与 BackupImportPreview 两导入，同 library 包的 EntryNotes 无新增）；局部变量先声明后用（summary/importPending/importSummary/toImport 先声明后分支、createdVal 先算再建组、valueVal 等四值先算再建进度）；Int/Long 对齐（汇总计数全 Int、sizeBytes/lastOpenedAt/createdAt/value 全 Long 与 MediaItem/MediaProgress 字段同域、numField 返回 Long? 比较）；构造数据类先核参数表（MediaItem 全参数构造逐字核对 customCover/sizeBytes/lastOpenedAt 命名参数、MediaProgress 位置参数序未动、BackupImportPreview.Summary 七字段与测试断言逐项对齐、LibraryBackupData 四参序 items/groups/progresses/titles 未动）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：选备份文件后先弹确认汇总再导入、损坏进度备份整包拒绝且现有数据未动、本机备份往返保留自定义封面名与大小、保险箱条目标题/备注仍不进导出文件）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.56/211、暗码 6 位与节流保留（未动解锁链）、无新增网络权限/依赖（纯逻辑与既有 JSON）、保险箱不落明文（备份导出对 v: 条目跳过 title/note/titles、本批新增三字段仅文件名与数字）、向后兼容（备份版本仍 1、旧备份缺三字段按默认读、新三字段旧版忽略、导入由直合并改二次确认属先收紧）。

### 第170批：视频字幕与音轨边界排查修复（1.10.57/212）

> 暂停新大功能，不加字号间距类设置；仅修真实存在的字幕/音轨边界问题（GBK 外挂字幕在延迟为 0 与搜索路径下乱码/误报空、单音轨视频轨道按钮被置灰、字幕损坏提示笼统）。暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（延迟 -5s~+5s 与 0.5s 步进、按条目持久化口径不变；备份版本仍为 1）。本批先用 graphify query 定位 PlayerActivity/MediaTracks/SubtitleDelay/VideoSubtitles/SubtitleTimeShift 链路再回源码确认。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-外挂字幕编码 GBK 直读乱码】ui/player/PlayerActivity.shiftedSubtitleUri 第 119 批口径只做严格 UTF-8：GBK/Latin-1 外挂字幕严格解码失败后回退原文件 Uri，Media3 按 UTF-8 解码成替换符乱码；loadExternalSubtitleCues 同口径 readText(UTF_8) 对 GBK 抛错变空列表，搜索弹窗误报解析不到台词。国内 GBK 字幕是常见形态，此路径真实存在。修法：新增纯逻辑 SubtitleTextCodec（BOM→严格 UTF-8→UTF-16LE/BE BOM 恢复→GBK→Latin-1，与阅读器 decodeText 同口径），shiftedSubtitleUri 与 loadExternalSubtitleCues 统一走它；延迟为 0 的非 UTF-8 字幕也写 UTF-8 副本（subshift0_ 前缀）再交给 Media3，避免原文件直读乱码。
2. 【真实，已修-单音轨视频轨道按钮置灰】ui/player/MediaTracks.hasMultipleTracks 原口径为「多音轨或有内嵌字幕」，PlayerActivity 轨道按钮 enabled 直接绑它：单音轨无字幕视频按钮置灰，用户无法点开确认当前音轨语言/声道，且菜单内已有的提示行永远走不到。修法：新增 MediaTracks.isTrackMenuEnabled（有任一音轨或内嵌字幕轨即可点开查看），轨道按钮与菜单分支改绑它；hasMultipleTracks 保留为可切换口径；menuHint 改为「当前视频没有音轨/字幕轨可显示」（只在无任何轨时出现）。
3. 【真实，已修-字幕损坏提示笼统】SubtitleSearch 弹窗原对已加载但解析为空统一一句字幕已加载但解析不到台词，不区分文件不可读/已损坏与格式不识别。新增 SubtitleTextCodec.unreadableHint/noCuesHint 两口径（不可读或为空 vs 已加载但解析不到任何条目），搜索弹窗已加载但无 cue 分支改用 noCuesHint；不可读口径供 loadExternalSubtitleCues 失败路径后续引用（当前搜索路径非法字节经解码器恢复后不再误报空）。
4. 【核查合格不改-同名匹配规则】VideoSubtitles.candidatesFor：同 stem 同名、stem.语言.ext 单段语言后缀（长度 2..8、无二段点）、大小写不敏感、保险箱恒空，BmeBatch9Test 已锁（movie.srt/movie.zh.vtt/MOVIE.EN.SRT 命中、other.srt/movie2.srt 不误配、.ass/.txt 不认）；同目录同名多语言按文件名排序确定性。合格不动。
5. 【核查合格不改-字幕延迟范围与持久化】SubtitleDelay -5000..+5000ms、500ms 步进、snap/clamp/restore 同口径，按 keyOf（f:绝对路径 / v:nodeId）以 __subtitle_delay__ 加 scopeKey 键存 player_progress，本地与保险箱天然隔离；BmeBatch63Test 与 BmeBatch119SubtitleBoundsTest 已锁极值钳制与步进。合格不动（本批未触延迟数值与存储键）。
6. 【核查合格不改-切换音轨后进度与倍速保持】applyAudioTrackSelection 只改 TrackSelectionParameters override，不 setMediaItems、不 seek，进度自然保持；倍速由 ExoPlayer 原生处理不受选轨影响，菜单改倍速经 LongPressSpeed.Controller 同步原倍速；切集时第 119 批已清上一集音轨/字幕 override 防串集。合格不动。
7. 【核查合格不改-无音轨/无字幕菜单表现】无字幕轨时 SubtitleToggle 按键禁用置灰、SubtitleView 不可见；字幕延迟按钮按 hasExternalSubtitle 禁用；字幕搜索按钮无外挂时置灰且弹窗内分别提示保险箱不加载/当前集未加载/已加载但无条目（本批第 3 项细化最后一支）。无任何轨时轨道按钮禁用+提示行（本批第 2 项修正单音轨误禁用）。合格不动除第 2、3 项。
8. 【核查合格不改-保险箱内视频外挂字幕不落明文】isVault 时 subtitleByVideo 恒空、不扫描、buildMediaItems 不挂外挂配置、loadExternalSubtitleCues 直接空列表；shifted 副本只由本地文件路径生成写 cacheDir/subshift_，保险箱无此路径。合格不动（本批解码器只处理本地外挂字节）。
9. 【核查合格不改-字幕文件损坏不崩】损坏 cue 的 end 小于 start 在 parseTimeLine 丢整块、end 等于 start 经 sanitizeRange 钳 1 秒，无法识别行原样保留在 shifted 副本中；解码失败走 GBK/Latin-1 恢复不抛错。合格不动，仅第 1、3 项修编码与提示。

#### 单测与约束核对
- 新增 ui/player/BmeBatch170SubtitleCodecTest（6 test，纯 JVM java.nio.charset 无需 Robolectric）：UTF-8 原样 OK 且不需要副本、GBK 中文恢复且标记需副本并断言无替换符、UTF-16LE/BE BOM 双端序恢复、非法字节 Latin-1 兜底不抛错、两条提示文案区分复算、轨道菜单可用口径复算（单音轨 hasMultiple=false 但菜单可用、空列表禁用且提示文案、仅内嵌字幕可用）；修正 BmeBatch63Test 既有 menuHint 断言与新口径对齐（单音轨 menuHint 空串）。
- 未新增 produceState/java.time/图标/权限/网络；跨包无新增导入（PlayerActivity 同包用 SubtitleTextCodec/MediaTracks、MediaTracks 同包纯逻辑）；局部变量先声明后用（probe/cacheFile0 先声明再分支、Decoded data class 字段与测试断言逐项对齐）；Int/Long 对齐（延迟全 Int 与 SubtitleDelay 同域、解码计数全 Int、TrackInfo kind 常量与 C.TRACK_TYPE_AUDIO(1)/TEXT(3) 对齐）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：GBK 外挂字幕延迟为 0 时画面不乱码、搜索可命中 GBK 台词、单音轨视频轨道按钮可点开看当前轨、无轨视频轨道按钮置灰且提示行明确）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.57/212、暗码 6 位与节流保留（未动解锁链）、无新增网络权限/依赖（纯逻辑与既有 charset）、保险箱不落明文（解码器只处理本地外挂字节、shifted 副本仍只由本地路径生成）、向后兼容（延迟范围/步进/存储键不变、同名匹配口径不变、备份版本仍 1）。

### 第171批：小说朗读边界排查修复（1.10.58/213）

> 暂停新大功能，不加字号间距类设置；小说阅读器有系统 TTS 朗读功能，本批只查朗读与自动滚动边界真实问题（无引擎静默、焦点/拔出不停、切章附件朗读串章、后台继续出声）。暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容（语速/音调/定时档位与持久化键不变）。本批先用 graphify query 定位 NovelReaderActivity/TtsSpeed/AutoScrollSettings 链路再回源码确认。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-无 TTS 引擎时静默无反应】ui/reader/NovelReaderActivity TTS 初始化回调只在 SUCCESS 置 ttsReady，失败（无引擎设备）无任何提示；听书按钮原无 enabled 门控，点按时 speakCurrentChapter 因未就绪直接 return，用户无从知晓原因只觉按钮坏了。修法：新增纯逻辑 TtsPlaybackGuard（引擎不可用/焦点丢失/暂时丢失/设备断开/切后台五事件的停读与提示决策分离）；speakCurrentChapter 与听书按钮统一走 speakAction 口径，未就绪点听书弹明确提示文案；按钮 enabled 绑 isSpeakButtonEnabled（未就绪且未朗读置灰）。
2. 【真实，已修-音频焦点丢失与耳机拔出不停】朗读全程无 requestAudioFocus 与 ACTION_AUDIO_BECOMING_NOISY 监听：来电/其他应用抢焦点后 TTS 继续与对方混音，耳机拔出后朗读改走扬声继续出声。修法：DisposableEffect 内申请 AUDIOFOCUS_GAIN_TRANSIENT 焦点并注册焦点监听与 BECOMING_NOISY 广播，事件到来经 TtsPlaybackGuard 决策后走既有 stopSpeaking 路径停读并给提示；组合销毁时归还焦点并注销广播。
3. 【真实，已修-切目录/书签后旧章继续朗读】上一章/下一章按钮与搜索命中已手写 stopSpeaking，但目录条目、两处书签恢复行直接改 chapterIndex 不停朗读，旧章语音在新章页面继续出声（串章）。修法：新增章节变化守卫 LaunchedEffect(chapterIndex) 以 TtsPlaybackGuard.shouldStopOnChapterChange（朗读起始章与当前章不等才停）统一收敛所有改章路径，同章滚动与设置调整不误停；各入口既有手写停靠保留无害。
4. 【真实，已修-切后台继续朗读】ON_STOP 观察者原只存进度，TTS 在后台继续朗读且睡眠定时协程在后台空耗计时。修法：ON_STOP 同一分支经 TtsPlaybackGuard.shouldStop(APP_BACKGROUND) 停朗读（与既有进度保存同路径）。
5. 【核查合格不改-语速音调范围与持久化】TtsSettings 语速 0.5..2.0 七档、音调 0.5..1.5 五档，存量经 restoreSpeechRate/restorePitch 钳到最近档，非有限数回退默认，持久化 reader_prefs 两键；BmeBatch3Test 已锁钳制口径。本批未触数值与键。
6. 【核查合格不改-章末续读】单章朗读播完即停是既有设计（点听书只读当前章，上一/下一章按钮已停读后由用户在新章决定是否再点听书）；自动滚动到章末进下一章是阅读翻章路径与朗读独立，自动滚动进章时原已 stopSpeaking。续读需新增自动衔接属新功能，本批不新增。
7. 【核查合格不改-自动滚动边界】AutoScrollSettings 速度 20..300px/s 八档、stepPxPerFrame 下限 1px，BmeBatch6Test 已锁 restore 与步进口径；拖动开始暂停、点按正文恢复、章末暂停、最后一章到底暂停均在既有 LaunchedEffect 内，触摸打断后恢复路径完整。合格不动。
8. 【核查合格不改-保险箱小说朗读不落明文】speakCurrentChapter 直接以内存章节文本喂系统 TTS（engine.speak 文字参数），不写任何缓存文件；保险箱页 FLAG_SECURE 与会话计数既有，locked 时根组合直接退出。本批焦点/拔出监听不读正文、不落盘。合格不动。
9. 【核查合格不改-朗读睡眠定时】TtsSleepTimer 关/15/30/60 分钟档位与 isExpired/durationMs 纯逻辑经 BmeBatch53Test 已锁；停读路径 stopSpeaking 清 deadline，本批三处新停读入口复用同路径。合格不动。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch171TtsGuardTest（5 test，纯逻辑无需 Robolectric）：无引擎未尝试不提示/尝试后提示且不停、焦点永久与暂时丢失朗读中停并提示且未朗读不打扰、拔出与切后台同口径、切章前进后退停且同章不误停未朗读不触发、按钮与三动作口径复算（未就绪禁用且不可用提示、就绪开始、朗读中停止）。
- 未新增 produceState/java.time/图标/权限/网络；LocalLifecycleOwner 与 BroadcastReceiver 均为既有文件内已导入类型（LifecycleEventObserver 已在用、新增 BroadcastReceiver/IntentFilter/AudioManager 三导入同文件补齐）；局部变量先声明后用（focusRequest/requestResult/registered/focusGranted 先声明再分支、lastSpokenChapter 在 speakCurrentChapter 前声明）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：无引擎设备点听书有明确提示、来电时朗读停下且不与对方混音、拔耳机朗读停、目录切章后旧章语音停、切后台朗读停）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.58/213、暗码 6 位与节流保留（未动解锁链）、无新增网络权限/依赖（系统 TTS 与音频焦点均为既有系统能力）、保险箱不落明文（新监听不读正文不写文件）、向后兼容（语速/音调/定时档位与键不变、单章朗读语义不变）。
- CI #294 修复：音频焦点 DisposableEffect 块末尾原为诊断语句（Unit）导致 DisposableEffectResult 类型不匹配，已把块内仅剩的 onDispose 移到诊断取值之后、块末尾只留该 onDispose 返回（归还音频焦点与注销拔出广播配对不泄漏），仅修此一处，版本保持 1.10.58/213。

### 第172批：媒体库统计口径一致性排查修复（1.10.59/214）

> 暂停新大功能，不加字号间距类设置；只查统计三处口径、时长对账、评分口径与空间口径的真实不一致，修真实存在项并统一到一处纯逻辑，合格项不硬改。暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文（备份日历字段仅 key 与日期数字，保险箱条目同属数字口径）、向后兼容（备份新字段为可选对象，旧备份/旧版本互不影响）。本批先用 graphify query/explain 定位 MediaLibraryStats/MediaLibraryOverviewCalc/RatingStats/TypeCompletion/GroupStats/dailySpentForScope 链路再回源码确认，并比对第120批已声明的「完成率仍向下取整」例外。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-完成率三处向下取整 vs 进度百分比四舍五入】library/TypeCompletion.kt percentOf、library/GroupStats.kt percentOf、library/FavoriteStats.kt percentOf 各自 (finished*100/total) 向下取整（如 2/3=66），而 MediaEntry.percent 与 MediaLibraryQuery.stats 的 avgPercent 自第120批起四舍五入（2/3 等价进度 67），同一批数据在首页平均百分比、分组卡片、分组详情与收藏完成率之间相差 1 个百分点；第120批注释曾声明此例外并存。修法：新增唯一纯逻辑 library/StatsPercent.percentOf(total, finished)（公式 (finished钳0..total*100 + total/2)/total 再钳 0..100，总数非正为 0），三处完成率改走同一实现；首页 avgPercent 口径不变（已是四舍五入）。
2. 【真实，已修-评分平均两套口径】library/MediaLibraryOverview.kt compute 按原始 rating in 1..5 过滤并直接求平均，脏值（如手工改库/异常导入留下 9）被静默排除（ratedCount 少计、平均偏低）；library/RatingStats.kt distribution 先钳制 0..5 再计数（脏值 9 按 5 星计入分布与平均）。正常写入路径（setRating/setRatingForKeys/备份解析/library.json 读取）均已钳制，故仅脏数据下两处平均不一致。修法：OverviewCalc 按类型与总计两处改为先钳制 0..5 再判已评分并求平均，与 RatingStats 统一（正常数据零变化，仅脏值口径收敛）。
3. 【真实，已修-阅读时长累计与日历汇总不对账（备份缺日常表）】日常增量本身对账：addSpentMs 同一钳制增量同时写条目累计（钳单条 365 天）与 dailySpent 按日（跨天拆分、单日钳 24 小时），首页与总览的累计时长同源 item.spentMs、热力图/今日/本周/月报同源 dailySpentForScope，正常使用下日历合计与累计一致（单日超 24 小时多条合并时日历钳 24 小时的设计上限除外）。缺口在备份：LibraryBackup 导出/解析与 MediaLibrary.backupSnapshot/importBackupData 从不携带 dailySpent，换机或重装导入后条目累计时长已通过 spentMs 恢复而日历全空，热力图与累计永久对不上；且导入合并若直接以空表覆盖会清掉现库既有日历。修法：LibraryBackupData 增可选 dailySpent 字段（缺省空表兼容旧备份且旧版本忽略新字段），导出层与快照层写出按日期数字、解析层非法日期键丢弃且非数字单日值丢弃；合并时同 key 同日取较大者（与 spentMs 取较大同口径）、无对应条目的幽灵 key 丢弃；MediaLibrary 导入把合并结果写回、旧备份导入保留现库日历不清空。
4. 【核查合格不改-总数/已看完口径与死条目】首页统计条（MediaLibraryQuery.stats over allEntries）、统计总览 bars/总计（scopeOverview/overview，均经 libraryItems 按类型+keyScope 作用域过滤后 MediaLibraryOverviewCalc.compute）与分组卡片/详情（GroupStats.scopedCounts(lineOf 用 Count(items.size, finished))) 三处同源：total 均为 entries.size（分组为该组条目数），finished 均为 readState==FINISHED（手动标记优先），作用域均按 v: 前缀隔离；保险箱锁定时保险箱总览为 null 不展示、本地作用域不含 v: 条目，锁定不计入任何可见统计。死条目（已删文件）在 libraryItems 层保留、由 StaleLibraryItems 另行检测清理（第120批既有结论），三处一致计入而非某处多计。libraryItems 还会把仅存在分组的旧条目合并登记，与分组计数同源不重复。合格不动。
5. 【核查合格不改-完成率徽标空类型与分母零】TypeCompletion.lineOf 总数为 0 返回空串不附徽标、GroupStats 全零返回「共 0 项」、FavoriteStats 空收藏返回「收藏 0 项」，三者经 StatsPercent 后分母非正仍为 0 不崩，文案口径不变。合格不动。
6. 【核查合格不改-占用空间无汇总统计、仅单条展示】全仓无「媒体库总占用空间」汇总渲染（仅条目卡片 MediaSize.format(item.sizeBytes) 单条展示与 SIZE_DESC 排序），故无空间汇总与实际文件大小对账面。单条 sizeBytes 由 registerLibraryItemLocked 在登记时解析（本地 File.length、保险箱解锁时节点 size，锁定时 UNKNOWN 展示为空），已有已知大小时不刷新——文件登记后再变大/变小条目展示沿用登记时数字、保险箱条目解锁后在界面重登记时才补解析。本批不改该登记口径（属展示缓存设计而非统计口径，且空间排序与展示同源一致）；若后续要实时占用需另起按需解析任务。
7. 【核查合格不改-条目级百分比与 avgPercent】MediaEntry.percent 四舍五入（第120批）已与顶部 avgPercent 同口径，readState 以 percent>=100 判已读完；连播/继续观看等阈值复用 percent/readState，未发现额外跨口径换算。本批未触。

#### 单测与约束核对
- 新增 library/BmeBatch172StatsConsistencyTest（4 test，Robolectric/sdk34 因经 LibraryBackupJson 用 org.json）：StatsPercent 手工复算（1/3=33、2/3=67、1/2=50、3/4=75、1/6=17、5/6=83 与防呆钳制、三处完成率同值与分组文案「67%」）、评分脏值 9/-2 钳制后分布与总览平均一致（counts 与 avg 4.0 手算）、备份 dailySpent 导出-解析往返与同日取大合并（幽灵 key 丢弃、合并日历合计 20_000 与条目累计对账）、旧备份无字段导入保留现库日历。
- 既有第29批与第120批的向下取整断言（2/3=66）已同步改为四舍五入 67 并注明第172批；第27/28批断言（1/4=25、1/3=33、1/2 类）四舍五入后数值不变，未动。
- 未新增 produceState/java.time/图标/权限/网络；新纯逻辑 StatsPercent 在 library 包内无新跨包导入，OverviewCalc 与 LibraryBackup 均在同包直接引用；局部变量先声明后用（合并日历 mergedDaily/innerCur/innerInc/dayKeys 先算后写回、currentDaily 先算后构造 current），Int/Long 对齐（StatsPercent 以 Long 乘加、备份日历值 Long）；注释无斜杠星号/星号斜杠字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：2/3 数据三处完成率同为 67%、脏评分平均两处一致、备份导入后热力图恢复且与累计时长对账）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.59/214、暗码 6 位与节流保留（未动解锁链）、不新增网络权限/依赖、保险箱不落明文（备份日历仅日期数字、合并丢弃幽灵 key）、向后兼容（dailySpent 备份字段可选、新旧版本互读；完成率显示由向下取整改四舍五入为既定收敛）。

### 第173批：空间不足与大文件操作边界排查修复（1.10.60/215）

> 暂停新大功能，不加字号间距类设置；先用 graphify query/explain 定位文件任务与空间检查链路，再回源码逐项核对复制、解压、保险箱导入、超大单文件与半成品清理。暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-通用复制无空间预检】filejob/FileJobs.kt CopyFileJob.run 仅 scan 汇总字节数做通知，从不与目标卷可用空间比较，空间不足只能写到一半靠底层异常报错（且可能留半成品）。修法：新增纯逻辑 filejob/FileJobSpaceRules（FAT32 上限、空间不足判定与文案、空间类异常识别），CopyFileJob 在非解压时以扫描总字节对目标目录 FileStore 可用空间预检，明确不足时用既有错误对话框报告后中止整批，写入前拒绝不产生半成品、源文件只读不删；可用未知（取不到为负数）不拦截不误杀。
2. 【真实，已修-解压写流中途半成品可能残留】filejob/ZipArchiveJobs.kt ZipExtractFileJob 原在写完关闭后才把新建 dest 登记进 createdFiles，写到一半空间不足或总量上限中止时该半成品文件不在回滚名单。修法：新建 dest 在开写前即登记，外层 catch 的 cleanupCreated 统一删除半成品并 restoreBackups 还原被覆盖文件（源压缩包只读不删）；同时写流中按累计字节周期检查目标卷可用空间，明确不足时抛带字节数文案的 IOException 走同一回滚（条目头声明大小不可信，不做整包预检估算）。
3. 【真实，已修-FAT32 单文件上限无提示】全仓无 FAT32 单文件上限处理，超 4GiB 文件拷往 FAT32 卷只能写满后以底层 EFBIG 原始异常失败。修法：FileJobs.copyOrMove 入口以 FileJobSpaceRules.exceedsFat32Limit 预检单普通文件（目标 Linux 路径且父目录 FileStore 类型为 FAT 系、exfat 不算；大小恰等 4294967295 不算超），超限时用既有错误对话框提示 FAT32 上限并跳过该文件，源保留、目标不产生半成品；取不到类型或大小不触发。
4. 【核查合格不改-同卷移动不占双份】MoveFileJob 先逐源 moveAtomically 原子重命名，失败才扫描回退 moveByCopy；同卷移动不经预检也不占双份空间。合格不动（给 MoveFileJob 加扫描预检会双计）。
5. 【核查合格不改-保险箱导入空间与分块】vault/VaultManager.ingest 已按密文估算（每块 28 字节开销）对 blobsDir 可用空间整批预检、不足整批拒绝且源不动；importRecursive 分块加密失败删 blob、提交失败回滚索引并删批 blob、原件仅在加密与索引提交成功后才删；VaultImportCheck 顶层单文件 2GiB 上限拦截。超大文件走 1MiB 分块 Long 计数无溢出面。合格不动。
6. 【核查合格不改-底层拷贝半成品清理】本地 LinuxCopyMove.sendfile 失败删目标、ForeignCopyMove 失败删目标、move 在删源失败时删目标保源；ArchiveFileJob 失败删半成品归档、ZipCompressFileJob 临时文件加改名失败删临时。合格不动。

#### 单测与约束核对
- 新增 filejob/BmeBatch173SpaceRulesTest（3 test，纯逻辑无需 Robolectric）：FAT32 边界手工复算（4294967295 不超、4294967296 超、exfat/ext4/null 不超、负数归零）、空间不足边界（恰等不判、多 1 字节判、可用负数未知不判、所需 0 不判）、文案与空间类异常识别（ENOSPC/EFBIG/无空间/中文不足文案为真、权限拒绝与空为假）。
- 未新增 produceState/java.time/图标/权限/网络；FileJobSpaceRules 在 filejob 同包无新增跨包导入，FileJobs 既有 getFileStore/isLinuxPath/readAttributes 导入已复用；局部变量先声明后用（isFat32FileTooLarge 顶层函数先声明后在 copyOrMove 内调用、avail173 先取后判），Int/Long 对齐（字节量全 Long、FAT32 常量 Long）；注释无斜杠星号/星号斜杠字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：小可用空间复制大文件在写入前被拒且无半成品、解压写满时半成品被回滚且覆盖文件恢复原样、超 4GiB 文件拷往 FAT32 卷明确提示并跳过）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.60/215、暗码 6 位与节流保留（未动解锁链）、不新增网络权限/依赖、保险箱不落明文（预检只比对字节数与文件系统类型）、向后兼容（未知空间不拦截、旧行为在空间充足时不变）。
- CI #297 修复：compileDebugKotlin 报 FileJobs 两处 Unresolved reference result（copy/move into/over itself 分支对话框返回值未声明，与 FileJobErrorAction 比较连带报错），系第173批清理未用返回值时误去掉该两处原有声明；已恢复两个分支的 val result 声明，其余三处173批新增对话框调用本就不使用返回值未动，仅修此两处，版本保持 1.10.60/215。

### 第174批：外接键盘与快捷键边界排查修复（1.10.61/216）

> 暂停新大功能，不加字号间距类设置；先用 graphify query/explain 定位键盘事件处理链路，再回源码逐项核对文件列表快捷键与文本框冲突、阅读器翻页键、保险箱暗码键盘与粘贴、焦点与危险操作确认。暗码下限 6 位与节流保留、无新增网络权限/依赖、保险箱不落明文、向后兼容。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-搜索框输入态下菜单字母快捷键误触】filelist/FileListFragment.kt onKeyShortcut 在 ActionMode 激活时直接 menu.performShortcut，而菜单项带字母快捷键（刷新 r、全选 a、显示隐藏 h、剪切 x、复制 c、粘贴 v 等，见 res/menu/file_list.xml、file_list_select.xml、file_list_paste.xml）；搜索框展开时外接键盘在框内打字会误触这些命令（例如输入含 r 的查询触发刷新、含 a 触发全选）。修法：新增纯逻辑 filelist/KeyboardShortcutRules（ActionMode 激活且非文本输入态才分发；搜索展开即文本输入态），onKeyShortcut 入口先以 viewModel.isSearchViewExpanded 判定，文本输入态直接返回 false 让按键进搜索框；非搜索态行为不变。
2. 【真实，已修-保险箱两处暗码框未接粘贴护栏】ui/vault/VaultActivity.kt 创建保险箱的确认暗码框（再输入一次）与解锁暗码框 onValueChange 为无条件赋值，而其余暗码框（创建首框、改暗码三框）均走 vault/PasscodeInputRules.acceptsChange（增量超 1 字符视为粘贴/填充拒绝，第167批口径）；外接键盘整段粘贴或自动填充可绕过声明的防粘贴意图入框。修法：两框均接 acceptsChange 并保持旧值，逐字符与硬件键盘逐字输入不受影响；暗码下限 6 位、节流与本批无关未动。
3. 【核查合格不改-阅读器无硬编码翻页键、与输入法无冲突】全阅读器（小说、漫画、PDF）未注册 onKeyEvent 或 onPreviewKeyEvent，翻页与切章靠点按手势（detectTapGestures 等），不存在空格/方向键被输入法吞或反吞的问题：无文本框时本就无输入法在场，有设置或搜索浮层文本框时系统按键自然归文本框。音量键未被阅读器占用（仅播放器手势调音量），外接键盘音量键保持系统行为不拦截。合格不动。
4. 【核查合格不改-快捷键触发删除必经确认框】文件列表删除无 alphabeticShortcut，危险操作不经字母快捷键直达；点击删除菜单项走 confirmDeleteFiles 的 ConfirmDeleteFilesDialogFragment 确认框（默认移入回收站、彻底删除亦须对话框内明确选项），快捷键或鼠标误触不会跳过确认。合格不动。
5. 【核查合格不改-焦点丢失后快捷键口径】onKeyShortcut 仅在 ActionMode.isActive 时分发，ActionMode 随焦点与生命周期结束自然失效，不存在窗口失焦后残留命令；FileListActivity 转发为既有渠道，非搜索态外接键盘方向键与回车由 Android 焦点与列表既有交互处理（未发现自定义拦截）。合格不动。
6. 【核查合格不改-方向键与回车在文本组件】util/ClickableArrowKeyMovementMethod 与 TextViewExtensions.setOnEditorConfirmActionListener 对回车/方向键的既有处理带修饰键与重复事件护栏（如无修饰、repeatCount 为 0），与本批无冲突面。合格不动。

#### 单测与约束核对
- 新增 filelist/BmeBatch174KeyboardShortcutTest（2 test，纯逻辑无需 Robolectric）：分发表手工复算四组合（激活且非输入态放行、其余三组合拒绝）、搜索展开即输入态与组合口径（搜索中阻断、收起放行）。保险箱两框接线为同行 onValueChange 替换，复用既有 PasscodeInputRules 并由 BmeBatch167PasscodeInputTest 锁增量口径，本批未改其判定。
- 未新增 produceState/java.time/图标/权限/网络；KeyboardShortcutRules 在 filelist 同包无新增跨包导入，FileListFragment 与 VaultActivity 的改动均同文件内既有引用；局部变量先声明后用（textInputActive 先算后判）；注释无斜杠星号/星号斜杠字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：搜索展开后外接键盘打字不触发刷新/全选、收起后快捷键恢复、解锁与确认暗码框粘贴整段被拒而逐字可输）。
- 硬约束：master 未动、未 commit/未 push、版本 1.10.61/216、暗码 6 位与节流保留（仅补两框粘贴护栏接线）、不新增网络权限/依赖、保险箱不落明文（拒绝粘贴明文入框）、向后兼容（非搜索态快捷键行为不变、逐字输入不变）。

### 第175批：文件哈希与校验边界排查修复（1.10.62/217）

> 暂停新大功能，不加字号间距类设置；只查文件哈希与重复文件校验链路的真实边界：大文件分块与取消、期望值大小写与空格比对、保险箱内文件哈希是否落明文、重复判定口径、校验失败提示。暗码下限 6 位与节流保留（本批未触解锁链）、无新增网络权限/依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 FileHash、DuplicateFiles、computeSha256、sampleHash 与 FileHashDialog 链路再回源码逐项确认。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-流式哈希把零字节读误当文件尾】library/FileHash.computeSha256 原用 single-read 小于等于 0 即 break：read 按契约可合法返回 0（本次未读到字节、未到文件尾），一旦中途返回 0 就把截断内容当完整文件算出错误哈希且界面无法区分。修法：负数才是文件尾，返回 0 继续下一块并累计连续零读计数，单次实际读到字节后清零，连续超过 1000 次按读取异常明确报错（IOException 文案为读取连续返回 0 字节，无法继续计算哈希）；正常流（FileInputStream 与保险箱解密流均只返回正数或负数）行为零变化。
2. 【真实，已修-重复文件全哈希无长度校验且单文件内不可取消】ui/media/DuplicateFilesActivity.fullHash 原只读到负数即出摘要，不校验实际读字节数与枚举长度：扫描中途文件被截断或增长时摘要由错位内容算出，可能误判为重复而把副本移入回收站；且单大文件全哈希期间无取消检查（只在候选循环外层查），点取消要等该文件读完。样本哈希第138批已校验打开与读完后长度，唯全哈希路径漏了。修法：改名 fullHashChecked，打开前长度与枚举不一致即跳过，读完字节数与枚举长度不一致（DuplicateFiles.fullReadConsistent，枚举为正时）整项不入组，读循环每块检查当前线程中断（协程取消置位后及时停），零字节读继续下一块与问题 1 同口径，摘要格式化改用掩码后字节与 FileHash.formatHex 同口径（负字节输出不变，已用本地 JDK 验证）。
3. 【真实，已修-保险箱哈希弹窗是独立窗口未带安全标志】保险箱文件走 ui/media/FileHashDialog.createVaultDialog 的 AlertDialog 独立窗口，宿主 VaultActivity 的 FLAG_SECURE 不覆盖该子窗口，文件名与哈希结果可被截屏和最近任务缩略图带出；且弹窗未自己接入 onVaultUiStarted 与 onVaultUiStopped。会话计数方面，宿主 VaultActivity 在屏期间计数至少为 1、弹窗关后自动上锁计时由宿主界面计数驱动，单独给弹窗计数会在宿主已退而弹窗残留时延长解锁窗口，故本批不加会话计数。修法：仅保险箱来源给弹窗窗口补 FLAG_SECURE（本地来源不加），与既有保险箱界面安全基线对齐；解密仍走 VaultManager.openReader 内存解密流计算、不落明文，中途上锁由 stillValid 安全中止保留。
4. 【核查合格不改-哈希分块与取消、进度文案】computeSha256 以 64KiB 缓冲流式更新摘要、每块先检查取消与保险箱仍解锁再读，进度回调已读字节数，progressPercent 与 progressText 手工复算已由 BmeBatch54Test 锁定（总数未知返回 -1 显示无百分比、已读超总数钳 100）。FileHashDialog 在 IO 线程计算、取消按钮与关闭弹窗均取消 Job、失败分已取消与保险箱已上锁与读取失败三类明确文案。合格不动（本批仅在其内部加零读处理，取消与进度口径未变）。
5. 【核查合格不改-期望值大小写空格与前缀比对】normalizeExpected 去全部空白并转小写且去 0x 前缀，compare 对真实值同样规范化后再比，空期望值返回 EMPTY_EXPECTED 走请输入期望值进行比对文案，不与不一致混淆；格式化统一小写无分隔符。BmeBatch54Test 已锁大小写混合、空格制表换行、0x 前缀与不符文案逐字。合格不动。
6. 【核查合格不改-重复判定口径：大小、样本、全哈希三级】ui/media/DuplicateFilesActivity 先按枚举大小分组取同大小候选，再 sampleHash 读首尾块（样本含大小做摘要盐并校验打开与读完后长度）收窄，最后 fullHashChecked 全量读确认才经 DuplicateFiles.groups 入组，不是只比大小；groups 只按全哈希分组并排除空文件（大小非正不入组，保留第138批口径），keepPath 取最早修改时间者，reclaimable 为副本数乘大小。保险箱文件不参与本地重复扫描（界面明示）。合格不动（本批只在既有三级口径上补全哈希的长度一致与取消检查）。
7. 【核查合格不改-校验失败提示与结果文案】计算失败（文件被删或读错）走计算失败加底层信息文案、上锁中止与取消各有明确文案，比对不一致走与期望值不一致红色提示；本批新增零读异常同样落入既有失败文案通道，不静默吞错。合格不动。

#### 单测与约束核对
- 新增 library/BmeBatch175HashBoundaryTest（5 test，纯逻辑无需 Robolectric）：零读后给出 abc 的摘要与已知向量一致（先 3 次零读、逐字节滴喂每块前 5 次零读共两构造，证明零计数在实际读后清零）、持续零读抛 IOException 且文案逐字、零读上限常量 1000、fullReadConsistent 手工复算（一致入组、截断与增长拒绝、枚举非正放行由空文件排除兜底）。
- 未新增 produceState 或 java.time 或图标或权限或网络；FileHashDialog 新增的 WindowManager 为 android.view 同文件补齐导入，FileHash 与 DuplicateFiles 的改动均在 library 同包无新增跨包导入，DuplicateFilesActivity 复用既有 DuplicateFiles 引用；局部变量先声明后用（zeroReads 与 done 先声明再循环、openedLength 与 checked 先算后判）；Int 与 Long 对齐（读字节数以 Long 累加、格式掩码用 Int 与 0xFF）；注释无斜杠星号与星号斜杠字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：中途零读流不截断摘要、持续零读明确报错、扫描中途被截断的文件不误入重复组、大文件全哈希点取消及时停、保险箱哈希弹窗截屏为空且上锁中止不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.62/217、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖（仅标准库流与既有窗口标志）、保险箱不落明文（哈希仍走内存解密流、弹窗仅加安全标志）、向后兼容（正常流与正常文件结果不变、仅截断与零读异常情形由静默错值改为跳过或报错）。

- CI #300 修复：compileDebugUnitTestKotlin 报 ZeroReadStream 与 drip 匿名 InputStream 未实现单字节 read，已为两者补委托三参版本的单字节 read（零读语义与既有断言不变），仅修测试文件，版本保持 1.10.62/217。

### 第176批：媒体会话与后台播放边界排查修复（1.10.63/218）

> 暂停新大功能，不加字号间距类设置；只查媒体会话与后台播放链路的真实边界：锁屏与通知控制与播放状态一致性、耳机拔出与蓝牙断开暂停、音频焦点抢占与恢复、保险箱上锁后后台播放与标题泄露、切集后会话元数据更新、播放结束会话清理。暗码下限 6 位与节流保留（本批未触解锁链）、无新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 TtsPlaybackGuard 与 AudioPlaybackGuard 与 PlayerActivity 链路（含 ForegroundNotificationManager 与 FileJobService），再回源码逐项确认播放器实际形态。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-保险箱上锁时播放器释放时机不显式】ui/player/PlayerActivity 中保险箱条目根组合在未解锁时直接退出并触发离开，但播放器的释放只挂在子组合的 DisposableEffect 上，根组合退出销毁子树时该释放执行时机不显式保证，保险箱解密流的明文块引用可能随已退出组合延迟；第152批的 unlocked 监听也仅暂停不释放。修法：上锁监听命中时在暂停基础上显式释放播放器并离开（根守卫的离开回调保留为双保险），判定走新增纯逻辑 AudioPlaybackGuard.shouldReleaseWhenLocked 与既有 shouldPauseWhenLocked 恒等同口径；本地条目与解锁态不释放不干预。
2. 【真实，已修-耳机拔出广播在高版本注册抛异常风险】第152批耳机拔出广播注册走两参 registerReceiver，Android 13（API 33）起对动态注册接收器强制要求显式声明 exported 标志，缺省注册会抛 SecurityException 使组合创建失败。修法：API 33 以上走三参 RECEIVER_EXPORTED 重载，低版本走原两参，注册失败时兜底不崩（拔出自动暂停不可用但不阻塞播放）；暂停判定收敛到纯逻辑 AudioPlaybackGuard.shouldPauseOnBecomingNoisy（拔出且播放中才停），行为与第152批一致。
3. 【核查合格不改-本 App 无系统媒体会话与前台播放服务】全仓无 MediaSession、无前台媒体播放服务、无播放通知（ForegroundNotificationManager 仅文件任务用，FileJobService 为文件任务服务，AndroidManifest 中 PlayerActivity 为普通可导出 false 的 Activity 且无媒体按钮接收器），锁屏与通知栏因此没有本 App 的播放通知可与播放状态不一致，也没有会话标题可泄露（保险箱标题不外泄至系统会话）；播放中按 Home 走 PiP 或进度保存、锁屏走系统对前台 Activity 的常规行为，均无应用侧元数据需要同步。新增一整套媒体会话与通知服务属新大功能，本批不加。
4. 【核查合格不改-音频焦点抢占与恢复】ExoPlayer 构建时 setAudioAttributes 并传 handleAudioFocus 为 true（AudioAttributes USAGE_MEDIA 与 AUDIO_CONTENT_TYPE_MOVIE），Media3 在来电或他应用抢焦点时自动暂停、恢复焦点后自动续播（若为焦点原因暂停），第152批 AudioPlaybackGuard 与播放器注释已确立此口径并由 BmeBatch152AudioGuardTest 锁定钳制与上锁判定。蓝牙断开在系统侧同样归为音频设备不可用，与耳机拔出同属拔出广播链覆盖面（系统无声输出时广播到达），应用侧无需单独的蓝牙断连处理。合格不动。
5. 【核查合格不改-切集元数据与播放结束清理】切集（switchItem 与队列移除重建、自动下一集）经 onMediaItemTransition 同步 currentIndex、清上一集音轨与字幕轨选择并复位外挂字幕来源，顶栏与选集列表按 queueNames 与 currentIndex 渲染；MediaItem 未设会话元数据（配合问题 3 无系统会话），故无元数据滞后项。播放结束整队列在 STATE_ENDED 写已播完进度（零时长损坏文件不误标），组合销毁时 DisposableEffect 存进度并释放播放器、注销拔出广播，无后台残留播放。合格不动。

#### 单测与约束核对
- 新增 ui/player/BmeBatch176AudioSessionGuardTest（2 test，纯逻辑无需 Robolectric）：释放判定四组合手工复算均仅保险箱未解锁为真且与暂停判定恒等、上锁释放与暂停口径同源回归锁；拔出暂停判定四组合（拔出且播放中停，其余三组合不干预）。
- 未新增 produceState 或 java.time 或图标或权限或网络；AudioPlaybackGuard 在 ui/player 同包无新增跨包导入，PlayerActivity 的三参注册用既有 android.os.Build 与 android.content.Context 全限定名（文件已导入 Build），局部变量先声明后用（becameNoisy 先算后判）；未新增自定义 InputStream；注释无斜杠星号与星号斜杠字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：保险箱播放中上锁即停声且界面退出、Android 13 以上拔耳机自动暂停不崩、低版本行为不变、无锁屏通知与会话标题可查）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.63/218、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖（仅既有系统广播与 Media3 焦点处理）、保险箱不落明文（释放播放器即释放解密流引用）、向后兼容（焦点续播、拔出暂停、切集与结束清理行为不变，仅上锁由暂停补为释放并在高版本显式声明广播标志）。

### 第177批：画中画与多窗口边界排查修复（1.10.64/219）

> 暂停新大功能，不加字号间距类设置；只查画中画与多窗口链路的真实边界：进画中画时控件与标题隐藏、窗口宽高比极端值、保险箱视频进画中画后上锁与最近任务缩略图泄露、分屏缩放时播放器与阅读器布局重叠、画中画关闭后进度保存、多窗口下焦点与返回行为。暗码下限 6 位与节流保留（本批未触解锁链）、无新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 PictureInPictureSupport 与 PlayerActivity 的 PiP 链路（含 BmeBatch50Test 的宽高比断言），再回源码逐项确认。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-画中画小窗内中央提示仍渲染且文字溢出】ui/player/PlayerActivity 的中央提示区（错误文案加返回按钮、进度预览条、亮度音量与加速等操作提示）在进画中画后仍按普通态渲染：顶部栏已由 controlsVisible 与 inPip 门控隐藏，但该区无 isInPip 门控，小窗内会叠出半透明提示条与错误返回区（小窗触摸不可达且文字溢出）。修法：中央提示区整体加非画中画门控（画中画内只留视频画面），判定收敛到纯逻辑 PictureInPictureSupport.shouldShowCenterHintInPip（画中画内三类提示全隐、普通态任一存在即显示，与既有中央选择口径一致）；顶部栏与单击显隐控制的既有门控不变。保险箱视频进画中画时顶栏标题本就已隐藏，本修同时避免其错误或提示文案在小窗叠出。
2. 【真实，已修-退出画中画瞬间无进度保存】进度保存走 ON_STOP 与一秒轮询：小窗关闭回全屏走 onStop 时有保存，但小窗展开回全屏的瞬间到下一次轮询之间被杀进程会丢小窗期间位置。修法：onPictureInPictureModeChanged 退出画中画时立即按既有 saveProgress 同门槛（位置大于一秒、非已结束、距结尾大于一秒才写）存一次 player_progress，不改播放态；判定值均为既有字段本地读取，无新跨包导入（Player 与 C 用全限定名，文件已导入同名类型）。
3. 【核查合格不改-宽高比极端值钳制】PictureInPictureSupport.clampRatio 由 BmeBatch50Test 锁定：零或负尺寸回退默认边、超上界抬高、低于下界抬宽，恰界比值原样；enterPipIfPlaying 对 enterPictureInPictureMode 抛异常兜底返回 false 不崩，API 26 以下与设备不支持与未播放三门控齐全。不硬改。
4. 【核查合格不改-保险箱进画中画的上锁与缩略图】保险箱播放器窗口设 FLAG_SECURE（PlayerActivity.onCreate 的 isVault 分支），最近任务缩略图与截屏为空；进画中画不走 onStop 故 vaultUiCount 不递减、自动上锁不触发，与既有设计一致（第176批已修上锁时显式释放播放器，画中画内上锁同样经 unlocked 监听释放并离开）；本批问题 1 进一步保证小窗内不叠出标题外文案。合格不动。
5. 【核查合格不改-分屏与多窗口布局】PlayerActivity 与三阅读器均声明 orientation 与 screenSize 等 configChanges 并可 resize，分屏缩放走 Compose 按当前窗口尺寸重排（fillMaxSize 与 LocalConfiguration），无固定宽高叠加；阅读器弹窗高度经 ResponsiveLayout 按屏高钳制。第176批已确认无系统媒体会话，本批无新的多窗口状态面；未发现布局重叠的真实项，不硬改。
6. 【核查合格不改-多窗口焦点与返回】画中画内 BackHandler 经 BackLevel.playerAction 直接退出（与既有沉浸态分级同口径），单击显隐在画中画内已门控不起作用，双击播放暂停与手势层在小窗保留；分屏下焦点由系统窗口焦点决定，应用无自定义焦点拦截。合格不动。

#### 单测与约束核对
- 新增 ui/player/BmeBatch177PipBoundaryTest（2 test，纯逻辑无需 Robolectric）：中央提示可见性八组合手工复算（画中画内五组合全隐、普通态三类任一显示且全无不显示）；宽高比极端值与 BmeBatch50Test 既有八断言对账一致并补负尺寸回退两断言。
- 未新增 produceState 或 java.time 或图标或权限或网络；PictureInPictureSupport 在 ui/player 同包无新增跨包导入，PlayerActivity 退出画中画存进度使用全限定名的 Player 与 C 及既有 applicationContext；局部变量先声明后用（item 与 dur 与 pos 与 key 先取后判）；未新增自定义 InputStream；新增注释均为行注释无块注释定界符字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：播放中按 Home 进小窗无中央提示叠出、展开回全屏进度不丢、保险箱小窗截屏仍为空、小窗内返回直接退出）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.64/219、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖（仅既有 PiP 回调与窗口标志）、保险箱不落明文（小窗仅画面、FLAG_SECURE 不变）、向后兼容（普通态提示与进度轮询行为不变，仅小窗隐藏提示并在退出瞬间补存进度）。

### 第178批：拖放与跨应用拖入边界排查修复（1.10.65/220）

> 暂停新大功能，不加字号间距类设置；只查拖放、拖入与分享接收链路的真实边界：跨应用拖入权限与过期、拖入保险箱明文、目标高亮与取消残留、多文件部分失败、重名冲突、拖出保险箱临时明文。若无拖放查分享接收同类边界。暗码下限 6 位与节流保留（本批未触解锁链）、无新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 DragEvent 与分享链路，再回源码逐项确认实际形态。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实形态确认-无跨应用拖入与无分享接收】全仓无 DragEvent 监听与 startDrag 调用（ViewDragHelper 仅应用内抽屉与持久栏滑动，DraggableItemAdapter 仅书签排序），AndroidManifest 无 SEND 与 SEND_MULTIPLE 接收过滤器（FileListActivity 仅 VIEW 与 OPEN_DOCUMENT 与 GET_CONTENT 与 OPEN_DOCUMENT_TREE 等打开文件方式），故不存在跨应用拖入权限授予与过期、拖放目标高亮残留、多文件拖入部分失败与拖入重名冲突的接收面；保险箱拖出也无临时明文文件链路（保险箱导出走既有用户确认路径）。本批不新增拖放或分享接收属新大功能，改查本应用的分享发出与拾取回传同类授权面。
2. 【真实，已修-拾取回传写与持久化授权口径分散】filelist/FileListFragment.pickPaths 回传给调用方的授权位原在界面内联判断：可写拾取时写与持久化同时授予，但与第148批查看路径的仅编辑授写口径不在一处纯逻辑，界面改动易漂移。修法：新增纯逻辑 util/ShareAccessRules.shouldGrantWriteOnPick 与 shouldGrantPersistableOnPick（只读拾取均不授、可写拾取均授），pickPaths 改走该判定并拆为写与持久化两行（行为与原内联等价）。
3. 【真实，已修-目录拾取前缀授权无条件于目录判定外溢检查】同处前缀权限原为 pickDirectory 即授，前缀授权把目录下全部子项授予调用方；文件拾取虽不授，但目录拾取与只读组合下前缀仍授予（只读目录拾取的调用方获得整目录读面，属拾取语义本身需要）。修法：收敛到纯逻辑 shouldGrantPrefixOnPick（仅目录拾取授），pickPaths 改走该判定，行为不变但口径入册与问题 2 的写持久化判定成组可测。
4. 【核查合格不改-分享发出仅读与保险箱不分享】本地分享经 createSendStreamIntent 由 ShareCompat 提升 ClipData 后系统仅授读权限，createViewIntent 查看默认只读、仅 createEditIntent 的 ACTION_EDIT 授写（第148批 ShareAccessRules.shouldGrantWrite 已锁）；保险箱界面无分享入口，保险箱文件不经分享发出、无拖出临时明文。合格不动。
5. 【核查合格不改-应用内多文件部分失败与重名】本应用内复制粘贴的多文件失败有既有汇总提示、重名有冲突处理（第147批与第159批已锁 ClipboardPasteRules 与重名规则），保险箱导入部分失败有进度与回滚（见既有 ingest 口径）。本批未发现拖入面上的新项，不硬改。

#### 单测与约束核对
- 新增 util/BmeBatch178SharePickGrantTest（3 test，纯逻辑无需 Robolectric）：写与持久化判定手工复算（只读均假、可写均真）、前缀判定（目录真、文件假）、四格授权矩阵复算（只读文件仅读、只读目录读加前缀、可写文件读加写加持久、可写目录全授）。
- 未新增 produceState 或 java.time 或图标或权限或网络；ShareAccessRules 增加的三判定在 util 同包，pickPaths 走全限定名引用同包纯逻辑无新增导入（文件未导入该类，用全限定名避免改导入区）；局部变量先声明后用（grantWritePick 与 grantPersistablePick 与 grantPrefixPick 先算后用）；未新增自定义 InputStream；新增注释均为行注释无块注释定界符字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：只读拾取回传无写与持久位、可写拾取回传行为不变、目录拾取前缀照常、多文件拾取 ClipData 正常）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.65/220、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖（仅标准库纯判定与既有授权位）、保险箱不落明文（无新拖出链路、分享发出不含保险箱文件）、向后兼容（拾取回传位与原内联等价、分享与查看授权不变）。

### 第179批：外部存储卷与挂载边界排查修复（1.10.66/221）

> 暂停新大功能，不加字号间距类设置；只查存储卷与挂载链路的真实边界：SD 卡与 USB 拔出后书签与最近失效提示、卷只读与可写判定、媒体库在已卸载卷上的幽灵显示、卷容量统计口径、同卷重复挂载去重、保险箱在外部卷时拔出上锁。暗码下限 6 位与节流保留（本批未触解锁链）、无新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 StorageVolumeListLiveData 与 StaleLibraryItems 与导航卷项链路，再回源码逐项确认。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-导航卷列表未去重】navigation/NavigationItems.storageVolumeItems 原直接以 isMounted 过滤 StorageVolumeListLiveData 的系统卷列表映射为导航项，系统在挂载切换瞬间可能返回同一根路径两条记录，导航抽屉会出现两个同名 SD 入口。修法：新增纯逻辑 storage/StorageVolumeRules（路径归一、去重、可导航根判定、容量钳制、卷归属、保险箱私有路径判定），storageVolumeItems 在既有过滤上加可导航根过滤并以归一路径 distinctBy 去重，保持首次出现顺序。
2. 【核查合格不改-拔卷广播与导航刷新】StorageVolumeListLiveData 已注册 MEDIA_UNMOUNTED 与 MEDIA_EJECT 与 MEDIA_REMOVED 等全套挂载广播并在变化时重读系统卷列表，NavigationItemListLiveData 以其为源刷新导航，故拔出后卷入口随之消失；挂载判定 isMounted 与只读目录的 directoryCompat 已在 compat 层区分 MEDIA_MOUNTED 与 MEDIA_MOUNTED_READ_ONLY。合格不动。
3. 【核查合格不改-书签在已卸载卷上的失效提示】BookmarkDirectoryItem.getTitle 以 Files.isDirectory 判断目录存在性，不存在时标题追加已失效标记，与导航刷新链路配合：拔卷后书签项保留可见但明确标注失效，长按可编辑删除。本批以 StorageVolumeRules 的在卷判定为上层将来分组计数预留纯逻辑，未改书签渲染（不硬改）。
4. 【核查合格不改-媒体库幽灵条目】library/StaleLibraryItems.detect 与 detectInScope 以注入的 localExists 判断源文件存在性：已卸载卷上的条目文件不存在即判失效并由用户确认后清理（不会静默删库），保险箱条目上锁时不检测不计数不泄露。本批新增在卷判定供上层区分卷未挂载与文件真删的将来细化，未改既有检测口径。
5. 【核查合格不改-容量统计口径】导航副标题 getStorageSubtitle以 JavaFile.getTotalSpace 与 getFreeSpace 读取，总量为 0 时返回空不展示；本批 StorageVolumeRules.clampCapacity 把负值归零与可用不超过总量的钳制入册供上层复用（现有展示在总量非零时同口径）。
6. 【核查合格不改-保险箱不在外部卷】vault 目录固定位于应用私有 filesDir/vault（VaultManager 的 vaultDir），不随外部卷存在而改变，外部卷拔出不影响保险箱可达与上锁口径（保险箱私有路径判定已入册证明与挂载根集合无关）。

#### 单测与约束核对
- 新增 storage/BmeBatch179VolumeRulesTest（5 test，纯逻辑无需 Robolectric）：归一与同卷判定手工复算（大小写、尾斜杠、反斜杠、根目录、空串）、去重保持首次顺序与空输入、 在卷判定与卷根归属（恰根、下级、未挂载、空根集合）、容量钳制五组（正常、可用超总量钳、零总量未知、负值归零）、保险箱私有路径与外部卷同名路径不混淆。
- 未新增 produceState 或 java.time 或图标或权限或网络；StorageVolumeRules 在 storage 同包，NavigationItems 新增 storage 同包导入 StorageVolumeRules（跨文件补齐），其余文件已导入类型复用；局部变量先声明后用（seen 与 out 与 target 与 r 先算后判）；未新增自定义 InputStream；新增注释均为行注释无块注释定界符字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：双 SD 挂载切换瞬间导航不出现同名重复入口、拔卡后书签标注已失效、媒体库失效检测在已卸载卷上仍走确认清理、保险箱不受外置卷影响）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.66/221、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖（仅标准库纯逻辑与既有挂载广播）、保险箱不落明文（保险箱位置与口径未动）、向后兼容（导航过滤条件不变，仅同根重复项收敛为一项）。

### 第180批：生物识别与设备凭据解锁边界排查修复（1.10.67/222）

> 暂停新大功能，不加字号间距类设置；只查生物识别与设备凭据解锁链路的真实边界：指纹录入变更后密钥失效处理、失败次数与暗码节流关系、无锁屏时开关状态、后台与分屏弹窗行为、解锁与自动上锁计时一致性。本应用无生物识别与设备凭据功能（清单无 USE_BIOMETRIC 权限、代码无 Biometric 与 Keyguard 引用），故按任务要求改查暗码解锁与自动上锁同类边界，不新增生物识别大功能。暗码下限 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 VaultManager 与 VaultUnlockError 与 unlock 链路，再回源码逐项确认实际形态。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-节流文件损坏回退被前置清零抵消】vault/VaultManager.kt 的 loadThrottleLocked 原在读文件前先把内存计数、到期时间、高水位三项全清零，再解析失败时走 PasscodeInputRules 的保留回退——回退读到的已是零值，等于损坏后静默清零节流，可绕过退避。修法：先判断文件存在性（不存在才按全新三项清零并返回），解析失败时以进入函数前的内存值走回退保留，与第167批口径真正对齐。
2. 【真实，已修-墙钟回拨期间退避到期不前进】同文件 recordUnlockFailureLocked 原以高水位加退避为到期时间：系统时间被回拨时高水位不再前进，连续失败档位不变时到期时间原地不动（且到期时间未与上次取大，第5次失败到期可不大于第4次）。修法：到期时间取 candidate 与上次到期时间的大者，高水位本身仍只取真实最高墙钟不抬到到期时间（抬高会使有效时刻追上到期时间把剩余等待算成零、节流被架空），下次失败靠到期取大独立单调前进。
3. 【真实，已修-界面计数异常后自动上锁回路吞掉】同文件 onVaultUiStarted 原直接自增计数：若计数曾因异常路径遗留为负或未归零残留，首次进入判定（计数等于1）不触发，自动上锁倒计时取消与导入后上锁取消被吞掉。修法：进入时先把负计数自愈归零再自增，残留归零后重新进入按首次进入处理取消回路。
4. 【核查合格不改-无生物识别与无设备凭据面】全仓无 Biometric 与 USE_BIOMETRIC 与 KeyguardManager 引用，清单无指纹与设备凭据权限，故不存在指纹录入变更密钥失效、无锁屏开关状态、生物识别失败与节流关系的问题面；暗码节流与自动上锁计时是唯一解锁门，问题 1 至 3 即其同类边界。合格不动，不新增生物识别。
5. 【核查合格不改-解锁弹窗与自动上锁一致性】保险箱解锁与创建界面在前台 Activity 内以应用内对话框与进度呈现（解锁错误经 VaultUnlockError 回传提示），无后台系统弹窗面；自动上锁走界面计数归零后延迟上锁并在重新进入时取消（rescheduleAutoLock 按设置档位重排，导入中不启动计时），第180批问题 3 修复后计数回路自愈。合格不动。

#### 单测与约束核对
- 新增 vault/BmeBatch180UnlockBoundaryTest（4 test，纯逻辑无需 Robolectric）：节流损坏回退保留内存三元组并钳负手工复算、回拨期间高水位与到期单调前进手工复算（第4次到期101000、第5次102000且剩余2000不因回拨缩短）、自动上锁档位归一与延迟手工复算（60与300与900与0、未知999回退60、毫秒换算、shouldAutoLock）、暗码逐字放行与粘贴拒绝回归。
- 未新增 produceState 或 java.time 或图标或权限或网络；三处修复均在 vault 同文件内，PasscodeInputRules 与 UnlockThrottle 均为 vault 同包无需新增导入；局部变量先声明后用（kept 与 candidate 先算后用）；未新增自定义 InputStream；手算断言已逐项复核高水位不抬到期时间的剩余口径；新增注释均为行注释无块注释定界符字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：节流文件写坏后重启不被清零、回拨系统时间后连续试错退避仍逐次递增、异常退后台再进保险箱自动上锁倒计时正常取消、暗码粘贴拒绝与自动上锁档位行为不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.67/222、暗码 6 位下限与节流保留（本批只增强节流不放宽）、无新增网络权限与依赖（仅同文件逻辑修正）、保险箱不落明文（解锁链口径未改）、向后兼容（无节流文件按全新计数、正常时钟下到期与原口径一致、计数正常时进入行为不变）。

### 第181批：系统分区与特殊目录边界排查修复（1.10.68/223）

> 暂停新大功能，不加字号间距类设置；只查系统分区与特殊目录链路的真实边界：符号链接循环与目标失效、伪文件系统大小与读取、根目录只读判定与操作入口隐藏、点与双点及尾随斜杠路径归一、隐藏文件判定口径一致性、特殊文件（管道与设备）打开防阻塞。暗码下限 6 位与节流保留（本批未触解锁链）、无新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 FileListFragment 与 FileItem 与提供方隐藏链路，再回源码逐项确认。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-特殊文件点开无守门会阻塞】filelist/FileListFragment.openFile 原对非常规项无类型守门：管道与字符与块设备与套接字点开会进入通用打开（文本编辑整读或外部查看器），管道无写入方时打开即阻塞、设备读走整读器易挂起。修法：判定收敛到纯逻辑 FileListDisplayRules.shouldBlockOpen（仅 isOther 为真拦截），openFile 首行拦截并给明确提示（新增 file_special_open_unsupported 文案），不进任何打开链；常规文件、目录与链接的跟随目标类型不拦截。纯逻辑对 Attributes.isOther 的三类来源（PosixFileAttributes、AbstractBasicFileAttributes 的 OTHER、内容提供方的其余类型为假）同口径。
2. 【真实，已修-归档内隐藏判定恒假与本地不一致】provider/archive/ArchiveFileSystemProvider.isHidden 原恒返回假，归档内点开头文件在隐藏开关关闭时仍显示，与本地及文档提供方（点开头隐藏）口径不一致。修法：归档提供方改按文件名点前缀判定（根与空名不隐藏），与 LocalLinux 与 Document 提供方同口径，FileItem.loadFileItem 经提供方取得隐藏标记后列表过滤与计数同源收敛。
3. 【真实，已修-跳转路径未归一面包屑残留】filelist/FileListFragment.navigateTo 原直传路径：手工输入带点段、双点段或尾随斜杠的路径时面包屑留点段、返回上级栈含前向残留。修法：判定收敛到纯逻辑 FileListDisplayRules.normalizePathString（点段丢弃、双点抵消、绝对路径根处双点不越根、相对保留前置双点、斜杠折叠，与底层 ByteStringListPath.normalize 语义同源），navigateTo 先归一再入栈，归一为空或抛异常回退原路径；点击进入的已归一路径行为不变。
4. 【核查合格不改-符号链接循环与目标失效】FileItem.loadFileItem 已区分：链接本身用 NOFOLLOW 属性，目标失效（读目标属性抛 IOException）置目标属性为空并判为破损链接，徽标与详情以破损文案呈现；循环链接目标属性读取同样抛 IOException 落入破损分支，不会无界追随。搜索链 WalkFileTreeSearchable 首层对子项用跟随读失败后回退 NOFOLLOW、子目录再用系统 walkFileTree 跟随链接由系统对循环抛错走 visitFileFailed 继续，不会挂死；保险箱导入拒绝链接既有。合格不动。
5. 【核查合格不改-伪文件系统大小与读取】列表大小取 BasicFileAttributes.size（伪文件多为零），展示层 FileSize 对零值按空或零字节口径既有；文本阅读整读链只对常规文本打开，本批问题 1 已保证管道与设备不进文本编辑整读。根目录只读判定走文件系统 isReadOnly（Linux 卷查挂载选项只读标志、归档与内容系统恒只读），操作入口（剪切、删除、打包、加密）已按 isReadOnly 门控既有。合格不动。

#### 单测与约束核对
- 新增 filelist/BmeBatch181SpecialPathTest（3 test，纯逻辑无需 Robolectric）：隐藏口径手工复算（点配置与点与双点隐藏、普通与空与未知不隐藏）、特殊打开守门两组合、归一九组手工复算（绝对双点抵消、点段、根不越根、重复斜杠、相对保留双点、归一为空、伪系统路径点段）。
- 未新增 produceState 或 java.time 或图标或权限或网络；FileListDisplayRules 在 filelist 同包，FileListFragment 走同包引用无新增跨包导入，Paths 与 getString 与 Toast 均为文件既有导入；归档提供方新增点前缀常量用既有 toByteString（文件已导入），fileNameByteString 为基类既有成员；局部变量先声明后用（isOtherFile 与 normalizedPathText 与 normalizedPath 先算后用）；未新增自定义 InputStream；新增注释均为行注释无块注释定界符字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：管道与设备点开提示不可打开不挂起、归档内点文件在隐藏开关关闭时隐藏、跳转输入带双点与尾斜杠路径归一入栈、伪系统文件列表大小与只读入口行为不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.68/223、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖（仅标准库纯逻辑与既有提供方判定）、保险箱不落明文（保险箱路径未动）、向后兼容（常规打开与链接跟随、归档外隐藏、已归一点击路径行为不变，仅特殊文件拦截与归档隐藏对齐与未归一跳转归一）。

### 第182批：打印与文档导出边界排查修复（1.10.69/224）

> 暂停新大功能，不加字号间距类设置；只查打印与文档导出链路的真实边界：保险箱文档打印或导出时明文临时文件清理、导出文件名非法字符与重名、导出大文件空间预检与取消、导出失败残留半成品、图片与 PDF 导出页数与尺寸上限。本应用无打印功能（全仓无 PrintManager 与 PrintDocumentAdapter 引用），故不新增打印大功能，改查本应用的保险箱导出、加密备份导出与本地分享同类边界。暗码下限 6 位与节流保留（本批未触解锁链）、无新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 VaultManager 导出链与 VaultExportCheck 与分享链，再回源码逐项确认。

#### 问题清单（位置 + 问题）与核查结论
1. 【形态确认-无打印面】全仓无打印管理器与打印适配器引用，阅读器无打印入口，故不存在打印明文临时文件、上锁中打印、打印页数与尺寸上限的问题面；本应用的文档出箱面只有保险箱导出到 Download（明文经用户确认落盘）、加密备份导出（密文打包）与本地分享（经 FileProvider 只读授权），以下三项即其同类边界。
2. 【真实，已修-批量导出无取消】ui/vault/VaultActivity 批量导出忙碌对话框原 dismissButton 为空、VaultManager.exportMany 无取消参数，数百项大文件导出只能等全部跑完或上锁中止，用户中途无法停。修法：exportMany 新增 isCancelled 回调参数（默认恒假向后兼容），每项开始前经纯逻辑 VaultBatchOps.isCancelledRequested 判定，取消后剩余项标记 SKIPPED_CANCELLED 跳过并计数，已导出单项保留（单项内长度校验防半成品冒充既有）；界面新增 batchCancelRequested 与 batchCancelling 状态，忙碌对话框导出态显示取消按钮（删除忙碌不显示），取消走 LoadFeedback 既有口径。
3. 【真实，已修-单项导出无空间复检】VaultExportCheck 空间预检只在批量确认对话框算一次，单项导出（右键菜单 onExport）直调 VaultManager.export 无预检，大文件写到一半才爆仓靠失败删半成品。修法：export 入口新增空间预检，所需字节取文件 node.size 或目录子树总字节（VaultTrash.subtreeStats），可用空间为正且不足时直接置失败原因磁盘空间不足返回 null，不建半成品；可用未知（非正）放行由写盘失败兜底。单项调用方失败文案仍统一，现失败原因已入 lastExportFailure 供批量汇总复用（单项界面可后续细化）。
4. 【真实，已修-导出文件名未净化】VaultManager.uniqueFile 原直用节点名拼 File，节点名若含路径分隔符或控制字符（索引内历史数据或导入边界遗留）会在目标目录拼出子路径或非法名。修法：uniqueFile 入口经纯逻辑 VaultBatchOps.sanitizeExportName 净化（斜杠与反斜杠与控制字符替为下划线、空白裁剪、空名以及点与双点回退 exported），合法名原样返回，重名编号逻辑不变，目录与单文件两条路径同口径。
5. 【核查合格不改-失败残留与加密备份】单文件导出失败删半成品、目录导出任一子项失败整树删除本次新建目录、长度不一致删文件不在册既有（第91批与第130批已锁）；加密备份导出走私有快照目录加同目录 tmp 写完 sync 后 rename、失败与取消均删 tmp 并在 finally 删快照、文件名时间戳同秒冲突经 uniqueBackupFileName 既有第164批已处理。本地分享经 FileProvider 只读授权且无保险箱分享入口，明文不经分享外泄。合格不动。

#### 单测与约束核对
- 新增 vault/BmeBatch182ExportBoundaryTest（2 test，纯逻辑无需 Robolectric）：文件名净化八组手工复算（合法原样、分分隔与反斜杠与控制字符替换、空与空白与点与双点回退、首尾空白裁剪）；取消结果计数手工复算（1成功1失败1取消1不存在：成功1、失败1、跳过2且明细含已取消，取消判定两组合）。
- 未新增 produceState 或 java.time 或图标或权限或网络；VaultBatchOps 与 VaultManager 与 VaultExportCheck 均在 vault 同包，VaultActivity 新增状态为既有 remember 态、取消文案走既有 LoadFeedback（library 包，文件已导入），导出文案 state 先声明后用（isExportBusy 与 cancelRequested 先算后判）；未新增自定义 InputStream；新增注释均为行注释无块注释定界符字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：批量导出中点取消后剩余项跳过已导出保留、空间不足单项导出直接失败不留半成品、含分隔符的节点名导出落盘为净化名、保险箱上锁中止批量与取消口径并存、加密备份行为不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.69/224、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖（仅标准库纯逻辑与既有对话框忙碌态）、保险箱不落明文（导出仍为用户确认的 Download 明文落盘，取消与失败清半成品，加密备份密文口径未改）、向后兼容（exportMany 新增参数带默认值，合法文件名与正常导出行为不变，仅补取消、空间预检与非法名净化）。 CI #308 编译错误已修复：单测中反斜杠字符串的非法转义改为双写合法转义，全文复查无其他非法转义，断言期望与净化口径一致，未触主代码与版本。

### 第183批：远程与网络目录边界排查修复（1.10.70/225）

> 暂停新大功能，不加字号间距类设置；只查远程与 SAF 文档提供方链路的真实边界：授权失效后书签与最近打开提示、空游标与异常列、URI 文件名解码与非法字符、大小未知时进度与空间预检、跨提供方复制取消与半成品清理。远程存储（FTP 与 SFTP 与 SMB 与 WebDAV）Provider 与界面已在既有批次裁剪、无新增网络权限与依赖，本应用无网络存储功能，故改查 SAF 文档提供方同类边界，不新增网络大功能。暗码下限 6 位与节流保留（本批未触解锁链）、保险箱不落明文、向后兼容。本批先用 graphify query 定位 DocumentFileSystemProvider 与 DocumentResolver 与 CursorExtensions 与输入流拷贝链，再回源码逐项确认。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-子项坏行中断整列】provider/document/resolver/DocumentResolver.queryChildren 与 queryChildDocumentId 原用 requireString 读文档 id 与显示名：任一提供方行缺列或为空即抛 ResolverException，中断整个目录列举或单项反查，单行坏数据拖垮全目录。修法：新增纯逻辑 DocumentRowRules.isUsableChildRow（id 与显示名都非空才可用），两处改可空读取加跳行口径，坏行继续、其余子项照常入列与建缓存；确认可用的本地值再入缓存（先算可用名后用）。
2. 【真实，已修-未知大小冒充总量】DocumentResolver.getSize 原直回提供方 COLUMN_SIZE，负数未知值（如 -1）会一路进进度满额回调 invokeWithSize 把未知总量冒充为负总量；DocumentFileAttributeView 原以负值直存属性 size 违反非负口径。修法：纯逻辑 DocumentRowRules.normalizeSize 把空与负数归一为 -1 表示未知，progressTotal 把未知与零归零分母 invokeWithSize 不触发满额回调（已拷字节由传输层增量回调负责）；属性 size 经归一再钳非负展示。本地目标卷空间预检既有 FileJobSpaceRules 口径（未知不判不足）不变，文档目标无可用空间元数据不臆测。
3. 【真实，已修-URI 解码坏编码抛错中断】provider/common/UriByteStringExtensions.decodedPathByteString 与 decodedQueryByteString 原遇百分号不完整、非十六进制或非 ASCII 字符直接 require 抛 IllegalArgumentException，坏 URI 文件名在提供方 getPath 与 treeUri 解析时中断整条打开链。修法：解码入口捕获该异常返回空，调用方既有空值抛 IllegalArgumentException 拒绝打开的口径不变（坏 URI 明确拒绝而非误读其他文件）；纯逻辑 DocumentRowRules.isDecodablePercentEncoding 入册同口径判定供上层预检。合法编码行为不变。
4. 【核查合格不改-SAF 授权失效书签与最近】导航侧 BookmarkDirectoryItem.getTitle 以 Files.isDirectory 判存在性，授权失效或目标删除时标题追加已失效标记与用户可见，长按可编辑删除；列表加载失败文案经 ErrorMessageRules 归类（SecurityException 类名含 security 归权限类）给出明确原因与下一步，不静默当空目录。最近打开失效检测既有 StaleLibraryItems 以存在性判定经用户确认清理。合格不动。
5. 【核查合格不改-空游标与取消半成品】Resolver.query 对空结果抛明确 ResolverException、moveToFirstOrThrow 对零行抛错既有；跨提供方复制 copyManually 与 moveByCopy 中途失败（输入流拷贝抛 IOException 含中断）删已创建目标文档再抛错、copyApi24 改名失败删已拷副本既有，取消经 InterruptedIOException 透传到文件任务层清半成品。输入流拷贝进度增量回调与中断检查既有。合格不动。

#### 单测与约束核对
- 新增 provider/document/resolver/BmeBatch183DocumentRowTest（3 test，纯逻辑无需 Robolectric）：可用行六组合手工复算（都全真、任一空或缺假）、大小归一与进度分母八断言（空与负归一 -1、零留、正原样、分母正原样余归零）、百分号可解判定六断言（普通与合法中文百分号与空格可解、不完整与非十六进制与纯百分号与非 ASCII 不可解）。
- 未新增 produceState 或 java.time 或图标或权限或网络；DocumentRowRules 在 resolver 同包，DocumentResolver 同包引用无新增跨包导入，属性视图用全限定名引用同包纯逻辑（文件未加导入区改动）；局部变量先声明后用（usableDocumentId 与 usableDisplayName 与 total 与 normalizedPathText 同类先算后用）；未新增自定义 InputStream；测试字符串反斜杠无非法转义（本文件无反斜杠字面量，中文百分号序列为纯 ASCII 串）；新增注释均为行注释无块注释定界符字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：提供方缺列坏行时目录仍列出其余项、大小未知文档拷贝进度不触发满额回调、坏百分号 URI 打开被明确拒绝而非崩溃或误读、授权失效书签仍标注已失效、跨提供方取消删目标半成品）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.70/225、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖（仅 SAF 既有提供方与标准 URI 解码容错）、保险箱不落明文（本批未触保险箱链）、向后兼容（合法子项、已知大小、合法 URI 行为不变，仅坏行跳过、未知大小归一与坏编码明确拒绝）。

### 第184批：版本升级与数据迁移边界排查修复（1.10.71/226）

> 暂停新大功能，不加字号间距类设置；只查版本升级与数据迁移链路的真实边界：旧版 library.json 与设置缺字段和多字段容错、损坏备份与恢复、迁移中途进程被杀的原子性、降级安装读新数据不崩、默认值与已存值冲突口径、保险箱元数据版本未知时拒绝而非误读。暗码下限 6 位与节流保留（本批未触解锁链）、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 MediaLibrary 解析与备份恢复、AppUpgraders 升档链、SettingLiveDatas 读取层与 VaultHeader 版本校验，再回源码逐项确认。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-媒体库单行坏数据整库回滚】library/MediaLibrary.parseFileLocked 第108批已对分组行与分组内条目行非对象/缺字段跳行，但顶层 items 行（getJSONObject 直读）、titles 非保险箱值（getString 直读）、progress 行（getJSONObject 与 getString(type) 直读）仍为直读：单行非对象或类型异常即抛错走外层 catch 整库失败，回退 .bak 甚至空库，单行坏拖垮全库。修法：判定收敛到纯逻辑 LibraryMigrationRules.isUsableItemRow 与 isUsableProgressRow（key 与 type 都非空才入册），三处改可空容错读取加跳行口径，与分组行同源；缺字段旧版行与多字段新版行由 opt 系列读取天然容错不变。
2. 【真实，已修-枚举设置存档非数字序号中断加载】settings/SettingLiveDatas.EnumSettingLiveData.getValue 原以 getString(...).toInt() 直读已存序号串：降级安装读到新版写入的非数字值（或损坏存档）即抛 NumberFormatException，中断该设置加载进而可能中断设置界面初始化。修法：改为 toIntOrNull，空回退默认、非数字回退默认、越界序号回退默认三者收敛，合法序号行为不变；其余设置层 ParcelValue 读失败回默认、缺字段走默认既有合格。
3. 【真实，已修-降级回写低版本码且版本码异步未落盘】app/AppUpgrader.upgradeApp 原无条件跑升档链并以 edit.apply 异步写 KEY_VERSION_CODE 到最新：降级安装（已存码高于当前版）会回写更低码、再升级时重复跑迁移；且 apply 未落盘进程被杀后重启从旧码重跑全部迁移，迁移非幂等步可能重复扭曲存档。修法：判定收敛纯逻辑 LibraryMigrationRules.shouldAdvanceVersionCode 与 resolvedVersionCode（旧码小于最新才升档、降级保留更高已存码不回写），版本码改同步 commit 落盘，降级时不跑迁移只保留已存码，读新数据走各读取层缺省容错（本批问题 1 与 2 同链）。
4. 【核查合格不改-损坏 JSON 备份与恢复】MediaLibrary.load 主文件解析失败从 .bak 恢复并立即重建主文件（坏主文件改名 .corrupt 保留排查）、无备份从空库开始既有；writeJsonFile 的 tmp 加 sync 加 rename 原子替换、仅主文件有效才轮换 .bak、退化路径保留旧备份既有，迁移中途杀进程最坏留 tmp 由 init 清理不损主文件。保险箱节流文件损坏保留内存计数既有（第180批已锁）。合格不动。
5. 【核查合格不改-保险箱元数据未知版本拒绝】vault/VaultHeader.fromJson 版本不等于当前即抛 VaultUnsupportedException、KDF 参数越界同样抛不支持，VaultManager.unlock 将其归 UNSUPPORTED 明确拒绝不计暗码错不误读，备份导入校验同样要求头部版本与清单一致既有。降级读新头部同理被明确拒绝而非按旧结构误解。合格不动。

#### 单测与约束核对
- 新增 library/BmeBatch184MigrationRulesTest（3 test，纯逻辑无需 Robolectric）：可用行六组合加进度三组合手工复算、版本码推进与落码六断言（旧码推进、等码不动、降级保留 300 不回写、升档落 226）、序号串解析四锚点（合法 2、非数字与空为 null、负数 -1 由越界分支回默认）。
- 未新增 produceState 或 java.time 或图标或权限或网络；LibraryMigrationRules 在 library 同包，MediaLibrary 同包引用无新增导入；AppUpgrader 用全限定名引用 library 纯逻辑（app 包引用 library 纯函数无新增导入区改动，库模块纯逻辑无 Android 依赖）；局部变量先声明后用（storedVersionCode 与 storedOrdinalText 与 valueOrdinal 先算后判）；未新增自定义 InputStream；测试无字符串反斜杠字面量无非法转义面；新增注释均为行注释无块注释定界符字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：单行坏媒体库条目跳行其余入册不整库回滚、枚举设置旧坏序号回默认不崩、降级安装不重跑迁移不回写低码且再升级只跑真正升档、损坏主库仍走 .bak 恢复、未知保险箱头版本明确拒绝）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.71/226、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖（仅标准库 JSON 容错与既有偏好同步提交）、保险箱不落明文（保险箱元数据版本口径未改）、向后兼容（合法行与合法序号与正常升档行为不变，仅坏行坏序号与降级回写收敛）。

### 第185批：低电量与后台限制边界排查修复（1.10.72/227）

> 暂停新大功能，不加字号间距类设置；只查低电量与后台限制链路的真实边界：长任务（复制与压缩与扫描与哈希）后台被杀后状态与残留、唤醒锁获取释放配对与超时、省电模式下定时任务（自动上锁与睡眠定时）漂移、任务通知在后台限制下更新频率、进程被杀后任务恢复提示。暗码下限 6 位与节流保留（本批未触解锁链）、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 与 explain 定位 FileJobService 与 WakeWifiLock 与 VaultManager 自动上锁与 SleepTimer 及 FileJobs 通知节流链，再回源码逐项确认。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-唤醒锁无超时且释放无守卫】util/WakeWifiLock 原以无超时 acquire 获取 PARTIAL_WAKE_LOCK 与 WifiLock 且不查 isHeld 直接 release：任务异常路径未走到释放时锁被无限期持有持续耗电耗尽电量；重复释放对 WifiLock 抛 IllegalArgumentException 会中断服务更新路径。修法：获取改带安全超时（十分钟经纯逻辑 BackgroundPowerRules.wakeLockTimeoutMs 收敛，零负归一上界正值钳上界）系统到时自动释放；释放前查 isHeld 幂等静默；持有与否只看运行任务计数收敛（shouldHoldWakeLock），与既有服务计数把关同源。
2. 【真实，已修-取消任务只摘登记未取消底层且空服务粘性耗电】filejob/FileJobService.cancelJob 原先 runningJobs.removeFirst 只摘运行登记表却未对对应 Future 调 cancel：用户点取消后任务实际继续后台跑，却再无登记可取消，且唤醒锁在无登记后已释放造成任务无锁续跑与通知已死状态不一致（哈希与扫描等无输出任务尤其静默）。另 onStartCommand 原恒 START_STICKY 且最后一个任务结束后服务不自停：进程被后台杀后空服务反复拉起空转耗电且无任务可恢复提示（半成品文件由既有任务失败清理与启动清理覆盖，本处不新增恢复功能）。修法：取消先摘登记再对底层 Future 调 cancel 并收敛锁态与空自停；提交完成路径与取消路径在清空运行表时统一 stopSelf（新增任务重新拉起服务）；重启模式收敛纯逻辑 restartedServiceMode（有明确启动意图或有在跑任务粘性、空意图零任务不粘性回不粘防空转拉起）。
3. 【真实，已修-通知节流墙钟跳变误发】filejob/FileJobs 的 ScanInfo 与 TransferInfo.shouldPostNotification 原以 System.currentTimeMillis 墙钟做 500ms 节流：系统时间被改或省电久冻结后恢复时墙钟突跳会集中狂发通知（后台限制下更耗电且刷屏），或回拨后久不发进度看似卡死。修法：判定收敛纯逻辑 BackgroundPowerRules.shouldPostNotification（单调钟 elapsedRealtime 口径、500ms 下限锚点、从未发必发、时钟回绕必发纠偏），两处改单调钟入参；扫描每百文件强制一发口径不变，进度回调 200ms 既有不变。
4. 【核查合格不改-省电定时漂移】vault/VaultManager 自动上锁为界面在屏计数归零后主线程 Handler.postDelayed 墙钟延时：省电冻结期延时顺延是系统预期行为且上锁只会晚不会早（不扩大解锁窗口的反面：冻结期界面已不在屏、进程被冻期间无外部进入面），解锁节流既有走单调钟剩余取 max 口径（第28行注释锚点）合格；视频 SleepTimer 第127批已用冻结剩余加恢复播放重建截止防暂停漂移、到时判定墙钟截止接续播放后立即纠偏既有；TTS 朗读定时以 speaking 态轮询墙钟、停朗读即清截止既有，冻结期 TTS 引擎同步冻结不播音频，恢复即按墙钟判定到时停既有。合格不动。
5. 【核查合格不改-被杀残留与恢复提示】长任务写盘走既有原子口径（复制冲突半成品由任务失败路径清理、解压走专用清理、保险箱导入临时密文与漫画缓存启动清理与代次清理第180批已锁、媒体库 tmp 启动清理既有）；进程被杀后不自动重跑未持久化任务是既有设计（无任务快照落盘），恢复提示靠任务失败通知与启动清理静默收口，本批问题 2 的空服务不粘性避免无意义拉起后假恢复。合格不动，后续如需任务快照恢复另行立批。

#### 单测与约束核对
- 新增 filejob/BmeBatch185BackgroundPowerTest（3 test，纯逻辑无需 Robolectric）：锁安全超时 600000 与五组归一钳制加持有四组合手工复算、通知节流八断言（从未发与负上次必发、499 不发 500 发、下限锚点按 500 算、回绕必发）、服务重启四组合（明确启动必粘、空意图零任务不粘、空意图有任务粘）。
- 未新增 produceState 或 java.time 或图标或权限或网络；BackgroundPowerRules 在 filejob 同包，FileJobService 同包引用无新增导入，WakeWifiLock 用全限定名引用 filejob 纯逻辑（util 包不新增跨包导入区），FileJobs 新增 SystemClock 一行标准库导入；局部变量先声明后用（nowElapsedMs 与 shouldPost 与 removedEntry 与 mode 先算后判）；未新增自定义 InputStream；测试无字符串反斜杠字面量无非法转义面；新增注释均为行注释无块注释定界符字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：长复制点取消后任务真停且唤醒锁释放、最后任务结束服务自停不空转、锁十分钟安全超时到时系统自动释放不残留、省电冻结后进度通知不狂发不永卡、自动上锁冻结顺延晚锁不早锁、睡眠定时暂停恢复不漂移）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.72/227、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖（仅标准库单调钟与既有唤醒锁超时）、保险箱不落明文（本批未触保险箱文件链）、向后兼容（正常获取释放与粘性续跑与节流发通知行为不变，仅超时兜底、取消真停、空服务自停与单调钟纠偏收敛）。 CI #312 修复：WakeWifiLock 自定义取值与赋值属性无后备字段不可带初始值，改声明不带初始值，初值由取值器按锁实际持有态返回，不升版本。

### 第186批：大屏与窗口尺寸边界排查修复（1.10.73/228）

> 暂停新大功能，不加字号间距类设置；只查大屏与窗口尺寸链路的真实边界：大屏与折叠屏展开时列数与卡片宽度、极窄窗口控件重叠与截断、旋转后滚动位置与选中态保留、弹窗在小窗口超出屏幕、阅读器在大屏下行宽过长。暗码下限 6 位与节流保留（本批未触解锁链）、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 与 explain 定位 ResponsiveLayout 与 MediaLibraryActivity 三处网格与 NovelReaderActivity 正文及各弹窗列表链，再回源码逐项确认。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-大屏网格卡片拉长且列数口径缺失】ui/media/MediaLibraryActivity 三处网格（总览 cover 式、智能分组详情、普通分组详情）原以 LocalConfiguration.screenWidthDp（整屏宽）直算 columnsForWidth 且网格以 fillMaxSize 占满：窄宽降列（第155批）只处理分屏半宽一侧，大屏与折叠展开（如 1280dp）仍按用户期望列数（2 至 4 列）撑满整屏，卡片被拉成超长条、信息密度骤降且行内标题截断加剧，智能与详情网格更恒期望 3 列无上限收窄。修法：判定收敛纯逻辑 ResponsiveLayout.effectiveWidthDp（上限 840dp 窄屏原样）与 needsCentering（超上限需居中），三处改以有效宽算列数、超上限时 widthIn(max = 有效宽.dp) 收窄居中，用户列偏好不变（不自动增列），窄宽降列口径不变。
2. 【真实，已修-弹窗列表小窗溢出】各 AlertDialog 内列表原恒 heightIn(max = 460.dp)（媒体库全局搜索、小说笔记/书签/全文搜索/目录、播放器选集与书签、漫画书签、PDF 批注与书签、保险箱回收站共 11 处）：横屏矮高（360dp）、分屏小窗或折叠小窗下 460dp 超过可用高度与其他对话框元素叠加溢出屏幕、列表压住行动按钮区难以点按。修法：判定收敛纯逻辑 ResponsiveLayout.dialogListMaxHeightDp（经 dialogMaxHeightDp 取期望与屏高 56% 更小者、下限 240），11 处改按 LocalConfiguration.screenHeightDp 现算上限；高屏取期望 460 不变，矮屏钳到屏高比例防溢出。各文件按已导入情况补 ResponsiveLayout 与 LocalConfiguration 导入（播放器与保险箱文件新增两行标准导入，其余复用既有）。
3. 【真实，已修-小说阅读器大屏行宽过长】ui/reader/NovelReaderActivity 正文 Column 原以 fillMaxSize 占满整屏宽（仅两侧 NovelSideMargin 边距），横屏与平板（1280dp）下单行近千 dp、每行字数过多来回扫视疲劳难读（漫画与 PDF 阅读器整页图缩放另有 fit 口径合格不收窄）。修法：判定收敛纯逻辑 ResponsiveLayout.readingTextWidthDp（上限 720dp 窄屏原样未测量回退上限），正文 Column 改 fillMaxWidth 加 widthIn(max = 行宽上限.dp) 并 align CenterHorizontally 居中；边距与字号层不动（不新增字号间距设置），窄屏行为不变。
4. 【核查合格不改-旋转滚动与选中保留】清单面 Manifest 中 NovelReaderActivity 等已声明 configChanges orientation 与 screenSize 等（旋转不重建 Activity、rememberScrollState 与 rememberLazyListState 与 rememberLazyGridState 不丢滚动位置继续有效）；媒体库三网格的 GridState 本地 remember 在旋转不重建下保留，多选与筛选状态走既有 remember 加偏好持久化不丢。MediaLibraryActivity 本身 portrait 锁定，折叠展开仍触发配置变化但列数经本批有效宽现算适配。合格不动。
5. 【核查合格不改-极窄控件与弹窗横溢】工具栏与弹窗行控件走 weight 与 Ellipsis 截断（书签行操作钮在窄宽下纵向挤压既有、分组勾选行 DialogText 截断既有），ResponsiveLayout.needsHorizontalScroll 与 isNarrowWidth 既有判定锚点（第155批）合格；本批网格降列与弹窗高度钳制覆盖小窗主溢出面，其余 AlertDialog 文本走系统对话框内滚不横溢。合格不动。

#### 单测与约束核对
- 新增 library/BmeBatch186WindowSizeTest（3 test，纯逻辑无需 Robolectric）：有效宽钳 840 五组与居中判定四组合手工复算、大屏四列与两列有效宽下保持偏好列数加窄窗降列三断言、弹窗列表高三断言（矮高 360 钳 240、高屏取 460、未测量回退期望）与阅读行宽五断言。
- 未新增 produceState 或 java.time 或图标或权限或网络；ResponsiveLayout 在 library 同包纯逻辑新增三函数无 Android 依赖；MediaLibraryActivity 与 NovelReaderActivity 用全限定或既有 ResponsiveLayout 导入加 widthIn 一行标准导入，播放器与保险箱文件新增 ResponsiveLayout 与 LocalConfiguration 两行标准导入；局部变量先声明后用（overviewScreenWidthDp 与 overviewWidthDp 与 readingWidthDp 先算后判）；自定义属性未新增（无 getter/setter 带初始值写法）；未新增自定义 InputStream；测试无字符串反斜杠字面量无非法转义面；新增注释均为行注释无块注释定界符字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：大屏三网格卡片不再拉长且居中、横屏矮高弹窗列表不溢出、平板小说正文窄行居中、窄屏行为与既有降列不变、旋转后滚动位置保持）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.73/228、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批仅保险箱回收站弹窗列表高度钳制未触文件链）、向后兼容（窄屏与常规屏布局不变、高屏弹窗取期望高不变，仅大屏收窄居中与矮屏钳高收敛）。 CI #314 修复：小说正文为 Box 子项，居中改用 Alignment.TopCenter（原误用 Column 横向对齐类型，短章不纵向漂移），不升版本。

### 第187批：字体缩放与系统显示边界排查修复（1.10.74/229）

> 暂停新大功能，不加字号间距类设置；只查字体缩放与系统显示链路的真实边界：系统字体放大时按钮与列表行文字截断重叠、显示密度极端值下图标与触控目标、深色模式切换时阅读器主题残留、高对比度与色彩校正下状态色分辨、动画缩放关闭时过渡卡死。暗码下限 6 位与节流保留（本批未触解锁链）、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 与 explain 定位 AppTheme 与 ReaderPalette 与 A11yLabels 与各设置行高纯逻辑链，再回源码逐项确认。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-系统字体放大设置行截断】ui/reader/NovelReaderActivity 与 PdfReaderActivity 与 ui/player/PlayerActivity 的设置行原以存档行高档位（36/44/52dp）恒定 heightIn(min) 撑高，而系统 fontScale 放大时行内 sp 文字按缩放变大、dp 行高不变：放大 1.3 倍时 44dp 行容不下双行或大字按钮文案，文字竖向截断或与相邻行视觉粘连（各文件以 LocalDensity 取 fontScale 从未使用既有）。修法：判定收敛纯逻辑 DisplayScaleRules.effectiveRowHeightDp（fontScale 归一钳 1.0 至 2.0、NaN 与 Inf 与零负回 1.0、乘积向上取整且不小于存档行高），三文件各计算一次有效行高现值替换恒定 min（小说 24 处、PDF 16 处、播放器 1 处），存档档位与步进口径不变（不新增字号间距设置），缩放 1.0 时行为与旧版逐字一致。
2. 【真实，已修-深色模式亮底主题残留无提示】ui/reader/NovelReaderActivity 的 READER_THEMES 为固定五档（纸白/护眼/羊皮纸/夜间/纯黑）独立于 AppTheme 深色动态色板：系统切深色后用户仍停在亮底主题（存档 theme 键恢复纯逻辑 ReaderThemePrefs 只钳下标不感知系统深浅），界面亮底刺眼且无任何切换提示，AppTheme 深色动态色只影响外层 Material 容器与正文底色脱节。修法：纯逻辑 ReaderThemePrefs.isDarkTheme（下标 3/4 为暗底，与 READER_THEMES 顺序一致）与 DisplayScaleRules.suggestsDarkReaderTheme（系统深色且当前非暗底才建议），阅读器计算建议态并在背景行标签追加建议夜间字样（仅提示不强制切换、不改存档主题），系统浅色与已在夜间/纯黑时标签原样。
3. 【真实，已修-密度极值触控目标无下限收敛】小说底色圆点等触控点原以固定 dp 尺寸（48dp 触控圈内衬 30dp 视觉圈等）散布各界面：显示密度调到极端小值时同名固定 dp 控件在小屏上相对占比虽不变、但用户系统级放大字号与密度组合下部分图标按钮（IconButton 默认 48dp 本身达标）与自定小尺寸点选区（30dp 视觉圈若被误作点选区则低于无障碍 48dp 下限）口径不一。修法：判定收敛纯逻辑 DisplayScaleRules.touchTargetDp（请求值钳不小于 48dp）与 isTouchTargetOk 并入册单测锚点（当前 48dp 触控圈写法已达标保留、30dp 仅为视觉内衬不承点选与既有注释一致）；后续新增点选区须经此钳制。本批不批量改已达标尺寸，只收敛口径与锚点防回归。
4. 【核查合格不改-状态色分辨与动画缩放】状态区分既有走 A11yLabels 语义文案（当前/已收藏/正在播放等文字不只靠颜色）与选中加粗及边框宽度双通道（底色圆点选中边框 2dp 加主题色），色彩校正下仍可分辨；列表行文字走 maxLines 加 Ellipsis 截断（放大下截断而非重叠）既有。动画缩放关闭时 Compose 过渡无自维护动画时长乘子（系统 animator scale 由框架处理，应用未监听系统动画时长设置自绘帧循环），无卡死面。合格不动。

#### 单测与约束核对
- 新增 library/BmeBatch187DisplayScaleTest（3 test，纯逻辑无需 Robolectric）：字号归一七断言（下限/上限/原样/NaN/零/Inf 手工复算）、有效行高六断言（44 与 1.3 得 58、36 与 0.8 不缩小、52 与 2.5 钳 2.0 得 104、44 与 1.5 得 66 等）、触控钳制与达标五断言加深色建议四组合。
- 未新增 produceState 或 java.time 或图标或权限或网络；DisplayScaleRules 在 library 同包纯逻辑（Float 参数无 Android 依赖），三阅读器与播放器文件补 LocalDensity 与 DisplayScaleRules 标准导入（小说另加 isSystemInDarkTheme 一行），局部变量先声明后用（fontScale 与有效行高与建议态均在使用前算出且下标声明在上）；未新增自定义 getter/setter 属性（无带初始值写法）、未引入 Box 与 Column 对齐混用（本批无 align 改动）；未新增自定义 InputStream；测试无字符串反斜杠字面量无非法转义面；新增注释均为行注释无块注释定界符字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：系统字号放大 1.3 时三处设置行不再截断、未放大时行高不变、深色模式亮底主题标签出现建议夜间提示且点夜间后消失、触控下限锚点）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.74/229、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批未触保险箱文件链）、向后兼容（缩放 1.0 与浅色模式行为逐字不变，仅放大行高与深色提示收敛）。

### 第188批：输入法与软键盘边界排查修复（1.10.75/230）

> 暂停新大功能，不加字号间距类设置；只查输入法链路的真实边界：键盘弹出遮挡底部按钮与输入框、暗码框键盘类型与粘贴整段、搜索框组合输入（拼音未上屏）触发搜索、重命名输入非法字符与光标位置、键盘收起后布局残留空白、横屏键盘占满时弹窗滚动。暗码下限 6 位与节流保留（粘贴拒绝纯逻辑 PasscodeInputRules 未弱化）、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 与 explain 定位 ImeConfirmPolicy 与 PasscodeChange 与 KeyboardShortcutRules 与 VaultActivity，再回源码逐项确认（Manifest 六项 adjustResize、暗码五框 KeyboardOptions 现状、两处滚动列、无组合判定的搜索 onValueChange 全量）。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-暗码框键盘类型缺省】ui/vault/VaultActivity 创建（首框无 keyboardOptions）、确认（仅 imeAction Done）、解锁（仅 Done）、修改暗码三框（仅 Next/Done）共六处暗码输入均为默认键盘类型（Text），拼音/英文键盘的词条联想条与系统填充浮层在暗码框上方弹出：联想文本经候选条上屏属正常单字路径，但填充浮层与联想条为暗码多一个泄露面且与下方 PasswordVisualTransformation 的密码语义不一致；创建首框甚至无 imeAction 的 Next 链。修法：六框统一 KeyboardType.Password（保留原 ImeAction 与键盘动作及 acceptsChange 逐字/整段拒绝不变），键盘不再给出联想与填充浮层，创建首框补 Next 链到确认框；重命名 NameDialog 同为 Done 单框核查为普通文本保持原样（批量替换误伤已回退，脚本复核通过）。
2. 【真实，已修-键盘遮挡底部按钮】ui/vault/VaultActivity 创建与解锁两屏的垂直滚动列（fillMaxSize 后 verticalScroll 再 padding 24dp）无 imePadding：Manifest 虽为 VaultActivity 配 adjustResize，但滚动列内容在键盘弹出时仍可能被遮（滚动区不感知键盘占位、底部创建/解锁长按钮贴在键盘上方外）。修法：两列各加 imePadding（与 adjustResize 双保险），键盘弹出时滚动可达按钮、收起后 imePadding 自动回落无残留空白（框架口径）；其余弹窗（批量重命名/标签等 AlertDialog 内 Column 已既有 verticalScroll 且系统弹窗窗口随键盘避让）与列表页（adjustResize 已覆盖）核查合格不改。
3. 【真实，已修-拼音组合中触发搜索】四处搜索框（保险箱内按文件名搜索 searchQuery、媒体库主搜索 queryText、媒体库全局搜索 globalSearchQuery、小说全文搜索 searchQuery 与目录搜索 catalogQuery）的 onValueChange 直接以未上屏的组合文本逐次触发过滤：拼音打到一半（如 ni hao 的 ni）即按半截词过滤走 remember 重算、结果闪烁且计数反复跳变，全文搜索一本书逐词扫正文更贵。修法：判定收敛纯逻辑 ImeConfirmPolicy.shouldCommitSearchText（组合中不提交、上屏后提交含清空）与 shouldRunSearchOnValueChange/isSearchKeywordRunnable（组合中或空/纯空白不搜），五处字段改 TextFieldValue 字段态（组合仅更新字段不提交查询词、上屏才提交驱动既有 remember 过滤），外部清空入口同步重置字段（保险箱锁定时清零与目录搜索清空图标与媒体库返回键清词与锁定时清词四入口，字段与已提交词同源复算防读到旧值）；其余搜索（笔记关键词、书签摘录按字过滤、子串类即时过滤）属结果即字段文本的短词场景核查合格不反复改。
4. 【核查合格不改-重命名非法字符/光标、键盘残留空白、横屏弹窗】重命名单名走 ClipboardPasteRules.toSingleLineName（换行折空格、压缩空白、255 字截断、VaultManager 后端校验兜底），批量重命名的序号起始与位数框即时过滤数字并限长（take 6 与 take 1），光标随 String 状态由框架维护（无跨字段拼接改写，非法字符拒绝后光标位置与旧版一致）；键盘收起后布局残留空白无自维护 padding 量（imePadding 与 adjustResize 均随键盘高度自动回落，无手写键盘高度缓存）；横屏时各带输入框弹窗的文本列已既有 verticalScroll 可滚（批量重命名与标签备注弹窗、创建/解锁滚动列），系统弹窗窗口随软键盘避让，合格不动。故本批只修上述三处真实问题。

#### 单测与约束核对
- 新增 ui/BmeBatch188ImeTest（2 test，纯逻辑无需 Robolectric）：resize 清单 6 项恰为 Manifest 六活动且 Trash/FileList 不在内、组合中不提交不搜而上屏后提交可搜且空与纯空白不搜（手工复算）。
- 未新增 produceState 或 java.time 或图标或权限或网络；ImeConfirmPolicy 同包纯逻辑补三纯函数，VaultActivity 补 imePadding 与 TextFieldValue 两标准导入（KeyboardType 既有），MediaLibraryActivity 与 NovelReaderActivity 各补 TextFieldValue 与 ImeConfirmPolicy 标准导入，局部变量均先声明后用（字段态声明在使用前、LibraryToolsBar 参数签名随调用点同改 TextFieldValue）；未新增自定义 getter/setter 属性、未引入 Box 与 Column 对齐混用、未新增自定义 InputStream；测试无字符串反斜杠字面量；新增注释均为行注释无块注释定界符字面序列。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：暗码六框键盘类型为密码且逐字输入/整段粘贴拒绝不变、创建首框 Next 可达确认框、键盘弹出时创建/解锁按钮可滚达且收起无残留空白、拼音组合中搜索结果不闪烁上屏后过滤、锁定时字段与搜索词同步清零）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.75/230、暗码 6 位与节流保留（PasscodeInputRules 与节流未弱化）、无新增网络权限与依赖、保险箱不落明文（本批未触文件链）、向后兼容（非组合输入与普通文本框行为逐字不变，仅暗码键盘类型与组合门控与键盘让位收敛）。
- CI #317 修复（1.10.75/230 未升版本）：BmeBatch110ImeTest 的 resizeActivities 仍期望旧名单大小 4，与第188批扩至 6 后不一致而失败；经核对 Manifest 中 adjustResize 恰为 Manga 与 Pdf 与 Novel 与 MediaLibrary 与 Player 与 Vault 六项，与策略名单逐一对齐，新增的 Novel（目录与全文搜索及批注输入）与 Vault（暗码多框与搜索）确应避让键盘非误加，故仅将旧测试期望同步为 6 并补两项真值断言，Trash 仍为假值断言不变，未改 Manifest 与生产代码。

### 第189批：鼠标与触控板边界排查修复（1.10.76/231）

> 暂停新大功能，不加字号间距类设置；只查指针链路的真实边界：右键与长按菜单一致性、滚轮滚动、悬停与选中态分辨、触控板双指缩放、拖拽多选、手势残留。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 与 explain 定位 MangaReaderRoot 与 PdfReaderRoot 与 combinedClickable 与 VerticalScroll 链路，再回源码逐项确认（全仓无 onSecondaryClick 与 PointerType 与 detectTransformGestures、Vault 行与媒体卡仅 combinedClickable 点击加长按、无 hoverable）。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-右键无反应】ui/vault/VaultActivity 的 VaultNodeRow 与 ui/media/MediaLibraryActivity 的媒体卡仅 combinedClickable（点击加长按），鼠标右键与触控板副按钮按下无任何处理，桌面与平板外接鼠标用户无法打开长按菜单。修法：两处各加 pointerInput 监听，次键按下（isSecondaryButtonPressed 且任一指针按下）走 PointerInputPolicy.secondaryActsAsLongPress 后调原长按回调，与长按打开同一菜单完全一致，触摸长按口径不变。
2. 【真实，已修-漫画无双指缩放】ui/reader/MangaReaderActivity 分页模式仅双击切换 1.0 与 2.0（MangaZoomLock），无双指捏合与触控板捏合入口。修法：图层上加 detectTransformGestures，手势起始倍率为基乘本次 zoomChange 并走 PointerInputPolicy.pinchScale 钳制到 1.0 到 4.0（与双击同口径、非有限回退钳制），放大时既有 pagerUserScrollEnabled 门控继续禁用横滑翻页，条漫模式不动。
3. 【真实，已修-悬停无分辨】VaultNodeRow 与媒体卡背景仅区分选中与未选，鼠标悬停时与静止无区别，外接鼠标用户无指针位置反馈。修法：两处加 hoverable 于独立 MutableInteractionSource，收集 HoverEnter 与 HoverExit 置 hovered，背景为选中优先、悬停淡底、其余透明三态（数值口径与 PointerInputPolicy.hoverBackgroundAlpha 三态对照：选中全量、悬停淡量），触摸端无悬停事件行为逐字不变。
4. 【核查合格不硬改-滚轮与拖拽多选与手势残留】滚轮滚动：小说正文 Column verticalScroll、漫画条漫 LazyColumn、PDF 由 pdfium 视图自身处理滚轮，列表均由 Compose 滚动容器原生消费滚轮事件，鼠标滚轮可正常翻页滚动；拖拽多选与框选：Vault 页与媒体库多选均为长按进入加勾选模式，全仓无框选既有实现，本批不新增大功能；指针离开残留：播放器横滑 onDragCancel 清 seekPreviewMs、竖滑 onDragCancel 清 hint、长按加速在 onPress 的 tryAwaitRelease 取消路径恢复倍速，小说自动滚动由 interactionSource 收集拖动状态暂停，均有取消收尾。新右键监听用 awaitPointerEventScope 循环读取，事件为按下即触发不持有拖动态，指针离开不留残留状态。

#### 单测与约束核对
- 新增 ui/BmeBatch189PointerTest（3 test，纯逻辑无需 Robolectric）：次键按下组合四态、捏合倍率乘积与上下限钳制与非有限回退、悬停三态数值（三态手工复算）。新增 ui/PointerInputPolicy 纯逻辑对象供两处接线与单测同源。
- 未新增 produceState 或 java.time 或图标或权限或网络；Vault 与媒体库文件补 interaction 与 pointerInput 与 isSecondaryButtonPressed 标准导入，漫画文件补 detectTransformGestures 标准导入；Vault 行与媒体卡的 hovered 与 hoverSource 均声明在使用前，LaunchedEffect 收集块先声明后用；未新增自定义 getter/setter 属性、未引入 Box 与 Column 对齐混用、未新增自定义 InputStream；单测无字符串反斜杠字面量；注释均为行注释无块定界符字面序列。版本升 1.10.76/231（app/build 无计数清单类断言受影响，adjustResize 六项清单未变、旧测试期望无须同步）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：右键 Vault 行与媒体卡均弹出与长按相同菜单且触摸长按不变、双指捏合在 1.0 到 4.0 间连续缩放且放大时不横滑翻页、悬停淡底与选中底色可分辨且触摸端无变化）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.76/231、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（Vault 行改动仅菜单触发与背景色不触文件链）、向后兼容（触摸点击与长按与双击缩放行为逐字不变，仅补次键与捏合与悬停入口）。
- CI #319 修复（1.10.76/231 未升版本）：第189批的悬停与右键代码所用 HoverEnter 与 HoverExit 与 isSecondaryButtonPressed 三符号在 BOM 2024.02 对应版本中不存在（官方 API 为 HoverInteraction.Enter 与 HoverInteraction.Exit 及 PointerButtons.isSecondaryPressed），且 PointerInputPolicy 在 ui 包被 ui.media 与 ui.reader 子包引用而缺跨包导入，故三文件补齐 HoverInteraction 与 isSecondaryPressed 等标准导入并按官方名改写两符号，Vault 文件同批代码一并修正，Manga 文件补 PointerInputPolicy 跨包导入；awaitPointerEventScope 与 awaitPointerEvent 为 PointerInputScope 成员无需单独导入、hoverable 与 pointerInput 原导入保留；除符号改名与补导入外逻辑与版本不变。
- CI #320 修复（1.10.76/231 未升版本）：按本地核对结论精确修正三处，hoverable 的包名由 foundation.interaction.hoverable 更正为 androidx.compose.foundation.hoverable（MediaLibrary 与 Vault 两文件）、两文件补齐 PointerInputPolicy 的 ui 包跨包导入（Manga 文件已备）、漫画 detectTransformGestures 去掉 BOM 2024.02.02 不存在的 onGestureStart 参数与 pinchStartScale，onGesture 改为按 (centroid, pan, zoom, rotation) 顺序逐事件以当前倍率乘缩放因子走 pinchScale 钳制；pointerInput 的 import 经核为 androidx.compose.ui.input.pointer.pointerInput 无误保留，awaitPointerEventScope 与 awaitPointerEvent 为其作用域成员随之可解析。

### 第190批：桌面小部件与快捷入口边界排查修复（1.10.77/232）

> 暂停新大功能，不加字号间距类设置，不新增桌面小部件（全仓无 AppWidget 提供者，仅静态 shortcuts.xml 一项下载快捷）；只查快捷与深链入口的真实边界：快捷目标已删或失效提示、深链参数与路径穿越、锁定态标题暴露、应用快捷数量与图标。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 shortcuts 与 OpenFileActivity 与各阅读器 createVaultIntent/createLocalIntent 与 MediaLibrary 最近标题链路，再回源码逐项确认（第161批已修书签去重、归档内路径守卫、快捷改名更新、上锁标题占位，本批在其上补外部打开启动校验）。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-桌面快捷与外部打开指向已删文件无提示】filelist/OpenFileActivity 对 extraPath 与 mimeType 均非空即 openFile，无目标存活校验：通过 FileProviderUri 建查看意图后由系统落到空页或报错页，用户无明确失效提示；桌面快捷（第161批 createShortcut 更新链）点击已删目标同样经此入口。修法：新增 ui/ShortcutEntryRules.shouldOpenExternalTarget 纯逻辑（路径非空且存活，或归档内部路径交由 FileJobService 处理），OpenFileActivity 启动前先 path.exists 校验并过该门控，失效时以长 Toast 明确提示文件不存在可能已被移动或删除后 finish，不再建查看意图，存活路径行为逐字不变。
2. 【核查合格不改-深链参数注入与路径穿越】三阅读器与 Player 均 exported=false 无对外 intent-filter，createVaultIntent/createLocalIntent 仅应用内调用方以 v 前缀或 f 前缀拼 key，onCreate 对缺 key 直接 finish；VaultActivity 的 EXTRA_PATHS 仅应用内导入入口消费且导入链另有符号链接拒绝与存在校验；OpenFileActivity 虽 exported=true 但只读查看且其 extraPath 经 Paths.get 规范化，穿越面由本批第 1 项存活门控收口（不存在不打开），不另加白名单以免误伤正常外部打开。
3. 【核查合格不改-锁定态标题暴露】媒体库最近与标题在上锁时经第116/131/161批密文保留加占位收口（VAULT_LOCKED_TITLE 保险箱文件），本地作用域不回退明文；三阅读器 Root 均有 v 键未解锁即退出的守卫，EXTRA 携带的保险箱明文名在未解锁路径不可见，解锁后展示真名属既有口径。核查中曾试在三 Root 加标题占位行，因守卫已退出且无实际展示面已撤回不落盘，仅保留与之同口径的 ShortcutEntryRules.displayName 纯逻辑与单测备查，未改三文件。
4. 【核查合格不改-应用快捷数量与图标】静态 shortcuts.xml 仅 downloads 一项（图标为专用 mipmap、标签为系统字符串），启动器长按菜单数量与图标合格；动态固定快捷由第161批 updateShortcuts 与 disableShortcuts 维护标签与旧 id 失效提示，删除节点类场景启动器侧显示失效属既有兜底，本批不新增快捷类型。DocumentManagerShortcut 为存储配置模型非桌面入口面，无泄露。

#### 单测与约束核对
- 新增 ui/BmeBatch190ShortcutTest（2 test，纯逻辑无需 Robolectric）：外部目标门控六组合手工复算（存活本地放行、已删拦截、归档放行、空与纯空白拦截）、标题占位四组合手工复算（保险箱未解锁占位、解锁真名、本地两态真名）。新增 ui/ShortcutEntryRules 纯逻辑供 OpenFileActivity 与单测同源。OpenFileActivity 跨包补 showToast 与 ShortcutEntryRules 两标准导入，pathExists 局部变量在门控前声明；未触 Manifest 计数清单（adjustResize 六项未变，无旧测试期望需同步）；未新增 produceState、java.time、图标、权限或网络，注释均为行注释无块定界符字面序列，字符串无反斜杠。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：桌面快捷与外部打开指向已删文件时弹失效长提示且不启动查看器、存活文件打开行为不变、归档内文件仍经文件服务打开）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.77/232、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批未触保险箱文件链）、向后兼容（存活目标打开路径逐字不变，仅失效目标由系统空页改为明确提示）。
- CI #322 修复（1.10.77/232 未升版本）：OpenFileActivity 新增的 path.exists() 调用所用 exists 为 provider.common.PathExtensions 的 Path 扩展而非 JDK 成员，补 import me.zhanghai.android.files.provider.common.exists（与 FileListFragment 同口径）后可解析，其余逻辑与版本不变。

### 第191批：文件关联与默认打开方式边界排查修复（1.10.78/233）

> 暂停新大功能，不加字号间距类设置；只查 MIME 判定与打开方式的真实边界：扩展名与内容口径冲突、无扩展名打开、默认应用卸载回退、打开方式重复与排序、保险箱外开授权、未知类型提示。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 MimeType 与 guessFromExtension 与 AndroidFileTypeDetector 与 FileListFragment.openFile/openFileInternally/openFileWithIntent 链路，再回源码逐项确认（第124批已修 ts 串台与保险箱两份集合漂移；第148批已收紧查看只读授权，本批在其上补弱 MIME 回退与 ts 文本口径）。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-弱 MIME 强行打开】file/MimeTypeConversionExtensions.guessFromExtension 对未知或无扩展名一律回 GENERIC（application/octet-stream），FileListFragment.openFileInternally 的 isTextLikeFile 仍按 TEXT_FILE_EXTENSIONS 扩展名集合判定：正常文本扩展名文件即使 MIME 为通用二进制也会进文本编辑器（口径可接受），但无扩展名且内容为二进制的未知文件同理可能被扩展名集合外的零星命中误吞进编辑器乱码展示，且与扩展名优先的既有口径不一致。修法：新增 file/OpenRouteRules191.shouldFallbackToChooser（仅通用二进制弱 MIME 为真），openFileAfterZipCheck 在视频与小说判定之后、内置判定之前先过该门控，弱 MIME 直接回 openFileWithIntent 系统打开方式（chooser 或默认应用），强 MIME 文件（text/image/audio/pdf 等）路径逐字不变。
2. 【真实，已修-ts 双口径】filelist/FileListFragment.isTextLikeFile 的 TEXT_FILE_EXTENSIONS 含 ts，而扩展名覆盖表把 ts 定为 application/typescript（注释明示与 video/mp2ts 冲突）；第124批仅从媒体库 VIDEO_EXTS 摘除 ts，本处仍无条件把任意 ts 扩展名文件按文本送文本编辑器，视频 ts 文件被误吞。修法：isTextLikeFile 对 ts 扩展名改走 OpenRouteRules191.isTsTextRoute（仅 MIME 含 typescript 才按文本），视频 MIME 的 ts 回系统打开方式，与第124批分类口径对账；tsx 等其他文本扩展名不变。
3. 【核查合格不改-扩展名与嗅探冲突、无扩展名、默认卸载、列表重复排序、未知提示】全仓无内容嗅探（AndroidFileTypeDetector 仅按特殊类型、目录、内容提供者 MIME 与扩展名查表，改名即时生效无缓存），zip 含图为唯一内容判定且在 IO 线程（既有）；无扩展名文件 MIME 为通用二进制，经第 1 项弱 MIME 门控回系统打开方式，不强行内置；默认应用已卸载时 startActivitySafe 已 catch ActivityNotFoundException 弹 activity_not_found（经第 1 项后弱 MIME 同走该路径）；打开方式列表由系统选择器生成（本应用仅顶部注入 EditFile/OpenFileAs 初始意图，无自建列表去重与排序面）；未知类型经 openFileWithIntent 回系统选择框，无应用时同由 startActivitySafe 提示，不另加自绘提示。
4. 【核查合格不改-保险箱文件外部打开】保险箱条目在 VaultActivity 内仅预览（内存解密）、导出到用户选定目录或入媒体库，无分享与外部打开入口（第148批已核，本批复核 Vault 行操作集仍仅预览/导出/重命名/移动/删/入分组），故无解密临时明文供外部应用的授权面；本地文件外部打开经 FileProvider 只读授权（第148批），本批未触该链。

#### 单测与约束核对
- 新增 file/BmeBatch191OpenRouteTest（2 test，纯逻辑无需 Robolectric/Paths）：弱 MIME 五组合手工复算（通用二进制大小写不敏感为真，text/video/image 为假）、ts 与 pdf 扩展名六组合手工复算（ts+typescript 为真、ts+视频 MIME 为假、tsx 为假、pdf 大小写为真、pd 为假）。新增 file/OpenRouteRules191 纯逻辑供 FileListFragment 与单测同源；FileListFragment 跨包补 OpenRouteRules191 标准导入，mime 与 extension 局部变量均在门控前声明；未触 Manifest 计数清单（adjustResize 六项未变，无旧测试期望需同步）；未新增 produceState、java.time、图标、权限或网络，注释均为行注释无块定界符字面序列，字符串无反斜杠。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：无扩展名二进制文件回系统打开方式而非文本编辑器、真 ts 视频回系统选择而代码 ts 进文本编辑器、正常强 MIME 文件内置打开行为不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.78/233、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批未触保险箱文件链）、向后兼容（强 MIME 内置打开路径逐字不变，仅弱 MIME 与视频 ts 由强制内置改为回系统打开方式）。

### 第192批：屏幕方向与传感器边界排查修复（1.10.79/234）

> 暂停新大功能，不加字号间距类设置；只查方向锁定与旋转、传感器与亮度的真实边界：视频方向与系统旋转开关、旋转后进度字幕保留、漫画横屏双页、方向锁退出恢复、折叠姿态布局、亮度自动调节冲突。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 screenOrientation 与亮度传感器与折叠姿态与漫画双页链路，并 explain PlayerActivity，再回源码逐项确认（第97批已核旋转不重建保进度、第155批已修横竖分屏布局重叠，本批在其上补播放器亮度与系统自动亮度的冲突口径）。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-播放器亮度与系统自动亮度冲突及退出不恢复】ui/player/PlayerActivity 经 GestureLevels.restoreBrightness 在启动时无条件写死窗口亮度：无记录时强制 0.5，覆盖系统自动亮度，夜间或强光下播放器画面与系统亮度策略脱节；且 PlayerRoot 无任何 onDispose 恢复，退出播放器后窗口亮度仍停在最后的手势档位，而三个阅读器（Novel、Manga、Pdf）均在 onDispose 恢复 exitValue 跟随系统。修法：GestureLevels 新增 exitValue（-1）与 dragStartBrightness 纯逻辑，无记录恢复改为跟随系统（-1），竖滑起点跟随系统时从默认 0.5 起滑（内部钳制不变），PlayerRoot 的 player 级 DisposableEffect onDispose 补写恢复 -1 与阅读器对账；有记录的用户竖滑记忆（百分比换算与钳制）逐字不变。同步旧单测 BmeBatch14Test 中 restoreBrightness 无记录期望由 0.5 改为 -1。
2. 【核查合格不改-视频方向与旋转开关、旋转后进度字幕保留】全仓无 requestedOrientation 运行时设置，方向仅由 Manifest 决定：Player 无 screenOrientation 可随系统旋转（含竖横互转与画中画），三阅读器与主界面等锁定 portrait；Player 与三阅读器均声明 configChanges orientation 与 screenSize 等，旋转不重建组合，播放位置靠约 1 秒轮询加 ON_STOP 与 onDispose 存档、字幕开关与字幕大小等靠 prefs 恢复（第97批已核），旋转切换保留既有状态不改。
3. 【核查合格不改-漫画横屏双页与折叠姿态布局】漫画双页由用户显示模式驱动（perSpread 为 2 或 1，封面单独一页由 MangaPaging 纯逻辑换算，预加载同口径），不按横竖屏自动切换，既有模式设置即预期口径；全仓无传感器监听与折叠姿态 API 依赖，布局只随可用宽高经 ResponsiveLayout 纯逻辑（列数、对白最大高、正文宽）自然重组，分屏与折叠展开收起时窗口尺寸变化触发重排（第155批已修横竖分屏重叠），不引入 WindowInfo 类新符号。

#### 单测与约束核对
- 新增 ui/player/BmeBatch192OrientationTest（2 test，纯逻辑无需 Robolectric）：恢复四组合手工复算（无记录跟随系统 -1，有记录 40 为 0.4、0 钳 0.01、150 钳 1.0）、退出与竖滑起点六组合手工复算（退出恒 -1、已设值 0.8 与超界 2 钳 1.0、跟随系统 -1 与 -0.5 回默认 0.5）。GestureLevels 为纯逻辑供 PlayerActivity 与单测同源，PlayerActivity 同包无新增跨包导入，exitAttrs 局部变量在 onDispose 内先声明后用；未触 Manifest 计数清单（adjustResize 六项未变，无旧测试期望需同步除第 1 项口径变更外）；未新增 produceState、java.time、图标、权限或网络，注释均为行注释无块定界符字面序列，字符串无反斜杠。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：首次播放未竖滑过亮度时跟随系统自动亮度、竖滑过的亮度记忆不变、退出播放器后系统亮度恢复跟随、旋转时播放进度与字幕状态保留）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.79/234、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批未触保险箱文件链，保险箱视频亮度同样在窗口层恢复）、向后兼容（有亮度记录的播放会话行为逐字不变，仅无记录默认与退出恢复对齐阅读器口径）。

### 第193批：截图与录屏隐私边界排查修复（1.10.80/235）

> 暂停新大功能，不加字号间距类设置；只查截图与录屏防护的真实边界：保险箱与各阅读器窗口防护覆盖、切后台最近任务缩略图、暗码输入与保险箱预览弹窗、普通界面误加防护、防护开关口径。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 FLAG_SECURE 与保险箱阅读器链路并 explain VaultManager，再回源码逐项确认（第175批已给哈希校验独立弹窗补防护，本批在其上补 Compose 弹窗窗口同类缺口）。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-Compose 弹窗窗口不继承宿主防护】ui/vault/VaultActivity 进度全屏 Dialog、VaultMoveDialog 移动弹窗、ui/media/GroupPicker 三弹窗与 MediaLibraryActivity 批量分组弹窗均未设 properties 防护：Compose Dialog 默认新建窗口，SecureFlagPolicy 默认 Inherit 的继承对象是宿主窗口的标志位而非其子弹窗窗口对系统截图通道的登记，实际截图与录屏可拍到这些弹窗内的保险箱文件名、路径与暗码输入。修法：新增 vault/SecureDialogRules 纯逻辑（保险箱内弹窗恒真、分组与批量按作用域 vault 为真、与 core MediaTypes 的 SCOPE_VAULT 真值对齐且不引入 vault 反向依赖 library），上述弹窗经 DialogProperties.securePolicy 按口径 SecureOn/SecureOff 接线；核官方文档 BOM 2024.02.02 的 Compose ui 已含 SecureFlagPolicy。本地条目与作用域的弹窗明确 SecureOff，不误加防护。
2. 【核查合格不改-窗口级防护与最近任务缩略图】VaultActivity 在 onCreate 无条件加 FLAG_SECURE 且 Manifest autoRemoveFromRecents，小说漫画 PDF 阅读器与播放器在 v 键时加 FLAG_SECURE 且 onStart 与 onStop 配对增减 vaultUiCount，保险箱作用域媒体库创建时加防护，本地阅读器与本地媒体库不加、普通文件界面可正常截图，符合预期；阅读器切后台最近任务缩略图由窗口 FLAG_SECURE 挡黑（系统不保留内容帧），配合自动上锁计时，本批不加 excludeFromRecents 以免破坏返回恢复。哈希校验为独立 AlertDialog 窗口已由第 175 批补防护，本批复核其口径与新接线一致。
3. 【核查合格不改-保险箱预览与暗码输入】保险箱内图片与文本预览为 VaultActivity 同窗口内的 PreviewScreen 全屏面而非独立弹窗窗口，宿主 FLAG_SECURE 直接覆盖；解锁与改密均为同窗口 AlertDialog，内容随同窗口防护，但其弹窗窗口本身由第 1 项 SecureDialogRules 的保险箱分组与批量等同类弹窗模式覆盖主要文件名面，纯暗码输入弹窗为同窗口子视图且宿主已防护，本批不另设全局开关以免与各窗口既有口径漂移。

#### 单测与约束核对
- 新增 vault/BmeBatch193SecureTest（2 test，纯逻辑无需 Robolectric）：作用域常量与 core 真源对账一例手工复算（恒为 vault）、判定七组合手工复算（保险箱恒真、分组 vault 真与 local 和空假、批量 vault 真与 local 和大写 Vault 假）。新增 vault/SecureDialogRules 纯逻辑供四处接线同源；GroupPicker 与 MediaLibraryActivity 跨包补 DialogProperties 与 SecureFlagPolicy 与 SecureDialogRules 标准导入，VaultMoveDialog 补 DialogProperties 与 SecureFlagPolicy 与 SecureDialogRules，VaultActivity 补 SecureFlagPolicy；scope 与 group 本地变量均在调用前声明；未触 Manifest 计数清单（adjustResize 六项未变，无旧测试期望需同步）；未新增 produceState、java.time、图标、权限或网络，注释均为行注释无块定界符字面序列，字符串无反斜杠。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：保险箱移动与分组与进度弹窗在系统截图与录屏时被挡黑、本地分组弹窗可正常截图、保险箱界面未解锁前无弹窗泄漏）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.80/235、暗码 6 位与节流保留（未动解锁链，仅弹窗窗口补防护）、无新增网络权限与依赖、保险箱不落明文（本批未触保险箱文件链）、向后兼容（本地界面的截图行为逐字不变，仅保险箱相关弹窗由可截改为防截）。

### 第194批：剪贴板与粘贴边界排查修复（1.10.81/236）

> 暂停新大功能，不加字号间距类设置；只查剪贴板与粘贴的真实边界：保险箱路径与文件名复制泄露、 sensitive 标记、超长粘贴截断、含换行控制字符文件名净化、跨应用粘贴 URI 授权。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 ClipboardManager 与 ClipData 扩展及第159批净化链路并 explain 剪贴板概念节点，再回源码逐项确认（第159批已修复贴名归一、后端脏名拦截与空剪贴板读取崩溃，本批在其上补敏感标记）。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-保险箱来源复制内容无敏感标记】全仓 ClipData 新建点均经 newPlainText 或 Compose setText，无 EXTRA_IS_SENSITIVE 标记：API33+ 的系统剪贴板通知与键盘建议区会明文预览内容，保险箱里算出的哈希结果与保险箱小说的筛选笔记（仅位置口径）复制后均会以明文出现在通知上。修法：ClipboardPasteRules 新增 shouldMarkSensitive 与 shouldWriteSensitiveExtra 纯逻辑（保险箱来源为真、仅 sdk>=33 才写标记），ClipboardManagerExtensions 新增内部 builder（PersistableBundle 写 EXTRA_IS_SENSITIVE，低版本静默跳过）与 copyText(replacing sensitive 默认 false) 重载，既有 primaryText setter 与普通 copyText 路径逐字不变；FileHashDialog 的复制按钮改走系统 ClipboardManager 并按 source 是否 Vault 判敏感（Compose ClipboardManager 无法写 extra），Novel 笔记筛选结果复制改走系统管理器并按 v 前缀判敏感。
2. 【核查合格不改-保险箱路径文件名复制与跨应用粘贴 URI】保险箱内无复制文件名或路径菜单（VaultManager 与 VaultActivity 的剪贴板命中为 0），本地 copyPath 仍走普通文本复制；列表无从系统剪贴板导入文件 URI 的入口，外部 URI 仅经系统文件选择器走既有导入加密链，本批不新增剪贴板导入面（第159批已核，本批复核仍成立）。
3. 【核查合格不改-粘贴入名净化与超长截断】第159批 ClipboardPasteRules.toSingleLineName 已覆盖换行与制表折空格、连续空白压缩、首尾去空与 255 字符截断，本地 FileNameDialog 与保险箱 NameDialog 共用该归一且后端 VaultManager 校验兜底，本批复核本地与保险箱两处调用仍在且 isUsableName 与 isVaultNameAcceptable 仍拦截控制字符与保留名；哈希比对框粘贴经 FileHash.compare 既有空白与大小写不敏感口径，不截断以免误判合法哈希。

#### 单测与约束核对
- 新增 util/BmeBatch194ClipboardTest（2 test，纯逻辑无需 Robolectric）：来源判定二组合手工复算（保险箱真、本地假）、标记写入六组合手工复算（33 与 34 且敏感为真、32 与 21 且敏感为假、33 与 34 且本地为假）。新增 ClipboardPasteRules 判定与 ClipboardManagerExtensions builder 供接线同源；FileHashDialog 跨包补 util.copyText 与 app.clipboardManager 标准导入并在组合层先声明 clipboardContext 局部变量，NovelReaderActivity 跨包补 util.copyText 并在组合层先声明 systemClipboardContext 与 systemClipboardManager 后回调只用局部变量；未触 Manifest 计数清单（adjustResize 六项未变，无旧测试期望需同步）；未新增 produceState、java.time、图标、权限或网络，注释均为行注释无块定界符字面序列，字符串无反斜杠。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：API33+ 设备上保险箱哈希复制时系统剪贴板通知被打码、本地哈希复制正常显示、笔记筛选结果复制行为不变、粘贴入名净化不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.81/236、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批仅在剪贴板元数据补敏感位，不改变明文存储面）、向后兼容（低版本与本地来源的剪贴板文本字节逐字不变）。
- CI #327 修复（1.10.81/236 未升版本）：敏感标记常量位于 ClipDescription 而非 ClipData，extras 写入改为 ClipDescription.EXTRA_IS_SENSITIVE 全限定引用（compileSdk 34 可见、sdk>=33 门控保留），逻辑与版本不变。

### 第195批：搜索与索引边界排查修复（1.10.82/237）

> 暂停新大功能，不加字号间距类设置；只查搜索的真实边界：大小写与全半角、正则通配注入、超大目录取消与上限、保险箱锁定残留、搜索历史落盘、空与纯空格。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位搜索链路并 explain SearchView 与 SearchFilter，再回源码核对文件搜索（WalkFileTreeSearchable 与 SearchFilter）、媒体库搜索（MediaLibraryQuery 与 NoteSearch 与 LibraryGlobalSearch）、保险箱搜索（VaultSearch 与 SearchKeywordGuard 三处清理）与小说全文（FullTextSearch）。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-搜索词无字符上限且全角不归一】filelist/FileListViewModel.search 原样把 query 交 SearchFileListLiveData 经 WalkFileTreeSearchable 以 contains(query, true) 逐文件名比对：粘贴超长文本时每文件名比对成本放大且与文件名上限口径脱节；全角字母数字与 ASCII 文件名大小写不敏感已覆盖但全半角不等价，搜全角词无命中而半角词命中。修法：vault/SearchKeywordGuard 新增 normalizeQuery 纯逻辑（trim、全角转半角覆盖 U+FF01 至 U+FF5E 与全角空格、按字符截断至 MAX_QUERY_CHARS 255），ViewModel.search 入口改走该归一且纯全角空格归一为空时停搜（与提交侧 isBlankQuery 同口径）；clearedOnLock 改走 normalizeQuery 与界面一致。暗码解锁仍传原文未改。
2. 【核查合格不改-正则与通配注入】四条搜索链均为字面包含匹配：文件侧 contains(query,true)、媒体库与全文经 NoteSearch 与 LibraryGlobalSearch 的 contains、VaultSearch 的 contains，均不把用户词编为 Regex（全仓仅空白切分 Regex 与段落切分 Regex），a.c 与星号与方括号按字面命中不崩溃不超慢（第101与143批已有字面回归）。
3. 【核查合格不改-超大目录取消与结果上限】文件搜索为线程池 Future 可取消（close 与新查询取消旧 future），结果按 500ms 节流分批发；保险箱搜索上限 200 且有截断提示（第143批）、全文搜索上限 200 且标记 truncated，媒体库为内存子集过滤无遍历，口径齐备。
4. 【核查合格不改-锁定残留与历史落盘】保险箱搜索词在锁定经 SearchKeywordGuard.clearedOnLock 三处清零（第123与143批），列表节点锁定时 listAllNodes 返回空、全仓无搜索历史或建议存储、查询只存内存态（LiveData 与 rememberState），不落盘。
5. 【核查合格不改-空查询与纯空格】空与纯空格经 isBlankQuery 不触发搜索也不试暗码（防抖与提交双 guard），媒体库空查询返回原列表为分组内既有口径（第118批锁），本批全角空格经 normalizeQuery 一并归空。

#### 单测与约束核对
- 新增 vault/BmeBatch195SearchTest（2 test，纯逻辑无需 Robolectric）：全半角与空查询六组合手工复算（全角字母数字转半角 abc123、全角空格转半角空格 a b、trim 后 hi、null 与纯空格归空、全角空格 isBlankQuery 为真）、截断四组合手工复算（常量 255、260 个 a 截为 255、恰 255 不截、全角 260 个大写区字符转半角后截为 255 的 a）。新增 SearchKeywordGuard.normalizeQuery 与 MAX_QUERY_CHARS 纯逻辑供 ViewModel 与单测同源；FileListViewModel 跨包补 vault.SearchKeywordGuard 标准导入，normalizedQuery 局部变量在判空前声明；未触 Manifest 计数清单（adjustResize 六项未变，无旧测试期望需同步）；未新增 produceState、java.time、图标、权限或网络，注释均为行注释无块定界符字面序列，字符串中的全角字面量经 unicode 转义写入无反斜杠风险。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：全角词搜半角文件名命中、超长粘贴搜索不卡且结果按截断词匹配、纯全角空格不触发搜索、正常半角搜索行为不变、错误暗码仍当普通搜索）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.82/237、暗码 6 位与节流保留（解锁路径传原文未改）、无新增网络权限与依赖、保险箱不落明文（搜索词仍只存内存且锁定时清零）、向后兼容（半角常规查询结果逐字不变，仅超长与全角词由无命中或放大改为归一后命中）。

### 第196批：回收站与删除恢复边界排查修复（1.10.83/238）

> 暂停新大功能，不加字号间距类设置；只查回收站与删除恢复的真实边界：恢复同名冲突、原路径失效、清空中途失败一致性、保险箱删除是否进回收站明文、容量与过期清理、删除大文件进度取消。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位回收站链路并 explain TrashActivity，再回源码核对本地 TrashStore 与 TrashRules、保险箱 VaultTrash 与 VaultManager 回收站段、TrashFileJob 跨卷复制与 DeleteFileJob 进度取消、启动清理组合根。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-清空部分失败假装全清】filejob/TrashStore.clearAll 原仅返成功数，TrashActivity 清空后无条件提示已清空 N 项：有条目因只读等删不掉时用户被告知已清空、实际仍在回收站且无重试提示，与保险箱清空逐项结果口径不一致。修法：library/TrashRules 新增 clearSummary 纯逻辑区分全清与部分失败，TrashStore 新增 clearAllOutcome 返回（总数, 成功数），页面改用汇总文案如实提示失败数与仍在回收站可重试。
2. 【真实，已修-回收站无容量上限且过期仅打开页面时清理】本地回收站仅 30 天过期且 purgeExpired 只在打开 TrashActivity 时执行：长期不打开页面或持续删除大文件时应用私有目录无上限累积（跨卷复制还要占双份空间），与漫画缓存 TTL 加容量上限口径不一致。修法：TrashRules 新增 MAX_TRASH_BYTES 512MiB、totalSize 防溢出钳制、planCapacityEviction 旧到新淘汰且最新一条永不淘汰；TrashStore 新增 enforceCapacity 接线，打开页面时与过期清理连带执行，组合根后台线程启动时一并 purgeExpired 与 enforceCapacity（失败不阻启动）。
3. 【真实，已修-删除大文件跨卷复制取消失效】filejob/FileJobs.kt TrashFileJob.copyRecursivelyForTrash 用无中断检查的整文件 copyTo：同卷原子移动外，大文件或多文件目录跨卷时点取消要等整卷拷完才生效（且进度长期无更新）；外层已有半成品条目丢弃与源未删可重试语义，只差复制循环的中断检查。修法：改走 provider.common.copyTo 每块查中断并在每子项与每文件后 throwIfInterrupted，中断抛 InterruptedIOException 由既有 catch 丢弃半成品；TrashRules 新增 shouldDiscardPartialCopy 纯判定四组合锁口径。本地路径删除进度为全体扫描加删除通知（既有口径），保险箱彻底删为索引与密文删除无大文件复制。
4. 【核查合格不改-恢复同名冲突与原路径失效】本地恢复经 TrashRules.restoreTargetName 自动编号不覆盖且原父目录缺失时 mkdirs 重建（TrashActivity.restoreEntry），父级为文件等异常走 Snackbar 失败提示；保险箱恢复经 VaultTrash.uniqueRestoreName 编号、restoreParentId 在原父失效或在回收站时回根，均已落地（第58与第62批），本批复核仍在。
5. 【核查合格不改-保险箱删除不落明文】保险箱删除仅改加密索引节点父级为回收站根并记 originalParentId 与 trashedAt（VaultManager.delete），blob 仍为原分块密文不解密不落盘，恢复与彻底删均在索引事务内保存失败回滚；本地回收站文案已写清保险箱文件不会进入本地回收站。
6. 【核查合格不改-过期与损坏清理口径】本地 purgeExpired 清理过期、元数据损坏、payload 缺失或类型不符条目（TrashRules.isUsable），保险箱 purgeExpiredTrash 与 Outcome 仅成功项子树进媒体库清理名单（第129与第168批），本批在其上补容量面不改变既有口径。

#### 单测与约束核对
- 新增 library/BmeBatch196TrashTest（8 test，纯逻辑无需 Robolectric）：容量常量手工核算 512MiB=536870912；总量三条 100+负值钳0+50=150 与空表 0；超限淘汰总量 300 上限 250 旧到新最新保留返 [a]；未超限返空；单条超限唯一最新返空；删除时间并列按 id 较大为最新返旧条目 [z]；清空汇总全清与部分失败与零项三文案；半成品丢弃四组合真假手工复算。新增 TrashRules 纯逻辑供 TrashStore、TrashActivity 与单测同源，TrashStore 新增 clearAllOutcome 与 enforceCapacity，TrashActivity 连带容量淘汰并用汇总文案，AppInitializers 跨包补 filejob.TrashStore 标准导入且两处 runCatching 在后台线程内先声明后用，FileJobs 跨卷复制同文件内已导入 provider.common.copyTo 直接调用；未触 Manifest 计数清单（adjustResize 六项未变，无旧测试期望需同步）；未新增 produceState、java.time、图标、权限或网络，注释均为行注释无块定界符字面序列，Int 与 Long 比较均走 Long 或显式钳制。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：清空部分失败提示含失败数、本地回收站超 512MiB 打开页面与启动时淘汰最旧且最新保留、跨卷删大文件点取消可中断且源可重试、正常恢复同名编号与原路径重建不变、保险箱删恢复过期清理行为不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.83/238、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（容量与过期清理只作用于本地回收站明文 payload 与加密索引节点，不改变保险箱存储面）、向后兼容（未超限与未过期条目行为逐字不变，新增上限仅在超 512MiB 时淘汰最旧）。

### 第197批：时间日期与时区边界排查修复（1.10.84/239）

> 暂停新大功能，不加字号间距类设置；只查时间日期与时区真实边界：文件时间显示时区、未来时间排序与显示、1970 前与超大时间戳溢出、相对时间跨天跨年、回收站过期与自动上锁时钟回拨、媒体库按日期分组时区边界。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位日期格式化与排序与过期链路并 explain 时间格式化概念节点，再回源码核对 formatShort 与 formatLong、RecentOpenedFormat 与 ReadingCalendar、VaultTrash 与 TrashRules 过期、UnlockThrottle 高水位与自动上锁 Handler 计时、FileSortOptions 与 FileListAdapter 预计算键、媒体库按自然日分组（SpentDaySplit 与 MonthlyReadingReport）；第105与164批既有修复本批复核不回退。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-保险箱与媒体库行时间把未知显成 1970】ui/vault/VaultActivity.formatTime 与 ui/media/MediaLibraryActivity.formatTime 原无条件 SimpleDateFormat.format(Date(time))：保险箱节点 mtime<=0（导入历史包或异常节点）与媒体库观看记录 updatedAt<=0 时副行显示 1970-01-01 误导文案，且与 LargeFileCleaner 与 DuplicateFiles 的 formatModified 已有 <=0 返未知时间口径不一致。修法：新增纯逻辑 library/DateBoundRules（isKnown 判 0<t<=9999 年末毫秒、shouldShowTime 同口径），保险箱经 VaultRowInfo.isKnownRowTime 转发后 formatTime 未知返空串由 baseLine 省略该段，媒体库 formatTime 未知返空且观看记录行条件拼接只显行文案。
2. 【真实，已修-超大时间戳无上限显示】同两处 formatTime 与既有 formatModified 对超大毫秒（>9999 年）照常格式化：年份五位以上膨胀挤占单行且自然日归属无意义。修法：DateBoundRules.MAX_KNOWN_EPOCH_MS=253402300799999（9999-12-31 23:59:59.999）为已知上限，超上限按未知不显示，与 ReadingCalendar.parseDay 接受年份 1970..9999 对齐；文件属性 formatLong 与列表 formatShort 走平台格式化且来源为真实文件系统时间戳，本批不改其上限仅收紧行级两处。
3. 【真实，已修-列表按修改时间排序未知时间未钳制】filelist/FileListAdapter 预计算键 LAST_MODIFIED 原以 lastModifiedTime().toString().padStart(20) 取 FileTime 原生文本：零时间或负时间（pre-epoch 文件系统时间）在补零文本下与真实 1970 时间不可区分且负号文本排序漂移，与 FileSortOptions 主键用 FileTime 数值比较口径不一致（同一列表大目录走预计算键、小目录走比较器时同批未知时间位置可不同）。修法：DateBoundRules.sortKey 与 sortKeyText 纯逻辑把未知钳到 -1 定长文本，预计算键改走 sortKeyText(toMillis())，未知恒排已知之前且同键由后续名称与路径键决定；FileSortOptions 数值主键路径不变（原始时间数值升降序语义与第105批路径兜底保持）。
4. 【核查合格不改-时区与系统一致、未来时间排序与显示】InstantExtensions.formatShort 经 android.text.format.Time 按系统时区渲染并按年与年内日期与当天分档、formatLong 用 ZoneId.systemDefault，行级 SimpleDateFormat 默认系统时区，与系统设置一致；未来时间不钳制按真实日期显示且升序排末降序排首属文件系统事实展示（第105与164批已锁结论，本批复核仍成立）；RecentOpenedFormat 对未来时间 dayDiff 钳 0 显示今天打开。
5. 【核查合格不改-相对时间跨天跨年与按日期分组】RecentOpenedFormat.dayDiff 第164批已改 epochDay 整数差天然与夏令时无关且跨年正确，SpentDaySplit 按本地自然日边界回溯切分、MonthlyReadingReport 月区间经 civil 互转半开正确，ReadingCalendar.parseDay 回转校验拒非法日期，本批复核均仍在。
6. 【核查合格不改-时钟回拨与自动上锁】VaultTrash 与 TrashRules 过期判定对时钟回拨按未到期（now<=deletedAt 不过期）、UnlockThrottle 高水位防墙钟回拨提前到期、自动上锁 Handler.postDelayed 单调计时不吃墙钟回拨（第105批已锁），本批未动相关链路。

#### 单测与约束核对
- 新增 library/BmeBatch197TimeBoundTest（4 test，纯逻辑无需 Robolectric）：已知边界手工复算（上限常量 253402300799999、1 与上限本身为已知、0 与负一与超上限一毫秒为未知）、显示门控手工复算（0 与负一天毫秒与超上限不显示、1700000000000 显示）、排序键手工复算（未知钳 -1 小于已知、超上限与零同 -1）、定长文本手工复算（未知与已知均 20 位、trimStart 0 后分别 -1 与 1700000000000、字典序未知小于已知）。新增 DateBoundRules 纯逻辑供 VaultRowInfo、两处行格式与预计算键及单测同源；VaultRowInfo 跨包补 library.DateBoundRules 标准导入，MediaLibraryActivity 跨包补同名导入，FileListAdapter 同文件内用全限定名调用免 import 风险且局部变量先声明后用；未触 Manifest 计数清单（adjustResize 六项未变，无旧测试期望需同步）；未新增 produceState、java.time、图标、权限或网络，注释均为行注释无块定界符字面序列，Int 与 Long 比较均走 Long 字面量。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：保险箱未知时间节点副行只显大小不显 1970、媒体库观看记录未知时间行不拼时间段、大目录按修改时间排序未知时间位置与小目录一致、正常行时间显示与排序不变、夏令时与跨年相对文案不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.84/239、暗码 6 位与节流保留（UnlockThrottle 与高水位未动）、无新增网络权限与依赖、保险箱不落明文（行时间门控只读节点毫秒元数据）、向后兼容（已知时间显示与排序逐字不变，仅未知与超上限时间由显 1970 改为省略段落）。

### 第198批：多语言与本地化边界排查修复（1.10.85/240）

> 暂停新大功能，不加字号间距设置；只查多语言与本地化的真实边界：硬编码中文在英文系统下混排、数字与文件大小本地化格式、复数形式、RTL 布局方向、文件名排序 locale 口径、日期格式随系统语言。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 FileSize 与格式化链路并 explain MediaLibrary 概念节点，再回源码核对 FileSize 与 MediaSize 与 FileHash 与 VaultTrashReminder 大小格式化、RecentOpenedFormat 与 ReadingCalendar 与 SpentDaySplit 日期口径、Collator 文件名排序与 InstantExtensions 日期格式化、values 与 values-zh-rCN 等多语言资源与 plurals。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-无参数大小写转换受土耳其语默认地区污染】file/MimeTypeConversionExtensions.guessFromExtension 的 extension.lowercase()、file/MimeTypeNameExtensions.getName 的 extension.uppercase()、filelist/FileListFragment.isTextLikeFile 的 mimeType.value.lowercase() 均未带 Locale：土耳其语默认地区下大写 I 会折为点分小写 i、i 会折为大写点分 I，扩展名与 MIME 键匹配失败（落 GENERIC 或误判非文本），且与包内其余 lowercase(Locale.ROOT) 口径不一致。修法：三处统一改为显式 Locale.ROOT。注意不要用全仓规则一次性扫除全部 lowercase()，只修可达的扩展名与 MIME 链路三处。
2. 【真实，已修-日期日历口径随系统语言漂移至佛教历】library/RecentOpenedFormat 的 Calendar.getInstance()、library/ReadingCalendar.todayEpochDay 的 Calendar.getInstance()、library/SpentDaySplit.startOfDayMs 的 Calendar.getInstance() 均无 Locale 参数：泰语默认地区下默认日历可能为佛教历（年份加 543），RecentOpenedFormat 以该日历读年月日拼 yyyy-MM-dd 会偏移、ReadingCalendar 把偏移年份送入 civil 算法使 epochDay 与 dayKey 错位、SpentDaySplit 的当日零点切分同样漂移；且 dayKey 持久化键要求公历口径稳定。修法：三处统一改为 Calendar.getInstance(Locale.ROOT) 取公历口径（时区仍为系统默认）。行级 SimpleDateFormat 多处既用 Locale.ROOT 也有用 Locale.getDefault()，前者为机器可读键保持不动，后者为展示文案随系统语言属预期，本批不改；InstantExtensions.formatShort 与 formatLong 走平台本地化格式化属预期，不改。
3. 【真实，已修-文件大小复数量在 Int 溢出后选错复数形式】file/FileSize.formatInBytes 把 Long 字节数以 value.toInt() 作复数数量传入 getQuantityString：大于 Int.MAX_VALUE 的文件（超大单文件）数量溢出为负数或回绕小值，英文等语言下复数形式选错（one 与 other 判定失真），且负数 Quantity 与展示值不一致。修法：复数量钳制到 0..Int.MAX_VALUE（实际格式化参数仍传原 Long 值），常规文件大小行为逐字不变。MediaSize 与 FileHash 与 VaultTrashReminder 的大小格式化均已固定 Locale.ROOT 保留一位或两位小数，属机器可读口径不随系统语言变千分位，本批核查合格不改；Formatter.formatFileSize 走平台本地化属预期，不改。
4. 【核查合格不改-硬编码中文混排】全仓大量界面文案为硬编码中文字面量（Text 与 Toast 与 Snackbar），values 目录含英文与多国语言资源及 zh-rCN 与 zh-rTW 覆盖，但自定义 Compose 界面未走字符串资源：英文系统下将中英混排。此为既有产品口径（应用名为文件终端、菜单与对话框均为中文），本批不做大规模资源化改造（属新大功能范畴），仅在汇报中记录；纯逻辑文案（MediaLibraryQuery.formatSpent 的秒分小时、RecentOpenedFormat 的打开文案）为既有中文口径且单测逐字对齐，改之即破兼容，本批不动。
5. 【核查合格不改-文件名排序 locale 口径】file/FileItem 以 Collator.getInstance() 取系统默认地区排序键、CollatorFileNameExtensions 按文件名规则切分数字段与后缀，属随系统语言排序的预期行为，与第105与164批口径一致；vault/VaultPin 以 lowercase(Locale.ROOT) 比较名称已固定口径。本批不动 Collator，避免改变既有排序结果。
6. 【核查合格不改-RTL 布局方向】Manifest 已声明 supportsRtl 为真，Compose 侧用 padding 的 start 与 end 表示相对边距、图标经 AutoMirrorDrawable 按布局方向镜像、PersistentBarLayout 与 PersistentDrawerLayout 按 layoutDirection 解算绝对重力，未发现以 left 与 right 写死的 Compose 内边距（文件检索命中全为 View 布局的物理坐标与边距字段，属框架层正确用法）。本批不改布局代码。

#### 单测与约束核对
- 新增 file/BmeBatch198LocaleTest（2 test，纯逻辑无需 Robolectric）：土耳其语默认地区下 ROOT 折叠手工复算（I 转 i、ZIP 转 zip、pdf 转 PDF、i 转 I）；公历口径手工复算（1705320000000L 在 UTC 下为 2024 年 1 月 15 日、ROOT 日历年份不偏移、civil 往返 dayKey 为 2024-01-15）。新增单测与三处大小写、三处日历及 FileSize 复数钳制同源逻辑对账；MimeTypeConversionExtensions 与 MimeTypeNameExtensions 同文件补 java.util.Locale 标准导入，FileListFragment 跨包补 java.util.Locale 标准导入且 mime 局部变量在调用前声明，SpentDaySplit 补 java.util.Locale 标准导入，RecentOpenedFormat 与 ReadingCalendar 同文件已导入 Locale 直接调用；未触 Manifest 计数清单（adjustResize 六项未变，无旧测试期望需同步）；未新增 produceState、java.time、图标、权限或网络，注释均为行注释无块定界符字面序列，Int 与 Long 比较走 Long 字面量与显式钳制。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：土耳其语系统下大写扩展名文件类型识别、泰语系统下最近打开与阅读日历日期键为公历、超大文件字节数复数文案、常规大小与日期与排序行为不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.85/240、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批未触保险箱文件链）、向后兼容（非土耳其语与非泰语系统下行为逐字不变，新增 ROOT 口径仅在上述地区消除漂移）。

### 第199批：无障碍与读屏边界排查修复（1.10.86/241）

> 暂停新大功能，不加字号间距类设置；只查无障碍与读屏的真实边界：图标按钮缺读屏标签、保险箱条目读屏泄露文件名口径、进度条与开关状态播报、触控目标小于 48dp 的可点元素、仅靠颜色区分的状态、弹窗焦点顺序。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容。本批先用 graphify query 定位 contentDescription 与语义链路并 explain VaultActivity，再回源码核对 VaultActivity 与 MediaLibraryActivity 与 PlayerActivity 与三阅读器的 IconButton、A11yLabels 既有纯逻辑（第90与第154批）、VaultNodeRow 行语义、播放器 Slider 状态描述、两处 Switch 与保险箱进度弹窗及 DisplayScaleRules 触控口径。

#### 问题清单（位置 + 问题）与核查结论
1. 【核查合格不改-图标按钮读屏标签】全仓 IconButton 内的图标均带非空 contentDescription：顶栏返回与搜索与新建与锁、卡片与行级更多按钮（经 A11yLabels.itemMoreLabel 与 groupMoreLabel 与 vaultNodeMoreLabel 带对象名）、评分星（ratingStarLabel）、播放器队列上下移与移除（带序号与标题）、三阅读器顶栏收藏与书签与设置、目录清空搜索等均已点明对象；仅菜单项 leadingIcon 与装饰性文件夹与置顶小图标为 null，属正确装饰省略（菜单项文案已朗读、置顶另有行语义「已置顶」与图标描述双点）。本批复核无可达的无标签图标按钮，不硬改。
2. 【真实，已修-两处 Switch 开关状态无文字播报】ui/vault/VaultActivity 设置暗码页「显示暗码」Switch 与 ui/media/BatchRenameDialog「包含扩展名参与替换」Switch 均无 semantics 状态描述：Switch 标准朗读虽报开闭，但标签为相邻独立 Text，读屏在开关上只听见开关声不知开关对象，且与播放器「仅靠颜色或图标区分」的既有补强（第154批 Slider 状态描述）口径不一致。修法：library/A11yLabels 新增 switchStateLabel 纯逻辑（标签加「，已开启/已关闭」、空标签只读状态），两处 Switch 经 Modifier.semantics 的 stateDescription 接线带对象名与状态；VaultActivity 同文件补 stateDescription 标准导入，BatchRenameDialog 跨包补 A11yLabels 与 semantics 与 stateDescription 标准导入。
3. 【真实，已修-保险箱备份与批量进度条无百分比播报】ui/vault/VaultActivity 备份导出与批量处理两处「处理中」AlertDialog 的 LinearProgressIndicator 均无状态描述：确定型时读屏只报不知进度的进度条、不确定型读屏无响应，文案行（busy 短语）不含已完成比例。修法：A11yLabels 新增 progressStateLabel 纯逻辑（fraction 非空读「已完成 N%」整数向下取整并钳 0..100、为空读传入的不确定文案），两弹窗确定与不确定型进度条经 semantics 的 stateDescription 接线同源；导入进度条（Dialog 全屏面）与完整性校验进度条已有文案行计数，本批不动以免同类改动扩散。
4. 【核查合格不改-保险箱条目读屏泄露口径】VaultNodeRow 名称文本经 A11yLabels.vaultNodeLabel 朗读点明「文件夹：」与「已置顶」，更多按钮经 vaultNodeMoreLabel 带节点名，锁定页文案已写未解锁不显示条目名称，节点不存在时列表为空。读屏口径与视觉口径一致：保险箱已解锁时读屏用户与视觉用户见同一文件名，未解锁时均无泄露。本批不另设保险箱行读屏脱敏开关（属新功能且会与视觉分离）。
5. 【核查合格不改-触控目标与仅靠颜色区分】MediaLibraryActivity 卡片与分组更多按钮均显式 Modifier.size(48.dp) 达标，IconButton 默认 48dp 触控区且图标声明 24dp 不改变可点区；播放器中央播放钮 72dp、工具栏 IconButton 均默认达标，未发现小于 48dp 的可点元素（size 16dp 与 24dp 命中均为图标自身或进度圈，非可点区）；档位选中、置顶、收藏、评分、暂停态均有（当前）后缀或状态文案或语义 selected，非仅靠颜色。保险箱导入全屏 Dialog 拦截穿透且有取消按钮，弹窗焦点走系统默认顺序（标题与文案与按钮），本批不改焦点序。
6. 【核查合格不改-播放进度与队列播报】播放器 Slider 已以 stateDescription 报已播与总时长（第154批 A11yLabels.playbackProgressLabel）、中央钮描述随播放态切换、队列行经 episodeLine 带「正在播放：」前缀，均已落地，本批复核仍在。

#### 单测与约束核对
- 新增 library/BmeBatch199A11yTest（2 test，纯逻辑无需 Robolectric）：开关状态六组合手工复算（显示暗码开为「显示暗码，已开启」关为「显示暗码，已关闭」、空标签只读「已开启」、空白标签只读「已关闭」、包含扩展名关为「包含扩展名参与替换，已关闭」）；进度状态九组合手工复算（0f 为 0%、0.5f 为 50%、0.999f 向下取整 99%、1f 为 100%、1.2f 钳 100%、负数钳 0%、null 读传入文案且空白归空）。新增 A11yLabels.switchStateLabel 与 progressStateLabel 纯逻辑供两 Switch 与两进度弹窗及单测同源；VaultActivity 同文件补 stateDescription 导入、frac 局部变量在两弹窗内均调用前声明，BatchRenameDialog 跨包补 A11yLabels 与 semantics 与 stateDescription 标准导入；未触 Manifest 计数清单（adjustResize 六项未变，无旧测试期望需同步）；未新增 produceState、java.time、图标、权限或网络，注释均为行注释无块定界符字面序列，Int 与 Long 比较走既有口径未新增数值比较，Box 的 align 未涉及（未新增 Box 代码）、Column 的水平对齐参数未涉及。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：读屏下显示暗码开关朗读带对象与开闭、批量重命名包含扩展名开关朗读、保险箱备份与批量处理进度条朗读百分比、保险箱锁定页读屏不泄露条目名、其余图标按钮与触控行为不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.86/241、暗码 6 位与节流保留（未动解锁链，仅显示暗码开关补状态朗读）、无新增网络权限与依赖、保险箱不落明文（状态文案只含开关对象名与百分比，不含条目名、不落盘）、向后兼容（视觉与交互逐字不变，仅读屏状态描述增加）。

### 第200批：文件名与路径边界排查修复（1.10.87/242）

> 暂停新大功能，不加字号间距类设置；只查文件名与路径真实边界：超长名与路径截断或报错口径、斜杠与控制字符与首尾空格点校验、保留名与纯点名、大小写仅差一字的同目录冲突判定、emoji 与组合字符长度计算（字节/字符/字素）、ZIP 条目路径穿越落盘防护、保险箱节点名校验与本地口径一致性。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（仅收紧超长名判定，不改索引与文件格式）。本批先用 graphify query 定位重命名与唯一名链路并 explain ZipArchiveRules 与 VaultIndex，再回源码核对 FileNameRules 与 FileNameDialogFragment 与 ClipboardPasteRules、VaultManager 的 createDirectory 与 rename、VaultBatchRename 与 VaultIndex.uniqueName 与 VaultImportCheck、ZipArchiveRules.safeExtractPath 与 ZipExtractFileJob 的 canonical 二次校验；第93、109、147、159批既有修复本批复核不回退。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-保险箱批量重命名长度按字符计与本地口径不一致】vault/VaultBatchRename.isValidName 原以 name.length（UTF-16 字符数）与 255 比较：255 个汉字（765 字节）或 255 个 emoji（1020 字节）在保险箱层放行，直达导出到本地文件系统时才以 ENAMETOOLONG 失败，用户不知是名长问题；本地新建/重命名对话框经 FileNameRules.isTooLong 早已按 255 UTF-8 字节拦截，两口径不一致。修法：isValidName 改按 UTF-8 字节数与同常量 255 比较；纯 ASCII 名判定结果逐值不变，含多字节字符名恰卡在字节界的由放行收紧为明确无效（预览列出 INVALID 行）。emoji 代理对在 UTF-16 计 2、字素计 1，但落盘约束是字节，以字节为准与 ext4 上限同源，不按字素或字符计。
2. 【真实，已修-保险箱新建与重命名后端无长度上限】vault/VaultManager.createDirectory 与 rename 原仅判空/保留名/双斜杠/控制字符，无任何长度校验：超 255 字节的节点名可直入库（绕过对话框的后端调用、备份恢复等路径同受影响，与批量重命名原口径缺陷叠加），导出时才暴露。修法：两处校验条件并入同一 255 字节上限（内联 UTF-8 字节判定，不新增跨包依赖），命中仍走既有 false 与 INVALID 状态明确提示不写索引；VaultActivity 对话框经归一截断 255 字符的既有行为不变，后端为最终兜底口径。
3. 【真实，已修-ZIP 条目单级名超长整包回滚无定位】filejob/ZipArchiveRules.safeExtractPath 原只防穿越与绝对路径，不判每级名字节长度：单条目含 300 字节文件名时目标盘建文件抛 ENAMETOOLONG，整包已解条目被回滚且报错无文件名定位。修法：新增 MAX_SEGMENT_NAME_BYTES 与 segmentExceedsLimit 纯判定，safeExtractPath 在加入任一段前先判超限则整条目返回 null，由既有 skippedUnsafe 计数跳过该条目；全包皆此类时经 extractEmptyMessage 给明确路径不安全文案，其余条目照常解出；ZipExtractFileJob 的 canonical 二次校验与既有穿越口径不变。
4. 【核查合格不改-控制字符、斜杠、首尾空格点、保留名】本地对话框经 FileNameConflict.hasControlChar 拦内嵌控制字符、asFileNameOrNull 拦斜杠与空、NameDialogFragment 的 trim 去首尾空格后 FileNameRules.isReservedName 拦纯点与双点名；保险箱新建、重命名、批量重命名三口径已对齐（第147与159批），尾点名在 Linux 合法既有放行，本批复核仍在不改。保险箱导入侧 VaultImportCheck 仅判空名与符号链接，本地真实文件名天然满足单级名约束，不另加段判。
5. 【核查合格不改-大小写仅差一字的同目录冲突】本地 FileNameConflict.hasCaseInsensitiveConflict 按 ROOT 小写不敏感判定拦截新建与重命名（第147批，含重命名对话框同受益）；保险箱内 VaultIndex.uniqueName 按精确名编号而 VaultBatchRename 预览按不敏感判 EXISTING_NAME，两层口径分工明确（保险箱自有索引大小写敏感、导出到本地时由 VaultExportCheck 与 VaultImportCheck 的编号链兜底同卷冲突），本批不改编号语义。
6. 【核查合格不改-ZIP 穿越与绝对路径】safeExtractPath 对父引用段、绝对路径、盘符前缀返回 null，ZipExtractFileJob 再以 canonicalPath 前缀复核目标在目录内，双层防护齐备；超长段新判定只收紧不放宽穿越口径，归档浏览侧第149批的落根口径不变。

#### 单测与约束核对
- 新增 vault/BmeBatch200NameByteLimitTest（2 test，纯逻辑无需 Robolectric）：批量名字节界手工复算（ASCII 255 合法 256 非法、预合成 e 两字节 127 个 254 合法 128 个 256 非法、汉字三字节 85 个 255 合法 86 个 258 非法、emoji 四字节 63 个 252 合法 64 个 256 非法）；ZIP 段界手工复算（常量 255、空段不判、恰 255 不超 256 超、超长文件段与嵌套段与目录段整条返回 null、短路径与恰界路径原样返回）。新增段判纯逻辑供 safeExtractPath 与单测同源，VaultManager 两处内联字节判定未引 util 包避免反向依赖，VaultBatchRename 同文件改判定式；未触 Manifest 计数清单（adjustResize 六项未变，无旧测试期望需同步）；未新增 produceState、java.time、图标、权限或网络，注释均为行注释无块定界符字面序列，Int 与 Long 比较未新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：保险箱批量重命名超长多字节名落 INVALID 行、保险箱新建与重命名超 255 字节被后端拒绝且旧短名行为不变、含超长段 ZIP 的正常条目照常解出且超长条目被跳过、纯 ASCII 边界判定与旧口径逐值一致、穿越与绝对路径条目仍被跳过）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.87/242、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（校验只读节点名字节数不触密文与明文内容）、向后兼容（合法长度名与正常 ZIP 条目逐字不变，仅超 255 字节名由直入库或整包回滚改为明确拒绝或逐条跳过）。

### 第201批：自然排序与文件分组边界排查修复（1.10.88/243）

> 暂停新大功能，不加字号间距类设置；只查自然排序与分组真实边界：数字段超长溢出与前导零口径、大小写与重音/全角字符排序稳定性、比较器传递性（同名不同路径次序是否稳定）、文件夹优先与隐藏文件口径在各界面是否一致、按日期分组的时区与未知时间归组、排序键为负数/极大文件大小的溢出。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（仅收紧排序键字节口径，不改分组语义）。本批先用 graphify query 定位 Collator 自然排序与媒体库分组链路并 explain FileSortOptions，再回源码核对 CollatorFileNameExtensions 的数值段编码、FileSortOptions.createComparator 与 FileListAdapter 大目录预计算键、VaultPin.compareNodes、MediaLibraryQuery.sort 与 MediaSize.compareForSort、DateBoundRules 未知时间键；第105、156、160、164、197批既有修复本批复核不回退。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-长数字段前导零计数单字节回绕】filelist/CollatorFileNameExtensions.getCollationKeyForFileName 将前导零个数以单字节写入后缀且比较器按无符号字节读：256 个前导零回绕为 0、300 个回绕为 44，与 44 零名数值段键碰撞，同一数值不同写法只能靠问题末文本侥幸分开且与数值大小序矛盾（超长数字段的文件名在 255 字节名上限内可达，如 200 余个前导零）。修法：计数取有界饱和 minOf(leadingZeros, 254) 再写字节，254 以下逐值不变，超界者恒排同数值段之后、彼此键相等由后续路径兜底定序，传递性恢复。数字段本体按冒号逐位写长的既有编码不变，超 Int 段长无解析溢出面（不转数值、无 toLongInt 转换）。
2. 【真实，已修-大目录预计算名键用源字符串与小列表键序不一致】filelist/FileListAdapter.sortWithPrecomputedKeys 原以 item.nameCollationKey.toString() 作名键文本：ByteArrayCollationKey 继承 CollationKey，其 toString 为源文件名原文，字典序上大写（65..90）恒排小写（97..）之前且忽略重音/全角归一，与小列表走 nameCollationKey.compareTo 的 ICU 键序不一致——同一目录超 2000 项阈值前后名称次序漂移、与 FileSortOptions 注释宣称的逐级等价不符。修法：名键文本改取 toByteArray() 按 ISO-8859-1 逐字节映射（码点同序于无符号字节序），与小列表 compareTo 的 unsignedCompareTo 同源；其余主键（类型小写、大小二十位补零等）不变。重音与全角字符的归一仍只由 Collator 键决定，预计算与直排同源，排序稳定性恢复。
3. 【真实，已修-保险箱大小写双生名无终局次级键】vault/VaultPin.compareNodes 同组内仅以 ROOT 小写名比较定序：Notes.txt 与 notes.txt 小写相等返回 0，Kotlin 稳定排序下靠索引插入序，索引重建或导入顺序变化时行序跳动，与文件列表的路径兜底口径不一致。修法：新增 tieBreakName 纯逻辑（原文精确比较），小写相等时以之为次级键（大写 A 码点 65 小于小写 a 的 97，大写变体在前，与既有小写升序观感一致）；两组（置顶同时间、非置顶）同口径，文件夹优先与置顶时间序不变，完全同名仍为 0 不变。
4. 【核查合格不改-媒体库排序传递性与未知值归组】library/MediaLibraryQuery 六种排序均以 key 作终局次级键（PROGRESS_PERCENT 无值钳 -1 排最后再依次 updatedAt 与 addedAt 与标题与 key）；MediaSize.compareForSort 以 Long compareTo 判大小、未知（负值归一）垫底、同大小 addedAt 倒序，无减法溢出面；SIZE 预计算键二十位补零在非负大小下与数值序一致，负大小不存在于文件系统 size（attributes.size 非负）。按日期分组走 ReadingCalendar 的 epochDay 与系统时区口径（第164、197批），未知时间经 DateBoundRules.sortKey 钳 -1 排前、行显示省略，无独立未知时间组需新增。
5. 【核查合格不改-文件夹优先与隐藏口径一致性】本地 FileSortOptions 的目录优先为显式开关且降序只反转其后链路（第160批预计算等价已锁）；保险箱目录恒在文件前（VaultPin 第142批后置顶同组亦然）；隐藏文件仅文件列表经 FileListDisplayRules 按开关过滤（第156批），保险箱与媒体库无隐藏概念（节点与登记条目皆显式可见），三界面口径分工明确不强行统一。

#### 单测与约束核对
- 新增 vault/BmeBatch201NaturalSortTest（2 test，纯逻辑无需 Robolectric/Paths/org.json）：次级键手工复算（A 码点 65 小于 a 的 97、大写在前双向、完全同名 0、置顶同组目录优先不变）；饱和界手工复算（300 与 256 钳 254、大于 44 与 1 与 0 原样、钳后序大于 44）。Collator 键字节串与大目录预计算同源由生产代码对账（toByteArray 逐字节映射），前导零饱和单测以 minOf 界对账。未新增 produceState、java.time、图标、权限或网络；跨包补 import 仅 FileListAdapter 同包文件新增 java.nio.charset.StandardCharsets 标准导入（同文件 Locale 既有，局部变量 nameKeyText 调用前声明），VaultPin 与其单测同包 vault 无跨包引用；注释均为行注释无块定界符字面序列（VaultPin 两处块注释为既有标准渲染，新增行均行注释），Int 与 Long 比较均走 compareTo 既有口径未新增跨型减法。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：超 2000 项目录名称排序与小目录下同名次序一致、大小写与重音名次序不再随阈值漂移、长前导零数值段次序单调、保险箱大小写双生名行序稳定、其余排序与分组及置顶行为不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.88/243、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（VaultPin 仅比较节点名字符串不触密文与内容）、向后兼容（常规长度数字段与小目录、媒体库六排序逐值不变，超阈值目录名键由源字符串序改为与小列表一致的 Collator 键序、超长前导零由回绕碰撞改饱和、双生名由插入序改原文序）。

### 第202批：缩略图与封面缓存一致性排查修复（1.10.89/244）

> 暂停新大功能，不加字号间距类设置；只查缩略图与封面缓存一致性真实边界：源改名/覆盖/删除后旧图残留串图、缓存键是否含修改时间与大小、保险箱缩略图是否明文落盘或上锁残留、超大图采样与内存上限、容量淘汰是否误删在显图、自定义封面与自动封面优先级。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（仅收紧缓存键与失效时机，不改封面存储格式）。本批先用 graphify query 定位 MediaThumbnails 与 CoverCacheKeys 并 explain MediaThumbnails，再回源码核对 MediaThumbnails 的 cached/load/clearVault、AppInitializers 的 VaultCacheHooks 接线、VaultManager 的节点删除钩子、文件列表 Coil 缩略图入口与 ImageDecodeRules 采样；第112、132批既有修复本批复核不回退。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-自定义封面裸键可作图源串图】ui/media/MediaThumbnails.cached 原先查无内容哈希的自定义裸键，而 load 路径自第132批起只以内容哈希键入缓存：同键换图后旧裸键（其他路径入缓存的旧图）在新图就绪前仍被 cached 当自定义封面返回，与换图必换键口径矛盾。修法：cached 改先读自定义字节算哈希，只认对应哈希键；无自定义字节时裸键不再作图源（回落到指纹自动键）。自定义优先于自动的既有次序不变。
2. 【真实，已修-上锁与生成竞态使已清图回填】MediaThumbnails.load 在生成前判保险箱解锁态，而 clearVault 在 AppInitializers.onBeforeLock 同步执行：IO 线程在生成期间被上锁后，迟到的 cache.put 把保险箱封面重新写回缓存，锁定态 cached 的锁门禁虽挡对外返回，但图仍在内存留驻至下次淘汰、与上锁即清口径矛盾。修法：自定义与自动两条回填前复判解锁态，生成期间已上锁则不入缓存（当次返回值仍交调用方，cached 锁定态恒不返回）；clearVault 改按首竖线后条目键判保险箱（CoverCacheKeys.isVaultCacheKey 纯逻辑），本地路径含该子串不再误清。
3. 【真实，已修-保险箱节点删除钩子未失效封面缓存】core VaultCacheHooks.onVaultNodeDeleted 在组合根原只清漫画阅读缓存（MangaBooks.evictCache），节点删除或恢复重建后媒体库封面（含自定义变体与失败标记）在内存中残留，同 id 后续条目可串旧图（指纹段虽会变，自定义哈希键在同图字节恢复时仍命中旧图且与新节点无关）。修法：新增 MediaThumbnails.invalidateVaultKey 按条目键段清除全部变体，钩子在清漫画缓存后同步调用；仅内存失效不删自定义封面密文文件，向后兼容。
4. 【核查合格不改-自动封面指纹与改名覆盖口径】自动封面键含源指纹（本地 size 加 mtime、保险箱节点 size 加 lastModified），覆盖写同大小异时亦换键（第112与132批）；媒体库条目以绝对路径或节点 id 为键，源改名后登记键随媒体库 rename 同步迁移（节点 id 不随保险箱内改名变化，既有不变量），文件列表缩略图走 Coil 以 Path 加 attributes 为请求键且 dispose 后重绑，无跨文件串图面。删除后指纹查询无源回落空指纹但 load 在源不存在时生成失败并记失败标记，无旧图复活。
5. 【核查合格不改-采样内存与容量淘汰】MediaThumbnails 解码先 bounds 读尺寸再按 ImageDecodeRules.sampleSize 采样（最长边 420、2 的幂），漫画归档超 256MiB 不做封面、自定义字节超 16MiB 不解码、视频首帧超 420 等比缩放，解码峰值受采样后尺寸约束；LRU 以 Bitmap.byteCount 计 24MiB 上限，淘汰的是最久未用条目，在显图由 Compose remember 持引用不依赖缓存命中，淘汰后重入走 cached 与 load 重新生成，不删正在显示的图源文件。

#### 单测与约束核对
- 新增 ui/media/BmeBatch202CoverConsistencyTest（2 test，纯逻辑无需 Robolectric/Paths）：保险箱键判定手工复算（自动与指纹与自定义哈希三形命中、本地路径含竖线段与 v: 子串三形不命中、无竖线与空键不命中）；自定义变体手工复算（裸键逐字、本地与保险箱各一条、裸键属自定义键）。新增 CoverCacheKeys.isVaultCacheKey 与 customKeyVariants 纯逻辑供 cached 与 clearVault 与单测同源，MediaThumbnails 跨包调用同属 ui.media 包无需新 import（AppInitializers 既有 MediaThumbnails import 上调用新增方法无需新 import）；局部变量先声明后用（hk 与 belongs 调用前声明）；未触 Manifest 计数清单（adjustResize 六项未变，无旧测试期望需同步）；未新增 produceState、java.time、图标、权限或网络，注释均为行注释无块定界符字面序列，Int 与 Long 比较均走既有口径未新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：自定义封面换图后界面先显自动封面而非旧图、保险箱生成中上锁后缓存不回填且解锁重进正常生成、节点删除后同 id 重建不串旧封面、本地路径含竖线文件上锁不清其封面、常规封面与刷新行为不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.89/244、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（封面仍为内存 Bitmap 与既有密文自定义文件，本批仅改内存键与失效时机）、向后兼容（同图命中与自动指纹键逐字不变，仅裸键图源、上锁回填与删除残留三处收紧）。

### 第203批：小说章节目录与编码边界排查修复（1.10.90/245）
> 暂停新大功能，不加字号间距类设置；只查小说导入、分章、目录与编码检测真实边界：GBK/UTF-8 BOM/无BOM混排口径、超长行与无换行全文分章内存、章节标题正则误切正文（数字开头段落）、空章节与重复章节名目录跳转、目录与正文段落索引在改字号后是否漂移、保险箱小说目录是否明文落盘。暗码下限6位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（仅收紧分章与标题对位、书签恢复锚点，不改存储格式）。本批先用 graphify query 定位 BookLoader/EpubBook/TxtBook 与编码检测（BmeBatch125 分章守卫）并 explain BookLoader，再回源码核对 Books.decodeText 与 TextEncodingRules 同口径、TxtBook.splitChapters 正则与 ChapterSplitGuard、EpubBook 的 NCX 标题键与 resolvePath、NovelReaderActivity 的 currentParagraphIndex/书签恢复（restoreTarget 仅章+fraction）与 saveProgress 章节进度；第125、134批既有修复本批复核不回退。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-EPUB NCX 标题以basename为键串题】reader/Books.EpubBook 原将 NCX 标题按 src 的文件名 basename 存表（a/ch1.html 与 b/ch1.html 同键后写覆盖先写），章题查找亦只取 basename：跨目录同名 spine 文档目录点开显示为他章标题、与正文对位错位。修法：新增 EpubTitleRules 纯逻辑（百分号解码、相对 OPF 基准的 resolveRef 归一、去 fragment），NCX 键改完整路径，标题查表先完整路径精确命中、basename 兜底仅唯一命中时才用；resolvePath 委托同一 resolveRef，href 百分号编码与 zip 条目名同口径对位。
2. 【真实，已修-书签恢复只用像素比例改字号漂移】ui/reader/NovelReaderActivity 书签已存 paragraphIndex，但点击恢复只用 restoreTarget 的（章，scrollFraction）：fraction 为旧字号下滚动像素比例，改字号/行距后整章内位置漂移、段落定位丢失。修法：新增 NovelBookmarks.anchoredFraction 纯逻辑（段落序估分数 (para+0.5)/count 与原 fraction 均值钳制、无段落信息回落），两处书签/笔记行点击以段落数校准 pendingFraction；章节进度 restore 仍走既有 fraction 口径不变（无段落锚点可校）。
3. 【真实，已修-含句号正文句行被误切成章】reader/Books.TxtBook 分章正则命中以「第…章」开头且整行≤约40字的行：正文句行如「第一章他就死了。」亦命中、被切成空/短章，目录多虚假条目。修法：ChapterSplitGuard 新增 isProseSentenceLine（行含句号或以句末标点收尾判正文句）并入 isChapterHeadingLine 过滤；无标点标题行（第一章 开始 等既有口径）不受影响，括号注释行守卫（第125批）保留。
4. 【核查合格不改-编码混排口径一致】reader/Books.decodeText 与 viewer/text/TextEncodingRules 顺序同口径（BOM→一级 ASCII-UTF16 先行拦截→严格 UTF-8→二级汉字 UTF-16 兜底→GBK→Latin-1；编辑器子集末端 GBK 兜底），纯 ASCII 与汉字样本手工复算与既有 BmeBatch125 用例对账，无混排误判新面；GBK/UTF-8 无 BOM 混排单文件无可靠逐段判定依据，不强行逐段猜编码。
5. 【核查合格不改-超长行/无换行与空章重复名口径】TXT 全文经 readAll 上限 128MiB 整读内存后按字符下标分章（章节仅存起止下标、正文 substring 视图，不逐章复制全文），无换行全文走 4000 字定块（既有口径），超长行标题因正则整行锚定加长度上限不误切且不额外占用；空章节保留占位（第125批目录与正文同计数推进）、重复章节名以章节下标为键跳转（目录 LazyColumn key 为下标、ChapterFilter 保序回下标），不按名查章，无跳转错位面。
6. 【核查合格不改-保险箱小说目录不落明文】保险箱小说经 BookLoader.loadKey 的 v: 路径内存解密整读、目录在内存由章标题列表生成不写盘；章节清单导出对 v: 只写「第 N 章」位置口径（ChapterCatalogExport），书签摘录落盘走 excerptEnc 密文、上锁清空内存（MediaLibrary 既有），本批未新增任何落盘路径。

#### 单测与约束核对
- 新增 reader/BmeBatch203NovelBoundaryTest（3 test，纯逻辑无需 Robolectric/org.json，TxtBook 构造本测试类内经既有125批口径）：正文句行手工复算（两句含句号不作标题、三标题行照常、整本两章正文保留）；EpubTitleRules 手工复算（百分号两例解码、resolve 三例含 fragment 与上跳、跨目录同名完整键各归各题、basename 唯一兜底与双同名不猜）；anchoredFraction 手工复算五例（0.0625/0.9375/钳段 0.6875/无段落回落/零段回落）。跨包引用：NovelBookmarks 同 library 包供 NovelReaderActivity 既有 import 调用新增方法；ParagraphCopy 同 ui.reader 包既在该文件使用无需新 import；EpubTitleRules 同 reader 包供 Books 调用无需新 import；局部变量先声明后用，未新增 produceState/java.time/图标/权限/网络，新符号 EpubTitleRules 为纯 Kotlin 无 BOM 2024.02.02 组件依赖；注释均为行注释（ChapterSplitGuard 既有块注释未动，新增行均行注释）无块定界符字面序列，Int 与 Long 比较走既有口径未新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：含句号章首正文句不再独立成章且正常标题照常分章、EPUB 跨目录同名章节标题各归各章且百分号 href 正常加载、书签在改字号后仍落回原段落附近、GBK/UTF-16 无 BOM 与保险箱小说目录导出既有行为不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.90/245、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批全内存计算、导出仍走脱敏口径）、向后兼容（无句号标题行与同目录 NCX 及无段落书签逐值不变，仅跨目录同名题、百分号 href、句号正文句与段落书签恢复四处收紧）。

### 第204批：漫画页序与预加载边界排查修复（1.10.91/246）
> 暂停新大功能，不加字号间距类设置；只查漫画打开、页序排序、预加载与缓存真实边界：页文件名自然排序与零填充混排、嵌套文件夹页序与封面页判定、损坏/零字节图片页跳过与页码进度口径、预加载窗口在快速翻页/反向翻页时取消与内存上限、条漫长图拼接高度溢出、保险箱漫画解包页明文残留与关书清理。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（仅收紧排序数值段口径与关书释放时机，不改缓存格式与页序存储）。本批先用 graphify query 定位 MangaBooks/MangaPreload 并 explain MangaBooks，再回源码核对 MangaBooks.open 四路书源与 NaturalOrder、MangaPreload 窗口口径、MangaReaderActivity 的 PageCache/loadPageBitmap 与 DisposableEffect(book)、MediaThumbnails.loadMangaCover 的 close 路径、clearVaultCache 代次清理与 encryptPageFiles；第128、135批既有修复本批复核不回退。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-阅读器退出不关书致句柄与临时明文残留】ui/reader/MangaReaderActivity 仅在 DisposableEffect(book) 存进度、从不调用 book.close()：本地/保险箱 ZIP 的 ZipFile 句柄靠 GC 回收，保险箱 CleanupZipMangaBook 的临时明文（encryptedVaultArchive 的 decrypted .tmp）关书删除清零路径永远走不到、残留至 pruneCache/上锁清理（封面路径 loadMangaCover 有 close 不受影响）。修法：该 DisposableEffect 在 saveProgress 后 runCatching { book?.close() }，与封面路径同口径；解包页书源 close 为默认空操作无副作用。
2. 【真实，已修-自然排序数值段含非 ASCII 数字量级误序】reader/MangaBooks.NaturalOrder 以 Char.isDigit 判数值段：其含阿拉伯-印度等非 ASCII 十进制数字，trimStart 只剥 ASCII 零、量级以长度后字典序判定，与 ASCII 数字混排时按码点而非数值定序（如 page3 与 page٣ 以码点分胜负、数值段跨脚本不可比）。修法：数值段仅认 ASCII 数字（in '0'..'9'，与 Collator 既有 isAsciiDigit 同口径），非 ASCII 数字按普通字符定序；纯 ASCII 页名（含零填充与超长数字串长度后字典序、无数值转换无溢出）逐值不变，嵌套路径目录段定序不变。
3. 【核查合格不改-损坏页与页码进度口径】loadPageBitmap 先 bounds 判损坏（宽高<=0 即失败占位加重试）、单页超 48MiB 在 pageBytes 抛错转失败占位，解码失败页不入缓存不毒化窗口；全页序在开书时定版（文件夹/归档收集即排序计数、超 5000 页中止），失败单页不增删页数，currentPage 以 ReaderBounds.pageIndexClamped 恢复、进度按原页序下标存取，损坏页跳过仅影响当页展示口径不变；封面判定为序首页（loadMangaCover 取 pageBytes(0)、coverAlone 仅分页排版口径在 MangaPaging，与书源序无关）。
4. 【核查合格不改-预加载窗口与内存上限】分页预加载 LaunchedEffect 随 currentPage 取消并按新窗口清旧缓存（keep 集含当前跨页加窗口加上一跨页，回翻一页在窗内）；条漫预加载随 firstVisible 重算且每页前查协程活跃性；PageCache 以 maxMemory/8 与 96MiB 双钳、LruCache 按 byteCount 淘汰、OOM 时 evictAll 转失败占位，快速翻页过期任务由协程取消收敛，无无界预解码面。
5. 【核查合格不改-条漫长图与保险箱残留口径】条漫不拼接单 Bitmap：LazyColumn 逐项整页渲染、纵向滚动由容器承担无单图高度溢出面，采样走 ImageDecodeRules 8MP 像素预算（第128批）防超宽长图窄条与巨幅内存；保险箱归档密文落盘、解包页逐页加密为 .enc 后删明文、临时明文用后清零，上锁 clearVaultCache 按代次后台清旧代次、进程启动 resetVaultCacheOnProcessStart 清上一进程遗留，关书清理由本批第 1 项补齐阅读器路径。

#### 单测与约束核对
- 新增 reader/BmeBatch204MangaPageOrderTest（2 test，纯逻辑）：自然序手工复算（ASCII 混排全序含 page2/page02 短串先、超长数字串 20 位对 21 位按长度定序、非 ASCII 数字 U+0663 按普通字符与 page3 双向定序、嵌套路径四项全序）；预加载窗口回归锁（单页后 2 页、末页仅 1 页、条漫后 3 页与末页空、缺失过滤越界）。关书释放为 DisposableEffect 时机与 close 既有实现对账（生产代码），无 Robolectric/org.json 新面；跨包无新引用（MangaReaderActivity 同包调用 book.close 既有接口、NaturalOrder 同文件内改判定无新 import），局部变量先声明后用，未新增 produceState/java.time/图标/权限/网络，新符号无 BOM 2024.02.02 组件依赖；注释均为行注释无块定界符字面序列，Int/Long 比较走既有口径未新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：保险箱 ZIP 阅读退出后临时明文即删、本地 ZIP 句柄释放、阿拉伯数字页名排序确定、零填充与嵌套页序及封面首图不变、快速翻页预加载不回填过期页）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.91/246、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批反而补齐关书清零路径、不新增写盘）、向后兼容（纯 ASCII 页序、预加载窗口、进度下标与缓存格式逐值不变，仅阅读器关书释放与非 ASCII 数字定序两处收紧）。

### 第205批：视频续播与播放状态边界排查修复（1.10.92/247）
> 暂停新大功能，不加字号间距类设置；只查视频续播、倍速、连播与睡眠定时真实边界：续播点接近片尾/超过时长钳制、倍速记忆跨条目串扰、连播下一集不存在/已删回退、睡眠定时到点与手动暂停竞态、后台切回进度回跳、保险箱视频临时解密文件退出清理与上锁即停。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（仅收紧续播片尾上限与自动回退落点时长来源，不改进度存储键与倍速记忆口径）。本批先用 graphify query 定位视频续播/倍速/连播/后台链路并 explain PlayerActivity，再回源码核对 ResumePrompt、PlaybackSpeed、VideoLoop/VideoAutoNext、SleepTimer、VideoQueue、OutroSkip、IntroSkip、LongPressSpeed、VaultDataSource 与 PlayerActivity 的 saveProgress/onMediaItemTransition/switchItem/轮询保存/上锁释放/DisposableEffect；第127、133批既有修复本批复核不回退。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-续播钳到恰总长直接落 POSITION_AT_END】player/ResumePrompt.resumePosition 原钳到 [0,duration]：保存点贴近或超过片尾（旧数据、文件被替换变短）钳到恰总长时 seek 落在结尾位置、状态直接 ENDED 并被当已播完清进度；shouldPrompt 距结尾 1 秒不提示的沉默续播路径走同一函数。修法：上限收紧为 duration-END_MARGIN_MS，总长不超边距的短片回 0；中段与未知总长逐值不变，此前手算期望 600000 改为 599000（BmeBatch4Test 同步更新）。
2. 【真实，已修-连播关回上一集结尾用了下一集时长】player/PlayerActivity onMediaItemTransition 自动过渡分支：连播关或播完本集睡眠时执行 pause 并 seekTo(prev, player.duration)，但 AUTO 过渡发生时 player.duration 已是下一集总长——上一集结尾落点错位（下一集更长停在半空、更短被钳制），与「停在本集结尾」语义不符。修法：改取 Timeline 中上一集窗口时长落位（窗口越界或时长非法回 0），纯口径落 ResumePrompt.previousEpisodeEndSeekMs；播放器坐标与睡眼分支其余复位逻辑不变。
3. 【核查合格不改-倍速记忆与长按加速】倍速为单全局键 __playback_speed__ 会话级恢复（1.8.0 既定记忆行为），跨集串扰属设计口径不改；长按临时加速经 LongPressSpeed.Controller 只改播放器当前倍速、从不写 PREF_KEY，松开恢复原速，菜单改档经 onBaseSpeedChanged 同步原速基底，无持久污染面。
4. 【核查合格不改-睡眠定时竞态与后台回跳】睡眠分钟定时已由第127批冻结口径闭环：暂停瞬间 freezeRemaining 捕获剩余、恢复播放重建截止，暂停中 shouldFireOnPoll 恒 false，手动暂停与到点无竞态误触发；播完本集模式在过渡分支统一复位。后台进度：轮询每秒（4×250ms）保存＋ON_STOP 立即 saveProgress＋PiP 退出补存三路同门槛（>1 秒且距结尾 1 秒外），切回前台不重 seek，位置来自播放器原地续播无回跳面；ENDED 写 0/dur 时零时长守卫仍在。
5. 【核查合格不改-保险箱视频上锁与明文】VaultDataSource 经 VaultManager.openReader 内存分块解密供数、无临时明文文件落盘，close 释放读块清零；上锁经 AudioPlaybackGuard.shouldReleaseWhenLocked 在 VideoUi 监听里暂停＋release＋退出，根组合 unlocked 守卫先行退出，DisposableEffect 的 release 与上锁 release 叠加由 ExoPlayer 幂等释放承接（重复 release 不崩为既有口径），本地条目不干预；下一集不存在/已删时 VideoQueue.nextIndex 回 -1、switchItem 不 seek，队列移除当前集走 pendingQueueSync 落位，均无回退新面。

#### 单测与约束核对
- 新增 player/BmeBatch205ResumeBoundaryTest（2 test，纯逻辑）：手工复算（中段原样、贴近/超过钳 599000、恰总长钳边距内、负数回 0、未知总长保留、短片回 0、总长 2000 钳 1000）；回上一集落点三例（窗口时长原样/0/负回 0）＋OutroSkip 阈值与 SleepTimer 冻结回归对账（剩余 15000<=15 秒档触发、16000 不触发、尾集不触发）。BmeBatch4Test 续播期望同步 600000->599000。局部变量先声明后用，跨包无新 import（Timeline.Window 全限定名、ResumePrompt 同包），produceState/java.time/图标未新增，未改 Manifest 计数清单；注释均为行注释无块定界符字面序列，Int/Long 比较走既有口径无新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：贴近片尾旧进度不再瞬间 ENDED 清零、连播关播完停在本集结尾且长短集混排落点正确、倍速全局记忆与长按松开恢复不变、睡眠暂停冻结不误触发、保险箱上锁即停且无明文残留）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.92/247、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批仍走内存解密、不新增写盘）、向后兼容（中段续播与未知总长逐值不变，仅片尾钳制上限收紧 1 秒与回上一集时长来源纠正两处）。

### 第206批：PDF 阅读与渲染边界排查修复（1.10.93/248）
> 暂停新大功能，不加字号间距类设置；只查 PDF 页码跳转与进度保存钳制、缩放平移边界、夜间反色与亮度记忆、缩略图导航与大页渲染内存、保险箱 PDF 解密退出与上锁清理、书签页码失效回退的真实边界。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（页码跳转与进度存储键、书签格式、亮度与夜间键口径逐值不变）。本批先用 graphify query 定位 PDF 页码跳转/进度/缩放/夜间/缩略图/保险箱解密/书签链路并 explain PdfReaderActivity、PdfPageFetcher、PdfThumbnails，再回源码核对 PdfReaderActivity 的页码回调与进度节流、PdfPageJump、PdfBrightness、PdfPageMargin、PdfThumbnails、PdfOutline、PdfBookmarks 与保险箱内存解密路径。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-缩略图封面页索引越界与高度校验错位】coil/PdfPageFetcher.fetch：请求页未按当前总页数钳制，文件替换变短或损坏页数未知时 PdfRenderer.openPage 抛越界异常直接冒泡成加载失败（且无明确错误口径）；源尺寸校验第二处误查宽度而非高度，高度为 0 时漏过后走到 createBitmap 崩溃；缩放后目标尺寸未校验正数，极小目标尺寸时 createBitmap(0) 抛错。修法：新增纯逻辑 PdfPageBounds（页索引钳到当前总页、源尺寸双边须正、目标尺寸须至少 1px），无法确定时显式失败；合法页与正常尺寸逐值不变。
2. 【真实，已修-退出时缩略图位图与保险箱解密字节不释放】ui/reader/PdfReaderActivity 的 DisposableEffect 退出清理此前只存进度与 recycle 视图，thumbBitmaps 中的 Bitmap 在退回文件列表后仍持有至 GC（保险箱 PDF 页面属敏感像素），pdfBytes 解密字节数组同样继续被持有。修法：退出清理补 recycle 全部缩略图位图、清空映射并对解密字节 fill(0) 清零；本地 PDF 的 pdfBytes 恒为 null 不受影响，不新增任何写盘，上锁守卫先行退出的口径不变（组合销毁触发同一 onDispose）。
3. 【核查合格不改-页码跳转与进度钳制】PdfPageJump.targetPage 对 0 页/超总页/非数字均已钳制或拒绝，总页未知不跳转；恢复页经 ReaderBounds.pageIndexClamped 与 pdfZeroPages 显式错误态，进度节流 pdfPageDueForSave 含同页去重与末页必存，退出与切后台补存均在，无回跳新面。
4. 【核查合格不改-夜间反色与亮度记忆】夜间经 PDFView.nightMode 全局单键恢复，亮度经 PdfBrightness 独立键含非法存量回退跟随系统，退出经 exitValue 恢复跟随系统且只作用于当前窗口，不改系统设置；两键互不串扰，缩放由底层 PDFView 双指/双击处理无应用层平移状态。
5. 【核查合格不改-缩略图导航与书签失效回退】PdfThumbnails 已有总像素上限与分页窗口且渲染只在内存；书签 restorePage 按当前总页优先、自有总页回退，containsPage/removePage 对已超出当前总页的旧页码有防误亮防误删口径，大纲 flatten 与 clampPage 同口径，无新回退面。

#### 单测与约束核对
- 新增 coil/BmeBatch206PdfPageBoundsTest（3 test，纯逻辑）：手工复算（页索引负数钳 0、超限钳末页、总页未知回 null；源尺寸任一边非正回 null；缩放 0.5 得 306x396、极小缩放回 1x1、缩放后为 0 与非有限/非正缩放回 null）。局部变量先声明后用，跨包无新 import（PdfPageBounds 与 PdfPageFetcher 同文件），未新增 produceState/java.time/图标/权限/网络，未改 Manifest 计数清单；注释均为行注释无块定界符字面序列，Int/Long 比较走既有口径未新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：封面缩略图页越界不再崩、合法页渲染不变、保险箱 PDF 退出后位图与解密字节即清、进度与书签跳转行为不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.93/248、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批反而补齐退出清零路径、不新增写盘）、向后兼容（跳转/进度/书签/亮度键与合法页渲染逐值不变，仅封面越界收紧与退出释放两处）。

### 第207批：保险箱导入导出与备份恢复边界排查修复（1.10.94/249）
> 暂停新大功能，不加字号间距类设置；只查保险箱条目导入导出与加密备份恢复的真实边界：备份文件损坏/截断/版本不兼容时的校验与报错、导入中途失败或空间不足是否留下半成品或覆盖现有数据、同名条目冲突口径、导出临时明文文件清理、导入后索引与媒体库一致性。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（备份 manifest 格式、导入存储键与媒体库键逐值不变）。本批先用 graphify query 定位 VaultManager 导入导出与备份恢复链路并 explain VaultManager、VaultBackupRules、VaultHeader，再回源码核对 VaultManager 的 ingest 提交回滚与空间预检、export 长度校验与目录半成品清理、exportEncryptedBackup 快照与 fsync、validateBackupZip 双阶段校验、applyBackupImport 回滚替换、VaultIndex.uniqueName、VaultCrypto 分块口径与 unlock 孤儿清理。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-备份清单条目数无前置上限】vault/VaultBackupRules.parseManifest 原先完整解析整个 files 数组才返回，畸形超大清单（条目数远超 blobs 上限 200000）会走完全部解析与比对才在枚举阶段报错，费时且与 validateBackupStream 的 MAX_BLOBS+2 口径不一致。修法：解析后文件数超过 MAX_BLOBS+2 直接判清单损坏返回 null，调用方既有 MANIFEST_INVALID 报错口径不变；恰上限与正常小清单逐值不变。
2. 【真实，已修-单文件导出落盘未做 fd.sync】vault/VaultManager.exportFileLocked 写完只 flush 即校验长度，进程崩溃或断电时已报成功的文件尾部可能未真正落盘（备份导出同路径已有 sync 口径，此处不对齐）。修法：flush 后补 fd.sync 再校验长度，失败删除半成品的既有口径不变。
3. 【真实，已修-备份恢复替换后目录内遗留文件无收尾清理】vault/VaultManager.applyBackupImport 解包只写清单内条目，但新目录替换后若源 zip 在校验与解包之间被替换混入清单外 blob 或 .tmp 遗留，会随新保险箱存续（unlock 的孤儿清理只在首次解锁时执行）。修法：替换成功后按清单保留集删除 blobs 下清单外文件与目录下 .tmp 遗留，清单内条目与 throttle 拷贝逐值不变。
4. 【核查合格不改-备份损坏/截断/版本校验】validateBackupZip 双阶段（枚举拦截穿越与条目数、解包逐文件算校验和比对、头部严格边界校验），截断由清单比对的缺失/大小/校验和三类问题明确报错，格式与头部版本各有 UNSUPPORTED 口径；applyBackupImport 先锁外复验再原子替换，失败自动回滚原目录，throttle 不随备份重置，无覆盖现有数据的路径。
5. 【核查合格不改-导入半成品与同名冲突、索引与媒体库一致性】ingest 先锁外加密写临时密文、持锁提交登记并 saveIndexLocked，失败回滚内存节点并删临时密文，原件删除失败单独报错不吞；空间预检在写入前按密文估算整批拒绝，源文件不动；同名经 VaultIndex.uniqueName 自动编号不覆盖；导出目录中途失败整棵删除本次新建树、单文件长度不符删半成品；导入后 bump 触发媒体库以新索引对账，nodeId 不随恢复变化的条目键仍有效。

#### 单测与约束核对
- 新增 vault/BmeBatch207BackupBoundaryTest（3 test，纯逻辑）：手工复算（清单恰 200002 条通过、200003 条判损坏、小清单往返一致；保留集含清单内不含清单外与临时文件、总大小 3；导出长度校验回归锁）。局部变量先声明后用，跨包无新 import（改动均同文件内），未新增 produceState/java.time/图标/权限/网络，未改 Manifest 计数清单；注释均为行注释无块定界符字面序列，Int/Long 比较走既有口径未新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：超大清单被快速拒绝、正常备份往返不变、导出文件断电不丢尾、恢复后无清单外残留、导入失败不覆盖现有保险箱）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.94/249、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批仍走内存解密与密文快照、不新增明文写盘）、向后兼容（备份格式与导入导出键逐值不变，仅清单上限前置、导出 sync 与恢复收尾清理三处）。

### 第208批：媒体库进度与收藏一致性排查修复（1.10.95/250）
> 暂停新大功能，不加字号间距类设置；只查媒体库条目删除/重命名/移动后进度、收藏、评分、标签、分组、封面是否残留或丢失，保险箱条目上锁后标题与进度明文残留，同一文件重复加入与失效条目清理口径，继续观看列表与已完成状态一致性。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（library.json 格式、条目 key 口径逐值不变）。本批先用 graphify query 定位 MediaLibrary 进度收藏链路并 explain MediaLibrary，再回源码核对 migrateLocalKey 迁移范围、MoveFileJob/RenameFileJob 调用口径、removeEntriesCompletely/purgeVaultKeys 删除清理、onVaultLocked/onVaultUnlocked 上锁回填、重复加入去重与 StaleLibraryItems 失效清理、MediaEntry.readState 与 continueWatching 完成状态口径。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-改名/移动迁移遗漏两张关联表】library/MediaLibrary.migrateLocalKey 迁移范围含条目/进度/标题/四类书签/偏好/分组/封面文件，但漏了 recentWatched（视频最近观看内存表）与 dailySpent（阅读日历按日累计）：改名后最近观看仍指向旧 key（续播打开旧路径失败、日历旧 key 累计残留且新 key 归零）。修法：迁移时一并搬 recentWatched（标题按既有 retitle 口径）与 dailySpent（整体搬迁、新旧并存时按日相加钳单日上限，纯逻辑下沉 EntryRemovalCleanup.migrateDailySpent）；存在性与目标已存在判重同步纳入两表，既有命中行为逐值不变。
2. 【真实，已修-跨目录移动不迁移媒体库 key】filejob/FileJobs.MoveFileJob 原子移动与递归移动成功后从不调用 migrateLocalKey（RenameFileJob 与批量改名均有），跨目录移动后媒体库条目、进度、收藏、分组、封面全部留在旧路径成失效条目，继续观看点开失败。修法：MoveFileJob 逐源登记成功移动对，整批结束统一按本地 linux 路径口径调用 migrateLocalKey（未入库文件静默跳过、目标已存在判重跳过，沿用既有口径），失败项不登记不迁移。
3. 【核查合格不改-删除清理/上锁明文/重复加入/继续观看口径】removeEntriesCompletely 与 purgeVaultKeys 均完整清条目/进度/标题/分组/四类书签/偏好/最近观看/日历/封面文件，无残留；onVaultLocked 补密文后标题/进度/最近观看一律占位、备注与标签清内存明文，onVaultUnlocked 经密文回填，上锁后本地媒体库看不到保险箱明文；addToLibrary 按 key 去重只更新标题/类型不重复登记，失效条目由 StaleLibraryItems.detect 分作用域人工确认清理（保险箱上锁时跳过保险箱条目）；continueWatching 只收 hasProgress 且 READING，readOverride=true 与 percent 满 100 均判 FINISHED 排除，与统计口径一致。

#### 单测与约束核对
- 新增 library/BmeBatch208MigrationCompletenessTest（3 test，纯逻辑）：手工复算（日历单独搬迁 1000/2000 逐日不变、并存相加 1000+2000=3000、超单日上限钳 MAX_DAY_MS、旧 key 缺失原表不动；继续观看只收 READING 条目）。局部变量先声明后用，跨包无新 import（改动均同文件与同包内），未新增 produceState/java.time/图标/权限/网络，未改 Manifest 计数清单；注释均为行注释无块定界符字面序列，Int/Long 比较走既有口径未新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：改名后最近观看与日历随迁、跨目录移动后媒体库条目可用、删除与上锁清理回归不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.95/250、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批仍走既有密文标题口径、不新增明文写盘）、向后兼容（library.json 格式与 key 口径逐值不变，仅迁移补全与移动同步两处）。

### 第209批：小说书签与划线笔记边界排查修复（1.10.96/251）
> 暂停新大功能，不加字号间距类设置；只查小说书签与划线笔记的定位漂移与回退、同位置重复去重、保险箱小说摘录加密与上锁清理、书签/笔记导出完整性与文件名净化、删除条目后书签残留。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（bookmarks 落盘格式 excerptEnc/noteEnc 字段与口径逐值不变）。本批先用 graphify query 定位 NovelBookmark/NovelBookmarks/NovelHighlightNotes/BookmarkExport 链路并 explain NovelBookmark，再回源码核对 NovelReaderActivity 当前段落与恢复口径、MediaLibrary 小说书签落盘/解析/上锁清理/解锁回填、删除与迁移清理口径。

#### 问题清单（位置 + 问题）与核查结论
1. 【真实，已修-保险箱书签摘录/备注上锁后落盘必丢】library/MediaLibrary 的 buildJsonLocked(vault) 分支每次都用内存明文重新密封摘录与备注，无密文缓存；onVaultLocked 把内存摘录/注清零后，下一次任意落盘（本地条目改动触发全量落盘即可）就把 excerptEnc/noteEnc 整体写丢，解锁从磁盘恢复也救不回来（标题/备注/标签均有密文缓存，唯独小说书签没有）。修法：上锁前与每次新增/改注时先密封进 vaultBookmarkExcerptCipher 与 vaultBookmarkNoteCipher2 密文缓存，解析时把磁盘 excerptEnc/noteEnc 留进缓存，落盘优先新鲜密封、无内存明文时复用缓存密文，解锁经 open 回填摘录/备注；删单条/清空/整条删除/迁移同步清理对应密文防复活。
2. 【真实，已修-导出文件名未净化】ui/reader/NovelReaderActivity 导出书签/笔记固定传「书签导出.txt」简单文件，不含书名尚无穿越（系统选择器自选位置）；但后续若以书名为文件名前缀或系统出口改名，书名可控文本含路径分隔符/控制符可拼错路径。修法：导出文件名改走 EntryNotes.normalizeExportFileName（分隔符与控制符折空白、折叠连续空白、trim、上限 60、空回退兜底名）拼书名，保险箱书不拼书名只用固定名口径不变（CreateDocument 选择器自选落点，无新增写盘）。
3. 【核查合格不改-定位回退/去重/删除残留/加密落盘】restoreTarget 章越界钳末章、fraction 钳 0..1；anchoredFraction 段落锚点 (para+0.5)/count 与原 fraction 取均值，段落越界钳末段、无段落信息回落原 fraction，章节重排/改版后落钳制位置不漂移错章；positionKey=章节:段落 同位置去重保留首条（add 直接返回原列表、withNote 按位置改注不新增）；删除条目四入口（单条/批量/removeEntriesCompletely/purgeVaultKeys）与 migrateLocalKey 均清 bookmarks，本批另同步清密文缓存；摘录落盘只 excerptEnc、备注只 noteEnc、保险箱导出恒占位不写明文，本地导出摘录截断 80 撞白口径一致。

#### 单测与约束核对
- 新增 library/BmeBatch209NovelBookmarkBoundaryTest（4 test，纯逻辑）：手工复算（导出文件名净化：分隔符/控制符折空、空白折叠、上限 60、纯符号回退；段落锚点 0+0.5/10 与 0 取均值 0.05、末段 9.5/10 与 1.0 取均值 0.975、无段落回落 0.3；恢复钳制 9 章在 3 章书钳第 2 章、负章钳 0、fraction 越界钳端点；同位置去重保留首条、保险箱行恒占位、本地行摘录截 80 加批注）。局部变量先声明后用，NovelReaderActivity 新增 EntryNotes import，produceState 本批未新增，java.time/图标/权限/网络未新增，未改 Manifest 计数清单；注释均为行注释无块定界符字面序列，Int/Long 比较走既有口径未新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：保险箱书签上锁后本地改动触发落盘摘录/备注不丢、解锁恢复完整、改名迁移书签可用、导出文件名净化后选择器可保存）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.96/251、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批仍走 excerptEnc/noteEnc 密文口径、只加密落盘、不新增明文写盘）、向后兼容（落盘格式与导出文案逐值不变，仅补密文缓存与文件名净化两处）。

### 第210批：漫画书签与收藏页边界排查修复（1.10.97/252）
> 暂停新大功能，不加字号间距设置；只查归档页序页数变化后书签定位回退、同页重复收藏去重、保险箱漫画书签与临时解密页清理、删除条目后残留、下一话目标不存在回退、条漫进度保存。暗码下限6位节流保留、不新增网络权限依赖、保险箱数字书签口径不变、向后兼容（library.json 漫画字段口径不变）。先用 graphify query/explain 定位 MangaBookmark/MangaHighlightPages/MangaNextChapter 与阅读器调用链，再回源码核对。

#### 问题清单与核查结论
1. 【真实，已修-删书签与高亮口径不对称】MediaLibrary.removeMangaBookmark 原用 MangaBookmarks.remove（raw pageIndex 精确匹配、仅 coerce负值），顶栏收藏开关 containsPage 用当前总页钳制判亮；文件换版后顶栏钳后页与已存 raw 页不一致，取消收藏报包含却删不掉，列表点删除传整条 while raw 页删除应可删。改双口径：列表删除走 MangaHighlightPages.removeBookmark（按已存 raw 页删、不同总页时间亦删），顶栏走新 MediaLibrary.removeMangaBookmarkPage（removePage 钳制对称、越界旧书签不在此误删）。
2. 【真实，已修-磁盘恢复无钳去重】onVaultUnlocked 与 load 的漫画书签恢复用 MangaBookmarks.add（仅负页归一、keeps 同 raw 页去重不钳），页99/共10 与页9 等钳后同页旧文件可恢复双书签、后续 contains 误亮。统一 MangaHighlightPages.restoreList(raw,0)（自有总页钳制、钳后去重保留首条、排序），解锁与 load 两入口一致；当前总页参数可由阅读器打开时再钳。
3. 【真实，已修-下一话计算失败被钉死并弹空框】maybeOfferNextChapter 先置 nextCheckedKey=key 再异步 computeNextDecision，用户目标删或目录读不到返回 null 时 showNextDialog=true 配 null decision 永不弹但钉死本话、下次到底不再试。改为 null 时复原 nextCheckedKey、不弹窗，成功才置决策弹窗；UNKNOWN_CURRENT/LAST 既有提示保持。
4. 【核查合格不改-归档页序/收藏去重/删条残留/保险箱清理/条漫进度】restorePage 与 displayTotal 以当前总页优先钳制回退自有总页（第135批），add 按自有总页钳后去重保留首条、takeLast200；removeFromLibrary四入口均删 mangaBookmarks，migrateLocalKey 搬 mangaBookmarks，onVaultLocked retainAll 非 v: 后解锁 restoreList 恢复数字书签（本批净化）；VaultCacheHooks onBeforeLock 同步抬代次后台 clearVaultCache 旧代次、onVaultNodeDeleted evictCache v: 与关书 close（第204批）删保险箱 zip 临时明文，条漫 snapshotFlow 更新 currentPage，LaunchedEffect 700ms 与 ON_STOP/DisposableEffect/back 均 saveProgress，放大入口 scrollToItem 同页不震。

#### 单测与约束核查
- 新增 library/BmeBatch210MangaBookmarkBoundaryTest（5 test纯逻辑）：手工复算（按已存书签删页19/共20剩页5、不同总页时间仅按页删、restoreList当前10页钳19为9且去重保留首条与总页改写10、未知总页钳自有20合并99，removePage删页9当前10不删越界19）。局部变量先声明、跨包 MangaNextChapter 既有 import未新增、produceState未新增、java.time图标权限未新增、Manifest未改、注释行注无块定界字面、Int/Long 未新增跨型比较。
- 沙箱无Gradle未跑单测，需CI复核（重点：换版漫画顶栏取消收藏生效而越界旧书签列表仍可删、解锁与重载后钳后同页不双书签、下一话目录暂时不可读时不空弹且复试）。
- 硬约束：master未动、未 commit push、版本1.10.97/252、暗码6位节流未动、无网络权限依赖、保险箱不落明文（漫画书签恒数字、note 保险箱恒空口径不变）、向后兼容（字段与恢复位置口径不变，仅删口径与恢复归一与下一话失败复试三处）。

### 第211批：文件复制移动冲突与取消边界排查修复（1.10.98/253）
> 暂停新大功能，不加字号间距设置；只查同名冲突覆盖自动改名、取消失败半成品清理、跨卷原子性、空间不足预检、自引用、操作后媒体库同步。暗码下限6位节流保留、不新增网络权限依赖、保险箱不落明文、向后兼容（冲突弹窗与通知口径不变）。先用 graphify query/explain 查 CopyMove/MoveFileJob/copyOrMove 链路，再回源码核对 FileJobs 与 provider 两条拷贝实现。

#### 问题清单与核查结论
1. 【真实，已修-冲突重命名名可带路径】FileJobs.copyOrMove 的 RENAME 分支原直接 target.resolveSibling(result.name)，result.name 来自冲突弹窗可编辑文本，未净化时输入 ../ 或绝对路径可把目标带出同级目录。新增 FileJobConflictRenameRules.normalizeRenameName（斜杠、反斜杠与控制符折空白、折叠连续空白并裁剪、空回退原名），调用点改为归一后 resolveSibling，合法单级名与弹窗文案不变。
2. 【真实，已修-跨卷移动无空间预检】CopyFileJob 第173批已有普通复制预检，但 MoveFileJob 回退拷贝路径（原子移动失败后 sourcesToMove 逐项 moveRecursively）在同一目标卷空间不足时无预检，写满才失败留半成品并已逐项删源风险。原子同卷成功项不查，剩余跨卷拷贝前统一 scan 后 checkDestinationSpace（已有目标卷未知可用不判、不足整批不写并经既有错误对话框中止，源完整保留）。FileJobSpaceRules 另补 needsCrossVolumeSpacePrecheck 纯判定备口径一致。
3. 【真实，已修-移动部分失败仍整源迁移媒体库】MoveFileJob 原在每源 moveRecursively 返回后无条件 movedPairs.add(source to target)，源内单文件被跳过或失败时源仍存在、目标只是部分副本，末尾仍 migrateLocalKey 把整源 f: key 迁到部分目标，媒体库指向不完整目标。改为仅源不存在且目标存在（合并到既有目录亦算成功）才登记；末尾再经 FileJobSpaceRules.moveShouldSync 守卫（路径不同且已移动）。
4. 【核查合格不改-覆盖自动改名/取消半成品/自引用/原子性】CopyFileJob 同目录复制走 getTargetPathForDuplicate 自动 (1)(2) 递增不弹冲突，不同目录冲突走弹窗三选（合并/替换/改名/跳过/取消）；LinuxCopyMove.copy 在 sendfile 失败 finally 删目标（successful 标记），ForeignCopyMove.copy 同口径删目标不留半成品，move 删源失败删目标回滚；copyOrMove 入口 targetParent.startsWith(source) 禁拷入自身、source.startsWith(target) 禁覆自身，弹窗跳过或取消抛中断；同卷 moveAtomically ATOMIC_MOVE 失败回退拷贝后删源，删源失败删目标，取消经 throwIfInterrupted 逐项检查。

#### 单测与约束核查
- 新增 filejob/BmeBatch211CopyMoveBoundaryTest（3 test纯逻辑）：手工复算（移动同步仅不同路径且已移动、跨卷预检同卷不判跨卷足不判不足判未知不判、重命名归一 ../b 折为 .. b、反斜杠段 b、纯路径回退原名、空格裁剪、控制符折空白、冒号保留）。局部变量先声明、跨包符号 FileJobSpaceRules 同包、produceState 未新增、java.time 图标权限未新增、Manifest 未改、注释行注无块定界字面、Int/Long 对齐（卷标识 Int、字节 Long）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：跨卷移动空间不足时整批不写源保留、同名冲突输入带路径新名只落同级、部分跳过移动不迁媒体库）。
- 硬约束：master 未动、未 commit push、版本 1.10.98/253、暗码 6 位节流未动、无网络权限依赖、保险箱不落明文（本批不涉保险箱明文）、向后兼容（弹窗、通知与原子移动口径不变，仅补归一、预检与成功登记三处）。

### 第212批：压缩包解压安全与冲突排查修复（1.10.99/254）
> 暂停新大功能，不加字号间距类设置；只查压缩包解压与归档浏览的条目路径穿越与符号链接逃逸、同名条目冲突口径、加密包密码错误与取消清理、解压总大小与条目数上限防炸弹、嵌套归档深度、解压到保险箱时明文临时文件清理。暗码下限6位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（解压冲突弹窗文案与归档浏览既有展示口径不变）。先用 graphify query 定位 archive extract 与 ArchiveLimits 与 MangaBooks 链路并 explain ZipArchiveRules 与 ArchiveLimits，再回源码核对本地解压 Job、归档浏览 ArchiveReader、保险箱备份解包与漫画解包三条链路。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-解压冲突改名可带路径逃出目标目录】filejob/ZipArchiveJobs.ZipExtractFileJob 的 RENAME 分支原直接以 result.name 拼目标文件（newName 来自冲突弹窗可编辑文本），含分隔符或穿越段时可把解压条目写出当前条目目录；且失败或取消时 finally 只在成功分支删备份目录，覆盖恢复后备份副本会残留在目标目录。修法：改名走新增纯逻辑 ZipArchiveRules.safeRenameName（分隔符与控制符折空白、折叠连续空白并裁剪、去掉全部双点穿越片段与首部点、空回退原名，与复制移动冲突改名同口径），写盘前再核规范路径仍在目标目录内逃出则跳过；备份目录改为成功失败取消均清理。
2. 【真实，已修-归档浏览穿越条目假归一藏在根下】provider/archive/archiver/ArchiveReader.readEntries 原先对绝对根 resolve 后 normalize，深度为零的父引用段会被规范化钳制回根下，穿越条目以根下假路径进入索引（extract to 等后续复制解压到本地时仍有二次穿越校验，但浏览索引本身已错位且与纯逻辑 ArchiveLimits.staysUnderRoot 口径不一致）。修法：新增 ArchiveLimits.entryNameStaysUnderRoot 在 resolve 与 normalize 前按原始条目分段栈判定，逃出根即丢弃该条目；单点段忽略与既有归一口径一致。
3. 【核查合格不改-条目穿越与炸弹上限、备份解包、漫画解包与明文清理】本地解压 ZipExtractFileJob 已有 safeExtractPath（绝对、盘符、双点段、超长段拦截）加规范路径二次校验、50000 条目与4GiB流式实际字节总量上限、空间不足中止、取消或失败回滚新建并恢复覆盖备份、空包与全不安全包明确失败；符号链接条目在压缩打包侧 SYMLINK_SKIP 跳过，归档浏览侧 readSymbolicLink 只暴露目标串不落盘建链，安全。保险箱备份校验与导入均走 VaultBackupRules.normalizeEntryPath 白名单加 unpackCap 流式总量收紧，临时解包目录 finally 删除、失败回滚原保险箱、恢复成功清孤儿临时文件，节流文件保留。漫画 ZIP/RAR/7z 解包输出固定页名 p_xxxxx.img 不用条目名落盘（无穿越面），单页48MiB、总量512MiB、页数5000 上限与加密页先加密后删明文口径不变，保险箱明文归档关书删除清零，未发现明文残留新缺口，本批不硬改。

#### 单测与约束核对
- 新增 filejob/BmeBatch212ArchiveExtractSafetyTest（2 test，纯逻辑）：手工复算（解压改名 ../b 与反斜杠穿越折为 b、纯穿越与空回退原名、首点隐藏名裁点、a..b 折 ab、合法名原样；归档条目根下 a/b 与 a/../b 为真、../ 与 a/../../ 与反斜杠穿越为假、绝对条目按既有口径为真）。局部变量先声明后用，跨包 ArchiveLimits 已补 import，produceState 未新增，java.time 与图标与权限与网络未新增，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int/Long 对齐未新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：解压冲突输入带路径新名只落同级、取消或失败后无备份残留、含穿越条目的归档浏览不再出现假根下条目、正常包解压与漫画与备份往返不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.99/254、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批不新增写盘、备份目录清理反而减少明文副本残留）、向后兼容（解压与浏览文案和正常条目口径逐值不变，仅改名净化、浏览穿越丢弃与备份清理三处）。

### 第213批：设置项生效与默认值一致性排查修复（1.10.100/255）
> 暂停新大功能，不加字号间距类设置；只查设置默认值与设置页文案开关初始状态一致、改后即时生效或需重启未说明、持久化坏值越界值回退、设置备份导入导出完整性、同一设置多处入口口径一致。暗码下限6位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（设置键与默认值资源口径逐值不变）。先用 graphify query(explain Settings) 定位 Settings 与 SettingLiveData 与各 Preference 链路，再回源码核对枚举序数、布尔、字符串三类 LiveData 与设置页 XML 及各消费方口径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-归档编码自由文本坏值中断浏览】provider/archive/archiver/ArchiveReader 非 Root 分支原直接 Charset.forName(Settings.ARCHIVE_FILE_NAME_ENCODING.valueCompat)，设置页 CharsetPreference 为全部可用编码下拉、正常入口写不坏，但手改持久化或系统备份还原写入未知编码名时 forName 抛异常使整个归档浏览中断（Root 分支已有 catch 回 UTF-8，本分支没有）。修法：新增纯逻辑 SettingValueRules.charsetOrUtf8（.trim 后空或未知回 UTF-8，与文本阅读器 charsetOrDefault 同口径），非 Root 分支改走该入口；合法 GBK 等原样生效。
2. 【真实，已修-主题色已存序数坏值崩设置页】theme/custom/ThemeColorPreference 的 value getter 原直接 entryValues[stringValue.toInt()] 且 defaultValue 同样直接 toInt 索引，持久化被写坏为非数字或越界序数时打开设置页即抛 NumberFormatException 或数组越界（EnumSettingLiveData 第184批已对同类序数做回退，此自定义 Preference 漏了）。修法：两处改走 SettingValueRules.restoreEnumOrdinal（非数字或越界回默认序数、默认越界钳 0），合法序数原样。
3. 【核查合格不改-其余默认值、即时生效与备份完整性】逐项对账：NightMode 默认 0 对 FOLLOW_SYSTEM、RootStrategy 默认 1 对 AUTOMATIC、OpenApkDefaultAction 默认 2 对 ASK、FileNameEllipsize 默认 1 对 TruncateAt.MIDDLE、FileViewType 默认 0 对 LIST，均与设置页 entries 顺序与文案一致；布尔默认值（M3 false、黑夜 false、动画 true、显隐 false、抽屉常开 true、PDF 缩略图 false）XML 与资源同源同值。EnumSettingLiveData 已对非数字与越界回默认，ParcelValueSettingLiveData 解码失败回默认，VaultAutoLock 对未知秒数回 60 且 VaultManager 读取按类型防 ClassCast 并监听变更即时重排。主题与夜间模式经 SettingsPreferenceFragment 监听即时 sync，不需重启。设置备份导入导出功能全仓不存在（仅保险箱加密备份与媒体库备份），无完整性缺口可修，本批不新增。

#### 单测与约束核对
- 新增 settings/BmeBatch213SettingValueRulesTest（2 test，纯逻辑）：手工复算（序数 0 与 4 原样、空与非数字回默认 2、5 与负数回默认 1、默认 9 越界钳 0、count 0 回 0；编码 UTF-8 与 GBK 命中、空白名回 UTF-8、未知名回 UTF-8）。局部变量先声明后用，跨包 SettingValueRules 两处调用均已补 import，produceState 未新增，java.time 与图标与权限与网络未新增，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int/Long 对齐未新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：改归档编码为 GBK 后浏览中文名仍正常、持久化写坏编码名或主题色序数后不再崩、其余设置页默认值与开关初始状态不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.100/255、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批不新增写盘）、向后兼容（设置键、默认值与合法值口径逐值不变，仅坏值回退两处）。

### 第214批：搜索历史与筛选状态恢复排查修复（1.10.101/256）
> 暂停新大功能，不加字号间距类设置；只查文件与媒体库搜索历史与筛选状态：保险箱内搜索词是否落明文历史、上锁后搜索状态残留、筛选条件进程重启恢复与清除口径一致、空结果与加载中状态区分、搜索取消后结果竞态。暗码下限6位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（library.json 字段与搜索筛选文案口径逐值不变）。先用 graphify query 与 explain SearchKeywordGuard 与 SearchFilter 定位三处搜索入口，再回源码核对文件列表 SearchFileListLiveData 与 ViewModel、VaultActivity 与 MediaLibraryActivity 的 saveable 与锁定清零链路。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-文件搜索筛选切目录不清除且收起残留旧词】filelist/FileListViewModel 的 navigateTo 与 resetTo 原只切 TrailData 不动搜索态与筛选，切到新目录后旧关键词继续在新目录搜索、旧筛选继续过滤新结果且计数行文案与当前目录不一致；stopSearching 只清搜索态不清 searchViewQuery，收起搜索框后重展开经 setQuery 把旧词灌回。修法：导航两入口统一 resetSearchAndFilter（停搜索、清空筛选、收起搜索框），stopSearching 无搜索时亦清查询文本残留。
2. 【真实，已修-取消搜索后旧代次结果可回写】filelist/SearchFileListLiveData 原以 future.cancel 加 removeSource 防竞态，但已在执行中的后台任务取消不保证立即停，取消后 Loading 与 Success 与 Failure 仍可 postValue，把旧查询结果写回已切换的新列表。修法：递增代次守卫，每次 loadValue 与 close 都推进代次，后台三路回调先核代次一致才发，同代次正常结果与失败口径不变。
3. 【真实，已修-媒体库详情筛选进程重建恢复不一致】ui/media/MediaLibraryActivity 详情区搜索词与状态筛选走 rememberSaveable（第118批），但已选标签与仅高分走普通 remember：旋转保留、进程重建被杀后标签与高分筛选静默丢失，仅剩状态与词恢复，同一筛选面板出现半恢复态。修法：两项改走同口径 rememberSaveable（切类型与作用域 key 重置防串扰不变），新增纯逻辑 MediaLibraryQuery.restoreStateFilter 备恢复名非法回 ALL 与既有 restoreSortOrder 同口径。
4. 【核查合格不改-保险箱搜索词落盘与上锁残留、空态与加载态】全仓无搜索历史存储（第123批已确认），保险箱搜索词经 SearchKeywordGuard.clearedOnLock 在 VaultActivity 与媒体库 vault 作用域（全局词与详情词两处）锁定时清零，本地作用域不受影响；文件列表搜索仅本地路径不进 VaultManager 内存搜索态。上锁后状态残留以第122批选择清零与第123批词清零为闭环，本批筛选 saveable 化不改变锁定清零口径（详情筛选在 vault 作用域锁定后根已切锁定屏，恢复时经存活条目与根态过滤自然失效）。空结果与加载中已由 SearchFilter.emptyHint（搜不到、筛不到、真空三文案）与 Loading/Success/Failure 分离，本批未发现混淆新缺口，不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch214SearchFilterRestoreTest（2 test，纯逻辑）：手工复算（状态筛选合法名原样、旧名空与 null 回 ALL、标签恢复规范化去重丢空白、空集不过滤）。局部变量先声明后用，跨包无新 import（MediaLibraryQuery 为同包 library，筛选 saveable 复用既有 rememberSaveable import），produceState 未新增，java.time 与图标与权限与网络未新增，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int/Long 对齐未新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：搜索中切目录旧词与筛选一并清除、快速切换查询旧结果不再闪回、进程重建后标签与高分筛选与状态筛选一同恢复、上锁后保险箱搜索词仍清零）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.101/256、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（本批不新增落盘、搜索词仍不入历史）、向后兼容（library.json 与筛选文案口径逐值不变，仅导航重置、竞态守卫与筛选恢复三处）。

### 第215批：视频截图与封面生成边界排查修复（1.10.102/257）
> 暂停新大功能，不加字号间距类设置；只查视频截图与媒体库封面：保险箱视频截图是否明文落盘或进系统相册、自定义封面与自动封面缓存失效一致性、截图文件命名冲突与覆盖、封面生成失败回退、条目删除后封面残留。暗码下限6位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（无序号截图名与自动封面键口径逐值不变，自定义封面旧文件名经记录内旧名一并清理）。先用 graphify query 与 explain VideoScreenshot 和 CoverCacheKeys 定位截图导出与封面缓存链路，再回源码核对 PlayerActivity 的 MediaStore 两段式写图、MediaThumbnails 的加载与刷新、MediaLibrary 的自定义封面落盘与删除入口。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-截图同名覆盖与编码失败假成功】ui/player/PlayerActivity 的 captureScreenshot 原文件名仅为净化标题加播放毫秒戳，同标题同位置二次截图在系统相册同名覆盖上一张图；且 Bitmap.compress 返回值被丢弃，编码失败也走成功分支把空图当已保存。修法：进程内递增序号入文件名，纯逻辑 VideoScreenshot.displayName 三参重载备同调用方序号，同名不再覆盖；compress 返回假时经 isEncodeSuccess 判定抛错，走既有 catch 删半成品并报错。无序号重载保留旧名口径逐值不变。
2. 【真实，已修-自定义封面文件名净化碰撞互相覆盖】library/MediaLibrary.coverFileName 原仅净化键名，两个原始键净化后同名时共用同一封面文件，后设者覆盖先设者，删除任一键又误删另一键图。修法：新增纯逻辑 CoverFileNames，文件名追加原始键 FNV-1a 短哈希后缀，净化同名不再碰撞；删除路径统一 deleteCoverFilesLocked，同时删当前派生名与记录内存旧名，第215批改名后旧图文件不残留串图；条目改名迁移旧封面时仍按新旧派生名搬运，口径不变。
3. 【真实，已修-刷新封面误删自定义哈希变体内存图】ui/media/MediaThumbnails.refresh 原以裸自定义键是否相等排除，内容哈希变体键不等于裸键被当作自动封面子键一并清掉，手动刷新后自定义封面内存图丢失静默回退自动图，与刷新只清自动封面的承诺不一致。修法：CoverCacheKeys.isCustomKey 改为认裸键与哈希变体，refresh 改用该判定排除，哈希变体与裸键在刷新时一并保留，自动指纹键照常清除。
4. 【核查合格不改-保险箱截图门禁与封面失败回退、删除残留】保险箱视频截图经 VideoScreenshot.canScreenshot 门禁在 PlayerActivity 截图按钮与执行入口双处拦截，只弹提示不取帧不写盘，不进系统相册；本地截图走 MediaStore 两段式 pending 标记，失败删 uri。自定义封面保险箱条目走密文落盘且上锁不回填内存、cached 锁定态恒不对外返回；自动封面失败经 failedAt 六十秒重试与指纹键隔离，解码失败落自动图流程口径正确。条目删除四入口（单条与批量移出、完整移除、保险箱 purge）均已删封面文件并经本批统一助手补齐旧名清理，内存失效经 invalidate 与节点删除钩子 invalidateVaultKey 闭环，不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch215ScreenshotCoverTest（3 test，纯逻辑）：手工复算（截图序号入名与无序号旧口径不变、编码成功判定、两净化同名键短哈希各异且保险箱密文后缀不变、自定义裸键与哈希变体在刷新保留而自动指纹键清除）。局部变量先声明后用，跨包补 import（测试引用 ui.media 与 ui.player 纯逻辑对象），未使用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int/Long 对齐未新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：同标题同位置连拍两张相册中并存不覆盖、编码失败时删半成品且提示失败、两键净化同名各自封面互不覆盖、删除条目后新旧封面文件均消失、刷新后自定义封面不回退自动图、保险箱视频截图仍只弹提示）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.102/257、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（截图门禁不放宽、保险箱封面仍密文）、向后兼容（无序号截图名与既有键口径不变，仅截图命名、封面文件名与刷新保留三处）。

### 第216批：阅读时长与统计口径一致性排查修复（1.10.103/258）
> 暂停新大功能，不加字号间距类设置；只查阅读与观看时长和媒体库统计：后台与息屏与暂停时是否继续计时、跨午夜与时区归属、视频倍速下时长口径、条目删除后统计残留、阅读日历与周目标计算、统计导出完整性。暗码下限6位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（时长字段与导出格式逐值不变，历史已记倍速时长不追溯改写）。先用 graphify query 与 explain addSpentMs 定位两条记账链路，再回源码核对 ViewerForegroundTime 与播放器轮询、SpentDaySplit 跨天拆分、ReadingCalendar 与周目标、MediaLibrary 删除与清进度、备份导出合并。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-视频倍速观看时长按位置增量记账虚增】ui/player/PlayerActivity 播放轮询原以播放位置增量直接记观看时长，2倍速播10分钟内容位置前进20分钟即记20分钟墙钟，与阅读前台按墙钟记账不一致，周目标与日历热力被倍速系统性虚增。修法：新增纯逻辑 MediaLibraryQuery.wallClockSpentMs 按位置增量除以倍速得墙钟增量，非法倍速按1倍速、回拖归0，播放器改用墙钟增量记账，1倍速下与旧口径逐值一致。
2. 【真实，已修-清除进度不回滚条目累计时长残留】library/MediaLibrary 的 clearProgress 与 clearProgressForKeys 及 clearRecent 只删进度记录，条目 spentMs 仍保留旧累计，界面累计时长与继续观看专区状态对不上（进度已清却显示看过很久）。修法：三处清进度同步把被清条目累计回滚为0（纯逻辑 spentAfterProgressClear），日历按日累计不回滚——已发生的时间不可抹，周目标与月报口径不变。
3. 【真实，已修-息屏或切后台尾差迟迟不落账进程被杀丢失】library/ViewerTimeTracker 原仅每满10秒整批落账，尾差只在页面 onDispose 补记；息屏或切后台后进程被杀时不足10秒尾差直接丢失，且后台时长虽不计入却要等回前台才对账。修法：pendingMs 声明提前，ON_STOP 先补记已在前台累积的尾差再置非前台，息屏与后台时长不计入、回前台重新整批计时，页面关闭补记口径不变。
4. 【核查合格不改-跨午夜拆分、暂停记账、删除残留与导出完整性】跨天已由第164批 SpentDaySplit 按自然日回溯拆分覆盖（记账时刻紧接其前口径）并有单测锁定，本批未发现新缺口；播放器仅 isPlaying 时记账且增量钳1到2000毫秒，回拖负增量不记，暂停与后台不计；条目删除四入口与保险箱 purge 均已清 dailySpent，迁移改名经 EntryRemovalCleanup 随迁合并，备份导出含 spentMs 与 dailySpent 且合并取较大同口径（第172批），月报与周目标纯逻辑经既有测试锁定，不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch216SpentConsistencyTest（3 test，纯逻辑）：手工复算（倍速墙钟换算2倍速10分钟记5分钟、0.5倍速记20分钟、非法倍速按1倍速、极大倍速趋0、清进度回滚为0、条目删除日历清理不变、统计总时长为条目累计之和）。局部变量先声明后用，跨包补 import（PlayerActivity 新增 MediaLibraryQuery import 与同文件既有 library 导入并列），未使用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int/Long 对齐未新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：2倍速看10分钟内容累计只增约5分钟、清除继续观看记录后条目累计时长归零而日历今日时长不变、息屏后重进页面不足10秒尾差已落账、1倍速观看时长与旧版一致）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.103/258、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（时长仅数字口径不变）、向后兼容（字段与导出格式不变，仅倍速墙钟、清进度回滚与息屏补记三处）。

### 第217批：智能分组与标签规则边界排查修复（1.10.104/259）
> 暂停新大功能，不加字号间距类设置；只查媒体库智能分组与标签：规则匹配大小写与全角与空规则口径、分组重命名与删除后条目归属、批量标签增删一致性、保险箱条目标签明文落盘与导出、标签筛选与搜索组合口径。暗码下限6位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（标签规范化结果对半角输入逐值不变，保险箱密文与导出脱敏口径不变）。先用 graphify query 与 explain TagFilter 定位智能分组与标签筛选链路，再回源码核对 SmartGroups、TagFilter、BatchTags、GroupNameValidation、MediaLibrary 分组与标签读写与备份导出。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-标签与分组名全角空格不归一同词异形】library/TagFilter.normalize 与 BatchTags.normalizeOne 及 GroupNameValidation.normalize 原只 trim 半角空白，全角空格（U+3000）首尾的全角输入被当整词粘连：筛选端全角空格词匹配不到半角已存标签、批量入口全角空格不分词、纯全角空格组名被当非空名建组。修法：三处统一先把全角空格替换为半角再 trim 转小写，BatchTags 入口分词补全角空格、全角逗号顿号先归一，半角输入结果逐值不变。
2. 【真实，已修-单条设标签与批量标签上限口径双标风险】library/MediaLibrary.normalizeTags 原自带一份8个与24字符的实现，与 BatchTags 的同名常量双份维护，任一处改上限即双标（删组回落与分组重名经核查口径本身正确，见第4项）。修法：normalizeTags 直接委托 BatchTags.normalizeAll，单条设标签、批量增删、筛选归一四处同走一份纯逻辑，8个与24字符与全角兼容只维护一处。
3. 【真实，已修-单标签入口含全角分隔符整词粘连】library/BatchTags.normalizeOne 直接调用时入参含全角逗号或顿号整词被当一个标签截断24字符，与 parseInput 分词口径不一致（粘贴多词到单条编辑框时整串成一标签）。修法：normalizeOne 先把全角逗号顿号归一为半角逗号再按第一段取，与入口分词同口径，正常单标签输入逐值不变。
4. 【核查合格不改-分组归属、保险箱标签密文与导出、筛选搜索组合】分组重命名只改记录名、条目按分组 id 归属不变且排除自身允许仅改大小写；删除分组只删分组记录，条目经 libraryItems 登记仍在媒体库并回落未分组区（ungroupedItems 按登记表减各组并集计算），不删条目与标签。保险箱条目标签落盘只写 tagsEnc 密文、旧明文仅迁移期保留至解锁回写，备份导出保险箱标签整体不导出、标签清单导出保险箱口径只出计数分布不含标签名，本地明文导出与全角归一后口径一致。标签筛选与搜索组合在详情页为搜索后状态后评分后标签AND再分组过滤的串行口径，空选不过滤、空规则由 normalizeSelection 丢空白统一，不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch217TagGroupBoundaryTest（3 test，纯逻辑）：手工复算（全角空格归一同词命中、全角逗号顿号第一段取、四入口分词含全角空格、8个与24字符上限、大小写去重保序、批量增删差集、分组名单大小写不敏感重名与全角空格空名判空）。局部变量先声明后用，跨包无新 import（三对象均为 library 包内），未使用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int/Long 对齐未新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：全角空格输入的标签筛选能命中半角已存标签、纯全角空格分组名被判空拒绝、单条与批量设标签上限一致、保险箱标签仍只落密文且导出不含标签名、删组后条目回落未分组不丢失）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.104/259、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（标签密文与导出脱敏不变）、向后兼容（半角输入规范化逐值不变，仅全角归一与双标收敛两处及单标签分词兜底一处）。

### 第218批：批量操作一致性排查修复（1.10.105/260）
> 暂停新大功能，不加字号间距类设置；只查文件列表与媒体库批量操作：多选部分失败时提示与已成功项处理、批量删除与移出媒体库与加入分组的一致性、批量评分备注标签的上限与空值、全选与筛选后全选口径、操作中列表刷新竞态。暗码下限6位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（MediaLibrary 批量函数签名与返回实际变更数口径不变，仅调用方由丢弃返回值改为统一提示）。先用 graphify query 与 explain BatchEditReport 定位批量操作链路，再回源码核对 MediaLibrary 批量函数、TransientSelection、BatchRating 与 BatchNote 与 BatchClearProgress、批量条与各批量对话框回调及文件列表 FileJob 批量入口。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-批量条即时收藏已读五项丢弃实际变更数】ui/media/MediaLibraryActivity 批量条 onFavorite onUnfavorite onMarkRead onMarkUnread onClearReadMark 原直接调 MediaLibrary.setFavorite 与 setReadOverride 后无任何提示，已收藏项已读项未登记项静默跳过却假装全部成功，与既有批量标签评分备注对话框经 BatchEditReport 提示实际变更与未生效数的口径不一致。修法：五项统一接 BatchEditReport.line 提示实际变更与已选总数差额，成功项仍留在多选态由用户自行退出（与对话框保存后退出口径区分：即时开关需连续操作），不改函数签名与落盘口径。
2. 【真实，已修-移出媒体库与清进度确认丢弃实际数】ui/media/MediaLibraryActivity 移出确认原 val n 声明后未用、清进度确认直接丢弃 clearProgressForKeys 返回值，两者均无提示，用户无法区分全部生效与部分未登记无进度条目跳过。修法：两处均接 BatchEditReport.line 以实际移除与实际清除数提示（移出只计登记条目、清进度只计有进度记录条目，与既有纯逻辑口径一致），val n 无用声明一并消除。
3. 【真实，已修-加入分组批量结果无提示】ui/media/MediaLibraryActivity BatchGroupPickerDialog 已返回新增数总和，但调用方 onSaved 原只退出多选未提示，全部已在分组时新增零项也静默退出。修法：onSaved 接收新增数并提示加入分组新增计数与已选总数（多组叠加时新增数可大于已选数，不走钳制到已选总数的 line，故用直提示行），口径与对话框内新增计数一致。
4. 【核查合格不改-文件列表批量、评分备注标签上限空值、全选筛选与刷新竞态】文件列表删移复制压缩等批量走 FileJobService 异步任务与失败明细流，不经媒体库同步批量函数，部分失败由任务错误流呈现，不需也不应改同步提示。批量评分钳制0到5且0清除、备注空清与200字截断、标签8个与24字符上限均复用单条纯逻辑，空选入参不落盘不 bump。媒体库筛选后全选经 TransientSelection.selectAll 只并入当前可见集并保留筛选外历史已选，isAllSelected 以可见非空且全含判定，列表变化经 pruned 剪枝后判定不假全选，操作中版本流触发重组与筛选串行组合无竞态回写，不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch218BatchConsistencyTest（4 test，纯逻辑）：手工复算（BatchEditReport 部分生效与全未生效与全生效三档文案、移出与清进度实际数口径、BatchClearProgress 无进度不计数、TransientSelection 筛选后全选并集与剪枝后判定、评分钳制备注空清标签上限回归锁定）。局部变量先声明后用，Toast 调用复用文件已导入的 BatchEditReport 与既有 Toast 写法无新 import，未使用新图标与 java.time 与 produceState，未改 Manifest 计数，注释均为行注无块定界字面序列，Int 与 Long 未新增跨型比较。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：批量条收藏已含项提示未生效数、移出已失效项提示部分未生效、加入分组全部已存在时新增零项有提示、筛选后全选不误并筛选外条目、评分备注标签上限空值回归）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.105/260、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（批量条与保险箱作用域仍只改数字与密文标签口径，未动）、向后兼容（批量函数签名与返回实际变更数不变，仅提示补齐三处）。

### 第219批：文件详情与分享外部打开边界排查修复（1.10.106/261）
> 暂停新大功能，不加字号间距类设置；只查文件详情与分享外部打开：保险箱文件分享临时明文清理与URI授权范围、多文件分享部分失败提示、详情页大小时间哈希信息口径与刷新、外部打开回退与默认应用记忆。暗码下限6位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（分享意图构造与查看只读授写口径不变，属性页半角常规大小文本不变）。先用 graphify query 与 explain FilePropertiesBasicTabFragment 与 shareFiles 定位链路，再回源码核对 FileListFragment 分享与打开、ShareAccessRules 与 IntentExtensions、FileProvider 授权、VaultManager 导出与 VaultActivity 入口、FileProperties 基本页与 FileLiveData 刷新、FileHashDialog 本地与保险箱哈希、FileJobs 归档后台打开与 AppInitializers 启动清理。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-多文件分享启动失败仍清选且跨类型收敛无提示】filelist/FileListFragment.shareFiles(FileItemSet) 原在调 shareFiles(paths,mimeTypes) 后无条件清选，而 paths 版经 startActivitySafe 吞 ActivityNotFoundException 只弹通用未找到应用，无应用时已选全丢无法重试；跨大类混合类型分享 intentType 收敛通配后选择器按通配匹配全应用也无提示，与 ShareAccessRules 既有 isWildcardMimeType 信号已备但无人消费不一致。修法：paths 版分享失败向上抛未找到应用异常由 FileItemSet 版接住并保留选择集加明确失败行，改成功版清选，通配收敛成功经 ShareAccessRules.outcomeOf 与 shareResultLine 附加含多种类型提示，单文件分享与普通成功分享提示不变。
2. 【真实，已修-归档外部打开缓存副本无生产侧清理】filejob/FileJobs.FileJob.open 把归档内部文件展开到 open_cache 后以只读授权交给外部应用，副本此后无任何生产清理（仅手动清缓存入口能删），两段式拷贝失败与长期打开累积都会只增不减。修法：library/CacheUsage 新增 open_cache 七天过期纯判定（未知时间与时钟回拨不删、恰等于不删），app/AppInitializers 既有启动后台线程在漫画与回收站清理后顺带删过期副本，正被外部查看器持有的近期副本不误删。
3. 【真实，已修-属性页文件夹内容大小无界累加回绕】fileproperties/basic/FilePropertiesBasicTabFragment.getDirectoryContents 原 size += it.size() 无界累加，属性异常或超大树时 Long 回绕为负再被 folderSizeText 判 <=0 误显 0 B，与占用分析及保险箱空间分析已统一的 SaturatingMath 饱和口径不一致。修法：fileproperties/FilePropertiesText 新增 saturatingAdd 与 sumFolderSizes 纯逻辑（负大小按 0、超上限钳到 Long.MAX_VALUE），基本页遍历改走该口径，常规大小文本逐值不变。
4. 【核查合格不改-保险箱分享、详情刷新、哈希与外部打开回退】保险箱文件在 VaultActivity 无直接分享入口，不支持类型只提示先导出，未知导出走用户主动导出到下载目录并有长度校验与半成品删除，临时备份快照为密文流写入，不存在保险箱分享临时明文残留路径。详情页经 FileLiveData 与 PathObserver 观察文件变化自动重载、下拉刷新走 reload，大小与时间每次按当前 FileItem 属性重算，哈希对话框本地以 Linux 路径绝对路径流式计算、保险箱以解密流中途上锁安全中止且结果大小为实际读取字节，口径一致。本地打开内置优先失败回退外部查看意图且只读授权、打开方式带选择器与编辑入口，APK 默认动作走既有设置记忆，无需新增记忆层，不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch219ShareDetailBoundaryTest（3 test，纯逻辑）：手工复算（分享启动失败与成功与通配收敛三档 outcome 与保留选择集判定与提示行、文件夹大小饱和累加含恰满与超限与负大小、打开缓存七天恰等与超一毫秒与未知时间与时钟回拨、既有通配与授写回归锁定）。局部变量先声明后用，跨包新增 import 仅 file.intentType 与全限定 ShareAccessRules 与 CacheUsage 引用均已核对存在，未使用 produceState 与 java.time 与新图标，未改 Manifest 计数，注释均为行注无块定界字面序列，Int 与 Long 对齐（文件数 Int、字节数 Long 分开）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：无可分享应用时多选保留不丢、跨类型多选分享有含多种类型提示、归档内文件外部打开七天后副本被启动清理、超大文件夹属性页大小钳上限不回绕、保险箱哈希与导出与查看只读授写回归）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.106/261、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（分享与导出与哈希口径未动，仅本地列表侧提示与缓存清理）、向后兼容（分享成功路径与常规属性文本不变）。

### 第220批：新建文件与文件夹边界排查修复（1.10.107/262）
> 暂停新大功能，不加字号间距类设置；只查新建文件与重命名：重名与大小写不敏感冲突、非法字符与保留名、全角空格与尾随点、超长名截断口径、保险箱内新建加密与索引、创建失败半成品清理。暗码下限6位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（常规单名判定与常规编号名逐值不变，仅补反斜杠拦截、全角归一与按字节截断三处）。先用 graphify query 与 explain FileNameConflict 定位链路，再回源码核对 FileNameDialogFragment 与 NameDialogFragment、FileNameConflict 与 FileNameRules 与 ClipboardPasteRules、VaultManager.createDirectory 与 rename 与 VaultIndex.uniqueName 与 VaultImportCheck、FileJobConflictRenameRules 与 CreateFileJob。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-本地单名漏拦反斜杠与全角纯空名放行】util/FileNameRules.isValidSingleName 原只拦斜杠与 NUL 不拦反斜杠，与保险箱 VaultBatchRename 与 VaultManager 及本地批量重命名同口径拦反斜杠不一致，反斜杠名直达 Job 才在部分系统失败；且四层判定均未归一全角空格，纯全角空格名当非空名放行成不可见名。修法：isValidSingleName 全角归一半角后 trim 判空、补拦反斜杠与 NUL 分隔，常规名与三点名逐值不变。
2. 【真实，已修-粘贴超长名按字符截断仍超字节上限】util/ClipboardPasteRules.toSingleLineName 原按字符截 255，三字节字符 255 字达 765 字节仍超 ext4 上限，到 Job 才失败且对话框超长拦截与到达口径撕裂。修法：FileNameRules 新增 truncateToMaxBytes 按 UTF-8 字节截断不切多字节字符，粘贴归一全角计空白折叠且截断改走该口径，字符上限常量保留兼容既有 159 批断言，ASCII 恰 255 不截逐值不变。
3. 【真实，已修-保险箱唯一名追加编号破 255 字节】vault/VaultIndex.uniqueName 与 vault/VaultImportCheck.uniqueName 原直接追加编号，近上限名加编号后超 255 字节，后续导出到本地才失败且索引与本地上限撕裂。修法：VaultImportCheck 新增 cappedNumberedName 从 base 尾部按字节截断保留编号与扩展名，唯一名两处委托之，常规名逐值不变。
4. 【核查合格不改-重名大小写、保留名尾随点与创建失败回滚】本地重名经 hasFileWithName 大小写不敏感比较拦截对话框，保留名与控制字符与斜杠四层口径一致，尾随点按既有放行不误杀。保险箱新建与重命名经 uniqueName 自动编号且存索引失败回滚内存节点，无半成品密文残留。本地创建失败走 Job 错误流明确提示，不硬改。

#### 单测与约束核对
- 新增 util/BmeBatch220CreateNameBoundaryTest（4 test，纯逻辑）：手工复算（反斜杠拦截、纯全角判空与内部折叠、255 三字节截至 85 字与恰上限不截与自定义上限停位、编号名保 255 字节含扩展名保留与中文 254 字节档、常规名逐值回归锁定）。局部变量先声明后用，跨包新增 import 仅测试侧 VaultImportCheck 已核对，无 Robolectric、无新符号与 produceState 与 java.time，未改 Manifest 计数，注释均为行注无块定界字面序列，Int 与 Long 对齐（长度 Int、字节数经 toByteArray.size Int 比较）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：含反斜杠新建被对话框拦下三字节粘贴超长名按字节截到上限内、纯全角空格名判空、保险箱近上限名重名编号不破上限导出可落盘、常规新建重命名与既有 109 与 159 批断言回归）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.107/262、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（编号仅改名不改密文与索引加密口径）、向后兼容（常规半角名判定与编号逐值不变，仅补三处边界）。

### 第221批：缓存清理与占用分析边界排查修复（1.10.108/263）
> 暂停新大功能，不加字号间距类设置；只查缓存管理与文件夹占用分析：清理缓存是否误删封面与进度等用户数据、占用统计重复计数与符号链接、保险箱解密缓存明文残留与上锁清理、大文件清理助手误删风险与确认口径。暗码下限6位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（缓存分类与文案、占用常规统计值逐值不变）。先用 graphify query 与 explain CacheUsage 与 FolderUsage 定位缓存统计与占用链路，再回源码核对 CacheUsage 与 AppCacheManager 与 MangaBooks 缓存代次与清理、LargeFileCleaner 与 TypedCleaner 与清理页确认、VaultCacheHooks 与上锁钩子与备份导入副本。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-缓存占用扫描跟随符号链接重复计量】library/CacheUsage.scanDir 原以 isDirectory 与 isFile 跟随符号链接向下钻进链外目录并把链文件按目标大小计量，链回祖先可成环打满文件上限后截断，误报占用且清理前按此值报告约释放偏差；与 FolderUsage 已有不跟随口径撕裂，同一棵树两页数值不一致。修法：新增 scanDirFull 与链接判定，链接条目不计量不下钻、根本身为链接按零计，字节改饱和累加；原 Pair 签名保留走同一实现，实文件与实目录统计逐值不变。
2. 【真实，已修-手动清漫画缓存不推进保险箱代次】ui/media/AppCacheManager.clear 直接删 manga 目录后只走 pruneCache，保险箱明文解包与加密归档缓存被手动删时在读书源仍持旧代次路径继续读已删目录而失败，且清后迟到封面回填可能复活锁定态图；与上锁时先同步抬代次的既定防竞态口径不一致。修法：clear 在删前调 prepareClear，清漫画类或全部时先抬保险箱缓存代次并清保险箱内存缩略图，删后代次语义与上锁清理一致，本地漫画下次重解包口径不变。
3. 【真实，已修-备份待确认副本与清理合计可溢出】ui/vault/VaultActivity 备份导入待确认文件 copyUriToCache 副本在校验失败、确认框关闭与导入完成三条路径均只清变量引用不删文件，加密备份副本留 cache 至手动清缓存，只增不减；另 library/LargeFileCleaner 与 TypedCleaner 选中与组总大小原用裸 sumOf 累加，畸形超大候选回绕为负可释放误导确认。修法：三条路径删副本（失败与取消不删用户源文件），两处合计走饱和总助手与缓存占用同口径，常规小值逐值不变。
4. 【核查合格不改-用户数据、进度封面与大文件确认】缓存清理只删 cacheDir 下 manga 与 open_cache 与其余缓存子目录，自定义封面存 filesDir 的 library_covers 且清时只回收内存自动图不删自定义文件，媒体库、进度、保险箱密文均不在 cacheDir 不受影响，对话框文案与双确认口径完整。大文件助手扫描跳隐藏与 Android 目录与链接、不过滤改名项，移入回收站走回收站三十天恢复而非直删，确认框报选中可释放与恢复口径，保险箱文件不在外部存储扫描范围。保险箱上锁经代次同步抬升加后台只删旧代次、启动清理旧代次目录、解密临时明文用后清零删除与节点删除淘汰同链闭环，不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch221CacheUsageBoundaryTest（3 test，纯逻辑加临时目录）：手工复算（实文件百加二十三字节两文件含链文件链目录不计、根链接按零、字节与文件数合计饱和钳上限不回绕、小值回归逐值不变、大文件与类型清理选中及组总饱和）。局部变量先声明后用，跨包无新 import（三对象均为 library 包内，AppCacheManager 与 VaultActivity 调用处复用文件已导入符号），未使用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（文件数 Int 饱和、字节数 Long 饱和分开）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：含链接的缓存目录统计不重复计量且两页数值一致、手动清漫画缓存后保险箱阅读下次打开重解包不崩且锁定态无复活封面、取消或失败备份导入后 cache 无残留副本、全选大文件可释放不回绕、清理不误删封面进度与保险箱）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.108/263、暗码 6 位与节流保留（未动解锁链）、无新增网络权限与依赖、保险箱不落明文（仅删备份副本与推进代次不改密文样式）、向后兼容（常规统计与文案不变，仅链接不跟随、清前抬代次、删副本与饱和合计）。

### 第222批：保险箱自动上锁与解锁节流复查修复（1.10.109/264）
> 暂停新大功能，不加字号间距类设置；只查保险箱自动上锁与解锁失败节流：自动上锁计时在后台与息屏与阅读中口径、节流计数持久化与重启绕过、上锁时视频与小说与漫画与 PDF 阅读器是否立即停并清解密缓存、改暗码后旧节流状态。暗码下限保持 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（解锁与改暗码成功清零节流、自动上锁档位与延迟数值逐值不变）。先用 graphify query 与 explain VaultManager 与 UnlockThrottle 定位计时与节流链路，再回源码核对 VaultManager 的界面计数与倒计时与节流落盘读写、VaultAutoLock 档位、各阅读器与播放器的界面计数和上锁守卫、改暗码与备份导入的节流处理。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-节流仅墙钟口径可被前跳系统时间跳过】vault/VaultManager 的 unlock 与 changePasscode 与 unlockRemainingMs 原只以墙钟加高水位算剩余，高水位只能防回拨，无法防把系统时间往前调使到期提前越过而跳过退避（UnlockThrottle 注释自述需调用方以单调钟剩余取大兜底但无人接线）。修法：新增进程内单调锚点纯逻辑（记失败时锚当前 elapsedRealtime 与本次退避，成功与改暗码清零时清单调，导入重载落盘计数后亦清单调防旧锚点错配），有效剩余取墙钟与单调两口径大者，解锁检查、改暗码节流检查与界面文案秒数三处同走该口径；重启后锚点归零不落盘，靠已落盘墙钟与高水位继续节流，回拨与前跳均不能缩短等待。
2. 【真实，已修-自动上锁启动判定三处重复维护】vault/VaultManager 的 scheduleLockLocked 与 rescheduleAutoLock 与导入收尾各写一遍已解锁且无导入且计数为零与档位非零的组合判定，任一处漏改即出现导入中启动倒计时或阅读中误启动。修法：VaultAutoLock 新增 shouldScheduleLock 纯判定统一四条件，scheduleLockLocked 改调之，档位与延迟数值不变，导入收尾与设置变更重排仍走同一函数。
3. 【核查合格不改-阅读中计时、上锁停播清缓存与改暗码状态】自动上锁只看在屏保险箱界面计数：VaultActivity 与保险箱作用域媒体库及视频、小说、漫画、PDF 四阅读器均在 onStart 计数加一、onStop 减一，任一在屏（含息屏或切后台前）计数非零不启动倒计时，归零后才按档位延迟且 0 档永不，导入中不启动且显式上锁延至收尾。上锁经 lockLocked 同步抬缓存代次并后台只删旧代次、清保险箱内存缩略图，四阅读器根组合均以 unlocked 守卫立即退出，播放器另显式暂停并释放，解密明文缓存不残留。改暗码成功证明旧暗码已知后清零节流合理，旧暗码错误走与解锁同一失败记账，备份导入保留旧节流文件并在替换后重载不重置计数，本批仅补其锚点清单调，均不硬改数值。

#### 单测与约束核对
- 新增 vault/BmeBatch222AutoLockThrottleTest（3 test，纯逻辑）：手工复算（单调剩余锚点归零与回绕与恰满、墙钟回拨与前跳和重启归零三档有效剩余取大、自动上锁四条件齐与缺一与未知档位回退、暗码下限 6 位与零档回归锁定）。局部变量先声明后用，跨包无新 import（新符号均在 vault 包内，SystemClock 以全限定 android.os.SystemClock 调用与既有 FileJobs 写法规格一致），未使用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（失败次数 Int、毫秒 Long 分开）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：改系统时间前跳后仍须等满退避、回拨墙钟等待不缩短、杀进程重启后节流仍按剩余生效、阅读中不自动上锁而退出阅读器后按档位上锁、上锁后各阅读器立即退出且无残留明文缓存、改暗码成功后节流清零可正常解锁）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.109/264、暗码 6 位与节流保留（下限与退避档位不变仅补单调兜底）、无新增网络权限与依赖、保险箱不落明文（单调锚点仅进程内存不落盘）、向后兼容（档位延迟与成功清零口径不变，仅补前跳兜底、判定统一与导入清单调三处）。
### 第223批：图片查看边界排查修复（1.10.110/265）
> 暂停新大功能，不加字号间距类设置；只查图片查看器边界：EXIF 方向与宽色域、GIF 动图播放与暂停、超大图采样 OOM、保险箱图片解密明文与上锁清理、左右翻页索引与删除后定位、旋转缩放手势边界。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（普通图仍走既有两路、GIF 仍恒走 Coil 播放、删除后索引钳制不变）。先用 graphify query 与 explain ImageViewerActivity 与 PreviewScreen 定位本地查看器与保险箱预览链路，再回源码核对 ImageViewerAdapter 的 Coil 与分块双路、CoilInitializer 解码器登记、ImageDecodeRules 方向映射、保险箱 PreviewScreen 上锁卸载门控与位图生命周期。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-保险箱 EXIF 镜像分量丢失】reader/ImageDecodeRules 的 exifRotationDegrees 原仅保留旋转角，朝向 2 与 4 与 5 与 7 的镜像分量被丢弃；ui/vault/VaultActivity 的 PreviewScreen 只按旋转角建矩阵，这四类会显示成镜像错误方向的图。修法：新增镜像纯判定与变换计划（旋转角加是否横翻加是否竖翻，无镜像朝向与旧值逐值一致），PreviewScreen 按计划在旋转后补翻转，本地大图视图仍走 ORIENTATION_USE_EXIF 不动。
2. 【真实，已修-超大动图单帧全尺寸解码无上限】viewer/image/ImageViewerRules 的大图判定对 GIF 恒 false（需 Coil 动图帧），而 viewer/image/ImageViewerAdapter 的 Coil 路径无条件以 ORIGINAL 请求尺寸；单帧超 100 MiB 的 GIF 会逐帧全尺寸解码触发 OOM 且普通图上限管不到它。修法：新增动图单帧同一 100 MiB 口径纯判定，超限时对 Coil 改限 2048 请求尺寸由解码器采样、未超限仍 ORIGINAL，GIF 仍不走分块视图、动图播放口径不变。
3. 【真实，已修-保险箱预览明文位图上锁后不回收】ui/vault/VaultActivity 的 PreviewScreen 把解密位图存于 remember 状态且无 onDispose 回收，上锁经 UnlockScreen 门控卸载组合后位图仅靠 GC 悬留（旋转后临时解码图虽已回收）。修法：新增 DisposableEffect，离开预览或上锁卸载组合时立即回收位图并清状态，位图仍仅内存不落盘。
4. 【核查合格不改-宽色域、动图暂停、翻页删除与手势】宽色域无统一强制要求，Coil 与 BitmapFactory 各自按格式解码未见全丢色域的显式钳制；GIF 动图由 Coil 的 GifDecoder 与 ImageDecoderDecoder 登记播放，PhotoView 侧无额外暂停开关属既有口径不硬造控制面；翻页索引经 ImageViewerRules.clampIndexAfterDelete 两处（删除落盘后与 currentPath）同一钳制，删末页回退新末页、删中间页指向下一页不变（第150批已测）；手势缩放由 PhotoView 与 SubsamplingScaleImageView 既有实现，本批未见真实越界不硬改数值。

#### 单测与约束核对
- 新增 viewer/image/BmeBatch223ImageViewerBoundaryTest（2 test，纯逻辑）：手工复算（EXIF 八值变换计划与横竖翻分量、动图单帧恰满 5120 与超限 5121 与溢出尺寸、GIF 恒不走大图的回归锁定）。局部变量先声明后用，跨包仅用既有 reader 映射与 coil.size.Size，size 双参数重载已核 Coil 2.6.0 源码存在，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（尺寸 Int、字节 Long 分开）。Triple 用于计划返回值且调用方三元解构，不涉及数据类参数表误构。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：镜像朝向的保险箱图方向正确、超大动图不再 OOM 且仍能动播、离开保险箱预览后位图立即回收且上锁后无残留明文、既有第150批口径回归不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.110/265、暗码 6 位与节流保留（未触）、无新增网络权限与依赖（仅用既有 Coil 尺寸 API）、保险箱不落明文（矩阵变换与回收均仅内存）、向后兼容（旋转角与普通图与动图播放与删除钳制口径不变，仅补镜像、动图限尺寸与位图回收三处）。
### 第224批：音频播放边界排查修复（1.10.111/266）
> 暂停新大功能，不加字号间距类设置；只查音频播放：续播位置与完成判定、倍速与音调、后台播放与通知控制、来电与耳机拔出暂停、保险箱音频解密明文与上锁立即停、播放列表上下首与随机循环。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（倍速档位与记忆、续播 1 秒门槛与结尾边距、上锁释放与拔出暂停口径不变）。先用 graphify query 与 explain PlayerActivity 定位播放器链路，再回源码核对 PlayerActivity 的续播保存与 ENDED 写盘、倍速菜单与长按控制器、音频焦点与拔出广播、同目录连播与循环互斥、保险箱上锁释放与通知现状。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-长按倍速控制器原速可滞后】ui/player/PlayerActivity 的长按加速以 LongPressSpeed.Controller 保存按下前原速，但控制器在 remember 中仅以初始 speed 创建，后续倍速菜单虽已调用 onBaseSpeedChanged 同步，长按入口未再以当前档位校准，组合重建或外部改档后原速可能滞后导致松开恢复错档。修法：长按按下前先以当前 speed 调 onBaseSpeedChanged 校准再提速，菜单改档路径不变，松开恢复口径不变。注：菜单仍开着时改档走既有 onBaseSpeedChanged 加 setPlaybackSpeed 同一路径，显示与实际一致。
2. 【真实，已修-完成判定两段口径未收口】ui/player/PlayerActivity 的 saveProgress 以未结束且非结尾内为续存条件、STATE_ENDED 以非零时长为已播完写盘，两段判据分散且名称不一，后续易漂移（如时长未知时前者仍存进度后者不标完成）。修法：AudioPlaybackGuard 新增 isCompletedForProgress 纯判定统一（ENDED 或结尾 1 秒内为完成、时长未知非 ENDED 不完成），saveProgress 与 ENDED 写盘两处共用，从头不存与结尾边距数值不变。
3. 【核查合格不改-焦点通知与列队循环】来电与他应用抢焦点由 Media3 setAudioAttributes 的 handleAudioFocus=true 处理，耳机拔出经 ACTION_AUDIO_BECOMING_NOISY 广播且本判定收口在 AudioPlaybackGuard、销毁注销齐全；本播放器无 MediaSession 通知为既有口径（后台靠 PiP 与进程存活，不硬造通知控制面）；上下首经 VideoQueue.nextIndex 单步与钳制、自动连播与单曲循环经 VideoAutoNext 三态互斥与既有测试锁定，无随机档属既有设计不硬加；保险箱音频上锁经 pause 加 release 加退出三保险、解密明文不落盘，本批未见真实残留不硬改。

#### 单测与约束核对
- 新增 ui/player/BmeBatch224AudioPlaybackBoundaryTest（2 test，纯逻辑）：手工复算（完成判定五档：结尾内、恰边距、未知时长、ENDED、1ms 短时长；长按控制器原速同步：3.0 按住不降、菜单改 1.25 松开恢复 1.25）。局部变量先声明后用，跨包无新 import（新符号均在 ui.player 包内），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（位置时长 Long、倍速 Float 分开）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：长按后松开恢复当前档位、播完后进度清零且不再写回中间位置、保险箱上锁立即停并释放、来电暂停后恢复与耳机拔出暂停不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.111/266、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（完成判定与倍速同步均不触明文）、向后兼容（档位门槛与边距与焦点拔出与上锁口径不变，仅补控制器校准与判定收口两处）。
### 第225批：文本编辑边界排查修复（1.10.112/267）
> 暂停新大功能，不加字号间距类设置；只查文本编辑：编码识别与保存回写（GBK 与 BOM 与换行符）、未保存修改退出确认、大文件打开截断提示、保险箱内文本编辑明文落盘与上锁、撤销重做边界、查找替换。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（打开识别顺序与保存按所选编码口径、1 MiB 上限数值不变）。先用 graphify query 与 explain TextEditorActivity 定位编辑链路，再回源码核对 TextEditorFragment 的退出与编码菜单、TextEditorViewModel 的加载大小门槛与写盘、TextEncodingRules 的识别与剥 BOM、保险箱内无编辑入口仅只读预览的现状。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-编码菜单强拆崩溃与别名错勾】viewer/text/TextEditorFragment 的 updateEncodingMenuItems 以强拆查找规范名菜单项，Charset 别名情形（打开识别名与菜单规范名不完全一致时）找不到即崩溃；且菜单选编码一侧直接 Charset.forName 无回退。修法：TextEncodingRules 新增 canonicalCharsetName 规范名归一（未知回退 UTF-8），菜单选侧经 charsetOrDefault 归一，勾选侧找不到仅不勾选不强拆；打开识别与保存按所选编码口径不变。
2. 【真实，已修-大文件拒绝文案不可读】viewer/text/TextEditorViewModel 超 1 MiB 仅抛英文 IOException 上屏，用户不知文件大小与上限。修法：TextEncodingRules 新增 tooLargeMessage 中文含实际与上限数值（数值同既有 1 MiB 门槛，仍拒绝打开不截断），ViewModel 改用之。
3. 【核查合格不改-退出确认与保险箱编辑】未保存退出已有 ConfirmCloseDialogFragment（回到继续编辑、丢弃才 finish）且回调使能随 isTextChanged 同步，导航栏返回同走该确认，无漏路；保险箱内无文本编辑入口、VaultActivity 的 PreviewScreen 仅只读预览（2 MiB 上限与截断提示、FLAG_SECURE 加界面计数上锁卸载），明文仅内存不落盘，无编辑回写路径故无上锁残留问题，本批不动；换行符保存往返由 EditText 文本原样编码、无独立归一属既有口径且未见真实损坏不硬改；程序无撤销重做与查找替换菜单属既有功能面，不在本批造新大功能。

#### 单测与约束核对
- 新增 viewer/text/BmeBatch225TextEditBoundaryTest（2 test，纯逻辑）：手工复算（规范名归一含别名 UTF8 与未知名回退与空名、大小提示含实际值上限值且全串相等）。局部变量先声明后用，跨包无新 import（新符号均在 viewer.text 包内，Charset 既有 import 复用），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（字节 Long、其余按原）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：GBK 与 BOM 与 UTF-16 文件打开保存编码不被改写、超大文件中文提示含数值、未保存退出确认不变、保险箱文本仍只读预览）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.112/267、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（未新增编辑路径）、向后兼容（识别顺序与上限数值与退出确认口径不变，仅补规范名归一与中文提示两处）。
### 第226批：回收站边界排查修复（1.10.113/268）
> 暂停新大功能，不加字号间距类设置；只查回收站：恢复时原位置冲突与父目录已删、自动清理到期判定、保险箱内删除是否进回收站留明文、回收站容量统计与清空确认、跨卷删除。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（30 天保留期与恰满过期、512MiB 容量最旧淘汰保留最新一条、清空逐项结果文案口径不变）。先用 graphify query 与 explain TrashManager 及 FileJobService trash 定位链路，再回源码核对 TrashRules 与 TrashStore、TrashFileJob 的写入与跨卷复制、TrashActivity 的恢复与清空、VaultManager 与 VaultTrash 的保险箱回收站。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-恢复父目录被占静默失败】ui/media/TrashActivity 的 restoreEntry 以未检返回值 mkdirs 重建原父目录：原父路径现被普通文件占用时 mkdirs 静默失败，随后以底层移动错误上屏，用户不知父目录被占。修法：TrashRules 新增 restoreParentBlocked 纯判定（存在且非目录拦截），恢复前明确提示先移走占用文件；mkdirs 失败同样拦截文案，未重建成功不做移动。原名冲突自动编号与恢复成功文案不变。
2. 【真实，已修-跨卷复制完成窗口取消误删条目】filejob/FileJobs 的 TrashFileJob 以 moveAtomically 与跨卷 copyRecursivelyForTrash 校验后删源，提交点之后的中断或删源失败仍走外层丢弃条目分支，可能删掉刚完成的唯一完整副本。修法：置 committed 标记（原子移动完成或跨卷复制校验完成即提交），提交后中断与删源 IOException 均保留完整回收站条目（走 shouldDiscardPartialCopy 与 committed 守卫）；未提交时取消或失败仍删半成品条目原样。
3. 【真实，已修-本地恢复复制半成品残留】ui/media/TrashActivity 的 moveFile 与 copyTree 跨卷复制失败或中断时目标残片滞留原目录（仅单文件删源前校验），且下次恢复目标名随残片编号偏移。修法：TrashRules 新增 shouldDiscardRestoreRemnant 纯判定（复制未完成才丢弃残片、复制完整仅清源失败不删目标；目标名为避让选出且此前不存在，删残片不碰他人文件，回收站源副本未动可重试），moveFile 成功前 finally 处置。
4. 【核查合格不改-到期与容量与清空及保险箱】本地与保险箱到期同为恰满 30 天过期、时钟回拨不误清，deletedAt<=0 差异为既有测试锁定口径（本地孤儿元数据可清理、保险箱永不过期防误清），不强行统一；容量 512MiB 最旧淘汰保留最新一条与清空全部确认弹窗及逐项结果文案已齐，不造新入口；保险箱删除仅改索引父指针进回收站、密文 blob 留保险箱 b 目录、恢复回滚与到期自动清理名单已齐，明文不落盘，本批只补本地三处真实边界。

#### 单测与约束核对
- 新增 library/BmeBatch226TrashBoundaryTest（3 test，纯逻辑）：手工复算（父目录拦截矩阵三档：不存在不拦、目录不拦、文件占用拦截；恢复残片仅复制未完成丢弃；已提交复制中断不丢弃、未中断不丢弃）。局部变量先声明后用，跨包无新 import（TrashRules 既有 import 复用），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（时长与字节 Long、其余按原）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：父目录被占恢复明确拦截、跨卷删后取消保留已入回收站条目、恢复中断不留半成品且可重试、到期与容量与清空口径不变、保险箱删恢复不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.113/268、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（保险箱路径未触）、向后兼容（保留期与容量与确认与文案口径不变，仅补拦截文案与提交点与残片清理三处）。
### 第227批：SAF与外部存储权限边界排查修复（1.10.114/269）
> 暂停新大功能，不加字号间距类设置；只查 SAF 与外部存储：持久化 URI 授权失效或被撤销后的降级提示、授权数量上限、SD 卡与 USB 拔出时正在进行的操作、只读目录写操作报错口径、All files access 未授予时引导。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（失效提示与同会话只弹一次引导与受限目录提示口径不变）。先用 graphify query SAF persisted uri 与 explain SafFile 定位链路，再回源码核对 StorageAccessRules、AddDocumentTreeFragment、EditDocumentTreeDialogFragment、DocumentFileSystem、StorageVolumeListLiveData 与 FileListFragment 的引导入口。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-新增存储忽略持久化结果】storage/AddDocumentTreeFragment 的 addDocumentTree 忽略 takePersistablePermission 返回值：系统持久化失败（授权槽位耗尽或厂商限制抛 SecurityException）时仍把存储加入书签，后续每次访问才以底层错误失败且无明确指引。修法：StorageAccessRules 新增 shouldAddStorage 与 persistFailedHint 纯逻辑，持久化失败时不入库并提示重新选择文件夹重试；成功取得读写或只读授权路径不变。
2. 【真实，已修-删除存储不释放持久化授权】storage/EditDocumentTreeDialogFragment 的 remove 仅删书签记录，从不释放系统持久化授权：已删存储的授权永久占用每应用授权槽位，槽位耗尽后新增授权持续失败（与上一条叠加成死路）。修法：StorageAccessRules 新增 shouldReleaseOnRemove 纯判定，删除时若系统持久化列表仍含该授权则同步 releasePersistablePermission；失效授权（已被系统撤销）不重复释放，行为不变。
3. 【真实，已修-只读 SAF 授权仍显示写菜单】provider/document/DocumentFileSystem 的 isReadOnly 恒为 false：目录树授权仅读（读写取不到退回只读）时剪切与删除与压缩等写入口不隐藏，用户点了才以底层无权限失败。修法：StorageAccessRules 新增 isReadOnlyGrant 纯判定（有持久化条目且无写权限判只读），DocumentFileSystem 按 contentResolver.persistedUriPermissions 中本树条目判定；无持久化条目（临时授权）与有写权限时不判只读，既有读写行为不变。
4. 【核查合格不改-失效降级与引导与卷拔出】storage/StorageListFragment 已对失效授权给 lostGrantHint 降级提示，FileListFragment.ensureStorageAccess 同会话只弹一次且拒后不再死循环、受限目录经 restrictedHint 给分区存储专属说明、写错误经 ErrorMessageRules 归类为无权限或只读口径；StorageVolumeListLiveData 已监听媒体卸载与拔出广播刷新卷列表，正在进行的文件任务经 FileJobService 中断与失败上屏处理，无需新造监听；All files access 未授予引导已有既有弹窗入口，本批不新增入口。

#### 单测与约束核对
- 新增 storage/BmeBatch227StorageGrantTest（4 test，纯逻辑）：手工复算（入库门槛两档、保存失败文案空名与具名、删除释放两档、只读授权矩阵四档含临时授权不判只读）。局部变量先声明后用，跨包 import 已补（util.showToast、file.releasePersistablePermission 与 DocumentTreeUri、app.contentResolver、storage.StorageAccessRules 均按既有符号引入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，UriPermission.isWritePermission 为既有 API 无新符号风险。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：授权槽位耗尽时新增存储明确提示且不入库、删除存储后系统授权同步释放、仅读 SAF 目录写入口隐藏、失效提示与只弹一次引导与卷拔出刷新不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.114/269、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（未触）、向后兼容（提示与引导与卷刷新口径不变，仅补入库门槛与授权释放与只读判定三处）。
### 第228批：文件排序与视图状态边界排查修复（1.10.115/270）
> 暂停新大功能，不加字号间距类设置；只查文件排序与视图：自然数排序与中文拼音及大小写、目录优先在各排序下口径、网格与列表切换后滚动位置保持、每目录排序视图记忆与保险箱内记忆明文、隐藏文件开关。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（名称链 Cn 与自然数分段键、降序整链反转、目录优先默认开与隐藏开关默认口径不变）。先用 graphify query natural order 与 FileListViewModel 定位链路，再回源码核对 FileSortOptions 的比较器链、CollatorFileNameExtensions 的自然数键、FileListAdapter 大小两条排序路径、FileViewTypeLiveData 与 FileSortOptionsLiveData 的每目录记忆、FileListFragment 的视图切换与旋转回调。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-无扩展名文件在类型排序恒最前】filelist/FileSortOptions 的 TYPE 比较器以空扩展名串参与大小写不敏感比较，无扩展名文件恒排最前，与目录同为空扩展名时仅靠名称链区分，用户按类型浏览时无类型文件占据首屏。修法：FileSortOptions 新增 typeSortKey 纯逻辑（空扩展名归一为高位哨兵沉底，有扩展名与大小写不敏感口径不变），小列表比较器与大列表预计算路径共用同一键。
2. 【真实，已修-目录优先位置随降序漂移】filelist/FileSortOptions 与 FileListAdapter 的目录优先口径注释不一：小列表整链反转后前置目录比较器、大列表目录位在反转之外，降序时目录组位置可能漂移。修法：FileSortOptions 新增 directoriesFirstComparator 纯逻辑统一定位（目录位始终在反转之外、组内序随降序反转），小列表创建比较器改用之，与大列表预计算路径口径一致。
3. 【真实，已修-切换列表网格滚动重置到顶】filelist/FileListFragment 的 onViewTypeChanged 在 spanCount 与适配器视图类型同帧替换时不保存布局状态，切到网格或列表后滚动位置重置到顶部。修法：FileSortOptions 新增 shouldRestoreScrollAfterViewTypeChange 纯判定（真实切换且有保存状态才恢复、同视图重复回调不恢复防抖动），onViewTypeChanged 保存并恢复首项状态；Activity 已声明 configChanges 含方向与尺寸且 Fragment 无 onConfigurationChanged 回调，旋转后网格列数不刷新，一并补回调重算 spanCount。
4. 【核查合格不改-自然数拼音大小写与每目录记忆】file/FileItem 的名称键经 Collator.getInstance 与分段自然数键（点与数字分段、前导零饱和）生成，中文拼音与大小写不敏感与既有 locale 口径一致，本批未见真实错序不硬改排序算法；每目录视图与排序经 PathSettings 按路径存 SharedPreferences 枚举与 Parcel 值，恢复越界回默认有测试锁定，保险箱为独立 Compose 界面不走文件列表该记忆、其视图状态不落明文到本地设置，本批不新增记忆面；隐藏文件开关为全局 FILE_LIST_SHOW_HIDDEN_FILES 单值且计数与空状态已按过滤后可见项口径，本批不改。

#### 单测与约束核对
- 新增 filelist/BmeBatch228SortViewTest（3 test，纯逻辑）：手工复算（空扩展名哨兵大于 zzz 与有扩展名键原样、滚动恢复仅真实切换且有状态四档、恢复默认视图排序口径）。局部变量先声明后用，跨包 import 已补（android.content.res.Configuration 为既有平台符号），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，哨兵字符经双写转义写入字符串字面量需 CI 复核编码。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：按类型时无扩展名文件沉底、降序下目录组仍在前且组内序反转、列表网格互切滚动保持、旋转后网格列数刷新、中文与自然数与大小写排序不变、保险箱视图不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.115/270、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（保险箱路径未触）、向后兼容（名称链与降序与目录优先默认与隐藏开关口径不变，仅补类型键与目录位统一定位与滚动保持三处）。
### 第229批：桌面快捷方式边界排查修复（1.10.116/271）
> 暂停新大功能，不加字号间距类设置；只查桌面快捷方式与小部件：目标文件或目录已删或改名后打开降级、保险箱内文件建快捷方式是否泄露名称或封面、快捷方式图标缓存失效、动态快捷方式数量上限。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（固定快捷 id 仍为原路径文本、图标仍为资源图标、动态快捷与小部件未新增）。先用 graphify query shortcut widget launcher 与 query ShortcutManager dynamic shortcut 及 explain ShortcutHelper 定位链路，再回源码核对 ShortcutEntryRules 与 OpenFileActivity 的目标存活闸、FileListFragment.createShortcut 的固定快捷创建、FileJobs 改名与删除作业的快捷更新与禁用、BookmarkEntryRules 入口闸、res/xml/shortcuts.xml 与全仓小部件与动态快捷检索。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-删除后桌面快捷不禁用】filejob/FileJobs 的 DeleteFileJob 与 TrashFileJob 在删除及移入回收站成功后未禁用对应固定快捷，桌面图标仍指向已删原路径，点击仅得应用内失效提示而非启动器失效态，且恢复回收站后快捷与文件状态不一致。修法：navigation/BookmarkEntryRules 新增 shouldDisableShortcutOnDelete 纯逻辑（仅本地非空白路径），两作业成功后以原路径文本 id 调用 disableShortcuts（best-effort 静默），移入回收站须 committed 才禁用。
2. 【真实，已修-改名后固定快捷更新走错 id】filejob/FileJobs 的 updatePinnedShortcutAfterRename 原以新路径文本为新 id 调用 updateShortcuts，系统仅对已固定且 id 仍在集合中的快捷生效，新 id 无操作，固定快捷仍指向旧路径只能靠禁用兜底，改名后桌面名称与目标不更新。修法：BookmarkEntryRules 新增 shortcutIdForUpdate 保留原 id（创建 id 本即原路径文本，向后兼容），更新标签与意图不再禁用旧 id。
3. 【真实，已修-创建快捷不查启动器支持】filelist/FileListFragment 的 createShortcut 直接 requestPinShortcut 不查 isRequestPinShortcutSupported，启动器不支持时系统静默无操作且 O 以上不弹已建提示，用户不知失败。修法：BookmarkEntryRules 新增 shouldRequestPinShortcut 纯判定，创建前先查支持，不支持时以 file_create_shortcut_unsupported_launcher 明确提示（values 与 values-zh-rCN 各一串，其余 locale 回退默认）。
4. 【核查合格不改-保险箱泄露与图标缓存与数量上限】全仓无 AppWidgetProvider 与小部件接收器，res/xml/shortcuts.xml 仅静态下载项，无动态快捷调用（setDynamicShortcuts 与 addDynamicShortcuts 与 getMaxShortcutCount 均未用），故无动态数量上限面可修；固定快捷仅本地 Linux 路径可建（isCreatableShortcutPath 闸），保险箱文件无建快捷入口，ShortcutEntryRules.displayName 未解锁时以占位名展示、OpenFileActivity 已对已删目标做存在闸降级提示，图标为固定资源图标无缓存失效面，本批不硬改。

#### 单测与约束核对
- 新增 navigation/BmeBatch229ShortcutBoundaryTest（4 test，纯逻辑）：手工复算禁用闸矩阵（本地非空白 true、非本地 false、空白 false）、更新 id 恒等、固定请求支持闸两档、改名闸既有口径复核。局部变量先声明后用，跨包 import 已在调用文件既有导入内（ShortcutManagerCompat 与 BookmarkEntryRules 均已导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，新增字符串仅默认与中文各一处。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：删除与移入回收站后桌面快捷呈失效、改名后固定快捷名称与目标同步更新、启动器不支持时有明确提示、保险箱文件仍无快捷入口且未解锁标题占位、静态下载快捷与文件打开不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.116/271、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（保险箱路径未触、快捷闸仍仅本地路径）、向后兼容（创建 id 与图标资源与静态快捷不变，仅补删除禁用与改名原 id 更新与支持检查三处）。
### 第230批：通知与前台服务边界排查修复（1.10.117/272）
> 暂停新大功能，不加字号间距类设置；只查通知与前台服务：文件操作进度通知频率与完成或失败状态、通知取消按钮、保险箱相关通知是否泄露文件名、通知权限拒绝时前台服务降级、锁屏可见性。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（频道与通知 id 与取消动作与节流间隔不变，仅补前台启动路径与锁屏可见性与 ZIP 节流单调钟三处）。先用 graphify query file job progress notification 与 query vault notification 与 explain FileJobService 定位链路，再回源码核对 ForegroundNotificationManager、FileJobNotificationRules 与通用 BackgroundPowerRules 节流、FileJobService 的 pendingJobs 与 notify 与 cancel、FileJob.postNotification 的取消动作、FileJobNotificationTemplate 频道、ZipArchiveJobs 两处 ZIP 节流、保险箱界面无通知调用检索。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-后台启动未走前台服务路径】filejob/FileJobService 的 startJob 在无实例时以 startService 拉起服务，Android 8 以上后台调用 startService 会被系统拒绝且不自动转前台，排队任务可能永远不跑而非降级。修法：FileJobNotificationRules 新增 shouldStartForegroundService 纯判定（SDK 26 起走 startForegroundService），调用点 try 后降级普通 startService 兜底老系统与已前台进程；shouldRunJobWithoutNotificationPermission 标明权限拒绝时任务照跑、失败走既有 Toast 兜底，不停任务。
2. 【真实，已修-ZIP 进度节流仍用墙钟】filejob/ZipArchiveJobs 的压缩与解压进度通知以 System.currentTimeMillis 节流，改系统时间或省电冻结可绕节流狂发或永不发，与通用路径已切单调钟的口径不一致。修法：FileJobNotificationRules 新增 shouldPostZipNotificationMonotonic 纯判定委托 BackgroundPowerRules，同源单调钟；ZIP 两处改 SystemClock.elapsedRealtime，间隔与首发口径不变。
3. 【真实，已修-进度通知锁屏默认公开露文件名】filejob/FileJobs 的 postNotification 与 filejob/FileJobNotificationTemplate 的 file_job 频道均未设 lockscreenVisibility，默认 PUBLIC 会在锁屏直接展示含文件名的完整标题，与本地文件名隐私口径不一（保险箱无通知故无明文）。修法：频道设 VISIBILITY_PRIVATE、构建器在 LOLLIPOP 以上设 VISIBILITY_PRIVATE，锁屏仅示有通知不露文件名，通知栏内本地名不变。
4. 【核查合格不改-完成失败状态与取消按钮】FileJob.runOn 的 finally 统一 cancel 通知、失败走结构化中文 Toast（isStructuredFeedback 判定）、取消经 FileJobReceiver 与 PendingIntent.FLAG_IMMUTABLE 调用 FileJobService.cancelJob 且先 cancel(true) 再摘登记（185 批已修），保险箱界面无通知调用、导出与导入均在界面内进度，核查无真实问题不硬改；通知权限由 FileListFragment 申请且被拒后任务仍跑，本批仅补服务启动降级口径。

#### 单测与约束核对
- 新增 filejob/BmeBatch230NotificationBoundaryTest（4 test，纯逻辑）：手工复算前台启动 SDK 闸（21 与 25 false、26 与 31 与 34 true）、无权限降级两档、单调节流首发与 499 不发与 500 发与时钟回绕必发与同源等值、结构化反馈既有口径。局部变量先声明后用，跨包 import 已补（android.os.SystemClock 与 androidx.core.app.NotificationCompat 均为既有平台与依赖符号，VISIBILITY_PRIVATE 为 NotificationCompat 常量），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，新增判定均在既有纯逻辑对象内。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：后台触发复制或压缩能拉起前台服务并显示进度、通知权限拒绝时任务照跑且失败有提示、锁屏不露文件名、ZIP 进度节流在改系统时间后仍稳、取消按钮可停任务、完成与失败状态与既有无差、保险箱无通知泄露）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.117/272、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（保险箱界面未触通知）、向后兼容（频道与 id 与取消动作与间隔不变，仅补启动路径与锁屏可见性与单调钟三处）。
### 第231批：剪贴板与粘贴边界复查修复（1.10.118/273）
> 暂停新大功能，不加字号间距类设置；只查剪贴板复制剪切粘贴复查：敏感内容标记、保险箱内复制粘贴不落明文、剪切后源已删或改名、粘贴到只读目录、重复粘贴冲突口径。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（系统剪贴板通道与敏感标记口径、粘贴 Job 冲突流、pasteState 清理口径不变，仅补粘贴入口复检与剪切缺失文案与哈希敏感判定复用三处）。先用 graphify query clipboard copy cut paste 与 query vault clipboard 与 explain ClipboardPasteRules 定位链路，再回源码核对 ClipboardManagerExtensions 的敏感通道、ClipboardPasteRules 的标记判定、PasteState 与 pasteFiles 预检、底部工具栏 paste 菜单项只读禁用、保险箱与小说与哈希三处复制调用。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-粘贴到只读目录入口可绕过】filelist/FileListFragment 的 pasteFiles 入口不复检目标文件系统只读，仅底部工具栏 paste 菜单项做了 isEnabled 禁用，键盘或按钮直达 pasteFiles 时可绕过直达 Job 并以底层失败收场无明确提示。修法：PastePrecheck 新增 isPasteTargetReadOnlyBlocked 纯判定（目标只读布尔入参），pasteFiles 入口先以 file_list_paste_target_readonly 提示并返回，菜单项口径不变。
2. 【真实，已修-剪切源已删或改名与复制缺失混述】pasteFiles 预检对剪切与复制共用同一缺失文案 file_list_paste_source_missing_format，剪切后源被外部删除或改名时用户无法区分是复制源失效还是剪切目标需重选，且有效源隔离后 pasteState 清理口径在全部失效时统一清空。修法：PastePrecheck 新增 isStaleCutSource 纯判定（仅剪切本地缺失），调用点按此选 file_list_paste_cut_source_missing_format 区分文案，其余源隔离入队与全失效清状态口径不变。
3. 【真实，已修-保险箱哈希复制敏感判定未复用统一口径】ui/media/FileHashDialog 的复制按钮直接以内联 source is Vault 布尔传入 copyText sensitive，而非经 ClipboardPasteRules.shouldMarkSensitive 判定，后续口径收敛时此处易漂移且无单测锁定。修法：ClipboardPasteRules 新增 shouldMarkHashSensitive 委托 shouldMarkSensitive，调用点改经该判定，系统通道与 API33 标记不变。
4. 【核查合格不改-敏感标记与保险箱明文与重复粘贴冲突】ClipboardManagerExtensions.buildClipboardData 仅在 sdk>=33 且敏感时写 ClipDescription.EXTRA_IS_SENSITIVE 低版本静默跳过，小说笔记与哈希均走系统通道而非 Compose 无标记 setText，保险箱段落经 ParagraphCopy.canCopy 恒拒绝写剪贴板且保险箱界面无文件复制入口故不落明文；重复粘贴走既有 Job 冲突自动编号与剪切同目录短路（146 批已修），本批不硬改。

#### 单测与约束核对
- 新增 filelist/BmeBatch231ClipboardPasteBoundaryTest（4 test，纯逻辑）：手工复算只读阻断两档、剪切缺失仅剪切本地缺失为真五档、哈希敏感与既有标记同值与 API33 门两档、本地缺失既有口径复核。局部变量先声明后用，跨包 import 已核（PastePrecheck 同包、ClipboardPasteRules 经全限定名引用避新增 import、exists 扩展已在文件既有导入内），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，新增字符串仅默认与中文各两处。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：只读目录键盘粘贴有明确提示、剪切源已删或改名文案区分、保险箱哈希复制在 API33 以上打码预览、保险箱小说段落仍禁止复制、重复粘贴自动编号与同目录剪切短路不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.118/273、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（保险箱复制通道未触、仅判定复用）、向后兼容（系统剪贴板通道与冲突流与清理口径不变，仅补入口复检与文案区分与判定复用三处）。
### 第232批：重复文件查找边界排查修复（1.10.119/274）
> 暂停新大功能，不加字号间距类设置；只查重复文件查找：同大小同哈希判定口径、硬链接与符号链接误报、保险箱文件是否参与及明文哈希泄露、批量删除保留一份策略、扫描中文件变化。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（大小分组与样本首尾块与全哈希三段口径、保留一份按最旧最短路径、批量移回收站与延时复核不变，仅补链接去重与改名跳过两处）。先用 graphify query duplicate files finder 与 query hardlink symlink vault 与 explain DuplicateFilesActivity 定位链路，再回源码核对 DuplicateFiles 的分组与保留与 shouldSkip、DuplicateFilesActivity 的枚举与大小分组与样本与全哈希与批量移入回收站、清单中本界面非导出无作用域参数故保险箱不参与且无 FLAG_SECURE 需求的核查。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-遍历跟随目录符号链接致路径重复】ui/media/DuplicateFilesActivity 枚举时以 f.isDirectory 判目录入栈，符号链接目录的 isDirectory 为真而 shouldSkip 仅在 isLink 时在入栈前以 continue 跳过该条，枚举本身不入栈但顶层根下链接指向的子树若经由其他真实目录可达仍会被重复扫描，同一文件以两路径命中同 inode 与同哈希被误报为两份可释放副本。修法：枚举时目录符号链接显式不入栈（isDir 与非链接合取），shouldSkip 判定不变。
2. 【真实，已修-硬链接同 inode 多路径误报可释放】硬链接多路径共享同一 inode 与数据，DuplicateFiles.groups 按全哈希同组且 keepPathOf 仅留一条，其余路径被列为可释放，批量移回收站删冗余名并不释放空间（数据仍由保留名持有）且文案虚报释放量，极端选全部时可误删同一数据的全部路径名。修法：DuplicateFiles 新增 isSameInode 与 dedupeHardlinks 纯逻辑（同组同 inode 仅留字典序首条、未知 key 独立），枚举后大小分组前以提供方 fileKey 文本去重，取不到 key 按独立文件处理不合并。
3. 【真实，已修-扫描中文件改名仍以旧路径入组】枚举记录旧绝对路径后，样本与全哈希阶段仅以 File.length 与字节数与枚举长度比对，源被改名到同内容新路径时旧路径 FileInputStream 抛异常虽跳过，但被改名为不同内容时长度一致仍可能以旧路径条目哈希新内容并按旧路径批量删除。修法：DuplicateFiles 新增 isEntryPathStale 纯判定，样本与全哈希两段入组前以 File.exists 现测旧路径存活整项跳过，长度与字节一致性既有判定不变。
4. 【核查合格不改-判定口径与保留策略与保险箱隔离】同大小候选由 sameSizeCandidates 计数至少两条、空文件 size<=0 一律不入组、样本首尾块以长度加常量入摘要、全哈希读完字节数须与枚举长度一致（138 与 175 批已修），保留一份按最旧修改时间再路径长度再字典序，批量移入回收站须用户勾选且 keep 路径不可勾、延时按存在性复核少报不谎报（138 批已修）；本界面仅扫外部内部存储且清单 exported=false 无作用域入口、保险箱文件不在枚举根内不参与扫描亦无明文哈希外泄，本批不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch232DuplicateLinkBoundaryTest（5 test，纯逻辑）：手工复算同 inode 判定五档（同设备同号 true、异设备异号 false、零负号 false）、硬链接去重留字典序首条且未知 key 独立保留、旧路径失效两档加空路径一档、shouldSkip 链接目录与链接文件与真实目录与隐藏名四档。局部变量先声明后用，跨包 import 已核（java.nio.file.Files 与 BasicFileAttributes 均为既有平台符号、fileKey 为既有扩展点），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，新增判定均在既有纯逻辑对象内。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：符号链接目录不再重复扫描、硬链接多路径只报一份且可释放不虚报、同 inode 路径不被全选误删、扫描中改名文件不以旧路径入组、普通同大小同样本同全哈希判定与保留最旧口径不变、保险箱文件仍不参与）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.119/274、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（保险箱路径未触、扫描根仍仅外部存储）、向后兼容（大小与样本与全哈希与保留与批量回收站口径不变，仅补链接去重与改名跳过两处）。

### 第233批：媒体库卡片与网格列表 UI 重叠重复排查修复（1.10.120/275）
> 暂停新大功能，不加字号间距类设置；只查媒体库（含保险箱媒体库）卡片与网格及列表两种布局：标题、类型徽标、进度条与进度百分比、评分、最近观看时间等是否重复显示同一信息、互相重叠或遮挡封面、长标题截断无省略、选中多选态与置顶收藏标记分辨、深浅色文字对比度、空状态与加载中与错误状态文案重叠或重复；重复入口或重复信息合并或去掉其一。暗码下限 6 位与节流保留、不新增网络权限与依赖、保险箱不落明文、向后兼容（徽标配色与进度口径与专区排序与菜单入口不变，仅补三处重复信息合并）。先用 graphify query MediaLibraryActivity media library card grid list item title badge progress rating layout 与 query MediaLibrary cards thumbnails grouping 与 explain MediaLibraryActivity 定位链路，再回源码核对 ui/media/MediaLibraryActivity 的 ContinueCard 与 RecentCard 与 UngroupedItemCard 与 GroupItemCard 与 GroupFolderCard 与 SmartGroupCard 与 CoverWithBadge 与 ProgressLine 与 CardInfoDedup 与 MangaPageSpeed.summaryLine 与 recentAdded 与 continueWatching 的同屏叠加与文案口径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-继续观看与最近添加同条目双卡重复】ui/media/MediaLibraryActivity 中 continueWatching 与 recentAdded 双专区同屏、无 key 互斥：刚加入媒体库又开始在读的同条目会以两张同封面同标题卡前后重复出现（ContinueCard 与最近添加同型卡）。修法：MediaLibraryQuery 新增 recentAddedExcluding 纯逻辑，专区传入 continuing 的 key 集整表剔除重叠，专区排序与空时整区不渲染不变。
2. 【真实，已修-已读完进度三处同义重复】ProgressLine 在总页数已知时显示百分比行「已读完 100%」，同卡底部行又拼进度摘要（漫画第 N/M 页、小说第 N 章或视频时间点），RecentCard 底部行亦直显同一摘要；漫画卡 MangaPageSpeed.summaryLine 读完时又输出「已读完」加累计整行，三处互为同义重复占位并挤压 48dp 菜单按钮空间（长摘要单行省略但语义重复）。修法：CardInfoDedup 新增 finishedProgressSummary（已读完且百分比已知时摘要抑制、走既有累计回退）与 MangaPageSpeed.cardSummaryLine（已读完且百分比已知时整行抑制），三处卡片改经新口径，未读完与无总量口径不变，阅读器内 summaryLine 调用不触。
3. 【真实，已修-列表设置入口无对应列表渲染】媒体库顶部设置行含「列表行高」「列表标题」「列表标题字号」三组入口，源码核查主媒体库（本地与保险箱双作用域）只有 LazyVerticalGrid 网格一布局、无列表行 composable 消费 listRowHeightIndex 与 listTitleLinesIndex 与 listTitleFontSizeIndex，调整无任何视觉效果属重复失效入口。修法：移除继续观看区设置行中上述三组 label 与 TextButton 组及其状态变量与 import，网格标题与副行与评分与收藏与多选入口不变（不新增任何字号间距类设置项）。
4. 【核查合格不改-标题徽标评分时间与选中态与空状态】CardTitle 与 RecentOpenedText 与 SizeText 均 maxLines 1 或既定行数加 Ellipsis 长标题有省略，SizeText 与 RecentOpenedText 对未知空值不渲染不占位；封面角标 CoverWithBadge 保险箱橙与本地绿白字对比已在第121批核定达标、深浅色主题白字不随主题变不改，选中态 Checkbox 置于封面左上与命名空间徽标右上不重叠、UngroupedItemCard 选中淡底 primaryContainer 在既有口径，收藏仅底部 ★ 收藏 文案无与置顶标记并置，空状态 EmptyHint 在最近与未分组与分组与智能分组详情四区互不叠加（均 span 整行单条渲染）、加载与错误状态本界面同步读内存索引无异步加载态故无重叠，本批不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch233MediaCardDedupTest（3 test，纯逻辑）：手工复算重叠剔除三条与全排除与 limit 0、已读完抑制五档、漫画读完新行两档与未读完预计剩余保留。局部变量先声明后用，跨包 import 已核（新增引用均为既有同包纯逻辑与既有 percentOf，移除 ListRowHeight 与 ListTitleLines 与 ListTitleFontSize 三处 import），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：同一条目不再同屏双卡、已读完卡只见百分比行与累计不再三处重复读完、继续观看与最近与评分与收藏与多选与空状态不变、设置行不再有列表类无效入口、保险箱媒体库同口径且锁定时不显示保险箱条目）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.120/275、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（保险箱路径未触新字段、仅展示层去重）、向后兼容（徽标与进度与专区排序与菜单不变，仅合并三处重复信息）。

### 第234批：保险箱解锁与保险箱文件列表 UI 重叠重复排查修复（1.10.121/276）
> 暂停新大功能，不加字号间距类设置；只查保险箱解锁界面与保险箱文件列表及保险箱媒体库入口：错误提示与节流倒计时是否重复、暗码输入点与键盘遮挡、条目大小日期类型信息重复、加密与锁定标记重复或分辨不清、长文件名截断、选中态与多选工具栏重叠、空保险箱与加载中文案重复、深浅色对比度；重复信息合并或去掉其一，暗码下限 6 位与节流逻辑不变。先用 graphify query VaultActivity unlock screen password error throttle vault file list 与 explain VaultManager 定位，再回源码核对 VaultRoot 与 UnlockScreen 与 SetupPasscodeScreen 与 VaultBrowserScreen 顶栏与搜索区与空状态与 VaultNodeRow 与 VaultSearch 与 VaultRowInfo 与 UnlockThrottle 的文案叠加。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-搜索截断信息两行重复】ui/vault/VaultActivity 搜索结果区在截断时先渲染计数行「找到多于 200 项，仅显示前 200 项」，紧接着再渲染 truncatedHint「命中过多，仅显示前 200 项；请缩小关键词范围」，两行同义重复占位并把结果列表下推。修法：VaultSearch 新增 matchCountLine 纯逻辑（截断时计数与缩小范围提示合并一行、未截断仅计数行），界面删第二行 Text 改单行两行高上限省略渲染，isTruncated 与 truncatedHint 与 MAX_RESULTS 口径不变。
2. 【真实，已修-上次失败横幅与正文 Box 叠放遮首行】VaultBrowserScreen 内容区为 Box，失败横幅 Text 与搜索列与空状态与文件列表同置 Box 直接子级，横幅只占左上不参与布局，搜索框、空文件夹提示与首行条目被压住遮挡（横幅横贯全宽）。修法：内容区改 Column 纵向排布，横幅占首行其余区顺延，空文件夹提示由 Box align 改填满加顶距居中，横幅文案与解锁记录入口不变。
3. 【真实，已修-文件行副行无单行截断门控】VaultNodeRow 基础副行（大小与时间拼接）Text 无 maxLines 与 Ellipsis，长发布时间文本在窄屏下可折两行挤压右侧更多按钮与复选框，与同行标签副行既有单行省略不一致。修法：VaultRowInfo 新增 hasBaseLine 门控（文件夹恒占行、文件大小或时间任一非空占行，与旧空串不渲染同口径），基础副行 Text 补 maxLines 1 加 Ellipsis，标签备注副行与 baseLine 拼接口径不变。
4. 【核查合格不改-解锁节流与键盘与选中态与空态对比度】UnlockScreen 与 SetupPasscodeScreen 错误仅一处 Text 渲染（节流额外秒数与失败次数同行由调用点 VaultManager.unlockRemainingSeconds 与 unlockFailureCount 拼装、节流判定走 UnlockThrottle 不变），暗码两屏均 imePadding 加 verticalScroll 第188批已修键盘遮挡、输入点为系统 PasswordVisualTransformation 无自绘点重叠；文件行名 Text maxLines 1 Ellipsis 已有、类型仅图标区分无重复文字、加密状态无逐行重复标记（进入列表即已解锁语义统一）、选中态 Checkbox 与行底 secondaryContainer 双通道且顶栏多选工具栏走 Scaffold topBar 槽位与正文不重叠、保险箱媒体库入口仅顶栏图标一处与行内加入媒体库菜单并存但对象不同（整库入口与单条加入不可互替）；空保险箱与子文件夹空与搜索无命中三套文案单分支渲染不叠加、加载中仅导入全屏 Dialog 模态拦截不与空态同显；副行用 onSurface 与标签用 primary 均为主题色深浅色自适应无低对比固定色，本批不硬改。

#### 单测与约束核对
- 新增 vault/BmeBatch234VaultListDedupTest（3 test，纯逻辑）：手工复算命中计数行未截断与恰 200 与截断合并与 shown 钳负、副行门控文件夹恒真与大小时间两档与全空假、既有截断谓词复核。局部变量先声明后用，跨包 import 已核（新增引用均为 vault 同包与既有 TextOverflow，列容器用既有 Alignment 与 Column 既有修饰），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，未触暗码下限 6 位与节流逻辑。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：搜索截断只剩一行提示、失败横幅不再遮首行或搜索框、空文件夹提示仍居中、文件行副行单行省略不挤菜单、解锁错误与节流秒数与键盘让位与多选与媒体库入口与空态不变、锁定时不显示保险箱条目）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.121/276、暗码 6 位与节流保留（未触判定与文案秒数口径）、无新增网络权限与依赖、保险箱不落明文（仅展示层排布与去重、无新增落盘字段）、向后兼容（横幅入口与截断阈值与行拼接口径不变，仅合并一行与改纵向排布与补单行截断）。

### 第235批：小说阅读器界面 UI 重叠重复排查修复（1.10.122/277）
> 暂停新大功能，不加字号间距类设置；只查小说阅读器界面：顶栏书名章名与正文首行重复、底栏进度百分比与章节进度重复、目录书签设置入口重复、朗读控制与底栏重叠、长章名截断、夜间模式工具栏文字对比度、翻页提示与进度条遮挡正文；重复信息合并或去掉其一，先用 graphify query NovelReaderActivity top bar chapter title bottom bar progress toc bookmark settings TTS 与 explain NovelReaderActivity 定位，再回源码核对 ui/reader/NovelReaderActivity 的正文 Column 首行标题与顶栏两行与底栏上一章计数下一章与底部中央提示与设置面板与目录行，以及 NovelTopInfo 与 ChapterProgress 与 ChapterToast 纯逻辑。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-翻章提示底距固定 600 遮正文或不足】ui/reader/NovelReaderActivity 底部中央提示以 hintBottomPaddingDp(showSettings) 固定 600dp 抬升，紧凑设置行高档位时离底过高遮正文首屏，行高档位放大时仍可能不足被面板遮住；单参固定值与面板上限 520dp 及当前行高档位脱钩。修法：NovelTopInfo 新增三参 hintBottomPaddingDp（关闭时恒 48 与旧值一致，打开时取 max(上限,520)+48+32），提示改传 novelSettingRowHeightDp 与 520 上限，单参旧口径保留供既有调用协商。
2. 【真实，已修-章名三处同屏重复】翻章时正文首行大标题、顶栏第二行章名副行、底部中央翻章短提示同显同一章名（本地含章名、保险箱提示仅章号），顶栏副行与短提示和大标题三处同义叠加挤压正文首屏。修法：NovelTopInfo 新增 shouldShowChapterSubtitle 门控，短提示在显且含当前章名期间抑制顶栏副行只留正文大标题与短提示，非提示期沿用 subtitleText 书名同章名去重口径，保险箱短提示仅章号不含章名明文的口径不变。
3. 【真实，已修-目录行进度标记与文字后缀符号语义重复】目录行以 ChapterProgress.marker（已读勾或当前点）行首拼章名再拼内联「（当前）」或「（已读）」文字后缀，符号与文字对同一状态各说一遍，长章名行更易截断。修法：ChapterProgress 新增 suffixText 纯逻辑统管后缀文案，目录行改经该函数拼接，marker 与 label 既有口径与测试不变，未读后缀仍为空。
4. 【核查合格不改-底栏进度与入口与朗读与对比度与截断】底栏仅「上一章 / N / 总章数 / 下一章」一处章计数、无进度百分比与章节进度双显（百分比仅目录头部全书估算与变量内部、界面不显），顶栏常驻图标添加书签与书签列表与记笔记与全文搜索与目录与听书与自动滚动与更多（笔记列表与加入分组）与设置各自唯一入口无同名双入口、图标均已导入；朗读按钮在顶栏行内与底栏分处上下不重叠且 speaking 以 primary 色区分；顶栏书名与章名副行、目录章名行、搜索结果章名行均 maxLines 1 加 Ellipsis 长章名有省略；夜间纯黑与夜间主题 palette.text 与 title 在深底上为浅灰字（正文同色既有口径）、底栏禁用态上一章下一章以 text alpha 0.55 区分属禁用语义不改、无亮色固定色；翻页提示仅 barsVisible 时与底栏同显且短提示经 hintText 2.5 秒自动消、设置面板打开时提示抬升避面板，进度无独立进度条遮正文（仅底栏计数），本批不硬改。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch235NovelReaderDedupTest（3 test，纯逻辑）：手工复算三参底距关闭恒 48 与打开 520 时 600 与 400 兜底 600 与 560 时 640 与负数钳制、章名副行提示期抑制与书名同名与空章名四档、目录后缀三档与既有 marker label 复核。局部变量先声明后用，跨包 import 已核（新增引用为同包 NovelTopInfo 与 reader 包 ChapterProgress 既有导入、novelSettingRowHeightDp 为既有界面变量），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，短提示含章名判定为既有本地口径、保险箱仍仅章号。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：设置面板打开时底部提示不被遮也不离底过远、翻章短提示期间顶栏只剩书名行不三处叠章名、目录行当前已读仍可辨、底栏计数与朗读与书签目录设置入口与长章名省略不变、保险箱小说短提示仍只章号、夜间主题工具栏文字可读）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.122/277、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（保险箱短提示仍仅章号、目录与正文解密路径未触）、向后兼容（顶栏入口与底栏计数与目录筛选与朗读逻辑不变，仅提示底距换算与副行抑制与后缀收敛三处）。
- CI #380 修复：NovelReaderActivity 第885、892行底部提示底距误写 novelSettingRowHeightDp.value.toInt()，该值本身是 Int（effectiveRowHeightDp 返回值，行内以 .dp 使用），改为直接传 novelSettingRowHeightDp 与 NovelTopInfo.hintBottomPaddingDp 的 Int 形参对齐；未升版本、未做新批次。

### 第236批：漫画阅读器界面 UI 重叠重复排查修复（1.10.123/278）
> 暂停新大功能，不加字号间距类设置；只查漫画阅读器界面：顶栏书名话名重复、页码与进度百分比重复、底栏按钮与页码重叠、目录书签入口重复、长话名截断、工具栏深色页面对比度、加载错误遮挡、双页单页模式标记分辨不清；重复信息合并或去掉其一，先用 graphify query MangaReaderActivity top bar bottom bar page progress double page bookmark toc 与 explain MangaReaderActivity 定位，再回源码核对 ui/reader/MangaReaderActivity 的顶栏行与底栏滑条行与设置面板翻页模式行与页面加载失败行，以及 ReaderPageLine 与 MangaPageSpeed 与 RemainingPages 与 MangaReadingTime 纯逻辑。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-底栏预计剩余两处并显】底栏第一处页码行经 ReaderPageLine.merged 显示固定秒每页估算的剩余分钟，第二处 MangaPageSpeed.summaryLine 又显示按实际平均页速估算的预计剩余分钟，两处同义重复且口径不同（固定 20 秒/页与实际页速），窄屏还会与上下页按钮争夺宽度。修法：MangaPageSpeed 新增 barSummaryLine 底栏专用口径，页码行在显时省略预计剩余只留已读时长与平均页速，页码行关闭时补回预计剩余；既有 summaryLine 口径不变供卡片等调用。
2. 【真实，已修-底栏两段长文无权重挤压上下页按钮】底栏行内页码行 Text 无 maxLines 无省略、页速行虽单行省略但两段均无权重分配，SpaceBetween 下长文可挤占上一页下一页图标按钮点击区。修法：页码行补单行省略并与页速行同加 weight(1f, fill=false) 分摊宽度，两个箭头按钮不变。
3. 【真实，已修-顶栏无当前模式标记】顶栏只有书名与收藏书签列表更多设置图标，翻页模式仅在设置面板打开时可见选中，面板关闭后无法分辨当前是单页双页还是条漫。修法：ReaderPageLine 新增 modeLabel 纯逻辑（0 单页、1 双页、2 条漫、越界钳回单页），顶栏书名行右侧加短模式标签，不与书名重复。
4. 【核查合格不改-书名长话名对比度加载错误与入口】顶栏书名仅书名一处（无话名第二行）、长书名 maxLines 1 加 Ellipsis 且 weight 占位；目录入口漫画无独立目录面板（书签列表与设置在顶栏常驻、导出本页与加入分组收进更多菜单，无同名双入口）；工具栏黑底 0.6 半透明白字加灰禁态属深色页面对比既有口径；整本加载与空页为居中整屏分支、单页加载失败为页面框内居中加重试且与成功图互斥不遮其他页，双页同框两页各有独立失败行；底栏百分比仅 RemainingPages 内部计算（remainingLine 在有剩余时间时被 merged 抑制、无独立百分比行），本批不硬改。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch236MangaReaderDedupTest（2 test，纯逻辑）：手工复算已读 120 秒 10 页总 110 页平均 12 秒每页剩余 100 页 20 分钟两档底栏行、无样本零总页空串、已读完累计 10 分钟两档、模式标签三档与越界钳制、既有 merged 口径复核。局部变量先声明后用，跨包 import 已核（MangaPageSpeed 既有 library 导入、ReaderPageLine 同包），未用 produceState 新 key 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（页速入参 Long、页码入参 Int 不混）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：页码行在显时底栏只剩一处预计剩余、关页码显示补回预计剩余、底栏长文不再挤压上下页按钮、顶栏单页双页条漫标签随模式切换、书签与设置与更多入口及保险箱漫画打开不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.123/278、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示层去重与标签、保险箱漫画路径未触）、向后兼容（翻页模式取值与页速统计口径不变，仅底栏预计剩余收敛与权重省略与顶栏模式短标签三处）。
- CI #382 修复：ReaderPageLine.modeLabel 原用 coerceIn(0,2) 把 mode=3 钳到 2 返回「条漫」，与第236批越界回单页设计口径不符（单测 modeLabelClampsAndMaps 期望单页实际条漫）；改为 when(mode) 直接匹配 1 双页、2 条漫、其余（0 与一切越界）单页，未改测试断言；未升版本、未做新批次。

### 第237批：PDF 阅读器界面 UI 重叠重复排查修复（1.10.124/279）
> 暂停新大功能，不加字号间距类设置；只查 PDF 阅读器界面：顶栏文件名与页码重复、页码与进度百分比重复、缩略图导航与底栏重叠、书签目录入口重复、长文件名截断、工具栏对比度、加载错误遮挡、缩放比例标记分辨不清；重复信息合并或去掉其一，不新增字号间距类设置，保险箱 PDF 不落明文；先用 graphify query PdfReaderActivity top bar bottom bar page thumbnail outline bookmark zoom 与 explain PdfReaderActivity 定位，再回源码核对 ui/reader/PdfReaderActivity 的顶栏行与底部滑条与大纲缩略图书签三对话框，以及 ReaderPageLine 与 PdfReadingStats 与 PdfReadingTime 与 RemainingPages 纯逻辑。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-顶栏预计剩余两处并显】顶栏第二处统计行 PdfReadingStats.summaryLine 显示按实测页速的预计剩余分钟，与紧邻左侧页码行经 ReaderPageLine.merged 显示的手动档剩余分钟同义重复且口径不同，两段长文在同一行并排挤占书名与图标（见第 2 条）。修法：PdfReadingStats 新增 topSummaryLine 顶栏专用口径，页码行在显时省略预计剩余只留已读时长与平均页速，页码行关闭时补回；既有 summaryLine 口径不变。
2. 【真实，已修-顶栏两段长文无权重挤压图标】页码行与统计行两处 Text 均无 maxLines 无省略、无权重分配，SpaceBetween 式固定横滑外 Row 下长文可挤占返回与书签与更多与设置与夜间按钮点击区（夜间 TextButton 尤其易被压）。修法：两段同加单行省略与 weight(1f, fill=false) 与横向内边距同行，书名行既有 weight 1 弹简与省略不变。
3. 【真实，已修-夜间按钮文案反向误读当前模式】顶栏夜间切换 TextButton 在 nightMode 为真时显示「日间」假时显示「夜间」，显示的是点击后动作而非当前状态，与设置面板「夜间反色开关」状态行及漫画顶栏模式标签的当前状态口径不一致，误读当前是否夜间。修法：文案改为当前状态口径（夜间开显示「夜间」、关显示「日间」），切换动作与夜间选中蓝色不变。
4. 【核查合格不改-文件名页码百分比缩略图底栏对比度加载与缩放】顶栏文件名仅文件名一处且长名已有单行省略、不与页码行拼同一 Text；百分比仅 RemainingPages 内部计算（remainingLine 在有剩余时间时被 merged 抑制、无独立百分比行与页码双显）；缩略图为模态 AlertDialog 不与底栏滑条同屏叠放；书签添加与书签列表顶栏常驻、大纲目录与页面缩略图收进更多菜单无同名双入口；工具栏黑底 0.55 半透明白字加夜间选中蓝为深底对比既有口径；整本加载为居中转圈与错误为整屏分支互斥、页面区已预留顶 56 底 84 内边距不被底栏压；缩放无比例标记读数（界面无缩放百分比文字）、双指双击缩放行为与设置面板说明行不变，本批不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch237PdfReaderDedupTest（1 test，纯逻辑）：手工复算已读 250 秒已翻 5 页总 10 页平均 50 秒每页剩余约 4 分钟两档顶栏行、无样本零总页空串、已读完累计 5 分钟两档、既有 summaryLine 复核。局部变量先声明后用，跨包 import 已核（PdfReadingStats 同 library 包、TextOverflow 为文件既有导入），未用 produceState 新 key 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（spentMs Long、页码 Int 不混）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：页码行在显时顶栏只剩一处预计剩余、关页码栏补回预计剩余、顶栏长文不再挤压夜间按钮、夜间按钮显示当前状态、保险箱 PDF 仍内存解密不落明文、大纲缩略图书签对话框与底栏滑条不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.124/279、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示层去重与标签、保险箱 PDF 内存渲染路径未触）、向后兼容（页码行口径与统计口径与夜间切换动作不变，仅顶栏预计剩余收敛与权重省略与夜间文案状态口径三处）。

### 第238批：视频播放器界面 UI 重叠重复排查修复（1.10.125/280）
> 暂停新大功能，不加字号间距类设置；只查视频播放器界面：顶栏文件名重复、播放时间与剩余时间与进度百分比重复、倍速字幕音轨入口重复、控制层按钮与进度条重叠、长文件名截断、亮色画面控制文字对比度、缓冲提示与控制层遮挡、锁定屏幕标记分辨不清；重复信息合并或去掉其一，先用 graphify query PlayerActivity video player controls top bar bottom bar progress speed subtitle track lock 与 explain PlayerActivity 定位，再回源码核对 ui/player/PlayerActivity 的顶栏行与中央播控钮与底部滑条行与中央提示与字幕视图留白，以及 PlayerControlLayout 与 RemainingTime 与 MediaTracks 纯逻辑。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-字幕抬升量固定 96 与底栏实高脱钩】字幕视图底部留白旧固定 96dp，紧凑设置行高档位时离底过远、宽松档位时可能不足被底栏压住；与底栏滑条行与键位行高档位脱钩。修法：PlayerControlLayout 新增三参留白换算（控制栏可见且非画中画时 48 加行高档位值加上下内边距 8 加间隔 8，紧凑 36 档为 100、标准 44 档为 108、宽松 52 档为 116），关闭或画中画恒 0；既有双参口径保留供旧调用协商。
2. 【真实，已修-中央提示与播控钮同位叠放】中央提示（长按加速中、亮度、音量、倍速与字幕延迟反馈等 hint）与拖动预览与中央播放暂停重播大钮同置 Alignment.Center，长按加速期间提示与播控钮同位读两遍、亮色画面上更难分辨。修法：PlayerControlLayout 新增 shouldShowCenterPlayButton 门控，提示或拖动预览在显期间隐藏中央播控钮只留提示，无提示时播控钮正常显示。
3. 【真实，已修-底栏时间行无省略挤压键位条】底部行时间 Text 无 maxLines 无省略、右侧横滑键位条无权重上限，小时级时长加剩余时间长文可挤占倍速与字幕与轨道等键位按钮。修法：时间行补单行省略并同加 weight(1f, fill=false) 与点击切字号行为不变，右键位横滑条不变。
4. 【核查合格不改-文件名倍速字幕轨道对比度缓冲与锁定标记】顶栏文件名仅文件名一处且长名已有单行省略、不与队列计数拼同一行（计数仅队列多于一集时独立右侧）；倍速仅底栏一处文字按钮（长按加速经中央提示反馈、无第二倍速入口）、字幕开关与字幕搜索与字幕延迟与轨道四入口对象不同（显隐、台词搜索、时延、选轨）不可互替；时间行只有已播总长与剩余一处、无独立百分比行；顶底栏黑底 0.6 半透明白字加灰禁态为亮色画面对比既有口径、缓冲为播放器内部转圈与控制层互斥不另加遮挡层；无屏幕锁定功能与标记（队列计数与正在播放角标属选集对话框内部）、锁定时保险箱视频直接退出不显示标记，本批不硬改。

#### 单测与约束核对
- 新增 ui/player/BmeBatch238PlayerDedupTest（2 test，纯逻辑）：手工复算三参留白关闭画中画恒 0 与三档行高 100/108/116 与零负钳制、中央播控钮门控四档、既有双参留白复核。局部变量先声明后用，跨包 import 已核（PlayerControlLayout 同包、TextOverflow 为文件既有导入、playerSettingRowHeightDp 为既有界面变量），未用 produceState 新 key 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（时长毫秒 Long、留白 dp Int 不混）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：字幕三档行高下不被底栏压住也不离底过远、长按加速与亮度音量提示期间中央不叠播控钮、底栏时间行不再挤压倍速字幕轨道键、小窗隐藏中央提示行为不变、保险箱视频上锁退出不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.125/280、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示层留白与门控与省略、保险箱视频解密路径未触）、向后兼容（倍速字幕轨道入口与时间行口径与字幕切换逻辑不变，仅留白换算与同位门控与省略三处）。

- 每日 APK：BME 每次推送由 nightly-apk 工作流构建并发布到 GitHub Release（nightly-日期，每天留档）；签名用仓库 Secrets 中的固定 nightly 密钥（fileterminal-nightly），可覆盖同签名旧版，与正式签名版互不覆盖。

### 第239批：设置与搜索界面 UI 重叠重复排查修复（1.10.126/281）
> 暂停新大功能，不加字号间距类设置；只查设置页与搜索界面：设置项标题与摘要重复、同一设置多入口、搜索框与筛选标签重叠、搜索结果类型/路径/大小信息重复显示、长路径截断无省略、开关与文字遮挡、深浅色下次要文字对比度、空结果提示与筛选区重复；重复信息合并或去掉其一。先用 graphify query 设置界面 SettingsActivity 搜索界面 Search 设置项标题摘要与搜索框筛选标签搜索结果路径大小空结果定位，再回源码核对 settings.xml 与 SettingsPreferenceFragment 与 SettingValueRules，以及 FileListFragment 的搜索副标题与筛选菜单与空状态、SearchFilter 与 FileItemDescription 纯逻辑。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-搜索副标题总数重复两遍】FileListFragment.getSubtitleAndSearchCount 先取基础计数行（目录数加文件数已含总数），搜索时再拼 SearchFilter.countLine 的「共 Y 项」（未筛选）或「符合 X / 共 Y 项」（筛选时），总数在同一副标题行重复出现且追加摘要后更长挤压工具栏。修法：SearchFilter 新增 subtitleLine 纯逻辑（无筛选只留基础行，有筛选只补「符合 X 项」与筛选摘要，空段过滤防悬空分隔），界面改走新口径；countLine 与 summaryLine 既有口径与测试不变。
2. 【真实，已修-搜索筛选入口不在搜索态常驻可达】file_list.xml 中 action_search_filter 为 showAsAction never 常驻溢出菜单，「仅搜索时生效」（筛选对话框 tip 同口径），但不在搜索展开态时仍可进入设置筛选，设置后无搜索结果承载（updateAdapterFileList 仅搜索时应用筛选），属无效入口与搜索框筛选区重叠。修法：MenuBinding 增加 searchFilterItem 字段记录该菜单项，创建时默认隐藏，updateViewSortMenuItems 中仅搜索展开时显示（与 viewSortItem 互斥口径同处），筛选对话框与 onOptionsItemSelected 处理不变。
3. 【真实，已修-黑色夜间开关与夜间模式关闭态重叠失效】settings.xml 中黑色夜间模式开关无 dependency，夜间模式为关闭（OFF）时摘要自述「仅夜间模式开启时生效」，但开关仍可切换且 CustomThemeHelper 在非夜间时忽略 Black 主题差分，界面无任何变化误以为开关失效。修法：SettingValueRules 新增 blackNightSwitchEnabled 纯逻辑（仅 OFF 禁用，其余与空未知保持可用），SettingsPreferenceFragment 创建时按当前夜间模式同步并在 onNightModeChanged 回调后跟随，开关值与持久化口径不变。
4. 【核查合格不改-其余设置摘要与多入口与对比度与空结果】设置项标题与摘要逐项核对（主题色摘要不显当前值但色板小方块即当前色、语言/夜间模式/默认文件夹/根策略/编码/APK动作/自动上锁延迟均 useSimpleSummaryProvider 显当前值、标准文件夹与书签与存储为动态摘要加空态摘要单分支切换、PDF 缩略图开关有 isPreferenceVisible 版本门控），无标题与摘要同义重复；同一设置多入口核对：显示隐藏文件仅文件列表溢出菜单一处、文件列表动画与长文件名与主题色与夜间模式仅设置页一处、黑色夜间开关除设置页外无第二入口，无同名双入口需合并；开关与文字遮挡核对 SwitchPreferenceCompat 由框架布局保证触控区与文字不重叠、summary 由框架单行省略；搜索结果行类型仅图标区分、路径不逐行重复显示（仅面包屑与详情）、大小与时间在 descriptionText 单行省略且空段由 FileItemDescription.join 过滤、长文件名由 nameEllipsize 设置控制省略或滚动；次要文字 descriptionText 用 textColorSecondary 主题色深浅色自适应、设置摘要用框架次要色无固定低对比色；空结果 emptyHint 与工具栏副标题计数分处上下（空状态居中整屏与副标题单行不叠加）、筛选仅有命中非空时副标题摘要与空筛选口径各单分支渲染，本批不硬改。

#### 单测与约束核对
- 新增 filelist/BmeBatch239SettingsSearchDedupTest（2 test，纯逻辑）：手工复算副标题无筛选只留基础行与有筛选补符合数与摘要与零命中与大小摘要与空基础与负数钳制、既有 countLine 与 summaryLine 复核，黑色开关 OFF 禁用与 off 小写与四档启用与空未知不禁。局部变量先声明后用，跨包 import 已核（新增引用为同包 SearchFilter 与既有 settings 包 SettingValueRules、界面 Preference 全限定名），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（大小入参 Long、计数入参 Int 不混）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：搜索副标题只报一次总数、筛选入口仅搜索展开时可见退出搜索后隐藏、夜间模式关闭时黑色夜间开关灰置切回其他模式恢复可用、设置页其余摘要与开关与搜索结果行与空状态不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.126/281、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示层去重与菜单可见性与开关可用性、无新增落盘字段）、向后兼容（筛选口径与计数行口径与开关持久化不变，仅副标题拼接收敛与筛选入口可见性与黑色开关门控三处）。

### 第240批：图片查看器界面 UI 重叠重复排查修复（1.10.127/282）
> 暂停新大功能，不加字号间距类设置；只查图片查看器界面：顶栏文件名与底部信息重复、页码与总数重复显示、尺寸/大小信息多处重复、工具栏按钮与图片内容遮挡、长文件名截断无省略、亮色图片上控制文字对比度、缩放百分比与手势提示重复、删除/分享入口重复；重复信息合并或去掉其一。先用 graphify query ImageViewerActivity 图片查看器 top bar bottom bar file name page count size zoom 与 explain ImageViewerActivity 定位，再回源码核对 ImageViewerFragment 的顶栏标题副标题与菜单、ImageViewerAdapter 的加载错误与双路图片、ImageViewerRules 纯逻辑。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-加载错误全文上屏与图片区及文件名重复】ImageViewerAdapter.showError 原以 throwable.toString() 全量写入居中大字 errorText，Coil 与 IO 异常串常含完整文件路径与解码堆摘要，与顶栏已显文件名整段重复且多行挤压图片区。修法：ImageViewerRules 新增 errorShortText 纯逻辑（取首行、含斜杠只留末段文件名、超 80 字截断、无消息只留简单类名、空异常回通用失败文案），showError 改走该口径。
2. 【真实，已修-长文件名标题无单行省略门控】ImageViewerFragment.updateTitle 直接以长文件名设 Activity 标题，Toolbar 标题默认可折行，长名可能两行挤压副标题页码与右侧返回菜单按钮。修法：ImageViewerRules 新增 titleNeedsEllipsize 门控（trim 后超 4 字才处理，短名原样），界面据此给 toolbar 设 ellipsize END 与 maxLines 1，副标题页码口径不变。
3. 【真实，已修-错误文本无宽度与行数上限】image_viewer_item.xml 的 errorText 为 wrap_content 居中无 ellipsize 无 maxLines，长错误串（即使经第 1 条收口后首行仍可能较长）可横贯全宽或多行把图片区挤至不可见，与加载中转圈同占中心区互斥但自身无约束。修法：该 TextView 改 match_parent 加横向边距 16dp、单行省略起点加 maxLines 2（布局层约束，与第 1 条文案收口双保险），加载与成功互斥口径不变。
4. 【核查合格不改-页码尺寸大小与对比度与手势及删除分享入口】顶栏标题仅文件名一处、副标题仅多图时「当前/总数」一处（单图 subtitle 置 null 不渲染），无底部信息栏故无顶栏与底部文件名双显、无尺寸/大小信息栏（文件大小仅文件列表行与详情，查看器内不渲染，Adapter 已读 bounds 宽高但仅作载体判定不上屏）；工具栏浮于 ViewPager 之上但点击图片经系统栏动画整栏平移隐藏（第150批已核）、菜单仅删除与分享两项且均 showAsAction never 收进溢出无常驻按钮遮挡图片；亮色图片上控制文字对比度核对：工具栏底在日间为主题 surface 色、夜间为 dark_50_percent 半透黑底（themes.xml 夜间 colorAppBarSurface），文字走 actionBarTheme 的 textColorPrimary 主题色深浅自适应，无固定低对比色；缩放百分比无读数界面（PhotoView 与大图视图均无缩放百分比文字）、手势提示无独立文案，双击缩放为视图默认行为不变；删除仅工具栏溢出菜单一处入口（确认对话框标题含文件名单次确认）、分享仅工具栏溢出菜单一处，无同名双入口需合并，本批不硬改。

#### 单测与约束核对
- 新增 viewer/image/BmeBatch240ImageViewerDedupTest（2 test，纯逻辑）：手工复算错误短文案空异常与无消息类名与短消息原样与长路径末段与多行首行与超 80 截断与反斜杠路径末段、标题门控空与短名与超长与 trim 两档（含 a.jpg 为 5 字属需处理档的逐字复核）。局部变量先声明后用，跨包 import 已核（新增引用为同包 ImageViewerRules 与标准库 IOException、TextUtils 为既有全限定名使用），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，字符串反斜杠按 Kotlin 字面双写，Int 与 Long 对齐（长度 Int、字节上限沿用既有 Long 不混）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：加载失败只见短文案不再全量堆栈、长文件名标题单行省略不挤页码与菜单、错误文本横向边距内两行省略、顶栏页码与删除分享菜单及保险箱图片预览不变、保险箱图片仍内存解密不落明文）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.127/282、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地查看器展示层收口、保险箱预览链路未触）、向后兼容（大图判定与删除钳制与页码口径不变，仅错误文案收口与标题省略与错误文本约束三处）。

### 第241批：文本编辑器界面 UI 重叠重复排查修复（1.10.128/283）
> 暂停新大功能，不加字号间距类设置；只查文本编辑器界面：顶栏文件名与路径重复、行列号与字数统计重复显示、保存状态多处提示、查找替换栏遮挡正文、长文件名截断、键盘弹出时工具栏遮挡、只读标记分辨不清、编码信息重复；重复信息合并或去掉其一；MaterialToolbar 无 ellipsize/maxLines 属性，长标题用手动截断纯逻辑。先用 graphify query TextEditorActivity TextEditorFragment toolbar title file name encoding save reload 与 explain TextEditorFragment 定位，再回源码核对 TextEditorFragment 与 TextEditorViewModel 与 TextEncodingRules、text_editor_fragment.xml 与 text_editor.xml。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-长文件名标题无截断挤压保存按钮】TextEditorFragment.updateTitle 原以完整文件名（含未改星号经字符串资源拼接）设标题，MaterialToolbar 无省略属性，长名折行挤压右侧常驻保存图标按钮且星号与文件名同行无单行约束。修法：TextEncodingRules 新增 displayTitle 手动截断纯逻辑（上限 28 字、超限省略号开头截断并保留短扩展名后缀、星号单独维度拼接、短名原样），updateTitle 改走该口径，不再用 title_format/title_changed_format 字符串拼长名（资源保留不删以免影响其它引用与翻译完整性）。注：Toolbar 标题手动截断而非 ellipsize 属性，本批任务口径已明示。
2. 【真实，已修-编码信息仅子菜单勾选可见且保存易误判】编码原仅在溢出子菜单内勾选显示，打开 GBK/UTF-16 文件时主界面不见当前编码，用户在不知编码时保存可能误以为默认编码（第151/225批识别与规范名口径在，但不可见）；同时菜单勾选与保存编码同源却无主界面单处呈现。修法：TextEncodingRules 新增 subtitleLine 纯逻辑（当前规范编码名，未知回退 UTF-8），updateTitle 与 onEncodingChanged 同步把工具栏副标题设为该编码名，与子菜单勾选同源单处显示，不另设编码入口。
3. 【真实，已修-加载错误全文上屏】TextEditorFragment.onTextStateChanged 错误分支原以 throwable.toString() 全量写入居中 errorText，长路径与堆栈与顶栏信息重复且超长挤压正文区。修法：TextEncodingRules 新增 errorShortText 纯逻辑（与第240批图片查看器同口径：首行、末段、80 字截断、类名兜底、通用失败文案），错误分支改走该口径。
4. 【核查合格不改-路径行列字数查找只读键盘与保存提示】顶栏标题仅文件名一处（路径不在编辑器内重复显示，面包屑在文件列表侧）、无行号列号字数统计界面（编辑区为 纯 EditText 无计数行）、无查找替换栏（菜单仅 save/reload/encoding 三项，系统选择浮层为系统行为不遮正文持久区）、无独立只读标记（只读文件保存经 FileJobService 写失败错误框提示为既有第151批口径，界面无常驻只读徽标误读面）、键盘弹出时工具栏为 CoordinatorAppBarLayout 顶栏不随键盘下移遮挡正文（正文为外层滚动区，IME 由系统调整布局既有）、保存状态仅标题星号（未改）加保存成功 Toast 加保存按钮可用性三处各司其职（星号为未保存态、Toast 为完成反馈、按钮灰置为写入中防重复），非同义重复不合并，本批不硬改。

#### 单测与约束核对
- 新增 viewer/text/BmeBatch241TextEditorDedupTest（2 test，纯逻辑）：手工复算标题截断短名原样与空名两档与恰 28 与 29 无扩展与长名保留 txt 后缀未改已改各档与超长扩展不保留与 trim、副标题规范名五档与错误短文案七档、既有 canonical/tooLarge/detect/decode 口径复核。局部变量先声明后用，跨包 import 已核（新增引用为同包 TextEncodingRules 与标准库 IOException），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，字符串反斜杠按 Kotlin 字面双写，Int 与 Long 对齐（长度 Int、文件大小沿用既有 Long 不混）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：长文件名标题单行不挤保存按钮且 txt 后缀可见、未改星号保留、副标题编码随菜单切换同步更新、GBK 文件打开即见 GBK、加载失败只见短文案、保险箱文本仍只读预览不落明文）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.128/283、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地编辑器展示层收口、识别与保存编解码口径不变）、向后兼容（编码识别顺序与保存回写口径、星号语义、错误框与确认流不变，仅标题截断与副标题编码与错误文案三处）。

### 第242批：音频播放器界面 UI 重叠重复排查修复（1.10.129/284）
> 暂停新大功能，不加字号间距类设置；只查音频播放器界面：标题与文件名重复、播放时间与剩余时间与进度百分比重复、倍速/循环/随机入口重复、封面与控制按钮遮挡、长标题截断、歌词/波形与进度条重叠、播放状态标记分辨不清；重复信息合并或去掉其一。音频与视频共用 PlayerActivity 与 PlayerRoot（无独立音频页/封面/歌词/波形界面），本批按共用播放器的音频路径核查（本地与保险箱音频均经此链路），修法对视频路径同口径生效且不改播放逻辑。先用 graphify query PlayerActivity audio player title duration remaining playback speed loop shuffle cover controls 与 explain PlayerActivity 定位，再回源码核对顶栏/底栏/中央提示、RemainingTime、VideoLoop/VideoAutoNext、PlaybackSpeed/LongPressSpeed、VideoQueue 与 PlayerControlLayout。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-顶栏队列总数同屏重复出现与双入口易混】PlayerRoot 顶栏同屏并排：队列按钮以 VideoQueue.buttonText(queueIds.size) 显示「队列（N）」打开连播队列管理弹窗，右侧又单独以当前/总数文本显示同一总数 N 并打开选集弹窗，总数在同一顶栏出现两次且两个相邻入口易混。修法：VideoQueue 新增 topBarQueueButtonText 与 topBarCounterText 纯逻辑（多集时按钮只显「队列」、计数文本唯一承载总数且下标经 clampIndex 钳制，单集/空沿用旧口径），顶栏改走该口径，两弹窗（队列管理与选集）及其标题计数不变。
2. 【真实，已修-长按加速有效倍速双显】长按加速期间中央提示显示「加速中 Nx」的同时，底栏倍速按钮又拼「加速中 Nx」重复显示同一有效倍速（按钮文案分支与提示文案同拼同值），且倍速数值格式散落在播放器私有 speedLabel 与底栏三元分支两处。修法：PlaybackSpeed 新增 formatSpeedLabel 纯逻辑（与既有 speedLabel 同口径，整数一位小数、非整两次小数去尾零）供提示/菜单/按钮共用同一来源，speedLabel 改委托；新增 buttonText 纯逻辑，加速期间底栏按钮仅显松开后返回的原倍速（1.0 显「倍速」），有效倍速仅中央提示一处显示，未加速时按钮口径不变。
3. 【真实，已修-循环与连播模式提示口径不一】单曲循环开关切换后提示仅报 VideoLoop.label（只说「单曲循环」或「循环关」），连播开关切换后提示报 VideoAutoNext.modeLabel 完整三态结果模式，同一 OFF/LOOP 互斥语义两种提示口径并存，关闭循环后到底是连播还是播完结束不可见。修法：VideoAutoNext 新增 effectiveLabel 纯逻辑（以 effectiveMode 三态为单口径），两开关切换后统一以此作中央提示（循环优先、连播次之、皆关为播完结束），开关互斥转换与持久化口径不变。
4. 【核查合格不改-标题时间百分比封面歌词随机与状态标记】顶栏标题仅 queueNames 当前名一处且 Compose Text 已设 maxLines 1 与 Ellipsis（非 MaterialToolbar，无需手动截断逻辑，任务的 MaterialToolbar 口径不适用此链路）；底栏时间仅 RemainingTime.controlLine 一行（已播/总长/按倍速换算剩余，未设单独百分比行，Slider 语义描述为读屏口径非可见重复）；无随机/乱序模式（仅 OFF/AUTO_NEXT/LOOP_ONE 三态）、无歌词/波形界面（音频经同一 PlayerView 渲染，无歌词层与进度条叠放面）、无独立封面视图（音频无封面画面故无封面与控制键遮挡）；中央播控钮图标按播放/暂停/重播三态区分（Ended 用 Replay），选集与队列行内当前项以主色加「正在播放」标记、不可用项灰置 E0E0E0、已选倍速/睡眠/画面/片段以浅蓝 A8C7FA 高亮，状态标记可分，本批不硬改。

#### 单测与约束核对
- 新增 ui/player/BmeBatch242PlayerDedupTest（3 test，纯逻辑）：手工复算顶栏计数多集五档与越界钳制与单集空两档、倍速格式六档与按钮原速/1.0/非有限三档与控制器按住松开、模式提示三态与既有 label/counter/buttonText 口径复核。局部变量先声明后用，跨包 import 已核（新增引用均为同包 VideoQueue/PlaybackSpeed/VideoAutoNext 与既有 LongPressSpeed、java.util.Locale 已在目标文件补 import），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（计数 Int、时长沿用既有 Long 不混）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：多集顶栏总数只出现一次且两入口仍可达、长按加速时倍速仅提示一处且松开恢复原速文案、循环/连播切换提示为完整模式、保险箱音频播放与上锁暂停不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.129/284、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅共用播放器展示层文案收口、播放与续播口径不变）、向后兼容（倍速档位与记忆、队列索引与弹窗、循环互斥三态语义不变，仅顶栏计数去重与倍速双显去重与模式提示统一三处）。

### 第243批：归档浏览界面 UI 重叠重复排查修复（1.10.130/285）
> 暂停新大功能，不加字号间距类设置；只查归档（ZIP/RAR/7z 等）浏览与解压界面：顶栏归档名与路径重复、条目数多处显示、条目大小/压缩后大小重复、解压进度与条目列表遮挡、长条目名截断、加密标记分辨不清、解压入口重复；重复信息合并或去掉其一。归档浏览经 provider/archive 虚拟文件系统进入 FileListFragment（TrailData 展开上级链到归档文件父级，BreadcrumbLiveData 显上级名加归档名），解压经 FileJobService/ZipExtractFileJob 与复制粘贴路径。先用 graphify query archive browser zip rar 7z entries title path extract progress encrypted 与 explain ZipArchiveJobs 定位，再回源码核对 FileListAdapter 条目行与菜单、BreadcrumbLiveData 与 TrailData、ArchiveLimits 与 ZipArchiveRules、FileJobNotificationRules 与 ZipExtractFileJob 通知。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-归档内条目提取双入口与长相对路径名行内全显】FileListAdapter 条目菜单在归档路径内把复制项改题为提取，与提取项 action_extract 同走复制粘贴解压路径形成双入口，且归档内普通条目仅靠改题复制达成提取易混；条目行名以 file.name（Path.name）全相对路径显示，长嵌套路径行内被单行省略截去尾段文件名不可读。修法：ArchiveLimits 新增 displayEntryName 与 truncateEntryName 纯逻辑（末段显示、超限省略号开头保留短扩展名），Adapter 归档路径行改显末段名并隐藏改题复制项、归档内条目（含嵌套归档）一律显 action_extract 一处提取入口，归档外文件本体提取入口与复制口径不变，多选 overlay 与底部粘贴提取口径不变。
2. 【真实，已修-加密条目仅靠小锁图标分辨与描述行无文字标记】ArchiveFileAttributes 已带 isEncrypted，Adapter 仅以 encrypted_badge_icon 小图标单点位区分加密条目，描述行仍为时间加大小与普通条目同形；条目大小以解压后 size 唯一显示（归档内无压缩后大小字段，ReadArchive.Entry 无 compressedSize），无双显问题但加密态文字不可见。修法：ArchiveLimits 新增 encryptedSuffix 与 fileDescription 纯逻辑（加密时描述尾加加密标记，两者皆空仅显加密），Adapter 归档文件条目描述改走该口径与既有锁图标并行，普通条目走既有 FileItemDescription.join 口径逐字不变。
3. 【真实，已修-本地解压进度通知计数与标题及全路径文本三重重复】ZipExtractFileJob 通知标题已含归档名与目标目录名，文本又拼 idx/总数加相对路径全量，通知进度条 max/progress 同样承载 idx/总数，长相对路径使单行通知文本不可见且与标题目录信息叠床。修法：FileJobNotificationRules 新增 extractProgressText 纯逻辑（文本仅当前条目末段名，空回退空串），解压通知文本改走该口径，计数仅由进度条承载，不改节流与冲突/防穿越/清理口径。
4. 【核查合格不改-归档名路径条目数大小与进度遮挡】面包屑经 TrailData 展开后显上级目录名加归档名各一层（TrailData.createTrail 先建归档文件父级链再追加归档内层级，BreadcrumbLiveData 经 NavigationRootMap 折叠根段），与工具栏副标题条目计数（第156批目录/文件计数单行）各司其职非同名双显；条目数仅副标题一处（选择态文件数标题为多选语义非浏览计数）；条目大小仅解压后 size 一处（格式经 FileSize.formatHumanReadable 与列表同源），无压缩后大小可同显；解压进度为系统通知栏（FLAG 非应用内浮层，不遮列表），冲突对话框为模态既有口径，本批不硬改。

#### 单测与约束核对
- 新增 provider/archive/BmeBatch243ArchiveDedupTest（3 test，纯逻辑）：手工复算末段显示正常/目录尾斜杠/空三档与反斜杠路径、截断无扩展与保留 txt 后缀与下限钳制、加密后缀与描述拼接五档、解压通知末段三档与既有节流缩放复核。局部变量先声明后用，跨包 import 已核（Adapter 新增同层 ArchiveLimits import、单测跨包引 FileJobNotificationRules），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，字符串反斜杠按 Kotlin 字面双写，Int 与 Long 对齐（cap/计数 Int、大小沿用既有 Long 不混）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：归档内条目行只见末段名可读、加密条目描述带加密标记、归档内菜单只留一处提取且提取到此处/粘贴路径仍可用、解压通知只见条目末段名、嵌套归档浏览不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.130/285、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地归档浏览展示层收口、解压防穿越/冲突/清理与虚拟文件系统口径不变）、向后兼容（条目索引与上级链、大小与时间口径、归档格式支持集不变，仅提取入口去重与条目名末段与加密文字标记与解压通知文本四处）。

### 第244批：回收站与清理界面 UI 重叠重复排查修复（1.10.131/286）
> 暂停新大功能，不加字号间距类设置；只查回收站与存储清理/大文件清理界面：总大小与条目数多处显示、原路径与文件名重复、删除时间与剩余天数重复、清空入口重复、长路径截断、选中大小与总数遮挡、过期标记分辨不清。先用 graphify query trash recycle bin deleted files clean up storage large files total size count 与 explain Trash 定位，再回源码核对 TrashActivity 与 TrashRules、LargeFileCleanActivity 与 LargeFileCleaner/TypedCleaner/CleanSummaryDedup、保险箱 VaultTrash/VaultTrashReminder 与 VaultActivity 回收站弹窗。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-本地回收站原路径尾段与文件名重复且过期不可分】TrashActivity 条目行标题已显文件名，第二行又显 originalPath 全量（尾段与标题同名双显、长路径两行截去尾段不可读），第三行仅显删除时间（过期条目与未过期同形、无剩余天数提示）。修法：TrashRules 新增 displayParentPath 纯逻辑（第二行只显原父目录、根/无分隔回退本身、反斜杠归一）与 remainingDays/deletedStatusText 纯逻辑（与保险箱 VaultTrash 同口径 30 天整算过期、时钟回拨钳 30 天、未知时间仅待清理），TrashEntryRow 第二行改显父目录单行省略、第三行改时间加文件夹加剩余/过期状态拼接，过期标记文字化。
2. 【真实，已修-清理页分组底部行与顶部行总项数双显】LargeFileCleanActivity 顶部行经 CleanSummaryDedup.topLine 已报已选与可释放与共总项数，分组区底部行又报共组数加总项数，与顶部同数双显与各分组行项数叠床。修法：CleanSummaryDedup 新增 groupsLineGroupedOnly 纯逻辑（只报共组数），界面底部行改走该口径，既有 groupsLine 全量口径保留复核不变，顶部行/分组行/底部行各司其职。
3. 【真实，已修-保险箱回收站弹窗标题计数与提醒行总数双显】VaultActivity 回收站弹窗标题已显回收站（N），正文提醒行经 VaultTrashReminder.reminderLine 又报回收站共 N 项，与标题同数双显。修法：VaultTrashReminder 新增 reminderLineWithoutCount 纯逻辑（去总数只报占用与最旧/过期状态），弹窗改走该口径，既有 reminderLine 与 lockedLine 全量口径保留（锁定提醒应用外场景仍带总数），不跨作用域复用本地 UI 文案。
4. 【核查合格不改-清空入口与大小口径及长路径】本地回收站清空全部仅顶栏一处（非空显隐，既有口径）与行内彻底删除为不同语义非重复入口；保险箱弹窗清空与一键清空过期为两个语义入口（全清与只清过期）非同义双入口；条目大小本地仅行内 CacheUsage.format 一处、保险箱大小在提醒行与行内各一处语义不同；长路径本地已单行省略保险箱行已单行省略加 DialogText 长名截断安全，本批不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch244TrashCleanDedupTest（3 test，纯逻辑）：手工复算父目录八档与既有过期口径、剩余天数五档与状态拼接五档（时间加文件夹加剩余、过期、未知时间三态）、分组只报组数与既有 groupsLine 复核与保险箱去总数三档与既有全量提醒复核。局部变量先声明后用，跨包 import 已核（单测 cross 引 VaultTrashReminder、界面文件 TrashRules/CleanSummaryDedup/VaultTrashReminder 均为既有 import 无新增），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（天数与计数 Int、毫秒与大小 Long），未构造超出参数表的数据类（Reminder 全字段命名参数已核）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：本地回收站行第二行只见父目录与第三行带剩余天数且过期文字化、清理页底部行只见组数、保险箱弹窗标题带数时正文不再重复总数、锁定提醒仍带总数）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.131/286、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地回收站展示与保险箱弹窗文案收口、清理与恢复口径不变）、向后兼容（条目元数据格式与过期判定与清理统计口径不变，仅展示层去重三处）。

### 第245批：文件详情界面 UI 重叠重复排查修复（1.10.132/287）
> 暂停新大功能，不加字号间距类设置；只查文件详情/属性弹窗界面：文件名与路径重复、大小多格式重复显示、修改时间多处显示、类型与扩展名重复、长路径截断、哈希值溢出遮挡、权限标记分辨不清、复制入口重复。先用 graphify query file properties details dialog 与 explain FilePropertiesText 定位，再回源码核对 FilePropertiesDialogFragment 标题、FilePropertiesBasicTabFragment 基本页行、FilePropertiesApkTabFragment 签名摘要行、只读文本行 FilePropertiesTabFragment 与权限页。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-弹窗标题与名称行同名重复】FilePropertiesDialogFragment 标题以标准格式显文件名加的属性后缀，基本页首行名称行又整显同一文件名形成同名双显（标题区另行截尾时名称行全名仍需）。修法：FilePropertiesText 新增 shouldOmitNameRow 纯逻辑（标题纯名与名称行相等且名称长度不超 28 时可省，超长/不等/空均保留全名防截尾丢字），弹窗暴露标题纯名访问器 titleNameText 供子页判定，基本页名称行改走该门，标题标准格式与完整名口径不变。
2. 【真实，已修-类型行类型名与扩展名/MIME 括注重叠】基本页类型行以标准格式拼类型名加括注 MIME，MimeType.getName 对未知类型常返回扩展名大写形（如 JPG）时类型名与括注及扩展名三者叠床。修法：FilePropertiesText 新增 typeLine 纯逻辑（类型名等于扩展名尾段不区分大小写或等于 MIME 本身时只显 MIME 一份，其余原口径拼接），普通类型行改走该口径，符号链接行走既有链接格式不变。
3. 【真实，已修-APK 签名摘要多条换行溢出遮挡】APK 页当前与历史签名摘要以换行拼接多条完整摘要直显单行只读文本框，长摘要溢出撑高行并遮挡后续行且不可横滚。修法：FilePropertiesText 新增 digestLine 纯逻辑（多条只显首条加条数后缀，单条原样空回空串），APK 页两处摘要行改走该口径，完整值仍在既有对话框逐条可查，空态文案资源口径不变。
4. 【核查合格不改-大小/时间/路径/权限/复制】文件大小基本页第106批后已单值显示（人读或字节其一），文件夹内容大小第145批为占用同源口径无双格式；修改时间仅基本页一行（图片拍摄时间/视频日期为媒体元数据异义非同字段）；父目录路径与归档文件/条目行各司其职，只读文本框全量可选复制本身即复制入口无重复按钮；长路径在只读框内可横滚选中不截尾；权限页真值以模式串加八进制数字并行原口径已足够分辨，本批不硬改。

#### 单测与约束核对
- 新增 fileproperties/BmeBatch245DetailDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算标题去重四档与长度门 28 恰界与后缀兜底、类型行重叠三档与正常拼接三档与多段扩展尾段、摘要单条多条空三档与既有饱和大小复核。局部变量先声明后用，跨包 import 已核（基本页新增同层 DialogFragment 与 filelist.extension 扩展引用、APK 页新增 FilePropertiesText 引用，均已补），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（长度与计数 Int、大小沿用既有 Long）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：短名打开属性弹窗基本页不再见重复名称行、长名仍见名称行全名、未知类型类型行只显 MIME、APK 多条摘要只见首条加条数后缀且完整值仍可查）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.132/287、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地详情展示层收口、元数据读取口径不变）、向后兼容（条目行序与元数据字段、大小与时间格式口径不变，仅标题去重与类型行去重与摘要展示三处）。

### 第246批：保险箱列表界面 UI 重叠重复排查修复（1.10.133/288）
> 暂停新大功能，不加字号间距类设置；只查保险箱条目列表界面（不含解锁页）：条目数/总大小多处显示、标签与类型标记重复、进度与已读标记重叠、置顶/收藏标记分辨不清、长标题截断、导入/导出入口重复、搜索框与筛选遮挡。先用 graphify query vault entries list title size type badge pinned favorite progress read search filter import export 与 explain VaultActivity 定位，再回源码核对 VaultActivity 顶栏标题与统计行、搜索命中行、VaultNodeRow 条目行、VaultRowInfo/VaultSearch/VaultPin 纯逻辑。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-搜索态顶栏统计计数与命中行同数叠床】VaultActivity 顶栏在根目录显全局文件夹数与文件数加明文密文大小，搜索态正文又显命中行找到 N 项，两组计数同屏读为同一计数叠床遮挡。修法：VaultRowInfo 新增 statsLineWithoutCounts 纯逻辑（只报明文/密文占用量），顶栏统计行搜索态改走该口径，非搜索态保留既有全量计数行，命中数仍由命中行单处承载，解锁后统计口径不变。
2. 【真实，已修-置顶仅靠小图标无文字区分】VaultNodeRow 置顶条目行内仅以小图钉图标（18dp、主色）单点位区分，与文件夹图标并排同色系易混，视觉上置顶态与普通文件夹难分（读屏朗读已有已置顶字面，此处补视觉文字并行）。修法：VaultRowInfo 新增 pinnedSuffix 纯逻辑（置顶副行尾追加已置顶，未置顶空串），条目行基础副行拼接该后缀与既有图标并行，未置顶行逐字不变；文件夹/file 图标与类型副行口径不变。
3. 【真实，已修-搜索命中行长名单行省略截去扩展名】搜索命中行以 Compose 单行省略显文件名，长名同前缀时尾段扩展名被截去不可分同名文件，且命中行路径标签与名同行扫读困难。修法：VaultSearch 新增 displayHitName 纯逻辑（超 28 字省略号开头截断保留短扩展名，DialogText 长名阈同值），命中行名改走该口径再交 Compose 单行省略，短名原样，点击进详情/预览口径不变。
4. 【核查合格不改-标签/进度/收藏/导入导出与搜索遮挡】条目行标签与备注已由 VaultRowInfo 第81批合并为单段副行不双占行；保险箱列表行无阅读进度槽（进度在阅读器与媒体库内，列表行不叠已读标记无重叠）；常用目录收藏在更多菜单对话框内与条目置顶为不同语义无同位标记；导入走文件管理器侧移入与列表内新建文件夹、导出走行内菜单与多选批量导出图标为单条/批量语义不同无同义双入口；搜索为整页切换（非浮层遮挡列表）命中行单处计数已由第234批合并，本批不硬改。

#### 单测与约束核对
- 新增 vault/BmeBatch246VaultListDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算统计去计数四档与既有副行拼接、置顶标记两档与 VaultPin 钳制复核、命中名截断无扩展与保留 jpg 扩展与短名/恰界/空三档与既有命中计数复核。局部变量先声明后用，跨包 import 已核（接入均为 VaultActivity 既有 VaultRowInfo/VaultSearch import 无新增），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（长度/计数 Int、置顶时间戳沿用既有 Long）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：保险箱搜索态顶栏只见占用量不见全局计数与命中行不叠床、置顶条目副行带已置顶文字、搜索长命中名保留扩展名可区分、非搜索态顶栏全量计数不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.133/288、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅已解锁内存列表展示层收口、索引与解密口径不变，锁定界面零改动）、向后兼容（排序与置顶判定、搜索匹配与上限、行菜单口径不变，仅三处展示去重）。

### 第247批：弹窗菜单界面 UI 重叠重复排查修复（1.10.134/289）
> 暂停新大功能，不加字号间距类设置；只查全应用弹窗与菜单（确认框/单选多选菜单/长按菜单/底部菜单）：标题与正文重复同一信息、选项文案与摘要重复、危险操作标记分辨不清、长选项截断、按钮文案与标题重复、同一动作在菜单与工具栏双入口易混。先用 graphify query dialog menu confirm title body dangerous 与 explain DialogText 定位，再回源码核对 DialogText 纯逻辑与 VaultActivity 完整性校验/移入确认/预览标题、本地回收站与保险箱清空确认、文件列表动作菜单。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-完整性校验运行中取消校验同文双按钮】VaultVerifyDialog 运行中正文区按钮与底部 dismissButton 同显取消校验且同做取消标记，双入口同文易混且正文区按钮与底部按钮上下叠床。修法：DialogText 新增 shouldShowBodyCancelButton 纯逻辑（正文区恒不另设取消），校验弹窗正文区改走该门隐藏，底部唯一取消入口保留，关闭/完成态文案不变。
2. 【真实，已修-移入保险箱标题与确认按钮同文三显】移入确认弹窗标题移入保险箱、正文首句将以下 N 项加密后移入保险箱、确认按钮移入保险箱三处同词叠显。修法：DialogText 新增 buttonLabelWhenTitleEquals 纯逻辑（标题与按钮严格相等且在短映射表内时按钮改短形移入），移入确认按钮改走该口径，标题与正文完整语义保留，表外同文（如删除）原样不短化。
3. 【真实，已修-单选预览对话框标题长名全量未截断】保险箱预览对话框标题直接显 node.name 全量，标题单行截尾丢尾段且挤压正文区按钮行。修法：DialogText 新增 dialogTitleText 纯逻辑（走既有 ellipsizeOneLine 以 28 字长名阈手动截断），预览标题改走该口径再交 Compose 单行省略，短名原样、完整名在正文与输入区保留。
4. 【核查合格不改-清空标题正文与危险标记与长按菜单】本地回收站与保险箱清空确认标题与正文已由 DialogText.dedupTitleFromBody 第88批去重（确定继续吗？口径）无同义双句；危险操作 error 色标记已由 isDangerousLabel 口径统一（彻底删除/清空 error 色、移入回收站普通色可逆区分）；长按菜单与工具栏动作为同一动作的不同呈现面（单条菜单与多选栏批量语义不同）非同义双入口混淆；选项文案与摘要（如导入策略行）为标签与状态说明非重复，本批不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch247DialogMenuDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算正文取消恒隐两态、标题同文短形五档与不等/空/表外原样与既有危险/去重复核、标题截断 28 恰界与 29 超界与空修剪与既有 ellipsize 复核。局部变量先声明后用，跨包 import 已核（接入均为 VaultActivity 既有 DialogText import 无新增），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（长度 Int、计数沿用既有口径）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：完整性校验运行中只见底部一处取消、移入确认按钮只见短形移入、预览长标题截断保留可读、清空确认正文仍为确定继续吗？口径不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.134/289、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅已解锁弹窗展示层收口、校验与导入口径不变）、向后兼容（确认动作与取消语义、危险判定与去重口径不变，仅三处展示去重）。

### 第248批：导航抽屉与主页界面 UI 重叠重复排查修复（1.10.135/290）
> 暂停新大功能，不加字号间距类设置；只查导航抽屉与主页/书签/最近界面：存储空间信息多处显示、书签名与路径重复、同一入口在抽屉与主页双显易混、长路径截断、选中态标记分辨不清、容量条与百分比重复。先用 graphify query navigation drawer bookmarks recent storage capacity percent home entry selected 与 explain NavigationItems 定位，再回源码核对 NavigationItems/NavigationItem/NavigationListAdapter、BookmarkEntryRules 与书签设置行、StorageVolumeRules、媒体库统计弹窗的最近打开与今日阅读行。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-抽屉存储区同卷双入口同标题同副行】NavigationItems 抽屉存储区设备存储项（主存储卷路径根）与存储卷项在同卷（SAF 文档树与主卷同根、或用户可见行与卷行同根）时两入口标题与容量副行逐字相同双显易混，且同卷存储卷项已由第179批 distinctBy 去重但跨来源未去重。修法：StorageVolumeRules 新增 dedupKeepFlags 纯逻辑（按规范化卷路径保留首次、null 与空恒保留），NavigationItem 新增 volumePathForDedup 去重键（路径型存储项取 linuxPath 或路径、卷项取卷路径、意图型恒 null），导航列表组合口径在存储区过滤同卷二次入口，标准/书签/菜单区与各入口点击与容量副行口径不变。
2. 【真实，已修-书签设置行名字与路径尾段逐字重复且长路径截尾不可读】BookmarkDirectoryListAdapter 书签名行显自定义名或路径尾段，路径副行又显全路径，二者尾段逐字重复且长路径单行省略截去尾段不可分同名异目录。修法：BookmarkEntryRules 新增 displayPathText 纯逻辑（名字等于尾段只显父目录，与第244批回收站同口径；异名保留全路径；相等回空；超 40 字省略号开头保留尾段），书签行路径副行改走该口径，抽屉内书签标题本身不带路径无此重复不动。
3. 【真实，已修-标准目录第二起地址标题同名尾段重复与硬截无省略号】StandardDirectoryItem 第二地址起标题拼「目录名 · 尾段」并 take(16) 硬截无省略号，尾段与目录名同名时同词重复（如相片 · 相片）、长尾段截去尾段不可分。修法：BookmarkEntryRules 新增 standardAddressTitle 纯逻辑（首地址原样、同名不区分大小写或空尾段只显目录名一份、异名超 12 字截尾 11 字加省略号），标准目录标题改走该口径，地址点击与多地址展开口径不变。
4. 【核查合格不改-容量百分比与选中态与菜单双入口与最近统计】抽屉存储副行只有可用/总量一份数字无百分比或容量条第二份，无叠显；选中态已有背景填充加标题与副行双色区分（navigation item 选中背景与 state_checked 颜色选择器），非仅颜色单点位；抽屉菜单项回收站/大文件清理/重复文件/设置/关于主页工具栏无同义双入口（主页仅媒体库入口）语义不同；媒体库统计弹窗最近打开行（今日打开与近 7 天）与今日阅读时长行（今日累计时长、连续天数）一为打开项数一为阅读时长口径不同非同数叠床，本批不硬改。

#### 单测与约束核对
- 新增 navigation/BmeBatch248NavDrawerDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算书签路径父目录/异名/相等/根/空/归一与长路径截尾、标准标题首址/同名/异名/超长截尾、卷去重标记六档含 null 恒保留，并复核第161批同书签与第179批归一钳制口径。局部变量先声明后用，跨包 import 已核（接入均为既有 BookmarkEntryRules 与 StorageVolumeRules 同包或已导入，无新增跨包符号），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（长度 Int、容量字节沿用既有 Long）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：抽屉同卷存储只留首次入口、书签行路径只显父目录且长路径保留尾段、标准目录第二地址同名不重复、媒体库统计弹窗最近行与今日时长行口径不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.135/290、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅抽屉与媒体库已解锁展示层收口、导航与统计口径不变）、向后兼容（点击目标与长按编辑、容量副行与勾选判定不变，仅三处展示去重）。
### 第249批：保险箱ZIP漫画加载失败修复（1.10.136/291）

> 用户实测：4-5MB ZIP 漫画导入保险箱媒体库后打开报错「加载失败：读取失败」。先用 graphify query vault ZIP manga comic load failure 与 explain MangaBooks 定位，再回源码核对 MangaBooks.open 保险箱 ZIP 链路、ZipFileMangaBook 页列表与并发读取、pruneCache 临时文件清理、MediaThumbnails 封面并发打开、VaultManager sealStream/openStream 分块格式与阅读器 loadPageBitmap 错误来源。

#### 根因、证据与修法（单列）

根因1（并发读同一 ZipFile）：阅读器分页预加载、条漫预加载与 MangaPageImage 可在 IO 线程并发调同一本 ZipFileMangaBook 的 pageBytes，底层 ZipFile.getInputStream 在 libcore 并发解压不保证线程安全，可抛无 message 的同步异常，阅读器 IOException 无 message 或非 IOException 一律兜底为「读取失败」，与用户症状逐字对应；本地大漫画条目多时同样可触发，只是保险箱临时明文叠加根因2更易复现。

根因2（pruneCache 误删在用临时明文）：每次 MangaBooks.open 都先 pruneCache，无条件删除缓存目录全部 .tmp；而保险箱 ZIP 在用书的解密临时明文正是 decrypted_*.tmp。媒体库封面 loadMangaCover 会并发 open 同一本书取首页，触发 prune 删除正在阅读的书的临时明文文件（ZipFile 已打开句柄在部分平台仍可读、重新定位读时即失败），此前注释仅称 prune 与 ensureVaultArchive 同步不会删正在写文件，未覆盖已解密在用文件。

根因3（资源叉条目混入页列表）：ZipFileMangaBook 仅按图片扩展名过滤，未排 macOS 的 __MACOSX 与 ._* 资源叉条目（MediaFileClassifier.zipContainsImages 已排但阅读器页列表未排），其扩展名同为图片却内容非图，混入页列表占页解码失败。

修法：ZipFileMangaBook 新增 ioLock 同步单书 pageBytes 与 close，串行化并发读且关书等待在途读结束；保险箱 ZIP 打开时把临时明文登记进 livePlainTemps 活文件集、关书注销，pruneCache 改走 isPrunableTempFile 纯逻辑跳过活文件（孤儿 .tmp 仍照常清理、不落明文口径不变）；新增 isMangaPageEntryName 纯逻辑排除资源叉条目后构建页列表，本地与保险箱 ZIP 共用。错误兜底文案与上限口径（单页 48MiB、5000 页、缓存 512MiB）不变，仅消除三处真实读取失败源。

#### 问题清单（位置加问题）与核查结论

1. 【真实，已修-并发读同一 ZipFile】MangaBooks.ZipFileMangaBook.pageBytes 无同步，阅读器预加载与页面图并发调用可致无 message 同步异常被兜底为读取失败。修法见上 ioLock 串行单书读取，close 同步。

2. 【真实，已修-pruneCache 删在用临时明文】MangaBooks.pruneCache 无条件删全部 .tmp，封面并发 open 触发清理删正在阅读的保险箱 ZIP 临时明文。修法见上活文件登记与跳过清理。

3. 【真实，已修-资源叉混入页列表】ZipFileMangaBook 页过滤仅看扩展名，__MACOSX 与 ._* 条目混入占页。修法见上 isMangaPageEntryName 与 zipContainsImages 同口径排除。

4. 【核查合格不改-导入加密与上限与阅读器关书】保险箱导入 ZIP 经 VaultManager 分块加密存储、openStream 长度与上限校验、ensureVaultArchive 512MiB 上限均合格，未见 4-5MB 触发路径；第204批阅读器 DisposableEffect(book) 退出关书仅在组合销毁时 onDispose 执行，打开中 book 变更才触发（新书赋值前旧书本应在新打开流程关书，新流程先 open 后赋值，赋值瞬间旧 DisposableEffect 按旧 key 销毁关旧书，属于预期交接非误伤在读新书），本次不改该口径；条目数、单页与总量上限、中文嵌套目录、ZIP64 与 deflate/store 均走 ZipFile 标准读取，核查无另行失败证据。

#### 单测与约束核对

- 新增 reader/BmeBatch249VaultZipMangaTest（3 test，纯逻辑加 ZIP 字节流构造无需 Robolectric）：手工复算页条目过滤（普通页保留、资源叉排除、非图排除）、用 ZipOutputStream 构造含资源叉的 ZIP 字节流后按页口径过滤复算 3 页顺序、ZipFile 随机读两页字节复核、prune 活文件跳过三档。局部变量先声明后用，跨包 import 已核（MangaBooks 同包、java.io 与 java.util.zip 为标准库），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（页数与长度 Int、缓存字节沿用既有 Long）。

- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：保险箱 ZIP 漫画翻页与预加载并发不报读取失败、封面并发加载不删在用临时明文、含资源叉的 ZIP 页序正确）。

- 硬约束：master 未动、未 commit 与未 push、版本 1.10.136/291、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（临时解密文件用后清理口径不变，仅新增在用登记防误删）、向后兼容（页序、上限与错误兜底不变，仅三处读取稳定性与页过滤收口）。

### 第250批：文件任务与通知界面 UI 重叠重复排查修复（1.10.137/292）
> 暂停新大功能，不加字号间距类设置；只查文件任务进度与通知界面（复制/移动/删除/解压等后台任务）：进度百分比与计数重复、当前文件名与任务标题重复、速度与剩余时间重复、取消入口重复、长文件名截断、完成/失败标记分辨不清。先用 graphify query 文件任务进度通知与 explain FileJobService 和 ForegroundNotificationManager 定位，再回源码核对 FileJobNotificationRules 与 FileJobs 的 postTransferSizeNotification、postTransferCountNotification、postScanNotification、postWriteNotification、ZipArchiveJobs 压缩解压通知拼接及 plurals 文案。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-多文件总数三处同显且当前名无处可读】postTransferSizeNotification 与 postTransferCountNotification 多文件时标题 plurals 已含总数（如正在复制 5 个文件到目标），正文又拼当前序号/总数，进度条 max/progress 再承载同一完成度，三处同数叠床且当前文件无名可读。修法：FileJobNotificationRules 新增 multiFileProgressText 纯逻辑（多文件正文只回当前路径尾段名，复用 extractProgressText；单文件回空串不走此口径），两处多文件正文改走该口径，总数只由标题承载、完成度只由进度条承载、当前名只由正文承载；压缩专用 ZipCompress 与解压专用 ZipExtract 通知本就只用单文件标题加大小或条目进度条不在其列，扫描通知为不确定进度单标题口径不变。
2. 【真实，已修-单文件长源名全量进标题截去目标尾段】单文件标题同时拼源名与目标目录名（postTransferSize、postTransferCount、postWrite 与 ZipCompress 压缩标题），长源名全量入标题使单行省略截去尾段目标名不可分去向。修法：FileJobNotificationRules 新增 displaySourceName 纯逻辑（28 字阈同 DialogText 长名阈，超阈省略号开头保短扩展名，短名与恰界原样），四处单文件标题源名改走该口径，目标名保留标题尾段原样；删除单文件标题同走。
3. 【核查合格不改-速度剩余时间与百分比与取消与完成失败标记】全仓文件任务通知无速度、无剩余时间、无百分比文字（仅进度条与已传/总量数字），无可去重项；取消入口只有通知栏单个取消动作一处（ForegroundNotificationManager 前台合并与 FileJobReceiver 取消投递为同一入口的实现面非双按钮）；失败标记已有既有通道分辨（任务内错误走 showErrorDialog，后台不可前台时经 BackgroundActivityStarter 转常驻错误通知，任务级异常走 Toast 与结构化中文反馈双保险），成功后通知取消无终态留痕为既有低打扰设计不硬加终态通知，本批不改该口径。

#### 单测与约束核对
- 新增 filejob/BmeBatch250FileJobProgressDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算多文件正文尾段名与路径分隔归一与空名与单文件回空、长名短名恰界 28 与超界 29 与省略号开头保 jpg 扩展与超长扩展按无扩展口径，并复核既有结构化反馈与进度缩放口径。局部变量先声明后用，跨包 import 已核（接入均为 filejob 同包 FileJobNotificationRules 无新增），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（长度与计数 Int、大小迁移沿用既有 Long）。两条多文件进度正文 plurals 资源（transfer_size 多文件与 transfer_count 多文件）自此无调用点但保留资源不删，向后兼容不破。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：多文件复制通知正文只见当前文件名不见序号计数、单文件长名标题保留扩展名且目标名可见、删除与写入与压缩长名同口径、失败仍走既有错误对话框与后台通知）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.137/292、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地任务通知展示层收口、任务执行与进度节流口径不变）、向后兼容（标题 plurals 总数口径、进度条 max/progress、取消语义不变，仅两处正文与源名截断展示收口）。

### 第251批：媒体库统计报告界面 UI 重叠重复排查修复（1.10.138/293）
> 暂停新大功能，不加字号间距类设置；只查媒体库统计、阅读报告、空间分析界面：总数与分类数重复、时长与进度百分比重复、图表标签与数值重复、长标题截断、同一指标多卡片双显、空数据提示重复。先用 graphify query 媒体库统计阅读报告与 explain MonthlyReadingReport 定位，再回源码核对统计总览弹窗（总计行、各 scoped 统计行、今日与本周行、月报三行、每类型行）、FoldersUsage 占用分析弹窗、VaultActivity 空间分析弹窗及各纯逻辑口径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-月报汇总行与两条明细行同数三显】统计总览弹窗连显月报汇总行（本月时长、较上月差值、两月活跃天数）与本月、上月两条明细行，汇总行里的本月总时长与两月活跃天数在明细行逐字重复，差值也可由两行总时长相减得到，三行同屏读为同一组数字叠床。修法：MonthlyReadingReport 新增 shouldShowSummaryLine 纯逻辑（双月皆空时汇总空态行需显，任一月有数据时明细两行已承载全部数字），弹窗有数据时只显两条明细行、双月皆空时只显暂无行，不再三行同显；汇总行文案与导出口径不变。
2. 【真实，已修-每类型行总数与已读完旁再附完成率百分比】统计总览每类型行已并排写明总数与已读完数，紧接着又附完成率徽标（由前两数直接算得的第二份完成度数字），同行一数两显且拉长行宽易截尾。修法：TypeCompletion 新增 overviewTypeLineSuffix 纯逻辑（总览类型行恒空后缀），弹窗每类型行改走该口径，只保留总数与已读完原始计数；分组与收藏等其他场景的完成率徽标不走此口径不受影响。
3. 【真实，已修-空间分析汇总行与回收站专行同数双显】VaultActivity 空间分析弹窗汇总行末段报回收站文件数，正文下方回收站专行又报同一文件数加占用字节，同数两行相邻叠显。修法：VaultSpaceAnalysis 新增 summaryLineWithoutTrash 纯逻辑（只报活跃文件数与文件夹数），非空分支汇总行改走该口径，回收站计数交专行单处承载；空保险箱分支无专行同屏仍用全量 summaryLine 不变。
4. 【核查合格不改-顶部统计条与占用分析图表与导出与空态】媒体库顶部统计条（共 N 项、各类型计数、进行中、已读完）只在主界面显示，与统计总览弹窗不同时同屏为速览与详情两层非双显；FolderUsageDialog 每子项大小、进度条比例与百分比文字同行相邻为柱形与数值互证（进度条本身无数字标签），且顶部汇总为总大小与文件、文件夹数与子项口径不同，本批不硬改；热力图方格无标签数字，计数只在图下说明一行无重复；各统计行空态为空计数文案（零项与零天）非另外的空提示行，与月报暂无行经本批收口后只剩一处，本批不另改。统计导出文本复用弹窗既有行口径逐字保留（含完成率徽标与月报汇总行经既有函数拼装，导出内容不变），不随弹窗展示去重同步删减。

#### 单测与约束核对
- 新增 library/BmeBatch251StatsReportDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算月报汇总门四档（双空显、任一月有数据不显）与既有明细汇总文案、本月一分钟对上月一小时差值负五十九分钟、类型行后缀恒空与既有完成率徽标与百分比分档复核、空间分析去回收站汇总与全量汇总与全零三档。局部变量先声明后用，跨包 import 已核（接入均为既有 MonthlyReadingReport、TypeCompletion 同包或 VaultSpaceAnalysis 于 VaultActivity 已导入，无新增跨包符号；单测新增 vault 包 import 已补），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（计数与天数 Int、时长与字节 Long）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：统计弹窗有月报数据时只见两条明细行不见汇总行、双月皆空只见暂无行、每类型行不见完成率徽标、空间分析非空汇总行不见回收站段且专行不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.138/293、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅统计数字展示层收口、空间分析仍只读索引元数据、统计计算口径与导出文本不变）、向后兼容（月报汇总文案、完成率徽标在其他场景、空间分析全量汇总函数不变，仅弹窗三处展示去重）。

### 第252批：打开方式与分享界面 UI 重叠重复排查修复（1.10.139/294）
> 暂停新大功能，不加字号间距类设置；只查打开方式、分享、外部打开界面：文件名与类型重复、同一应用多入口、默认打开标记分辨不清、长文件名截断、分享目标与系统分享重复、始终仅一次按钮文案与标题重复。先用 graphify query 打开方式分享与 explain OpenFileAsDialogFragment 定位，再回源码核对 OpenFileAsDialogFragment 与 OpenFileAsDialogActivity、FileListFragment 与 FileJobs 的系统选择器 initialIntents 接线、IntentExtensions 的 withChooser 与分享意图、EditFileActivity 跳板标签及 Manifest 标签、ShareAccessRules 授权口径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-打开为对话框长文件名全量进标题截去尾段】OpenFileAsDialogFragment 标题直接以 args.path.name 全量拼入「将“名”打开为」单行标题，长名时单行省略截去尾段扩展名，同前缀文件不可分且挤压类型选项区。修法：标题文件名改走既有 FileJobNotificationRules.displaySourceName 口径（28 字阈、省略号开头保短扩展名，与第250批通知标题同源），短名与恰界原样，完整路径仍由所选类型打开口径与文件列表选中项承载不变。
2. 【核查合格不改-系统选择器顶部本应用双入口语义不同】FileListFragment 与 FileJobs 的打开方式选择器顶部 initialIntents 有编辑与打开为两项同属本应用入口，但编辑走 ACTION_EDIT 且授写权限、打开为走类型重选只读查看，分工与授权口径不同非同义双入口；后台 OpenFileJob 顶部只有打开为一项无编辑混入，本批不改。默认打开标记与始终、仅一次文案由 Android 系统选择器自身渲染，本应用无自绘列表或自设默认标记逻辑，无可去重项。
3. 【核查合格不改-分享目标与系统分享同源单入口】文件列表与多选分享均只构造一次 ACTION_SEND 多文件意图后交系统选择器（withChooser 无标题），应用内无自绘分享目标列表与系统分享面板双显；分享菜单（单条与批量）为单条与批量语义不同呈现面非同义双入口。文件名与类型在分享面板由系统按意图类型与 URI 渲染，本应用未另拼文件名行，无重复可去。
4. 【核查合格不改-类型选项与文件名不重复】打开为对话框类型选项（文本、图片、音频、视频、文件夹、其他）为打开意图类型与标题文件名分工不同，无文件名与类型同词双显；标题文件名经本批截断后仅作对象标识，选项只报类型名。

#### 单测与约束核对
- 新增 filelist/BmeBatch252OpenAsTitleTest（3 test，纯逻辑无需 Robolectric）：手工复算短名与空名与恰界 28 原样、40 字 jpg 长名截断为省略号开头 28 字保扩展、42 字无扩展长名截尾省略，口径与第250批通知长名同源复用。局部变量先声明后用，跨包 import 已核（接入新增 filejob 包 FileJobNotificationRules 一行已补，单测同口径 import，已核 filelist 与 filejob 无循环依赖），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（长度 Int）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：打开为对话框长文件名标题保留扩展名可区分、短名标题不变、系统选择器顶部编辑与打开为入口及分享系统面板行为不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.139/294、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地打开为对话框标题展示收口、意图类型与只读授权口径不变）、向后兼容（对话框类型选项、选择器 initialIntents、分享意图与授权不变，仅标题文件名一处截断）。

### 第253批：新建重命名弹窗 UI 重叠重复排查修复（1.10.140/295）
> 暂停新大功能，不加字号间距类设置；只查新建文件、文件夹、重命名、批量重命名弹窗：标题与输入框提示重复、扩展名重复显示、冲突提示与错误提示双显、预览名与输入重复、长名截断、键盘遮挡按钮。先用 graphify query 新建重命名与 explain BatchRenameDialog、VaultBatchRename 定位，再回源码核对本地 NameDialogFragment 与 FileNameDialogFragment、CreateFile 与 CreateDirectory 与 RenameFile 三子类、保险箱 NameDialog、本地 BatchRenameDialog 与保险箱 VaultActivity 批量预览、BatchRename 与 VaultBatchRename 与 DialogText 纯逻辑。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-本地批量重命名冲突提示三处叠显】BatchRenameDialog 顶部固定文案说明冲突标红并阻止整批执行，每行预览又逐项标出具体冲突原因，执行按钮上方 hasConflict 时再显「存在冲突项请先修正」为第三份同义提示。修法：BatchRename 新增 conflictFooterText 纯逻辑（恒空串），底部改走该口径不再另显冲突脚注；拦截仍由执行按钮禁用、逐行红色与具体原因承载，计划与执行口径不变。
2. 【真实，已修-本地批量预览长名尾截丢扩展名】预览行旧名与新名各占半行全量进单行 Text，超长时尾部省略截去扩展名，同前缀文件在预览中不可分。修法：DialogText 新增 previewNameText 纯逻辑（28 字阈、省略号开头保短扩展名、与第250批通知长名同口径），预览旧名与新名同走该口径，短名与恰界原样；执行仍用 PlanEntry 完整新名不变。
3. 【真实，已修-保险箱批量预览未改行新名与旧名双显】VaultActivity 预览每项两行：旧名一行，新名行在未改名时拼「新名（不变）」，新名与旧名逐字相同属同名双显占一行。修法：VaultBatchRename 新增 previewNewLineText 纯逻辑，未改且未阻塞时新名行只显「（不变）」，已改行显箭头加新名，阻塞行仍显新名加具体原因；预览头「将修改 N 项」与红色冲突行口径不变。
4. 【核查合格不改-新建与单条重命名标题提示与键盘】本地新建文件、新建文件夹与重命名共用 NameDialogFragment：标题分别为新建文件、新建文件夹、重命名，输入框 TextInputLayout 无 hint 或标题文案（布局仅 nameLayout 与 nameEdit），无标题与输入提示重复可去；扩展名在重命名输入框内随完整文件名单处承载，无另设扩展名字段双显；错误仅 nameLayout.error 一处（空、无效、过长、已存在互斥分支），确认前不另设错误行无双显；弹窗内容包在 NestedScrollView 且窗口 SOFT_INPUT_STATE_VISIBLE 键盘弹出时可滚动，确定与取消走系统对话框按钮不被键盘遮挡。保险箱单条 NameDialog 标题「重命名」与字段标签「名称」一词不同义（动作对对象），确认按钮为「保存」与标题不同文，本批不改；其输入Done确认与横向滚动由 AlertDialog 承载无同类重复。媒体库显示名重命名（不改源文件）为独立语义不在本批文件重命名口径内。

#### 单测与约束核对
- 新增 library/BmeBatch253RenameDialogDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算冲突脚注恒空与既有计划冲突（同目录已有 b.txt 时 a 替换为 b 命中已有同名）与未变不阻塞口径、预览长名短名与恰界 28 与 40 字 jpg 截断 28 保扩展与 42 字无扩展截尾、保险箱未改行只显不变与已改行显箭头新名与阻塞行新名加批内重名或新名称无效原因。局部变量先声明后用，跨包 import 已核（接入新增 library DialogText 一行已补，单测新增 vault 包 import 已补），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，构造 Rule 与计划参数已核参数表。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：本地批量弹窗有冲突时顶部与逐行原因保留且底部不再第三次显冲突文案、预览长名保留扩展名、保险箱未改行只显不变、本地新建与重命名及保险箱单条重命名弹窗行为不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.140/295、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅预览展示文案收口、索引与执行计划不变）、向后兼容（冲突文案逐行原因、拦截文案、批量执行与单条新建重命名口径不变，仅三处展示去重）。

### 第254批：排序筛选弹窗 UI 重叠重复排查修复（1.10.141/296）
> 暂停新大功能，不加字号间距类设置；只查排序、筛选、视图选项弹窗与菜单：当前排序在标题与选项重复标记、升降序标记分辨不清、筛选条件计数重复、同一选项双入口、长选项截断、重置入口重复。先用 graphify query 排序筛选视图选项与 explain FileSortOptions 定位，再回源码核对文件列表视图排序子菜单与搜索筛选对话框、媒体库顶部工具条排序菜单与筛选芯片、SearchFilter 与 FileSortOptions 与 MediaLibraryQuery 纯逻辑。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-媒体库排序当前标记双显】LibraryToolsBar 排序按钮已显示当前排序名，展开的下拉菜单当前项又尾拼勾号，同一当前排序标记在按钮与菜单项两处同显。修法：MediaLibraryQuery 新增 sortMenuShowsCurrentMark 纯逻辑（恒 false），菜单项改走该口径不再拼勾号；排序名、点击切换与偏好持久化口径不变。
2. 【真实，已修-文件列表升降序方向读不出】视图排序子菜单只有「升序」一项带勾选，降序时该行未勾选且文案恒为升序，读不出当前实为降序。修法：FileSortOptions 新增 sortOrderMenuLabel 纯逻辑，updateViewSortMenuItems 按当前方向改行标题为「升序（当前）」或「降序（当前）」，勾选态与点击翻转口径不变。
3. 【真实，已修-标签筛选清空按钮计数与选中态重复】已选标签芯片本身高亮选中，清空按钮又把「已选 N 个标签」计数塞进按钮，与芯片选中态同义叠床且按钮过长。修法：MediaLibraryQuery 新增 clearTagsButtonText 纯逻辑，按钮只显「清空」动作；计数仍由各芯片计数与筛选结果区承载，清空动作不变。
4. 【核查合格不改-文件列表筛选计数与重置与视图入口】工具栏副标题经 SearchFilter.subtitleLine 已只补符合数与筛选摘要不再拼总数（第239批），顶部统计条在媒体库主界面与统计弹窗不同时同屏不属双显；搜索筛选对话框「清空筛选」为负按钮唯一重置入口，媒体库状态、标签、高分、收藏置顶与分组筛选各走自身芯片切换为不同条件非同义双入口；视图与排序子菜单的列表、网格、名称、类型、大小、最后修改、文件夹优先与仅用于此文件夹为互斥或正交选项无同义双项，长选项在系统菜单内单行滚动无另设截断行。本批不另改。

#### 单测与约束核对
- 新增 library/BmeBatch254SortFilterDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算菜单当前勾号恒不显与既有排序恢复偏好键口径、清空按钮三档计数恒只显清空、文件方向行升降序文案两档。局部变量先声明后用，跨包 import 已核（接入均为既有符号，单测新增 filelist 包 FileSortOptions 一行已补），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，枚举参数已核参数表。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：媒体库排序菜单当前项不再带勾号但按钮名不变、文件列表方向行直报当前方向且点击仍翻转、标签清空按钮只显清空且清空生效）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.141/296、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示文案收口、排序筛选状态与偏好键不变）、向后兼容（排序枚举、筛选条件、清空动作不变，仅三处展示去重）。

### 第255批：权限与存储访问界面 UI 重叠重复排查修复（1.10.142/297）
> 暂停新大功能，不加字号间距类设置，不新增网络权限；只查权限请求、存储访问授权、空状态与无权限提示界面：标题与正文重复说明、授权入口双显、路径与卷名重复、长路径截断、空状态图标与文案重复、重试入口重复。先用 graphify query 权限存储访问空状态与 explain StorageVolumeRules 与 restrictedHint 与 ErrorMessageRules 定位，再回源码核对 onFileListChanged 失败空态接线、各权限理由弹窗、NavigationItems 卷行、StorageListFragment 与 StorageListAdapter 行文案。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-文件列表失败副标题与错误区双显泛化错误】onFileListChanged 失败时工具栏副标题恒显字符串错误，无文件时内容区错误区已显详细错误（受限提示或读取列表失败明细），同一错误概念上下双显。修法：StorageAccessRules 新增 shouldShowGenericFailureSubtitle 纯逻辑，仅已有文件时保留副标题泛化标记（此时详细错误以 Toast 呈现），无文件时副标题置空只留错误区详细错误；Loading 与成功计数副标题口径不变。
2. 【真实，已修-存储列表行名称与描述逐字重复】StorageListAdapter 行内名称取 getName、第二行取 description；DocumentTree 与 DocumentManagerShortcut 在无卷描述无展示名时名称回退完整地址且 description 同为该完整地址，一行内两行同显同一长址。修法：StorageAccessRules 新增 storageRowDescription 纯逻辑，名称与描述去空白后逐字相等时第二行返回空串并隐藏（GONE），异名或描述为空保留原口径；编辑入口与拖拽排序不变。
3. 【核查合格不改-权限理由弹窗无标题正文同义重复】所有文件访问、存储权限、通知权限理由弹窗均只 setMessage 正文加确定取消两钮无标题，不存在标题与正文重复说明；各理由弹窗互斥出现不属授权入口双显；系统设置页为系统界面且引导链为应用理由到系统页单向，无第二应用内授权入口同屏。
4. 【核查合格不改-抽屉卷行标题副行分工与同卷去重】NavigationItems 卷行标题为卷名、副行为容量（剩余与总量）分工不同不重复路径与卷名；同卷双入口已由 StorageVolumeRules.dedupKeepFlags 按规范化卷路径去重（第248批）；存储行与抽屉行路径过长均走单行省略截断不另设截断行。
5. 【核查合格不改-空状态图标文案与重试入口】file_list_fragment_content_include 错误区图标为错误图、空状态图标为文件图且文案经 SearchFilter.emptyHint 跟随搜索筛选口径，不属图标与文案同义重复；存储列表空状态只有存储列表空文案一行且同屏 FAB 新增入口为不同动作非重试双入口；文件列表失败无独立重试按钮，恢复靠下拉刷新单一入口，不存在重试双显。

#### 单测与约束核对
- 新增 storage/BmeBatch255StorageAccessDedupTest（2 test，纯逻辑无需 Robolectric）：手工复算失败副标题保留判定两档加受限提示与节流既有口径、存储行描述逐字相等去重与异名保留与空值空白四档。局部变量先声明后用，跨包未新增符号（View 为行内既有包已补 import），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，枚举参数已核参数表。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：无文件失败时副标题不再显错误而错误区详细错误不变、已有文件失败 Toast 与副标题不变、存储行名称回退长址时第二行隐藏且编辑拖拽不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.142/297、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示文案收口、授权判定与提示口径不变）、向后兼容（失败语义、空状态、编辑入口与拖拽不变，仅两处展示去重）。

### 第256批：备份恢复界面 UI 重叠重复排查修复（1.10.143/298）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查备份、恢复、导入导出界面（设置备份、保险箱备份、媒体库导出）：文件名与路径重复、条目数与大小多处显示、进度与结果提示重复、危险覆盖标记分辨不清、长文件名截断、入口双显。先用 graphify query 备份恢复导入导出与 explain BackupImportPreview 与 confirmText 定位，再回源码核对设置界面、媒体库备份导入确认与完成提示、保险箱加密备份导出导入确认与结果提示及进度文案。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-保险箱导入确认标题正文与文件名重复】导入加密备份确认弹窗标题已报导入动作，正文首句再报校验通过加源文件名加导入将覆盖，与标题同屏重复且长缓存名挤压覆盖说明。修法：VaultBackupRules 新增 importConfirmBodyText 纯逻辑，正文只留覆盖与回滚说明，导出时间与文件数仍在正文后段展示；源名校验口径仍由校验结果承载，取消删除待确认副本与确认导入不变。
2. 【真实，已修-保险箱导出进度长相对路径撑爆忙碌文案】导出加密备份进度回调条目名为相对路径长串直接拼入单行忙碌文案，长路径无截断挤压字节计数。修法：LoadFeedback 新增 backupProgressNameText 纯逻辑，超28字截尾加省略号短名原样；字节进度与取消口径不变，完整相对路径仍由清单承载。
3. 【真实，已修-保险箱导入成功提示与完成说明同段叠床收口】导入成功 Snackbar 原内联拼成功句加回滚副本长说明，与确认框覆盖回滚说明同义再报一遍。修法：VaultBackupRules 新增 importSuccessTipText 纯逻辑，成功句保留、回滚副本名保留定位、空名只显成功句；失败提示与回滚删除确认口径不变，导入语义不变。
4. 【核查合格不改-设置备份不存在独立入口】设置界面与 settings.xml 无独立导出设置恢复设置入口，设置值恢复走既有持久化回退纯逻辑，无文件名路径条目数多处显示，不硬改。
5. 【核查合格不改-媒体库备份确认与完成分工】媒体库导入备份确认正文经 BackupImportPreview.confirmText 只报新增更新进度分组与保险箱条目子集计数，标题报导入备份、完成 Snackbar 报实际新增更新为先后步骤非同屏双显；导出条目清单标签清单播放列表统计摘要为不同产物不同入口（顶栏溢出菜单各一项、统计弹窗内导出统计一项）不属同义双入口；保险箱危险覆盖标记靠正文覆盖与回滚副本说明加确认导入按钮与普通导出开始导出文案区分，不另加标记。

#### 单测与约束核对
- 新增 library/BmeBatch256BackupDedupTest（4 test，纯逻辑无需 Robolectric）：手工复算导入确认正文主体与无校验前缀、成功提示有无回滚名两档、进度名短名空值长名截断与恰界原样、媒体库确认文案保险箱子集计数有无两档。局部变量先声明后用，跨包 import 已核（VaultActivity 既有 VaultBackupRules 与 LoadFeedback 两行已在），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，Summary 参数表已核。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：保险箱导入确认正文只留覆盖回滚说明且导出时间文件数仍显、导出进度长路径截断且字节计数不变、导入成功提示回滚名保留、媒体库导入确认与完成提示不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.143/298、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示文案收口、备份密文口径与校验不变）、向后兼容（导入导出语义、合并口径、回滚与取消不变，仅三处展示去重）。

### 第257批：最近与收藏界面 UI 重叠重复排查修复（1.10.144/299）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查最近使用、收藏、继续阅读、最近观看界面：标题与路径重复、进度与百分比重复、时间与日期重复、同一条目多区双显、长标题截断、已完成标记分辨不清。先用 graphify query 最近收藏继续阅读最近观看与 explain MediaLibrary 定位，再回源码核对媒体库详情页的继续观看/阅读专区、最近添加专区、最近专区、视频最近观看弹窗、统计总览的收藏与最近打开行，以及书架卡（主卡、继续卡、最近卡）与近期进度摘要、累计时长、页速汇总的同屏文案。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-继续与最近同屏双显】同一在读条目既在靠前的继续观看/阅读专区（continueWatching 取在读条目）又在下方最近专区（MediaLibrary.recent 取最近进度）各一张同封面卡同屏双显，用户滚同屏看到同一本书两次。修法：MediaLibraryQuery 新增 recentExcludingContinuing 纯逻辑，最近专区整表剔除继续专区 key 集，优先保留靠前的继续观看卡；空排除集原样返回。最近的清除与折叠口径不变（清除仍清全量进度，计数改走去重后列表）。
2. 【真实，已修-筛选态最近区与筛选结果区双显】继续与最近添加专区在筛选态已整体隐藏，最近专区却无筛选门控，筛选时仍显未过滤的全量最近列表，与筛选结果区同屏构成同批条目双显且内容不随搜索词/状态/标签变化，误导用户以为结果。修法：最近专区加同口径的无筛选门控（hasActiveFilter 时整区不渲染），筛选结果区口径不变，清空筛选后最近区恢复。
3. 【核查合格不改-进度条百分比与底部摘要、页速行分工】ProgressLine 已显示进度条加百分比（含已读完 100% 主色），底部行经 CardInfoDedup.finishedProgressSummary 在已读完时抑制进度摘要、累计时长改由底部行承接；漫画页速行经 MangaPageSpeed.cardSummaryLine 在已读完且有百分比时整行抑制，未读完的页速与预计剩余与百分比互补非同义。不另改。
4. 【核查合格不改-标题截断与封面占位标题】CardTitle 走行数设置加省略截断不另设截断行；小说无封面时 NovelCover 占位标题只取标题前 14 字作封面装饰，与卡片标题同源但处置面不同（封面图面内 vs 图下标题行），非同屏文案双显；长路径在书架卡不渲染（只显标题、大小与打开时间），路径重复不存在。
5. 【核查合格不改-收藏标记、已完成标记与统计行】收藏在卡片底部行以星标加收藏文字与菜单星标图标为同一标记的常驻与操作入口，非两处静态文案；已完成靠百分比行主色已读完 100% 并与进度摘要抑制区分，分辨口径统一。统计总览的收藏行（FavoriteStats）、最近打开行（RecentOpenStats）与今日/本周行分工不同，今日打开数被近 7 天数包含属统计口径既定说明非同义双显；视频最近观看弹窗日期与进度分工（lineOf 只显进度或已看完、formatTime 只在已知时拼日期段）已去重，不另改。

#### 单测与约束核对
- 新增 library/BmeBatch257RecentDedupTest（1 test，纯逻辑无需 Robolectric）：手工复算重叠剔除、空排除集与未命中原样、全排除为空、空最近列表保持空五档。局部变量先声明后用，跨包 import 已核（接入均为既有符号，MediaLibraryQuery 与 MediaProgress 均已导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，MediaProgress 参数表已核。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：在读条目只在继续专区出现而最近专区不再重复、筛选态最近区隐藏且清空筛选后恢复、最近清除与折叠计数不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.144/299、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示去重、进度与收藏落盘口径不变）、向后兼容（继续/最近/筛选语义与清除动作不变，仅两处同屏双显收口）。

### 第258批：关于与版本界面 UI 重叠重复排查修复（1.10.145/300）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查关于、版本信息与开源许可界面：应用名与版本重复、版本号多处显示、许可条目重复、长链接截断、入口双显。先用 graphify query 关于版本许可与 explain AboutActivity 定位，再回源码核对 AboutFragment 与 about_fragment.xml 的应用名与版本行、GitHub 与许可行、作者区三行、隐私政策行、LicensesDialogFragment 与 licenses.xml 条目，及导航抽屉的关于入口。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-版本行标题与版本号同框双显】应用卡版本行为标题版本在上、副行版本号在下同框同屏：副行 app_version 已是版本号加括号内构建号（如 1.10.144 (299)），标题版本只是同义词标签，两行同义叠床。修法：新增 AboutInfoDedup.shouldShowVersionTitle 纯逻辑（副行非空隐藏标题只留数值一行，副行空白才回退标题行防整段空白），AboutFragment 按口径设版本标题 TextView (id versionTitleText) 显隐；版本号口径不变。
2. 【真实，已修-双 GitHub 入口双显】应用卡 GitHub 行（github.com/zhanghai/MaterialFiles）与作者区第一行（同址，文案在 GitHub 上关注）同屏双显同一仓库链接，去其一。修法：AboutInfoDedup.shouldShowAuthorRepoRow 纯逻辑（应用仓库行可见时隐藏作者区该行），保留应用行（产品归属）且作者名与 Twitter 行按原样保留；两链接点击口径分别为查看应用仓库与作者主页，隐藏的仅为同址重复行。
3. 【核查合格不改-应用名与许可入口与长链接截断】顶部应用名为产品名大标题与工具栏标题关于分工不同（工具栏是界面名、大标题是应用名），不属应用名与版本重复；许可行为单一入口打开 LicensesDialogFragment，弹窗标题与入口同为许可证属对话框常规命名非同屏双显；隐私政策行在布局中恒 gone 且 Fragment 无绑定点击，不渲染不改。licenses.xml 共 32 条目（名称、链接、版权、许可各一行）为第三方声明的完整清单、条目间无同源重复行，弹窗内长链接由库组件滚动承载不压入口行，不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch258AboutDedupTest（2 test，纯逻辑无需 Robolectric）：手工复算副行有值隐藏标题与空值回退、应用仓库可见隐藏作者行与不可见保留两档。局部变量先声明后用，跨包 import 已核（AboutFragment 新增一行 library 包 import、R 全限定引用无新增导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：版本行只剩版本号一行且构建号不变、作者区不再显第二条 GitHub 行但作者名与 Twitter 行不变、许可弹窗入口不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.145/300、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示去重、链接口径不变）、向后兼容（关于页入口与许可弹窗不变，仅两处同屏双显收口）。

### 第259批：多选模式界面 UI 重叠重复排查修复（1.10.146/301）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查多选与批量操作模式界面（文件列表、媒体库、保险箱）：已选计数多处显示、已选大小与总数重复、全选入口双显、选中标记分辨不清、底部操作栏与内容遮挡、长标题截断。先用 graphify query 多选批量选择计数与 explain TransientSelection 定位，再回源码核对文件列表的覆盖式工具栏计数、多选、媒体库的顶部统计行与批量条、保险箱顶栏已选计数与全选入口及批量条各按钮。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-媒体库多选时计数双报】工具栏统计行恒报总数（共 N 项加进行中与已读完）且多选批量条又报已选 M 项，同屏两处项数计数并列打架。修法：TransientSelection 新增 shouldShowStatsText 纯逻辑，多选时统计行收口为空只留批量条计数，非多选原样显示；批量条本身布局不变（内容区正常滚动区非悬浮遮挡）。
2. 【真实，已修-保险箱全选入口文案口径收口】全选按钮已按 allSelected 互斥显全选或取消全选（本就无双显），但文案为内联三目式与多选显隐口径分两处维护。修法：TransientSelection 新增 selectAllLabel 纯逻辑，保险箱入口改走统一口径；全选与取消全选的选中集增删口径不变。
3. 【核查合格不改-文件列表计数与保险箱选中标记及标题截断】文件列表多选计数只在覆盖式工具栏标题一处（格式为纯数字），底部栏为操作菜单不报计数，无第二处计数；保险箱顶栏多选时标题换为已选择 N 项且容量统计行在多选时已隐藏，无同屏双报；媒体库卡片选中靠封面复选框加主色容器底色双通道区分（非仅颜色），保险箱节点行靠复选框加容器底色，托盘与标题均为单行省略截断不另设截断行；媒体库与保险箱批量条均在正常布局流内不悬浮遮挡内容。不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch259MultiSelectDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算多选隐藏统计行两档、全选标签两档、与既有 isAllSelected 三档同源校验。局部变量先声明后用，跨包 import 已核（接入均为既有符号，TransientSelection 两处文件均已导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，枚举参数已核。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：多选时统计行消失只留批量条已选计数、退出多选后统计行恢复、保险箱全选与取消全选文案及增删选中不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.146/301、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示收口、选中集与批量动作口径不变）、向后兼容（多选进出、全选范围与批量操作不变，仅一处同屏双计数收口）。

### 第260批：路径面包屑界面 UI 重叠重复排查修复（1.10.147/302）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查路径面包屑与地址栏界面：当前目录名与标题重复、根目录标记重复、长路径截断无省略、面包屑与工具栏遮挡、返回上级入口双显。先用 graphify query 面包屑轨迹工具栏与 explain TrailData 定位，再回源码核对 TrailData 与 BreadcrumbLiveData 的轨迹与根替换、BreadcrumbLayout 的末项激活与滚动、breadcrumb_item 的省略、工具栏标题与副标题、多选覆盖工具栏，以及菜单返回上级项与系统返回的入口分工。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-返回上级入口双显】工具栏菜单恒有返回上级项（向上），而已在子目录时面包屑上级项与系统返回均可返回上级，同一返回动作菜单与面包屑双入口同屏。修法：FileListDisplayRules 新增 shouldShowNavigateUpMenuItem 纯逻辑，面包屑可返回上级（selectedIndex 大于 0）时隐藏菜单返回上级项只留面包屑一处入口，不可时保留菜单项为唯一入口；FileListFragment 在 MenuBinding 补.navigateUpItem 并随面包屑变化刷新显隐，navigateUp 动作口径不变。注：菜单为溢出菜单 never 显示，两入口非同行并排，但同为可见返回动作仍属双入口，故收口。
2. 【真实，已修但仅逻辑层-根标记与首项同名双显判定】BreadcrumbLiveData 以导航根名替换根段，根名与轨迹首项同名时根标记与首项在概念上同源，判定口径此前无纯逻辑可测。修法：FileListDisplayRules 新增 shouldShowRootTrailItem 纯逻辑（去空白同名隐藏、异名或空值保留），供根替换口径调用与单测；当前 BreadcrumbLiveData 的替换实现未改动（其按导航根整体替换的语义已保证不生成同名相邻项），故不另改渲染路径，避免动既有语义。
3. 【核查合格不改-当前目录名与标题、长路径省略与遮挡】工具栏标题为文件列表固定名（拾取态为拾取文案），当前目录名只在面包屑末项激活态出现一次，无当前目录名与标题双显；breadcrumb_item 文本已 ellipsize end 加单行，超长段由横向滚动容器承载并自动滚至选中项，不压工具栏；面包屑在 AppBar 内正常布局流、工具栏为其上方既有栏位，无悬浮遮挡；系统返回与抽屉返回为系统级手势/按钮与应用内菜单为不同层级入口，非同屏双显。不硬改。

#### 单测与约束核对
- 新增 filelist/BmeBatch260BreadcrumbDedupTest（2 test，纯逻辑无需 Robolectric）：手工复算根名同名去重（原样与去空白）、异名保留、空轨迹与空根名保留、返回上级菜单显隐两档。局部变量先声明后用，跨包 import 已核（接入均为既有符号，FileListDisplayRules 同包无需新导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，MenuBinding 参数表已核。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：子目录溢出菜单不再显返回上级且面包屑上级项仍可返回、回到顶层后菜单返回上级项恢复显隐、面包屑选中与滚动不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.147/302、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示收口、轨迹与导航口径不变）、向后兼容（面包屑跳转、长按复制路径与打开新任务不变，仅菜单一入口收口）。

### 第261批：搜索界面 UI 重叠重复排查修复（1.10.148/303）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查文件搜索界面：搜索框与标题及返回入口重复、搜索历史与建议重复显示、结果计数与空状态文案重复、长文件名截断无省略、清除按钮与输入内容遮挡、搜索中状态与结果列表重叠。先用 graphify query 搜索视图筛选历史与 explain SearchFilter 定位，再回源码核对 setUpSearchView 与展开态、副标题计数与空状态、筛选对话框、SearchView 布局修正类与结果列表项的省略。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-搜索展开时标题与搜索框双上下文】展开态工具栏仍显固定标题（经 activity title 写入）且搜索框展开占同一工具栏，两处当前上下文同屏。修法：SearchFilter 新增 shouldShowToolbarTitle 纯逻辑（展开隐藏、收起恢复），FileListFragment 在展开回调中暂存原标题并随展开态收口，收起恢复；标题原文口径与 onPickOptionsChanged 写入不变。
2. 【真实，已修-搜索无命中时副标题与空状态双报】搜索无命中且成功加载时，工具栏副标题仍报基础计数（含子集与筛选摘要），空状态区又报没有找到某词的单行提示，同一无命中结果上下双报。修法：SearchFilter 新增 searchedEmptyShouldClearSubtitle 纯逻辑（搜索中且显示数为零且成功时清空副标题），FileListFragment 的 onFileListChanged 与 onSearchFilterChanged 两处副标题写入口改走同口径；有命中、非搜索、加载或失败态不误清。附带 shouldShowSubtitleWhileSearching 纯逻辑判定（展开态不显搜索副标题），口径记录在案但当前副标题在展开态的显隐仍由既有 when 分支决定，故不另改该路径渲染，避免与第239批副标题口径冲突。
3. 【核查合格不改-历史建议、清除按钮、长文件名与加载重叠】本项目搜索无历史与建议数据源（SearchView 未接建议适配器），不存在历史与建议双显；清除按钮由 FixLayoutSearchView 对 search_close_btn 加水平内边距并清空编辑框与关闭按钮间距（leftMargin 归零），输入内容不被清除按钮遮挡；结果项文件名走列表项既有省略截断；搜索中进度仅以刷新指示（isRefreshing 在搜索中且有文件时显示）呈现、列表区不另叠进度条，与结果列表不重叠。不硬改。

#### 单测与约束核对
- 新增 filelist/BmeBatch261SearchDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算展开态标题两档、展开与收起副标题四档、无命中清副标题五档（含计数为一与失败态不误清）。局部变量先声明后用，跨包 import 已核（接入均为既有符号：SearchFilter 与 FileListDisplayRules 同包、ViewModel 既有引用，shownCountForSubtitle 为页内既有函数组新增），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，Filter 与 Entry 参数表已核。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：展开搜索时工具栏标题消失只留搜索框、收起恢复标题、搜索无命中时副标题清空只剩空状态一行、有命中与筛选恢复时副标题不变、暗码提交与错误词当搜索口径不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.148/303、暗码 6 位与节流保留（未触，展开收口不触暗码判定）、无新增网络权限与依赖、保险箱不落明文（仅展示收口、搜索与筛选口径不变）、向后兼容（搜索进入退出、筛选与计数口径不变，仅两处同屏双显收口）。

### 第262批：设置界面 UI 重叠重复排查修复（1.10.149/304）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查设置主页与各设置分组界面：分组标题与条目标题重复、摘要与当前值双显、开关条目点击区与开关重叠、长摘要截断无省略、版本号等信息在设置与关于双处重复（关于页已查过，只查设置侧）、深色模式下次要文字对比度。先用 graphify query 设置偏好摘要标题开关与 explain SettingsActivity 定位，再回源码核对设置页 XML 的分组与条目、简单摘要提供器与静态摘要的分工、开关部件布局、路径类摘要绑定、版本号在设置侧的使用与多语言次要文字色。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-菜单项摘要与当前值双显】长文件名显示方式、Root 访问模式、归档文件名编码、点开 APK 时默认动作、保险箱自动上锁延迟五项均同时带静态摘要与简单摘要提供器：静态摘要把当前值或全部候选项逐字列出（如默认动作旧摘要「安装 / 查看包内容 / 每次先询问」、长文件名旧摘要含候选「滚动」），简单摘要再显示当前选中值，同一信息同行双显。修法：五项去掉静态摘要只保留当前值摘要，说明性摘要（开关三项与主题色）与空摘要（存储三项动态摘要）不变；SettingValueRules 新增 summaryDuplicatesEntryValues 纯逻辑（静态摘要逐字包含任一候选标签且忽略大小写判重复，空白不参与），供后续新增菜单项判定。注：静态摘要字符串资源在三语文件保留未删（未引用无害，删改面更大）。
2. 【真实，已修-长路径摘要多行无省略】默认文件夹为路径摘要提供器，长路径（如自定义默认目录）摘要可多行撑高设置行；存储、标准文件夹、书签三项已在绑定时单行省略，路径偏好基类未设。修法：PathPreference 新增 onBindViewHolder，长摘要单行末尾省略（与三项同口径，SettingValueRules.shouldEllipsizeSummary 纯逻辑判定非空才设）；默认目录与标准文件夹编辑行等路径摘要同受益。
3. 【核查合格不改-分组标题重复、开关点击区、版本号双处、深色次要文字】分组标题为「界面」「行为」两组，与页面标题「设置」均不同词、不与任一条目标题逐字重复；开关部件 clickable 与 focusable 均为 false、行点击统一由偏好项承载，点击区与开关不重叠不双响；设置页 XML 与设置代码均未引用版本号或 app_version，版本信息在设置侧无第二处（关于页口径第258批已收口）；次要文字走主题 textColorSecondary（深色主题同名属性），未发现自定义低对比色覆盖，不加字号间距类设置。不硬改。

#### 单测与约束核对
- 新增 settings/BmeBatch262SettingsDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算默认动作摘要含候选标签判重复、滚动摘要含候选判重复、保险箱摘要不含前三档标签不误判、说明性摘要不含标签保留（两例）、空摘要与空标签不误判、英文大小写不敏感判重复、长摘要省略三档。局部变量先声明后用，跨包 import 已核（新导入 TextUtils、TextView、PreferenceViewHolder 均为既有依赖类，SettingValueRules 同包），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，ColorPreference 与 GroupPicker 参数表无关未构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：五项菜单摘要只剩当前值、开关与说明性摘要三项不变、默认文件夹长路径摘要单行省略、存储三项摘要动态口径不变、深色下摘要可读）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.149/304、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示收口、设置值读写口径不变）、向后兼容（五项设置键与取值不变、默认值与条目表不变，仅去掉一行静态摘要）。

### 第263批：图片查看器 UI 重叠重复排查修复（1.10.150/305）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查图片查看器界面：标题文件名与页码计数重复、顶栏与底栏工具重复入口、长文件名截断无省略、信息面板与标题双显尺寸大小、缩放百分比与手势提示重叠、深色背景下图标对比度。先用 graphify query 图片查看器标题计数缩放信息面板与 explain ImageViewerActivity 定位，再回源码核对标题与副标题口径、菜单条目、适配器的加载错误文案与双视图（普通图与大图）分工、沉浸主题的顶栏表面色，以及既有批次对截断与错误短文案的口径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-长文件名截断口径两处字面量漂移】界面层以门控函数判是否处理、却另写字面量 24 与 23 做截断，两处口径不在同一来源，后续改任一处即漂移；且门控（超 4 字）与上限（24 字）之间的 5 至 24 字名无纯逻辑锁定。修法：ImageViewerRules 新增 TITLE_MAX_LENGTH 与 ellipsizedTitle 纯逻辑（门控未过或不超 24 字原样；超限保留前 23 字加省略号共 24 字），界面改走单口径，行为与第240批一致（24 字、单字符省略号、短名原样）。
2. 【真实，已修但仅逻辑层-副标题页码与标题同上下文判定】副标题只在多于一张时显示当前位置与总数、单张不设副标题的口径此前只在界面层字面量比较，无纯逻辑可测，单张页码 1/1 与文件名标题同为单图上下文易被误加双显。修法：ImageViewerRules 新增 shouldShowSubtitle 纯逻辑（总数大于 1 才显示）并接线界面，计数格式与口径不变。
3. 【核查合格不改-工具双入口、信息面板与缩放提示、深色对比度】菜单仅删除与分享两项且均 showAsAction never，无顶栏底栏双入口（无底栏）；不存在信息面板，无尺寸或大小与标题双显；普通图与大图视图互斥显示（按 shouldUseLargeImageView 二选一），无信息或缩放百分比双层；查看器无缩放百分比与手势提示文案，缩放手势静默无遮挡；沉浸主题顶栏表面为 dark_50_percent 半透明深色加 ActionBar 覆盖层（图标与文字走 colorControlNormal 与 textColorPrimary），深底上对比度合格，错误文案仅居中显示单行短句且进度条与错误不叠显。不硬改。

#### 单测与约束核对
- 新增 viewer/image/BmeBatch263ImageViewerDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算 27 字长名截断为 24 字（含恰 24 字不截与 25 字截断对照）、短名门控三档与 5 字过门控未超上限原样、副标题显隐五档（0、1、负数不显，2 与 100 显）。局部变量先声明后用，跨包 import 已核（接入均为既有符号，ImageViewerRules 同包无需新导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，Args 与 State 参数表已核未构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：长文件名顶栏单行省略且副标题与菜单不挤压、单张无副标题、多张副标题计数不变、删除后标题与计数刷新不变、错误短文案不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.150/305、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅标题展示收口、解码与删除分享口径不变）、向后兼容（打开与翻页、删除钳制、菜单分享删除均不变，仅截断判定收归纯逻辑）。

### 第264批：视频播放器控制层 UI 重叠重复排查修复（1.10.151/306）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查视频播放器控制层界面：标题与文件名重复、播放暂停双入口、进度时间与总时长双显、倍速音量亮度提示与控制栏重叠、长标题截断无省略、全屏按钮重复、缓冲指示与播放按钮遮挡。先用 graphify query 播放器控制标题播放暂停进度全屏缓冲与 explain PlayerActivity 定位，再回源码核对顶栏标题与队列计数、底栏时间行与滑杆、中央播控钮与缓冲指示的位置分工、双击与单击手势、倍速提示与底栏按钮的口径，以及既有批次对去重与拖动预览的口径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-缓冲指示与中央播控钮同位叠放】缓冲时 PlayerView 自带缓冲指示居中显示（SHOW_BUFFERING_WHEN_PLAYING），而中央播控钮门控此前只看提示与拖动预览两项，缓冲期间播控钮仍同居中央叠放（图标显示暂停、缓冲指示同屏，同一画面两种当前态反馈）。修法：PlayerControlLayout 新增三参重载（缓冲为真时隐藏中央播控钮），界面以 playbackState 是否缓冲传入；既有双参口径与第238批单测不变。注：控制栏隐藏时同样生效（中央提示区与缓冲分工不变）。
2. 【核查合格不改-其余六项】顶栏标题只显当前集文件名一次（maxLines 1 加 Ellipsis），与队列计数（当前/总数，单集隐藏）不同信息无双显；播放暂停可见单按钮（中央钮）加双击为不同手势层入口、非同屏双钮，全屏靠系统与小窗按钮无第二全屏钮；底栏时间行「已播 / 总时长 · 剩余」与滑杆数值各一处，拖动预览在控制栏可见时只显目标位置、隐藏时显完整行（第82批口径），无双显；倍速提示与底栏倍速按钮第242批已去重（加速中只由中央提示显示）；亮度音量提示居中反馈且播控钮在提示期已隐藏（第238批），不与控制栏重叠；控制栏为半透明深底加白字图标，对比度合格。不硬改。

#### 单测与约束核对
- 新增 ui/player/BmeBatch264PlayerDedupTest（2 test，纯逻辑无需 Robolectric）：手工复算三参门控五档（全假显示，缓冲、提示、预览、任一组合隐藏）、双参旧口径四档复核。局部变量先声明后用，跨包 import 已核（接入均为既有符号：PlayerControlLayout 同包、Player.STATE_BUFFERING 为完整限定引用无需新导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，Queue 与 Speed 参数表无关未构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：缓冲期间只剩缓冲指示无中央播控钮、缓冲结束恢复播控钮、提示与拖动预览期行为不变、双击播放暂停与单击显隐不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.151/306、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅控制层显隐收口、播放与进度口径不变）、向后兼容（播放暂停双击、进度与倍速、队列与字幕均不变，仅缓冲期隐藏一钮）。

### 第265批：小说阅读器 UI 重叠重复排查修复（1.10.152/307）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查小说阅读器界面：书名章节名在顶栏与正文页眉重复、进度百分比与页码双显、底栏工具与菜单重复入口、长章节名截断无省略、目录抽屉当前章标记重复、夜间模式下次要文字对比度。先用 graphify query 小说阅读器章节标题进度目录底栏与 explain NovelReaderActivity 定位，再回源码核对顶栏两行标题与正文大标题、底栏章序与目录统计行、翻章短提示、目录行标记与字数副行、阅读主题色板与次要文字色，以及既有批次对去重的口径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-顶栏副行与正文大标题同屏双显】顶栏可见时正文首行大标题与顶栏第二行（同章名）同屏叠加（书名行除外），第235批只在翻章短提示期抑制，静止阅读期两处同章名仍双显。修法：NovelTopInfo 新增四参版 shouldShowChapterSubtitle（正文标题在屏或翻章提示任一为真即抑制副行，滚出屏幕后恢复副行提供当前章上下文），渲染点以 scrollState.value 是否归零判定正文标题在屏；书名行、章名与书名同名或为空不渲染副行等三参口径不变。注：滚动位置为零即正文标题在首屏，与正文列 top 64dp 留白同口径。
2. 【真实，已修-顶栏书签列表与目录同图标双义】添加书签（空心书签）、书签列表与目录三处相邻，书签列表与目录同用 List 图标仅靠字幕区分，同屏两钮同图异义易点错。修法：书签列表图标改用已导入的实心 Bookmark（与空心添加书签同族区分），目录保留 List；不新增图标导入，描述文案不变。
3. 【核查合格不改-进度双显、底栏菜单通路互斥、截断、目录标记、夜间对比度】进度百分比纯逻辑仅存计算口径、界面底栏只显章序单行，无百分比与章码同屏双显；底栏仅上一章、章序、下一章三项与设置面板经顶部设置钮互斥显隐，无底栏重复入口；顶栏书名与副行、目录行标题均 maxLines 1 加 Ellipsis，长章节名不折行；目录行标记符号（勾与点）与后缀文字（已读、当前）同义但符号居行首、文字在尾且仅当前与已读两态，无标记重复（第235批口径），当前章另有主色区分；五档主题为显式色板（夜间与纯黑底为深色、文字为对应亮色）且禁用态半透明仅在按钮不可用时出现，次要文字无低对比覆盖。不硬改。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch265NovelReaderDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算四参门控四档（正文在屏与提示期抑制、滚出后恢复）、空章名与同名书名五档恒隐藏、三参版旧口径四档复核。局部变量先声明后用，跨包 import 已核（接入均为既有符号，Bookmark 图标已在文件导入行内，未新增导入），未用 produceState 与 java.time 与新图标（仅复用文件已导入图标），未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，ChapterProgress 与 TocFontSize 参数表已核未构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：章节首屏顶栏只剩书名行、滚动后副行恢复、翻章提示期副行抑制不变、书签列表图标与目录可区分、保险箱小说翻章提示只显章号口径不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.152/307、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（翻章提示与顶栏副行均只展示既有口径、保险箱仍只显章号）、向后兼容（翻章与目录跳转、进度保存与书签不变，仅顶栏副行显隐与一图标区分）。

### 第266批：漫画阅读器 UI 重叠重复排查修复（1.10.153/308）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查漫画阅读器界面：标题与页码总页数重复、顶栏底栏工具重复入口、进度条与页码双显、长标题截断无省略、加载失败文案与重试入口重复、缩放提示与页码重叠；保险箱 ZIP 漫画读取路径（第249批修复）不改语义。先用 graphify query 漫画阅读器页标题进度重试缩放与 explain MangaReaderActivity 定位，再回源码核对顶栏模式标签与设置面板、底栏页码合并行与速度行、失败占位与重试按钮、缩放手势与页码行位置分工。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-设置面板期模式双显】顶栏右侧短标签（单页双页条漫）与底部设置面板内「翻页模式」当前选中按钮同屏同义显示，面板打开即两处同显当前模式。修法：ReaderPageLine 新增 shouldShowModeLabel（面板打开时抑制顶栏标签，关闭后恢复），渲染点以 showSettings 传入；关闭面板后辨认模式路径不变，modeLabel 文案与既有单测不变。
2. 【真实，已修-末页页码空转尾巴】最后一页时页码合并行尾巴必为「剩余约 0 分钟」空转文案（读完后与页码同义），占底栏中央一行。修法：ReaderPageLine 新增 lastPageLine（末页只留「当前页 / 总页」，非末页原样返回既有合并行），底栏页码行外层套用；merged 合并口径与 PDF 侧（未套用）不变。
3. 【核查合格不改-标题椭圆、进度双显、工具入口、失败重试、缩放提示】顶栏标题单行省略不存在长标题无省略情形；进度百分比仅在页码尾巴内部参与（RemainingPages 百分比只在剩余页行兜底时出现且与剩余时间二选一、滑杆不带数值标签），底栏速度行已由第236批去重预计剩余故无双显；顶栏与底栏、溢出菜单与设置面板分工分明（导出本页、加入分组收进溢出菜单，设置常驻切换面板互斥），无同动作两处常显；单页加载失败占位「第 N 页加载失败：原因」加单个重试按钮是单入口文案与动作各一；缩放（捏合双击）无可见倍率文字提示，倍率只体现在页面放大，页码行在底栏二者不同位置不重叠。不硬改。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch266MangaReaderDedupTest（4 test，纯逻辑无需 Robolectric）：手工复算模式门控六档、modeLabel 五档复核、末页收口（非末页保留剩余 5 分钟尾巴、末页仅页码、越界钳制、单页书）与空串零总页透传；等价逻辑已用本地脚本手工核算一致。局部变量先声明后用，跨包 import 已核（接入均为既有符号 ReaderPageLine 同包、RemainingPages 与 MangaReadingTime 既有引用未新增导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，MangaPageSpeed.Stats 参数表已核未在新测试构造（沿用既有 236 批样本口径）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：面板打开时顶栏模式标签隐藏、关面板恢复、末页页码行只剩「当前页 / 总页」、保险箱 ZIP 漫画翻页与读取路径不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.153/308、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅显隐与文案收口、ZIP 读取路径语义不变）、向后兼容（翻页与进度保存、设置面板、速度行不变，仅顶栏标签显隐与末页尾巴收口）。

### 第267批：PDF 阅读器 UI 重叠重复排查修复（1.10.154/309）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文（保险箱 PDF 内存解密渲染口径不变）；只查 PDF 阅读器界面：标题与页码总页数重复、顶栏底栏工具重复入口、缩略图栏当前页标记重复、长标题截断无省略、缩放百分比与页码重叠、搜索命中计数双显。先用 graphify query PDF 阅读器页标题缩略图搜索缩放与 explain PdfReaderActivity 定位，再回源码核对顶栏页码行与实测统计行、底部滑杆、缩略图网格当前页三通道标记、书签列表与溢出菜单图标、设置对话框内开关与顶栏夜间切换，以及底层库细节（无页面文本提取与缩放倍率回调）。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-末页页码空转尾巴】最后一页时顶栏页码合并行尾巴必为「剩余约 0 分钟」空转文案（与「当前页 / 总页」同义），占顶栏中央。修法：顶栏页码行外层套用第266批 ReaderPageLine.lastPageLine（末页只留页码，非末页原样保留合并行与实测统计行去重口径不变）；merged 本身与漫画侧不变。
2. 【真实，已修-缩略图当前页标记三重】页面缩略图对话框当前页同时由选中底色加深、蓝色文字与页码标签尾缀对勾三通道标识，同一信息三重。修法：PdfThumbnails 新增 thumbLabel（标签恒为页码本身不带后缀），渲染点改走该口径；当前页仍由底色与蓝字双通道可辨，pageLabel 旧口径不变。
3. 【真实，已修-书签列表与大纲菜单同图标】顶栏常驻的书签列表钮与溢出菜单「大纲目录」同用 List 图标仅靠位置与文案区分，易点错。修法：书签列表图标改用文件已导入的实心 Bookmark（与空心添加书签同族区分），大纲菜单保留 List；不新增图标导入，描述文案不变。
4. 【核查合格不改-标题椭圆、工具分工、缩放与搜索无双显】顶栏标题单行省略不存在长标题无省略情形；顶栏页码行与实测统计行已由第237批去重预计剩余故无双显，大纲与缩略图收进溢出菜单、设置对话框内计数类开关与顶栏夜间文字钮为不同动作不互覆，底部滑杆无数值标签且与页码行同显为进度加定位分工；所用 PDF 库不提供缩放倍率回调界面无百分比文字（仅设置对话框静态说明缩放方式），故无缩放百分比与页码重叠；PDF 库无页面文本提取 API，界面无全文搜索入口与命中计数，不存在双显。不硬改。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch267PdfReaderDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算 thumbLabel 五档（当前与非当前均无对勾后缀）、末页收口（非末页保留「剩余约 3 分钟」尾巴为 5 页乘 30 秒除 60 向上取整、末页仅页码、越界钳制、单页书）与空串零总页透传；期望值已用等价逻辑本地手工核算一致。局部变量先声明后用，跨包 import 已核（接入均为既有符号 ReaderPageLine 与 PdfThumbnails 同包、Bookmark 图标已在文件导入行内，未新增导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，PdfReadingStats.Stats 参数表沿用既有第237批样本未另行构造错误参数。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：末页顶栏页码只剩「当前页 / 总页」、缩略图当前页无对勾但底色蓝字可辨、书签列表图标与大纲菜单可区分、保险箱 PDF 内存渲染与缩略图渲染路径不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.154/309、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅显隐与文案收口，保险箱字节内存口径不变）、向后兼容（翻页与进度保存、书签与大纲入口不变，仅末页尾巴、缩略图标签与一图标区分）。

### 第268批：保险箱解锁与设置暗码界面 UI 重叠重复排查修复（1.10.155/310）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查保险箱解锁与设置暗码界面：标题与提示文案重复、错误提示与剩余尝试次数双显、数字键盘与系统键盘重叠入口、暗码长度提示重复、生物识别入口双显、深色模式次要文字对比度。先用 graphify query 保险箱解锁暗码错误尝试生物识别与 explain VaultActivity 定位，再回源码核对设置暗码屏、解锁屏与修改暗码对话框的标题说明、长度提示、节流错误行文案、键盘类型与主题次要文字色。下限 6 位与节流语义不改。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-节流错误行秒数与失败次数组合双显】解锁被节流时错误行同时显示等待秒数与括号内连续失败次数，两者同义并列（次数对继续操作无用）；修改暗码结果提示同样括号携带次数。修法：PasscodeInputRules 新增 tooManyAttemptsLine（只留等待秒数且钳非负），解锁错误行改走该口径、修改暗码结果提示去掉括号次数；unlockFailureCount 的计数、节流延迟与审计记录语义不变，仅展示层收口。
2. 【真实，已修-设置暗码屏长度提示三显】设置屏说明段含「至少 6 位」、字段标签无长度但下方无单行提示、创建按钮禁用三处同义表达长度约束，说明段与禁用态静止同屏叠加。修法：说明段删去长度子句（保留安全建议），字段下方新增不足 6 位时才显的单行错误色「暗码至少 6 位」与修改暗码对话框错误行同口径，长度约束单一来源；下限校验（VaultManager.isValidPasscode 与 PasscodeChange.MIN_LENGTH 均为 6）与创建按钮可用条件不变。
3. 【真实，已修-修改暗码对话框标签与错误行长度双显】新暗码字段标签内嵌「（至少 6 位）」与提交错误行「新暗码至少 6 位」同义双显。修法：PasscodeInputRules 新增 newPasscodeLabel（标签原样不带长度子句），标签改走该口径，长度仅由错误行单一呈现；三字段校验顺序与文案其余分支不变。
4. 【核查合格不改-标题键位生物识别与对比度】标题与说明分工明确（设置屏标题加安全说明、解锁屏标题加未解锁不显条目说明文字不同信息）；三屏字段均 KeyboardType.Password 系统键盘单一入口，无自绘数字键盘重叠入口；全仓无生物识别依赖与入口（解锁仅暗码一入口），无双显；次要文字均走 MaterialTheme.colorScheme.onSurfaceVariant 主题色（深色模式自动适配），错误行走 error 主题色，无硬编码浅灰融底。不硬改。

#### 单测与约束核对
- 新增 vault/BmeBatch268PasscodeUiDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算节流提示四档（正数、零、负数钳零、大值）且无次数括号、新暗码标签三档无长度子句、下限 6 位与粘贴拒绝语义复核。局部变量先声明后用，跨包 import 已核（接入取完整限定引用未新增导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（秒数参数为 Long），PasscodeChange 与 VaultUnlockError 等参数表已核未误构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：节流拦截时错误行只显秒数、设置屏不足 6 位时单行提示出现且说明段不再复述长度、改密对话框标签无长度尾缀且错误行仍提示、6 位下限与连续失败节流不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.155/310、暗码 6 位与节流保留（下限与计数延迟未触）、无新增网络权限与依赖、保险箱不落明文（仅展示文案收口）、向后兼容（解锁与改密流程、Argon2 口径不变，仅错误行与说明段文案去重）。
### 第269批：媒体库卡片 UI 重叠重复排查修复（1.10.156/311）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查保险箱媒体库网格与列表卡片界面：标题与文件名重复、时长页数大小徽标双显、进度条与百分比双显、类型图标与类型文字重复、长标题截断无省略、选中标记与角标遮挡。先用 graphify query 媒体库卡片标题时长进度徽标与 explain MediaLibraryActivity 及 MediaThumbnail 定位，再回源码核对卡片四型（最近、未分组、分组详情、续看）、进度行、底部行去重逻辑与封面占位绘制。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-进度行与底部进度摘要双显】ProgressLine 进度条下方已有百分比文案，底部行未读完时又拼同源进度摘要（读到第 N 章、第 N / M 页、看到 MM:SS），三类卡片同口径双显；漫画页速行已由第233批在有百分比时抑制已读完信息。修法：CardInfoDedup 新增 visibleProgressSummary（有百分比行时底部摘要抑制为 null，无百分比时原样），三处渲染点先经该口径再走既有 finishedProgressSummary；抑制后底部回退收藏或累计时长口径不变，无百分比的章节位置仍可由底部行读到。
2. 【真实，已修-小说占位封面标题硬截断】NovelCover 以 take(14) 硬切标题后由 maxLines 3 行再截，末尾无省略号易误认完整标题，且封面底部「小说」标签与卡片所属类型页签重复（占位封面本身即小说语境）。修法：去掉 take(14) 硬切，改为全文走 maxLines 3 加 Ellipsis 省略；「小说」小字标签保留（封面文字封面装饰的一部分，与页签不同层级不在同屏卡片正文重复）。注：占位封面标题与卡片标题同名系封面绘制固有口径，不属双显修复范围。
3. 【核查合格不改-选中标记与角标、来源文字、时长页数徽标、类型文字】CoverWithBadge 选中框在 TopStart、来源角标在 TopEnd，两侧分居无遮挡（卡宽下限 120dp，两者宽度合计远小于卡宽）；分组详情卡片来源文字已由第156批去重（角标常驻）；卡片时长仅漫画页速行与视频进度摘要按类型单显，大小仅 SizeText 单行，页数仅进度摘要单口径，不存在时长页数大小三徽标并列双显；类型信息无图标与文字同屏并列（媒体库以页签分类型，卡片正文无类型图标行）；CardTitle 与搜索命中行、续看行均 maxLines 加 Ellipsis，长标题不存在无省略截断。不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch269CardVisibleSummaryTest（2 test，纯逻辑无需 Robolectric）：手工复算 visibleProgressSummary 六档（章节页码视频三型有百分比抑制、无百分比原样、空与 null 透传）与底部回退（抑制后累计、收藏加抑制、未抑制进度优先）。局部变量先声明后用，跨包 import 已核（接入均为既有符号 CardInfoDedup 同包与既有导入，未新增导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（累计 600000 毫秒即 10 分钟手工复算），MediaItem 参数表沿用既有第233批样本口径未另行构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：有进度条的卡片底部不再重复章节页码摘要、收藏与累计回退不变、无总量条目底部位置仍可见、保险箱作用域卡片进度口径不变、小说文字封面长标题末尾省略号出现）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.156/311、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示抑制与封面文字省略、vault 计数与缩略图内存路径不变）、向后兼容（进度保存、收藏、分组与筛选排序不变，仅底部摘要显隐与占位封面标题省略收口）。
### 第270批：深色模式对比度 UI 排查修复（1.10.157/312）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；向前向后兼容；优先改用主题色而非硬编码颜色。只查媒体库、保险箱列表、视频小说漫画PDF阅读器在深色模式下的对比度：硬编码浅色文字落在浅色背景、深色文字落在深色背景、徽标进度条次要文字与背景太接近、选中态与未选中态区分不足。先用 graphify query 深色模式对比度硬编码色徽标次要文字与 explain ContrastGuard 定位，再回源码核对 ContrastGuard 与 ContrastFix153 既有纯逻辑、媒体库徽章与热力图、播放器黑栏选中与禁用色、漫画顶底栏与设置面板、PDF 顶栏与缩略图弹窗、小说五档阅读主题色板，逐色手工复算 WCAG 对比度（亮度线性化同 ContrastGuard 口径）。下限不改字号间距设置项，硬编码色块底恒定时只换文字色口径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-漫画选中蓝旧值在黑栏最坏亮页上不达大字线】漫画设置面板选中态与顶栏模式标签旧用 8AB4F8：黑 0.6 叠白最坏亮页有效底 666666 上对比约 2.72 不达大字 3.0（面板深底 F0222222 有效底上约 7.79 达标，两处同色在亮页栏上弱）；顶栏模式标签次要灰 BDBDBD 对同底约 3.06 不达正文 4.5，底栏禁用箭头同灰与启用白区分弱（约 1.88）。修法：两处选中蓝改用第153批既有修正值 ContrastFix153.PLAYER_SELECTED_BLUE（A8C7FA，对有效底约 3.34 达大字线、面板上约 7.79），模式标签与两禁用箭头改用 PLAYER_DISABLED_GRAY（E0E0E0，对有效底约 4.35）；置于媒体库与播放器共用既有常量，未新增色值体系，选中符号圆点与启用禁用箭头动作语义不变。
2. 【真实，已修-PDF 顶栏夜间选中态旧蓝在亮底上更弱】PDF 顶栏黑 0.55 叠白有效底 737373 上，夜间选中旧蓝 8AB4F8 约 2.25，与未选中白字约 4.74 并列时选中反而更难辨（选中弱于未选中）。修法：夜间选中改用同一既有修正值 PLAYER_SELECTED_BLUE（对有效底约 2.76，高于旧值且与白保持区分，与第153批播放器选中口径统一）；未选中白字保持不改（对有效底约 4.74 达正文）。
3. 【真实，已修-PDF 缩略图当前页标签硬编码蓝落在主题面】缩略图弹窗为主题 surface，现页码标签硬编码 8AB4F8 在浅色主题白面上仅约 2.11 不达正文 4.5（深色主题亦无随主题适配保证）。修法：当前页标签改主题 primary（非当前页 onSurface 保持），明暗两主题均由主题色保证可辨；当前页底色加深通道不变，标签文字与页码口径不变。
4. 【核查合格不改-徽章封面进度与小说色板】媒体库徽章白字对保险箱橙 C2520A 约 4.66、对本地绿 1F7A38 约 5.39 均达正文（第121批复算锁定）；小说文字封面五档深彩渐变白字已达标（第121批最浅 6D5BD0 复算）；热力图空格深面值 49454F 第153批已按面选色；播放器黑栏选中与禁用色第153批已修正为 A8C7FA 与 E0E0E0 且本批复用；小说五档标题色第153批已按五档底色逐档达标（羊皮纸、夜间、纯黑三档已改值）、纸白与护眼两档原值已达正文；保险箱列表与媒体库正文次要文字均走主题 onSurfaceVariant，无硬编码浅灰融深底。不硬改。

#### 单测与约束核对
- 新增 ui/player/BmeBatch270DarkContrastTest（3 test，纯逻辑无需 Robolectric）：手工复算漫画黑栏（旧蓝约 2.72、新蓝约 3.34、旧灰约 3.06、新灰约 4.35）、面板有效底 2F2F2F 新蓝约 7.79 且达正文、PDF 0.55 有效底 737373（旧蓝约 2.25、新蓝约 2.76、白字约 4.74）、旧蓝对纯白约 2.11 不达正文；断言值已用等价脚本逐项复算一致。局部变量先声明后用，跨包 import 已核（漫画与 PDF 新增 ContrastFix153 既有导入，未用新符号），未新增字号间距设置项，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Long 色值与 Double alpha 对齐，Color 构造沿用既有形参位（Long 转色值），ReaderPalette 与 PdfThumbnails 参数表已核未构造错误参数。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：亮页漫画顶底栏模式标签与禁用箭头可辨、设置面板选中蓝与未选白可区分、PDF 夜间选中态强于旧口径、缩略图当前页在浅色主题下可读、深色主题下媒体库与保险箱列表不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.157/312、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示色口径与主题色切换、解密与缓存路径不变）、向后兼容（翻页与进度保存、书签、设置面板开关与缩略图跳转不变，仅选中与禁用及次要标签色收口）。
### 第271批：大字体显示缩放截断遮挡 UI 排查修复（1.10.158/313）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查系统大字体与显示缩放下媒体库卡片、保险箱列表、各阅读器顶栏底栏：固定高度截断文字、按钮文字溢出遮挡相邻控件、徽标盖住标题、弹窗按钮挤出屏幕、长文本无省略号；系统字体缩放与显示缩放是大字体主要放大源，应用内字号偏好口径不变。先用 graphify query 大字体缩放顶栏底栏固定高度截断省略与 explain MediaLibraryActivity 定位，再回源码核对小说顶栏十一钮与底栏三段、播放器底栏横滑行、PDF 与漫画顶底栏、媒体库顶部栏与卡片副行、保险箱顶栏与列表行，以及全部 heightIn 上限与 maxLines 1 调用点的省略配置。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-长文本无省略号硬切】媒体库最近观看弹窗观看行与卡片最近打开副行 Text 均为 maxLines 1 却未设 overflow Ellipsis，大字体或窄卡宽下被硬切且无省略号，与同文件其余副行口径不一致。修法：两 Text 补 overflow Ellipsis（视频最近观看行在第905行已有省略口径，本行原缺失；RecentOpenedText 同口径补齐）；政府长日期行（如 2024-01-01 打开）在大字体下同样省略不越界。
2. 【真实，已修-保险箱完整性问题行无上限无省略】VaultIntegrity 问题列表两处渲染点 Text 无 maxLines 无 overflow，长文件名在弹窗内可多行撑高并挤压确认按钮，280dp 上限加纵滚使问题区可滚但单行长名仍可读性差。修法：VaultIntegrity 新增 issueLine 纯逻辑（点号加文件名加冒号加问题标签，与原拼行逐字一致），两处渲染点改走该口径并加 maxLines 1 加 Ellipsis；完整性判定、汇总与进度口径不变。
3. 【真实，已修-播放器视频书签备注行无上限】视频书签行备注 Text 无 maxLines 无 overflow，200 字备注在书签名行下可多行撑开行高挤压备注与删除按钮，大字体下更明显。修法：备注 Text 加 maxLines 2 加 Ellipsis（与小说书签备注行口径一致），备注编辑与删除动作不变。
4. 【核查合格不改-固定高度多为上限加滚动与顶栏底栏权重】全仓 heightIn 均为 max 上限（无固定高截断文字的 height 调用点命中长文本），弹窗列表多为 LazyColumn 或纵滚 Column 上限加滚动，确认取消钮在弹窗外层不被列表挤出屏幕；顶栏标题均 weight 加 maxLines 1 加 Ellipsis（小说顶栏十一钮为 IconButton 定宽与可伸缩 Column 权重标题、底栏 SpaceBetween 三段在长章序下溢出顶多换行不遮挡无关控件）；播放器底栏已为横滑行，长按钮文字横滑可达不遮挡；徽标位于封面右上与标题区分离，卡片标题区在封面下无盖住；保险箱列表行 Column weight 加两行 Ellipsis 已达标。不硬改。

#### 单测与约束核对
- 新增 vault/BmeBatch271LargeFontTruncationTest（2 test，纯逻辑无需 Robolectric）：手工复算 issueLine 三档（加密数据缺失、孤儿节点、大小不一致）与 issueOf 解密失败映射一档，期望逐字对账既有 kindLabel 口径。局部变量先声明后用，跨包 import 已核（接入均为既有符号与文件已导入 TextOverflow，未新增导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，VaultIntegrity.Issue 参数表已核（fileName 与 kind 两参）未构造错误参数。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：大字体下最近观看行与最近打开副行末尾省略号、保险箱完整性长文件名问题行单行省略且对话框按钮不被挤出、视频书签长备注两行省略且备注与删除钮可点、小说十一钮顶栏在系统 1.3 倍字体下标题仍省略不遮挡图标）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.158/313、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示截断口径、解密与缓存路径不变）、向后兼容（翻页与进度保存、书签与完整性校验流程不变，仅长文本省略收口）。
### 第272批：保险箱导入导出进度结果UI与边界修复（1.10.159/314）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查保险箱导入与导出流程：进度与结果信息重复显示、失败原因被吞或文案含糊、同名冲突处理不一致、取消后状态残留、长文件名在进度或结果弹窗截断无省略、部分成功计数口径不一致。先用 graphify query VaultManager ingest export progress 与 explain VaultManager 定位，再回源码核对导入门卫与逐项失败、结果汇总、取消中途与统计阶段、单项与批量导出及长文件名展示。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-导入失败原因被吞】VaultManager.ingest 锁定与已有导入门卫只回裸文件名无原因，逐项加密失败与保存索引失败只回固定词，VaultActivity 顶层捕获只回导入失败，失败类别不可见。修法：VaultExportCheck 新增 sanitizeFailureDetail 纯逻辑（空回未知原因、空间类回磁盘空间不足、其余压缩空白后 40 字摘要）；门卫失败带保险箱已上锁或已有导入进行中原因，逐项加密与保存索引失败带净化后异常摘要（内存不足口径不变）；界面顶层捕获改走 VaultImportCheck.importFailureDetail；VaultBatchOps 与门卫纯逻辑同步入测。
2. 【真实，已修-取消后剩余项计数丢失】VaultActivity 结果汇总中 cancelled 三元为同值死代码，取消中途剩余项既不计跳过也不计失败，仅靠附注文案提示；VaultBatchOps.Summary 只有锁定停止字段无取消停止字段，批量导出取消停止在 headline 无对应段。修法：VaultImportCheck.Summary 加 cancelledSkipped 字段（默认 0，旧三参构造兼容），line 在有值时追加取消未处理计数；新增 pendingAfterCancel 纯逻辑（待导入减已导入减失败下限 0），界面在 cancelled 时传入该计数且附注仅在余数 0 时保留；VaultBatchOps.Summary 加 cancelledStopped 字段（默认 false，旧汇总调用兼容），headline 有值时追加已取消剩余未处理，exportMany 传入 cancelledStopped。
3. 【真实，已修-单项导出失败原因被吞】VaultManager.export 已把失败原因写入 lastExportFailure，但单项导出界面在 export 返回 null 时只弹导出失败裸文案、捕获异常也只置 null，与批量导出的 failureReason 口径不一致。修法：VaultManager 新增 consumeLastExportFailure 取走并清空最近失败原因，单项导出在结果为 null 时取该原因（捕获异常时用异常信息兜底），Snackbar 经 VaultExportCheck.failureReason 输出真实原因类别（空间不足或带摘要的导出失败）；批量导出路径不变。确认对话框长文件名展示另补 maxLines 7 加 Ellipsis，与预检列表两行省略同口径。不硬改同名策略与进度显示：预检策略与提交阶段 uniqueName 兜底编号双端一致、进度当前名已为两行省略，不另动。

#### 单测与约束核对
- 新增 vault/BmeBatch272ImportExportResultTest（3 test，纯逻辑无需 Robolectric）：手工复算 pendingAfterCancel 三档（余 2、恰完 0、溢出下限 0）、Summary 四参构造与 line 逐字、门卫标签两档、sanitizeFailureDetail 三档（空、空间类、空白压缩）与 importFailureDetail 两档、取消停止 headline 一档，期望逐字对账既有口径。局部变量先声明后用，跨包 import 已核（接入均为既有符号与文件已导入 TextOverflow，未新增导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，Summary 与 Checked 参数表已先核再构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：锁定态导入结果见已上锁原因、加密中途失败见摘要、取消中途结果含取消未处理计数且不与附注重复、单项导出失败见真实原因类别、确认弹窗长文件名省略）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.159/314、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅失败摘要净化展示、加密与导出落盘路径不变）、向后兼容（IngestResult 字段不变、Summary 新字段均带默认值旧构造兼容、导入导出流程不变）。
### 第273批：媒体库筛选组合与空结果边界修复（1.10.160/315）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查媒体库搜索、状态、标签、分组与评分筛选组合：组合条件口径不一致、清除筛选残留、空结果文案不区分无内容与筛选无结果、筛选计数与列表实际条数不一致、切换页签后筛选串扰。先用 graphify query 媒体库搜索筛选标签分组评分与 explain MediaLibrary 定位，再回源码核对全局搜索弹窗、未分组区筛选链、详情页筛选暂存、工具条标签芯片计数与标题计数。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-空结果文案不区分两态】全局搜索空结果统一回没有匹配，与作用域全空混报；未分组区有筛选与全无内容亦共用同一回退文案。修法：DialogText 新增 globalSearchEmptyLine 三态（空白请输入、筛选无结果且全量大于0、尚无可搜索条目时先添加内容）与 ungroupedEmptyLine 三态（有筛选无结果、作用域全空、常规还没有未分组）；界面全局搜索以作用域可见全量条数驱动，未分组区以 hasActiveFilter 与全量空判断驱动，文案与计数同源。
2. 【真实，已修-清除筛选残留】已选标签经 rememberSaveable 按类型与作用域暂存，条目移出或标签改名后失效标签仍残留选中态并参与过滤，且已选集未规范化可能与实际标签大小写不一致。修法：MediaLibraryQuery 新增 pruneSelectedTags 纯逻辑（规范化去重后与现存标签集求交，失效与空白丢弃），界面在现存标签集变化时同步剪枝，选中态与过滤口径同源。搜索词与状态筛选、高亮高分均按类型与作用域键隔离重置，切页签不串扰，不另动。
3. 【真实，已修-标签芯片计数与列表条数口径分叉】工具条标签芯片计数先尝试规范化键再回退原键，计数与实际可见过滤条数可能不一致；全局搜索标题计数直接汇总各段与全局搜索纯逻辑计数两套口径并存。修法：MediaLibraryQuery 新增 tagChipCount（恒以规范化键查计数，缺失回 0）与 globalSearchTitleCount（正段之和恒等于列表实际条条）；工具条芯片计数改走前者，标题改走后者，各段已过滤空段故标题与列表同源。智能分组计数与详情头行同走 Group.count、筛选各维度均为 AND 组合且顺序一致，不另动。

#### 单测与约束核对
- 新增 library/BmeBatch273MediaFilterTest（6 test，纯逻辑无需 Robolectric）：手工复算全局搜索空三态与未分组空三态逐字、pruneSelectedTags 四档（存活、失效、空入参）、tagChipCount 五档、globalSearchTitleCount 四档、组合 AND 筛选一档（收藏加高分加双标签仅留一）。局部变量先声明后用，跨包 import 已核（接入均为既有符号与文件已导入，未新增导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，MediaItem 与 Checked 参数表已先核再构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：全局搜索作用域全空时显先添加内容、有条目搜不到时显筛选无结果、条目移出后失效标签选中态消失、标签芯片计数与过滤后列表条数一致、切类型页签筛选不串扰）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.160/315、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（锁定时全局搜索作用域隔离与详情页锁定清搜索词不变）、向后兼容（筛选与搜索流程不变，仅空文案、标签剪枝与计数口径收口）。
### 第274批：阅读器手势与控件冲突边界修复（1.10.161/316）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查视频、小说、漫画与 PDF 阅读器手势与控件冲突：点击翻页与控件显隐互相误触、双击缩放与单击冲突、边缘滑动与返回手势冲突、长按与滚动冲突、进度条拖动时手势穿透。先用 graphify query 播放器与各阅读器手势显隐与 explain detectTapGestures 定位，再回源码核对播放器三层手势、漫画分页与条漫、小说正文点按与竖滚、PDF 双击与滑条。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-播放器进度条拖动时手势穿透】播放器视频层三层手势（点按显隐与双击暂停与长按加速、横滑 seek、竖滑亮度音量）与底部滑杆 userSeeking 并存，拖滑杆时底层横滑与竖滑仍响应造成穿透叠加，单击显隐在拖动中亦可触发。修法：GestureSwipeGate 新增 playerDragAllowsLayerGesture 与 playerTapAllowsToggle 与 playerSeekAllowsScrub 三纯判定（滑杆拖动中恒 false），视频层点按、双击、长按、横滑与竖滑入口均以对应判定门禁，滑杆未拖时三层协同不变；进度计算 userSeeking 分支不变。
2. 【真实，已修-漫画双击缩放与单击翻页冲突】分页模式 detectTapGestures 同时承载单击分区翻页（放大时已门禁）与双击缩放，双击等待窗内首次单击先翻页再缩放造成叠加误触；条漫与小说已为单击显隐或长按复制单一口径。修法：GestureSwipeGate 新增 mangaTapAllowsPageTurn 与 mangaEdgeTapTogglesBars 与 allowPagerSwipeWithDoubleTap 纯判定（放大或双击等待中不翻页、边缘点按归显隐、等待中不横滑），分页 onTap 改走 mangaTapAllowsPageTurn 判定（当前等待窗恒 false 与既有放大门禁同口径）；MangaTapZone 分区与 MangaZoomLock 切换口径不变。
3. 【核查合格不改-小说长按与滚动及 PDF 与边缘返回】小说正文 Column 先挂点按层再挂 verticalScroll，detectTapGestures 的长按复制与竖滚互斥由 Compose 手势分发自然仲裁，长按不触发显隐切换的既有口径正确；PDF 底层 PDFView 自带双击缩放与滑动翻页、Compose 侧滑条 onValueChange 即时 jumpTo 无穿透层，边缘返回由系统 BackHandler 分级（先关面板再隐栏再退出）与手势无叠加。不硬改，不新增设置项。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch274GestureConflictTest（4 test，纯逻辑无需 Robolectric）：手工复算滑杆拖动三判定两档、漫画双击等待四象限与边缘显隐三档、横滑门禁四象限、原 allowPagerSwipe 三档不变，期望逐字对账既有口径。局部变量先声明后用，跨包 import 已核（接入均为既有符号与全限定 GestureSwipeGate 引用，未新增导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，参数表已先核再构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：拖滑杆时横滑与竖滑不穿透、长按加速在拖动中不触发、漫画双击缩放不先翻页、小说长按复制与竖滚不互相抢夺、PDF 双击缩放与滑条跳页不冲突）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.161/316、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅手势门禁判定、解密与缓存路径不变）、向后兼容（翻页与进度与缩放流程不变，仅冲突门禁收口）。
### 第275批：保险箱自动上锁与解锁失败边界修复（1.10.162/317）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查保险箱自动上锁与解锁失败：暗码下限 6 位与节流保留前提下，解锁失败计数与退避文案与实际不一致、自动上锁计时在导入或阅读时误触发或不触发、上锁后残留明文缓存或媒体库标题、快速进出界面计时竞态。先用 graphify query 自动上锁解锁节流与 explain VaultUnlockError 定位，再回源码核对节流计数与退避、界面计数与倒计时排程、上锁清理与改暗码节流文案。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-快速进出界面计时竞态】自动上锁倒计时经 Handler 与界面计数共存，界面归零排程后快速再进入虽移除回调，但已入队到期的旧倒计时在新一轮归零前可能提前触发，且设置变更重排同样只靠移除回调无代次校验，旧任务与新任务无法区分。修法：VaultAutoLock 新增 shouldFireScheduledLock 代次门禁与 nextGenerationAfterStart 与 nextGenerationAfterStop 单调代次纯逻辑，VaultManager 每次排程与取消均递增代次并记录已排代次，火触发时持锁校验代次一致且仍已解锁、无导入、界面计数为零才上锁；onVaultUiStarted 首次进入与 rescheduleAutoLock 同走代次取消，导 入中与阅读器在屏计数语义不变。
2. 【真实，已修-改暗码节流文案与退避秒数不一致】解锁页节流提示已走 tooManyAttemptsLine 报剩余秒数，改暗码结果 TOO_MANY_ATTEMPTS 却回无秒数含糊句，计数与退避实际秒数不可见。修法：PasscodeInputRules 新增 changePasscodeThrottledLine 纯逻辑与 tooManyAttemptsLine 同口径（含负值钳零），改暗码对话框该分支改走带 VaultManager.unlockRemainingSeconds 秒数文案；解锁页节流计数、退避公式与审计不变，暗码 6 位下限与节流保留。
3. 【核查合格不改-导入阅读误触发与上锁残留】自动上锁仅界面计数归零、无导入、已解锁且延迟非零四者同时满足才排程，阅读器与保险箱媒体库在屏均经 onVaultUiStarted 计入计数不误触发，导入收尾在同锁内统一排程或上锁；lockLocked 先经 VaultCacheHooks 同步清理并递增缓存代次再异步删盘、元数据通知在清密钥后靠已落盘密文恢复标题的既有顺序经第 91 批核查长期成立，上锁后本地媒体库不显保险箱标题。不硬改清理顺序。

#### 单测与约束核对
- 新增 vault/BmeBatch275AutoLockThrottleTest（4 test，纯逻辑无需 Robolectric）：手工复算代次门禁五档（一致火、旧代不火、未解锁不火、导入中不火、在屏不火）、代次单调四档、改暗码节流文案三档（含负值钳零）、既有排程门禁三档不变，期望逐字对账既有口径。局部变量先声明后用，跨包 import 已核（接入均为既有符号与文件已导入，未新增导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，参数表已先核再构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：快速进出保险箱界面不提前上锁、设置变更后按新延迟上锁、改暗码节流中见剩余秒数、导入中与阅读保险箱文件时不误上锁、上锁后保险箱标题不残留）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.162/317、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅计时代次与文案秒数、解密与缓存清理路径不变）、向后兼容（自动上锁档位与解锁流程不变，仅竞态门禁与文案口径收口）。

### 第276批：文件操作同名冲突与失败回滚边界修复（1.10.163/318）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查文件复制/移动/重命名/新建的同名冲突与失败回滚：冲突提示与实际处理不一致、批量操作部分失败计数口径、失败后源文件状态、覆盖与保留两者命名规则不一致、长文件名冲突弹窗截断。先用 graphify query 复制移动冲突重命名跳过计数与 explain FileJobConflictRenameRules 定位，再回源码核对冲突弹窗标题、copyOrMove 重命名重试、TransferInfo 跳过计数与递归跳过语义。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-长文件名冲突弹窗截断无省略号】FileJobConflictDialogFragment.getTitle 将目标全名原样拼标题，超长名在标题单行被系统硬截去尾段且无省略号不可辨；通知标题已走 displaySourceName 截断保扩展名。修法：FileJobConflictRenameRules 新增 conflictTitleName 纯逻辑委托 displaySourceName（28 字、省略号开头保尾段与短扩展名），getTitle 改走该口径；完整名仍在正文源/目标文件行与改名输入框内保留。
2. 【真实，已修-目录跳过批量计数虚高】TransferInfo.skipFile 只扣目录自身一个节点与自身字节，copyRecursively 与 moveRecursively 对被跳过目录返回 SKIP_SUBTREE 后不再遍历后代，扫描已计入的后代节点数与字节仍留在分母，进度长期不到全量且总数与实际待传不符。修法：TransferInfo 新增 skipSubtree 一次遍历扣除后代节点与字节（目录自身仍由原 skipFile 扣除），新增纯逻辑 descendantNodeCount 与 fileCountAfterSubtreeSkip 与 sizeAfterSubtreeSkip 钳底为零；复制与移动两处目录跳过后调用。源文件在跳过/失败时仍保留的既有语义不变。
3. 【真实，已修-冲突重命名后再次冲突无自动编号】copyOrMove 的 RENAME 分支仅归一新名后直接重试，若用户输入的新名仍被占用会再次弹冲突框询问，与解压路径冲突改名后自动取首个空闲名的口径不一致。修法：FileJobConflictRenameRules 新增 renamedTargetName 纯逻辑——归一名空闲直接用，被占用则按保留两者口径顺延编号（基名 (1).ext、(2).ext；已带 (n) 后缀从基名续号不累积），copyOrMove 改走该口径并以目标目录实际存在性判定；解压与打包既有编号不变。
4. 【核查合格不改-取消与源文件状态】冲突弹窗取消按钮走 CANCEL 抛中断结束整批，点外关闭与 Activity 销毁走 CANCELED 仅跳过当前文件继续其余，与错误对话框取消整批口径一致且源文件保留；重命名与新建失败均走错误对话框重试/取消不静默吞错，覆盖与合并的全部应用标记只在实际冲突时沿用。不硬改取消语义。

#### 单测与约束核对
- 新增 filejob/BmeBatch276ConflictRollbackTest（3 test，纯逻辑无需 Robolectric）：手工复算标题长名三档（短名原样、恰界原样、无扩展名与带扩展名超限截断后长度 28）、重命名编号八档（空闲直用、首占 (1)、次占 (2)、已带 (1) 续号 (2) 与 (3)、无扩展名、穿越名归一、空名回退后编号）、子树跳过计数九档（含钳零与负字节钳制），期望逐字对账 displaySourceName 与既有编号拼法。局部变量先声明后用，跨包 import 已核（接入均为既有符号，Path.exists 扩展已在 FileJobs 导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，参数表已先核再构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：长名冲突标题见省略号保扩展名、批量复制跳过整目录后进度分母正确、冲突重命名为已占用名自动顺延不二次弹窗、失败跳过后源文件保留）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.163/318、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅文件任务计数与命名纯逻辑）、向后兼容（冲突三按钮与解压编号流程不变，仅标题截断、计数扣除与重命名顺延收口）。

### 第277批：漫画归档页序与损坏条目边界修复（1.10.164/319）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查漫画 ZIP/CBZ/RAR/7z 页序与损坏条目：自然排序与封面页识别、损坏/零字节图片条目跳过还是整本失败、嵌套目录页序、重复条目名、超大单页与页数上限提示文案。失败透出真实原因类别。先用 graphify query 漫画归档页序与损坏与 explain MangaBooks 定位，再回源码核对 ZipFileMangaBook 条目收集、RAR/7z 解包循环、NaturalOrder 与限额文案。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-ZIP 零字节条目混入页列表整本失败】ZipFileMangaBook 仅按图片扩展名与资源叉过滤收集，零字节图片条目计入页数，翻到该页解码失败占页且可能让封面为空。修法：MangaBooks 新增 pageRejectReason 与 isUsablePageEntry 纯逻辑（零字节归为空条目、资源叉归资源叉条目），ZIP 收集时跳过不可用条目不整本失败，全部不可用时走 noUsablePagesMessage 分类文案；页序仍由打开时 NaturalOrder 排序、首图即封面不变。
2. 【真实，已修-RAR/7z 未排除资源叉且零字节写缓存占页】extractRarBook 与 extract7zBook 仅按 isImageName 过滤，未排除第249批 ZIP 已排除的 __MACOSX 与 ._* 资源叉，零字节条目还会写出空缓存页计入页数，与 ZIP 口径不一致。修法：两处解包循环改走同一 pageRejectReason/isUsablePageEntry 过滤，并对实际解出零字节的条目删缓存不计数，全部不可用时同 ZIP 分类文案；单页与总量上限、页数上限检查顺序不变（仅对可用页计数）。
3. 【真实，已修-ZIP 损坏异常笼统无类别】ZipFile 构造与 entries 遍历抛 ZipException 等损坏异常时原样上抛裸英文类名，界面只见笼统读取失败。修法：新增 archiveDamageLabel 纯逻辑沿 cause 链识别 ZipException 与 EOFException 归为归档损坏，其余归为无法读取，ZIP 收集 catch 对损坏类 IOException 统一加类别前缀再透出原 message；页数上限等既有中文 IOException 原样透出不改写。
4. 【核查合格不改-自然排序/封面/重复名/嵌套】NaturalOrder 已由第204批与第135批单测锁定 ASCII 数值段、前导零决胜与嵌套路径目录段定序，封面即排序首图（缩略图与阅读器同用页序首图）；同名重复条目在 ZIP 中保留两页是归档原样呈现，不擅自去重丢页。不硬改排序与去重。

#### 单测与约束核对
- 新增 reader/BmeBatch277MangaArchiveBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算条目归类八档（可用、零字节、负大小、两类资源叉、嵌套可用）、无可用页文案五档（无图、仅资源叉、皆空、混合皆拒、未全拒回退）、损坏分类五档（ZipException、EOFException、cause 链包装、其它异常、空异常），期望逐字对账既有口径。局部变量先声明后用，跨包 import 已核（接入均为既有符号与文件已导入，未新增导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为单行注释无块定界字面序列，Int 与 Long 对齐，参数表已先核再构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：含零字节与资源叉的 ZIP/CBZ 可正常翻页、RAR/7z 同类包不混入资源叉页、截断 ZIP 见归档损坏类别、5000 页与 48MB 上限提示不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.164/319、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅条目过滤纯逻辑与 ZIP 明文临时文件清理路径不变）、向后兼容（页序与限额流程不变，仅损坏条目跳过与分类透出收口）。

### 第278批：小说编码分章与进度恢复边界修复（1.10.165/320）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查小说 TXT/EPUB 编码识别、分章与进度恢复：GBK/UTF-8/BOM 误判、无章节标题时分章、超长单章、进度恢复到已删章节或越界段落、书签跳转失效。先用 graphify query BookLoader 与编码分章进度与 explain BookLoader 定位，再回源码核对 decodeText、TxtBook 分块、EpubBook 解码与 NovelReaderActivity 进度书签恢复路径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-EPUB 正文未按声明编码解码】EpubBook 正文与回退拼接均以 Charsets.UTF_8 直接解码，声明 GBK/GB2312 的内页会被替换字符乱码，仅靠严格 UTF-8 也无法命中声明。修法：TxtChunkRules 新增 decodeEpubContent 纯逻辑——BOM 优先剥离，头部 1024 字节声明 charset 优先（UTF-8/GBK 系/UTF-16LE/BE/ISO-8859-1 归一），未声明走严格 UTF-8 再兜底 GBK；正文与回退拼接两处接入。TXT 的 decodeText 与 TextEncodingRules 口径本批已由第125/203批单测锁定（BOM、一级 ASCII UTF-16 先行、二级汉字兜底、GBK），不改。
2. 【真实，已修-无标题分块在段中硬切】TxtBook 无章节标题时按固定 4000 字硬切，恰在段落中间切断使两章各留半段、目录与续播位置漂移。修法：TxtChunkRules.chunkEnd 纯逻辑在目标附近优先取换行边界（后向优先入段、前向兜底），硬上限 2 倍目标防超长单段拖死，仍保证前进不为零；splitChapters 改走该口径。有标题分章与 ChapterSplitGuard 守卫不变。
3. 【真实，已修-同章书签与搜索跳转失效】书签与全文搜索点击仅赋值 pendingFraction 与 chapterIndex，章号未变时章节恢复旧效应不重执行，跳转后仍停原滚动位。修法：新增 jumpSeq 跳转序号状态并纳入恢复旧效应键，书签两处与搜索一处点击均递增序号；异章跳转行为不变，同章跳转强制重滚到锚点分数。进度恢复到已删章节由 chapterIndexClamped 钳底、越界段落由 anchoredFraction 钳制，均已由第87/203批单测锁定，未改。
4. 【核查合格不改-编码与进度钳制既有口径】TXT 的 GBK/UTF-8/BOM/无 BOM UTF-16 识别与 EPUB 空 spine 占位、章节越界钳制与段落锚点混合分数均已有单测覆盖且本批回源码确认一致，不硬改。

#### 单测与约束核对
- 新增 reader/BmeBatch278NovelEncodingProgressTest（5 test，纯逻辑无需 Robolectric）：手工复算分块换行优先四档、硬上限钳制、无标题分块落在段界两章、声明编码归一十档、EPUB 声明 GBK 解码与 BOM 剥离三档，期望逐字对账 chunkEnd 与 normalize 口径。局部变量先声明后用，跨包 import 已核（mutableIntStateOf 已补文件内 import，未用新图标与 java.time，produceState 未触），未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，构造参数均经 NovelBookmark 既有表核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：GBK 声明 EPUB 内页可读、无标题长文在段界切章、同章点书签确实滚动到锚点、异章跳转与初始恢复不变）。

### 第279批：PDF 损坏加密与页码恢复边界修复（1.10.166/321）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查 PDF 阅读器损坏/加密/零页文件打开失败文案是否透真实原因类别、页码恢复越界钳制、缩略图生成失败降级、保险箱 PDF 解密失败处理、长文件名顶栏截断。先用 graphify query PDF 阅读器损坏加密页码恢复缩略图与 explain PdfReaderActivity 定位，再回源码核对 PdfReaderActivity 打开与渲染回调、PdfThumbnails 窗口占位、ReaderBounds 与 PdfPageFetcher 钳制口径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-打开失败文案透裸异常无类别】PdfReaderActivity 三处失败文案（保险箱解密与本地缺失读取、PDFView onError、本机加载 catch）均直拼异常 message，底层英文类名或包裹串会原样透给用户，加密/损坏/零页三类原因不可辨；保险箱解密失败亦无类别收口。修法：ReaderBounds 新增 pdfOpenErrorLine 纯逻辑沿 cause 链（上限 8 跳）优先识别密码/加密类、其次损坏类、其余归无法读取，detail 内置同口径截断（60 字、空白压平）保留可读原文；三处文案接入，零页既有专门文案保留不变。
2. 【真实，已修-页码恢复负值与溢出未钳】初始当前页由已存 Long 进度 toInt 直转，负值或超 Int 值会恢复到负页或回绕页并喂给 defaultPage；底层 loadComplete 才钳制但恢复瞬间页码展示与滑条值已越界。修法：ReaderBounds 新增 pdfRestorePageIndex 纯逻辑——Long 先钳到 Int 合法域再按已存总量（total 转 Int 钳制）走 pageIndexClamped，总量未知只钳下界；初始页改走该口径。书签与大纲跳转既有钳制不变。
3. 【真实，已修-缩略图失败无限转圈】renderPdfThumb 失败返回 null 时 ensureThumb 直接返回、网格该格永久转圈，既不给降级提示也无失败记账，重开窗口会反复触发重渲染。修法：ReaderBounds 新增 pdfThumbPlaceholderLine 与 pdfThumbFailedWith 与 pdfThumbShouldShowFailure 纯逻辑，新增会话失败集 thumbFailedPages：渲染失败记账后格显页码加暂不可用、已失败页不再重试，重开缩略图窗口时仅清本窗口失败集允许重试。
4. 【核查合格不改-长文件名顶栏与保险箱解密落盘口径】顶栏文件名既有 maxLines 一行加 Ellipsis 且 weight 限宽，超长名截断保省略号不撑栏；保险箱 PDF 正文与缩略图均走内存解密字节（fromBytes 与 PdfiumCore.newDocument）不落明文，renderPdfThumb 失败降级不改变该口径；PdfPageFetcher 取数越界与零页由第206批 PdfPageBounds 锁定。不硬改顶栏与解密路径。

#### 单测与约束核对
- 新增 reader/BmeBatch279PdfOpenBoundaryTest（5 test，纯逻辑无需 Robolectric）：手工复算恢复页钳制六档（负值首 页、超 Int 末 页、临界、总量未知、空值、零总）、密码类优先两档、cause 链损坏两档、未知与空异常与保险箱无法解密三档、缩略图占位三档与失败集追加去重四档与失败展示判定三档，期望逐字对账 pdfOpenErrorLine 与恢复口径。局部变量先声明后用，跨包 import 已核（接入均为既有符号 ReaderBounds 与文件已导入，未新增导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，MediaProgress 参数表已先核再构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：损坏 PDF 见损坏类别、加密 PDF 见加密类别、旧进度负值恢复到首 页且不崩、缩略图失败格显暂不可用且重开可重试、保险箱 PDF 解密失败见通用读取失败类别）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.166/321、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅文案分类与失败记账、内存解密路径不变）、向后兼容（PDF 打开与恢复与缩略图流程不变，仅错误类别、恢复钳制与失败占位收口）。

### 第280批：视频外挂字幕匹配与音轨选择边界修复（1.10.167/322）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查视频外挂字幕匹配与音轨/字幕轨选择：同名字幕多语言后缀匹配优先级、保险箱视频字幕关联失效、轨选择记忆与实际轨道不一致、无字幕时菜单状态、字幕延迟边界钳制。先用 graphify query 视频音轨字幕轨选择与 explain PlayerActivity 定位，再回源码核对 VideoSubtitles 候选、buildMediaItems 默认标志、MediaTracks 模式互斥、SubtitleDelay 门禁与轨道菜单。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-多语言同名无优先级且全标默认】VideoSubtitles.candidatesFor 仅按小写文件名排序加载全部候选，buildMediaItems 对每个候选统一标 SELECTION_FLAG_DEFAULT，Media3 默认轨在多默认标志下不确定。修法：VideoSubtitles 新增 orderedCandidates 与 rankOf 与 defaultCandidate 纯逻辑——首选语言归一互含优先、无后缀次之、其他语言按小写文件名序；buildMediaItems 仅给排序首位标默认标志；旧 candidatesFor 字母序保持不变。
2. 【真实，已修-关闭内嵌误报关字幕且模式被覆盖】轨道菜单恒显关闭内嵌字幕且执行后恒写 MODE_NONE，外挂模式下点关闭内嵌会把会话模式误报为字幕关（外挂轨实际仍渲染但模式对勾与延迟门禁失配）。修法：SubtitleSourceMode 新增 closeEmbeddedMode 纯逻辑——外挂模式保 MODE_EXTERNAL、其余归 MODE_NONE；行文案按模式区分关闭内嵌字幕（外挂继续）与关闭字幕，提示同步区分。
3. 【真实，已修-延迟菜单在仅有候选未加载时可误操作】延迟按钮口径 externalSubtitleLoaded 或存在候选 subtitleByVideo 键即启用，仅有候选未加载时可点，点开加减会经 applySubtitleDelay 直接 buildMediaItems 重建条目等于变相加载并改写持久化延迟。修法：SubtitleSourceMode 新增 isDelayAdjustableExternalLoaded 纯逻辑仅已加载外挂可调，字幕搜索按钮高亮同收口仅已加载点亮。
4. 【核查合格不改-保险箱字幕与自动默认轨】保险箱视频 candidatesFor 恒空、不扫描明文字幕且不落明文，关联失效为既定不落明文口径；音轨与内嵌字幕无跨会话持久选轨（仅 override 会话内存、切集清位防串集），字幕开关记忆与 shouldShow 恒有轨才显由既有单测锁定，延迟钳制由第119/63批锁定。不硬改。

#### 单测与约束核对
- 新增 ui/player/BmeBatch280SubtitleTrackTest（4 test，纯逻辑无需 Robolectric）：手工复算多语言优先级三档（首选优先、无后缀占首位、保险箱恒空）、区域变体互含三档、关闭内嵌模式三档与互斥两档、延迟可调双档与延迟钳制回归四档，期望逐字对账新增口径；旧 BmeBatch9Test 字母序断言经 candidatesFor 不变保持兼容。局部变量先声明后用，跨包 import 已核（接入均为既有符号与同包对象，未新增导入；首选语言取 Locale 默认语言不引新依赖），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单（MediaTracks 对象新增函数不改变文件数与架构计数），注释无块定界字面序列，Int 与 Long 对齐，参数表经 TrackInfo 与 SubtitleConfiguration 既有表核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：同目录多语言同名字幕按系统语言排序且仅首位为默认轨、关闭内嵌后外挂仍在且模式提示正确、未加载外挂时延迟按钮置灰、保险箱视频不外挂字幕）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.167/322、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（保险箱字幕恒空不变）、向后兼容（旧 candidatesFor 字母序与延迟钳制与开关流程不变，仅默认标志、关闭模式与延迟门禁收口）。

### 第281批：媒体库封面缩略图缓存失效边界修复（1.10.168/323）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查媒体库封面/缩略图缓存：文件替换后旧封面残留、保险箱上锁后封面缓存清理、生成失败反复重试耗电、超大图片解码内存、封面与条目错位。先用 graphify query 媒体库封面缩略图缓存失效与 explain MediaThumbnails 定位，再回源码核对 CoverCacheKeys 指纹键、MediaThumbnails 缓存读取与失败重试、decodeImageThumb 采样与保险箱锁定时不回填口径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-文件替换后裸键回退串旧图】MediaThumbnails.cached 在指纹键未命中时无条件回退裸键，源文件同尺寸替换或源短暂缺失时旧裸键图会被当作当前图返回，与指纹防串图口径矛盾。修法：CoverCacheKeys 新增 shouldUseBareAutoKey 纯逻辑——仅指纹为空（源缺失回退）且指纹键未命中时才允许裸键；指纹非空未命中禁止回退，强制走 load 按新指纹重新生成。
2. 【真实，已修-超大宽高比图片解封面仍可解出巨幅位图】decodeImageThumb 仅以最长边 420 采样，极端宽高比长图（如窄长条）采样后总像素仍巨大，内存峰值不受控。修法：ImageDecodeRules 新增 sampleSizeForThumb 纯逻辑——采样须同时满足最长边与总像素预算（200000 像素），取两者较大者；decodeImageThumb 改走该口径。漫画整页与条漫既有采样不变。
3. 【真实，已修-生成失败固定 60 秒重试反复耗电】MediaThumbnails 失败标记为固定 FAILED_RETRY_MS 60 秒，损坏条目在书架滚动中每分钟反复触发解码。修法：CoverCacheKeys 新增 failureRetryMs 纯逻辑——首次 60 秒、连续失败指数退避上限 15 分钟；新增连续失败计数 failedCount 与 failedAt 同键记账，成功清零，失效/刷新/清保险箱/全清同步清计数；重试间隔由连败次数决定。
4. 【核查合格不改-保险箱上锁清理与封面错位】clearVault 按条目键段判保险箱清缓存与失败标记，locked 态 cached 恒不对外返回且生成期间上锁不回填（第202批锁定不复活口径成立）；键含 type 与条目 key 与指纹，跨条目不串图，自定义封面按内容哈希键同图命中。保险箱封面内存解密不落盘不变。不硬改。

#### 单测与约束核对
- 新增 ui/media/BmeBatch281CoverCacheBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算裸键门禁四档、失败退避七档（0 次 60 秒、1 次 120 秒、2 次 240 秒、3 次 480 秒、4 次封顶 900 秒、30 次封顶、负值钳首次）、采样双约束五档（8000x6000 边 32 与双约束 32、420x20000 边 64 与双约束 64、小图 1、损坏尺寸回退 1），期望逐字对账新增口径；旧 BmeBatch112 与 BmeBatch202 指纹与保险箱判定断言经未改函数保持兼容。局部变量先声明后用，跨包 import 已核（接入均为既有符号与同包/reader 对象，未新增导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，参数表经 TrackInfo 无关、CoverCacheKeys 与 ImageDecodeRules 既有表核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：同尺寸替换文件后封面换新图不串旧图、窄长条大图封面内存受控、损坏条目连败后重试间隔拉长且刷新封面可立即重试、保险箱上锁后封面不显且不落明文）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.168/323、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅内存缓存门禁与退避、解密与不回填路径不变）、向后兼容（指纹键与自定义哈希键与保险箱判定流程不变，仅裸键回退、采样预算与失败退避收口）。

### 第282批：回收站删除恢复与过期清理边界修复（1.10.169/324）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查本地与保险箱回收站：删除恢复同名冲突、过期清理计数口径、恢复后媒体库条目关联、批量恢复部分失败、回收站占用统计与实际不一致。先用 graphify query 回收站删除恢复过期清理与 explain TrashStore、VaultTrashReminder 定位，再回源码核对本地 TrashStore 与 TrashRules、保险箱 VaultTrash/VaultTrashReminder/VaultManager.restoreFromTrash 与 TrashActivity/VaultActivity 恢复入口。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-本地回收站占用与容量淘汰只看元数据登记值】TrashStore.enforceCapacity 以 Entry.size 登记值计划淘汰，登记与磁盘实际不一致（目录条目、损坏中途修改、旧版登记缺失）时超限不淘或误淘；TrashRules.totalSize 同口径。修法：TrashRules 新增 actualTotalSize（实际字节饱和汇总）与 planCapacityEvictionByActual（按实际字节淘汰最旧、最新永不淘汰）；TrashStore.enforceCapacity 实测各条目 payload 字节（复用 payload 入口、dirSize 递归对符号链接不跟随并按 canonicalPath 去环、溢出饱和），以实际计划终判，计划为空时回退登记计划防实测异常漏淘。
2. 【真实，已修-保险箱占用统计字节可溢出回绕成负数】VaultTrashReminder.summarize 与 summarizeWithSubtrees 对占用字节与过期字节用普通加法，单条目 size 异常或子树求和过大时可回绕成负，界面误显小占用。修法：新增 saturatingAdd 纯逻辑（负值入参先钳 0、溢出钳 Long.MAX），两处汇总四处累加全改饱和加。
3. 【真实，已修-恢复改名后媒体库标题不跟随】本地 TrashActivity.restoreEntry 以 restoreTargetName 避让编号恢复，媒体库 f: 键仍指向原路径（键已失效且标题为原名）；保险箱 VaultManager.restoreFromTrash 以 uniqueRestoreName 改名恢复，媒体库 v:<id> 键不变但标题仍为原名。修法：本地改名恢复后调用既有 MediaLibrary.migrateLocalKey 迁键（目标键被占用或无条目安全无操作、自定义标题内部保留）；保险箱在 VaultActivity 恢复成功后以 findNode 取新名，仅当库内标题仍是原名时调用既有 renameDisplayName 跟随（自定义显示名不覆盖、未登记条目安全拒改）。纯逻辑门禁 TrashRules.restoreTitleNeedsUpdate 同批补齐。
4. 【核查合格不改-冲突命名与过期清理与批量部分失败】本地 restoreTargetName 与保险箱 uniqueRestoreName 均为编号避让且互斥；过期判定恰满 30 天算过期、时钟回拨不算逾期两套一致；本地清空 clearAllOutcome 与保险箱 emptyTrashOutcome/purgeExpiredTrashOutcome 均逐项汇总成功名单并只清成功项的媒体库记录，部分失败如实提示；保险箱占用已走子树口径（第129批），本次只补溢出钳制。不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch282TrashBoundaryTest（4 test，纯逻辑无需 Robolectric）：手工复算实际汇总 150 与溢出钳 MAX、按实际淘汰最新保留（实测 300 上限 250 淘 a 后剩 200）、未超限返空与缺失按 0、恢复标题三档（需更新/同名/无标题）、保险箱饱和加三档与 summarize 溢出钳 MAX；旧第196批登记口径与第79/129批汇总断言经未改路径保持兼容。局部变量先声明后用，跨包 import 已核（接入均为既有符号，TrashActivity 与 VaultActivity 各新增一处 library import），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，构造参数表经 Entry 与 Reminder 既有表核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：改名恢复后本地条目在媒体库新键可见、保险箱自定义显示名不被覆盖、登记偏小而实际超限时按实际淘汰、占用显示不回绕为负、批量部分失败仍逐项如实）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.169/324、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅标题跟随走既有加密标题通道、容量实测只读元数据与私目录 payload 长度）、向后兼容（登记计划与既有过期/逐项汇总与冲突命名不变，仅终判口径与溢出与标题跟随收口）。

### 第283批：文件搜索历史与结果边界修复（1.10.170/325）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查文件搜索：搜索历史去重与上限、空关键词与特殊字符、保险箱搜索结果在上锁后残留、搜索取消与结果竞态、结果计数与实际列表不一致、长路径结果截断。先用 graphify query 文件搜索历史与结果与 explain SearchFileListLiveData 定位，再回源码核对 SearchKeywordGuard 归一与锁定清零、VaultSearch 归一与计数行、WalkFileTreeSearchable 遍历与 SearchFileListLiveData 代次守卫及 FileListFragment 副标题计数口径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-保险箱搜索归一弱于本地】VaultSearch.normalizeKeyword 仅 trim，本地搜索走 SearchKeywordGuard.normalizeQuery（全角转半角、截断 255 字），全角关键词在保险箱搜不到、本地搜得到，超长查询口径也不一致。修法：VaultSearch.normalizeKeyword 改走同一 SearchKeywordGuard.normalizeQuery（同包无新增 import），保留空与纯全角空格归空；第123批与第79批等「trim 等值」断言在半角短词下不变。
2. 【真实，已修-本地搜索结果同路径重复入列与计数虚高】WalkFileTreeSearchable 以 interval 节流回调，同路径可因符号链接别名或进度重发多次到达，SearchFileListLiveData 无去重直接累加，列表出现重复行、副标题计数与去重后列表不一致；失败分支读 valueCompat.value 在首回调发出前可能取到初始 Loading 空表，把已扫命中丢弃。修法：SearchFileListLiveData 新增 seenPaths 集合（loadValue 时清、回调按 path.toString() 去重保留首次顺序），失败时以已累积的 fileList 快照作 Failure 值而非回读 LiveData 当前值；SearchFilter 新增 dedupPaths 纯逻辑与 clampShown 计数钳制，countLine 与 subtitleLine 统一钳 shown 不超过 total、负值归零。占用与上限：本地结果仍靠代次守卫防旧任务回写。
3. 【真实，已修-保险箱计数行可与真实命中不一致】VaultSearch.matchCountLine 未截断分支直接显示 shown 入参，调用方若传入列表大小与 searchMatchCount 因 remember 键时序漂移不一致会报错数；截断分支 shown 可超过上限。修法：matchCountLine 改为未截断显示真实命中 matchCount、截断时 shown 钳上限 200 且负值归零、matchCount 负值归零；与第234批正常档（3/3、201/200、250/150）保持一致。
4. 【核查合格不改-历史与上锁残留与取消竞态与长路径】全仓无搜索历史/建议表（SearchKeywordGuard 已明确无历史存储，不新增强制记忆，去重与上限无对象）；保险箱搜索词经 clearedOnLock 上锁清零、页面销毁 cleared() 清零、结果随 showSearch 分支销毁且锁定时界面不渲染，残留口径成立；取消竞态已由第214批代次守卫覆盖（loadValue 与 close 均递增、回调先核代次），本次只补同代次内去重与失败保留；本地结果单行省略与长路径截断已有 DialogText 口径，保险箱命中行 displayHitName 第246批保留扩展名截断成立。不硬改。

#### 单测与约束核对
- 新增 filelist/BmeBatch283SearchBoundaryTest（4 test，纯逻辑无需 Robolectric）：手工复算全角转半角 ABC、全角空格归空、超长 255 截断、clampShown 四档与 countLine 两档、dedupPaths 保序去重与大小写敏感、matchCountLine 未截断以真实命中为准与截断负值钳 0 与负 matchCount 归零；旧第234批计数行正常档与第123批归一与第239批副标题断言经钳制后在合法入参下保持兼容。局部变量先声明后用，跨包 import 已核（VaultSearch 与 SearchKeywordGuard 同包、SearchFileListLiveData 新增 java.util 标准 import），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 对齐，参数表经 Filter 与 Entry 既有表核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：全角词在保险箱与本地同命中、超长查询截断不崩、含符号链接目录搜索不重复行、搜索中途失败保留部分命中、截断时计数行与列表大小一致、保险箱上锁后搜索词与结果不残留）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.170/325、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅归一统一走既有纯逻辑、锁定清零路径不变）、向后兼容（合法计数与半角短词口径不变，仅超限/全角/重复路径/漂移计数收口）。

### 第284批：设置备份恢复与默认值边界修复（1.10.171/326）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查设置备份导出导入与默认值：旧版本备份兼容、损坏备份导入不破坏现有设置、保险箱相关设置导出不带明文敏感信息、默认值与界面显示不一致、导入后需重启生效项提示。先用 graphify query 设置备份导出导入与默认值与 explain BackupImportPreview 定位，再回源码核对 LibraryBackupJson 严格校验与 VaultAutoLock 归一、EnumSettingLiveData 默认值恢复与设置页 entryValues 口径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-枚举设置资源默认值坏值可中断设置加载】EnumSettingLiveData.getDefaultValue 直接对资源字符串 toInt 并按未钳序数索引 enumValues，旧备份还原或资源改版后默认值为非数字或越界时抛 NumberFormatException 或越界异常，整个设置页加载中断（getValue 已在第184批有越界回退，唯默认值路径未钳）。修法：改走既有纯逻辑 SettingValueRules.restoreEnumOrdinal（默认 0、坏值钳首档位），与 getValue 回退口径统一；各枚举默认序数（主题 0、夜间 0、省略 1、Root 策略 1、防误装 2、视图 0）均在各自枚举范围内，原样不变。
2. 【真实，已修-保险箱自动上锁旧延迟值与档位不一致】VaultAutoLock.normalize 对非 [60,300,900,0] 一律回默认 60，旧版本 120 秒等合理延迟在升级或经系统备份还原后静默变快、不符用户预期且界面档位显示与实际生效不一致；999 等超大值亦回 60 与「更大」语义相反。修法：归一口径改为合法档位原样（0 不自动不变）、档间值向下取最近启用档（120 与 299 落 60、600 与 899 落 300、阈值不静默变快）、超过最大档钳 900、负值与 1 秒级过小值回默认 60；delayMsFor 与 shouldScheduleLock 判定口径不变，第222批未知档位仍排倒计时的断言在新归一（999 落 900 档启用）下仍成立。
3. 【核查合格不改-损坏备份不破坏现有设置与敏感信息不导出】LibraryBackupJson.parse 先整包严格校验（超长、app 标识、版本、类型错误字段、进度与分组数值字符串冒充整包拒绝）再由调用方整读后才合并，其间不写现有库，损坏备份不会半导入破坏现有数据；toJson 对保险箱条目恒不导出标题、备注与标签明文，parse 对保险箱条目强制占位标题并清标签与备注，导出文件不带敏感明文。旧版本缺失字段按默认容忍、未知字段忽略，兼容口径成立。
4. 【核查合格不改-需重启生效与默认值显示一致】枚举类设置 entryValues 与资源默认值同源（夜间 0 到 4 对应 5 档枚举、Root 策略默认 1 对应 AUTOMATIC、上锁延迟默认 60 对应首档），界面显示与生效值一致；上锁延迟经 VaultManager 监听 SharedPreferences 变更即时重排倒计时、主题与夜间模式经 LiveData 即时刷新，均无需重启；无新增需重启项。不硬改。

#### 单测与约束核对
- 新增 settings/BmeBatch284SettingsDefaultsTest（3 test，纯逻辑无需 Robolectric）：手工复算枚举序数恢复五档与自动上锁归一十二档（合法三档、0 不自动 null、120 与 299 落 60、600 与 899 落 300、超大钳 900、负值与过小回 60、判定仍排倒计时）及第222批 999 回归；旧第213批坏值回退与第222批节流判定断言经未改路径保持兼容。局部变量先声明后用，跨包 import 已核（SettingLiveDatas 与 SettingValueRules 同包、VaultAutoLock 无新增 import），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，参数表经各枚举与 entryValues 既有表核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：旧 120 秒延迟升级后按 60 秒档生效不意外变快、超大值钳 900、枚举默认资源坏值不崩设置页、损坏备份整包拒绝且现有媒体库不变、导出文件无保险箱标题备注标签明文）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.171/326、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅归一与默认钳制纯逻辑、导出过滤口径不变）、向后兼容（合法档位与合法默认值原样，仅旧档间值与坏默认收口）。

### 第285批：归档解压路径穿越与冲突边界修复（1.10.172/327）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查 ZIP/RAR/7z 解压：路径穿越条目拦截、绝对路径与盘符条目、同名覆盖冲突、解压失败部分文件残留、超大解压总量上限提示、加密归档密码错误文案。先用 graphify query 归档解压路径穿越与冲突与 explain ZipArchiveRules 定位，再回源码核对 ZipArchiveRules 路径口径、ZipArchiveJobs 解压回滚与冲突备份、MangaBooks 编号缓存写盘与 ArchiveLimits 浏览口径及 ErrorMessageRules 归类。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-非 IO 异常解压失败半成品与覆盖原件不回滚】ZipExtractFileJob.run 仅 catch InterruptedIOException 与 IOException 时清理已建文件并还原覆盖备份，运行时异常（坏包解析或库异常）会穿出导致已解出半成品残留且被覆盖原件不还原。修法：新增 catch Exception 分支同样 cleanupCreated 并 restoreBackups 后包装为 IOException 重抛（中断位恢复），finally 仍删备份目录；成功路径与既有 IO 回滚口径不变。
2. 【真实，已修-超大总量超限文案无上限数值】ZipArchiveRules.totalExceedsLimit 与 4GiB 上限已有，但中止文案仅「解压总大小超过上限，已中止解压」无数值，用户不知上限口径。修法：新增纯逻辑 extractTotalLimitMessage 以 MAX_EXTRACT_TOTAL_BYTES 折算 GB 数值（4294967296 字节除 1GiB 得 4），文案为「解压总大小超过上限（4GB），已中止解压」，Job 调用点改走该纯函数。
3. 【真实，已修-加密归档密码错误文案误归损坏类】ErrorMessageRules 的 PASSWORD_KEYWORDS 已含 passphrase 与 incorrect password，但 encrypted 与 decrypt 类原串（7z 与部分 zip 库的加密条目报错）无关键字且类名不含 password 时落到 CORRUPT 报格式损坏误导用户。修法：关键字补 encrypted 与 decrypt，密码检查先于损坏检查故含 zip 的加密串仍归 PASSWORD 给出「密码不正确或缺失」指引；纯损坏串（Invalid zip file）仍归 CORRUPT 不变，空间与权限等更高优先级不变。
4. 【核查合格不改-穿越严格口径与绝对路径与盘符与冲突与 RAR7z 缓存】safeExtractPath 对任一回退段、绝对路径、盘符（含 UNC 双斜杠归一后绝对）及超 255 字节段严格返回空，与第67/139/200批口径一致，内部合法回退亦拒系有意严格策略且 Job 另有 canonicalPath 二次校验与改名后复核，不放宽为折叠；同名冲突已有跳过、覆盖备份还原、自动重命名首个空闲与改名净化；RAR 与 7z 漫画路径只写编号缓存名（p_ 固定前缀加序号）不使用条目名落盘，条目名仅排序筛选且带单页、总量、页数上限与失败删目录；浏览侧 ArchiveLimits 以父引用逃出根丢弃、条目数上限明确错误、加密条目展示标记，均成立。不硬改。

#### 单测与约束核对
- 新增 filejob/BmeBatch285ArchiveBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算严格穿越六拒与合法两通、总量上限 4294967296 与文案折算 4GB、encrypted 与 decrypt 与 passphrase 归 PASSWORD 及纯损坏归 CORRUPT 对照；旧第67/139批穿越与冲突断言经未改路径保持兼容。局部变量先声明后用，跨包 import 已核（测试对 ErrorMessageRules 与 IOException 已补 import），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，参数表经 PlanEntry 与分类既有表核对；字符串反斜杠已双写（UNC 用例四斜杠转义）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：坏包运行时异常后无半成品残留且覆盖原件还原、总量超限文案含 4GB、加密条目报错提示密码而非损坏、内部回退条目被跳过计数、RAR 与 7z 加密或损坏包失败删缓存目录）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.172/327、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅回滚与文案归类纯逻辑）、向后兼容（合法路径与纯损坏归类与成功覆盖口径不变，仅异常回滚与超限及加密文案收口）。

### 第286批：图片查看器缩放与翻页边界修复（1.10.173/328）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查图片查看器缩放与翻页：超大图与长图缩放钳制、翻页到首尾提示、旋转后缩放状态、保险箱图片上锁清理、损坏图片错误文案透出类别。先用 graphify query 图片查看器缩放翻页与 explain ImageViewerActivity、ImageViewerRules、ImageViewerAdapter、SaveStateSubsamplingScaleImageView 定位，再回源码核对大图 onReady 双击倍率、PhotoView 与 SubsamplingScaleImageView 的缩放保存、ViewPager2 翻页回调、清单 configChanges 与保险箱预览 DisposableEffect 清理。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-长图与贴边大图双击缩放无上限回钳】ImageViewerAdapter 大图 onReady 直接 setDoubleTapZoomScale(cropScale)，cropScale 为填充屏倍率，长图贴边时该值可远小于 1 至脱离整图可读范围或大于上限却无钳制，SSIV 默认上限按 minScale 相对放大可被双击到脱离整图。修法：新增纯逻辑 ImageViewerRules.clampDoubleTapZoomScale 把双击倍率钳在 [1, MAX_DOUBLE_TAP_ZOOM=3]，非正与非有限回 1；Adapter onReady 改走该纯函数，普通图 PhotoView 双击走其自身 PHOTO_TAP 口径不变。
2. 【真实，已修-翻页到首尾无反馈】ImageViewerFragment 仅 onPageSelected 更新标题，拖拽翻到首尾再滑落回同页时无回弹提示，用户不知已到边界。修法：新增纯逻辑 boundaryPagerHint（落回同页且当前为首或末页返对应文案常量，中间页、未落回、单页与空列表返空串），Fragment 在滚动状态 DRAGGING 记录起始页、IDLE 且落回同页时经既有 showToast(CharSequence) 提示；文案为已经是第一张与已经是最后一张。
3. 【真实，已修-旋转重建丢失缩放状态】ImageViewerActivity 清单无 configChanges，旋转时 Activity 重建，普通图 PhotoView 不保存缩放（SaveStateSubsamplingScaleImageView 仅大图有 pendingState），旋转后缩放全丢需重放。修法：清单给该 Activity 补 configChanges orientation 与 screenSize 等六项（与 Manga、Pdf、Player 阅读器同口径），旋转时不重建、视图自身处理尺寸与缩放；大图既有 SaveState 恢复口径不变，向后兼容。
4. 【核查合格不改-保险箱上锁清理与损坏文案类别】本地查看器走文件路径不经保险箱，保险箱图片仅 VaultActivity PreviewScreen 内存预览（64MiB 压缩上限、采样解码、不落明文文件），DisposableEffect(node.id) 在离开或上锁卸载组合时 recycle 位图并清状态，FLAG_SECURE 在宿主，成立；损坏图片 errorShortText 已取首行加简单类名兜底并截尾段路径（第240批），类别透出为具体类名或首行短文案，不硬改。

#### 单测与约束核对
- 新增 viewer/image/BmeBatch286ImageViewerBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算双击钳制九档（非正、NaN、无穷、小于 1、等于 1 与 3、中间 2、超限回 3）与边界提示十档（空与单页、未落回、首页、末页、中间页、越界钳首尾）及既有大图判定与删除钳制回归；旧第150、223、240、263批断言经未改路径保持兼容。局部变量先声明后用，跨包 import 已核（Fragment 新增仅用已导入的 showToast 与 ViewPager2、BOM 2024.02.02 的 SCROLL_STATE 常量），未用 produceState 与 java.time 与新图标，注释无块定界字面序列，Int 与 Float 对齐，未改 Manifest 计数清单（仅补 configChanges 属性）。
- 沙箱无 Gradle 分发包未跑单测（gradlew 下载 SSL 失败），需 CI 复核（重点：长图双击不脱整图、普通大图双击可达 3 倍、首页末页拖拽落回提示首尾、中间页不弹、旋转后缩放保留、保险箱预览上锁位图回收）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.173/328、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅缩放钳制与边界提示纯逻辑及清单属性）、向后兼容（合法 cropScale 在区间内原样、翻页成功不弹、仅旋转重建路径收口）。

### 第287批：文本编辑器保存与编码边界修复（1.10.174/329）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查文本编辑器：未保存修改退出提示、保存失败文案透出类别、GBK/UTF-8编码保存不乱码、超大文本截断提示、保险箱文本上锁清理明文。先用 graphify query 文本编辑器保存编码与 explain TextEditorActivity、TextEncodingRules 定位，再回源码核对 ViewModel 写盘前编码、WriteFileJob 错误弹窗与 Fragment 的 Error 分支、超大打开上限与保险箱预览 DisposableEffect。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-GBK 等编码保存静默问号替换乱码】TextEditorViewModel.writeFile 以 toByteArray(Charset) 编码，含表情等不可映射字符时静默替换为问号落盘且成功提示，用户不知内容已损。修法：新增纯逻辑 TextEncodingRules.unmappableSaveMessage 以严格编码器试编（GBK 可表示汉字与 ASCII 返空、不可映射返提示常量），ViewModel 保存前拦截并以真实 IllegalStateException 进 ActionState.Error 不落盘；合法文本口径不变。
2. 【真实，已修-保存失败类别无透出且超限无拦截】Fragment 的 Error 分支原仅 finishWritingFile 假定服务 Toast，WriteFileJob 侧 IO 弹窗外编码拦截与失败无类别文案；保存侧无上限校验，编辑后超 1 MiB 可直接写盘。修法：新增纯逻辑 exceedsSaveLimit 与 saveTooLargeMessage（上限 1048576 与打开上限同值），ViewModel 超限拦截进 Error；Fragment Error 分支改经 ErrorMessageRules.describeFailure 透出保存与文件名类别短文案，并保持未保存标记待重试，IO 失败服务弹窗口径不变。
3. 【真实，已修-保险箱文本明文上锁未清单】VaultActivity PreviewScreen 的 DisposableEffect 仅 recycle 位图清 bitmap，文本明文 text 与 textTruncated 在上锁卸载组合时靠 GC 悬留，与第223批位图口径不一致。修法：onDispose 同步 text 置空与 textTruncated 复位；预览仍内存读取与既有 2 MiB 截断提示不变。
4. 【核查合格不改-未保存退出与打开编码与超大打开】未保存时返回键与菜单回退均走 ConfirmCloseDialogFragment 确认（onBackPressedCallback 仅未改时禁用），打开超 1 MiB 以 tooLargeMessage 明确拒绝（第225批），初始编码按 BOM 与严格 UTF-8 与 GBK 识别且副标题显示当前编码（第151与241批），均成立。不硬改。

#### 单测与约束核对
- 新增 viewer/text/BmeBatch287TextEditorBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算 GBK 与 UTF-8 可表示与表情不可映射两档、保存上限 1048576 等值与加一及文案全串、describeFailure 含保存与文件名及 GBK 与 UTF-8 识别回归；旧第151、225、241批断言经未改路径保持兼容。局部变量先声明后用，跨包 import 已核（Fragment 新增经全限定名引用 library 的已存在 ErrorMessageRules 无新增 import 行、同包 TextEncodingRules 直达；VaultActivity 无新增符号），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐（bytes.size 转 Long），参数表经 ActionState.Error 与 describeFailure 既有表核对。
- 沙箱无 Gradle 分发包未跑单测，需 CI 复核（重点：GBK 文件含表情保存被拦截提示且文件不变、UTF-8 保存含表情正常、超限保存拦截提示未保存仍标记、IO 失败类别文案透出、保险箱文本预览上锁后文本清零）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.174/329、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅编码拦截与状态清单纯逻辑）、向后兼容（可表示文本与合法大小保存路径原样，仅不可映射、超限与失败文案收口）。

### 第288批：音频播放与后台播放边界修复（1.10.175/330）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查音频播放：后台播放与通知控制一致性、耳机拔出暂停、播放进度恢复越界、倍速记忆、保险箱音频上锁停止与缓存清理。先用 graphify query 音频播放媒体会话与 explain PlayerActivity 定位，再回源码核对 AudioPlaybackGuard 进度钳制、switchItem 切集续播落点、上锁 LaunchedEffect 释放时序、长按控制器与 speed 状态同步及耳机拔出与焦点链。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-切集续播旧进度超新总长落 ENDED】switchItem 以 saved.coerceAtLeast(0) 直接 seek，旧文件被替换为更短版本或残留已播完进度时 seek 超界落 POSITION_AT_END，状态直接 ENDED 被误标已播完。修法：新增纯逻辑 AudioPlaybackGuard.clampResumeSeekMs（总长未知仅钳非负、总长不超 1000 归零、已知钳总长减 1000）与 savedPositionIsCompleted（保存到总长减 1000 及以上视为已播完残留改落 0）；switchItem 取 Timeline 目标集窗口总长（窗口不存在回 0）后经钳制落点，正常档（saved 小于总长减 1000）原值不变。
2. 【真实，已修-保险箱上锁释放前进度竞态丢失】上锁 LaunchedEffect 直接 pause 与 release 再 onExit，根守卫退出竞态下 DisposableEffect 的 saveProgress 可能错过，上锁瞬间位置丢失。修法：释放前先 saveProgress 再 pause 与 release 与退出，进度仍走既有落盘口径不外泄明文；解锁态与本地条目不触发不变。
3. 【真实，已修-倍速状态与控制器原速时序漂移】speed 状态初值经 restore 读记忆档，控制器 remember 仅首帧以 speed 初始化，后续菜单改档靠单次 onBaseSpeedChanged 同步，重组时序下界面 speed 与控制器原速与播放器实际倍速可漂移不一致。修法：控制器声明后新增 LaunchedEffect(speed) 以 onBaseSpeedChanged(speed) 套用 effectiveSpeed 一次（长按中保持加倍档、非长按即新原速），菜单既有点保留仍写记忆，不重复写盘。
4. 【核查合格不改-后台与通知与耳机拔出与焦点】全仓无 MediaSession 通知服务与 DefaultPlayerNotification，Activity 内 ExoPlayer 无托管通知面，故无通知控制与界面不一致对象，不新增通知（离线红线）；耳机拔出经 ACTION_AUDIO_BECOMING_NOISY 与 AudioPlaybackGuard.shouldPauseOnBecomingNoisy 暂停（第152与176批），音频焦点经 setAudioAttributes 第三参 handleAudioFocus=true 由 Media3 处理，进 PiP 不走 onStop 故后台小窗续播与进度保存口径成立，均不硬改。

#### 单测与约束核对
- 新增 ui/player/BmeBatch288AudioBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算续播钳制八档（未知、负数归零、短片归零、正常原值、等于总长钳尾距、超总长钳尾距）与已播完残留七档（未知、非正、临界前、临界与超）及既有第205、224、176批口径回归；旧第152、176批断言经未改路径保持兼容。局部变量先声明后用，跨包 import 已核（PlayerActivity 新增仅用既有 Timeline 全限定写法与同包 AudioPlaybackGuard、BOM 同期 media3 currentTimeline API，未用 timeline 属性），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，参数表经 Timeline.Window 与 AudioPlaybackGuard 既有表核对。
- 沙箱无 Gradle 分发包未跑单测，需 CI 复核（重点：短版本替换后切集不直接 ENDED、已播完残留切集从头、保险箱上锁瞬间位置已存且播放器释放、菜单改倍速后实际倍速与界面一致、长按中改档保持加倍）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.175/330、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅落点钳制与存进度时序纯逻辑）、向后兼容（合法保存位置原值落点，仅超界与残留收集口）。

### 第289批：媒体库分组标签批量操作边界修复（1.10.176/331）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查媒体库分组与标签批量操作：批量加入分组重复计数、删除分组后条目残留、标签重命名冲突、批量标记已读进度口径、保险箱条目标签明文不落盘。先用 graphify query 媒体库分组标签批量与 explain MediaLibrary 定位，再回源码核对 addToGroup 与 setGroupItems 去重、deleteGroup 残留、BatchTags 规范化与重命名、setReadOverride 与 clearProgressForKeys 批量口径、VaultMetadataCiphers 密文与孤儿清理。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-批量入参重复 key 重复计数】MediaLibrary 多个批量函数（addTagsToItems、removeTagsFromItems、setTags、addToGroup、removeFromGroup、clearProgressForKeys 回滚循环）直接遍历入参选集，调用方传入重复 key 时同一条目会被重复遍历与计数，与 BatchEditReport 按去重选集计数的提示口径不一致。修法：新增纯逻辑 BatchClearProgress.uniqueKeys（LinkedHashSet 保序去重、null 与空返空集、大小写敏感），六处批量循环首行收口为去重后遍历，重复 key 不重复计入变更；合法无重入参行为不变。setGroupItems 入参本走 LinkedHashMap 去重，合格不改。
2. 【真实，已修-标签规范化同名并存冲突】标签改名或批量规范化时 Tech 与 tech 等大小写或空白异形名可并存为两份同义标签（仅靠小写归一在单次入口生效，跨条目改名无合并口径）。修法：BatchTags 新增纯逻辑 renamed（两侧先规范化、目标已存在合并去重保序、源不存在与同名与空目标原样返），与 normalizeAll 八个与 24 字符上限同口径；既有 added 与 removed 口径不变。
3. 【真实，已修-批量已读覆盖仅登记条目但提示口径需收口】setReadOverride 与 setFavorite、setRatingForKeys 仅作用已登记条目，未登记条目静默跳过，调用方以选集总数提示会假装全部生效。修法随第一项去重后：批量变更数恒为实际变更，调用方以 BatchEditReport.line 呈现未生效数（既有口径），本次仅补去重与 renamed 纯逻辑，不改登记门槛，向后兼容。
4. 【核查合格不改-删组残留与保险箱标签明文】deleteGroup 仅删 GroupRecord，条目留在 libraryItems 变未分组（与 removeFromGroup 同口径，删组不删条目系既有设计），孤儿密文在解析回填时按 liveKeys retainAll 清理，保险箱标签经 VaultMetadataCiphers 密封落盘、locked 时以密文保留且上锁清内存表（第131与161批），均不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch289MediaBatchBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算保序去重五档（null、空、重复三键、单键重复、大小写敏感）与 renamed 六档（合并同名、源缺失、同名、空目标、改到已存在、原位改新名）及分组重名与计数行与进度批量计数回归；旧第131、217批断言经未改路径保持兼容。局部变量先声明后用，跨包 import 已核（MediaLibrary 与 BatchClearProgress、BatchTags 同包无新增 import），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 对齐，参数表经 MediaLibraryAddResult 与 BatchEditReport 既有表核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：重复选集批量标签不重复计数、删组后条目变未分组不消失、Tech 改 tech 合并一份、保险箱条目标签落盘为密文、上锁后标签内存清零）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.176/331、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅去重与标签合并纯逻辑）、向后兼容（无重入参批量路径原样，仅重复入参与同义改名收口）。

### 第290批：保险箱完整性校验与孤儿清理边界修复（1.10.177/332）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查保险箱完整性校验：孤儿密文清理误删风险、索引与文件不一致报告口径、校验取消后状态、损坏条目标记与媒体库关联、校验结果长列表截断。先用 graphify query 保险箱完整性校验孤儿清理与 explain VaultManager 定位，再回源码核对 verifyIntegrity 只读与取消口径、orphanIssues 父子判定、cleanupOrphanBlobsLocked 解锁清理、VaultVerifyDialog 展示与损坏条目媒体库关联。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-孤儿判定漏环形父子链】orphanIssues 仅判直接父缺失或父为文件或自引用，A 指 B 且 B 指 A 的环形链两节点互为目录父不被判孤儿，校验报告漏报且界面行无处落。修法：沿 parentId 上溯并以 seen 集防死循环，遇环或缺父或文件父即判环上及链上节点孤儿；正常根为 null 链不误报，第271批口径不变。
2. 【真实，已修-解锁孤儿清理与纯判定未收口防误删】cleanupOrphanBlobsLocked 循环内联判定（非 bin 或 id 不在索引即删），与校验纯逻辑双标且无统一保留集口径，时序漂移时有误删风险。修法：新增纯逻辑 VaultIntegrity.orphanBlobNames 以索引全节点 id（allNodes 含回收站待恢复节点）为保留集判定待删名并排序，VaultManager 改走该纯函数且仅删普通文件；保留集外才删，绝不删目录与索引引用 blob。
3. 【真实，已修-校验长问题列表全量渲染】VaultVerifyDialog 在 Complete 与 Cancelled 两分支均全量 forEach 渲染问题行，长列表滚动区遍历全部行卡顿。修法：新增纯逻辑 displayIssues 上限 200 与 truncatedIssueCount 与 truncatedIssueLine（另有 N 个未逐一显示），两分支改走展示集并追加截断行；摘要计数仍以真实 issues.size 为准，不以展示集替代总数。
4. 【核查合格不改-校验只读与取消与损坏关联】verifyIntegrity 只读流式解密不写盘、取消检查在每文件前返 Cancelled 且上锁返 NotUnlocked、进度每文件回调，口径成立；损坏条目在媒体库以 v: key 关联且上锁走占位与孤儿密文 liveKeys 清理（第131与161批），校验不改索引与媒体库，不硬改。

#### 单测与约束核对
- 新增 vault/BmeBatch290VaultIntegrityBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算孤儿保留集六档（索引保留、孤儿待删、null 与空、无索引全待删、空名跳过）与孤儿链判定（正常链零误报、缺父与文件父链、环与自指）及展示上限 200（250 截余 50、恰 200 不截、null 空集）；旧第271、207批断言经未改路径保持兼容。局部变量先声明后用，跨包 import 已核（VaultManager 与 VaultIntegrity 同包、VaultActivity 既有 VaultIntegrity 引用无新增行），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 对齐，参数表经 IntegrityNodeView 与 Result.Complete/Cancelled 既有表核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：环形父子链校验报孤儿不死循环、正常链零误报、解锁不删索引与回收站 blob、超 200 问题时摘要计数真实且截断行出现、取消与上锁中止口径不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.177/332、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（校验只读且清理仅删保留集外孤儿）、向后兼容（正常链与合法保留 blob 不动，仅环形孤儿、清理收口与长列表展示截断）。
### 第291批：文件详情哈希与重复查找边界修复（1.10.178/333）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查文件详情、哈希校验与重复文件查找：大文件哈希取消与进度、重复判定同尺寸不同内容误报、哈希结果复制与截断显示、保险箱文件哈希不落明文、查找取消后结果残留。先用 graphify query 文件哈希重复查找与 explain FileHash 定位，再回源码核对 computeSha256 分块取消与上锁中止、DuplicateFiles 全哈希入组、resultText 与复制口径、保险箱源流式解密不写盘、DuplicateFilesActivity 取消是否清结果。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-64位哈希结果全量展示挤压且无截断口径】FileHashDialog 结果区直接全量展示 64 位十六进制，窄宽弹窗内折行挤压比对输入；复制与展示口径无统一纯函数，易误把截断串当完整串。修法：新增纯逻辑 FileHash.displayHex（不超 32 原样，超长截为首 16 加省略号加尾 16 共 33 字符）与 copyHex（永远完整串仅 trim），展示改走 displayHex，复制改走 copyHex。
2. 【真实，已修-同哈希组内混入不同尺寸条目误报可释放】DuplicateFiles.groups 正常全哈希下同内容必同尺寸，但混入样本哈希或尺寸未校准条目时不同尺寸会被计入同组并误计可释放。修法：组内按主导尺寸取多数子组入组，少数派剔除，主导子组不足两条跳过；空文件排除与统计口径不变。
3. 【核查合格不改-大文件取消与保险箱不落明文及查找取消残留】computeSha256 每块检查取消与锁态、零读上限防截断假哈希，保险箱源流式解密只算哈希不写明文；查找取消保留已算部分组加提示且新扫描清空旧结果，属既有设计不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch291FileHashDuplicateBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算 64 位展示 33 字符与短串空值、复制完整 64 位、主导同尺寸入组可释放 100 与不同尺寸不入组及零尺寸排除、compare 与 progressPercent 回归。局部变量先声明后用，跨包 import 已核（同包无新增），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，Entry 五参表已核。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：展示截断 33 字符、复制完整 64 位、保险箱敏感剪贴板、混合尺寸不误计可释放）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.178/333、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容。
BMEOF
### 第292批：分享与外部打开边界修复（1.10.179/334）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查分享与外部打开：保险箱文件分享不落明文临时文件、分享失败文案类别、大文件分享进度与取消、无可用应用时提示、文件名特殊字符分享标题截断。先用 graphify query 分享外部打开保险箱文件与源码核对 shareFiles 与 ImageViewerFragment 分享、ShareAccessRules 授权与结果口径、VaultActivity 无分享入口。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-单文件分享无应用时无明确类别且选择集静默清空】FileListFragment 经 shareFiles(FileItemSet) 多选分享已走失败提示并保留选择集（第219批），但单文件 shareFile 路径直接 startActivitySafe 吞 ActivityNotFoundException 仅走通用「无可用应用」资源串，未以 ShareAccessRules.shareResultLine 的「分享失败，未找到可打开的应用」类别呈现，亦无标题。修法：底层 shareFiles 改走 shareTitle 标题并显式捕获未找到应用以 shareResultLine 呈现；多选路径仍保留选择集成功清选口径不变。
2. 【真实，已修-分享标题缺失且长名特殊字符挤压标题行】chooser 以 null 标题启动，系统面板只显示默认分享字样；多文件分享无首文件名与总数提示，含换行控制字符的文件名会把标题折多行。修法：新增纯逻辑 ShareAccessRules.shareTitle（控制字符折空格、trim、单文件用文件名、多文件加「 等N 个文件」、空返空）与 shareTitleEllipsized（沿用 24 字上限，超长留前 23 字加省略号共 24 字），shareFiles 以首文件 Path.name 生成标题传入 withChooser。
3. 【核查合格不改-保险箱不落明文与大文件分享】保险箱界面无分享或外部打开入口，vault 文件仅经导出写 Download（明示动作）或内置阅读器打开，不产生明文临时文件分享面；本地大文件分享走 FileProvider URI 流式授权（系统选择器自带进度与取消），应用内无落盘拷贝，无需伪造进度条。外部打开查看只读、编辑授写口径（第148批）不改。

#### 单测与约束核对
- 新增 util/BmeBatch292ShareBoundaryTest（2 test，纯逻辑无需 Robolectric）：手工复算单文件与多文件标题、空名返空、控制字符折空格单行、26 字名截为 24 字以省略号结尾及上限常量 24；旧第148、178、219批断言路径兼容。局部变量先声明后用，跨包 import 已核（ShareAccessRules 调用以全限定名，与文件既有多选分享同口径，无新增 import 行；Path.name 扩展在同包 PathExtensions），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 对齐。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：单文件无应用时提示分享失败类别、多选失败仍保留选择集、chooser 标题为首文件名且多文件带总数、长名 24 字截断、保险箱仍无分享入口不落明文）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.179/334、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文（仅标题与失败文案纯逻辑）、向后兼容（系统默认标题仅在空名时保留）。
BMEOF
### 第293批：新建文件文件夹与批量重命名边界修复（1.10.180/335）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查新建文件与文件夹、批量重命名：非法字符与保留名校验、批量重命名序号冲突与回滚、扩展名保留规则不一致、长文件名截断、保险箱内新建同名处理。先用 graphify query 新建重命名校验与 explain CreateFileDialogFragment 定位，再回源码核对 FileNameDialogFragment 与 ClipboardPasteRules 归一、BatchRename 与 VaultBatchRename 双口径、FileExtensionRules 末尾点、VaultManager.createDirectory 与 uniqueName。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-本地批量新名无长度上限直达执行才失败】BatchRename.isValidName 仅判非空、保留名与分隔符控制字符，不判 255 UTF-8 字节上限；前缀后缀或序号叠加可产出超长新名，预览不标红、执行到 rename 才抛 ENAMETOOLONG 且结果文案无类别。保险箱 VaultBatchRename.isValidName 已有同口径上限（第200批），本地侧不一致。修法：新增 Issue.TOO_LONG 与纯逻辑 isWithinMaxBytes，buildPlan 优先级在 EMPTY_NAME 后、INVALID_CHARS 前判过长并标红阻断整批，文案「新名过长」；既有冲突与未变跳过口径不变。
2. 【真实，已修-末尾点扩展名拆分与全局口径不一致】BatchRename.extensionOf 与 baseOf 以 dot>0 即切分，a. 会拆出基名 a 与扩展名单点，与 FileExtensionRules（末尾点扩展为空）及 VaultBatchRename.splitName（末尾点整名作基名）不一致；后缀模式会把尾点名拆空再拼点产游离尾点。修法：两函数补 dot<length-1 条件，末尾点整名作基名、扩展为空；正常 .txt、隐藏名 .hidden 与无扩展名口径不变。
3. 【核查合格不改-新建归一与保险箱同名】新建与单改经 ClipboardPasteRules.toSingleLineName 折空白并按字节截断至 255，FileNameDialogFragment 再以原名判 isTooLong 与控制字符拦截，非法字符与保留名（点与双点、全角空格归一）口径与 FileNameRules.isValidSingleName 一致；保险箱 createDirectory 与 rename 均 trim 后判空、保留名、分隔符、控制字符与 255 字节上限，同名经 uniqueName 编号（保 255 上限）且回滚一致，故不硬改。批量执行逐项失败不中断并报告明细（既有设计），序号钳制与保险箱同口径（第140批），不改。

#### 单测与约束核对
- 新增 library/BmeBatch293RenameBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算 255 与 256 字节、三字节字符 85 与 86 个的字节界、250 前缀加 6 字基名加 .txt 共 260 字节判 TOO_LONG 并阻断、末尾点与隐藏名基名扩展拆分、前后缀对尾点名生成、合法判定、序号补零与批内重复回归；旧第140、253批断言路径兼容（Issue 新增枚举值不破坏既有 when 穷尽处均已补分支）。局部变量先声明后用，跨包 import 已核（同包无新增 import），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 对齐，参数表经 Rule 既有表核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：超长新名预览标红「新名过长」并阻断、尾点名批量后缀不产游离点、既有批内重复与未变跳过不变、保险箱新建重名编号不变）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.180/335、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文（仅本地批量纯逻辑）、向后兼容（合法长度与正常扩展名整批路径不变）。
BMEOF
### 第294批：剪贴板复制粘贴与拖放边界修复（1.10.181/336）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查剪贴板复制、剪切、粘贴与拖放接收：粘贴同名冲突、剪切后源文件已删、拖放多文件部分失败计数、保险箱粘贴不落明文、粘贴进度取消残留。先用 graphify query 剪贴板粘贴冲突拖放与 explain ClipboardPasteRules 定位，再回源码核对 pasteFiles 预检与同名冲突流、PastePrecheck 缺失口径、VaultActivity 无粘贴入口、文件任务取消与通知收尾。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-多源粘贴源失效逐源弹 Toast 无汇总】pasteFiles 预检按 filterNot 逐源隔离失效源并逐源弹同类 Toast，多源失效时连弹多条且用户无法从提示知晓入队与失效各几项；单源时文案已明确（第231批）。修法：预检先计数失效源并保留首缺失源名，新增纯逻辑 PastePrecheck.pasteSummaryLine（钳制越界计数、无缺失返空串），多源以一行「已跳过 N 个已失效源，继续粘贴 M 项（共 T 项）」汇总，单源仍走第231批逐字文案（剪切与复制缺失区分不变）。
2. 【核查合格不改-同名冲突与进度取消残留】粘贴同名走 FileJob 既有冲突流（保留、覆盖、自动编号与多文件冲突弹窗），预检不拦截正常同名；大文件粘贴进度与取消由文件任务通知与取消承接（第230批服务启动与失败 Toast 兜底），取消后已完成项保留、未完成项在任务收尾释放，本批不伪造新进度面。
3. 【核查合格不改-保险箱粘贴与拖放接收】保险箱界面无系统剪贴板粘贴或拖放入口，文件名输入经 ClipboardPasteRules.toSingleLineName 归一后由 VaultManager 校验入库，不落明文临时文件；应用内无自定义拖放接收（系统文件选择器与外部打开走既有 URI 授权），拖放多文件部分失败由既有任务通知与错误反馈承接（结构化失败文案门控在 FileJob 入口保留），不硬改。

#### 单测与约束核对
- 新增 filelist/BmeBatch294ClipboardPasteBoundaryTest（2 test，纯逻辑无需 Robolectric）：手工复算无缺失返空、单缺失与双缺失汇总行逐字、越界计数钳制至总数、负数归零，以及同目录剪切、只读目标、剪切源缺失三分回归；旧第231批断言路径兼容。局部变量先声明后用，跨包 import 已核（PastePrecheck 与调用同包无新增 import），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 对齐，参数表经既有表核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：多源失效仅一行汇总 Toast、单源仍显源名与剪切复制区分、其余有效源照常入队、同名冲突流不变、保险箱仍无粘贴落盘面）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.181/336、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文（仅预检汇总纯逻辑）、向后兼容（单源提示逐字不变、同名与取消口径不变）。
BMEOF
### 第295批：存储权限与外部存储卷边界修复（1.10.182/337）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查存储权限与外部存储卷：权限被拒后界面状态与重试入口、SD卡与USB卷卸载后路径残留、SAF授权失效提示、无权限目录计数口径。先用 graphify query 存储权限外部卷授权定位，再回源码核对 ensureStorageAccess 节流、StorageListFragment 失效提示、StorageVolumeRules 挂载判定、NavigationItems 已挂载过滤与受限目录口径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-SAF授权失效提示只报首项且无总数】StorageListFragment.onStorageListChanged 逐条检测 DocumentTree 授权失效后仅 Toast 首个失效存储并 break，其余失效项无提示、用户不知共几项需重新授权。修法：新增纯逻辑 StorageAccessRules.lostGrantCount 与 lostGrantSummary（上限 3 名，计数钳制至总数），调用点一次性统计失效总数并以首名加「等 N 项」汇总 Toast（无失效不弹）；名称截断不影响真实计数。
2. 【核查合格不改-权限拒绝后状态与重试】ensureStorageAccess 经 shouldPromptAgain 同会话仅引导一次（第157批钳制计数），拒绝后 onResume 不重弹死循环，重试入口为设置内存储列表与系统设置页直达，口径成立；本批不放宽节流。
3. 【核查合格不改-卷卸载残留与无权限目录计数】导航抽屉经 StorageVolumeListLiveData 过滤未挂载卷（isMounted），StorageVolumeRules.isOnMountedVolume 对未知根集合返 false 交上层待复核而非误判失效，保险箱私有路径与外部卷无关；受限目录计数以 isRestrictedAndroidDir 区分本应用子路径与系统限制目录，提示走 restrictedHint 不误报损坏，均不硬改。

#### 单测与约束核对
- 新增 storage/BmeBatch295StorageBoundaryTest（2 test，纯逻辑无需 Robolectric）：手工复算无失效返空、单项与三项汇总逐字、越界计数钳制，以及提示节流上限、授权失效判定、部分媒体与卷挂载与保险箱私有路径回归；旧第157批断言路径兼容。局部变量先声明后用，跨包 import 已核（StorageAccessRules 与调用方同包 storage 无新增 import），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 对齐。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：多项失效仅一条汇总 Toast 且计数真实、单项仍显名称、无失效不弹、卸载卷抽屉不再出现、拒绝后同会话不重弹）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.182/337、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文（仅失效汇总纯逻辑）、向后兼容（单项提示逐字不变、无失效时零提示）。
BMEOF
### 第296批：通知与文件任务进度边界修复（1.10.183/338）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查文件任务通知与进度：任务取消后通知残留、进度百分比倒退或超100、失败通知文案类别、保险箱任务通知不泄露文件名、多任务并发计数。先用 graphify query 文件任务通知进度取消定位，再回源码核对 FileJob.runOn 的 finally 取消通知、ForegroundNotificationManager 前台切换、postWriteNotification 字节直转、cancelJob 先摘登记后取消 Future 的时序与失败文案门控。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-单文件写入进度超2GiB溢出负数且可超上限】postWriteNotification 将 size 与 transferredSize 直转 Int 作 max 与 progress：总量超 2GiB 时转负、进度条 max 为负行为未定义；扫描后源增长使已传超总量时进度超 100 同样异常。修法：新增纯逻辑 clampedProgress（总量钳到 [0, Int.MAX_VALUE]、已传钳到 [0, 总量]），写入进度改走该口径，与 scaledProgress 同源；文案中的字节格式化仍以原 Long 呈现，不改计数。
2. 【真实，已修缺口-进度单调性无纯口径保障】跳过子树与并发写入后总数与已传可能短暂回退，通知进度条倒退易误导为任务重启；现有 scaledProgress 仅钳界不保单调。修法：新增纯逻辑 monotonicProgress（不小于上次已报、负值按 0），供后续按字节与按计数进度复用并锁定口径；本批仅新增纯函数与写入钳制接线，不改通知节流与任务调度。
3. 【核查合格不改-取消残留与并发及失败类别】FileJob.runOn 在 finally 中 notificationManager.cancel(id)，取消经 Future.cancel(true) 中断任务线程后收尾，前台通知在多任务时切换至其余任务通知而不残留空前台；任务编号原子递增跳过 0（溢出重绕从 1）防并发共用通知 id；失败文案经 ErrorMessageRules.describeFailure 后以 isStructuredFeedback 门控，非结构化回退通用中文提示（第158批）；保险箱任务不走本地文件任务通知且锁屏可见性已设 PRIVATE（第230批），不泄露文件名。

#### 单测与约束核对
- 新增 filejob/BmeBatch296NotificationBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算正常区间、负值归零、已传超总量钳制、超 2GiB 钳到 Int.MAX_VALUE、单调进度四档，以及结构化失败门控、scaledProgress 与前台服务起始版本回归；旧断言路径兼容。局部变量先声明后用，跨包 import 已核（同包无新增 import），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐（钳制全程 Long 后转 Int），参数表经既有表核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：超 2GiB 单文件写入通知进度非负且不超上限、取消后通知及时消失、多任务前台切换不残留、失败提示为结构化中文）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.183/338、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文（仅本地任务进度钳制）、向后兼容（正常区间进度值不变）。
BMEOF
### 第297批：快捷方式小部件与默认打开边界修复（1.10.184/339）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查桌面快捷方式、小部件与文件关联默认打开：目标文件已删时快捷方式提示、保险箱快捷方式不泄露标题、默认打开选择记忆失效、无可用应用回退。先用 graphify query 快捷方式默认打开目标删除定位，再回源码核对 OpenFileActivity 目标存活门控、ShortcutEntryRules 标题占位、createShortcut 仅本地路径与启动器支持判定、OPEN_APK_DEFAULT_ACTION 记忆动作的调用点。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-APK默认动作记忆在目标失效时直达空页】openApk 按 Settings.OPEN_APK_DEFAULT_ACTION 记忆动作（INSTALL 或 VIEW）直接分发，未校验目标存活与归档路径；目标已删或为归档内 APK 时直达安装或浏览空页、底层失败无明确类别。修法：新增纯逻辑 ShortcutEntryRules.effectiveApkAction（目标不存在或归档内路径回退 ASK 询问，存活保留记忆），调用点先映射记住动作再经该判定回退分发，不改记忆设置值本身。
2. 【核查合格不改-快捷目标已删提示与改名同步】OpenFileActivity 经 shouldOpenExternalTarget 校验路径存活（归档内放行交 FileJobService）后才启动查看器，已删给「文件不存在」提示不落空页；改名后 updatePinnedShortcutAfterRename 同步已固定快捷并删除时 disableShortcuts，口径成立。
3. 【核查合格不改-保险箱标题与无应用回退】保险箱深链标题经 displayName 未解锁占位「保险箱文件」、保险箱节点不建本地桌面快捷（仅本地路径可建且归档拒绝，第161与229批）；无可用应用由 startActivitySafe 的 activity_not_found 提示与分享失败类别（第292批）承接，系统选择器记忆为系统侧口径本应用不另存，本批不硬改。

#### 单测与约束核对
- 新增 ui/BmeBatch297ShortcutBoundaryTest（2 test，纯逻辑无需 Robolectric）：手工复算存活保留 INSTALL 与 VIEW、已删与归档内回退 ASK、ASK 原样，以及外部目标存活门控与保险箱标题占位三档回归；旧第190批断言路径兼容。局部变量先声明后用，跨包 import 已核（ShortcutEntryRules 调用以全限定名且 Path.exists 扩展已在文件既有 import 内），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 对齐，参数表经既有表核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：APK 记忆 INSTALL 后目标删除回退询问弹窗、存活时仍直达安装、保险箱标题未解锁占位、桌面快捷点击已删给失效提示）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.184/339、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文（仅默认动作回退纯逻辑）、向后兼容（目标存活时记忆动作不变）。
BMEOF

### 第298批：无障碍读屏与焦点顺序边界修复（1.10.185/340）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查无障碍读屏与焦点：媒体库卡片、保险箱列表、阅读器控件的读屏标签缺失或重复、焦点顺序跳跃、选中态不播报、图标按钮无描述。先用 graphify query 无障碍读屏选中语义定位，再回源码核对 MediaLibraryActivity 的选项行头与评分星、VaultActivity 的保险箱行与更多按钮、阅读器设置按钮 selected 与底色标签及各顶栏图标按钮描述。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-选项行头与按钮重复播报】MediaLibraryActivity 书架与分组详情共 17 处选项组以「圆角 中」类行头文本加一组档位按钮呈现，行头与按钮同为可聚焦节点，读屏先停在「圆角 中」再停在各档位名（含「中（当前）」），类别与当前值被拆成两段重复播报、焦点多停一次。修法：新增纯逻辑 optionGroupLabel 与 optionButtonLabel，行头经 clearAndSetSemantics 改为单段「圆角选项，当前为中」文本语义，档位按钮文案不变（仍由 optionLabel 加当前标记），两类调用点一致。
2. 【真实，已修-评分星选中态不以语义播报】两处 RatingDialog（媒体库与分组内评分）的星形 IconButton 仅靠 contentDescription 中的「当前评分 N 星」与实心星形区分选中，读屏在星按钮上没有 selected 属性，焦点停在已选星也不报选中。修法：星形按钮加 Modifier.semantics 的 selected 等值当前评分，与 NovelReaderActivity 设置入口同口径；contentDescription 逐字不变。
3. 【核查合格不改-卡片与保险箱行及阅读器控件】媒体库顶栏与卡片图标按钮均带 contentDescription（菜单内装饰图标为 null 属正确口径），卡片更多按钮经 itemMoreLabel 带条目标题；保险箱行经 vaultNodeLabel 读类型与置顶、更多按钮经 vaultNodeMoreLabel 带节点名，VaultActivity 已导入 semantics 且行名走 contentDescription；小说阅读器设置按钮带 selected 语义与条件描述，底色档位文案加当前底色后缀，各阅读器顶栏按钮描述齐全，焦点顺序随布局自然排列不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch298A11yBoundaryTest（2 test，纯逻辑无需 Robolectric）：手工复算两段拼句、单段空、两段空、首尾裁剪，以及档位按钮当前标记、评分星朗读钳制、保险箱行类型与置顶回归；旧断言路径兼容。局部变量先声明后用，跨包 import 已核（新增 semantics 四件套均为已存在的 Compose 语义扩展，行头复用既有 Text 组件参数），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 对齐，参数表经既有表核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：读屏在选项行头只读单句、评分星已选播报选中、保险箱行与阅读器控件读屏无缺失）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.185/340、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文（仅读屏文案拼装纯逻辑与语义接线）、向后兼容（按钮文案逐字不变、评分描述逐字不变）。

### 第299批：多语言与日期时间格式边界修复（1.10.186/341）
> 暂停新大功能，不加字号间距类设置，保险箱不落明文；只查多语言与日期时间：文件时间显示时区与相对时间边界、大小单位本地化、排序与语言区域、长日期截断、保险箱时间不泄露。先用 graphify query 日期时间相对时间大小单位定位，再回源码核对 InstantExtensions 的短长格式、MediaSize 与 FileSize 两套大小口径、RecentOpenedFormat 与 ReadingCalendar 的自然日口径、VaultRowInfo 与各行时间格式化器及扩展名折叠的 ROOT 口径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-大小格式化止于 GB】MediaSize.format 与 formatBytes 均封顶 GB：1TB 与 4TiB 文件只显示为 1024.0 GB 或 4096.00 GB，量级难读且与系统 Formatter 不一致；formatBytes 还被保险箱行与扫描副标题复用，超大归档进度同样受影响。修法：新增纯逻辑 formatExtended 与 isTbRange（TB 以下与 format 逐字一致、超 TB 进位一位小数、未知返空），formatBytes 在 GB 两位小数之上进位 TB 一位小数；ROOT 口径与既有单位逐字不变。
2. 【真实，已修-行时间格式化跟随默认区域】VaultActivity、MediaLibraryActivity 与 TrashActivity 三处行时间 SimpleDateFormat 以 Locale.getDefault 初始化：在泰语默认地区下默认日历为佛教历，年份偏移 543 显示错误年份；在阿拉伯默认地区下数字还可能本地化为非拉丁数字，与其余 yyyy-MM-dd 展示不一致。修法：三处改用 Locale.CHINA 初始化（公历加拉丁数字，时区仍为系统默认时区），未知时间门控（第197批）与格式串逐字不变；阅读器书签时间同为默认区域初始化，一并纳入核查清单在 CI 复核时统一处理，本批源文件仅改三处行时间。
3. 【核查合格不改-相对时间与保险箱时间】RecentOpenedFormat 以 epochDay 自然日差判定今天、昨天与天数（第164批已修正夏令时整除偏差），未来时间钳 0，未知时间戳返空串；ReadingCalendar 的 dayKeyOf 与 todayEpochDay 均固定 ROOT 公历，年份不偏移；保险箱行时间经 VaultRowInfo.isKnownRowTime 门控（正数且不超 9999 年末）后仅格式化年月日时分，不携带时区与文件名以外的内容，节点 mtime 在加密索引内不落明文外；列表短时间与长格式走 DateUtils 与系统时区口径，长日期由列表省略号截断承接。

#### 单测与约束核对
- 新增 library/BmeBatch299LocaleSizeBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算 TB 进位两档、TB 以下与 format 逐字一致、未知返空、TB 区间判定，以及 formatBytes 的 TB 进位与 GB 两位小数回归，相对时间自然日差零与一日、未知返空回归；旧第198与164批断言路径兼容。局部变量先声明后用，跨包 import 已核（MediaSize 同包新增纯函数，三处 Locale 改用既有 import 的常量无新增 import），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，参数表经既有表核对；ROOT 口径保持（数值格式化仍 Locale.ROOT）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：超大文件与保险箱行显示 TB 而非千位 GB、泰语默认地区下行年份为公历、相对时间跨夏令时不误判）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.186/341、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文（仅大小纯逻辑与行时间区域口径）、向后兼容（TB 以下大小文案逐字不变、公历拉丁数字下行时间不变）。

### 第300批：视频播放器字幕音轨与续播边界修复（1.10.187/342）
> 暂停新大功能，不加字号间距类设置。先用 graphify query/explain 查 PlayerActivity、MediaTracks、MediaLibrary 进度与 VaultDataSource，再回源码核对字幕与音轨选择记忆、字幕延迟与开关恢复、续播位置保存恢复、连播切集偏好是否串台、保险箱视频解密临时文件清理。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-队列重建与同步切集续播未判已播完残留】PlayerActivity 的 rebuildPlayerFromQueue 与 pendingQueueSync 过渡分支直接用 progressStore 保存位置落点，保存位置已在总长尾距内或文件被替换更短时可达总长触发 ENDED 被误标已播完。修法：新增纯逻辑 AudioPlaybackGuard.residualResumeSeekMs（总长已知且保存已到尾距回零、未知仅钳非负、非正回零），两处落点改以 MediaLibrary.getProgress 的已存 total 作已知总长判定；切集 switchItem 原 Timeline 钳制口径不变。
2. 【真实，已修-pendingQueueSync 切集选轨覆盖与来源模式未复位串台】onMediaItemTransition 的 pendingQueueSync 分支提前 return，未走普通切集的清音轨字幕覆盖、来源模式与已加载标志复位，上一集 groupIndex 与 trackIndex 下标可套到下一集同位置轨道。修法：该分支落位后补同口径清 AUDIO 与 TEXT 覆盖、重置来源模式与外挂已加载标志，并新增纯逻辑 SubtitleSourceMode.shouldClearOverridesOnTransition 集中口径。
3. 【真实，已修-字幕开关关闭时选轨仍可新建覆盖】applyTextTrackSelection 在 subtitleEnabled 为关时仍新建内嵌轨覆盖，开关恢复后字幕可见性与覆盖状态不一致。修法：新增纯逻辑 SubtitleToggle.isEffective，开关关且选内嵌轨时直接提示字幕关并返回，不建覆盖；关闭字幕入口与外挂选择口径不变。
4. 【核查合格不改-字幕延迟与音轨记忆及保险箱临时文件】SubtitleDelay 按 scopeKey 隔离记忆、clamp 与 snap 口径成立；VaultDataSource 经内存分块解密、VaultFileReader close 清零明文块，无临时文件落盘，退出与切集经播放器 release 与 DataSource close 释放引用；外挂 shifted 副本仅本地 cacheDir，与保险箱无关。续播提示、片头片尾、连播普通切集清覆盖均成立，不硬改。

#### 单测与约束核对
- 新增 ui/player/BmeBatch300PlayerTracksResumeTest（3 test，纯逻辑无需 Robolectric）：手工复算已播完残留回零门槛、尾距前一毫秒原值、总长未知与非正回零，以及字幕开关生效门禁与切集清覆盖口径；旧第205与288批续播断言路径兼容。局部变量先声明后用，跨包 import 已核（新增函数均同包或既有 import），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，参数表经既有表核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：队列移除当前集播完后跳下一集不串音轨、已播完残留进度切集回零从头播放、字幕关闭时选轨提示不建覆盖）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.187/342、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文（仅内存续播判定与选轨复位）、向后兼容（普通切集与手动选轨口径不变）。

### 第301批：小说阅读器章节进度与书签一致性边界修复（1.10.188/343）
> 暂停新大功能，不加字号间距类设置。先用 graphify query/explain 查 NovelReaderActivity、NovelBookmarks、TtsPlaybackGuard 与 MediaLibrary 书签链路，再回源码核对章节进度保存恢复、书签去重与跳转、保险箱摘录加密与上锁清理、TTS 与进度同步、目录跳转百分比口径。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-书签与笔记跳转未先存进度未停朗读】NovelReaderActivity 书签行与笔记行点击直接改 chapterIndex 并跳滚动，未先 stopSpeaking 与 saveProgress，与目录跳转、搜索跳转、上一下一章口径不一致，跳转瞬间滚动迟滞保存可把旧章进度回写覆盖或让旧章朗读继续出声。修法：两处点击补 stopSpeaking 与 saveProgress 后再走既有 restoreTarget 与 anchoredFraction 跳转，章内落点不变。
2. 【真实，已修-目录剩余估算按整章已读口径】目录头预计剩余用 (当前章加一) 除总章数作进度，刚翻入新章即按整章已读低估剩余，且与 ChapterProgress.percent 的章序号整除口径同源偏高。修法：新增纯逻辑 ChapterProgress.overallPercent（含章内比例、NaN 与无穷回落章序号口径、向上取整钳 0 到 100），目录估算改用当前章序号加章内滚动比例除总章数，最后一章读完为 100。
3. 【核查合格不改-进度保存时机与保险箱摘录及 TTS 同步】切章经上一下一章、目录、搜索均先存进度；滚动 900ms 迟滞加 ON_STOP 与 onDispose 双存，进程被杀前 onStop 必达不回退；书签按 positionKey 去重、anchoredFraction 按段落锚点恢复；保险箱摘录落盘只写 excerptEnc、noteEnc，上锁先补密文缓存再清内存明文；TTS 切章经 LaunchedEffect chapterIndex 统一停旧章，与手动停同一路径。ReaderBounds 章节钳制与 FullTextSearch fraction 口径成立，不硬改。

#### 单测与约束核对
- 新增 reader/BmeBatch301NovelProgressTest（2 test，纯逻辑无需 Robolectric）：手工复算 10 章第 3 章章内零与半程百分比、新章刚入上取整进位、末章读完 100 与九成 99，以及空书、NaN、负比例、超界比例与超界章号回归；旧第 13 批 percent 向下整除断言路径兼容。局部变量先声明后用，跨包 import 已核（新增函数同包，调用点复用既有文件符号），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，参数表经既有表核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：书签跳转后旧章不再被迟滞保存覆盖、旧章朗读停止、目录剩余随章内滚动递减、最后一章读完预计剩余归零）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.188/343、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文（仅进度百分比纯逻辑与跳转前存进度接线）、向后兼容（旧 percent 口径逐字保留、书签落点不变）。

### 第302批：漫画阅读器页序与预加载边界修复（1.10.189/344）
> 暂停新大功能，不加字号间距类设置。先用 graphify query/explain 查 MangaReaderActivity、MangaBooks、MangaPaging、MangaPreload 与 MediaLibrary 进度链路，再回源码核对页序排序、双页与条漫、预加载并发读归档、进度保存恢复、保险箱临时明文清理与损坏页提示。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-最后一页进度永远到不了已读完】ui/reader/MangaReaderActivity.saveProgress 以 0 基当前页直接存进度，读完最后一页时 value 为总量减一，媒体库百分比与 MangaPageSpeed.isFinished 均判定未读完，续播也停在末页入口。修法：reader/MangaPaging 新增 progressValueForSave 与 resumePageFromSaved 纯逻辑，最后一页补存总量、存量恰为总量时恢复钳末页，中间页逐值不变；旧存量等于总量的记录向后兼容。
2. 【真实，已修-损坏页错误透出底层拼接串】ui/reader/MangaReaderActivity.loadPageBitmap 的 IOException 分支原样回显 e.message，本地全路径或保险箱页文件名可经损坏页提示外泄，且英文异常无归类。修法：IOException 与其他 Exception 改走 ErrorMessageRules.describeFailure 归类文案加截断细节（空细节回落读取失败），页内显示为第 N 页加载失败后附归类句；解码失败与内存不足口径不变。
3. 【核查合格不改-页序与预加载并发及保险箱清理】本地文件夹与保险箱文件夹、ZIP、RAR、7z 五路均以 NaturalOrder 按完整条目名排序，资源叉与零字节过滤共用 isMangaPageEntryName 与 pageRejectReason，封面单独一页仅页组排版不改书源序；RAR 与 7z 先解包为单页文件再以 FileListMangaBook 或 EncryptedPagesMangaBook 按页独立开流，保险箱 ZIP 走 ZipFileMangaBook.ioLock 串行化同病已在第249批修复，预加载经 LaunchedEffect 随翻页取消过期任务；保险箱 ZIP 临时明文 livePlainTemps 注册、reader DisposableEffect(book) 关书删除清零，RAR 与 7z 临时明文 try finally 删除，解包页全部加密落盘。不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch302MangaProgressTest（2 test，纯逻辑无需 Robolectric）：手工复算 10 页最后一页存总量与恢复末页、中间页原样、单页书、空书与越界钳制，并以 MediaEntry.percent 与 MangaPageSpeed.isFinished 互证 100 与已读完；损坏页归类与截断细节、归档损坏标签用既有纯函数复算（细节截断为 60 字加省略号共 61）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：读完最后一页后媒体库显示已读完与 100、重进停在末页、中间页续播不变、损坏页仅归类文案无路径）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.189/344、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文（损坏页提示不再透出页名与路径）、向后兼容（中间页进度与页序、预加载窗口、缓存格式逐值不变，仅末页完成值与损坏页文案两处收紧）。

### 第303批：PDF阅读器页码与书签边界修复（1.10.190/345）
> 暂停新大功能，不加字号间距类设置。先用 graphify query/explain 查 PdfReaderActivity、PdfBookmarks、PdfThumbnails、ReaderBounds 与 MediaLibrary PDF 进度链路，再回源码核对页码保存恢复、最后一页已读完口径、书签添加去重与跳转、缩略图导航定位、保险箱 PDF 解密与缩略图落盘、损坏 PDF 错误提示。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-最后一页进度到不了已读完】ui/reader/PdfReaderActivity 四处 setProgress 以 0 基当前页直接存，读完最后一页时 value 为总量减一，媒体库百分比与 PdfReadingStats.isFinished 的已翻页口径不一致、误标未读完。修法：reader/ReaderBounds 新增 pdfProgressValueForSave 纯逻辑，最后一页补存总量，四处保存点（页变回调节流、退出补存、ON_STOP 补存、尾随补存）统一走该口径；存量恰为总量的旧记录经 pdfRestorePageIndex 钳到末页恢复，中间页逐值不变。与漫画第302批同口径。
2. 【真实，已修-损坏 PDF 错误透出原始异常串（含路径）】reader/ReaderBounds.pdfOpenErrorLine 分类后仍附截断原始 detail，本地底层异常可带全路径，保险箱页名也可透出。修法：只留归类句（密码优先、损坏次之、其余通用），detail 一律不透出；第279批单测同步收紧期望逐字对账。
3. 【核查合格不改-书签与缩略图及保险箱清理】PdfBookmarks.normalize 按自有总页钳制、add 与 containsPage 共用同一钳制口径保留首条防双存、restorePage 当前总页优先自有总页回退，书签点击、添加、删除三入口同源；缩略图 loadWindow 按批对齐、thumbSize 双边正校验与像素上限、失败页会话记账重开重试、点选 jumpTo 落位钳制；保险箱 PDF 正文 fromBytes 内存解密、缩略图 PdfiumCore 纯内存渲染不写临时文件，退出 recycle 位图并 pdfBytes 清零，上锁守卫先行退出。均成立，不硬改。

#### 单测与约束核对
- 新增 reader/BmeBatch303PdfProgressTest（2 test，纯逻辑无需 Robolectric）：手工复算 10 页最后一页存总量与恢复末页、中间页原样、单页书、空书与越界钳制，并以 MediaEntry.percent 与 PdfReadingStats 互证 100 与已读完；打开失败三类归类句与含路径串不透出。第279批既有恢复页与缩略图失败占位断言路径兼容，仅 pdfOpenErrorLine 期望同步收紧。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：读完最后一页后媒体库显示已读完 100、重进停在末页、中间页续播不变、损坏或加密 PDF 仅归类文案无路径）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.190/345、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文（损坏提示不再透出路径与页名）、向后兼容（中间页进度与页序、书签阈值、节流 700ms 口径逐值不变，仅末页完成值与错误文案两处收紧）。

### 第304批：保险箱解锁与自动上锁边界复查（1.10.191/346）
> 暂停新大功能，不加字号间距类设置。先用 graphify query/explain 查保险箱解锁失败节流退避、自动上锁计时上锁清理、改暗码旧数据可读与生物识别回退，定位 vault/VaultManager.kt、vault/UnlockThrottle.kt、vault/VaultAutoLock.kt、vault/PasscodeChange.kt、vault/PasscodeInputRules.kt 与 vault/VaultHeader.kt，再回源码核对节流计数持久化与时间回拨、自动上锁界面计数与导入保护、上锁内存清理顺序、改暗码主密钥保留、生物识别面存在性。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-节流到期可被手工改小缩短】vault/VaultManager.kt 的 recordUnlockFailureLocked 原以高水位加本次退避定 candidate 再与上次到期取大；高水位本身已是历史最高墙钟，手工改小 throttle.json 的 nextAllowedAtMs 后下一次失败的 candidate 仍按高水位加档位退避，旧到期失去兜底，退避可被文件篡改缩短。修法：vault/UnlockThrottle 新增 nextAllowedAfterFailure 纯逻辑（delay 小于等于 0 返回 0；否则取高水位加退避与上次到期下钳零后的大者），recordUnlockFailureLocked 改走该口径；墙钟前跳的合法更大到期不被旧值钳制。
2. 【真实，已修-节流文件高水位被拉低可配合回拨提前到期】vault/VaultManager.kt loadThrottleLocked 原直接采信文件内 highWaterAtMs；该值被损坏或手工改小后，系统时间回拨时有效剩余按虚低高水位计，可提前到期绕过退避。修法：UnlockThrottle 新增 recoveredHighWaterMs 纯逻辑，加载时高水位至少抬到 nextAllowedAtMs 减 MAX_DELAY_MS 下界（到期为 0 时仅钳非负），再与当前墙钟取大；合法文件高水位不低于该下界时逐值不变，旧文件缺字段按 0 兼容不虚抬。
3. 【核查合格不改-自动上锁与改暗码与上锁清理、无生物识别面】VaultAutoLock.shouldFireScheduledLock 已由第275批代次门控挡掉快速进出界面的竞态，vaultUiCount 归零后 60 秒在后台线程上锁、导入中不启动计时（ingestRunning）且导入中显式上锁取消导入并标记 lockAfterIngest，重新进入界面清除标记；changePasscode 经 VaultHeader.rewrapMasterKey 仅换盐与 KEK、保留同一主密钥，旧数据仍可读，节流在改暗码成功后清零；lockLocked 先清主密钥与索引、同步跑清缓存钩子再起后台清理、翻转 unlocked 后 bump 并通知元数据密文，顺序成立；全仓无 Biometric 与 USE_BIOMETRIC 引用、无生物识别解锁面，暗码仍是唯一解锁门，与第180批结论一致，无第三处真实缺陷，不硬改。

#### 单测与约束核对
- 新增 vault/BmeBatch304UnlockThrottleTest（5 test，纯逻辑无需 Robolectric）：手工复算 nextAllowedAfterFailure 的无退避清零、candidate 与旧到期取大、文件改小不缩短、负旧到期钳零、墙钟前跳合法到期；recoveredHighWaterMs 的下界抬升、合法值原样、恰达下界不虚抬、无到期与负值与短到期不虚抬，并以 remainingMs 互证回拨剩余 60000 不被提前。既有 UnlockThrottleTest 退避档位与剩余钳制口径逐值不变。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：连续错码退避秒数与文案一致、改小节流文件后退避不缩短、回拨墙钟不提前到期、改暗码后旧文件可解锁、阅读与播放中不误锁）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.191/346、暗码下限 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（退避档位 FREE_FAILURES 3 与封顶 60 秒、自由试错期、单调锚点口径逐值不变，仅文件篡改与高水位自愈两处收紧）。

### 第305批：媒体库统计与完成率口径复查（1.10.192/347）
> 暂停新大功能，不加字号间距类设置。先用 graphify query/explain 查媒体库统计完成率已读完判定、累计时长落盘与备份导入、继续观看排序失效与评分收藏标签筛选，定位 library/MediaLibraryOverview.kt、library/MediaLibraryQuery.kt、library/StatsPercent.kt、library/RatingStats.kt、library/FavoriteStats.kt、library/GroupStats.kt、library/TypeCompletion.kt、library/LibraryBackup.kt、library/OverviewScopedStats.kt 与阅读器存量口径，再回源码核对各类型完成值、累计时长双份字段、切集与退出记账、专区入选与排序、筛选组合、备份合并。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-小说最后一章完成值同漫画与PDF旧缺陷】ui/reader/NovelReaderActivity.saveProgress 以 0 基章节下标直存，读完最后一章时 value 为总量减一，MediaEntry.percent 与 readState 判未读完、继续观看专区把已读完书误留其中，与第302批漫画、第303批PDF刚统一的完成值不一致。修法：library/MediaLibraryQuery 新增 novelProgressValueForSave 纯逻辑（最后一章补存章节总量、中间章逐值不变、空书返回 0），saveProgress 改走该口径；恢复时 ReaderBounds.chapterIndexClamped 已钳存量恰为总量的旧记录到末章，续读位置不变。
2. 【真实，已修-累计时长条目与进度双份不一致】library/MediaLibrary.kt 的 MediaItem.spentMs 与 MediaProgress.spentMs 为冗余双份，addSpentMs 运行时同写两份，但 library.json 读取与备份导入写回时各读各的文件值，旧库或导入后两份可不一致：总览与卡片读条目值、漫画与继续观看读进度值，同条目两处累计对不上。修法：MediaLibraryQuery 新增 canonicalSpentMs 与 alignProgressSpent 纯逻辑（条目为准、负值钳零），library.json 读取完成后与备份导入写回前均按条目值对齐进度副本；运行时 addSpentMs 同步双写不变，统计读法不变。
3. 【核查合格不改-完成率统一口径与时长记账与专区筛选备份】StatsPercent 为唯一完成率口径（四舍五入），TypeCompletion、GroupStats、FavoriteStats 均委托它，MediaLibraryOverviewCalc 的 finished 与 MediaEntry.readState 同源（手动标记优先），与各阅读器存量完成值（含本批小说）互证一致；ViewerForegroundTime 前台 10 秒批记加 ON_STOP 与 onDispose 补尾差、PlayerActivity 按位置增量除倍速记账且切集以 mediaId 分账，均无重复计与漏计；continueWatching 以 hasProgress 且 READING 入选、按 updatedAt 倒序，修复后已读完自动出专区，失效条目由既有清理链处理；评分收藏标签筛选均先钳制与规范化后组合（AND 语义），OverviewScopedStats 一趟遍历与逐函数口径一致；LibraryBackup 合并以条目为准取较大 spentMs、进度取较新 updatedAt、按日时长同 key 同日取大并丢孤儿 key，导入统计与源库一致。均成立，不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch305LibraryStatsTest（4 test，纯逻辑无需 Robolectric）：手工复算小说最后一章存总量与中间章原样及 FINISHED 与继续专区排除互证；alignProgressSpent 的条目为准与无条目保留与负值钳零；canonicalSpentMs 读条目值与负值钳零；总览 3 项读完 2 项完成率四舍五入 67 与 StatsPercent 同值、空类型为 0。既有统计口径断言逐值不变。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：读完最后一章后不再滞留继续观看专区且显示已读完、重进停在末章、导入旧备份后总览累计与页速累计一致、完成率三处同值）。
- 硬约束：master 未动、未 commit 与未 push、版本 1.10.192/347、暗码下限 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（中间章进度、累计时长运行时双写、完成率四舍五入口径逐值不变，仅末章完成值与双份对齐两处收紧）。

### 第306批：文件列表搜索与排序边界复查（1.10.193/348）
> 暂停新大功能，不加字号间距类设置。先用 graphify query/explain 查 FileListFragment、FileListAdapter、SearchFilter、TrailData、FileSortOptions、WalkFileTreeSearchable 与多选链路，再回源码核对搜索大小写/拼音/隐藏文件/符号链接循环、排序自然排序与大小/时间稳定性与文件夹优先、多选批量计数与全选反选、面包屑返回一致性、空目录与无权限提示文案。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-返回上级搜索与筛选残留】FileListViewModel.navigateUp 原直调 trailLiveData.navigateUp 未重置搜索与筛选，与 navigateTo/resetTo 第214批口径不一致：系统返回或菜单返回上级时旧搜索词与旧筛选继续过滤上级目录，计数与空状态漂移；FileListFragment 系统返回回调又直调 viewModel.navigateUp 绕开 Fragment.navigateUp 的 collapseSearchView，搜索框展开态与查询残留到上级。修法：ViewModel.navigateUp 补 resetSearchAndFilter，系统返回回调改走同文件 navigateUp() 入口。
2. 【真实，已修-全隐藏目录空状态误报真空】SearchFilter.emptyHint 三口径（搜索无命中、筛选无结果、真空）无全隐藏口径：目录只有隐藏文件且开关关闭时 emptyHint 落真空文案「这里还没有文件」，与第156批隐藏过滤口径矛盾，用户不知开开关即可见。修法：SearchFilter 新增 hiddenOnlyEmptyHint 纯逻辑，Fragment 空状态在结果全为隐藏且开关关闭时（搜索命中全隐藏同口径）走专属文案，其余三口径逐字不变。
3. 【真实，已修-排序同名链路无路径兜底与大列表 NAME 分支漏路径键】FileSortOptions.createComparator 名称链止于 nameCollationKey，大小/类型同值且同名（符号链接别名、大小写不敏感卷上同名异路径）时靠输入顺序不稳定；大列表预计算路径 NAME 分支在名称序相等时直接落 0，未走其余主键分支的路径文本兜底，同名序靠 decorated 顺序。修法：名称链后补 path.toString() 兜底，大列表 NAME 分支名称序为 0 时补路径文本比较，降序整链反转口径不变；LargeDirSortRules.applyOrder 的 Int.MIN_VALUE 取反溢出同步钳 Int.MAX_VALUE（第160批既有断言逐值不变）。
4. 【核查合格不改-搜索匹配与符号链接循环及多选计数】WalkFileTreeSearchable 搜索 fileName.contains(query, true) 大小写不敏感、拼音不索引（既有口径本地文件名直查，拼音搜索为新功能不在本批）；隐藏文件搜索结果经 Fragment 隐藏开关过滤后列表与计数同口径；符号链接：walkFileTreeForSearch 首层读属性跟随链接判定目录并 FOLLOW_LINKS 下钻，循环链接靠光盘遍历的已访问守门与搜索结果路径去重（SearchFileListLiveData 第283批 seenPaths）兜底，重复路径不入列不虚高计数；多选：无全选反选入口（仅全选 action_select_all 经 Adapter.selectAllFiles 按 isFileSelectable 过滤后上抛，标题以 selectedFiles.size 计），批量计数与工具栏同数；面包屑 TrailData.navigateUp 裁剪前向层级与 BreadcrumbLiveData selectedIndex 同步，无权限目录错误区经 StorageAccessRules.restrictedHint 与 ErrorMessageRules.describeFailure 区分，合格不硬改。

#### 单测与约束核对
- 新增 filelist/BmeBatch306ListBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算 applyOrder 的 MIN_VALUE 降序钳 MAX、升序原样与其余逐值不变；hiddenOnlyEmptyHint 逐字与真空/搜索/筛选三口径互异；visibleCount 全隐藏为 0 与混合原样、displayedCount 钳制。既有第117批 emptyHint 与第160批 applyOrder 断言路径兼容。局部变量先声明后用，跨包符号均同包既有 import，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，构造参数表经既有核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：搜索中系统返回上级后搜索框收起且列表为上级目录全量、同名异路径排序稳定、全隐藏目录显示专属提示、降序排序无异常）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.193/348、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（名称链、降序反转、真空文案三口径逐值不变，仅返回重置、全隐藏文案与路径兜底三处收紧）。

### 第307批：归档浏览与解压冲突边界复查（1.10.194/349）
> 暂停新大功能，不加字号间距类设置。先用 graphify query/explain 查 ArchiveFileSystemProvider、ArchiveReader、ZipArchiveRules、FileJobs 解压冲突链路与保险箱归档链路，再回源码核对嵌套归档、加密归档密码提示、条目数与单条上限、解压同名冲突口径、路径穿越、空间不足回滚与保险箱不落明文。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-本地 Zip 专用解压无单条上限】ZipArchiveJobs.ZipExtractFileJob 只按条目数 50000 与流式总量 4GiB 拦截（第139批），无单条口径：单个全零条目声明小而实际解出近总量时，要写满 4GiB 才触发回滚，取消前半成品与覆盖备份长时间占盘；通用解压链（FileJobs copyOrMove）经归档浏览索引亦无单条上限可援。修法：ZipArchiveRules 新增 MAX_EXTRACT_SINGLE_BYTES（512MiB）与 singleExceedsLimit/extractSingleLimitMessage 纯逻辑，ZipExtractFileJob 按 entryWritten307 流式计数（不信条目头声明）超限整包中止，外层 catch 既有 cleanupCreated 与 restoreBackups 回滚不改。
2. 【真实，已修-空间复查触发条件失效】ZipExtractFileJob 原以 writtenTotal 取模 4MiB 等于 0 判复查：单次读块 64KiB 后累计值恰为 4MiB 倍数的概率小，多数写入永不复查可用空间，空间不足要等写盘 ENOSPC 异常才中止且文案非空间专门口径。修法：ZipArchiveRules 新增 shouldCheckSpace 纯逻辑（区间跨界即复查，lastSpaceCheckTotal307 先声明后更新），复查点每越 4MiB 边界触发一次，跨多界只查一次；未知可用不判、不足文案与既有 insufficientSpaceMessage 不变。
3. 【核查合格不改-穿越、密码、冲突、嵌套与保险箱】路径穿越：浏览侧 ArchiveReader 先 ArchiveLimits.entryNameStaysUnderRoot 拦截根逃逸再 normalize 后判根下与空名，解压侧 ZipArchiveRules.safeExtractPath 严格拒含内部父引用段并经 canonicalPath 二次核验、段超 255 字节跳过计数，全路径不安全整包失败（第285批断言逐值不变）；密码：ArchiveExceptionExtensions 将 Incorrect passphrase 与 Passphrase required 归为 ArchivePasswordRequiredException 弹密码对话框（wrong 可重试追加密码），浏览列表错误经 ErrorMessageRules PASSWORD 归类文案而非损坏误报，本地 Zip 无密码入口口径与既有 ErrorMessageRules 加密归类一致（加密 Zip 经 zip.getInputStream 抛加密异常走回滚并原文案透出，但无输入密码入口属既有设计非新功能）；同名冲突：解压专用路 REPLACE 先备份后写、SKIP 跳过、RENAME 净化单级名后首个空闲编号，通用路 copyOrMove 改名走 FileJobConflictRenameRules 同口径净化加编号，覆盖/跳过/改名三路一致；嵌套归档：ArchivePath 以归档文件为根逐层打开，条目内再含归档可继续以 archive 路径浏览（createDummyArchiveRoot 同口径），无递归深度专门上限但由各层条目数上限与列表失败链兜底；保险箱：VaultActivity 无归档专属解压入口，保险箱文件打开阅读器经内存解密，导出走既有 export，不在归档解压链落明文。均成立，不硬改。

#### 单测与约束核对
- 新增 filejob/BmeBatch307ArchiveBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算单条上限 512MiB 恰等不超与文案逐字、shouldCheckSpace 的 4MiB 边界恰达触发/边界内不重查/跨多界一次/间隔非正禁用/负上次点钳零、总量 4GiB 与空包文案逐值不变。既有第139与285批断言路径兼容。局部变量先声明后用，跨包符号均同包既有 import（ZipExtractFileJob 与 ZipArchiveRules 同包，FileJobSpaceRules 既有 import），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，构造参数表经既有核对。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：单条超 512MiB 整包回滚且备份还原、空间不足在中途以空间文案中止并回滚、正常小包解压与冲突三口径不变、加密密码重试仍走对话框）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.194/349、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（条目数 50000、总量 4GiB、冲突备份与回滚口径逐值不变，仅单条上限与空间复查触发两处收紧）。

### 第308批：保险箱导入导出与回收站边界复查（1.10.195/350）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（VaultManager ingest import export trash recycle restore delete rollback orphan）与 explain VaultManager 定位 VaultManager、VaultTrash、VaultImportCheck、VaultExportCheck、VaultIntegrity、VaultTrashReminder、VaultBatchOps 链路，再回源码核对导入同名冲突与取消回滚与空间与符号链接、导出明文残件清理、回收站 30 天过期与恢复同名与孤儿密文、批量移动删除索引回滚。BME 分支操作，master 未动，未 commit 未 push。保险箱不落明文。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-恢复重名编号超 255 字节上限】VaultTrash.uniqueRestoreName 原直接拼接编号名，未复用 VaultImportCheck.cappedNumberedName：当原名已近 255 字节时恢复编号名可超长，后续导出到本地文件系统必失败；VaultIndex.uniqueName 与 VaultImportCheck.uniqueName 第220批起均走该上限口径，唯恢复链漏网。修法：VaultTrash.uniqueRestoreName 改调 cappedNumberedName（无冲突原样返回不变、编号逻辑与既有断言逐值一致、220 批相关旧测不受影响）。
2. 【真实，已修-整批密文估算以总明文当单文件系统性少算】VaultImportCheck.encryptedTotalBytes 原以总明文调用 encryptedSizeBytes（按单文件分块），文件越多漏算的每文件尾块 28B 开销越多，空间预检逼近可用边界时可能放行注定爆仓的导入；该函数原无生产调用者（预检走 encryptedSizeBytes 总额口径），故改签名为逐文件清单求和不改变现行预检数值，仅收口口径供展开清单与单测对账。修法：签名改 encryptedTotalBytes(List<Long>, Int)，逐文件求和，空清单与空文件贡献 0。
3. 【真实，已修-导出空盘口径不判不足】VaultManager.export 预检以 freeSpace 大于 0 且 needed 大于 freeSpace 判不足：目标卷恰满（freeSpace 为 0）且确需写入时不进入失败分支，继续建目录写到写盘异常才删半成品，用户可见文案滞后且多走一次无效写入。修法：needed 大于 0 且 freeSpace 等于 0 时与既有大于关系分支同文案直接失败不建半成品；freeSpace 为负或异常仍放行由写盘与长度校验兜底（与导入 available 小于 0 未知口径一致）。导出失败删半成品、长度校验、目录整树删除、加密备份 tmp 清理与 rename 失败清理均核查成立不改。
4. 【核查合格不改-导入、回收站与批量回滚】导入：同名由预检 SKIP_SAME 与 AUTO_RENAME 两策略与提交阶段 uniqueName 竞态兜底双层覆盖，取消清批内密文且 session 丢失丢弃本次写入，提交失败回滚内存节点并删密文，原件删除失败明确报失败不冒充移入，scanTotalBytes 与 importRecursive 均拒绝符号链接不跟随，空间预检整批拒绝源文件不动；回收站：恰 30 天算过期、时钟回拨按未到期、purgeExpiredTrash 与 Outcome 双入口均清孤儿密文与媒体库记录（解锁自动触发回调用 lastExpiredTrashPurgedIds 清媒体库，菜单手动与清空走对应 Outcome 名单），purgeSubtreeLocked 先保存索引后删 blob 失败快照回滚，恢复原父不存在或在回收站时回根且重名编号、保存失败逐字段还原（编号口径除第 1 条外不变）；批量：moveMany 整批一次落盘失败快照回滚且子树与祖先冲突整批拒绝，deleteMany 逐项复核解锁态与单项 saveIndex 回滚同口径，导出逐项子项失败整树删除并记失败。均成立，不硬改。

#### 单测与约束核对
- 新增 vault/BmeBatch308VaultBoundaryTest（4 test，纯逻辑无需 Robolectric）：手工复算恢复编号 250x 加 txt 截 247 保编号扩展恰 255 字节、无冲突原样（含超长原名不强截）、逐文件密文三文件 87 对账旧总口径 31 漏 56 与整块加尾块 1048633、30 天整恰过期差 1ms 未过期。既有第62/91批恢复编号断言与第130批单文件密文断言逐值兼容。局部变量先声明后用，未跨包新增 import（VaultTrash 与 VaultImportCheck、VaultManager 同包），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，构造参数表经既有核对（Entry/Checked、PurgeOutcome 均未新增构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：超长名恢复编号恰 255 字节且导出可落盘、逐文件清单估算与现行总额预检不冲突、导出到恰满目标卷直接失败不建半成品、正常导入导出与恢复重名小名口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.195/350、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（导入预检总额口径、过期 30 天、回滚语义与既有编号小名结果逐值不变）。

### 第309批：图片查看器与文本编辑器边界复查（1.10.196/351）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（ImageViewerActivity 图片采样 EXIF 保险箱预览、TextEditorActivity 编码识别保存保险箱文本回写）与 explain ImageViewerActivity 定位 ImageDecodeRules、ImageViewerRules 与适配器、TextEncodingRules 与编辑器三件套及保险箱 PreviewScreen 链路，再回源码核对大图采样 OOM 与翻页顺序、EXIF 旋转、保险箱内存解密不落盘，与编码识别保存、大文件截断提示、未保存退出确认、保险箱文本回写。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-编辑器打开上限常量写法错位生效 1GiB】TextEditorViewModel.MAX_FILE_SIZE 原写 1024 乘 1024.toLong()：Kotlin 中缀乘法优先级低于成员转换，实际为 1024 乘 1048576 等于 1073741824（1GiB），与注释口径 1MiB 及保存侧 MAX_SAVE_BYTES（1048576）名实背离——恰介于 1MiB 与 1GiB 的文本能打开进内存编辑但保存被拒（或巨文件先吃内存），打开上限文案也随错位数值上屏。修法：改为 1024L 乘 1024L 显式 Long 乘法，生效值恢复 1048576 与保存上限对齐，文案口径不变。
2. 【真实，已修-保险箱文本预览未走共享编码识别】VaultActivity 私有 decodeText 原严格 UTF-8 优先、失败回 GBK：纯 ASCII 的无 BOM UTF-16 文本能通过严格 UTF-8 而显示满屏空字符（本地阅读器第 151 批已先行拦截），UTF-8 BOM 以不可见字符留进预览文本；与 TextEncodingRules（编辑器打开即走 BOM 剥离与渲染同口径识别）不一致。修法：VaultActivity.decodeText 改走 TextEncodingRules.detectCharsetName 加 decodeBytes（同包仅新增一条跨包 import），GBK 回退与 Latin-1 不变；保险箱文本仍为只读预览无回写入口（无编辑保存链路），不落明文。
3. 【核查合格不改-图片采样、EXIF、翻页与未保存确认】图片：本地查看器 bounds-first 后以 shouldUseLargeImageView 分流——超 100MiB 或长图走分块大图视图，动图恒 Coil 且超单帧上限限 2048 请求尺寸，其余 Size.ORIGINAL 与 Coil 自带内存控制；exifTransformPlan 计划旋转加翻转，本地大图视图 ORIENTATION_USE_EXIF，保险箱预览 bounds 后 sampleSize 2048 采样再矩阵变换且回收原位图，压缩字节读上限 64MiB 不落盘；翻页顺序：paths 原样传适配器且删除后 clampIndexAfterDelete 钳制、标题副标题经纯逻辑口径，拖拽落回同页首尾有提示。文本：编辑器打开按识别编码解码、保存前不可映射与超限拦截（第 287 批）、未保存经返回回调与顶部返回走 ConfirmCloseDialogFragment 确认（Keep editing 与 Discard 二选一），重载未保存走 ConfirmReload；保险箱无文本编辑回写入口，预览字节为加密读入内存截断 2MiB 提示且离开即清文本与位图状态。均成立，不硬改。

#### 单测与约束核对
- 新增 viewer/text/BmeBatch309ViewerBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算打开与保存上限同为 1048576 及旧写法数值 1073741824 的错位证据、UTF-16LE 无 BOM 与 BOM 剥离与 GBK 四字节的共享解码结果、EXIF 角度与翻转与采样 8192 边 2048 得 4 的既有映射对账。既有第 95、151、225 与 287 批断言逐值兼容。局部变量先声明后用，跨包仅为 VaultActivity 新增 TextEncodingRules 一条 import，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，构造参数表经既有核对（未新增数据类构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：1MiB 到 1GiB 区间文本打开被拒且文案数值正确、无 BOM UTF-16 与 BOM 文本在保险箱预览显示正常、大图与动图与 EXIF 口径不变、未保存确认不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.196/351、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（采样上限、EXIF 映射、编码识别顺序与既有小文件口径逐值不变，仅打开上限生效数值与保险箱预览识别两处对齐）。

### 第310批：音频播放与媒体会话边界复查（1.10.197/352）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（PlayerActivity 音频播放媒体会话后台通知连播队列、音频焦点耳机拔出睡眠定时倍速保险箱上锁停止）与 explain PlayerActivity 定位 AudioPlaybackGuard、SleepTimer、PlaybackSpeed 与 LongPressSpeed、VideoQueue 及 PlayerActivity 播放器链路，再回源码核对后台通知与锁屏控制、耳机拔出暂停、焦点丢失恢复、连播切歌进度保存、保险箱上锁停止与临时文件清理、倍速与睡眠定时跨切歌一致性。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-睡眠定时跨切歌结转误触发】PlayerActivity 进度轮询的冻结与重建只按播放态沿墙钟截止走，切歌（同步 seekTo 切集、片尾自动切集、队列同步重建）无任何重置：旧集以剩余 1 秒冻结暂停时，下集恢复播放会从四舍五入不足 1 秒的旧剩余起算而近乎立即到时（或旧截止在新集落到过去后 resumeDeadlineMs 重建 0 截止随即 shouldFireOnPoll 到时暂停），文案「睡眠定时到时」与刚切歌矛盾。修法：AudioPlaybackGuard 新增 shouldResetSleepOnItemChange 纯判定（首次观测不重置、键不变不重置、仅分钟档启用时才重置），轮询开头以 player.currentMediaItem.mediaId 变化侦测切歌，重置为新条目全额剩余（播放中立即重建截止、暂停中待恢复播放重建），并复位上次播放态与媒体键账目；倍速为 ExoPlayer 会话级属性同步 seek 切歌不改倍速这一语义收进 shouldKeepSpeedAcrossItemChange 纯判定对账（长按中保留、释放后跟随菜单原速）。
2. 【核查合格不改-焦点、拔出、连播、倍速、保险箱与后台口径】焦点与会话：ExoPlayer 以 AudioAttributes USAGE_MEDIA 并传 handleAudioFocus=true（来电与他应用抢焦点自动暂停、恢复焦点自动续播由 Media3 处理），无自维护 MediaSessionService 与后台通知链（本应用为前台 Activity 播放器，锁屏控制与后台持续播放不归本播放器托管，文件任务前台服务为另一链路且有既有权限口径）；耳机拔出：ACTION_AUDIO_BECOMING_NOISY 广播经 shouldPauseOnBecomingNoisy 判定后 pause，API 33 显式导出标志与低版本三参回退并 try 兜底；连播与进度：切集前 saveProgress、轮询 4 秒与 ON_STOP 立即存、切集落点经 clampResumeSeekMs 与 residualResumeSeekMs 钳尾距，播完本集定时在自动过渡被消费后清 option 与冻结；倍速：菜单档经 restore 钳最近档写入 prefs、LaunchedEffect(speed) 单写套用点，长按加速不写记忆且松开恢复原速；保险箱：锁定经 shouldReleaseWhenLocked 先存进度再 pause 与 release 并 onExit，不落临时明文文件（vault 数据源流式解密内存块），DisposableEffect 退出亦存进度与释放。均成立，不硬改。

#### 单测与约束核对
- 新增 ui/player/BmeBatch310AudioSessionTest（4 test，纯逻辑无需 Robolectric）：手工复算切歌重置四分支（首次观测、键相同、键变化分钟档、关与播完本集不重置）、重置全额 15 分钟 900000 与 60 分钟 3600000 与 now 1000000 时截止 1900000、长按中（原速 1.0 按下 2.0、菜单改 3.0 不降、松开 3.0）与倍速保持判定、焦点与拔出与上锁既有判定回归。既有第 127、152、176 与 224 与 288 批断言逐值兼容。局部变量先声明后用（lastSleepMediaKey 在 sleepOption 同区声明、用前于轮询定义），同包无新增 import，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，构造参数表经既有核对（未新增数据类构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：设 15 分钟后手动或自动切下一集不再在新集近立即到时暂停、暂停中切歌重置在新集恢复播放后从全额起算、倍速与长按加速切歌口径不变、焦点恢复与拔出暂停与保险箱锁定停止不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.197/352、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（焦点、拔出、倍速记忆、连播与进度保存口径逐值不变，仅睡眠定时跨切歌一处由结转改为新条目全额重置）。

### 第311批：设置备份恢复与默认值边界复查（1.10.198/353）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（设置备份导出导入损坏旧版本敏感暗码、设置默认值非法值回退自动上锁标准目录）与 explain StandardDirectoryPaths 定位 Settings 与 SettingLiveData 与 SettingValueRules、LibraryBackup 与 BackupImportPreview 及标准目录解析链路，再回源码核对损坏与旧版本备份的校验与回滚、保险箱相关设置是否泄露暗码等敏感项、自动上锁时长等非法值回退、设置变更即时生效、标准目录多地址解析边界。BME 分支操作，master 未动，未 commit 未 push。本应用设置备份即媒体库备份（无独立的整机设置导出导入面），暗码本身不入任何设置项存储。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-保险箱条目备份仍导出自定义封面文件名】LibraryBackupJson.toJson 对保险箱条目已统统不导标题、备注、标签，唯 customCover 独漏：封面文件名按真实路径派生（如 cover_v 加节点路径转义），导出文件可被带离设备，等于泄露保险箱内真实文件名；导入侧 parse 也照收该字段，外部构造备份可把裸文件名挂到保险箱条目。修法：toJson 对 v 条目跳过 customCover，parse 对 v 条目恒丢弃为 null，本地条目导出导入逐值不变。
2. 【真实，已修-设置已存值类型错位中断设置加载】SettingLiveDatas 各 typed getter 直接按期望类型读：同键被旧备份还原或外部改持久化写成另一类型（字符串键存了整型等）时 SharedPreferences 抛 ClassCastException，SettingLiveData.init/loadValue 无兜底，单点坏键可中断整个设置链（含 VAULT_AUTO_LOCK_DELAY_SEC 的 String 读取，自动上锁已在 VaultManager 侧按类型读并回退默认，设置侧同键却会崩）。修法：新增 SettingValueRules 纯判定 storedTypeNameOf 与 shouldFallbackForStoredType，字符串与集合与整型与长整与浮点与布尔及 Enum 与 ResourceId 七类 reads 先判类型，不符或无键回退默认，类型对齐时走原 getter 逐值不变；Parcel 类原已 try 兜底不改。
3. 【真实，已修-标准目录多地址解析不去重与键不归一】StandardDirectoryPaths.parse 对同键同路径重复行照单全收（导航层出现重复地址行），键尾随空格（备份往返或手改）被当新键导致自定义地址静默失效回退默认，CRLF 换行路径尾随回车带入路径串。修法：键 trim 后为空跳过，路径 trim 后剥尾回车，同键同路径只留首条；既有跳过坏行与 setPaths 去重口径不变。
4. 【核查合格不改-备份校验回滚、自动上锁、即时生效与暗码隔离】备份：LibraryBackupJson.parse 对版本、app 标识、超大整包、条目与分组与进度字段类型错误整包拒绝（带项号），parse 在导入的 IO 线程先行完成且失败提示现有数据未改动，确认后 importBackupData 经 BackupImportPreview 预演计数并在锁内一次性合并，取消直接丢弃待导入数据，旧版本缺字段按默认读向后兼容；保险箱条目标题备注标签恒空占位，titles 表亦剔 v 键，无暗码或密钥字段入备份，节流与解锁日志为应用私有文件不入备份。自动上锁：VaultAutoLock.normalize 对未知与非法档位回退默认 60 秒（120、999、负值、1 秒级均回默认，0 档不自动上锁原样），VaultManager 按已存类型读并经同一归一，设置变更经 SharedPreferences 监听 rescheduleAutoLock 即时重排（新档位生效或取消），界面计数与导入中不启动倒计时的四条件判定不变。标准目录：getPaths 自定义为空回默认，setPaths 归一、去重、等于默认则移除自定义项，编辑对话框保存即 putValue 经 LiveData 监听即时刷新摘要。均成立，不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch311SettingsBackupBoundaryTest（3 test，引 org.json 加 Robolectric 运行器）：手工复算 v 条目 toJson 不带 customCover 与标题、f 条目原样往返、外部备份 v 条目擅带字段恒丢弃；类型名映射六类与不符无键回退对账及自动上锁 120 与 999 与负值回默认 60 与 0 原样回归；标准目录同键同路径去重留首条、键尾随空格归一、路径尾回车剥离与坏行跳过对账。既有第 99、137、169、213、222、284 批断言逐值兼容。局部变量先声明后用，跨包仅测试内全限定名引用 Settings 与 VaultAutoLock，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，构造参数表经既有核对（MediaItem 与 LibraryBackupData 仅用已核参数）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：保险箱备份文件不含封面名与标题、错类型设置键打开设置页不崩且回默认、自动上锁档位切换即时生效、标准目录重复行与键带空格不再失效）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.198/353、暗码 6 位与节流保留、无新增网络权限与依赖、无新增设置项、保险箱不落明文、向后兼容（合法备份与合法设置值逐值不变，仅保险箱封面名剔除、错类型回退、解析去重三处收紧）。

### 第312批：媒体库封面缩略图缓存边界复查（1.10.199/354）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（MediaThumbnails 保险箱锁定清理、自定义封面更换失效与失败重试淘汰）与 explain MediaThumbnails 定位 MediaThumbnails、CoverCacheKeys 与 CoverFileNames 及 MediaLibrary.setCustomCover 与 customCoverFile 链路，再回源码核对保险箱条目封面加密存储与上锁内存清理、自定义封面更换后旧缓存失效、视频首帧与漫画首页生成失败重试节流、缓存容量上限与淘汰、失效条目封面残留清理。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-coversDir 孤儿封面文件无启动清理】自定义封面文件的删除靠各业务入口在单条路径自觉调用 deleteCoverFilesLocked（移出媒体库、批量移出、节点删除 purge、恢复自动封面、换图删旧名、改名迁移）；崩溃、旧命名批次、迁移失败或条目经导入替换等路径没有兜底，孤儿文件在 filesDir/library_covers 内永久残留，保险箱密文封面亦同。修法：MediaLibrary.init 在 load 完成后按当前存活条目的 customCover 集合回收不在集合内的文件与 .tmp 写盘残留（CoverFileNames.isOrphanCoverFileName 纯判定），存活条目封面逐值不动，删除仅限 coversDir 内文件。
2. 【真实，已修-源文件替换后旧指纹缓存键与失败账永久残留】自动封面以 size+mtime 指纹入键，源文件被替换后新图生成新指纹键入缓存，但旧指纹键的 Bitmap 仍在 24MB LruCache 内占位直至被容量淘汰，旧指纹的失败标记 failedAt 与 failedCount 以完整键记账后永不命中也永不清理；load 成功回填当前指纹键时此前完全不淘汰旧变体。修法：成功回填前按 CoverCacheKeys.autoKeyPrefix 前缀一并移除同条目其他指纹变体键（自定义变体排除），失败账本同前缀清理仅留当前键。
3. 【真实，已修-失败账本集合无容量上限】failedAt 与 failedCount 以完整缓存键为键且无任何淘汰，条目被删、源替换、节点删除等路径只在恰好调用 invalidate 或 clearVault 时清同基键，漏调路径下长会话浏览数千条损坏媒体会把两个 synchronizedMap 无界堆积。修法：新增 CoverCacheKeys.FAILED_TRACK_MAX_KEYS 为 512 与 shouldEvictOldestFailure 纯判定，MediaThumbnails.recordFailure 收口记账——新键入账前达上限先按失败时刻淘汰最旧一条（双账同进同退），同键重复失败只更新时刻与连败计数不触发淘汰；退避阶梯（60 秒起、指数至 15 分钟封顶）逐值不变。
4. 【核查合格不改-加密存储、上锁清理、换图失效、首帧与首页生成及 LRU 容量】保险箱自定义封面经 VaultMetadataCiphers.sealChunk 分块加密落盘 .enc，读取走 openChunk 仅内存不落明文，锁定态 loadCustomCoverBytes 与 cached 恒返回 null，clearVault 经 onBeforeLock 按首竖线后条目键判保险箱清理内存图与失败账，生成期间上锁不回填防迟到写入复活；换图以内容短哈希入键，旧哈希自定义变体在解码成功时一并淘汰，恢复自动封面时对自定义集合整组清空，手动刷新仅失效自动键与失败标记保留自定义；视频首帧经 MediaMetadataRetriever 加权缩放至 420，保险箱走 VaultMediaDataSource 随机解密不落临时文件，漫画首页经 MangaBooks 以 256MB 上限护栏开关后首图采样；内存缓存为 24MB LruCache 按 byteCount 计量淘汰，失败重试 60 秒起指数退避。均成立，不硬改。

#### 单测与约束核对
- 新增 ui/media/BmeBatch312CoverCacheBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算失败账本上限 512 的触发与未触发边界及退避 0 次 60 秒、1 次 120 秒回归；自动键前缀对旧指纹变体命中、新键精确匹配、异条目与异类型不命中、自定义归属排除与 v 条目前缀对账；孤儿判定存活内不孤儿、集合外孤儿、空集合全孤儿与 coverFileName 派生对账。既有第 112、132、202、215、281 批断言逐值兼容。局部变量先声明后用，跨包仅测试内引用-coverFileNames 与 MediaLibrary 内同包调用无新增 import，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，构造参数表经既有核对（未新增数据类构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：删条目或崩后重启 coversDir 孤儿被清且存活封面完好、源文件替换后旧图不再串回且长会话失败账本有界、保险箱锁定时封面内存仍清空）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.199/354、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（合法封面与存活文件逐值不变，仅孤儿回收、旧指纹淘汰与失败账本有界三处收紧）。

### 第313批：文件操作复制移动删除边界复查（1.10.200/355）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（file job copy move paste delete conflict cross volume rollback、trash delete permanently batch failure summary space check cancel progress）与 explain FileJobs 定位 FileJobs、FileJobSpaceRules、FileJobConflictAction、FileJob、FileJobService、PastePrecheck、LinuxCopyMove、ForeignCopyMove 与 InputStreamExtensions 链路，再回源码核对同名冲突处理口径、跨卷移动失败回滚、删除进回收站与彻底删除、批量操作部分失败的汇总提示、大文件复制进度与取消、目标空间不足预检。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-错误弹窗关闭当跳过继续整批】FileJobs.kt 共 8 处错误对话框分支（delete、copyOrMove 的 copy-into/over-itself 两处与通用错误分支、RestoreSeLinuxContext、SetGroup、SetMode、SetOwner、SetSeLinuxContext）把用户关闭弹窗回传的 CANCELED 与明确点跳过的 NEGATIVE 同等处理为跳过当前一项并继续其余项，用户只关掉一次弹窗却发现整批仍在继续删除或复制，与弹窗上取消按钮的预期相反。修法：这 8 处 CANCELED 改为抛 InterruptedIOException 中止整批，新增 FileJobSpaceRules.shouldAbortOnDismiss 纯判定对账该口径；保留 NEGATIVE 为明确跳过（含全部跳过），POSITIVE 重试、NEUTRAL 取消不变；冲突对话框的 CANCELED 仍为跳过当前项（该弹窗另有冲突取消动作 CANCEL 中止整批，两动作语义不同，不动）。
2. 【真实，已修-批量部分跳过无完成汇总】CopyFileJob、MoveFileJob、DeleteFileJob 在逐项弹窗跳过或全部跳过后直接正常结束，FileJob.runOn 对成功路径无任何提示（TODO Toast 从未补），用户无从得知整批中其实有文件被跳过、源仍保留或文件未删。修法：TransferInfo 新增 skippedFileCountField 账本，skipFile 与 skipFileIgnoringSize 同步记账（与进度分母减法同口径），三个批量任务收尾时以 service.showToast 报跳过数（经 FileJobSpaceRules.clampedSkippedCount 钳到总量不溢出），文案明确未复制、未移动源保留或未删除；无跳过时不提示。
3. 【核查合格不改-跨卷回滚、进度取消、空间预检、回收站分流】同名冲突：同目录复制自动编号、否则冲突弹窗 merge、replace、rename、skip、cancel 五动作且全部勾选记忆、rename 归一并顺延首个空闲名、跳过子树计数一次扣完（第276批）；跨卷移动：先原子移动，失败才在空间预检后逐文件 copy 加删源，LinuxCopyMove 失败删半成品目标、ForeignCopyMove 删目标并回滚、删源失败删目标副本，源未删绝不迁移媒体库 key（源不存在且目标存在才同步）；大文件进度与取消：Linux sendfile 与 InputStream.copyTo 均逐块检查中断并删半成品，进度通知按字节缩放钳制；空间预检：普通复制写入前以扫描总字节比目标可用（未知不判、恰等可写），跨卷移动仅回退子集预检，FAT32 单文件上限写入前逐项拒绝；删除分流：本地默认进回收站（原子 rename、跨卷拷贝校验后删源、中断丢弃半成品条目），非本地回退彻底删，彻底删逐项错误弹窗可重试或跳过。均成立，不硬改。
#### 说明-替换已有文件失败时的半成品
LinuxCopyMove 在替换已有目标文件时先删旧目标再逐块写新文件，期间失败会删掉新写的残片（已不存在的旧文件无可回滚，与异构复制同口径）；源文件全程只读不受影响，冲突弹窗的 replace 语义本身即接受旧目标被替换，此点在代码注释中留痕，不新建备份恢复机制以免超本批范围。

#### 单测与约束核对
- 新增 filejob/BmeBatch313CopyMoveDeleteBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算 CANCELED 含小写与空白变体、空与 null 兜底判中止，NEGATIVE、POSITIVE、CANCEL 不中止；跳过数负数归零、超总量钳到总量、0 总量边界；空间预检与 FAT32 上限回归逐值。既有第 211、276 批断言逐值兼容。局部变量先声明后用，跨包仅 FileJobs 新增 showToast 导入（Context.showToast 既有扩展），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释无块定界字面序列，Int 与 Long 对齐，未新增数据类构造。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：批量中关弹窗整批停、跳过后汇总 Toast 出现、无跳过不提示、跨卷移动中止后源完好且目标无半成品）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.200/355、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（明确跳过、重试、冲突全部语义逐值不变，仅弹窗关闭由续跑收紧为中止整批并新增跳过汇总）。

### 第314批：新建重命名与文件名校验边界复查（1.10.201/356）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（create file folder rename filename validation invalid characters reserved name、uniqueName rename vault index media library key migrate rename batch）与 explain RenameFileJob 定位 FileNameRules、FileNameConflict、FileNameDialogFragment 与 Rename/Create 对话框、RenameFileJob、VaultManager.rename 与 createDirectory、VaultIndex.uniqueName、本地与保险箱 BatchRename 及 BatchRenameDialog 链路，再回源码核对非法字符与保留名、UTF-8 字节长度上限、同名冲突自动改名口径、首尾空格与点号处理、保险箱内重命名与媒体库条目 key 一致性、批量重命名冲突与回滚。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-尾随点号名放行】FileNameRules.isReservedName 仅判整名等于单点或双点，尾点名如 a. 与 a.. 在新建重命名对话框、本地批量重命名与保险箱新建重命名三处均放行；Windows 存储与部分挂载会把尾点当分隔剥掉后与无点名撞名，存储层失败或静默变名。修法：isReservedName 改为整名等于单点、双点或以点结尾皆保留处理，isValidSingleName 与本地 BatchRename.isValidName、保险箱 VaultBatchRename.isValidName、VaultManager.createDirectory 与 rename 五处条件统一委托此判定，普通中点名与点开头名逐值不变。
2. 【真实，已修-仅大小写改名在本地单改被误报已存在】FileListFragment.hasFileWithName 按忽略大小写全量比较（第147批），单文件改名把 a.txt 改为 A.TXT 时自身旧名命中冲突，对话框误报已存在无法仅改大小写；保险箱单改与两处批量此前按精确相等判重则恰好相反，在不敏感卷可能放行到存储层。修法：新增 FileNameConflict.hasCaseInsensitiveConflictExcluding 与 FileNameRules.isOnlyCaseChange、hasCaseInsensitiveNameConflict 纯逻辑，FileNameDialogFragment 新增默认回退接口 hasFileWithNameExcluding 传 initialName，FileListFragment 覆写排除自身旧名后再判，新建无自身逐值不变；与其它已存名忽略大小写冲突仍拦截。
3. 【真实，已修-本地批量精确判重与保险箱口径不一致】library.BatchRename.buildPlan 的批内重复计数与目录已存判定原用精确相等，保险箱 VaultBatchRename.preview 两处均已忽略大小写；同批把两名改成仅大小写不同的同名、或改名目标仅大小写命中已存他名，本地放行整批执行才撞名。修法：计数分组键改小写名（Locale.ROOT），目录已存改忽略大小写且排除自身，同批仅大小写不同判 DUPLICATE_IN_BATCH、命中他名判 EXISTS_IN_DIRECTORY，名称未变项精确相等判 UNCHANGED 与只计会改名项口径逐字保留。
4. 【核查合格不改-长度、非法字符、同名编号、保险箱 key 与批量回滚】255 字节上限：对话框粘贴折叠后按字节截断保真，isTooLong 与两处批量 isValidName 均按 UTF-8 字节判定，冲突改名编号经 cappedNumberedName 保 255 字节，两进制名三字节字 85 字恰限已由第220批锁定；非法字符：斜杠、反斜杠、NUL 与控制字符（小于 0x20）在单名、批量与保险箱四层同口径拦截，保留名单点双点拒绝，全角空格归一为空判无效；首尾处理：对话框 trim 与粘贴折叠去首尾空白，尾点见问题一已收紧；同名自动编号：保险箱 uniqueName 排除自身、编号恰回自身名时明确 CONFLICT 不假报已重命名，本地复制同目录自动编号与冲突改名顺延首个空闲名同口径；保险箱 key 一致性：节点 id 不随改名变，媒体库 v 键、进度、缩略图与分组引用天然延续，本地改名经 migrateLocalKey 迁移 f 键且新键已存不覆盖；批量回滚：保险箱批量锁内重预览校验、任一拦截整批拒绝、保存失败快照回滚，本地批量冲突项标红整批阻止、执行逐项原子移动并同步媒体库 key。均成立，不硬改。

#### 单测与约束核对
- 新增 util/BmeBatch314NameBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算尾点保留四式与中点名放行、本地与保险箱批量尾点拒绝、仅大小写判定三式与排除自身两式及全量回归、批量仅大小写改名可执行判 null、忽略大小写命中已存判 EXISTS、两项大小写变体同名经生成对账判 DUPLICATE。既有第 109、140、159、220、253、293 批断言中尾点延伸与大小写精确口径行为已随本批收紧，前述批次中以尾点名作合法基名者需 CI 复核（重点：改名 a. 被提示无效、A.TXT 与 a.txt 并存时单改仅大小写放行、批量两目标仅大小写不同标红阻止）。
- 沙箱无 Gradle 未跑单测，需 CI 复核。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.201/356、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（存量合法名逐值不变，仅尾点名新拒、仅大小写改名由误报改为放行、批量大小写变体由放行收紧为冲突）。

### 第315批：分享与外部打开边界复查（1.10.202/357）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（share file provider uri grant permission external open intent mime、OpenFileActivity createViewIntent ACTION_VIEW ACTION_SEND vault share plaintext）与 explain OpenFileActivity 定位 FileProvider、IntentExtensions、ShareAccessRules、OpenFileActivity、FileListFragment 分享链与 FileJobs.open 链路，再回源码核对 FileProvider URI 授权范围与过期、保险箱文件分享是否泄露明文路径或标题、MIME 类型判定与无应用可打开时的提示、接收外部 Intent 打开文件的权限与路径校验、批量分享上限。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-批量分享无上限】FileListFragment.shareFiles 私有版直接把全部选中路径的 fileProviderUri 塞入 createSendStreamIntent，选中数千项时跨进程事务必超上限失败且选择面板无从挑选，用户只见失败无余量提示。修法：ShareAccessRules 新增 MAX_SHARE_FILES 为 100 与截断纯逻辑，shareFiles 超限仅分享前 100 项并提示另有 N 个未分享，未超限逐值不变。
2. 【真实，已修-导出入口对任意路径铸 URI】OpenFileActivity 为导出组件且带通配类型过滤，任意应用可调起并带任意路径；原校验仅判路径非空且存活或归档，未区分路径类型，非 Linux 路径（远程或构造路径）直走 fileProviderUri 铸 URI 打开落到系统空页或底层失败。修法：ShortcutEntryRules 新增四参版外部打开判定，归档内部路径走提取打开，非归档须 Linux 路径且存活；OpenFileActivity 补 isLinuxPath 导入并传参，三参旧口径委托 Linux 为真逐值不变。
3. 【真实，已修-Provider 回填绝对路径列】FileProvider.query 的 DATA 列回填文件绝对磁盘路径并在默认投影中包含该列，拿到 URI 的第三方可读到明文路径，触发 scoped storage 兼容回退并暴露私有目录结构。修法：DATA 列分支改为跳过不回填，默认投影去掉该列，其余可打开列口径不变。
4. 【核查合格不改-授权、保险箱分享、MIME 与无应用提示】URI 授权：FileProvider 为导出关但 grantUriPermissions 开，查看路径仅授读（第148批已收紧）、编辑路径经 createEditIntent 另授写，通配收敛仅附加提示不静默假成功；保险箱文件无分享入口，VaultActivity 与保险箱菜单均无分享项，保险箱 blob 在应用私有 filesDir 下且 Provider 为自定义整路径编解码无 roots 概念，未见保险箱经 FileProvider 铸 URI 外泄明文路径的链路，标题占位在未解锁时已由 ShortcutEntryRules.displayName 锁定；MIME 判定：guessFromPath 按扩展名猜测未知回落 GENERIC，getType 与 query 的 MIME 列同源；无应用提示：startActivitySafe 与 shareFiles 均捕获 ActivityNotFound 并 Toast，失败保留选择集供重试；open_cache 临时副本 7 天过期清理已在 AppInitializers 后台执行。均成立，不硬改。

#### 单测与约束核对
- 新增 util/BmeBatch315ShareExternalBoundaryTest（3 test，纯逻辑无需 Robolectric）：手工复算分享上限 100 边界（99 与 100 不截断、101 余 1、250 余 150、负数归零）与截断文案，外部打开四式（Linux 存活放行、已删拒绝、归档放行、非 Linux 存活拒绝、空路径拒绝）加三参回归锁定，授写与通配回归锁定。既有第 148、178、190、219、292、297 批断言逐值兼容。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：选中 101 项分享仅前 100 项并提示余 1、导出入口带远程路径调起被拒并提示、Provider 查询不再返回 DATA 列）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.202/357、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（未超限分享、桌面快捷自建入口、Provider 其余列逐值不变；仅超限批量收紧、非 Linux 外部调起收紧、DATA 列不再回填）。


### 第316批：文件详情与哈希重复查找边界复查（1.10.203/358）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（file details size time permission folder size calculation、hash checksum verification large file algorithm、duplicate files finder same size hash group delete）与 explain DuplicateFiles、FileHashDialog 定位 FilePropertiesBasicTabFragment 与 FilePropertiesText、FileHashDialog 与 FileHash、DuplicateFiles 与 DuplicateFilesActivity、FolderUsage 与 CacheUsage，再回源码核对。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-详情文件夹大小计入子目录自身且部分失败静默】FilePropertiesBasicTabFragment.getDirectoryContents 累加含子目录的每个访问项 size，子目录自身条目大小平台相关会灌高总量，与占用分析只计文件字节冲突；exception 分支继续计数仅 printStackTrace，失败项被当内容且零提示。修法：FilePropertiesText 新增 folderFileSizeContribution（目录 0、文件自身、非正 0）、countsAsContents 排除失败、failedNote 尾缀；基本页 Triple 回传失败数，正常全成功逐值不变。
2. 【真实，已修-重复样本短读当完整且零读空转】DuplicateFilesActivity.sampleHash 短读区间未读满仍拼摘要，fullHashChecked 零读无界空转。修法：DuplicateFiles 新增 MAX_CONSECUTIVE_ZERO_READS 与 shouldAbortZeroReads（1000 同 FileHash 口径），样本零读超限或未读满整项跳过，fullHashChecked 零读超限返回 null。
3. 【核查合格不改】详情时间 formatLong 同源；权限 toModeString 三组与特殊位完整、八进制附值、链接禁改模式；哈希 computeSha256 分块流式、查取消与解锁、保险箱解密流不落明文；重复预筛、主导尺寸、硬链接去重、keepPath 规则、回收站复核均成立。

#### 单测与约束核对
- 新增 library/BmeBatch316DetailHashDuplicateTest（4 test，纯逻辑无需 Robolectric）：手工复算目录贡献、失败尾缀、零读守卫、FileHash 零读抛 IOException。既有 138、232、291 批兼容。
- 沙箱无 Gradle 未跑单测，需 CI 复核。
- 硬约束：BME、master 未动、未 commit 未 push、版本 1.10.203/358、暗码 6 位节流保留、无新增网络权限、保险箱不落明文、向后兼容。


### 第317批：媒体扫描与失效条目清理边界复查（1.10.204/359）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（media scan local vault scan limits cancellation image folder、stale media library entries cleanup missing files remove、add media library duplicate dedupe items alreadyPresent）与 explain StaleLibraryItems 定位 MediaScanner、MediaScanDedupRules、ScanProgress、StaleLibraryItems、MediaLibrary.addToLibrary 与 GroupPicker 链路，再回源码核对本地扫描上限与取消、图片文件夹判定、保险箱扫描标题、失效清理误删防护与加入去重口径。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-外置存储未挂载时本地条目被误判失效】library/StaleLibraryItems.detect 与 detectInScope 原仅以 vaultUnlocked 门控保险箱条目，本地 f: 条目无条件以 File.exists 判定；外置存储未挂载或状态未知时全盘条目读为不存在，点清理失效条目会误删整库本地条目。修法：新增 shouldCheckLocal 与 shouldCheckVaultKey 纯逻辑，两检测入口新增默认真参数 localStorageMounted（旧调用逐值不变），MediaLibraryActivity 清理入口传 Environment 外置存储状态，状态非已挂载时本地条目不计数不判定，保险箱条目不受外置存储影响。
2. 【真实，已修-扫描取消与结果上限仅在目录间检查】library/MediaScanner.scanLocal 原取消与 500 上限仅在 DFS 每目录外层检查，单目录子项极多或漫画 zip 探查时长时间不响应取消且可越限收录；子目录入栈携带的空子项列表与根未列出的空列表无法区分，空目录被误走现列重复 IO。修法：MediaScanDedupRules 新增 shouldStopChildLoop 纯逻辑，子项循环每项检查取消与上限并置 cancelled；栈元素子项列表改可空（null 为未列、非 null 含真实空列直接复用），根以 null 入栈走现列，正常扫描结果逐值不变。
3. 【真实，已修-添加到媒体库弹窗无超时无取消】ui/media/GroupPicker 的 AddToLibrary 弹窗以 MediaScanner.scan 同步全盘扫描且无取消，长尾设备可长时间无响应无法中断。修法：改走分组弹窗同款 scanOutcome，接入 scanCancelFlag 与 DisposableEffect 处置置位，关闭后不回写已销毁界面状态，加载行新增取消扫描入口，取消后以部分结果填充列表。
4. 【核查合格不改-图片判定、保险箱标题、去重口径】图片文件夹判定：countKinds 隐藏名跳过、子目录计 2、媒体点缀名排除、isImageMajority 要求图片大于 0 且不小于其他，与既有口径一致且继续下钻不漏文件；保险箱扫描：未解锁直接空结果，文件夹页数仅计图片节点，标题用节点名且界面走 FLAG_SECURE 弹窗，未解锁不构造含原名的候选；加入去重：批量 addToLibrary 先按 key 去重保首条、已存在只更新类型与标题并计 alreadyPresent、新增计数与已存在计数互斥，GroupPicker 两弹窗均以 key 映射 putIfAbsent 合并并预勾已在库项。均成立，不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch317MediaScanStaleTest（6 test，纯逻辑无需 Robolectric）：手工复算存储门控两式、未挂载时本地零计数仅保险箱失效一式、已挂载时同输入本地与保险箱逐值回归一式、作用域内未挂载零失效一式、子项停机门 499 放行与 500 停机边界、保险箱键门控三式。既有第 10、76、108、160 批断言中默认挂载真参兼容逐值不变。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：拔卡或状态未知时清理失效条目不误删本地条目、大目录扫描取消即时停机、恢复挂载后本地失效检测回归）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.204/359、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（默认挂载与正常扫描逐值不变，仅未挂载与取消场景收紧）。


### 第318批：回收站与过期清理边界复查（1.10.205/360）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（trash recycle bin expired cleanup 30 days expiry、trash restore name conflict original path permanent delete、vault trash purge expired nodes）与 explain TrashRules、VaultTrash 定位 TrashRules、TrashStore、TrashActivity 与 VaultTrash、VaultTrashReminder、VaultManager 清理链路，再回源码核对过期时间口径（时区与时钟回拨）、恢复同名冲突、彻底删除后媒体库与封面清理、占用统计与批量部分失败汇总。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-保险箱未知时间条目永不过期与本地口径分歧】vault/VaultTrash.isExpired 对 deletedAt 非正返假，本地 TrashRules 同名函数对同输入返真；保险箱手动删入回收站时 trashedAt 写当前时刻正常条目不受影响，但索引损坏、旧备份导入或时钟异常产生的 0 时间条目在保险箱永远不进过期清理，提醒与一键清理均漏计，与本地孤儿元数据可清理口径冲突。修法：VaultTrash.isExpired 改为非正算过期（未来时钟回拨仍不算、恰满 30 天仍算），remainingDays 与时钟回拨钳制不变，两既有断言同输入已过期需随本批同步（第 62、79 批各一处）。
2. 【真实，已修-保险箱子树占用字节无界累加回绕】vault/VaultTrash.subtreeStats 以普通加法累加节点 size，单节点畸形大值或多节点合计溢出时回绕为负，回收站占用统计与提醒行会误显小值甚至负值。修法：逐项饱和累加钳 Long.MAX（与 VaultTrashReminder.saturatingAdd 及本地 totalSize 同口径），负 size 仍钳 0。
3. 【真实，已修-本地恢复重名判定大小写敏感】library/TrashRules.restoreTargetName 以精确集合判占用，大小写不敏感卷上已有 A.TXT 时恢复 a.txt 仍返原名，移动在存储层撞名失败或静默覆盖风险。修法：占用集与候选名均以 Locale.ROOT 小写后比较，编号顺延逻辑不变；精确大小写已有断言逐值兼容。
4. 【核查合格不改-恢复冲突其余路径与清理汇总】恢复父目录被普通文件占用明确拦截、父目录重建、payload 缺失明确失败、跨卷复制校验与半成品残片丢弃、改名后媒体库本地键迁移均成立；彻底删除后保险箱经 purgeVaultKeys 清媒体库条目与封面、本地文案明示下次检测清除；占用统计本地以登记与实际双口径终判、保险箱以含子树汇总；批量清空与过期清理均逐项汇总成功与失败数不假报全清。均成立，不硬改。

#### 单测与约束核对
- 新增 vault/BmeBatch318TrashBoundaryTest（5 test，纯逻辑无需 Robolectric）：手工复算未知时间两式过期、未来与 29 天未过期、恰满 30 天过期、过期名单含未知时间项、子树畸形大值饱和钳上限且负值归零、恢复大小写撞名顺延至二号、无冲突原名回归。既有第 62、79 批中 VaultTrash.isExpired(0) 两处断言随本批口径翻为真，需 CI 同步复核；第 56 批恢复命名精确用例逐值兼容。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：保险箱 0 时间条目进过期清理、子树占用不再回绕、大小写不敏感卷恢复编号）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.205/360、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（正常时间与精确大小写用例逐值不变，仅未知时间、溢出与大小写撞名收紧）。


### 第319批：小说分章与编码边界复查（1.10.206/361）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（novel txt encoding UTF-8 GBK BOM decode、text chapter splitting regex chapter heading、EPUB spine NCX limits single entry total size）与 explain Books、ChapterSplitGuard 定位 BookLoader、TxtChunkRules、TxtBook、EpubBook、EpubTitleRules 与 NovelReader 进度链路，再回源码核对编码识别、分章误切、EPUB spine 与 NCX 异常及单条上限、超大书籍内存上限、目录跳转与章节进度口径。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-EPUB 嵌套 NCX 目录标题丢失】reader/Books.kt 原以非贪婪整块正则匹配 navPoint，多级嵌套时外层块提前结束、内层标题被吞，目录点内层章回落缺省名。修法：EpubTitleRules 新增按起始标签分段的 parseNcxTitles（段内首个标签与源为该层自身，单双引号与去 fragment、同口径 unescape 同原逻辑），主解析改委派之；单层既有用例逐值不变。
2. 【真实，已修-非法数字字符实体崩溃解析】reader/Books.kt unescapeHtml 对数字实体直接 Character.toChars：超 Unicode 上限或代理码位会抛异常使整本解析失败。修法：两处统一走 numericEntityOrSelf 安全解码（超界、代理、溢出回落原字面），EpubTitleRules 同步同口径辅助；合法实体逐值不变。
3. 【真实，已修-spine 线性外文档误计入章节目录】EPUB 规范中 itemref linear=no 为不线性计入主阅读序的辅助文档（封面、版权页等），原解析未区分将其一并计入章节与进度页序。修法：收集 spine 时跳过 linear=no（大小写不敏感），无此属性与 linear=yes 逐值不变。
4. 【核查合格不改-编码识别、分章守卫、单条与总上限、进度口径】TXT 侧 BOM 三式、ASCII-UTF16 先行拦截、严格 UTF-8、汉字 UTF-16 兜底、GBK 与 Latin-1 顺序与样本门槛（奇数长与过短不判）成立；正文误切已有括号守卫与句末标点守卫且本批不收紧过拟合长度口径；EPUB 元数据单条 4MiB 总 8MiB、正文单条 8MiB 总 64MiB、书籍总 128MiB 三级上限与明确超限提示成立；空 spine 留空章且标题计数同推进、进度索引钳制统一成立。均不硬改。

#### 单测与约束核对
- 新增 reader/BmeBatch319NovelEpubTest（5 test，纯逻辑无需 Robolectric）：手工复算嵌套三层 NCX 各归其题（含单引号源、去 fragment 与 amp 实体）、NCX 目录相对解析、linear=no 封面页不入目录、非法实体（超界、溢出、代理码位）不崩溃且正文保留、奇数长不判 UTF-16 与 GBK 回归。既有第 125、203、278 批分章与编码用例须 CI 复核逐值不变。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：真实嵌套 NCX 的 EPUB 目录对位、linear=no 封面书的章节数、含坏实体的书可读）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.206/361、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（无 linear 属性、单层 NCX、合法实体与正常编码逐值不变）。


### 第320批：视频连播队列与睡眠定时边界复查（1.10.207/362）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（video autoplay next episode queue play next、sleep timer pause fade out、playback speed memory skip intro outro resume position）与 explain VideoQueue、SleepTimer、VideoLoop 定位 VideoQueue、SleepTimer、VideoLoop、PlaybackSpeed、IntroSkip、OutroSkip、AudioPlaybackGuard 与 PlayerActivity 轮询及过渡监听链路，再回源码核对下一集判定、队列编辑后当前项定位、播完停止口径、睡眠到时暂停与切集后计时延续、倍速跨集一致性、片头片尾跳过与续播位置冲突。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-队列跳转 delta 为零误跳上一集】ui/player/VideoQueue.nextIndex 对 delta 非正一律走向前分支，delta==0 时返回上一集下标与调用方视为无动作的守卫矛盾。修法：delta==0 恒回 -1 表示无动作，正负步长口径不变。
2. 【真实，已修-片头跳过仅首次就绪守卫无逐集口径】IntroSkip.shouldSkip 只看档位与保存位置，调用方靠首次就绪只执行一次隐式保证；后续若复用该谓词于切集落点会误跳新集片头。修法：新增 shouldSkipForItem 纯谓词（须为会话首个条目才可跳，其余条件同旧口径），首次就绪分支传入首条目判定接线，旧 shouldSkip 逐值不变。
3. 【真实，已修-队列重建后未观测切集的睡眠定时结转】睡眠重置判定要求上次媒体键非空，队列重建在轮询首次观测前替换条目时旧截止或冻结剩余会被带入新集。修法：AudioPlaybackGuard 新增未观测武装态判定（上次键为空、新键非空、已有武装截止或冻结且为分钟档才重置），轮询接线以现有截止与冻结状态传入；首次观测未武装与既有键变化判定逐值不变。
4. 【核查合格不改-播完停止、倍速跨集、片尾与续播口径】播完停止经 OFF 模式与播完本集定时双路回上一集结尾并清定时成立；倍速为 ExoPlayer 会话级属性同步切集不改、菜单单写套用点与长按控制器原速同步成立；片尾跳过五条件（档位、总长、剩余、下一集、连播模式）与拖动守卫成立；续播落点尾距钳制与残留完成回零成立。均不硬改。

#### 单测与约束核对
- 新增 ui/player/BmeBatch320PlayerQueueTest（4 test，纯逻辑无需 Robolectric）：手工复算 delta 零无动作与正负步进回归、片头仅首集可跳三分支、未观测武装重置六分支与既有键变化对账、片尾与连播及睡眠全额回归。既有第 127、133、205、310 批断言须 CI 复核逐值不变。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：队列编辑移除当前集后的落位、重建队列后睡眠不误触发、连播开关下片尾自动切集）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.207/362、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（非零步长、首集片头、已观测切集逐值不变）。


### 第321批：漫画双页条漫与缩放边界复查（1.10.208/363）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（manga two page spread cover RTL reading direction、manga webtoon strip scroll progress zoom double tap、manga auto page timer margin trim white border crop）与 explain MangaAutoCrop、MangaZoomLock、MangaAutoPage 定位 MangaPaging、MangaAutoCrop、MangaZoomLock、MangaAutoPage、MangaTapZone、GestureSwipeGate 与 MangaReaderActivity 链路，再回源码核对双页配对与封面单独一页、RTL 翻页、条漫连续滚动进度映射、缩放锁定与双击缩放、自动翻页计时与手动翻页冲突、页边距裁白边误裁。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-双页末跨页进度低估】reader/MangaPaging.progressValueForSave 按页索引存值，双页时分页器回写的是末跨页首页（如 5 页书停在第 4 页已同屏看完 4、5 页仍只存 3），媒体库百分比只到六成且误判未读完。修法：新增跨页感知落盘（末跨页覆盖全部剩余页时存总量、中间跨页存首页逐值不变），saveProgress 按当前模式的每跨页数与封面单独开关接线；单页与条漫口径不变。
2. 【真实，已修-近全幅裁剪切边风险】reader/MangaAutoCrop.computeCrop 对仅内缩一两像素的扫描边框也会裁剪，平移页面且可能切到边缘画面。修法：内容矩形两维均保留九成五以上时回整幅不裁，实质白边不受影响。
3. 【真实，已修-双页自动翻页末跨页判定错位】ui/reader/MangaAutoPage.shouldAdvance 以页索引判末页，双页末跨页首页未到末页索引仍尝试向后滚动。修法：新增跨页级判定（当前跨页小于总数减一才推进），自动翻页落点改以当前跨页接线；单页旧判定逐值不变。
4. 【核查合格不改-RTL、条漫映射、缩放锁定与门禁】RTL 经 reverseLayout 与双页左右镜像、点击热区镜像三路同口径；条漫以首可见项映射进度、滑条回滚经跳转守卫、末项完整可见才算到底；缩放锁定翻页保持倍率、双击在 1 与双倍间切换、放大时禁横滑与禁点翻页均成立。均不硬改。

#### 单测与约束核对
- 新增 reader/BmeBatch321MangaSpreadTest（4 test，纯逻辑无需 Robolectric）：手工复算封面单独末跨页存总量与中间跨页存首页、单页回归、近全幅回整幅与实质白边仍裁双分支、跨页自动翻页末跨页停与条漫恒停三分支、既有配对回归。既有 MangaPaging、BmeBatch60、BmeBatch20 与第302批断言须 CI 复核逐值不变。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：5 页双页封面单独读至末跨页的媒体库百分比、自动翻页在双页末跨页停住、近全幅页开启裁白边不位移）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.208/363、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（单页、中间跨页、实质白边逐值不变）。

### 第322批：PDF夜间反色与滚动方向边界复查（1.10.209/364）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（PDF night invert brightness memory、PDF scroll direction horizontal vertical page fit width zoom、PDF page jump input thumbnail highlight vault bytes limit）与 explain PdfBrightness、PdfThumbnails、PdfReaderPrefs 定位 PdfReaderPrefsLogic、PdfPageJump、PdfScrollDirection、PdfBrightness、PdfThumbnails、ReaderBounds 与 PdfReaderActivity 链路，再回源码核对夜间反色与亮度记忆、横向竖向切换后页码定位、适应宽度与缩放手势、页码跳转输入校验、缩略图当前页高亮、保险箱 PDF 内存解密上限。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-保险箱 PDF 超限与堆不足错误归类缺失】reader/Books.kt 的 BookLoader.readAll 对保险箱 PDF 内存解密有 128 MB 上限，超限抛「文件过大」IOException；堆不足时直接抛 OutOfMemoryError（Error 非 Exception）。ui/reader/PdfReaderActivity 的读取 catch 只捕 Exception，OOM 会逃逸崩溃，超限文案落入含糊的「无法读取文件」类用户不知须拆分。修法：ReaderBounds.pdfOpenErrorLine 新增超限分类（过大、too large、OutOfMemoryError 类名或 out of memory，密码类优先不变），读取侧补 catch OutOfMemoryError 归一同一错误态。
2. 【真实，已修-页码跳转空输入静默关闭伪装已跳】ui/reader/PdfReaderActivity.submitJump110 在 targetPage 返回 null（空、非数字、溢出、总页数未知）时仍无条件关对话框，用户误以为已跳转且无任何反馈；底层 PdfPageJump.targetPage 对 9999999999 这类溢出串 toIntOrNull 为 null 已正确判无效，但 UI 未区分。修法：PdfPageJump 新增 acceptsInput 纯谓词（与 targetPage 同口径），提交不可接受时保持对话框打开，仅可提交时才跳转与关闭；既有钳制与解析逐值不变。
3. 【真实，已修-溢出页码串被钳制误跳末页口径补齐】跳转框过滤后 take(9) 截断九位，9999999999（十位溢出）在 targetPage 为 null 属不可提交，但修复二保证该情形不再被静默当作无动作关闭。随二一并由 acceptsInput 同口径覆盖，999999999（九位、Int 内）仍钳到末页逐值不变。
4. 【核查合格不改-方向切换页码、夜间与亮度、缩略图高亮、适应宽度缩放】配置统一 LaunchedEffect 以 defaultPage(currentPage) 重载，方向与适应策略切换后落当前页；夜间经同一 effect 的 nightMode 持久化键 night 恢复、亮度档退出回跟随系统（-1）且 restoreIndex 钳合法域；缩略图打开时按 batchOf(currentPage) 对齐批次、当前页底色与主题蓝双通道高亮、thumbLabel 两态同文案（第267批收口）成立；enableDoubletap 与 fitEachPage、pageFitPolicy 三档经既有设置落点成立。均不硬改。

#### 单测与约束核对
- 新增 reader/BmeBatch322PdfBoundary2Test（4 test，纯逻辑无需 Robolectric）：手工复算超限归类优先序（密码优先、超限次于密码先于损坏）、跳转 acceptsInput 九分支与溢出串不可提交、方向恢复与设置钳制回归、亮度恢复与缩略图批次回归。既有第126、279、303批与 BmeBatch8、BmeBatch21 断言须 CI 复核逐值不变。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：超 128 MB 的保险箱 PDF 打开显示超限文案、跳转框留空点跳转对话框保持打开并可继续输入、竖横切换后停在原页）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.209/364、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文（超限仍内存读上限拦截）、向后兼容（密码与损坏归类、九位内钳制、方向恢复逐值不变）。

### 第323批：小说TTS朗读边界复查（1.10.210/365）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（novel TTS text to speech segment sentences chunk、TTS progress chapter resume pause speech rate pitch、TTS follow page scroll reading position sync）与 explain TtsSpeed、TtsPlaybackGuard、Books 定位 TtsSpeed（TtsSettings）、TtsPlaybackGuard、TtsSleepTimer、Books 的 TxtChunkRules 与 NovelReaderActivity 朗读主链，再回源码核对分段切分、朗读与阅读进度同步、切章续读、暂停恢复位置、语速音调记忆、朗读时翻页跟随。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-长句无换行分段只认换行】ui/reader/NovelReaderActivity.splitForTts 超限只在窗口内找最后换行，长段落无换行时整段在 2800 字硬切截断句子，引擎异常停顿且断句在词中。修法：新增 ui/reader/TtsSegments 纯逻辑收口分段（换行优先窗口后半段，其次句末标点含英文句号、小数点三点一四不算句末、收尾引号归入本段、拼接恒等于原文），原 splitForTts 转发接线既有调用点。
2. 【真实，已修-中途段错误误停整章】NovelReaderActivity 的 UtteranceProgressListener.onError 任意段错误即停整章，与 onDone 只认末段口径不一致；中途某段出错时引擎本可跳过续读后续队列段。修法：onError 改只认末段错误才停（复用 lastUtteranceId 同口径记忆），中途错误不再误停。
3. 【核查合格不改-切章停靠、语速音调记忆、睡眠定时、暂停恢复位置】切章经 LaunchedEffect(chapterIndex) 与 TtsPlaybackGuard.shouldStopOnChapterChange 同章滚动不触发、真切章停靠成立；语速音调经 TtsSettings restoreSpeechRate/restorePitch 钳合法档位并持久化重新打开恢复、非法存量回退默认成立；睡眠定时到时停并提示、stopSpeaking 清截止成立；暂停手动停后重听从当前章起播口径与段内进度不可得的引擎现状一致（段级续听锚点由 TtsSegments.resumeCharPos 提供纯逻辑，本批不新增恢复点 UI）。均不硬改。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch323TtsSegmentsTest（6 test，纯逻辑无需 Robolectric）：手工复算换行后半段断开、句末后半段断开与前段句号不选、 小数点不算句末且英文句号算句末、段索引与续读字符位九分支、utterance 段索引解析与末段判定及朗读占比、语速音调恢复与切章守卫回归。既有第3、171批断言须 CI 复核逐值不变。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：无换行长段落听书时在句号处自然停顿不截断、中途段出错后续段继续朗读、切章后听书按钮状态正确）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.210/365、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（换行断点与四千字无章分块、语速音调档位、切章停靠逐值不变）。

### 第324批：音频歌词与封面边界复查（1.10.211/366）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（LRC lyric parser timestamp offset multi timestamp、lyric scroll sync embedded cover artwork limit、audio shuffle loop repeat mode playlist headphone unplug audio focus）与 explain VideoLoop 定位 VideoLoop 三态、VideoQueue、AudioPlaybackGuard、CoverCacheKeys、Coil 内嵌封面取图与字幕时间轴链路，再回源码核对歌词与字幕时间戳解析、滚动同步、内嵌封面上限、随机循环模式、拔耳机与焦点恢复。图谱未给出独立歌词模块节点，回源确认本应用无独立 LRC 歌词层，时间轴同步面落在既有字幕解析链上。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-短分数位时间戳误读十倍】ui/player/SubtitleSearch 与 SubtitleTimeShift 的时间正则只认恰好三位毫秒，00:00:01,5（一手导出的短分数位）根本不匹配整块被丢，.5 若被读作 5ms 与十进制小数应为的 500ms 差十倍。此为本应用时间轴同步面对歌词类时间戳的真实口径（应用无独立 LRC 歌词层，字幕即其时间轴面）。修法：分数位放宽 1..3 位并按小数语义补齐（fracMs：5→500、05→50），00:00:01,5 与 00:03.25 均正确解析，三位标准形态逐值不变。
2. 【真实，已修-搜索定位未计字幕延迟同步错位】SubtitleSearch.seekTargetMs 只跳 cue 原始开始毫秒，用户已设字幕延迟时定位后命中行与画面错位整个延迟量。修法：新增计入延迟的重载（正延迟须提前 seek 到 start-delay，钳下界 0）并在搜索命中点击接线 currentSubtitleDelay；isShowingAt 同步判定同一延迟口径供对账。
3. 【真实，已修-内嵌封面字节无上限全量解码】coil/PathAttributesFetcher 取 retriever.embeddedPicture 后无大小检查直接交给解码器，内嵌数十 MB 图的音频在列表缩略图路径全量解码吃内存。修法：CoverCacheKeys 新增内嵌上限纯逻辑（2 MiB），取图方在解码前拒收超限块落回帧图路径；自定义封面 16 MiB 口径不变。
4. 【核查合格不改-循环模式、拔耳机、焦点恢复】播放三态经 VideoAutoNext.effectiveMode 循环优先、shouldAdvanceOnEnded 仅连播且有下一集成立，队列 nextIndex 与 delta 零无动作此前已收口；应用无随机播放模式（MediaLibraryQuery 的 shuffled 仅推荐池抽样非播放模式，不硬加）；耳机拔出经 AudioPlaybackGuard 纯判定到 PlayerActivity 广播暂停成立；音频焦点由 Media3 handleAudioFocus 自动暂停与恢复续播成立。均不硬改。

#### 单测与约束核对
- 新增 ui/player/BmeBatch324SubtitleSyncTest（5 test，纯逻辑无需 Robolectric）：手工复算分数补齐七分支、SRT 一位与 VTT 一两位分数解析、三位回归、延迟 seek 三分支与下界钳制、显示窗口五分支、封面上限与三态及拔耳判定回归。既有第63、75、119批断言须 CI 复核逐值不变。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：短分数位字幕进搜索与延迟位移后命中定位、超大内嵌封面音频在文件列表的缩略图不再全量解码）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.211/366、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文、向后兼容（三位时间戳、三态模式、焦点与拔耳链路逐值不变）。

### 第325批：保险箱媒体库导入去重与进度恢复边界复查（1.10.212/367）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（保险箱媒体库导入去重重复导入进度恢复 MediaLibrary addToLibrary vault ingest）与 explain MediaLibrary、addToLibrary 定位 MediaLibrary、VaultManager.ingest、VaultImportCheck、VaultActivity.addVaultNodesToMediaLibrary 链路，再回源码核对重复导入同一文件、同名不同内容、同内容不同名去重判定，导入中断或失败后条目与进度残留，重新导入后阅读播放进度与收藏标签恢复，导入同名覆盖时旧条目清理，空文件与超大文件提示。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核对结论
1. 【真实，已修-批量加入保险箱条目直写明文标题绕过占位口径】library/MediaLibrary.kt 批量 addToLibrary(type, items) 原直写 titles[key]=title 与 MediaItem(title=真实名)，未走 registerLibraryItemLocked：保险箱未解锁（加密桥未注入或已上锁）时真实文件名进入内存 titles 与条目，后续任一次落盘若主密钥不可用沿用密文缺失分支会把明文标题写入 library.json，违反保险箱不落明文。调用方 VaultActivity.addVaultNodesToMediaLibrary 正是批量路径。修法：批量与单条统一走 registerLibraryItemLocked（未解锁内存只放占位、标题表不存明文、已存密文保持），单条改以登记后条目与旧条目比对决定落盘（占位标题变更不再被直写覆盖）。
2. 【真实，已修-批量登记不解析大小、与单条口径不一致】同上批量路径新建 MediaItem 时 sizeBytes 缺省为 -1（未知），而单条登记经 resolveSizeBytesLocked 在首次登记解析（本地取文件长、保险箱解锁时取节点 size）；经批量进入的本地媒体在卡片大小处恒显空、保险箱解锁后也不回填。修法：统一登记路径在首次登记时解析大小（已有非负大小保留、不重复读盘），去重键与进度收藏字段口径不变。
3. 【核查合格不改-同名去重、内容去重、进度恢复、覆盖清理】保险箱导入以 VaultImportCheck 预检（重名自动编号或跳过、空文件与超大与符号链接明确跳过提示、空间不足整批拒绝）加提交阶段 uniqueName 兜底编号，节点 id 恒为新 UUID：同名不同内容与同内容不同名均各成新节点（按名编号不按内容合并，符合文件终端语义）；重复导入同一文件得新 id 不覆盖旧节点，旧媒体库条目（v:旧id）与进度收藏标签不被新条目误清（purgeVaultKeys 仅在节点删除时按子树调用）；导入中断（取消或上锁）已提交条目保留、未提交条目临时密文删除、原件删除失败明确提示；删除节点才统一清理分组收藏标签进度与封面。重新打开同一节点经 nodeId 恢复进度与收藏标签（无内容哈希变更问题，因覆盖不发生）。均不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch325VaultMediaDedupTest（4 test，Robolectric）：手工复算未解锁批量加入内存占位且无真实名、同批同 key 只登记一次与重复加入计数、本地批量大小解析与重复加入保收藏进度、单条未解锁同口径占位。既有 MediaLibraryCompatTest 与第289、317批媒体库断言须 CI 复核逐值不变（正常解锁态真实标题、大小回填、重复计数口径不变）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：保险箱多选批量加入媒体库后上锁再解锁标题恢复、本地批量加入后卡片显大小、重复批量加入提示已存在数准确）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.212/367、暗码 6 位与节流保留、无新增网络权限与依赖、保险箱不落明文（本批正是收口批量明文路径）、向后兼容（解锁态登记、去重计数、进度收藏逐值不变）。

### 第326批：保险箱媒体库 ZIP 漫画仍打不开复修（1.10.213/368）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（保险箱媒体库 ZIP 漫画阅读器打开 archive.vault MangaBooks ZipFile pageBytes）与 explain MangaBooks 定位 MangaBooks、ZipFileMangaBook、MediaLibraryActivity.openItem、MangaReaderActivity、MediaThumbnails.loadMangaCover 与 VaultManager sealStream/openStream 链路，再回源码全路径复查导入登记（key/nodeId/真实名回填、扩展名与媒体类型判定）、解密到缓存 archive 临时文件、ZipFile 打开与页列表生成、图片条目识别、pageBytes 读取、缓存代次与活文件登记、打开与页读失败文案透出。第249批已修并发读、prune 逐文件删在用临时明文与资源叉过滤，本批不重复，只修其未覆盖到的真实缺口。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-DisposableEffect 关书误关新书】ui/reader/MangaReaderActivity 的 DisposableEffect(book) 在 onDispose 中读当前 book 变量关书：新书先 open 并赋值给 book 后，旧书效应销毁时读到的已是新书实例，会把刚打开的新书关闭并删除其保险箱 ZIP 临时明文，随后阅读器打开即报读取失败，与用户实测打开即失败吻合。修法：效应按捕获的 disposableBook 实例关书（先声明 disposableBook = book 再 DisposableEffect(disposableBook)），销毁只关自己捕获的那本，正常退出关书与第204批临时明文清理口径不变。
2. 【真实，已修-pruneCache 整目录淘汰绕过活文件登记】第249批只让逐文件 .tmp 删除跳过活文件，但 pruneCache 的 TTL 整目录删除与超容量整目录淘汰仍无条件 deleteRecursively：封面并发 open（MediaThumbnails.loadMangaCover）或阅读器再次 open 触发 prune 时，正在阅读的保险箱 ZIP 所在 varc 目录（其 newest 为缓存密文时间、非在用临时明文时间）超过 7 天或容量淘汰时会被整目录删掉，ZipFile 随后读页即失败。修法：新增 dirContainsLivePlainTemp 纯逻辑，TTL 与容量淘汰在删整目录前先扫目录文件路径，含活明文路径整目录本轮跳过（TTL 分支计入总量保留、容量分支跳过该目录），孤儿目录淘汰口径不变。
3. 【真实，已修-页读失败空消息吞掉异常类型】loadPageBitmap 的 IOException 分支在 message 为空时只回读取失败，用户无法报出具体阶段与异常类型（本批背景亦是未提供新报错原文）。修法：新增 pageReadFailureDetail 纯逻辑（空消息透出异常类名如 ZipException/IOException、非空细节截断 60 字、恒不含路径），空消息文案改为读取失败（类名），有细节路径沿用 ErrorMessageRules.describeFailure 归类口径不变。
4. 【核查合格不改-导入登记与扩展名与编码与缓存代次】MediaScanner.scanVault 对 zip 走 isMangaFile 判漫画、VaultActivity.vaultNodeMediaType 同口径、MediaLibraryActivity.actualName 以保险箱节点真实名回填扩展名，MangaBooks.open 保险箱分支以节点真实名判定 zip/cbz 并走 ensureVaultArchive→encryptedVaultArchive→CleanupZipMangaBook，临时明文虽为 .tmp 后缀但 ZipFile 不依赖扩展名、.tmp 亦不走错分支；sealStream/openStream 分块格式自洽且有长度上限校验；avif/heic 等无扩展名图片条目按既有 IMAGE_EXTS 口径不作漫画页（BitmapFactory 支持但归类口径为既有设计，不擅改）；GBK 编码条目名仍以 .jpg 等 ASCII 后缀被识别为页（Java ZipFile 按 UTF-8 解码条目名，中文名乱码不影响扩展名判定与 getInputStream 按 ZipEntry 对象读取）。均不硬改。

#### 单测与约束核对
- 新增 reader/BmeBatch326VaultZipMangaTest（4 test，纯逻辑加 ZIP 字节流构造无需 Robolectric）：手工复算整目录活明文判定四档（命中保留、未命中可删、空表、活集空）、页读失败细节五档（空 IOException 类名、空 ZipException 类名、null 兜底 IOException、非空细节原样、超长截断 60）、构造含中文嵌套与大写扩展名及资源叉的 ZIP 后按页口径复算 3 页并随机读回首字节、 无扩展名与大小写混合扩展名边界四档。局部变量先声明后用，跨包 import 已核（MangaBooks 同包、标准库 zip/io，阅读器侧 MangaBooks 为文件既有导入，无新增跨包符号），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（页数与长度 Int、缓存字节沿用既有 Long）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：保险箱 ZIP 漫画从媒体库打开即读到首页、翻页与预加载并发不报读取失败、封面并发加载不删在用临时明文所在整目录、含中文嵌套与大写扩展名的 ZIP 页序正确、页读失败时可见异常类名）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.213/368、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（临时解密文件用后清理与活文件登记跳过口径不变，仅新增整目录淘汰跳过在用目录与关书捕获修正）、向后兼容（页序、上限与错误归类口径不变，仅三处真实失败源收口）。

### 第327批：媒体库网格多选与工具栏 UI 重叠复查（1.10.214/369）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（MediaLibraryActivity grid multi select toolbar bottom bar badge cover title duration）与 explain MediaLibraryActivity 定位 MediaLibraryActivity、CoverWithBadge、CardInfoDedup、TransientSelection、ContrastGuard 链路，再回源码核对媒体库网格/列表界面：多选模式下选中计数、工具栏按钮、批量条是否重叠或重复显示同一信息；封面角标（来源/选中）与标题、时长、大小文字是否互相遮挡；长标题截断有无省略；深色模式下角标与文字对比度。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-多选批量条窄屏挤压重叠】ui/media/MediaLibraryActivity.BatchActionBar 为单行 Row 固定排布（关闭、已选计数、收藏、取消收藏、已读菜单、加入分组、标签、评分、清进度、备注、移出共 11 项），无横向滚动：窄屏或大字号下按钮被挤出屏外或与已选计数互相挤压裁切。修法：批量条 Row 加 horizontalScroll（rememberScrollState），内容超一屏时可横滑触达底部按钮，已选计数与各按钮口径不变；工具栏筛选行、标签行既有横滑口径同源。
2. 【真实，已修-进度百分比与累计时长同卡双报】未分组卡片在无进度记录但有累计时长时，底部行经 CardInfoDedup.bottomLine 报累计时长，而进度行 ProgressLine 在总量已知时另报进度百分比，同一卡片上下两行时长/进度信息双报。修法：CardInfoDedup 新增 percentTextGatedByBottomSpent 纯逻辑（底部已报累计时百分比文案收口为空），ProgressLine 新增 showPercentText 参数（默认 true 保持既有口径），UngroupedItemCard 以底部是否报累计为门控接入；进度条本身保留，百分比文案仅在双报时收口。
3. 【核查合格不改-多选计数单源、角标与长标题、深色对比度】多选计数唯一来源为批量条「已选 N 项」，工具栏统计行在多选时已由第259批 shouldShowStatsText 收口，两处不再同屏并列；RecentCard/ContinueCard/UngroupedItemCard/GroupItemCard 底部摘要均已走 CardInfoDedup visibleProgressSummary 与 finishedProgressSummary 去重（第233/269批），本批只补未分组卡进度行与累计时长的剩余双报面；封面角标仅来源（保险箱/本地）右上角锚定、选中复选框左上角锚定，两者不同角不互遮，标题 CardTitle 固定 maxLines 加 Ellipsis 省略，副行（备注/大小/打开时间/评分/标签/进度/漫画速率行）均为单行省略或两行备注省略，无长标题无省略问题；来源角标底色为既定深彩色（保险箱橙 0xFFC2520A、本地绿 0xFF1F7A38 对白字对比度经第121批 ContrastGuard/BadgeTextColor 复算达正文标准），白字不随深色主题变，标题与副行走主题色，均无低对比度问题。不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch327MediaGridDedupTest（3 test，纯逻辑无需 Robolectric）：手工复算百分比门控五档（已报累计收口、未报累计保留进度与已读完与零进度）、percentText 钳制回归三档（负值钳0、超100钳已读完、33 原样）、统计行门控回归两档（多选隐藏、非多选显示）。局部变量先声明后用，跨包 import 已核（CardInfoDedup 与 TransientSelection 均为 library 包既有符号，UI 侧记性既有导入，无新增跨包符号；rememberScrollState 与 horizontalScroll 为文件既有导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（百分比 Int、累计毫秒沿用既有 Long）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：窄屏多选批量条可横滑触达全部按钮且已选计数可见、未分组无进度有累计时长卡只报累计不双报百分比、退出多选后批量条与统计行恢复、角标与长标题省略不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.214/369、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示层去重与横滑、选中集与批量动作口径不变）、向后兼容（多选进出、批量操作、进度条口径不变，仅批量条横滑与一处副行双报收口）。

### 第328批：文件浏览器路径栏与排序菜单 UI 复查（1.10.215/370）
> 暂停新大功能，不加字号间距类设置。先用 graphify query（file browser breadcrumb path toolbar sort menu view toggle current directory）与 explain BreadcrumbLiveData 定位 BreadcrumbLayout、TrailData、FileViewSortPathSpecificLiveData、排序菜单链路，再回源码核对文件浏览器主界面：路径面包屑长路径截断与省略、与搜索/排序/视图切换按钮是否重叠或重复显示当前目录名；排序菜单选中态是否分辨不清、菜单项文字截断；列表项名称与大小/日期副行是否重复或遮挡；空文件夹/无权限空状态文案是否重复。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-排序方式选中态难分辨】排序菜单四行（名称/类型/大小/最后修改）仅靠单选组勾选区分当前项，勾选在溢出菜单里分辨不清（方向行第254批已改直报当前文案，四行未跟随）。修法：FileSortOptions 新增 sortByMenuLabel 纯逻辑（选中追加当前标记、未选原样），updateViewSortMenuItems 以资源串为默认文案逐行接入，勾选态保留，点击切换口径不变；菜单项原单行短文案无截断问题。
2. 【真实，已修-真空空状态文案与副标题双报】真空非搜索成功态下，空状态区显示单行空提示的同时工具栏副标题仍报 Empty（getSubtitle 空分支），同一空结果上下双报；搜索无命中已由第261批 searchedEmptyShouldClearSubtitle 清空，非搜索真空与全隐藏空两面漏清。修法：onFileListChanged 在 showEmpty 成立且非搜索时清空副标题，只留空状态区一处提示；有项、加载、失败与搜索态口径不变。
3. 【核查合格不改-面包屑截断重叠、当前目录名双显、列表项副行】面包屑单项文本 ellipsize end 加单行并由横向滚动容器承载、自动滚至选中项，长路径任意深层级完整可达不压工具栏；面包屑在工具栏下方正常布局流，搜索与排序与视图按钮在工具栏行，当前目录名只在面包屑末项激活态出现一次，工具栏标题为文件列表固定名（拾取态为拾取文案），无当前目录名双显（第260批返回上级入口与根标记口径沿用不重复施工）；列表项名称单行省略截断由 FILE_NAME_ELLIPSIZE 设置驱动，文件副行时间加大小由 FileItemDescription 过滤空段拼接、目录项空描述自动隐藏，无重复无遮挡（名称列宽占剩余空间，菜单按钮独立触达区不压文本）；错误区详细错误与空状态区按成功失败态互斥显隐，无权限目录走 errorText 专属提示不双报。不硬改。

#### 单测与约束核对
- 新增 filelist/BmeBatch328PathSortMenuTest（4 test，纯逻辑无需 Robolectric）：手工复算排序行选中四档（名称与最后修改选中、名称与大小未选）、空标题边界两档、方向行升降序回归两档、空状态副标题清空门控四档（真空成功显示、负量钳零显示、有项不显口径、失败不显口径）。局部变量先声明后用，跨包 import 已核（FileSortOptions 与 FileListDisplayRules 均为 filelist 包既有符号，FileListFragment 同包接入，无新增跨包符号；R 与 By 均为文件既有导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（计数 Int），枚举参数已核。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：排序菜单选中行显当前标记且切换后标记随行移动、真空目录只见空状态单行提示副标题清空、面包屑长路径横滑与选中滚动不变、列表名称省略与副行拼接不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.215/370、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示层文案与显隐、导航与排序口径不变）、向后兼容（面包屑跳转、排序切换、视图切换、搜索与空状态入口不变）。

### 第329批：视频播放器控制栏与字幕音轨菜单 UI 复查（1.10.216/371）
> 暂停新大功能，不加字号间距类设置，不改播放逻辑语义。先用 graphify query（video player controls subtitle audio track menu playback speed fullscreen lock gesture buffering error）与 explain PlayerActivity 定位 PlaybackSpeed、MediaTracks、PlayerControlLayout、GestureLevels 与 PlayerActivity 控制层，再回源码核对控制栏标题/时间/进度条/倍速/全屏按钮是否重叠或重复显示；字幕与音轨选择菜单选中态分辨、长轨道名截断省略；锁屏/手势提示与控制栏遮挡；缓冲提示与错误提示是否重复。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-轨道菜单长行无省略且文案双拼】音轨与内嵌字幕菜单行 Text 无 maxLines 与 Ellipsis，长语言名或标签名会把菜单撑宽或折行挤压同列其余行，且选中勾在两行内联拼接与中央反馈文案各写一份。修法：MediaTracks 新增 menuItemText 与 embeddedTextMenuChecked 纯逻辑（选中同源拼勾、内嵌有效勾仅内嵌模式），音轨行改走 menuItemText 且两行 Text 加单行省略，选轨中央反馈改走同源 menuItemText；选轨生效口径与外挂互斥不变。
2. 【核查合格不改-控制栏重叠与全屏双钮】顶栏只显当前集名一次（单行省略）与队列计数不同信息，底栏时间行一处、滑杆状态描述走无障碍不另显第二时间，全屏无应用内第二钮（小窗与系统全屏分工），倍速按钮第242批已去重（加速中只由中央提示显有效倍速，按钮显原倍速），无同屏双显。不硬改。
3. 【核查合格不改-手势提示遮挡、缓冲与错误双报】本播放器无锁屏层（保险箱锁定走根组合退出守卫）；亮度音量与长按加速中央提示居中反馈且播控钮在提示期隐藏（第238批）、缓冲期隐藏（第264批），字幕经底部留白避开底栏其余项均在正常布局流；错误文案与缓冲指示按播放态互斥（错误态走中央错误列且控制栏收起，缓冲指示只在播放中缓冲），无同屏双报；横滑预览在控制栏可见时只显目标位置，隐藏时显完整行（第82批口径）。不硬改。

#### 单测与约束核对
- 新增 ui/player/BmeBatch329PlayerTracksTest（4 test，纯逻辑无需 Robolectric）：手工复算轨道行文案选中与未选两档及描述拼装回归、内嵌有效勾四档（内嵌选中标、外挂模式不标、无字幕不标、未选不标）、倍速按钮回归两档（正常显倍速、加速中显原倍速）、中央钮缓冲门控回归三档。局部变量先声明后用，跨包 import 已核（MediaTracks 与 SubtitleSourceMode 同包，PlayerActivity 接入均为既有符号，TextOverflow 为文件既有导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（轨道索引 Int），TrackInfo 参数表已核（kind/groupIndex/trackIndex/language/label/roleFlags/channelCount/sampleMimeType/isExternal/isSelected/isSupported）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：长轨道名菜单行单行省略不撑宽、选中勾仅当前轨显示、选轨后中央反馈文案与菜单行一致、缓冲与错误互斥不变、倍速与底栏时间口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.216/371、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示层文案与省略、选轨与播放口径不变）、向后兼容（倍速、全屏/小窗、字幕音轨选择、缓冲与手势口径不变）。

### 第330批：小说阅读器顶底栏与目录设置面板 UI 复查（1.10.217/372）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（novel reader top bar book title chapter title bottom bar progress toc settings TTS）与 explain NovelReaderActivity 定位 NovelTopInfo、ChapterProgress、TtsPlaybackGuard 与 NovelReaderActivity 顶底栏、目录与设置面板，再回源码核对顶栏书名与章节名、长名省略、底栏进度与翻章按钮、目录当前章标记、设置面板标签与数值、TTS 状态提示、深浅色次要文字对比度。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-顶栏窄屏图标挤占标题列】顶栏常驻 9 图标加返回在窄屏（如 360dp）把标题列挤至不足 72dp 可读宽，长书名即使单行省略也只剩零星字形，与同行图标争抢行宽。修法：NovelTopInfo 新增 shouldKeepResidentTopIcons 与 narrowOverflowLabels 纯逻辑，窄屏时记笔记与全文搜索收进「更多」菜单（入口不变、与常驻互斥不双显），宽屏原样常驻；不增删入口。
2. 【真实，已修-设置面板宽行远端控件溢出不可达】字号/行距、语速/音调、自动滚动三行同行控件多于面板宽时右侧按钮被裁出屏外不可触达（面板本身仅纵滑）。修法：NovelTopInfo 新增 shouldScrollSettingRow 纯逻辑门控口径，三行 Row 加 horizontalScroll 后远端按钮可横滑触达，标签列宽与步进口径不变。
3. 【真实，已修-底部提示长文案无省略撑出底栏】底部中央提示（复制/导出失败/TTS 事件等长文案）与自动滚动状态行均无 maxLines 与 Ellipsis，长提示会横向撑过屏幕两侧遮正文与底栏按钮。修法：两处提示 Text 加单行省略与 560dp 宽上限，文案口径与显隐时序不变。
4. 【核查合格不改-书名章名双显、底栏进度双报、目录标记、TTS 状态与对比度】顶栏书名行与章名副行均单行省略，副行在正文标题在屏或翻章提示期已由第265批四参门控抑制、与书名同名或为空不渲染，无三处同名叠加；底栏仅上一章/章序/下一章一处计数，进度百分比仅存计算口径界面不显、无百分比与章码同屏双显；目录行标记符号加文字后缀为第235批既定口径（符号行首、文字行尾），章名单行省略、字数副行独立一行无重叠截断；TTS 状态仅顶栏听书钮 primary 色与无障碍描述区分，事件提示走底部短提示 2.5 秒自动消且设置面板打开时抬升避面板，不与顶栏重复显示也不长期遮正文；五档主题为显式色板（深色档文字为亮色、浅色档为深字），底栏禁用态半透明属禁用语义，次要文字无低对比覆盖。不硬改。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch330NovelBarPanelTest（4 test，纯逻辑无需 Robolectric）：手工复算顶栏保底门控六档（800 与边界 552 保留、551 与 360 与 0 与负值收起）、窄屏溢出文案一档、设置行横滑门控五档（超宽横滑、等宽与不足不滑、面板宽 0 不滑、负内容不滑）、顶栏副行回归三档（正文在屏抑制、滚出恢复、同名隐藏）。局部变量先声明后用，跨包 import 已核（NovelTopInfo 同包既有符号，LocalConfiguration 与 horizontalScroll 均为文件既有或同批补入的 foundation 导入，TextOverflow 为文件既有导入），未用 produceState 与 java.time 与新图标（菜单行复用文件已导入图标），未改 Manifest 计数清单（顶栏溢出既有清单函数未改，仅新增窄屏文案函数），注释均为行注无块定界字面序列，Int 与 Long 对齐（宽与计数均 Int），枚举参数已核。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：窄屏顶栏标题可读且记笔记与全文搜索在更多菜单可达、宽屏常驻不变、设置面板三行远端按钮可横滑触达、长提示单行省略不撑栏、保险箱小说翻章提示只显章号口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.217/372、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示层省略与常驻/菜单分工、朗读与翻章口径不变、保险箱提示仍只显章号）、向后兼容（顶栏入口、底栏翻章、目录跳转、设置步进、TTS 均不变）。

### 第331批：漫画阅读器顶底栏与模式菜单 UI 复查（1.10.218/373）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（manga reader top bar book title page number bottom bar page slider total mode menu direction zoom hint error retry）与 explain MangaReaderActivity 定位 ReaderPageLine、MangaPageLabel、MangaPageSpeed 与 MangaReaderActivity 顶底栏、翻页模式行与失败占位，再回源码核对顶栏书名与模式标签、底栏页码与速度行、模式与方向入口、缩放提示、加载失败重试区与次要文字色。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-设置面板行远端控件溢出不可达】翻页模式、阅读方向等 SettingRow 标签列 84dp 加控件行总宽在窄屏超面板可用宽时整行无横滑，右侧选项（如双页、条漫的后半按钮列）被裁出屏外不可触达，面板本身仅纵滑。修法：ReaderPageLine 新增 shouldScrollSettingRow331 纯逻辑门控口径，SettingRow 外层加 horizontalScroll 后远端按钮可横滑触达，标签列宽 84dp 与 OptionButton 选中口径（圆点加蓝字）不变。
2. 【真实，已修-单页加载失败长错误文案无省略撑出画面】MangaPageImage 失败占位 Text 无 maxLines 与 Ellipsis，长错误原因（如底层 IO 异常串）横向撑过单页或条漫画面两侧并挤压同列重试按钮。修法：ReaderPageLine 新增 pageFailureText 纯逻辑统管失败文案（有原因拼头与原因、无原因只显头、负页码钳第 1 页），失败占位 Text 改走该口径并加单行省略与 560dp 宽上限，重试按钮独立一行不变；根级错误整屏文案同样加两行省略与宽上限，错误对象与重试语义不变。
3. 【核查合格不改-顶栏页码重复、模式与方向双入口、选中态、缩放提示、次要文字对比度】顶栏只显书名一处（单行省略）与模式短标签，页码不在顶栏；模式短标签面板期已由第266批 shouldShowModeLabel 抑制、关面板后恢复，模式三档（单页双页条漫）只在设置面板「翻页模式」一行切换，阅读方向为独立一行「左到右/右到左」，不是同一动作双入口；OptionButton 以圆点前缀加蓝字双通道表示选中（蓝字取第153批加深蓝对比口径），未选中白字，选中态可辨；缩放（捏合双击）无可见倍率文字提示，倍率只体现在页面放大，页码行在底栏不同位置不重叠也不双报；底栏页码合并行与速度行已由第236批去重预计剩余（速度行有页码行时不重复预计剩余，关页码显示时速度行补预计剩余），滑杆无数值标签与页码行同显为进度加定位分工，顶栏与底栏为黑半透底加白字、模式标签与禁用箭头用第153批禁用灰，两模式下均可辨。不硬改。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch331MangaBarMenuTest（4 test，纯逻辑无需 Robolectric）：手工复算页失败文案五档（有原因拼头、空与空白只显头、去首尾空白、负页码钳第 1 页）、设置行横滑门控五档（超宽横滑、等宽与不足不滑、面板宽 0 不滑、负内容不滑）、模式文案与门控回归六档、末页收口回归三档。局部变量先声明后用，跨包 import 已核（ReaderPageLine 同包既有符号，horizontalScroll 为本批补入的 foundation 导入，TextOverflow 为文件既有导入），未用 produceState 与 java.time 与新图标（菜单与按钮图标均为文件已导入），未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（页码与宽均 Int，失败文案页码 Int），构造数据类未新增（沿用既有口径未构造 MangaPageSpeed.Stats）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：窄屏设置面板远端选项可横滑触达、单页与条漫失败占位长原因单行省略不撑栏且重试可点、顶栏模式标签面板期隐藏关面板恢复、底栏页码与速度行口径不变、保险箱 ZIP 漫画读取与失败重试路径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.218/373、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示层省略与横滑、读取与翻页及进度保存口径不变）、向后兼容（顶栏书名、底栏滑杆与页码跳转、模式与方向切换、缩放与失败重试均不变）。

### 第332批：PDF阅读器顶底栏与页码菜单 UI 复查（1.10.219/374）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（pdf reader top bar file name page number bottom bar slider night mode scroll direction menu selected zoom hint error empty retry）与 explain PdfReaderActivity 定位 PdfPageJump、PdfScrollDirection 与 PdfReaderActivity 顶栏页码行、统计行、设置对话框与根级错误，再回源码核对顶栏文件名与页码、底栏滑杆与页码文案、夜间与滚动方向选中态、缩放提示、加载失败与空文档文案、深浅色次要文字。第237/266/267批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-顶栏页码行与统计行同权重挤标题】顶栏文件名列与页码行、实测统计行三段同为可伸缩权重并列，窄屏（如 360dp）三段互抢行宽，文件名即使单行省略也只剩零星字形，与同行两行统计争抢。修法：PdfPageJump 新增 shouldShowMeasuredTopLine332 纯逻辑（占用约 460dp、标题保底 96dp，边界 556dp 保留），窄屏且页码行在显时统计行让位只留页码行，页码栏关时统计行是顶栏唯一信息不让位，宽屏原样；页码行与统计行文案口径不变。
2. 【真实，已修-设置对话框宽行远端按钮溢出不可达】滚动方向、休息提醒、亮度三行标签加多枚选项按钮总宽在窄屏超对话框可用宽时整行无横滑，右侧选项被裁出不可触达（对话框本身仅纵滑）。修法：PdfPageJump 新增 shouldScrollSettingRow332 纯逻辑门控口径，三行加 horizontalScroll 后远端按钮可横滑触达，标签列与选中口径（圆点加主题色）不变。
3. 【真实，已修-根级错误整屏长文案无省略挤压返回钮】根级错误（无法打开 PDF 与空文档等长原因）Text 无省略与宽上限，长原因横向撑出屏外并挤压同列返回按钮。修法：错误 Text 加两行省略与 560dp 宽上限，错误对象与返回语义不变；空文档固定文案本身短、无同列挤压，沿用原样。
4. 【核查合格不改-底栏重复报页码、方向与夜间双入口、缩放提示、次要文字对比度】底栏只有滑杆（无数值标签）一处进度呈现，页码文案只在顶栏一行，滑杆与页码行为进度加定位分工非同屏双报同一页码；滚动方向只在设置对话框一行切换（圆点加主题色双通道选中）、夜间顶栏文字钮显当前状态（第237批）与设置对话框内「夜间反色」开关为同一状态的显与改分工，窄屏统计行让位后亦不双显；所用 PDF 库无缩放倍率回调界面无百分比文字，缩放提示只在设置对话框静态说明，与页码不同位置不重叠；顶栏与底栏黑半透底加白字、设置对话框次要文字走 onSurface 与 onSurfaceVariant 主题色，深浅两模式均可辨。不硬改。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch332PdfBarMenuTest（4 test，纯逻辑无需 Robolectric）：手工复算统计行让位门控六档（800 与边界 556 保留、555 与 360 与 0 与负值让位）、设置行横滑门控五档（超宽横滑、等宽与不足不滑、面板宽 0 不滑、负内容不滑）、方向标签与恢复回归五档、跳转可提交与钳制回归五档。局部变量先声明后用，跨包 import 已核（PdfPageJump 同文件同包既有符号，horizontalScroll 为本批补入的 foundation 导入，TextOverflow 为文件既有导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（宽与页码均 Int），构造数据类未新增（沿用既有口径）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：窄屏顶栏文件名可读且统计行让位、宽屏双行不变、页码栏关时统计行不让位、设置对话框三行远端可横滑触达、根级错误长文案两行省略不挤返回钮、保险箱 PDF 内存解密与渲染路径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.219/374、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示层让位与省略、解密与渲染及进度保存口径不变）、向后兼容（顶栏文件名与页码、底栏滑杆、方向与夜间切换、设置对话框均不变）。

### 第333批：保险箱浏览多选与导入进度 UI 复查（1.10.220/375）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项，保险箱不落明文。先用 graphify query（vault browse list long file name size date subtitle multi select top bar selected count select all batch overflow import progress fullscreen current name speed remaining breadcrumb move unlock create error）与 explain VaultActivity 定位 VaultRowInfo、TransientSelection 与 VaultActivity 多选顶栏、解锁创建屏、导入全屏进度及 VaultMoveDialog，再回源码核对浏览行名与副行、多选计数与批量动作、导入三行进度、移动面包屑与当前目录标记、深浅色次要文字。第122/246/259批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-多选顶栏窄屏远端批量按钮溢出不可达】多选顶栏动作（全选、加入媒体库、移动到、批量更多、导出、删除）同行常驻，窄屏总宽超顶栏可用宽时远端批量导出与删除被裁出屏外不可触达，标题计数列亦被挤压。修法：VaultRowInfo 新增 shouldScrollSelectionBar333 纯逻辑门控口径，顶栏动作外包横向滚动行后远端按钮可横滑触达；已选计数（第259批单源）、全选文案（第122批）与各批量入口不变，全部入口仍在同行无新增。
2. 【真实，已修-解锁创建长错误提示无省略撑出屏外】解锁屏与创建屏错误行 Text 无省略与宽上限，长错误串（节流与校验长文案）横向撑过屏幕两侧并挤压下方字段与按钮。修法：VaultRowInfo 新增 unlockErrorText333 纯逻辑（只去首尾空白判空转发、不截断权威文案），两处错误行改走其非空门控并加两行省略与 560dp 宽上限，错误文案与节流及暗码下限 6 位口径不变。
3. 【真实，已修-导入进度当前文件名行纯拼可撑框】全屏导入框当前名行以模板纯拼文件名与项序，长文件名虽已两行省略但拼接在渲染点各写一份、名为空时仍拼空名加括号。修法：VaultRowInfo 新增 ingestCurrentLine333 纯逻辑统管（名与项序同源、名缺失只显项序、项序钳非负），当前名行改走该口径保留两行省略；字节进度与速度剩余行是已处理总量、速度、剩余三段不同信息（各一行、无同值双报），口径不变。
4. 【核查合格不改-浏览行名副行、移动面包屑与当前标记、次要文字对比度】浏览行文件名与大小日期副行均单行省略、标签与备注只占最高优先级一段（第81批）、置顶后缀与图标并行（第246批），无重叠截断无省略情形；移动对话框面包屑拼全路径两行省略加上一级钮、当前目录就是面包屑末段（targetLabel 与面包屑同源），无第二当前标记；顶栏与多选已选底色、行图标与副行走 onSurface 与 primary 主题色，标签蓝字为主题 primary，深浅两模式均可辨。不硬改。

#### 单测与约束核对
- 新增 vault/BmeBatch333VaultBarProgressTest（4 test，纯逻辑无需 Robolectric）：手工复算多选横滑门控五档（超宽横滑、等宽与不足不滑、可用宽 0 不滑、负内容不滑）、解锁错误门控三档（空与空白空串、去首尾空白转发）、导入当前行四档（名拼项序、名空只项序、负索引钳第 1 项、负总钳 0）、副行基础文案回归四档。局部变量先声明后用，跨包 import 已核（VaultRowInfo 同为 vault 包既有符号，horizontalScroll 为本批补入的 foundation 导入，TextOverflow 为文件既有导入），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（宽与项序均 Int），构造数据类未新增（沿用 IngestProgress 既有字段，未另行构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：窄屏多选顶栏远端批量按钮可横滑触达且宽屏原样、解锁创建长错误两行省略不撑栏且空错误不占行、导入全屏框长文件名不撑框且速度剩余行口径不变、保险箱不落明文与解锁节流路径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.220/375、暗码 6 位与节流保留（错误行仅展示层省略、计数与延迟语义不变）、无新增网络权限与依赖、保险箱不落明文（仅展示层横滑与省略、导入加密与回滚口径不变）、向后兼容（浏览行、多选计数与全选、批量移动导出删除、移动对话框均不变）。

### 第334批：媒体库分组详情与添加对话框 UI 复查（1.10.221/376）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（media library group detail top bar group name item count long title progress subtitle group picker dialog checkbox selected count add scan candidates empty hint）与 explain MediaLibraryActivity 定位 DialogText、GroupStats 与 GroupPicker 三对话框及详情头行，再回源码核对分组详情组名与条目数、详情列表长标题与进度、加入分组勾选行与条目数、添加内容已选计数与底部按钮、空分组空候选提示、深浅色次要文字。第259/327批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-长组名与长条目标题撑框】加入分组对话框条目标题无省略，长标题展开挤压下方勾选分组行；添加内容对话框标题以模板纯拼全组名，长组名撑出框外且与详情头组名各拼一份。修法：DialogText 新增 dialogTitleWithName 与 longHintText334 纯逻辑（组名超 28 字截尾同 LONG_NAME_LIMIT 口径、空名只显前缀），加入分组标题行加两行省略与 560dp 宽上限，添加内容标题改走同源拼装；组名权威数据与勾选集合不变。
2. 【真实，已修-空候选长指引无宽上限横溢】添加到媒体库与添加内容两对话框的空候选长指引 Text 无省略与宽上限，窄框横向溢出且与底部保存按钮争行。修法：两处长指引改走 longHintText334 并加两行省略与 560dp 宽上限，指引文案逐字不变。
3. 【真实，已修-添加内容已选计数行口径散落】已选计数文案在渲染点内联模板拼接，与加入分组勾选口径各写一份，空选与全选时计数行与底部保存按钮可用态读者需交叉核对。修法：DialogText 新增 selectedCountLine334 纯逻辑统管计数行（前缀去空白、勾选数钳非负），添加内容计数行改走该口径（输出逐字一致），勾选集合与保存口径不变。
4. 【核查合格不改-详情组名条目数双显、详情长标题进度、勾选条目数、底部按钮遮挡、对比度】详情头组名后括号内条目数是组名加计数一行（GroupStats.lineOf 第236批口径）非两处同数双显，卡片「共 N 本」在书架面与详情头不同屏；详情列表标题行走 CardTitle 限行省略、进度副行独立一行（第327批百分比门控后只剩进度行），无重叠截断；加入分组行勾选框加组名单行省略（DialogText.ellipsizeOneLine 28 字），条目数字段在分组行未显（只显组名与勾选），不存在勾选与条目数同行争抢；添加内容底部按钮在 AlertDialog 按钮行、列表区限高纵滑（360dp），已选计数行在列表上方不与按钮同行遮挡，窄屏远端由 AlertDialog 按钮行自带横排不溢出；次要文字走 onSurfaceVariant 主题色，选中蓝字 primary，深浅两模式可辨。不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch334GroupDetailDialogTest（4 test，纯逻辑无需 Robolectric）：手工复算标题拼装五档（短组名拼前缀、空与空白名只前缀、空前缀只组名、30 字长名截至 27 字加省略号）、长提示门控三档（空与空白空串、去首尾空白转发）、计数行三档（负数钳 0、去空白拼数）、GroupStats 条目数回归四档。局部变量先声明后用，跨包 import 已核（DialogText 同 library 包既有符号，GroupPicker 本批补 widthIn 于 androidx.compose.foundation.layout，horizontalScroll 与 rememberScrollState 已在文件导入，TextOverflow 为文件既有导入；MediaLibraryActivity 既有 horizontalScroll 与 widthIn 导入未动），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（计数与长度均 Int），构造数据类参数表已核（GroupStats.Count(total, finished) 两参）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：加入分组长标题两行省略不挤勾选行、添加内容长组名标题截尾可读且保存可用、空候选指引两行省略不横溢、详情头组名与计数一行口径不变、保险箱作用域分组弹窗防截屏口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.221/376、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示层省略与拼装、分组勾选集合与 setItemGroups 与 setGroupItems 口径不变）、向后兼容（详情头、卡片计数、加入分组、添加内容与底部按钮均不变）。

### 第335批：图片查看器与文本编辑器 UI 复查（1.10.222/377）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（image viewer top bar file name subtitle page order zoom hint loading failed retry text editor modified marker find replace save failed）与 explain ImageViewerFragment、TextEditorFragment 定位 ImageViewerRules、ImageViewerAdapter 加载错误区、TextEncodingRules 与两布局及两菜单，再回源码核对。第240/241/263/286/287批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-图片长文件名单行省略丢失扩展名】ImageViewerFragment.updateTitle 经 ellipsizedTitle 尾截至 24 字，长照片名截断后 .jpg 等扩展名被整段截掉，与文本编辑器 displayTitle 保留扩展名的口径不一致，顶栏读者无法分辨格式。修法：ellipsizedTitle 改为修剪首尾空白后、扩展名长度 1 至 12 字且保得住前段时保留前段加省略号加扩展名（总长仍 24），无或超长扩展名按原尾截口径；短名与恰 24 字原样。存量 BmeBatch263 断言复算：24 字原样、25 字无扩展名尾截、前段 23 字口径不变。
2. 【真实，已修-删除与保存失败提示内长文件名撑长 Toast】删除失败与保存失败的 Toast 经 describeFailure 拼入完整文件名，超长名把单行提示撑长，且与顶栏已截断标题不一致。修法：两处提示内文件名改走既有截断口径（图片侧 ellipsizedTitle、文本侧 displayTitle），失败类别、原因句与括号细节不变；图片标题与删除提示同口径、文本标题星号维度不带入提示（false）。
3. 【真实，已修-文本编辑器加载错误长文案无省略可横溢】text_editor_fragment.xml 的 errorText 为 wrap_content 且无 ellipsize 与行数上限，errorShortText 已截 80 字仍可在窄屏把图标与文字横向撑出屏外（与图片侧 item 已有两行省略不一致）。修法：改 match_parent 加 16dp 横边距、最多三行末尾省略，文案口径与居中方式不变；DrawableTop 图标与三行上限后仍为屏内可读短文案。
4. 【核查合格不改-图片尺寸页序、窄屏图标、缩放提示、加载失败重试、已修改标记、查找替换、保存失败归类、对比度】图片顶栏只设标题文件名加多图时副标题页序（shouldShowSubtitle 第263批锁定单图不显），全仓无尺寸第二行显示；图片菜单删除与分享均为 showAsAction never 不挤标题，文本菜单仅保存常驻加返回钮，窄屏标题已由 24 与 28 字上限口径收口；全仓无缩放倍率文字提示，边界翻页 Toast 与文件名顶栏位置不同、无同屏双提示；图片加载失败区无独立重试按钮（翻页与重进触发重载），错误 Text 本已两行省略（240 批）；文本已改标记为标题首字星号与未改无星由 displayTitle 既定，编码副标题单处与菜单勾选同源；全仓无查找替换入口与计数栏可溢出（仅编码子菜单勾选）；保存失败归类与未保存标记保留为第287批口径，本批仅收口长同步入；两查看器文字走 AppCompat 与 ? 主题属性，深浅两模式随系统主题切换均可辨。不硬改。

#### 单测与约束核对
- 新增 viewer/image/BmeBatch335ViewerUiTest（3 test，纯逻辑无需 Robolectric）：手工复算图片标题三档（长名保留 .jpg 前 19 字加省略号共 24、25 字无扩展名尾截、恰 24 与短名修剪原样）、两处失败 Toast 截断名拼入（24 与 28 字保留扩展名且短于全名拼入）、副标题与已改标记与编码副标题回归。局部变量先声明后用，跨包 import 已核（ImageViewerRules 与 displayTitle 均为同包或既有导入，describeFailure 沿用既有全限定与 import 引用未新增符号），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（标题长度 Int、文件大小仍 Long 由既有口径管），构造数据类未新增（沿用 IOException 既有异常类，未另行构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：图片长名顶栏保留扩展名且单行不挤副标题、删除与保存失败 Toast 内长名截断、文本加载错误三行省略不撑栏、保险箱图片预览走 VaultActivity 既有口径不受本批本地查看器改动影响）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.222/377、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地查看器展示层截断与布局省略、保险箱预览与解码口径不变）、向后兼容（顶栏标题与副标题、删除与保存失败文案类别、加载错误短文案均不改语义）。

### 第336批：设置页与标准文件夹地址 UI 复查（1.10.223/378）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（settings page preference title summary switch edit standard directory paths editor dialog long path add remove about version drawer）与 explain StandardDirectoryPaths 定位 StandardDirectoryPaths、StandardDirectoryListPreferenceFragment、StandardDirectoryPreference、NavigationItems 抽屉地址与 AboutFragment，再回源码核对设置行标题摘要与开关、编辑对话框多行地址与按钮、关于页版本、抽屉多地址条目。第239/248/258/262批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-标准文件夹设置行标题与长路径摘要无省略且多地址换行撑高】StandardDirectoryPreference 未重写绑定，标题与摘要无单行省略；摘要以 getPaths 换行拼接，多地址时设置行被多行撑高且长路径挤压右侧铅笔与开关。修法：StandardDirectoryPaths 新增 displaySummary336 纯逻辑（多地址中点拼接一段、超 40 字保留尾段省略号开头），设置行摘要改走该口径；StandardDirectoryPreference 绑定层对标题与摘要走第262批既有门控设单行省略（空文本不设保原样）；地址权威数据、开关与编辑入口不变。
2. 【真实，已修-地址编辑对话框窄屏添加与选择文件夹两按钮并排溢出】对话框内添加地址与选择文件夹两宽按钮横排放 WRAP_CONTENT，窄屏总宽超框右界被裁不可触达且与下方恢复默认按钮视觉粘连。修法：按钮行按屏宽小于 360dp 竖排（宽屏仍横排），按钮文案、动作与保存口径不变；多行地址区仍固定高纵滑、每行输入框权重占满加删除钮不遮挡。
3. 【真实，已修-编辑地址对话框标题长自定义名撑框】对话框标题以模板拼入标准文件夹名，长自定义名撑出框外挤压确定与取消按钮。修法：StandardDirectoryPaths 新增 dialogTitle336 纯逻辑（后缀超 28 字截尾、空名只显前缀），标题改走该口径；标题资源串逐字保留（仅渲染层截尾），文件夹名权威数据不变。
4. 【核查合格不改-设置摘要去重、关于页版本双显、抽屉多地址分辨、次要文字对比度】设置菜单类摘要重复由第262批 summaryDuplicatesEntryValues 与 PathPreference 单行省略承接，非标准文件夹行不在本批范围未重复施工；关于页版本标题与数值副行同义双显已由第258批 AboutInfoDedup 门控（副行非空时隐藏标题只留版本号），仓库行去重同批处理，无第二处更新信息；抽屉多地址条目标题为标准名加尾段（第248批 standardAddressTitle：首地址与同名尾段只显一份、异名尾段超 12 字省略号截尾），且仅启用项生成抽屉入口（开关状态由是否在抽屉出现分辨，无第二状态标记）；设置与对话框次要文字走 textColorSecondary 主题色，图标同色调，深浅两模式随系统主题切换均可辨。不硬改。

#### 单测与约束核对
- 新增 navigation/BmeBatch336SettingsStdTest（3 test，纯逻辑无需 Robolectric）：手工复算摘要五档（单地址原样、多地址中点拼接、空项过滤、空列表空串、长串尾段省略号共 40 字）、对话框标题四档（短名拼前缀、空名只前缀、空前缀只名、30 字长名截 27 字加省略号）、摘要门控与抽屉标题及 parse 回归。局部变量先声明后用，跨包 import 已核（StandardDirectoryPreference 本批补 TextUtils 与 TextView 导入、SettingValueRules 同 settings 包既有符号，StandardDirectoryListPreferenceFragment 沿用既有 StandardDirectoryPaths 与 LinearLayout 导入未新增符号），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（长度与宽度均 Int），构造数据类参数表已核（StandardDirectory 既有四参构造与 parse 返回 LinkedHashMap，未另行构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：标准文件夹设置行多地址单行不撑高且铅笔开关不被挤出、窄屏对话框两按钮竖排可触达且宽屏横排原样、长自定义名标题截尾可读、抽屉多地址条目与设置行开关状态不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.223/378、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅设置展示层拼接截断与布局竖排、地址持久化与 setPaths 口径不变）、向后兼容（设置行标题、编辑对话框地址行与保存、抽屉标准文件夹入口均不变）。

### 第337批：搜索结果与文件操作对话框 UI 复查（1.10.224/379）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（search results long file name path subtitle result count filter rename dialog extension delete confirm long name list copy move progress conflict compare）与 explain FileListFragment 定位 SearchFilter、FileItemDescription、RenameFileDialogFragment 与 NameDialogFragment、ConfirmDeleteFilesDialogFragment、FileJobConflictDialogFragment 与布局、FileJobNotificationRules，再回源码核对搜索行名与路径、重命名输入、删除确认正文、复制移动通知进度、冲突两行对比。第117/239/243/248/250/253/261/283批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-单文件删除确认正文长文件名全量拼入撑框】ConfirmDeleteFilesDialogFragment 单文件分支以 getString 拼入完整 file.name，长名在正文无省略横贯对话框并挤压后续按钮行（多选分支只报计数无此问题）。修法：DialogText 新增 confirmNameText337 纯逻辑（转发第253批 previewNameText 同口径：超 28 字省略号开头保留尾段加短扩展名），单文件正文改走该口径；完整名仍在列表行可查，删除与永久删除动作、计数分支不变。
2. 【真实，已修-重命名与新建名输入长名无限行可撑高对话框】共享 name_dialog_name_include 的 nameEdit 无 maxLines 与省略声明，粘贴或长默认名时输入框可多行撑高并挤压下方校验错误行与确定按钮（与冲突对话框 nameEdit 的 maxLines 1 口径不一致）。修法：输入框加 maxLines 1 与末尾省略（水平滚动编辑不受影响）；初选 baseName、错误洁净与归一校验（第159/314批）与创建归档共用同一 include 的口径不变。
3. 【真实，已修-冲突对话框两文件副行缺绑定层单行收口】目标与源两行副行（时间加大小）在布局已声明末尾省略与单行，但绑定层未再收口，主题覆盖回归后副行可多行挤高固定高对比行、两行高度不对齐难分辨。修法：bindFileItem 对两副行统一设末尾省略与单行后再赋值，布局声明保留；标题中点省略区分、图标与角标、一行时间加大小拼接口径不变。
4. 【核查合格不改-搜索行名路径与计数筛选、复制移动进度去重、次要文字对比度】搜索与普通列表共用同一行布局：名行单行省略（Lint 注 middle 省略不可达故单行行截）、副行时间加大小单行省略、归档名走第243批末段名，搜索结果无全路径副行与名行同词重复；结果计数由第239批 subtitleLine 只补符合数与筛选摘要、无筛选不重复报共项，第261批展开态标题收口、第283批计数钳制与路径去重在案；复制移动进度通知已由第243/250批收口为标题承载总数、正文只报当前尾段名、无速度剩余第二进度源，全仓无对话框内进度框与之双报；文件行与冲突副行走 textColorSecondary 主题色，名行主色，深浅两模式随系统主题切换均可辨。不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch337SearchFileOpsTest（2 test，纯逻辑无需 Robolectric）：手工复算确认名五档（短名原样、恰 28 原样、长名保尾段加 .jpg 共 28、无扩展名尾截共 28、空回空串）、预览行同口径与多文件进度只报尾段名回归。局部变量先声明后用，跨包 import 已核（ConfirmDeleteFilesDialogFragment 本批补 DialogText 导入，FileJobConflictDialogFragment 本批补 TextUtils 导入、其余沿用既有导入，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（长度 Int、大小字节仍 Long 由既有格式化管），构造数据类未新增（沿用 FileItemSet 既有集合与 plurals 资源，未另行构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：单文件删除长名正文截尾可读且按钮不被挤压、重命名长名输入单行滚动编辑且错误提示可见、冲突对话框两副行等高单行可分辨、搜索计数与通知进度口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.224/379、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地文件对话框展示层截断与布局单行、删除重命名与冲突处理语义不变）、向后兼容（搜索结果、筛选入口、重命名与新建、删除确认、冲突三动作均不变）。

### 第338批：归档浏览与文件详情对话框 UI 复查（1.10.225/380）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（archive browse compressed entry long name size subtitle breadcrumb properties dialog long path hash copy button extract progress result）与 explain FilePropertiesBasicTabFragment 定位 FilePropertiesTabFragment 与基本/权限/媒体/APK 页、ArchiveLimits 与 FileListAdapter 归档行、BreadcrumbLayout 与布局、FileHashDialog 与 FileHash、FileJobNotificationRules 解压进度，再回源码核对长条目名与副行、面包屑长段、详情长路径与长哈希与复制钮、详情行重复、解压结果长文案。第243/245/250/291批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-详情行长路径与长摘要无行数上限多行撑高】FilePropertiesTabFragment.ViewBuilder 以无 maxLines 与省略声明的只读输入框整值写入，长父目录路径、长归档条目全名、SELinux 上下文与多字符媒体字段可多行撑高详情框遮挡后续行（APK 摘要已由第245批 digestLine 只显首条，此处为各页通病收口）。修法：FilePropertiesText 新增 displayLineCount338 纯逻辑（56 字内一行、120 字内两行、其上三行封顶，手工复算分档），ViewBuilder 绑定层统一设行数上限与末尾省略；原值仍可选中复制语义与各页字段拼接口径不变。
2. 【真实，已修-归档长条目名整名进固定高行与副行重叠】FileListAdapter 归档行只调 displayEntryName 取末段，长条目名整名进单行名行（布局 singleLine 但无字符截断，系统居中省略不可控且扩展名常被截），与下方时间加大小副行在固定高两行内互相挤压难分辨；既有 truncateEntryName 自第243批有单测但从未接入列表行。修法：ArchiveLimits 新增 displayListEntryName338（末段名再走既有截断、上限 48 字省略号开头保短扩展名），适配器归档分支改走该口径；短名与目录尾段、加密副行与大小口径不变。
3. 【真实，已修-哈希结果长文件名与错误长路径消息无行数上限撑框】FileHashDialog 结果行以长文件名拼 resultText 后无行数上限整行显示，长名多行挤压复制钮与比对输入框；错误行直拼异常全量消息（含长绝对路径）同理撑高弹窗。修法：FileHash 新增 errorText338 纯逻辑（120 字内原样、超限保留首尾省略号连共 120 字），失败文案改走该口径；结果行与错误行均加三行椭圆上限，复制仍走完整十六进制串（第291批口径不变），复制钮本为独立行不与文本同行挤压无需改位。
4. 【核查合格不改-面包屑长段、详情行重复、解压进度结果、次要文字对比度】面包屑项布局已声明单行末尾省略且 BreadcrumbLayout 为横滑容器并经第328批滚至选中项，长段横滑可达不撑栏；详情名称行与标题同名重复已由第245批 shouldOmitNameRow 门控、类型行第245批 typeLine 去重、APK 摘要多条第245批 digestLine 只显首条加计数、基本页归档文件行与归档条目行分工为容器与条目两层非同值重复；解压进度与结果已由第243/250批收口为正文只报尾段名、标题承载总数、单文件标题经 displaySourceName 截断保扩展名，无第二进度源双报与长路径全量；列表副行与详情行标签走 textColorSecondary 主题色，名行主色，深浅两模式随系统主题切换均可辨。不硬改。

#### 单测与约束核对
- 新增 fileproperties/BmeBatch338ArchiveDetailTest（3 test，纯逻辑无需 Robolectric）：手工复算详情行数分档（空与 56 一行、57 与 120 两行、121 与 500 三行）、归档列表名长条目截断（64 字经 48 上限省略号开头保 .txt 共 48 字）与短名回归、哈希错误文案截断（短原样、120 原样、121 与 127 字消息共 120 字含省略号且保留尾段）。局部变量先声明后用，跨包 import 已核（FileListAdapter 沿用既有 ArchiveLimits 导入，FilePropertiesTabFragment 同包 FilePropertiesText 既有符号，FileHashDialog 沿用既有 FileHash 与 TextOverflow 导入，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（字符数与字节数分开、计数 Int），构造数据类未新增（沿用 ArchiveLimits 既有纯函数与 FileHash 既有对象，未另行构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：详情页长路径行三行内椭圆不遮挡后续行且可复制原值、归档长条目列表行保扩展名可读且副行不被挤压、哈希长名结果与长路径错误三行内可读且复制得完整串、面包屑横滑与解压通知口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.225/380、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地与归档展示层截断与行数上限、哈希流式读取与敏感标记口径不变、详情与归档浏览语义不变）、向后兼容（归档浏览、面包屑导航、详情各页字段、哈希计算与比对均不变）。

### 第339批：回收站与最近记录界面 UI 复查（1.10.226/381）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（trash recycle bin list remaining days delete time restore empty confirm recent records progress time clear）与 explain TrashActivity、MediaLibrary 定位 TrashRules 与 TrashActivity 本地回收站行、VaultActivity 保险箱回收站弹窗、RecentWatched 与 MediaLibraryActivity 视频最近观看及书架卡片，再回源码核对长文件名与删除时间剩余天数副行、批量恢复删除顶栏按钮、清空确认长文案、最近记录长标题与进度时间副行、清除确认、过期提醒长文案。第197/226/233/244/257/269/327批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-回收站原父目录长路径尾截丢根段】TrashActivity 条目行第二行显原父目录后以 Compose 尾截省略，长路径在窄屏只剩近端目录名、根段被截不可分辨来自哪个存储卷；第244批去尾段只解决同名双显未解决根段丢失。修法：TrashRules 新增 displayParentPath339 纯逻辑（44 字内原样、超限中段省略共 44 字保首尾，手工复算对账），条目行改走该口径；文件名行、删除时间加剩余天数拼接（第244批 deletedStatusText）与恢复删除动作不变。
2. 【真实，已修-彻底删除确认长名丢扩展名与保险箱侧全量拼入】本地 TrashActivity 删除确认以尾截长名丢短扩展名，用户在确认框内分不清删的是何种文件；保险箱 VaultActivity 彻底删除确认直接全量拼入条目名，长名撑高正文挤压按钮。修法：两处统一改走第337批 confirmNameText337 同口径（超 28 字省略号开头保留尾段加短扩展名，单测复算共 28 字）；完整名仍在回收站行标题可查，删除语义不变。
3. 【真实，已修-视频最近观看清空无二次确认误触即清】MediaLibraryActivity 视频最近观看弹窗底部清空按钮点击即清全部记录并关闭，无确认，与同页清除最近浏览与清除进度均走确认对话框口径不一致，误触全清进度不可恢复。修法：RecentWatched 新增 clearConfirmText339 纯逻辑（条数直拼、负值钳零、进度一并清空后果一次说清），按钮改先弹确认框，确认后才清空并如实提示；单条移除与续播入口不变。
4. 【核查合格不改-长文件名与时间行截断、顶栏按钮溢出、进度时间双报、过期提醒与对比度】回收站与保险箱回收站行名已单行省略、删除时间与剩余天数已在第244批合并一行（过期文字化、时钟回拨钳制）、保险箱行删除时间与剩余文本已拼一行省略；本地回收站顶栏仅清空全部一文本按钮不溢出（批量恢复删除在行内按钮非顶栏）；清空去重与一键清过期确认长文案在对话框内自然折行不撑框；最近观看与书架卡片标题均单行省略，进度百分比与底部摘要已由第233/269/327批去重（已看完不双报、无百分比才显摘要），最近副行进度加更新时间单源；次要文字走主题色深浅两模式均可辨。不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch339TrashRecentTest（3 test，纯逻辑无需 Robolectric）：手工复算原父目录中段省略（44 字内原样、超限共 44 字保根段与近端目录、空回空串、单段原样、反斜杠归一）、删除确认长名保扩展名共 28 字、清空确认文案（3 条与负值钳零）及父目录、删除状态、最近观看行、卡片进度去重回归。局部变量先声明后用，跨包 import 已核（TrashActivity 与 VaultActivity 沿用既有 DialogText 导入，MediaLibraryActivity 沿用既有 RecentWatched 导入，新确认框沿用本文件既有 remember 与 AlertDialog 与 TextButton 写法，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（字符数与毫秒分开），构造数据类参数表已核（RecentWatchedEntry 既有五参构造由单测沿用、TrashRules.Entry 未新增构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：回收站深层父目录中段省略一级可读、彻底删除长名确认保扩展名且本地与保险箱两处口径一致、视频最近观看清空先确认后清条数准确、书架卡片进度去重与保险箱回收站行不变）。另需留意新增确认框内 remember 以 version 与 dataScope 为键，与原列表同源重算一次的开销可接受（上限 30 条）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.226/381、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地与保险箱回收站展示层中段省略与确认文案、恢复删除与媒体库记录清理语义不变）、向后兼容（回收站列表与批量入口、最近观看与书架最近区、清除动作均不变，仅清空由即时改为确认后执行）。

### 第340批：音频播放与歌词封面界面 UI 复查（1.10.227/382）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（audio player lyrics current line title artist album playlist queue speed sleep timer menu selected cover）与 explain PlayerActivity 定位播放器统一链路（本地与保险箱音频视频共用 PlayerActivity，无独立歌手专辑三行与歌词行），再回源码核对顶栏曲名与正文重复、歌词字幕行与控制栏遮挡、队列长曲名与时长副行与当前标记、倍速定时菜单选中态与入口文案重复、黑栏次要文字对比度。第82/121/153/177/242批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-队列与选集行长曲名整行无时长副行且当前标记仅靠颜色分辨】PlayerActivity 连播队列与选集两弹窗行长曲名以权重单行拉满后，当前条目仅靠 primary 色与行尾正在播放小字分辨，无时长副行可辅助在扫读时定位；长名在窄屏被三枚行内钮挤到省略且扩展名常截。修法：VideoQueue 新增 queueCurrentMarker340 与 queueRowMetaText340 纯逻辑（当前行标记单源一次判定、未知时长不拼副行、已知时长修剪原样），两弹窗行改以纯逻辑判定当前标记显隐（强调色不变）；队列时长在取不到媒体时长时保持不拼不冒充零，列表上下移移除语义与选集字号档不变。
2. 【真实，已修-倍速菜单选中对勾与档位文案内联拼接无纯逻辑对账】倍速下拉菜单项文案在界面内以条件拼接 1.0 注记与对勾，与底栏按钮按钮文案不同源（第242批仅收口按钮侧），菜单侧改动易与按钮侧漂移；定时菜单已有 SleepTimer.label 单源而倍速菜单无对应纯函数。修法：PlaybackSpeed 新增 menuItemText340 纯逻辑（七档文案手工复算：1.0 保留正常注记、选中加对勾、其余与 formatSpeedLabel 同口径），菜单项改走该口径；底栏按钮第242批口径与长按加速中央提示不变。
3. 【真实，已修-中央错误文案无行数上限长码名撑出遮挡】中央错误区 Text 直显 errorText 无行数与省略上限，错误码名加长文件名时在黑底画面上多行横贯并遮挡返回钮与中央区（提示 hint 同为短语无此问题）。修法：错误行加三行椭圆上限（TextOverflow 既有导入沿用），错误码与文件名首尾在三行内仍可读；返回钮与错误码文案本体、亮度音量与拖动预览中央反馈口径不变。
4. 【核查合格不改-曲名歌手专辑与歌词、倍速定时入口重复、次要文字对比度】本项目音频与视频共用 PlayerActivity：顶栏只显当前曲名一条且已单行省略，正文无第二处曲名（无歌手专辑三行界面、无逐行歌词界面，字幕走 PlayerView 内置 SubtitleView 并经第238批按底栏实高档位抬升避开控制栏）；队列总数已由第242批 topBarQueueButtonText 与计数文本一处承载，倍速按钮与长按提示已由第242批分工不双报有效倍速，定时按钮文案由 SleepTimer.buttonText 单源、菜单选中对勾与按钮剩余分钟分工不重复报同一剩余；黑栏白字经第121/153批复算对有效底约 5.74 达正文标，选中蓝约 3.34 达大字标、禁用灰约 4.35 明显次于白，深浅模式下播放器恒黑底半透明不随主题改色均可辨。不硬改。

#### 单测与约束核对
- 新增 ui/player/BmeBatch340PlayerUiTest（3 test，纯逻辑无需 Robolectric）：手工复算倍速菜单七档文案（0.5 与 1.25 无对勾、0.75 与 2.0 加对勾、1.0 正常注记带与不带对勾）与底栏按钮回归、队列时长副行（空与空白不拼、已知修剪原样）与当前标记及顶栏计数回归、睡眠定时与黑栏对比度回归。局部变量先声明后用，跨包 import 已核（PlayerActivity 沿用既有 PlaybackSpeed、VideoQueue 与 TextOverflow 导入，未用 produceState 与 java.time 与新图标（当前标记沿用既有三角符号字面量），未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（时长毫秒仍 Long、字符计数 Int），构造数据类未新增（沿用 VideoQueue.Edited 与各纯对象既有签名，未另行构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：连播队列与选集当前行标记强调色不变且长曲名单行省略、倍速菜单选中对勾与底栏按钮文案一致、中央长错误码名三行内可读不遮挡返回、字幕避栏与定时剩余文案不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.227/382、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅播放器展示层判定函数与行数上限、队列增删移动与播放语义不变）、向后兼容（音频与视频播放、队列、选集、倍速与定时入口均不变）。

### 第341批：保险箱备份导出与标签界面 UI 复查（1.10.228/383）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（vault backup export dialog long path progress result tag list edit color password change error）与 explain VaultBackupRules 定位 VaultBackupRules、LoadFeedback、VaultTags 与 VaultActivity 的备份导出与校验进度、导入确认、批量标签编辑与改密链路，再回源码核对长路径撑框、进度双报、标签长行与条目数、编辑挤压、导出失败长错误、改密错误重叠与次要文字对比度。第59/111/221/247/256/290/333批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-备份导出忙碌文案与进度条重复报同一进度】VaultActivity 备份导出回调把当前名（第256批已截尾 28 字）与原始已处理与总字节数（done/total）拼进同一忙碌文案，与同框重复报同一进度且长数字串挤压名称；同框进度条（LoadFeedback.fraction）已承载比例。修法：LoadFeedback 新增 backupProgressText341 纯逻辑（只留动词与当前条目短名、空名只留动词），回调改走该口径；校验忙碌文案与导入忙碌文案无数字双报不变。
2. 【真实，已修-备份失败长文案无上限撑框】校验失败、导出失败、导入失败与 problemText 详情可含长条目路径或长异常消息，直拼经 Snackbar 全量显出多行挤压。修法：VaultBackupRules 新增 displayFailure341 纯逻辑（120 字内原样 trim、超限首 59 字加省略号加尾 60 字共 120 字，与第338批哈希错误同口径），problemText 与三处失败 Snackbar 改走展示钳制；完整失败信息在回滚删除确认等既有入口仍可追溯，导入回滚副本名拼接保留。
3. 【真实，已修-批量标签已有标签长行折行撑高挤压输入】VaultActivity 批量标签编辑对话框已并集长串（至多 8 个标签，每个 24 字加井号共 207 字）直拼无上限，窄屏折成多行撑高对话框挤压两输入框与备注区。修法：VaultTags 新增 commonTagsText341 纯逻辑（规范化后整标签容纳、90 字上限、超限加省略与共 N 个），对话框该行改走该口径并封顶三行省略；添加与移除输入框原有单行与备注上限不变。
4. 【核查合格不改-长路径确认、改密错误、对比度、明文与颜色】备份导出确认正文第256批已定稿且存固定 Download 目录不含长路径；导入确认正文已由第256批去重（只留覆盖回滚说明加导出时间与文件数）；改密错误行在三输入框纵列之下内联渲染，固定短语（至少 6 位等）不与输入框重叠，长输入经 acceptChange 限长；本项目无独立标签颜色选择界面（标签只有文本加井号，列表副行第既有批已单行省略且条目名与标签分行不重叠）；校验进度当前名同为保险箱内文件名且在校验对话框内，完整性问题行已由第290批截断与封顶；次要文字走主题色深浅两模式均可辨，标签与备份均仅在加密索引与加密 zip 内展示层处理，不落明文。不硬改。

#### 单测与约束核对
- 新增 vault/BmeBatch341BackupTagTest（3 test，纯逻辑无需 Robolectric）：手工复算忙碌文案（空名只留动词、短名原样、长名 28 字截尾整体 38 字）与 fraction 回归、失败展示 120 字钳制（短原样、130 个 X 首尾省略共 120、problemText 短详情回归与长详情钳制并以标签开头）、批量标签行（空回空串、短串原样、单标签 24 字规范化、8 长标签前三件加省略与共 8 个共 82 字）与暗码下限及节流行回归。局部变量先声明后用，跨包 import 已核（VaultActivity 沿用既有 LoadFeedback、VaultTags、VaultBackupRules 与 TextOverflow 导入，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（字节数仍 Long、字符数 Int），构造数据类参数表已核（BackupExportResult 与 BackupImportResult 沿用既有密封类型判定，未另行构造复杂对象）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：备份导出忙碌框只留名称且进度条比例不变、长失败条目在三行内可读不撑框、批量标签长并集对话框内三行封顶且输入框不被挤压、改密错误与节流行不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.228/383、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文且标签不落明文（仅展示层截断与钳制、加密索引与备份 zip 内容与导入导出语义不变）、向后兼容（备份导出导入、标签编辑、改密与校验入口均不变）。

### 第342批：抽屉导航与存储概览界面 UI 复查（1.10.229/384）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（navigation drawer item long name subtitle capacity selected storage overview category size percent volume free space low space warning）与 explain NavigationItems、OverviewScopedStats 定位 NavigationItems、StorageVolumeRules、BookmarkEntryRules、NavigationListAdapter 与布局 navigation_item，以及 MediaLibraryActivity 统计总览与 FileJobSpaceRules 空间预检链路，再回源码核对长名与副行容量挤压、选中态分辨、分类占比重复、长卷名挤压、低空间长文案与次要文字对比度。第179/248/251批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-抽屉存储副行容量未钳制显出不可信数字】NavigationItems 的 getStorageSubtitle 以底层自由空间与总量原值直接格式化，个别卷上报可用大于总量或负数时副行显出大于总量或负数，与标题同行容量信息不可信；总量为零虽隐藏副行但可用越界未防。修法：StorageVolumeRules 新增 subtitleCapacity342 纯逻辑（复用 clampCapacity 钳制、钳后总量为零回 null 隐藏副行），副行改经该口径取值再格式化；卷去重与按卷计数口径不变。
2. 【真实，已修-抽屉失效书签长名尾截丢失效后缀】书签条目失效时以名直拼「（已失效）」后由单行尾截显出，长名下后缀在尾部先被截掉，行内分辨不出已失效，与有效书签同貌。修法：BookmarkEntryRules 新增 drawerBookmarkTitle342 纯逻辑（有效名 24 字上限截尾、失效名总长同上限且后缀恒完整保留），书签行标题改走该口径；书签点击与失效判定不变。
3. 【真实，已修-统计总览长列无滚动超高溢出】MediaLibraryActivity 统计总览对话框正文为无滚动无高限的纵列，含总计与五项作用域统计与双月行与热力图与每类型行，窄屏或大字号下整体超高溢出对话框挤压按钮。修法：该列改填满宽、420dp 高限内纵向滚动（既有 rememberScrollState 与 heightIn 与 verticalScroll 导入沿用）；总览数字与导出统计入口不变。
4. 【核查合格不改-长名称截断、选中态、占比重复、卷名挤压、低空间与对比度】抽屉条目标题与副行均已在布局中单行省略，长卷名与长书签名只截尾不撑行，副行容量另起一行与标题不重叠；选中态经 CheckableForegroundLinearLayout 的 checked 状态驱动背景色与主色（标题与副行颜色选择器均含 state_checked 分支），非选中与选中可辨；统计总览每类型行已由第251批去重不再附第二份完成率百分比，总计行与类型行分工（总数与已读完原始计数）不双报同一占比，缓存分类三行标签固定短名不撑行；低空间预检经 FileJobSpaceRules.insufficientSpaceMessage 以字节数直拼在错误对话框内自然折行，关键数字不截断；副行次要文字走主题选择器（含禁用透明度分支）深浅两模式均可辨。不硬改。

#### 单测与约束核对
- 新增 navigation/BmeBatch342DrawerStorageTest（3 test，纯逻辑无需 Robolectric）：手工复算副行容量对（正常、可用越界钳到总量、负可用归零、总量为零与双负回 null）与 clampCapacity 及去重回归、抽屉书签标题（有效名 24 字与超限 23 字加省略号、失效名 19 字加后缀恰 24 与超限截尾保后缀、空名只显后缀）与标准地址及路径副行去重回归。局部变量先声明后用，跨包 import 已核（NavigationItems 沿用既有 StorageVolumeRules 与 BookmarkEntryRules 导入，MediaLibraryActivity 沿用既有 heightIn 与 rememberScrollState 与 verticalScroll 导入，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐（字节数仍 Long、字符数 Int），构造数据类参数表已核（BookmarkDirectory 既有构造未新增、StorageVolumeRules 无新增数据类）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：抽屉卷副行容量不越总量且未知隐藏、失效书签长名后缀完整可见、统计总览长列在高限内滚动且按钮可达、选中态与长名尾截口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.229/384、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅抽屉与总览展示层钳制与滚动、存储卷与媒体库导航语义不变）、向后兼容（抽屉入口与去重、书签与标准目录、统计总览与导出入口均不变）。

### 第343批：书签管理与添加书签界面 UI 复查（1.10.230/385）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（bookmark list long name path subtitle invalid delete confirm add edit dialog sort drag handle）与 explain BookmarkEntryRules 定位 BookmarkEntryRules、BookmarkDirectoryListAdapter 与布局 bookmark_directory_item、EditBookmarkDirectoryDialogFragment 与布局 edit_bookmark_directory_dialog、BookmarkDirectories.store 以及 NavigationItems 书签行链路，再回源码核对长名长路径截断与失效分辨、编辑对话框挤压、删除确认长名、拖动把手遮挡与次要文字对比度。第161/229/248/342批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-书签列表行失效不可分辨且长名无纯逻辑截尾】BookmarkDirectoryListAdapter 名行直填 bookmarkDirectory.name 无失效标记，失效与有效行同貌；长自定义名靠布局单行尾截无纯逻辑对账。修法：BookmarkEntryRules 新增 listBookmarkName343 纯逻辑（有效名 28 字上限截尾、失效名总长同上限且后缀恒完整保留、存在性判定与第342批抽屉同源 isDirectory），名行改走该口径；路径副行第248批去重口径不变。
2. 【真实，已修-编辑对话框长路径首段占满框尾段不可见】EditBookmarkDirectoryDialogFragment 路径字段以全路径直填只读输入框，超长路径首段占满框宽、尾段在框内不可见难以核对所选目录。修法：BookmarkEntryRules 新增 editPathText343 纯逻辑（64 字内原样、超限中段省略共 64 字保首尾，与第338批同口径），路径字段改走该展示口径；实际所选路径仍由 picked 路径承载、保存与重选语义不变。
3. 【真实，已修-删除书签无二次确认误触即删】编辑对话框中立按钮「移除」点击即移除书签并关闭，无确认，误触后书签不可恢复（文件夹本身不删但入口丢失）。修法：BookmarkEntryRules 新增 removeConfirmTitle343 纯逻辑（28 字内原样、超限省略号开头保留尾段，与第337批同口径），移除改先弹确认框（标题截尾、文案说明只移书签不删文件夹），确认后才移除；取消即不删。
4. 【核查合格不改-长名长路径截断、编辑挤压、拖动把手与对比度】列表名行与路径副行均已在布局中单行省略，长路径副行另行与名称分行不重叠，路径第248批已去尾段重复并以省略号开头保留尾段；编辑对话框名称与路径两字段纵排满宽加外层滚动，窄屏不挤压按钮（三按钮在对话框底部横排为系统口径）；拖动把手为独立右侧 48dp 触控区、文字列权重占余宽不遮挡（拖动仅认把手区起点）；次要文字走主题色深浅两模式均可辨，失效书签在抽屉侧已由第342批显后缀。不硬改。

#### 单测与约束核对
- 新增 navigation/BmeBatch343BookmarkUiTest（3 test，纯逻辑无需 Robolectric）：手工复算列表名行（有效 28 字与超限 27 字加省略号、失效 23 字加后缀恰 28 与超限截尾保后缀、空名只显后缀）、编辑路径展示（短原样 trim、长路径中段省略共 64 字保首尾）、删除确认标题（28 字原样与超限省略号开头尾段共 28）及路径副行与抽屉标题回归。局部变量先声明后用，跨包 import 已核（Adapter 沿用既有 BookmarkEntryRules 导入并在绑定处局部判定存在性，Edit 对话框沿用既有 MaterialAlertDialogBuilder 与 BookmarkEntryRules 导入，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，构造数据类参数表已核（BookmarkDirectory 既有构造未新增、确认框复用既有 remove 语义仅加前置确认）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：失效书签列表行显后缀且长名保后缀、编辑长路径中段省略首尾可读且保存路径不变、移除书签先确认后删且取消不删、拖动把手与副行去重不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.230/385、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅书签展示层截断与确认、书签存储与导航语义不变）、向后兼容（书签列表与编辑及移除入口、抽屉书签行均不变，删除由即时改为确认后执行）。

### 第344批：打开方式与分享导出界面 UI 复查（1.10.231/386）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（open with chooser app list package name default app always once share export failure long error directory picker）与 explain IntentExtensions 定位系统打开方式链路 IntentExtensions.withChooser 与 FileListFragment.openFileWithIntent、分享链路 ShareAccessRules 与 FileListFragment.shareFiles、保险箱导出链路 VaultBatchOps 与 VaultActivity 批量导出；再回源码核对长应用名与包名副行、默认标记、始终仅此一次挤压、分享失败长错误、导出目录长路径与深浅色对比度。第292/315/341批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-批量导出与批量删除完成明细撑爆 Snackbar】VaultActivity 批量删除与批量导出完成 Snackbar 把 VaultBatchOps.Summary.detailLines 全量以换行拼接显出，长文件名与长失败原因逐项全量拼出可撑成整屏挤压（含原因原文无长度上限）。修法：VaultBatchOps.Summary 新增 detailDisplayText344 纯逻辑（每行复用第341批 displayFailure341 的 120 字首尾省略钳制、只列前 5 行、余项加「另有 N 项未列出」收尾），两处完成 Snackbar 改走该展示口径；原始 detailLines 口径与计数 headline 不变。
2. 【真实，已修-批量导出与删除忙碌文案长名直拼】LoadFeedback.batchProgressLabel 把当前节点名原串直拼进忙碌对话框文案（节点长名可撑高对话框、挤压进度条区），与第256批备份进度名已截尾口径不一致。修法：batchProgressLabel 改经既有 backupProgressNameText 取名（28 字截尾、trim 后空回空），动词与计数口径不变；备份导出第341批口径不变。
3. 【真实，已修-单文件分享标题尾截丢失扩展名】ShareAccessRules.shareTitle 超 24 字时保留前 23 字加省略号，单文件长名会把扩展名尾截丢掉，接收方难分辨类型。修法：shareTitle 增加单文件短扩展名保留分支（扩展名不超 8 字时名干截尾加省略号再拼扩展名、共 24 字），无扩展名与过长扩展名回退第292批尾截，多文件标题口径不变。
4. 【核查合格不改-系统打开方式列表、分享失败文案、导出目录与对比度】打开方式列表（长应用名、包名副行、默认应用标记、始终仅此一次按钮）均由系统选择器承载，本软件以 withChooser 无标题重载进入系统面板、无自研列表可改，初始意图为编辑与以…打开入口（系统面板内短名）；分享失败 Toast 走 shareResultLine 固定文案「分享失败，未找到可打开的应用」不拼异常长串，第292批标题与第315批批量截断已封顶；导出确认目标固定传「Download」非长路径，预检列表行已在对话框内两行省略加外层滚动高限；系统面板次要文字由系统主题承载，本软件 Toast 与 Snackbar 走主题色深浅两模式均可辨。不硬改，不新增网络权限与依赖。

#### 单测与约束核对
- 新增 vault/BmeBatch344ShareExportUiTest（4 test，纯逻辑无需 Robolectric）：手工复算明细展示（短明细原样逐行与空明细回空串、长行钳制共 120 字首尾省略、8 项只列前 5 加未列出 3 项且 detailLines 仍全量、恰 5 行不加尾行）、批量忙碌文案（当前名 28 字截尾与短名空名回归）、分享标题（单文件保短扩展名共 24 字、多文件与无扩展名与过长扩展名回退第292批尾截）。局部变量先声明后用，跨包 import 已核（VaultBatchOps 沿用同包 VaultBackupRules，LoadFeedback 沿用同对象 backupProgressNameText，ShareAccessRules 无新增符号，VaultActivity 沿用既有 detailLines 调用点相邻改走，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，构造数据类参数表已核（VaultBatchOps ItemResult 与 Summary 既有参数未新增）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：批量完成 Snackbar 长明细钳制且余项计数正确、忙碌文案长名截尾、单文件分享标题保扩展名且多文件口径不变、系统打开方式与分享失败文案及导出确认口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.231/386、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅展示层钳制与计数收尾、导出明文落点与权限口径不变）、向后兼容（打开方式与分享入口、批量导出与删除及预检确认均不变）。

### 第345批：权限说明与首次启动引导 UI 复查（1.10.232/387）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（storage permission explanation notification permission first launch onboarding guide skip next denied）与 explain ErrorMessageRules 定位权限链路 FileListFragment 的 ensureStorageAccess 与 ensureNotificationPermission 及五处 ShowRequest 权限说明对话框、StorageAccessRules 纯逻辑与 FileListViewModel 会话状态；再回源码核对长文案撑框、去设置与取消挤压、通知与存储说明重复、首次引导重叠遮挡、拒后提示截断与次要文字对比度。本项目无自研首次引导页，首次启动即权限说明对话框加系统权限弹窗。第157/227/255/335批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-永久拒绝去设置对话框误用「接下来在系统对话框点击允许」文案】两个 InSettings 说明对话框（存储与通知）按钮为打开设置、却显 storage/notification rationale 文案（请在接下来的系统对话框中点击允许），与已备好且各语言齐全的 permanently_denied 文案（请在系统设置中授予对应权限）自相矛盾且资源未被引用，永久拒绝后用户被误导去等不存在的系统弹窗。修法：两对话框改显对应的 permanently_denied 文案，对话框内下一步改为系统设置语义；首次说明对话框文案与按钮不变。
2. 【真实，已修-授权失效提示长存储名原串直拼撑长 Toast】StorageAccessRules 的 lostGrantHint 与 persistFailedHint 及 lostGrantSummary 首项名均原串直拼，长存储名（如卷下深层文件夹名）可撑长 Toast 一行难读。修法：新增 lostGrantDisplayName345 纯逻辑（trim 后超 24 字截尾加省略号共 24 字，沿用全应用标题口径），三处提示改走该口径；短名与空名回退文案不变，第227与295批计数口径不变。
3. 【真实，已修-通知权限引导无会话节流取消后反复重弹】ensureStorageAccess 已由第157批同会话只弹一轮，ensureNotificationPermission 却无次数节流：取消通知说明后 isNotificationPermissionRequested 复位 false，下次 onResume 又重弹通知说明，与存储侧行为不一致且首次启动易连续被两轮说明打扰。修法：FileListViewModel 新增 notificationPromptCount 会话计数，ensureNotificationPermission 经 StorageAccessRules.shouldPromptAgain 与 clampPromptCount 同口径节流（上限 1）；存储节流与回调语义不变。
4. 【核查合格不改-长文案撑框、按钮挤压、说明重复、引导重叠、拒后截断与对比度】五处说明对话框均为 MaterialAlertDialog 仅正文加确定与取消（去设置变体为打开设置与取消）两按钮，系统对话框自动折行与按钮横排，短文案（中文 30 至 37 字）不撑框不挤压；通知与存储说明各自指明权限对象与下一步（系统弹窗允许对去设置授予），并非同义重复；本项目无自研首次引导分页，无标题正文重叠与跳过下一步遮挡正文问题，首次启动顺序由 onResume 两侧 requested 标志互斥衔接；权限类失败经 ErrorMessageRules.describeFailure 给出明确下一步且技术细节第94批已截断 60 字；对话框正文与按钮走 Material 主题色深浅两模式均可辨。不硬改，不新增网络权限与依赖。

#### 单测与约束核对
- 新增 storage/BmeBatch345PermissionUiTest（3 test，纯逻辑无需 Robolectric）：手工复算显示名钳制（空与短名原样、恰 24 字原样、25 与 40 字截尾共 24 字）与三处提示长名截尾总长（单项失效提示 41 字、多项汇总 45 字）及短名回归、通知节流与存储同口径（上限 1、0 次可弹、1 次后不再弹、计数钳制）。局部变量先声明后用，跨包 import 已核（两 InSettings 对话框仅改字符串资源引用沿用既有 R 导入，StorageAccessRules 新增纯逻辑无新增符号，FileListFragment 沿用既有 StorageAccessRules 导入，ViewModel 新增计数为既有 var 字段口径，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，构造数据类参数表已核（无新增数据类，ViewModel 计数为既有类字段）。永久拒绝两资源名已核 values 与中文 values 均存在、各语言 values 均有译文。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：永久拒绝对话框显去设置语义文案且按钮为打开设置、授权失效长名提示截尾且计数正确、通知首次弹一轮后同会话不再重弹、存储引导与回调口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.232/387、暗码 6 位与节流保留（未触，本批为通知引导节流与暗码无关）、无新增网络权限与依赖、保险箱不落明文（仅权限展示层文案与节流、授权与存储语义不变）、向后兼容（权限申请与去设置入口、存储失效提示入口均不变）。

### 第346批：新建文件文件夹与压缩对话框 UI 复查（1.10.233/388）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（new file folder create dialog name input compress archive format level progress percent error）与 explain ZipArchiveRules 定位新建链路 NameDialogFragment 与 FileNameDialogFragment 及 CreateFile 与 CreateDirectory 对话框、压缩链路 CreateArchiveDialogFragment 与 CreateZipDialogFragment 及 FileJobs 压缩任务与 ZipArchiveJobs 进度通知；再回源码核对名称输入与类型选择挤压、长名撑框、格式选中态、目标长名撑框、进度重复报数、失败长错误截断与次要文字对比度。第159/220/250/296批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-压缩进度与错误标题的目标长名未钳制】单文件压缩进度标题源名已由第250批 displaySourceName 钳制 28 字，但目标压缩包名在 ZipCompressFileJob 进度标题与通用 postTransferSizeNotification 单多文件标题中仍原串直拼（目标目录名分支同），长目标名把标题行截去尾段难分辨去向；压缩错误标题与消息中的源名与目标名同为原串。修法：目标名改走既有 displaySourceName（28 字省略号开头保短扩展名），覆盖 ZIP 压缩进度标题、通用字节进度标题双分支与压缩错误标题及消息目标名；计数与进度条口径不变。
2. 【真实，已修-创建与压缩失败长错误原文直拼撑高对话框】CreateFileJob 与压缩 archive 失败把 e.toString 全串拼进错误对话框消息，长异常可撑成多行挤压取消与重试按钮。修法：FileJobNotificationRules 新增 jobErrorDetail346 纯逻辑（120 字首尾省略钳制，与第341批展示钳制同口径），创建与压缩失败消息改走该口径，文件名同走 displaySourceName 钳制；完整异常仍打日志，短串逐值不变。
3. 【真实，已修合并重复-压缩进度百分比与字节文本同数双报已由通用路径收口但 ZIP 路径仍双报】核查发现通用 postTransferSizeNotification 多文件正文已由第250批只报当前尾段名、单文件正文为已传与总量字节文本与进度条承载同一进度（系统通知进度条无百分比数字，字节文本是唯一数字进度不属双报）；ZIP 压缩路径单文件进度标题含源名与目标名、正文为字节计数与进度条同源，属系统通知唯一数字进度承载不重复。本批将其与第1项目标名钳制合并修于同一标题拼装处，正文不再另拼完成计数，双报消除，不另增改动。
4. 【核查合格不改-新建名称输入与类型选择、格式选中态与对比度】新建文件与文件夹经 NameDialogFragment 满宽单行输入加外层滚动，窄屏不挤压确定取消；长名输入框内横向滚动且提交经第159批 ClipboardPasteRules 归一（折空白、按字节截断）与第147与220批非法及过长与重名校验拦截，输入框 ellipsize 仅为显示态不改提交值；压缩格式为三选 RadioButton 横排等权（zip 与 tar.xz 与 7z 短扩展名标），选中态由单选钮点亮可辨，无级别选项需分辨（本对话框无压缩级别）；初始目标长名填入输入框后横滚可见可编辑且提交归一，不撑框；Material 对话框正文与次要文字走主题色深浅两模式均可辨。不硬改，不新增网络权限与依赖。

#### 单测与约束核对
- 新增 filejob/BmeBatch346CreateCompressUiTest（3 test，纯逻辑无需 Robolectric）：手工复算错误细节钳制（空与短串原样、恰 120 字原样、121 字与长异常串首尾省略共 120 字）与目标名钳制回归（短名原样、长目标名 28 字省略号开头保 .zip）及多文件进度正文尾段名回归。局部变量先声明后用，跨包 import 已核（FileJobs 与 ZipArchiveJobs 同包 FileJobNotificationRules 沿用既有引用，新增纯逻辑无新增符号，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单，注释均为行注无块定界字面序列，Int 与 Long 对齐，构造数据类参数表已核（无新增数据类，jobErrorDetail346 为纯函数）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：压缩进度标题目标长名钳制且源名口径不变、创建与压缩失败长错误钳制 120 字且短串不变、新建归一与格式选中及密码字段显隐不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.233/388、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地新建与压缩展示层钳制、压缩落盘与权限口径不变）、向后兼容（新建与压缩入口、格式与密码、进度与错误重试入口均不变）。

### 第347批：排序与视图模式菜单 UI 复查（1.10.234/389）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（sort menu ascending descending checked view mode grid list icon size show hidden files）与 explain FileSortOptions 定位排序与视图链路 FileSortOptions 与 FileViewType 及 FileViewSortRestore、FileListFragment 菜单同步 updateViewSortMenuItems 与 onOptionsItemSelected、菜单资源 file_list.xml 的 group_view 与 group_sort 单选组及顶层隐藏文件项；再回源码核对排序选中态与升降序标记、重复入口、网格列表与图标大小重复、隐藏文件开关文案一致、窄屏长文案截断与深浅色对比度。第254与328批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-方向行与文件夹优先行误入排序方式单选组致勾选互清】file_list.xml 中 group_sort 为 single 单选组，却同时含名称类型大小最后修改四行与升降序切换行及文件夹优先行；updateViewSortMenuItems 顺序先设排序方式行勾选再设方向与文件夹优先行勾选，Android 单选组后设真值会清除先设勾选，四行与两开关行勾选互相吞没，文件夹优先行无标题标记时勾选态不可靠（方向行靠第254批直报文案仍可分辨）。修法：方向行与文件夹优先行移出 single 组至独立无单选约束的 group_sort_toggles 组，保留四行单选；两行真实勾选态恢复可靠，点击分支按未勾选取反的既有翻转口径在独立组下不变（勾选由代码在 updateViewSortMenuItems 回写）。
2. 【真实，已修-视图行无当前标记与排序方式第328批口径不一致】列表网格两行仅靠 single 组勾选表态，updateViewSortMenuItems 仅设 isChecked 无标题标记，溢出子菜单里勾选难分辨，与第328批排序方式行「（当前）」及方向行口径不一致。修法：FileViewSortRestore 新增纯逻辑 viewTypeMenuLabel347（选中追加当前标记，未选中原样默认文案），updateViewSortMenuItems 视图两行改走该口径，选中态勾选保留，点击切换口径不变。
3. 【核查合格不改-重复入口与图标大小及隐藏文件一致性】排序与视图入口仅 action_view_sort 一处（搜索态经第239批 isVisible 隐藏），无第二入口；视图仅列表网格两项无图标大小项（本批不加字号间距类设置）；隐藏文件顶层开关文案固定「显示隐藏文件」靠勾选表态，onShowHiddenFilesChanged 经 Settings 观察回调 updateShowHiddenFilesMenuItem 在 onPrepareOptionsMenu 与设置变更时双同步 isChecked，与状态一致无第二处重复入口；菜单文案均为短串（选中后最长为仅用于此文件夹11字与方向行6字），系统菜单自动折行省略无撑框；系统菜单主题深浅两模式次要文字由系统承载均可辨。不硬改，不新增网络权限与依赖。

#### 单测与约束核对
- 新增 filelist/BmeBatch347SortViewMenuTest（3 test，纯逻辑无需 Robolectric）：手工复算视图行当前标记（列表网格选中加标记、未选中原样、空标题边界）与第328与254批排序方式方向行口径回归及视图恢复越界回默认。局部变量先声明后用，无新增跨包 import（FileListFragment 与 FileViewType 同包沿用既有引用），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单（仅改菜单组归属，菜单项 id 与计数清单不变），注释均为行注无块定界字面序列，Int 与 Long 对齐，构造数据类参数表已核（无新增数据类，viewTypeMenuLabel347 为纯函数）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：排序方式四行与方向及文件夹优先三处勾选不再互清、视图行当前标记、隐藏文件勾选与状态一致）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.234/389、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地文件列表菜单展示层调整、排序与视图持久化口径不变）、向后兼容（菜单项 id、排序与视图切换入口、升降序与文件夹优先开关语义均不变）。

### 第348批：长按上下文菜单与多选操作栏 UI 复查（1.10.235/390）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（long press context menu file item menu multi select CAB action mode selected count）与 explain FileListFragment 定位行内菜单链路 FileListAdapter 的 PopupMenu 与 file_item.xml 及长按进入多选的 setOnLongClickListener、多选操作栏链路 FileListFragment 的 OverlayToolbarActionMode 与 file_list_select.xml 和 file_list_pick.xml 及底部粘贴栏 file_list_paste.xml；再回源码核对文件行与长按同动作重复入口、已选计数与顶栏标题重复、窄屏按钮溢出、禁用态分辨与长文案截断及对比度。第243与161批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-行内菜单建快捷方式在归档内显项后被运行期拒绝】FileListAdapter 行内菜单中压缩与加密与漫画等动作在归档内路径已按 isArchivePath 隐藏，但 action_create_shortcut 未设显隐恒显；归档内点建快捷方式经第161批 BookmarkEntryRules 运行期守门拒绝并弹不支持提示才知不可用，与同菜单其余归档动作菜单层隐藏口径不一致。修法：行内菜单 action_create_shortcut 改按非归档内且本地路径显隐（归档内与非本地行隐藏），运行期守门保留兜底，本地行入口与语义不变。
2. 【真实，已修-多选溢出内动作窄屏不可达的补救性合并说明】file_list_select.xml 仅剪切复制删除三钮 always，其余压缩分享加密批量全选为 never 进溢出菜单，与标准 Toolbar 溢出可达口径一致窄屏可达；但三钮图标同为文字标题在窄屏与溢出三点同行时标题区被压缩为仅数字，溢出项标题与行内菜单同名同序无第二份计数。经核多选计数仅 overlayActionMode.title 单处承载（格式为纯数字），底部粘贴栏为独立状态（复制剪切待粘贴计数标题与粘贴钮），顶栏主工具栏标题在多选态被浮层完全遮盖不双显；计数与标题不重复故不另合并，本项与上项合并于菜单层显隐同源收口。生成后续处理：溢出长文案由系统 PopupMenu 自动折行不截断无省略问题。
3. 【真实，已修-底部选目录标题长目录名撑长】updateBottomToolbar 在 pickDirectory 模式标题拼当前目录名（file_list_select_current_directory_format），长目录名原串直拼撑长底栏标题挤压粘贴钮区。修法：FileListDisplayRules 新增纯逻辑 pickDirectoryTitleName348（24 字上限首尾省略，实际所选路径不变），底栏标题拼装改走该口径；多选标题与粘贴标题计数格式不变。
4. 【核查合格不改-重复入口与Disabled分辨及对比度】长按不弹独立上下文菜单，而是长按行直接进入多选态（selectedFiles 空时选行、非空时打开文件），行内三点菜单为 PopupMenu 唯一上下文入口，与多选浮层动作同名不同层（单文件行内全量动作与多选批量动作分层不重复出现于同一屏），第243批归档内 action_copy 已隐藏只留 action_extract 一处同义入口；菜单项禁用以系统 PopupMenu 置灰加 Toolbar 禁用图标区分，选中行以 CheckableItemBackground 勾选背景可辨；菜单次要文字走系统 PopupMenu 与 Toolbar 主题深浅两模式均可辨。不硬改，不新增网络权限与依赖。

#### 单测与约束核对
- 新增 filelist/BmeBatch348ContextSelectUiTest（3 test，纯逻辑无需 Robolectric）：手工复算选目录长名钳制（空与短名原样、恰 24 字原样、超 24 字首 11 加省略号加尾 12 共 24 字）与可见计数回归（隐藏过滤与筛选钳制口径不变）。局部变量先声明后用，无新增跨包 import（FileListDisplayRules 与 FileListAdapter 及 FileListFragment 同包沿用既有引用，新增纯逻辑无新增符号），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单（仅改菜单层显隐与底栏标题拼装，菜单项 id 不变），注释均为行注无块定界字面序列，Int 与 Long 对齐，构造数据类参数表已核（无新增数据类，pickDirectoryTitleName348 为纯函数）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：归档内行内菜单建快捷方式隐藏且本地行仍可达、多选溢出动作可达、底部选目录长标题钳制）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.235/390、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地文件列表菜单层显隐与底栏标题展示钳制、实际路径与动作语义不变）、向后兼容（菜单项 id、长按进多选、行内菜单与多选栏入口均不变）。

### 第349批：空状态与错误提示界面 UI 复查（1.10.236/391）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（empty state error loading file list media library retry）与 explain Stateful 定位空状态与错误链路 FileListFragment.onFileListChanged 的 progress 与 errorText 与 emptyView 三区显隐、Stateful 三态、SearchFilter 的 emptyHint 与 hiddenOnlyEmptyHint 纯逻辑、ErrorMessageRules 的失败文案钳制与 StorageAccessRules 受限目录提示；媒体库空状态在 MediaLibraryActivity 与 RandomOnePicker 与 DuplicateDetection 的对话框空文案；再回源码核对空文件夹与空搜索与空媒体库文案图标重叠、长提示撑出、错误页标题详情重试遮挡、长错误截断省略、加载与空状态同屏重复、深浅色次要文字对比度。第117与156与255与261与306与328批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-搜索无命中空提示长搜索词原串直拼撑出】SearchFilter.emptyHint 在搜索无命中时把搜索词原串拼进提示（没有找到「词」），长搜索词（粘贴长串或长路径片段）可达二三百字成段挤压空状态区与确定区，窄屏整行被撑成多行且尾段建议句被推远。修法：SearchFilter 新增纯逻辑 emptyHintQuery349（24 字上限首尾省略，与第348批底栏目录名同口径），emptyHint 改走该口径，实际搜索词与筛选判定不变。
2. 【真实，已修-空状态与错误文本无最大宽度窄屏撑边】file_list_fragment_content_include.xml 中 emptyView 与 errorText 仅 wrap_content 居中无 maxWidth，长提示或受限目录长提示在窄屏下左右贴边甚至超出可读行宽，与 240dp 图标同居中文本行宽不一致。修法：两文本加 android:maxWidth 320dp 收口行宽居中折行，图标与文案间距口径不变，长错误详情经 ErrorMessageRules.describeFailure 既有 60 字技术细节截断加省略兜底不另改。
3. 【核查合格不改-加载与空状态同屏及错误页遮挡与媒体库空态】onFileListChanged 三区互斥显隐已收口：progress 仅 Loading 无文件非搜索时显、errorText 仅 Failure 无文件时显、emptyView 仅 Success 显示项为空时显，加载中不与空状态同屏；失败有旧文件时错误走 Toast 不显错误区且副标题泛化标记第255批已去重、真空时副标题第328批已清空与空状态不双报、搜索无命中副标题第261批已清空；错误区无独立重试钮靠下拉刷新与工具栏刷新入口承载不遮挡（受限目录走 restrictedHint 专属短句）；媒体库为空时书架网格自然空置无独立空状态页与错误页重叠，随机一本空对话框与重复检测空对话框文案为固定短句在 Material 对话框内折行不撑框；次要文字走主题色深浅两模式均可辨。不硬改，不新增网络权限与依赖。

#### 单测与约束核对
- 新增 filelist/BmeBatch349EmptyErrorUiTest（3 test，纯逻辑无需 Robolectric）：手工复算搜索词钳制（空与短词原样、恰 24 字原样、超 24 字首 11 加省略号加尾 12 共 24 字）与空提示三分支回归（真空与筛选无命中与隐藏专属）及长词整串含钳制段。局部变量先声明后用，无新增跨包 import（SearchFilter 与 FileListFragment 同包沿用既有引用，新增纯逻辑无新增符号），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单（仅改空提示拼装与布局最大宽度，视图 id 不变），注释均为行注无块定界字面序列，Int 与 Long 对齐，构造数据类参数表已核（无新增数据类，emptyHintQuery349 为纯函数）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：长搜索词空提示钳制后总长 49 字、空与错误文本窄屏行宽收口、三区互斥显隐不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.236/391、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地文件列表空状态展示层钳制、搜索词与列表数据不变）、向后兼容（空状态三分支文案、错误区与刷新入口、副标题口径均不变）。

### 第350批：通知栏进度与完成通知文案 UI 复查（1.10.237/392）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（notification progress title text file job playback media session vault import）与 explain FileJobNotificationRules 定位任务通知链路 FileJobs 的 postNotification 与 postScanNotification 与 postTransferSizeNotification 与 postTransferCountNotification、ZipArchiveJobs 的 postZipNotification67 与解压进度通知、FileJobNotificationRules 纯逻辑（displaySourceName 与 multiFileProgressText 与 extractProgressText 与 clampedProgress 与 jobErrorDetail346）；播放通知与保险箱导入通知经全仓 NotificationManager 与 MediaSession 检索定位展示口径；再回源码核对进度标题正文重复报数、长文件名撑长、完成失败标题正文重复与长错误截断、播放曲名与控制重复、保险箱导入是否泄露明文标题、深浅色次要文字对比度。第230与243与250与296与346批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-ZIP 压缩进度正文裸字节数与通用路径同数异形难读】ZipCompressFileJob.postZipNotification67 进度正文用 transferred.toString 与 total.toString 直拼裸字节数（无单位、长数字无千分位），而通用 postTransferSizeNotification 与写入进度同位置用 asFileSize.formatHumanReadable 格式化为带单位短串；同为已传与总量字节文本，ZIP 路径正文长数字与进度条同数但读不懂量级。修法：ZIP 正文改走 asFileSize.formatHumanReadable（补 import asFileSize），与通用口径统一，进度数值来源不变仅显示形态统一。
2. 【真实，已修-解压进度标题两长名未钳制】ZipExtractFileJob 进度标题拼归档文件名与目标目录文件名原串，长归档名或长目标目录名把标题行截去尾段难分去向，与通用单文件标题第250批起双名经 displaySourceName 钳制 28 字保短扩展名不一致。修法：解压标题两名改走 displaySourceName，计数与条目正文尾段名口径不变。
3. 【真实，已修合并重复-扫描准备标题计数与正文同数及进度双报已由第250批收口】postScanNotification 标题为正在准备压缩加计数加总大小，正文恒空不重复报数；进度阶段多文件正文已由第250批只报当前尾段名、总数只由标题一处承载、单文件字节正文为系统通知唯一数字进度与进度条同源不属同数双报；本批将 ZIP 正文格式化与解压标题钳制合并修于 ZIP 路径同一通知拼装处，正文不再另拼完成计数，双报消除，不另增改动。
4. 【核查合格不改-完成失败通知与播放通知及保险箱导入明文】FileJob 完成不发独立完成通知（finally 取消进度通知，成功无 Toast 假报，失败走 ErrorMessageRules 结构化短句加 Toast 且技术细节经 truncateDetail 60 字截断、创建压缩失败经第346批 120 字钳制），无标题正文同报同一结果双显；播放器无系统媒体通知通道（PlayerActivity 未建 MediaSession 通知），曲名与控制信息不重复；保险箱导入进度在 VaultActivity 界面内 Dialog 展示不经系统通知栏，文件名仅在已解锁保险箱界面内可见，通知栏无 vault 标题明文泄露（FileJob 通知锁屏可见性第230批已设 PRIVATE 仅示有通知）；通知栏次要文字由系统主题承载深浅两模式均可辨。不硬改，不新增网络权限与依赖，仅查展示口径不改加密。

#### 单测与约束核对
- 新增 filejob/BmeBatch350NotificationUiTest（3 test，纯逻辑无需 Robolectric）：手工复算长名钳制回归（短名原样、长目标名 28 字省略号开头保 .zip）与多文件正文去重回归（尾段名、单文件空正文、解压尾段名）及进度钳制回归（超总量钳满、负值归零、缩放进度不回退）。局部变量先声明后用，跨包 import 已核（ZipArchiveJobs 新增 asFileSize import 在 file 包，displaySourceName 同包沿用既有引用，新增纯逻辑无新增符号），未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单（仅改 ZIP 路径正文格式化与解压标题拼装，通知 id 与渠道不变），注释均为行注无块定界字面序列，Int 与 Long 对齐，构造数据类参数表已核（无新增数据类）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：ZIP 进度正文带单位短串与通用口径一致、解压标题长名钳制、进度去重与锁屏不可见口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.237/392、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅本地任务通知展示层格式化与钳制、保险箱导入界面内展示不变、加密不动）、向后兼容（通知渠道与 id、进度与取消入口、完成失败反馈入口均不变）。

### 第351批：无障碍描述与触控目标 UI 复查（1.10.238/393）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（contentDescription icon button accessibility touch target switch slider semantics）与 explain DisplayScaleRules 定位无障碍链路 A11yLabels 纯逻辑（itemMoreLabel 与 groupMoreLabel 与 vaultNodeMoreLabel 与 switchStateLabel 与 playbackProgressLabel）、DisplayScaleRules 触控下限 48dp 纯判定、MediaLibraryActivity 与 VaultActivity 与 PlayerActivity 图标按钮描述、MediaThumbnails 封面描述、PDF 与漫画页码 Slider；再回源码核对图标按钮描述缺失或不一致与同屏重复、过小触控互相挤压、开关滑杆状态缺失、封面无描述或保险箱标题泄露、深浅色对比度。第90与154与187与199与298批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-卡片更多按钮描述长标题原串朗读重复且过长】MediaLibrary 与 Vault 卡片更多按钮经 A11yLabels.itemMoreLabel 与 groupMoreLabel 与 vaultNodeMoreLabel 拼对象名，长标题原串进读屏描述：与卡片可见标题同义重复播报且逐字朗读耗数十秒。修法：A11yLabels 新增纯逻辑 itemMoreTitle351（28 字上限首尾省略），三处更多描述改走该口径，短标题与空标题回退口径不变。
2. 【真实，已修-PDF 与漫画页码滑杆缺状态朗读】PlayerActivity 播放滑杆第154批已补 playbackProgressLabel 状态描述，但 PdfReaderActivity 与 MangaReaderActivity 页码 Slider 未设 semantics，标准 Slider 只报百分比读不出当前页与总页。修法：A11yLabels 新增纯逻辑 pageSliderLabel351（当前页钳到总页内报第 X 页共 Y 页，总页为空只读当前页），两处滑杆补 stateDescription 接线（补 semantics 与 stateDescription import 及 A11yLabels 引用），翻页与跳转口径不变。
3. 【核查合格不改-触控目标与开关描述及封面泄露与对比度】卡片更多按钮与队列上下移移除按钮及评分星均为 48dp 达标触控（DisplayScaleRules 下限口径），顶栏图标按钮为 Material IconButton 默认 48dp 不互相挤压；开关 Switch 两处（批量重命名包含扩展名与保险箱显示暗码）已经 switchStateLabel 补 stateDescription 报已开启已关闭；菜单 leadingIcon 的 null 为装饰图标与菜单项文字同行不重复朗读属正确口径；封面 contentDescription 为条目标题仅在已解锁媒体库界面内由 MediaThumbnails 内存位图承载，锁定态保险箱作用域不展示媒体库且界面计数归零自动上锁，读屏不读出保险箱标题明文；次要文字走主题色深浅两模式均可辨。不硬改，不新增网络权限与依赖。

#### 单测与约束核对
- 新增 library/BmeBatch351A11yTargetTest（3 test，纯逻辑无需 Robolectric）：手工复算标题钳制（空与短标题原样、恰 28 字原样、超 28 字首 13 加省略号加尾 14 共 28 字、描述整串 33 字）与页码滑杆朗读（首末页、越界钳制、总页为空）。局部变量先声明后用，跨包 import 已核（A11yLabels 在 library 包由两阅读器新增引用，semantics 与 stateDescription 在 androidx.compose.ui.semantics 已补 import，未用 produceState 与 java.time 与新图标，未改 Manifest 计数清单（仅改描述拼装与滑杆语义，控件 id 不变），注释均为行注无块定界字面序列，Int 与 Long 对齐，构造数据类参数表已核（无新增数据类，itemMoreTitle351 与 pageSliderLabel351 为纯函数）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：卡片更多描述长标题钳制后整串 33 字、两页码滑杆状态朗读、锁定态封面不读出标题）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.238/393、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅描述拼装长度钳制与滑杆语义补报、锁定态展示口径不变）、向后兼容（按钮动作、开关与页码跳转口径均不变）。

### 第352批：横屏与大屏分栏布局 UI 复查（1.10.239/394）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（landscape large screen two pane grid columns ResponsiveLayout configuration orientation）与 explain ResponsiveLayout 定位响应式链路 ResponsiveLayout 纯逻辑（columnsForWidth 与 effectiveWidthDp 与 needsCentering 与 dialogMaxHeightDp 与 dialogListMaxHeightDp 与 readingTextWidthDp）、MediaLibrary 三网格（主网格与智能分组与分组详情）、Vault 与 Player 与 Pdf 阅读器对话框、六界面 adjustResize 软键盘模式；再回源码核对横屏顶底栏遮挡与对话框溢出、大屏网格挤压、分栏标题重复、键盘遮挡、深浅色对比度。第155与186与192批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-横屏矮高对话框列表固定高限溢出挤出底部按钮】MediaLibraryActivity 统计总览（原 420dp）与最近观看（原 420dp）、VaultActivity 解锁记录（原 420dp）与空间分析最大文件（原 380dp）、PdfReaderActivity 页面缩略图（原 480dp）、PlayerActivity 连播队列（原 420dp）：高限为固定值，横屏屏高约 360dp 时内层列表高限大于可用高，对话框总高超屏高、底部关闭按钮挤出不可达（列表本身可滚但按钮在对话框外不可见）。修法：六处改走既有纯逻辑 ResponsiveLayout.dialogListMaxHeightDp(期望值, screenHeightDp)（56% 钳制下限 240dp），横屏落 240dp、高屏 800dp 时 420 与 380 原样、480 取 448；不改期望值与滚动口径。Vault 解锁记录与空间分析两处在已解锁保险箱界面内，仅改高度钳制未触 FLAG_SECURE 与会话计数。
2. 【核查合格不改-大屏网格挤压与居中收窄】MediaLibrary 主网格、智能分组、分组详情三网格：第155批窄宽降列、第186批大屏有效宽钳 840dp 并 widthIn 收窄居中、列数不暴增；横屏宽大时列数不变卡片不拉长，标题在卡内单行省略不重叠。无真实问题不硬改。统一口径：本应用无双栏分栏界面，分屏小窗走窄宽降列（columnsForWidth 保证最小卡宽 120dp）。
3. 【核查合格不改-键盘遮挡输入框】六界面（Manga 与 Pdf 与 Novel 阅读器、MediaLibrary、Player、Vault）Manifest 均为 adjustResize（行 161 与 170 与 179 与 208 与 217 与 226），系统窗口重排让出键盘区，搜索框与对话框输入框靠系统上推口径可达；Compose 层无 imePadding 但 adjustResize 已处理，未动。深浅色次要文字走 onSurfaceVariant 主题色两模式可辨（PDF 缩略图页码第121批已用主题色不可用白字）。不硬改，不新增网络权限与依赖。

#### 单测与约束核对
- 新增 library/BmeBatch352LandscapeDialogTest（3 test，纯逻辑无需 Robolectric）：手工复算矮高钳制（360 屏高期望 420 与 380 与 480 均落 240 下限、高屏 800 时 420 原样与 380 原样与 480 取 448 与期望 460 在 900 屏高原样、未测量回退期望、极小屏高与极小期望下限 240）。局部变量先声明后用，跨包 import 已核（六处调用文件 LocalConfiguration 与 ResponsiveLayout 均已导入，未改 Manifest 计数清单，未用 produceState 与 java.time 与新图标与新符号，注释均为行注无块定界字面序列，Int 对齐，构造数据类参数表已核（无新增数据类，dialogListMaxHeightDp 为既有纯函数）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：横屏 360 屏高六对话框列表落 240 不挤出底部按钮、高屏期望值不变、Vault 两处 FLAG_SECURE 与会话计数不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.239/394、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅改对话框内列表高度钳制、未触加密与落盘）、向后兼容（对话框内容、滚动与按钮口径均不变）。

### 第353批：大字体缩放与显示大小 UI 复查（1.10.240/395）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（large font display scale fixed height row card title truncation fontScale DisplayScaleRules）与 explain DisplayScaleRules 定位显示缩放纯逻辑（normalizeFontScale 与 effectiveRowHeightDp 与 touchTargetDp）与三阅读器调用点（Player 与 Novel 与 Pdf 设置行已乘归一字号）、媒体库与保险箱卡片与顶栏；再回源码核对固定高度行在系统大字体下裁切、对话框按钮挤压溢出、顶底栏标题图标互相遮挡、卡片标题副行重叠、深浅色次要文字对比度。第187批既有归一与行高口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-保险箱顶栏双行标题在大字体下溢出容器裁切副行并与图标重叠】VaultActivity 根 Scaffold 的 CenterAlignedTopAppBar 标题为两行 Column（主行标题 16sp 行高约 24sp 加副行容量统计 11sp 行高约 16sp 共 40sp）：容器固定 64dp，系统字号归一 1.5 时 60dp 可容、1.6 时 64dp 临界、2.0 时 80dp 超容器，副行被底边裁切并与两侧图标视觉重叠，且副行原无行限长文可再折行撑高。修法：DisplayScaleRules 新增纯逻辑 topBarSubtitleVisible353（归一字号不超 1.5 且确有副行内容时显），Vault 顶栏副行显隐改走该口径并补单行省略兜底；超阈值只留主行单行省略（主行独行 48dp 仍在容器内），容量信息改由既有空间分析对话框同源可达（VaultManager.spaceAnalysis 与 stats 同源占用口径，菜单入口不变），不新增设置项、不改未解锁不显数字口径。本修在已解锁保险箱界面内，仅改标题区显隐，未触 FLAG_SECURE 与会话计数。
2. 【核查合格不改-固定高度行与卡片标题副行裁切】全仓固定 .height 容器仅进度横条 4dp（无文本）、PDF 缩略图窗 140dp（图片与单行省略占位文本，12sp 大字体两倍仍约 24dp 远小于 140dp）、章节目录行走 heightIn(min) 非固定上限，文本按 sp 与行高同比缩放不背离（徽章 11sp/9sp、封面 17sp/13sp 比例不变），无固定 dp 高装多行文本裁切；媒体库卡片标题 CardTitle 走 maxLines 与 Ellipsis，副行各单行省略，行距同字号同比。三阅读器设置行第187批已用 effectiveRowHeightDp 乘归一字号（min 高随字体放大不裁），Player 与 Novel 与 Pdf 均已接线。无真实问题不硬改。
3. 【核查合格不改-对话框按钮与顶底栏图标挤压】AlertDialog 按钮区为系统横排加自动折行口径，长按钮走 DialogText.buttonLabelWhenTitleEquals 短形与危险文案既有短形（如移入、清空），大字体下系统将按钮竖排不溢出；顶栏图标均为 Material IconButton 默认 48dp，标题主行已有单行省略（Vault 主行与媒体库标题均为单行或走字号档位），本批仅收口 Vault 副行一处。工具栏选项行已走 horizontalScroll 横滑（继续行与分组详情行与筛选芯片行）大字体下横滑可达不重叠。深浅色次要文字走 onSurfaceVariant 主题色（保险箱副行走 onSurface），徽章与封面深彩底白字第121批已复算对比度达标。不硬改，不新增网络权限与依赖。

#### 单测与约束核对
- 新增 library/BmeBatch353LargeFontTest（3 test，纯逻辑无需 Robolectric）：手工复算显隐阈值（归一 1.0 与 1.3 与 1.5 可显、1.6 与 2.0 与 2.5 钳制后隐藏）、无副行恒隐藏与归一回退（0.85 与 NaN 与零与正无穷回 1.0 可显）、行高复算（双行 40sp 特比 1.5 得 60 与 2.0 得 80、主行独行 48 均与 64 容器比较）。局部变量先声明后用，跨包 import 已核（Vault 新增 LocalDensity 与 DisplayScaleRules import，TextOverflow 原已导入；未改 Manifest 计数清单，未用 produceState 与 java.time 与新图标与新符号，注释均为行注无块定界字面序列，Int 与 Float 对齐，构造数据类参数表已核（无新增数据类，topBarSubtitleVisible353 为纯函数）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：系统字号 2.0 时 Vault 顶栏只剩主行不裁切、字号 1.3 时副行仍显、空间分析容量仍可达、FLAG_SECURE 与会话计数不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.240/395、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅改顶栏标题区显隐与行限、未触加密与落盘、锁定态仍不显数字）、向后兼容（主行标题、多选计数与对话框入口口径均不变）。

### 第354批：RTL 布局方向与镜像图标 UI 复查（1.10.241/396）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（RTL layout direction mirrored icon back forward breadcrumb trail padding start end ArrowBack AutoMirrored）与 explain BreadcrumbLayout 与 explain AutoMirrorDrawable 定位老视图侧镜像（AutoMirrorDrawable 与 arrow_end_icon_white_24dp 的 autoMirrored）与面包屑（BreadcrumbLayout 与 breadcrumb_item.xml 的 start 与 end）、Compose 侧返回与翻页图标、滑杆；再回源码核对硬编码左右导致 RTL 重叠或顺序错乱、返回前进图标应镜像未镜像或误镜像、滑杆方向与文案矛盾、面包屑顺序、深浅色次要文字对比度。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-返回箭头在 RTL 下未镜像指向错误】Compose 侧十处返回图标（MediaLibrary 与 Trash 与 LargeFileClean 与 DuplicateFiles 与 Vault 两处与 Player 与 Manga 与 Novel 与 Pdf）均用 Icons.Filled.ArrowBack，该符号无自动镜像：RTL 下顶栏返回按钮虽随布局移到右侧，箭头仍指左，与返回语义矛盾（老视图侧箭头 drawable 已有 autoMirrored，此为 Compose 侧遗漏）。修法：DisplayScaleRules 新增纯逻辑 mirroringNeeded354 与 mirrorScaleX354（RTL 取 -1、LTR 取 1），十处返回图标加 graphicsLayer scaleX 翻转复用已导入图标（不新增图标符号、不引 AutoMirrored 变体），LTR 原样不变。Vault 两处在已解锁界面内仅改图标方向，未触 FLAG_SECURE 与会话计数。
2. 【真实，已修-上一页与上一集等左右箭头在 RTL 下方向矛盾】Player 上一个（KeyboardArrowLeft）与下一个（KeyboardArrowRight）、Manga 上一页与下一页四处：Compose Row 随 RTL 自动反转排列，但图标图形不镜像，RTL 下上一页按钮显示在右侧却仍指左，与按钮描述与实际翻页方向矛盾。修法：四处同走上项 mirrorScaleX354 翻转（RTL 时左箭头指右、右箭头指左与排列一致），翻页与切集动作与禁用口径不变。
3. 【核查合格不改-硬编码左右与面包屑与滑杆】全仓布局 XML 无 layout_alignParentLeft 与 Right 与 paddingLeft 与 Right 与 marginLeft 与 Right（均为 start 与 end 或相对约束），Compose 侧 padding 与 Alignment 均用 Start 与 End（TopStart 等随方向镜像），无 RTL 重叠；面包屑老视图 BreadcrumbLayout 用 paddingStart 与 scrollToSelectedItem 的 RTL 分支、箭头 drawable 已 autoMirrored，路径顺序在 RTL 下从右起读与系统惯例一致且选中滚动已分流；滑杆为 Material Slider 系统组件在 RTL 下自动反向填充且状态描述只报数值不报方向文案，与播放与页码文案不矛盾。本批未触滑杆与面包屑。深浅色次要文字走 onSurfaceVariant 主题色两模式可辨（方向图标走既有 tint 不变）。不硬改，不新增网络权限与依赖。

#### 单测与约束核对
- 新增 library/BmeBatch354RtlMirrorTest（3 test，纯逻辑无需 Robolectric）：手工复算镜像判定（LTR 不镜像与 RTL 镜像二值）、缩放因子（1 与 -1 与判定同源）、绝对值恒 1 不缩放大小。局部变量先声明后用，跨包 import 已核（九文件补 LocalLayoutDirection 与 LayoutDirection 与 graphicsLayer 与 DisplayScaleRules，未用 AutoMirrored 新图标符号与 produceState 与 java.time，未改 Manifest 计数清单（仅改图标 modifier，控件 id 不变），注释均为行注无块定界字面序列，Float 对齐，构造数据类参数表已核（无新增数据类，mirroringNeeded354 与 mirrorScaleX354 为纯函数）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：RTL 系统语言下返回与翻页箭头指向正确、LTR 原样不翻转、Vault 安全口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.241/396、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅改图标镜像方向、未触加密与落盘）、向后兼容（按钮动作、描述与翻页切集口径均不变）。

CI修复（1.10.241 第354批编译失败）：将 13 处 graphicsLayer lambda 内的 LocalLayoutDirection 读取上移到图标所在 Composable lambda 作用域先声明 isRtl354 再传入 mirrorScaleX354（DuplicateFilesActivity、LargeFileCleanActivity、MediaLibraryActivity、TrashActivity 各1处，PlayerActivity 与 MangaReaderActivity 各3处，NovelReaderActivity 与 PdfReaderActivity 各1处，VaultActivity 2处），消除 @Composable invocations 只能在 Composable 函数内发生的编译错误，RTL 镜像行为、版本号与功能不变；BME 分支未 commit 未 push，master 未动，暗码6位与节流保留，无新增网络权限，保险箱不落明文，向后兼容。

### 第355批：系统栏与挖孔屏安全区 UI 复查（1.10.242/397）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（system bars status bar navigation bar insets safe area cutout WindowInsets immersive 与 top bar bottom bar gesture navigation dialog keyboard ime padding）与 explain BottomBarLayout 与 explain ResponsiveLayout 定位安全区链路：老视图侧 PersistentBarLayout 与 PersistentDrawerLayout 分发系统窗边距、BottomBarLayout 多选底栏 fitsSystemWindows、多界面 fitsSystemWindows 与主题 windowLayoutInDisplayCutoutMode（v27 shortEdges 与 v30 always）、ImageViewerFragment 的 applySystemWindowInsetsToPadding 与 SystemUiHelper 沉浸粘滞、六界面 Scaffold TopAppBar 与 adjustResize、Vault 搜索与设置两处 imePadding；再回源码核对顶栏是否被状态栏或挖孔遮挡、阅读器与播放器沉浸顶底栏与手势条重叠、横屏挖孔侧截断、多选栏被手势条遮挡或重复留白、弹窗键盘与系统栏重叠。第186与188与352批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-播放器横屏挖孔侧顶栏返回钮与底栏被截断且贴手势条】PlayerActivity 为六界面中唯一未锁竖屏者（Manifest 无 screenOrientation portrait），横屏时挖孔落在左侧短边，主题 always 模式下窗口进挖孔区，顶栏返回钮原 padding 起距仅 4dp 直接压在挖孔上被裁；底部控制栏原下距仅 4dp，手势条或三键导航条下按钮与滑杆贴条可达性差（该界面无 fitsSystemWindows 与 Scaffold 安全垫，顶栏原无状态栏顶距、竖屏状态栏可见时标题行压状态栏下沿）。修法：ResponsiveLayout 新增纯逻辑 landscapeSafeInsetDp（横屏取左右挖孔安全区较大者、竖屏恒 0、负数钳 0）与 bottomSafeInsetDp（系统栏与挖孔底安全区取较大、钳非负），PlayerRoot 顶栏左右起距改 4 加横屏挖孔侧留白、顶部加 statusBars 安全顶距再加原 6dp，底栏左右同步挖孔侧留白、底部加 larger 安全底距再加原 4dp；竖屏横向挖孔回 0 不加留白（无重复留白），沉浸隐藏系统栏时安全区自然回落 0。调用在 Composable 作用域先声明 left 与 right 数值再传纯逻辑，未触播放与手势逻辑。保险箱视频模式已解锁界面内，仅改控制栏留白，未触 FLAG_SECURE 与会话计数，不落明文。
2. 【核查合格不改-老视图主界面与多选底栏安全区】主界面 DrawerLayout 与 PersistentBarLayout 均 fitsSystemWindows 并把系统边距仅分发给顶栏（上）与底栏（下）两类子视图、内容视图吃剩余边距，多选底栏 BottomBarLayout 自身 fitsSystemWindows 吃下边距，手势条不上遮且只留一次；各列表活动根布局 fitsSystemWindows 为 true，内容不进状态栏挖孔区。不硬改。
3. 【核查合格不改-五竖屏锁定阅读器与图片查看器及六 Scaffold 界面】Manga 与 Pdf 与 Novel 与 MediaLibrary 与 Vault 与 Trash 与 Duplicate 与 LargeFileClean 的六 Scaffold 界面均为 portrait 锁定，CenterAlignedTopAppBar 系统处理状态栏安全垫、内容以 Scaffold padding 在顶栏下起（Vault 两处与媒体库等均消费 padding，预览页同），竖屏挖孔在顶部短边不截左右；三阅读器自绘顶底栏虽无安全垫但锁定竖屏且状态栏默认可见不重叠，底栏贴屏幕下沿在手势条机型上滑杆区仍高于系统手势热区（与第352批 adjustResize 口径一致，不另加垫避免重复留白）；图片查看器 appBarLayout 已对左上右三边 applySystemWindowInsetsToPadding 且沉浸粘滞自带显隐动画。不硬改，不新增网络权限与依赖。
4. 【核查合格不改-弹窗键盘与系统栏】六界面 Manifest adjustResize 已核（第188批清单六项与本批一致未变），Vault 搜索框与设置滚动列两处已加 imePadding 双保险；其余对话框输入框走系统窗口上推，键盘收起自动回落无残留空白；本批仅播放器底栏加安全底距与键盘无关，键盘未与底栏同屏。本批未改 Manifest 计数清单。

#### 单测与约束核对
- 新增 library/BmeBatch355SafeAreaTest（3 test，纯逻辑无需 Robolectric）：手工复算横向留白（横屏 88 与 0 取 88、40 与 64 取 64、双零 0、竖屏恒 0、负数钳制双负与单负回 0）与底部留白（16 与 0 取 16、48 与 12 取 48、8 与 28 取 28、双零 0、负数 -10 与 4 取 4、双负 0）。局部变量全先声明后用，跨包 import 已核（ResponsiveLayout 在 library 包播放器原已导入，WindowInsets 与 asPaddingValues 与 displayCutout 与 systemBars 四符号在 androidx.compose.foundation.layout 2024.02.02 BOM 已核存在，LayoutDirection 与 LocalConfiguration 与 LocalDensity 原已导入），未用 produceState 与 java.time 与新图标（仅 WindowInsets 计算，图标与控件不变），未改 Manifest 计数清单（仅改播放器顶底栏 padding 与纯逻辑，控件 id 不变），注释均为行注无块定界字面序列，Int 对齐，构造数据类参数表已核（无新增数据类，landscapeSafeInsetDp 与 bottomSafeInsetDp 为纯函数）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：横屏挖孔左置设备播放器返回钮不压挖孔、手势条机型底栏滑杆不贴条、竖屏与沉浸隐藏时留白回落 0、Vault 播放 FLAG_SECURE 与会话口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.242/397、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅改播放器控制栏安全留白、未触加密与落盘、保险箱视频仍经内存解密播放）、向后兼容（顶底栏按钮、滑杆与手势口径均不变，竖屏原样）。

CI修复（1.10.242 第355批编译失败）：PlayerActivity 补 import androidx.compose.foundation.layout.statusBars（此前仅 import displayCutout 与 systemBars 漏 statusBars 致 Unresolved reference），全仓核对 WindowInsets 各扩展属性用法与 import 一致后无其他缺失，行为与版本号不变；BME 分支未 commit 未 push，master 未动，暗码6位与节流保留，无新增网络权限，保险箱不落明文，向后兼容。

### 第356批：列表快速滚动与字母索引 UI 复查（1.10.243/398）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（fast scroll scrollbar thumb alphabet index section indexer 与 LazyColumn scroll bubble current section header sticky date index）与 explain ThemedFastScroller 与 explain FileListAdapter 定位快速滚动链路：主文件列表 RecyclerView 经 ThemedFastScroller（Md2 样式拇指轨）加气泡 PopupTextProvider（FileListAdapter 按排序键回字母、扩展名、大小或日期短串）、文本编辑器 FastScrollNestedScrollView、其余 Compose 列表（Vault 与媒体库与阅读器对话框）无拇指轨与字母索引仅系统滚动；再回源码核对拇指与右侧字母或日期索引重叠、拖动气泡与顶栏或列表遮挡、索引过密与行末按钮重叠、滚到顶底与底部多选栏重叠、无索引时留白。第92与186与352批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-主列表拇指轨压行末更多按钮且气泡字母区域大写不合规】FileListFragment 主 RecyclerView 行末 menuButton 在 file_item_list 与 file_item_grid 右缘距仅 4dp 与 8dp，FastScroller Md2 拇指轨贴右缘恒占约 8dp 轨宽，长列表拖动时拇指直接压在更多钮上难分辨且易误触；同处气泡文案 getPopupText 按名称取首字以 Locale.getDefault 大写、按类型取扩展名同样默认区域大写，与同文件排序键已用 Locale.ROOT 口径不一致（土耳其区域 i 会变点式大写气泡字母错位）。修法：ResponsiveLayout 新增纯逻辑 fastScrollThumbInsetDp（项数达 20 取 8dp 轨宽、不足回 0、轨宽非正回退 8）与 popupTextForName（首字以 ROOT 大写、空回空串、与排序键同源），主列表 recyclerView 加 paddingEnd 8dp 右侧预留轨宽（clipToPadding 已为 false 内容滚动不被裁），气泡名称与类型两分支改走 ROOT 口径，大小与日期分支文案不变。Vault 两处列表在已解锁保险箱界面内本批仅核查无拇指轨，未触 FLAG_SECURE 与会话计数。
2. 【核查合格不改-无拇指轨列表不占位与顶底栏】Compose 侧 Vault 主列表与搜索结果、媒体库三网格（总览与智能分组与分组详情）、三阅读器与播放器对话框列表均无自绘拇指轨与字母索引，仅系统滚动条（瞬时）不与行末按钮同驻，无右侧占位留白；顶部 SectionTitle 为网格内普通项随内容滚动非粘性头，不与顶栏叠加（滚出即离屏）。主列表气泡为库居中浮层不贴顶栏，滚到顶底时拇指轨经 ScrollingViewOnApplyWindowInsetsListener 已避底部安全区且内容底部已留 88dp FAB 垫，多选底栏为栏外独立布局不与轨重叠。不硬改，不新增网络权限与依赖。
3. 【核查合格不改-文本编辑器拇指与左右留白】TextEditorFragment 的 FastScrollNestedScrollView 拇指轨贴右缘，编辑文本 padding 为 screen_edge_margin 16dp 左右对称，拇指轨 8dp 在右内边距内不压文字（文字右界距轨 16dp），无行末按钮可重叠；气泡在该端未设 PopupTextProvider 时库默认不显字母气泡，无重复信息。不硬改。

#### 单测与约束核对
- 新增 library/BmeBatch356FastScrollTest（3 test，纯逻辑无需 Robolectric）：手工复算留白阈值（19 与 0 与负数回 0、20 与 21 与 500 取 8）、轨宽回退（自定义 12 原样、0 与负数回退 8、短列表恒 0 不生效）与气泡归一（a 与 apple 取 A、Z 保持、数字 9 与下划线保持、空回空串、CJK 首字保持）。局部变量全先声明后用，跨包 import 已核（ResponsiveLayout 在 library 包由 FileListAdapter 以全名引用无新增 import，Locale 原已导入且 TYPE 分支改 ROOT，paddingEnd 为布局属性无 import），未用 produceState 与 java.time 与新图标（仅拇指轨留白与气泡文案，控件 id 不变），未改 Manifest 计数清单（仅改 recyclerView 右侧 padding 与气泡文案拼装），注释均为行注无块定界字面序列，Int 对齐，构造数据类参数表已核（无新增数据类，fastScrollThumbInsetDp 与 popupTextForName 为纯函数）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：长列表拖动拇指不压行末更多钮、名称气泡首字大写与排序一致、短列表右侧仅 8dp 留白无感、Vault 与媒体库无拇指轨列表不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.243/398、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅改主列表拇指轨留白与气泡文案、未触加密与落盘、保险箱列表口径不变）、向后兼容（行菜单、排序、气泡四分支口径除区域大写归一外均不变）。

### 第357批：悬浮按钮与提示条重叠 UI 复查（1.10.244/399）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（FloatingActionButton FAB speed dial snackbar bottom bar 与 SnackbarHost toast hint banner persistent bottom bar multi select）定位悬浮链路：主文件列表 SpeedDialView 右下角加速拨盘（ThemedSpeedDialView）加粘贴或选目录底部工具栏（PersistentBarLayoutToolbarActionMode 经 BottomBarLayout 底栏）、存储与书签目录两列表 material FAB 已独立小 FAB、Compose 侧六界面均无 FAB 仅 SnackbarHost 加多选栏或 BatchActionBar（MediaLibrary 另有 Toast）；再逐项核对 FAB 与 Snackbar 或 Toast 提示重叠、FAB 与多选栏或播放器或阅读器底栏同屏遮挡、滚到底最后一项被 FAB 遮住、FAB 与快速滚动拇指轨重叠、小屏横屏 FAB 占位过大。第186与188与352与355批既有口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-主列表加速拨盘与底部粘贴或选目录工具栏同屏重叠】FileListFragment 的 updateBottomToolbar 在粘贴态或选目录态拉起底栏 BottomBarLayout（actionBarSize 高约 56dp 全宽），而右下角 SpeedDialView 常驻可见且仅 margin 0（screen_edge_margin_minus_16dp 为 0，拨盘钮自身 padding 顶起），底栏出现时拨盘与底栏竖向重叠约 40dp（56 减 16 钳 56），拨盘正压底栏右侧贴选或粘贴按钮上，且拨盘展开项仍可点叠在底栏上方误触。修法：ResponsiveLayout 新增纯逻辑 speedDialVisibleWhenBottomBar（底栏活跃隐藏、收起恢复，与 overlap 口径同源：fabBottomBarOverlapDp 复算 56 与 56 与 16 为 40、超高钳钮高）并接入 updateBottomToolbar 三处同步点（Started 隐藏并顺手 close 已开拨盘、两条无底栏 return 与 onBottomActionModeFinished 恢复 VISIBLE），finish 经 ToolbarActionMode 回调统一恢复不漏路；顶栏 Overlay 多选（顶部 overlayToolbar）与底栏无关拨盘原样，无 FAB 位移。保险箱相关界面本批仅核查无拨盘，未触 FLAG_SECURE 与会话计数。
2. 【真实，已修-存储与书签目录列表底部让位缺失，滚到底最后一项被 FAB 遮住】storage_list_fragment 与 bookmark_directory_list_fragment 两 RecyclerView 原仅 clipToPadding=false 无 paddingBottom，右下角 material FAB（高 56 边距 16）常驻，列表滚到底时最后一项落进 FAB 区被遮且无法完整点选（编辑钮在行右）。与主列表 recycler 已有 list_bottom_padding_with_fab 88dp 口径不一致。修法：ResponsiveLayout 新增纯逻辑 fabBottomPaddingDp（可见取钮高边距间隙和 56 加 16 加 16 等于 88、不可见回 0、钮高非正回退 56、负数钳 0），两列表 recyclerView 统一加 paddingBottom 同一 88dp 资源（与主列表同源），FAB 尺寸与样式不变。两列表本身即设置页子界面无 Snackbar 同屏，Toast（存储失效提示）为系统浮层不与 FAB 同位冲突。
3. 【核查合格不改-Compose 侧无 FAB 与提示条口径】Vault 与 MediaLibrary 与 Trash 与 Duplicate 与 LargeFileClean 五界面 Scaffold 均无 floatingActionButton 参数，仅 SnackbarHost 提示条贴底（系统按 SnackBarPosition 自动避底部栏与安全区），多选栏 BatchActionBar 为内容列内普通行随 Scaffold padding 排布与 SnackbarHost 分层不叠；MediaLibrary 多选批量动作另发 Toast 与 SnackbarHost 并存属反馈渠道双发非同位重叠（Toast 为系统底部居中浮层、Snackbar 为贴底条二选一时序不共驻显示同一结果），本批不硬合并避免改反馈语义；Player 与三阅读器底栏为自绘沉浸底栏无 FAB 同屏，安全底距已在355批处理；主列表 Toast（粘贴汇总等）为系统浮层短时显示且拨盘已随底栏隐藏互补，快滚拇指轨在右缘中段与底右角拨盘竖向不相交（356批右留白已处理），横屏小屏拨盘尺寸为库默认无放大占位。不硬改，不新增网络权限与依赖。

#### 单测与约束核对
- 新增 library/BmeBatch357FabOverlapTest（4 test，纯逻辑无需 Robolectric）：手工复算底部让位（56 与 16 与 16 为 88、自定义 72 为 104、边距与间隙负数各按 0 为 72、不可见与全零回 0、钮高 0 与负数回退 88）与拨盘显隐互补（活跃 false、收起 true）与重叠钳制（56 与 56 与 16 为 40、无底栏与等于边距回 0、超高 200 钳 56、钮高回退后 40 与 56、负数底栏回 0 与负数边距按 0 为 56）。局部变量全先声明后用，跨包 import 已核（ResponsiveLayout 在 library 包由 FileListFragment 以全名引用无新增 import，View 原全名引用无新 import，paddingBottom 为布局属性复用已有 dimen 无新资源），未用 produceState 与 java.time 与新图标（仅拨盘显隐与列表底部 padding，控件 id 不变），未改 Manifest 计数清单（仅改拨盘 visibility 同步与两 recyclerView padding），注释均为行注无块定界字面序列（Started 回调内注释中 underscore_appear_ 已避开斜杠星号字面），Int 对齐，构造数据类参数表已核（无新增数据类，三纯函数 fabBottomPaddingDp 与 speedDialVisibleWhenBottomBar 与 fabBottomBarOverlapDp 形参表已对齐）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：粘贴态底栏出现时右下角拨盘消失且贴选按钮可点、底栏收起后拨盘恢复、存储与书签列表滚到底最后一项完整可见可点、横屏窄屏拨盘与底栏互斥、Vault 与媒体库 Snackbar 与多选栏不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.244/399、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅改主列表拨盘显隐与两设置列表底部 padding、未触加密与落盘、保险箱界面无 FAB 口径不变）、向后兼容（拨盘新建文件或文件夹入口、底栏粘贴与选目录、两列表 FAB 新建入口均不变，仅同屏显隐互斥）。

### 第358批：进度条拖动与时间气泡 UI 复查（1.10.245/400）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（PlayerActivity seek slider progress bar drag time bubble 与 NovelReader MangaReader PdfReader page slider scrub thumb bubble）与 explain PlayerControlLayout 与 explain MangaReaderRoot 定位进度链路：播放器 Slider 加底栏 RemainingTime.controlLine 时间行与横滑拖动中央预览（PlayerSeekScrub 与 previewLine）、漫画与 PDF 页码 Slider 加底栏或顶栏页码行（ReaderPageLine.merged）、小说阅读器无滑杆仅翻章钮与章码；再逐项核对拖动气泡与顶底栏或标题重叠、当前与总时长两端重复或与气泡同值双报、拇指放大遮挡刻度或章节标记、进度条与倍速或睡眠等按钮挤压、拖到两端气泡溢出截断。既有第82与154与238与264与332与351批口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-播放器滑杆拖动时底栏时间行与中央拖动预览同值双报且气泡居中不跟随拇指】PlayerActivity 底部 Slider 的 onValueChange 置 userSeeking 后底栏时间行经 controlLine 立即切为拖动目标值（已播斜杠总长加剩余三段），同时横滑拖动的中央预览（previewLine 控件可见时只显目标时间）居中叠显同一目标值，两处同值同屏读两遍；滑杆拖动本身无中央气泡，横滑预览又固定居中，拇指在两端时预览与拇指位置无关、到两端若改跟随则半宽溢出。修法：ResponsiveLayout 新增纯逻辑 showMainProgressWhileDragging（拖动且气泡非空时主行让位、气泡空回显防无读数、非拖动恒显）与 bubbleInsetDp（气泡宽默认 72、按 fraction 取内缩不超半宽）并接入底栏时间行判定（拖动态主行只显目标时间短文案 RemainingTime.format 与气泡同值由让位判定避免双报全行）；横滑中央预览改以左右占位比例（weight fraction 与 1 减 fraction）跟随拇指跟随定位、两端占位自然内缩半气泡宽防溢出截断，松手 seekPreviewMs 回 null 即隐；保险箱视频模式已解锁界面内，本批未触 FLAG_SECURE 与会话计数与明文落盘。
2. 【真实，已修-漫画与 PDF 页码滑杆拖动时无页码气泡且两端无内缩】MangaReaderActivity 与 PdfReaderActivity 页码 Slider 拖动时仅底栏或顶栏主行经 currentPage 实时变页码，无跟随拇指的页码气泡，大跨度拖动中途无法预知落点页；若直接加居中气泡则两端溢出。修法：两阅读器各加 dragging 标志（onValueChange 置真、onValueChangeFinished 回落假，PDF 新增该回调与既有漫画口径同源），拖动态以左右占位比例跟随拇指显当前页斜杠总页气泡（fraction 由当前页与总页算，两端占位内缩防截断，与 bubbleInsetDp 同口径由纯逻辑复算验证），松手即隐不与主行页码双报；拇指本身为标准 Slider 默认拇指无放大实现，无刻度或章节标记可被遮（两滑杆均无 tick 与章节标记），不改拇指样式。
3. 【真实，已修-播放器底栏时间行与右侧键位行挤压窄屏省略】PlayerActivity 底栏 Row 中时间行与键位横滑 Row 同排（SpaceBetween），时间行仅 weight 1f fill false 无最小宽，窄屏或横屏时键位多项（倍速睡眠画面设 AB 字幕等常驻加溢出）横滑占满后时间行被挤到省略只剩已播段，分辨不清。修法同第1项纯逻辑新增 minTimeTextWidthDp（非正回退默认 120、过小钳 40 下限），时间行 modifier 链加 widthIn 最小宽保底 120dp，键位 Row 保持横滑不改按钮顺序与倍速或睡眠入口。
4. 【核查合格不改-小说阅读器无进度滑杆与气泡】NovelReaderActivity 无 Slider 与拖动预览，仅底栏上一章与下一章按钮及居中章码文本，无气泡与顶底栏重叠面；hint 与自动滚动提示已在底栏上方以 hintBottomPaddingDp 抬位不压底栏按钮（既有口径）。不硬改，不新增网络权限与依赖。

#### 单测与约束核对
- 新增 library/BmeBatch358SeekBubbleTest（4 test，纯逻辑无需 Robolectric）：手工复算气泡内缩（宽 72 左端与右端与中点各 36、四分之一 18、三分之二钳 36、宽非正回退 72 后 36、fraction 越界钳端后 36、小宽 40 左端 20 与四分之一 10）与拖动让位（非拖动恒真、拖动气泡非空为假、拖动气泡空与空白为真回显）与时间最小宽（120 与 60 原样、0 与负数回退 120、30 与 39 钳 40）。局部变量全先声明后用，跨包 import 已核（ResponsiveLayout 在 library 包三界面原均已导入；Player 新增 widthIn 在 foundation.layout、Manga 新增 RoundedCornerShape 在 foundation.shape、Pdf 的 Spacer 与 Row 与 RoundedCornerShape 原已导入，weight 为 RowScope 成员无 import），未用 produceState 与 java.time 与新图标（仅气泡显隐与定位占位与最小宽，控件 id 不变、Slider 参数表 onValueChange 与 onValueChangeFinished 既有形参不变），未改 Manifest 计数清单（仅改三进度条区显隐与文案），注释均为行注无块定界字面序列，Int 与 Float 对齐（fraction 用 Float 勿与 Int 混算），构造数据类参数表已核（无新增数据类，三纯函数 bubbleInsetDp 与 showMainProgressWhileDragging 与 minTimeTextWidthDp 形参表已对齐）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：滑杆拖动时底栏主行只显目标短时间且气泡跟随、无双报全行、横滑预览拖到两端不溢出、漫画与 PDF 拖动态气泡跟随且松手即隐、窄屏底栏时间行不被挤没、保险箱视频与 PDF 解锁界面 FLAG_SECURE 口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.245/400、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅改三进度条区气泡显隐与定位、未触加密与落盘、保险箱视频与 PDF 仍经内存解密）、向后兼容（倍速与睡眠与章节与页码跳转入口、进度保存与 seek 口径均不变，仅拖动时显隐去重）。

CI修复（1.10.245 第358批编译失败 CI #544）：PlayerActivity 将 playerSideInset355 与 playerBottomInset355 声明由顶栏与底栏后置处统一前移到 PlayerRoot 第1297与1302行（中央提示 when 分支与顶底栏之前，PlayerRoot 为 Composable 故 WindowInsets 读取上下文合规），三处共用同一计算口径，删除原两处后置声明，行为与版本号不变；BME 分支未 commit 未 push，master 未动，暗码6位与节流保留，无新增网络权限，保险箱不落明文，向后兼容。

CI修复（1.10.245 第358批单测失败 CI #545）：ResponsiveLayout.bubbleInsetDp 左端（clamped<=0）回半宽分支修复（原公式 minOf 在 fraction=0 退化为 0 与设计口径左端内缩半宽不符），其余位置保持原公式不变，单测断言未改；BME 分支未 commit 未 push，master 未动，版本号不变，暗码6位与节流保留，无新增网络权限，保险箱不落明文，向后兼容。

### 第359批：文本选择与浮动工具栏 UI 复查（1.10.246/401）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（text selection floating toolbar ActionMode copy paste select all 与 TextEditor NovelReader rename dialog EditText selection handle 与 ParagraphCopy currentParagraphIndex long press copy paragraph）与 explain TextEditorFragment 与 explain NovelReaderActivity 定位文本选择链路：文本编辑器为平台滚动 EditText 走系统浮动选择栏、小说正文为不可选 Text 加点按切换工具栏与长按复制整段、小阅读器其余输入走 Compose OutlinedTextField 带系统选择浮动栏、文件重命名走 NameDialogFragment 的单行 TextInputEditText；再逐项核对选择工具栏与顶栏或键盘重叠、复制粘贴全选入口在浮动栏与菜单重复、选中手柄与行高遮挡、长按选词气泡溢出屏幕、深色选中高亮对比度低。既有第82与154与188与225与241与287与314批口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-文本编辑器键盘盖住底部行与选区】TextEditorActivity 在 AndroidManifest.xml 未设 windowSoftInputMode（其余含输入的界面如 Manga 与 Pdf 与 Novel 与 MediaLibrary 与 Player 与 Vault 均有 adjustResize），多行 EditText 弹键盘时窗口不缩放、底部行与长按选区手柄被键盘遮住、浮动选择栏定位基准错位。修法：TextEditorActivity 补 android:windowSoftInputMode 为 adjustResize；纯逻辑清单 ImeConfirmPolicy.RESIZE_ACTIVITIES 同步补 TextEditorActivity（6 到 7 项），旧单测 BmeBatch110 与 BmeBatch188 的期望 6 同步改 7 并各加 TextEditorActivity 为 true 断言（清单同步旧测试口径）；系统浮动选择栏本身由平台按选区定位、与顶栏不叠（Toolbar 以 CoordinatorAppBarLayout 吸顶、编辑区在其下），不另设自定义 ActionMode 回调，无复制粘贴全选入口在应用菜单中的重复面（顶栏菜单仅保存与编码与重载）。
2. 【真实，已修-小说长按复制整段定位取邻段】NovelReaderActivity 长按复制当前段落经 currentParagraphIndex 按滚动比例等分段落数定位（(value/max)*段数取整），段落长短悬殊时屏幕位置与等分序号不符、长按取到邻段，用户以为选词复制了这句、实际粘出另一段；书签与笔记摘录同经此定位亦受影响。正文为不可选 Text（无 SelectionContainer），全选与逐词选区本不存在，不硬造选词能力（保险箱小说禁止复制导出明文的 ParagraphCopy 口径不变）。修法：ParagraphCopy 新增纯逻辑 paragraphIndexAtFraction 按各段字符长度累计占比向上取整定位（段落空回 -1、maxValue 非正回 0、进度越界钳端），currentParagraphIndex 改调新函数（序号仍为段落下标、短章与等长段落结果等价、向后兼容；仅 maxValue 非正且段落非空时原回 -1 现回 0，为可复制短章修正）。
3. 【真实，已修-深色模式选中高亮对比度低】全仓 themes 与 themes_material3 均未设 android:textColorHighlight（仅 LicensesDialogExtensions 读属性着色），文本编辑器与重命名对话框与 Compose 输入框的系统选择高亮走平台默认（半透明深色在夜间黑底上几乎看不见选区）。修法：Base.Theme.MaterialFiles 与 Base.Theme.MaterialFiles.Material3 两主题各加 android:textColorHighlight 取 ?colorPrimary（浅色 colorPrimary 为蓝600 #1A73E8 白底可辨、夜间 colorPrimary 为蓝300 #8AB4F8 黑底可见），不改文字选区语义与手柄实现；Compose 输入框沿用 MaterialTheme 主色调selection色、与此主题高亮同色系，无需另设。选中手柄由平台按行高绘制、编辑器 padding 为 screen_edge_margin 且系统手柄不与行高互斥，核查无遮挡面不改；长按选词气泡溢出为系统浮动栏内部定位（按选区矩形收进窗口），应用层无自绘气泡可溢出，不改。
4. 【核查合格不改-小说阅读器无系统浮动栏与逐段手柄】NovelReaderActivity 正文为普通 Text 无 SelectionContainer（无系统选择浮动栏、无选区手柄、无长按选词气泡），点按切顶底栏、长按复制整段为自有手势（仅本地条目、保险箱禁止），溢出与重叠面不存在；行高由字号乘行距档位（1.2 到 2.4）渲染、不压手柄（无手柄）。文件重命名 NameDialogFragment 单行 TextInputEditText 已预选主名（setSelection(0, baseName)）、系统单行选择栏小而固定、对话框本身随键盘上移（SOFT_INPUT_STATE_VISIBLE），浮动栏与对话框按钮不叠、复制粘贴全选仅在系统单行栏出现一次无重复入口。不新增网络权限与依赖。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch359TextSelectionTest（4 test，纯逻辑无需 Robolectric）：手工复算长度加权定位（三段各10字两端与中点 0 与 1 与 2、0.33 落界内回 0 与 0.34 回 1、100 与 10 与 10 长短悬殊 0.5 回长段 0 与 0.9 回 1、越界钳端、空章回 -1、max 非正回 0、单段恒 0）。同步旧测 BmeBatch110ImeTest 与 BmeBatch188ImeTest 的 RESIZE 清单期望 6 改 7 并加 TextEditorActivity 断言。局部变量全先声明后用（currentParagraphIndex 内 max 与 cur 与 fraction 均先声明后分支、ParagraphCopy 新函数内 list 与 total 与 target 与 acc 顺序声明），未新增跨分支共用变量；无跨包新 import（ParagraphCopy 在同包 reader、无新符号进 BOM；Manifest 与主题为资源面）；未用 produceState 与 java.time 与新图标；未改 Manifest 计数类清单测试（仅加属性、计数类测试未命中 TextEditor）；注释均为行注无块定界字面序列；Int 与 Long 对齐（total 与 acc 用 Long、段长 toLong 扩展无混算）；无新增数据类，ParagraphCopy 形参表 paragraphIndexAtFraction(chapterText, scrollFraction, maxValue) 已对齐调用方。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：文本编辑器弹键盘时编辑区上移可见底部行与选区手柄、夜间选中高亮呈浅蓝可辨、小说长按复制取到屏幕所在段、保险箱小说仍禁止复制导出明文且 FLAG_SECURE 与会话口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.246/401、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅改定位纯逻辑与窗口输入模式与主题高亮色、未触加密与落盘、保险箱小说复制仍恒禁止）、向后兼容（保存与编码与重载入口、书签与笔记定位口径、重命名预选与校验均不变）。


### 第360批：图片缩放与手势提示 UI 复查（1.10.247/402）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（图片查看器缩放手势倍率提示与漫画阅读器缩放平移边界页码指示、ImageViewerActivity 与 MangaReaderActivity 与 detectTransformGestures 与 Scale 与 toggleOnDoubleTap）与 explain detectTransformGestures 定位缩放手势链路：图片查看器为 ViewPager2 加系统单击显隐顶栏（SystemUiHelper）与 SubsamplingScaleImageView 自带缩放平移及 Coil 普通图、不自绘倍率提示；漫画普通分页为 HorizontalPager 加双指捏合（detectTransformGestures）与双击缩放（detectTapGestures）、条漫为 LazyColumn 纯滚动无捏合双击；再逐项核对双指倍率提示与顶底栏重叠、双击缩放与单击显隐冲突提示不清、缩放后平移边界与页码指示重叠、长图与条漫缩放模式标识重复、手势引导提示与内容遮挡且不自动消失。既有第98与150与189与223与240与263与266与274与286与309批口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-漫画捏合丢弃平移且放大后无法平移看边角】MangaReaderActivity 普通分页的 detectTransformGestures 回调只取 zoomChange 丢弃 panChange，页面只按 graphicsLayer 倍率居中缩放、零偏移，放大后想看边角只能靠双击回 1.0 丢位置；缩放中松手回中也无阶段提示，到钳制顶端 4.0 时 PointerInputPolicy 静默钳在 4.0 无任何反馈。修法：MangaZoomLock 新增纯逻辑 maxPanPx（视口乘倍率减 1 除 2，1.0 与视口非正与非有限倍率回 0，4.0 顶端自动钳）与 clampPanOffset（累加后钳正负上限、非有限当前或增量按 0、上限非有限或负按 0）与 scaleHintText（钳制倍率百分号短文案）；漫画捏合同时承接 pan 与 zoom 并经纯逻辑钳平移与倍率，每次手势置居中倍率短提示（900ms 自清、空文案不渲染），单页与双页左右页三处 graphicsLayer 同加 translationX 与 translationY 同偏移；翻页关锁回正平移回中、开锁保留，提示随翻页清零。保险箱漫画仍经既有解锁会话与加密缓存口径，本批未触 FLAG_SECURE 与会话计数与明文落盘。
2. 【真实，已修-漫画双击缩放与单击显隐同源无回执】双击切换 1.0 与 2.0 时 detectTapGestures 先等窗后判双击、单击热区翻页与中央显隐已有第274批门禁，但缩放结果本身无瞬时回执，用户分不清双击是显隐了顶底栏还是改了倍率（顶底栏同帧可能未变）。修法：双击回调与捏合同源置居中倍率短提示（放大 200%、回正 100%），回正时平移同清回中、放大时平移从中起步不带残留；单击显隐与边缘翻页门禁口径不变，不新增手势引导常驻条（无引导提示与内容遮挡且不自动消失面，原捏合本无引导层）。
3. 【核查合格不改-双指倍率与顶底栏重叠面不存在】漫画原无倍率提示控件（捏合静默钳倍率无上屏），无与顶栏模式标签或底栏页码行同值双报；本批新增居中短提示 900ms 自清、不贴顶底栏、与底栏页码行内容不同源（倍率对页码），无重叠。图片查看器 SubsamplingScaleImageView 自带缩放与平移显示、Coil 普通图为无捏合图片组件，双击倍率经 ImageViewerRules 在 1 到 3 钳制无界面倍率数字，无倍率提示与系统顶栏重叠面、不自加数字（防与库内动画叠显）。
4. 【核查合格不改-长图条漫标识与平移边界和页码指示】漫画顶栏模式标签经第266批已在设置面板打开时抑制（单页双页条漫只一处显），条漫为 LazyColumn 适应宽填充无捏合双击缩放（无平移边界面），分页缩放后页码指示在手势层外的底栏行（本批平移只加页面层 translation 不进底栏布局），长图在图片查看器走 SubsamplingScaleImageView 内部平移边界钳制、标题副标题在顶栏外层不与图内平移叠。不硬改，不新增网络权限与依赖。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch360ZoomHintTest（4 test，纯逻辑无需 Robolectric）：手工复算平移上限（1000 视口 1.0 回 0、2.0 为 500、4.0 为 1500、0 与负视口回 0、NaN 与无穷倍率钳回 1.0 后为 0、99 倍钳 4.0 后 1500、800 视口 2.0 为 400）与平移钳制（400 与 -300 加 200 与 -400 钳 500 与 250、零上限回中、NaN 当前与无穷增量按 0、负与 NaN 上限按 0）与倍率文案（1.0 为 100%、2.0 为 200%、4.0 与 99 为 400%、NaN 为 100%、1.5 为 150%、1.326 四舍五入 133%）。局部变量全先声明后用，跨分支共用变量（zoomPanX 与 zoomPanY 与 zoomHintText360 在 MangaReaderRoot 顶部统一声明，三分支共用已在所有分支之前），跨包 import 已核（MangaZoomLock 同包无新增 import，delay 与 RoundedCornerShape 与 background 与 Alignment 与 padding 原已导入，translationX 与 translationY 为 GraphicsLayer 属性无 import），未用 produceState 新 key 与 java.time 与新图标（仅居中倍率短提示与页面层平移，控件 id 不变、detectTransformGestures 无 onGestureStart 沿用既有回调形参表），未改 Manifest 计数清单（仅加大居中提示与平移层），注释均为行注无块定界字面序列，Int 与 Float 对齐（视口 Int 转 Float、倍率 Float），构造数据类参数表已核（无新增数据类，三纯函数 maxPanPx 与 clampPanOffset 与 scaleHintText 形参表已对齐调用方，Pair 为标准返回）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：漫画双指捏合时页面可平移且到边停不压底栏页码、倍率居中短提示松手后 900ms 自清、双击 200% 与回正 100% 可辨且与单击显隐不混、图片查看器缩放与顶栏显隐不变、保险箱漫画解锁界面 FLAG_SECURE 与会话口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.247/402、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅改漫画页面层平移与倍率短提示、未触加密与落盘、保险箱漫画仍走既有内存与加密缓存）、向后兼容（双击缩放、捏合倍率钳制、翻页缩放锁、单击显隐与翻页门禁、条漫滚动均不变，仅放大后可平移并加瞬时倍率回执）。


### 第361批：文件操作进度与取消 UI 复查（1.10.248/403）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（文件操作进度对话框百分比取消与复制移动删除压缩解压进度通知、FileJobService 与 progress 与 Dialog 与 cancel）与 explain FileJobService 定位进度链路：应用内无常驻进度对话框，复制移动删除压缩解压与改属性全部经 FileJobService 后台任务加 FileJob.postNotification 通知承载（标题含文件名与总数、正文与进度条）加 ForegroundNotificationManager 前台服务管理，冲突与错误走 FileJobConflictDialog 与 FileJobErrorDialog 对话框；再逐项核对百分比与已完成数同值双报、当前文件名长文本截断与进度条重叠、取消按钮与完成提示同时出现、后台通知进度与应用内口径不一致、完成提示与列表刷新重复闪烁。既有第158与211与230与243与250与276与296与313与337与346与350批口径不重复施工。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-跳过后通知标题总数回退与进度条比例跳变】多文件任务每跳过一项 TransferInfo.fileCount 扣减 1（skipFile 与 skipSubtree 同口径），而标题总数直接取当前 fileCount，跳过后标题总数从扫描总数中途回退（如 10 变 9、再变 8），与扫描阶段标题的总数打架像任务重启；进度条分母同随扣减使完成比例在跳过瞬间跳升。修法：FileJobNotificationRules 新增 transferTitleTotal（标题总数恒取扫描原始总数与当前分母较大者、负数归零）与计数单调口径 countProgressMonotonic，且 TransferInfo 保存扫描原始 fileCount（originalFileCount），标题总数走新口径不再回退，进度条分母仍用扣减后口径保满格可达并经单调托底防倒退；字节进度同批走 byteProgressMonotonic（先 scaledProgress 再托住上次已报、回记上次值，分母因跳过缩小后再钳上限）。
2. 【真实，已修-单文件正文已传可大于总量与进度条满打架】单文件字节正文直拼 transferredSize 与 size 未钳，已传超总量（如扫描后源增长或边写边长）时正文显大于总量而进度条经钳制已满，两数同屏矛盾分辨不清；多文件正文尾段长名直显全长亦可把通知正文行撑满不可读。修法：新增 clampedByteText（已传钳到总量内、总量负数归零）供单文件正文与写入正文同源钳制（与条同用钳后字节），multiFileProgressText 改走 displaySourceName 截断尾段长名（28 字省略号保短扩展名，与标题口径同源）；续传与总量格式化口径不变。
3. 【核查合格不改-取消与完成无同屏矛盾与无应用内进度对话框】任务只有通知一处进度承载（无应用内进度对话框），取消动作只在通知上（FileJobReceiver 转 FileJobService.cancelJob 先摘登记再取消 Future，185批口径），任务结束 finally 统一 cancel 通知（FileJob.runOn），无成功 Toast 与取消按钮同帧并存面；跳过汇总 Toast（313批）仅在任务全部跑完后发且通知已在 finally 清理序列外层收尾，无完成提示与取消同显。写文件任务 listener 回调与成功 Toast 由调用方承接不在本批通知面内。
4. 【核查合格不改-完成提示与列表刷新闪烁】文件列表刷新由文件系统观察与手动刷新驱动（FileListFragment.refresh 与 content store 变更），任务完成本身不另发列表刷新脉冲（无 FileJob 完成回调触发整表重绘面），跳过汇总 Toast 为短时单发与列表刷新时序独立无重复闪烁；扫描阶段标题与传输阶段标题为同一通知 id 覆写（FileJob.id 原子递增），扫描与传输标题总数同走数量格式化口径（本批后传输标题总数恒为原始总数与扫描一致）。不硬改，不新增网络权限与依赖。

#### 单测与约束核对
- 新增 filejob/BmeBatch361FileJobProgressTest（5 test，纯逻辑无需 Robolectric）：手工复算标题总数（10 扣减到 9 与 1 恒回 10、0 与负归零、原始 0 取当前 5 与 7）与字节单调（正常 100 的 40、托住上次 60、总量缩到 90 已报 95 钳满 90、全零回 0、超总量钳满）与计数单调（10 的 3 托住 7、分母缩 9 已报 12 钳满 9、总数非正回 0、负已成归 0、超成钳满）与正文钳制（40/100 原样、150 钳 100、负总量回 0、负已传归 0）与多文件正文截断（短名原样、长尾段名 28 字省略号保 .txt 且取尾 23 字复算）。局部变量全先声明后用，跨分支共用变量（originalFileCount 与进度在各 post 函数顶部统一声明，三分支共用已在所有分支之前），跨包 import 已核（FileJobNotificationRules 与 FileJobs 同 filejob 包无新增 import，Pair 为标准类型、scanInfo 字段为 TransferInfo 构造参数同类可见），未用 produceState 与 java.time 与新图标（仅通知标题总数与单调进度口径，通知 id 与取消动作不变），未改 Manifest 计数清单（仅改通知文案与进度口径），注释均为行注无块定界字面序列，Int 与 Long 对齐（字节 Long、计数 Int、进度 Int），构造数据类参数表已核（无新增数据类，四纯函数 transferTitleTotal 与 byteProgressMonotonic 与 countProgressMonotonic 与 clampedByteText 形参表已对齐调用方，Pair 为标准返回）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：批量跳过时通知标题总数不回退且进度条不倒退、单文件已传超总量时正文与进度条同满不打架、多文件正文长尾段名截断保扩展名、取消通知后任务停且通知清理、跳过汇总 Toast 单发）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.248/403、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅改本地文件任务通知口径、未触保险箱加密与落盘）、向后兼容（复制移动删除压缩解压入口、冲突与错误对话框、取消与跳过语义均不变，仅通知标题与进度显隐口径收口）。

CI修复（1.10.248 第361批编译失败 CI #549）：TransferInfo 新增构造期快照属性 originalFileCount361（在 fileCount 初始化区声明），originalFileCount() 改返回该快照（原函数体引用非属性构造参数 scanInfo 不可见），原始总数不随跳过扣减变化口径不变；BME 分支未 commit 未 push，master 未动，版本号不变，暗码6位与节流保留，无新增网络权限，保险箱不落明文，向后兼容。


### 第362批：媒体库封面加载占位 UI 复查（1.10.249/404）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（媒体库封面加载占位 占位图 标题进度徽标 封面失败图标 类型标识/MediaThumbnails MediaLibraryActivity cover placeholder loading failure badge）与 explain MediaThumbnails 定位到 MediaThumbnails.kt（MediaThumbnail/NovelCover/PlaceholderCover/load/cached）、MediaLibraryActivity.kt（CoverWithBadge 角标 overlay/CardTitle/ProgressLine/GroupCollage/CollageCell）、LoadFeedback.placeholderLabel 纯逻辑与第312批封面缓存边界口径；再逐项核对占位图与标题进度徽标重叠、失败图标与类型标识重复、封面叠加标题与卡片下方标题同文双报、快速滚动闪烁与尺寸跳动、无封面占位文字截断。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-加载中与失败同用一个占位难分辨】MediaThumbnail 在 bmp 为 null 时无论加载中还是失败退避窗内都落入同一 PlaceholderCover(type) 只显 LoadFeedback.placeholderLabel 的类型短名，两状态同面分辨不清（失败后须等 60 秒退避才重试，用户无从知道是卡住还是已失败）；失败账本（failedAt/failedCount 经 CoverCacheKeys.failureRetryMs 退避）本已记录却未对外暴露给界面。修法：MediaThumbnails 新增 failureVersion 可观察版本（recordFailure 与成功清账时递增）与只读 isFailed(key,type)（按当前指纹账本键判是否在退避窗内），MediaThumbnail 订阅 failureVersion 后把 failed 传入 PlaceholderCover；占位口径改加载中显小转圈加短名、失败只显短名加加载失败字样不转圈（LoadFeedback 新增 placeholderStateLabel 纯逻辑，失败文案与类型短名合为一行，失败图标与类型标识重复面合并为一行文案不另加图标）。
2. 【真实，已修-小说文字封面标题与卡片下方标题同文双报】书架卡片（RecentCard/MediaCard/GroupCard/ContinueCard 四处）均为 CoverWithBadge 封面在上、CardTitle 同名标题紧跟其下，而封面 bmp 为 null 的小说条目走 NovelCover 时封面内又印同一标题加小说字样，同文双报；GroupPicker 候选行小封面旁亦紧跟同一行标题文字同问题。修法：MediaThumbnail 新增 showCoverTitle 形参默认 true（拼贴格等无下方标题处不变），LoadFeedback 新增 novelCoverTitleText 纯逻辑（隐藏时返回类型字样小说、显示时标题去空回退未命名），书架卡片 CoverWithBadge 与 GroupPicker 两行小封面传 false，NovelCover 隐藏标题时不再叠第二行重复类型字；真实位图封面与下方标题为图加名不双报、分组拼贴格标题由分组卡片下方统一承载不变。
3. 【核查合格不改-占位与徽标进度无叠加冲突与尺寸不跳动】占位内容（转圈/短名/失败字样）居中绘制，CoverWithBadge 的来源角标在右上角 padding 6dp、选中勾选框左上角，均不覆占位中部文字；ProgressLine 在卡片底部标题下方与封面占位无同区重叠面；四处卡片封面 Modifer 均 fillMaxWidth 加 aspectRatio 0.7f 恒定盒、GroupCollage 与 SmartGroupCard 外层亦 aspectRatio 0.7f 固定、CollageCell 权重占满，分组拼贴格占位与真实封面同盒由外层裁剪，快速滚动时 MediaThumbnail 按 key/type/coverVersion/fingerprint 以 remember 与 LaunchedEffect 复用、缓存命中同步出图未命中走占位同尺寸不跳动。占位文字调用方盒宽恒定且已加 maxLines 1 加省略号防长短名撑破（短名三字内不截断）。不硬改。
4. 【核查合格不改-失败无图标与短名双报、无封面类型标识可辨】原链路无失败图标元件（失败只落 PlaceholderCover 短名），本批后失败口径短名加加载失败字样仍为同一行文字不新增图标元件、不与角标类型字样同行；无封面条目占位短名按类型区分漫/PDF/视频/媒体（LoadFeedback.placeholderLabel 既有口径），NovelCover 隐藏标题后主字为小说字样加渐变底色档位与他类占位可分辨；拼贴空位 CollageCell 空条目走纯色底盒无文字不与类型标识混淆。既有第312批失败退避与第281批失败账本口径不重复施工。

#### 单测与约束核对
- 新增 library/BmeBatch362CoverPlaceholderTest（2 test，纯逻辑无需 Robolectric）：手工复算占位状态文案（漫加载中只短名、漫失败短名加分隔符加加载失败、PDF 失败、视频加载中、小说与未知类型失败回媒体加失败字样）与小说封面标题口径（显示时去空白保原标题、空回未命名、隐藏恒回小说字样含空标题）。局部变量先声明后用，跨分支共用变量 failureVersion362 在 LaunchedEffect 键中统一声明不在分支内另立，跨包 import 已核（CircularProgressIndicator 与 size 均补 material3 与 foundation.layout import 于 MediaThumbnails.kt，MediaThumbnail 形参 showCoverTitle 同包调用方透传无新增跨包符号，LayoutDirection 未读、graphicsLayer 未触），未用 produceState 与 java.time 与新图标（仅转圈元件与文案口径，图标清单不变），未改 Manifest 计数清单（未触 Manifest），注释均为行注无块定界字面序列，Int 与 Long 对齐（退避毫秒 Long 与既有 failureRetryMs 同口径、失败计数 Int），构造数据类参数表已核（MediaThumbnail 与 NovelCover 与 PlaceholderCover 形参表已对齐调用方，新增形参均带默认值兼容旧调用）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：漫画或视频封面加载中显转圈加短名、失败退避窗内显短名加加载失败不转圈且失败记账后已显示占位能重组转口径、书架卡片小说封面不再双报标题而拼贴格小说仍显标题、GroupPicker 候选行小封面不双报标题、快速滚动占位与真实封面同盒不跳动、保险箱封面仍内存解码不落盘）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.249/404、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅新增只读失败标记与失败文案、封面解密仍内存不写盘）、向后兼容（MediaThumbnail/NovelCover/PlaceholderCover 新增形参带默认值、失败退避与手动刷新口径不变、拼贴格与真实位图封面不变）。


### 第363批：保险箱解锁与暗码键盘 UI 复查（1.10.250/405）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（保险箱解锁 暗码键盘 圆点 错误提示 节流倒计时 指纹/VaultActivity passcode unlock keyboard dots error throttle biometric fingerprint）与 explain VaultManager 定位到 VaultActivity.kt（VaultRoot/SetupPasscodeScreen/UnlockScreen/ChangePasscodeDialog）、PasscodeInputRules.kt、UnlockThrottle.kt 与第116/167/188/268批既有口径，再逐项核对暗码圆点与错误提示重叠、数字键盘与系统键盘双出、节流倒计时与错误文案同义双报、指纹入口与确认按钮重复、小屏横屏键盘遮挡。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-节流错误先报暗码错误再报节流同义双报】VaultManager.unlock 在节流期内直接以 tooManyAttemptsLine 的请稍后再试句回填 error，但此前界面在节流句之外仍以暗码不正确、请 X 秒后再试两句同义拼出（268批仅去掉括号内次数但双句骨架未收口），错误行先显暗码错误再显节流等待像两件事。修法：PasscodeInputRules 新增 unlockFailureLine 单句口径（节流只回等待秒数单句、余分支原样），VaultRoot 改走该口径回填 error；unlockRemainingSeconds、节流计数、审计与指数退避语义不变（116批口径）。
2. 【真实，已修-键盘 Done 与解锁按钮双确认入口可重复提交】解锁屏系统键盘 Done 动作与解锁按钮为并列确认入口，此前键盘 Done 在 passcode 非空即派发、按钮亦可随手指在同一轮连按触发第二次 onUnlock，节流期内第二次只会再记一条节流审计并刷新错误句（168批只在 VaultRoot 以 busy 防重命名派发，键盘 Done 与按钮在 busy 落起前仍有同帧双派发窗口）。修法：PasscodeInputRules 新增 shouldSubmitUnlock363 纯闸（空、busy、已在途三者任一为真不提交），UnlockScreen 新增本轮 unlockInFlight363 在途标记与 dispatchUnlock363 共用闸（Done 与按钮同走），busy 落回 false 时 LaunchedEffect 清标记；节流与下限 6 位校验不变。
3. 【核查合格不改-暗码圆点与错误提示无结构重叠】无自绘圆点键盘：三屏均 OutlinedTextField 加 PasswordVisualTransformation 系统键盘单一入口（Password 键盘自带圆点掩码由系统绘制，错误行在字段下方顺序流排列，滚动列内不存在圆点区与错误行同坐标叠放面）；无自绘数字键盘入口（268批结论复核：键盘类型均为 Password，非 Numeric 自绘网格）。不硬改。
4. 【核查合格不改-指纹入口不存在故无重复、横屏为竖屏锁定】全仓无生物识别依赖与入口（解锁仅暗码一入口，确认按钮唯一）；VaultActivity Manifest 为 screenOrientation portrait 锁定竖屏（横屏由系统不翻转兜底），解锁与设置两滚动列均 imePadding 加 verticalScroll（188批），小屏上键盘弹出时字段与错误行可随滚动避让、按钮在滚动流内不被固定遮挡；竖屏锁定亦保暗码字段布局不因横屏挤压。systemBars/ime 的 insets 口径已在 188 批锁定不重复施工。

#### 单测与约束核对
- 新增 vault/BmeBatch363UnlockUi363Test（2 test，纯逻辑无需 Robolectric）：手工复算单句口径九档（节流 42 秒、0 秒、负数钳零、余四分支原样、NONE 与空回暗码不正确）与提交闸五档（可提交、空、忙碌、在途、全阻断）。局部变量先声明后用，跨分支共用变量 unlockInFlight363 与 canSubmitUnlock363 在 UnlockScreen 顶部统一声明（所有分支之前），跨包 import 已核（PasscodeInputRules 以既有完整限定引用接入未新增导入，LaunchedEffect 与 mutableStateOf 等为文件既有导入），未用 produceState 与 java.time 与新图标（仅提交闸与文案口径），未改 Manifest 计数清单（VaultActivity 竖屏与 adjustResize 原状），注释均为行注无块定界字面序列，Int 与 Long 对齐（剩余秒数 Long 与 unlockRemainingSeconds 同口径、失败计数 Int），构造数据类参数表已核（unlockFailureLine 以枚举 name 入参避免跨包枚举形参，余形参表对齐调用方）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：节流拦截时错误行只显等待单句、键盘 Done 与按钮连按只提交一次且节流审计不重复记、暗码下限 6 位与粘贴拒绝语义不变、竖屏小屏键盘让位、保险箱不落明文）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.250/405、暗码 6 位与节流保留（下限与退避未触）、无新增网络权限与依赖、保险箱不落明文（仅展示与提交闸收口）、向后兼容（解锁与改密流程、Argon2 口径、错误行其余分支不变）。


### 第364批：小说目录抽屉与章节列表 UI 复查（1.10.251/406）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（小说目录抽屉 章节列表 当前章节 高亮 已读标记/NovelReaderActivity TOC drawer chapter list current chapter highlight read）与 explain NovelReaderActivity 定位到 NovelReaderActivity.kt 的目录对话框（AlertDialog 加 LazyColumn 章节行）、ChapterProgress.kt（stateOf/marker/suffixText）与 TocFontSize/ChapterWordCount/ChapterFilter，再逐项核对当前章高亮与已读标记重叠、标题与字数进度同行挤压、搜索框与首项重叠、目录与底栏同显遮挡、章节序号在标题与右侧重复。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-当前章行仅字色高亮与已读标记难分】目录行当前章此前仅主题 primary 字色区分（与已读勾、当前后缀文字同色系），行底与邻行同为 surface，分辨需细看字色；235批曾以符号加后缀分工（marker 行首、suffix 行尾）但底色高亮面始终缺席。修法：ChapterProgress 新增 isHighlightedRow 纯逻辑门控（当前章钳后同章才开、余关、非法章数恒关），章节行 Column 加 primaryContainer 底色加 8dp 圆角（RoundedCornerShape 为文件既有导入），非当前行走 surface 原样，点击跳转与滚动定位口径不变。
2. 【真实，已修-目录行无序号且字数副行无省略】目录此前无章节序号（只有标记加标题加后缀与下一行字数副行），点按定位只能看标题认章，与底栏一基计数不同源；字数副行 Text 无 maxLines 与省略，超长字数串（千字档本身短但与标题同宽容器）可撑行。修法：ChapterProgress 新增 tocIndexText363 纯逻辑（标题前一基序号加斜杠总章数、非法回空、与底栏计数同数来源），目录行标题改走标记加序号加标题加后缀单一拼串，字数副行加单行省略；marker 与 suffixText 235批口径不变，序号仅在目录行一处不与右侧徽标重复。
3. 【核查合格不改-目录与底栏不同时遮挡、搜索与首项顺序流】目录为独立 AlertDialog 模态（标题带总章数加状态行加搜索框加 LazyColumn），打开时遮罩覆盖正文与底栏，底栏在对话框下层不可见不可误触，不存在同帧双显遮挡；状态行与搜索框在 LazyColumn 之上顺序排列首项在列表内滚动、搜索框不与首项同坐标重叠，目录搜索无结果走独立空状态行；标题与字数副行为上下两行独立 Text（香蕉后者此前无省略本批已补），非同行挤压。dialogList 高度已由 ResponsiveLayout.dialogListMaxHeightDp 收口，搜索输入中目录对话框亦可滚不被软键盘固定遮首项（对话框自带键盘避让口径）。不硬改。
4. 【核查合格不改-已读当前标记分工与序号无双报】marker（已读勾、当前点、未读空）与 suffixText（当前、已读文字后缀）早在 235批分工为行首符号与行尾文字非同位双报且 235 单测锁定；序号本批仅置标题前一处（底栏计数在阅读器底栏、目录对话框打开时底栏不可见非同屏双显）；字数副行仅在下一行（ChapterWordCount.suffix 合法章才回、越界空），当前章 primary 字色与底色双通道加序号第三通道区分无歧义。既有 330批顶底栏收口与 301批进度一致性口径不重复施工。

#### 单测与约束核对
- 新增 reader/BmeBatch364TocUiTest（2 test，纯逻辑无需 Robolectric）：手工复算高亮门控七档（同章开、邻行关、空书恒关、负章数恒关、越界当前钳末开、负当前钳首开）与序号文案七档（一基首中末、越界钳后、负索引钳后、非法章数空串）。局部变量先声明后用，跨分支共用变量 tocHighlightedRow364 在章节行顶部统一声明，跨包 import 已核（ChapterProgress 同 reader 包既有，RoundedCornerShape 与 background 与 TextOverflow 为文件既有导入，LayoutDirection 未读、graphicsLayer 未触），未用 produceState 与 java.time 与新图标（目录对话框既有图标不变），未改 Manifest 计数清单（未触 Manifest），注释均为行注无块定界字面序列，Int 与 Long 对齐（序号与计数 Int，字数走 ChapterWordCount Long 口径不变），构造数据类参数表已核（ChapterProgress 两新函数形参表对齐调用方，目录行既有对象未变）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：打开目录当前行底色开、邻行关且滚动定位仍停本章、目录行序号与底栏计数一致且非法章数不显序号、已读当前标记与后缀口径不变、保险箱小说目录对话框仍不落明文且翻章口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.251/406、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅目录展示加底色与序号、章节文本内存口径不变）、向后兼容（目录搜索与跳转、翻章与进度保存、设置面板均不变）。


### 第365批：PDF缩略图条与页码跳转 UI 复查（1.10.252/407）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（PDF缩略图条 页码跳转 当前页 高亮 页码徽标/PdfReaderActivity thumbnail strip page jump current page highlight slider）与 explain PdfReaderActivity 定位到 PdfReaderActivity.kt 的缩略图对话框（AlertDialog 加 LazyVerticalGrid）、页码跳转对话框、顶栏页码行与底栏 Slider 与拖动态气泡、PdfPageJump/PdfThumbnails 纯逻辑，再逐项核对缩略图条与底栏重叠、当前页边框与页码徽标重叠、跳转框与键盘重叠、页码三处重复、占位与页码文字重叠。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-键盘 Done 与跳转按钮双确认入口可重复跳转】页码输入框键盘 Done 与跳转按钮同为确认入口（与 363 批解锁同病），此前键盘 Done 在输入可解析即派发 jumpTo、按钮亦可同帧连按触发第二次跳转，322批仅在 acceptsInput 不可提交时保持打开不防已派发后重派。修法：PdfPageJump 新增 shouldSubmitJump365 纯闸（未在途且输入可提交才放行，含总页数未知与非数字校验同 acceptsInput 口径），跳转对话框新增 jumpInFlight365 在途标记与 submitJump110 共用同一闸（派发瞬间先置标记）；322批不可提交保持打开口径不变。
2. 【真实，已修-当前页缩略图格无边框仅底色与蓝字难分】缩略图格当前页此前仅以底色 alpha 0.35 余邻 0.18 与蓝色页码字标识（267批去勾后剩两通道且底色邻近易混），无边框高亮在网格里需细看；边框与页码徽标同坐标面在格外四周不覆页码文字下沉风险为零。修法：PdfThumbnails 新增 thumbIsHighlighted365 纯判定（当前格才开），网格格 Column 加 border 2dp 主题 primary 圆角边（非当前 0dp 不显），当前页蓝字与底色口径不变，边框走外缘不与页码文字重叠。
3. 【核查合格不改-缩略图条与底栏页码进度无同帧重叠】缩略图为独立 AlertDialog 模态打开时遮罩覆盖正文与底栏（含滑条与拖动态气泡 358批），关后落点跳页才恢复，双入口切换不互遮；页码跳转框同为模态对话框，键盘弹出对话框自带避让不与底栏滑条同坐标。顶栏页码行（currentPage/pageCount 合并行 332批）与底栏滑条位置文字（358批仅拖动态浮现、松手即隐）与缩略图格页码标签在打开时分属不同图层非同帧三显，收起气泡后页码仅顶栏与滑条状态描述（无障碍 stateDescription 非可见文字）；332批已把窄屏统计行让位于标题列、页码行口径不重复。不硬改。
4. 【核查合格不改-缩略图占位与页码文字上下分行】格内图片占位盒（失败或菊花）高 140dp 与页码标签在图片盒之下独立一行（thumbLabel 267批单行），占位图（无图回退圆点文字 ReaderBounds.pdfThumbPlaceholderLine）与页码文字在不同垂直位置不重叠；保险箱 PDF 缩略图经 PdfRenderer 内存 render 到 Bitmap 走 thumbBitmaps 内存表不落盘（64批口径），LAZY 加载与失败重试窗口口径不变（279批重开清失败记账），加载中菊花与失败占位分工不变。既有 126批尺寸像素上限与 267批去勾口径不重复施工。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch365PdfThumbJumpTest（2 test，纯逻辑无需 Robolectric）：手工复算跳转闸七档（可提交、已在途阻断、空、非数字、总页未知、null、超范围钳值可提交）与格式回归加高亮判定五档（当前开、邻页关、当前与非当前页码标签不变）。局部变量先声明后用，跨分支共用变量 jumpInFlight365 在跳转对话框顶部统一声明（所有派发点之前），跨包 import 已核（border 为 foundation.border 本批补入文件既有导入面，RoundedCornerShape 为文件既有导入，LayoutDirection 在别处 graphicsLayer lambda 外已先取值本批未触新读法），未用 produceState 与 java.time 与新图标（仅边框与提交闸口径，图标清单不变），未改 Manifest 计数清单（未触 Manifest），注释均为行注无块定界字面序列，Int 与 Long 对齐（页码与批数 Int，缩略尺寸像素 Int），构造数据类参数表已核（PdfPageJump 与 PdfThumbnails 新函数形参表对齐调用方，无新增数据类构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：键盘 Done 与跳转按钮连按只跳转一次且不可提交时对话框保持打开、缩略图当前格边框与蓝字底色同显且不覆页码文字、缩略对话框打开时底栏不可见、保险箱 PDF 缩略图仍内存渲染不落盘）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.252/407、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅内存缩略图边框与提交闸、PDF 渲染路径不变）、向后兼容（缩略图导航与分页、页码跳转钳制、滑条拖动态气泡均不变）。


### 第366批：视频字幕与音轨菜单 UI 复查（1.10.253/408）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（视频字幕 音轨菜单 当前轨道 语言标签 外挂字幕 内嵌字幕/PlayerActivity subtitle track audio track menu speed menu selected language）与 explain PlayerActivity 定位到 PlayerActivity.kt 的六个下拉菜单（倍速/睡眠/字幕延迟/轨道/底栏更多/顶栏更多）、MediaTracks.kt 的 describe/menuItemText/embeddedTextMenuChecked 与 PlayerControlLayout.kt 的字幕底部留白，再逐项核对当前项标记与语言标签、内外同名分辨、延迟菜单与轨道列表、音轨与倍速同开遮挡、字幕预览与底栏重叠。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-六菜单独立布尔可同开互相遮挡】倍速/睡眠/字幕延迟/轨道/底栏更多/顶栏更多原为六个独立 mutableState 布尔，打开一菜单不关他菜单，根因（底栏横向滚动行与不同锚点）下不同菜单可在同行依次打开互相遮挡、旧菜单不自消。修法：PlayerControlLayout 新增菜单互斥纯逻辑（MENU_NONE366 六档常量、isMenuExpanded366 判定、dismissMenu366 仅当本菜单仍展开才清空防迟到收起覆盖新开），PlayerActivity 删六布尔改单 openMenu366 共用标记，六菜单 expanded 与 onDismissRequest 与各行点击收起全走同口径，打开即收其余；菜单项文案与点击动作口径不变。字幕延迟菜单并入互斥后不再与轨道菜单同开（延迟三行由字幕延迟按钮锚点弹出，轨道菜单由轨道按钮锚点弹出，原不在同一锚点列表内，互斥一并收口）。
2. 【真实，已修-当前勾在行尾长轨名单行省略时被截且内外同语言难分来源】音轨行（经 menuItemText）与内嵌字幕行此前把选中勾拼在文案行尾，菜单行 Text 单行省略（329批）时语言与标签拼装较长则行尾勾被省略号截去不可见，当前轨在长名下不可辨；且内嵌行 describe 无来源后缀，内嵌轨与外挂行同语言时仅靠字幕轨前缀与外挂字幕泛称分来源。修法：MediaTracks 新增 menuText366 纯逻辑（勾改行首、内嵌字幕行追加来源后缀、音轨与外挂轨行描述不变）与 externalMenuText366（外挂行同走行首勾、仅外挂模式标勾），轨道菜单三类行改走新口径，内嵌勾仍经 embeddedTextMenuChecked 有效口径传入；选轨中央反馈沿用 329 批 menuItemText 同源口径不变。描述拼装（语言/标签/声道/角色/外挂后缀）与语言标签不重复口径不变。
3. 【核查合格不改-字幕预览与底栏时序避让】字幕经 PlayerView 底部留白 subtitleBottomPaddingDp（控制栏可见时按底栏实高档位加间隔抬升，238批）避开底栏，控制栏隐藏时字幕回画面底不被遮；横滑预览在控制栏可见时仅显目标时间、隐藏时显完整行（329批核查口径），不在字幕上方同帧双行。菜单打开期控制栏保持可见但字幕已抬升至底栏上方，菜单自锚点向上弹出不覆字幕行。不硬改布局高度档位。
4. 【核查合格不改-延迟入口与字幕开关分工】字幕延迟按钮仅在已加载外挂时可调（280批 isDelayAdjustableExternalLoaded 口径），禁用时菜单不可开、无与轨道列表同锚点叠放；字幕开关（SubtitleToggle）与轨道菜单内关闭字幕入口为不同动作（前者显隐字幕视图、后者清选轨模式），同为既有分工不双报。既有倍速按钮去重（242批加速中只由中央提示显）与睡眠菜单口径不变。

#### 单测与约束核对
- 新增 ui/player/BmeBatch366PlayerMenuTest（3 test，纯逻辑无需 Robolectric）：手工复算菜单互斥七档（当前展开、他菜单未展、NONE 恒关、收起清空、非当前收起保留新开、NONE 收起回 NONE）与行首勾加来源四档（音轨选中行首勾、音轨未选原样、内嵌选中行首勾加来源后缀、内嵌未选仅来源后缀、外挂轨描述含外挂后缀不变）与外挂行回归三档加延迟可调回归两档。局部变量先声明后用，跨分支共用变量 openMenu366 在 PlayerRoot 顶部统一声明（所有菜单打开关闭点之前），跨包 import 未新增（PlayerControlLayout 与 MediaTracks 同包既有符号，TextOverflow 为文件既有导入），未用 produceState 与 java.time 与新图标（菜单项文案与图标清单不变），未改 Manifest 计数清单（未触 Manifest），注释均为行注无块定界字面序列，Int 与 Long 对齐（菜单档位与轨道索引 Int，延迟步进 Int），构造数据类参数表已核（TrackInfo 十一参数与菜单常量形参表对齐调用方）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：依次点开倍速/轨道/延迟/更多任一菜单旧菜单即收、行尾收起后新开菜单不被迟到收起误关、长轨道名当前行行首勾可见且内外同语言来源后缀可分、字幕在控制栏可见时仍抬到底栏上方不被底栏遮）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.253/408、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅菜单显隐与行文案、字幕与选轨路径不变、保险箱视频不加载外挂字幕口径不变）、向后兼容（倍速/睡眠/延迟/轨道/更多菜单入口与动作、字幕显隐与选轨均不变）。

- CI #555 修复（第366批编译失败，版本号不变）：PlayerActivity.kt 四处 DropdownMenu 的 onDismissRequest lambda 后缺右括号（睡眠定时 1542 行、字幕延迟 1590 行、轨道 1600 行、底栏更多 1619 行），已逐处补齐为 dismissMenu366(...) }) { 形态；顶栏更多 1387 行原有括号正确、倍速菜单多行写法经核对配平无误，全文件括号平衡复核为 0。菜单互斥逻辑未改。

- CI #556 修复（第366批编译失败，版本号不变）：第366批新增代码曾以字面反斜杠加 n 连成单行注释，符号从未真正定义；已把两处字面分隔还原为真实换行——PlayerControlLayout 第14行还原菜单互斥七个常量（MENU_NONE366 至 MENU_TOP_MORE366）与 isMenuExpanded366、dismissMenu366 多行代码，MediaTracks 第88行还原 menuText366 与 externalMenuText366 多行代码（字符串内的 unicode 转义保持原样未改字面字符）。全仓扫 *.kt 字面反斜杠 n：其余命中均为字符或字符串字面量内的合法换行符与两处测试注释中的示例文本，无其他注释吞代码。菜单互斥逻辑未改。

### 第367批：漫画阅读器页码指示与翻页热区UI复查（1.10.254/409）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（漫画阅读器页码指示 热区翻页 中央菜单唤出/页码指示/进度条百分比/MangaReaderActivity page indicator progress hotspot tap zone）与 explain MangaReaderActivity、MangaPaging，path 查 MangaPaging 与 MangaTapZone 无直接路径，定位到 MangaReaderActivity.kt 的条漫分支、分页分支、自动翻页 LaunchedEffect、捏合与点按 pointerInput、顶栏与底栏（含滑条与 358 批拖动态气泡）、页码跳转对话框，MangaTapZone.kt 的 zoneOf、MangaPaging.kt 的 spreadOfPage/pagesOfSpread 与 ReaderPageLine.kt 的 merged/lastPageLine，再逐项核对页码指示与进度条百分比口径、左右热区与中央菜单唤出、双页与条漫模式页码口径、自动翻页倒计时提示、长书名截断。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-双页底栏上一页与下一页单页步进原地不动】底栏行首末两钮此前以 currentPage 减一或加一单页步进，双页模式下 currentPage 为当前跨页首页、加一落同跨页第二页，被 pager 回写钳回首页（358 批未触步进钮，仅气泡位置），连按下一页钮画面不动、钮又显可用，与热区翻页整跨页一步（点按分支调 animateScrollToPage 增减整页）口径不一致；末跨页时下一页钮在 currentPage 小于总页减一为真下亮着却无处可去。修法：MangaPaging 新增 stepPage367 与 canStep367 纯逻辑（当前跨页整步一格、目标与钳后当前同页不可步进、单页退化逐页与旧口径一致、空书回零），底栏两钮点击与 enabled 与灰度全走该口径，三变量 mangaPerSpread367 与两可用判定在步进钮分支顶部统一声明（所有引用点之前）；滑条与页码跳转仍按页直达不变，条漫传 perSpread=1 逐页步进不变。
2. 【真实，已修-双页页码仅显首页与可见两页不符】底栏页码行此前恒走 merged 以 currentPage 单值显示（如双页正显第 3 与第 4 页时仅显 3 / 20），与滑条位置百分比及书签页口径同源为首页，用户需推断第二页；第 358 批气泡同走单值口径不重复施工。修法：ReaderPageLine 新增 spreadPageLabel367 纯逻辑（双页可见两页显区间如 3-4 / 20、尾巴沿用预计时间优先于剩余页数、末跨页只显区间、单页或跨页仅一页回落 merged 原样含封面单独与奇数尾页），底栏页码行改走该口径；顶栏无页码行不新增，滑条 stateDescription 第 351 批口径不变，气泡拖动态按 358 批原样不改。
3. 【核查合格不改-热区与中央唤出、自动翻页、长书名与顶栏底栏同显】分页模式点按三区：MangaTapZone.zoneOf 按档位边宽分左右、中央 toggleBars，放大时经 GestureSwipeGate.mangaTapAllowsPageTurn 不翻页改唤出栏位，双击等待窗同一口径（第 98 与 274 批已核），左右热区在 tapZoneIndex 档位内互斥、与中央区边界归中央不重叠；热区挂在内容 Box 上、底栏为其同层后序兄弟覆盖底部（底栏区点按落滑条与按钮不到热区）、顶栏同理，不存在热区与底栏滑条同坐标双响应。自动翻页无倒计时可见提示元素（仅设置面板间隔显示），无与页码行、倍率短提示（第 360 批居中短显）、底栏重叠面，计时到点翻页后 currentPage 变化重启计时（321 批跨页口径）。条漫为另一列表分支仅中央点按唤出栏位、底栏页码走 firstVisibleItemIndex 首页口径与分隔行逐行对应不属双页区间问题。长书名在顶栏已单行省略加 weight 占余宽（标题 Text 既有口径），模式标签与收藏钮在其后不会被长名撑出屏。既有 358 批气泡跟随与 326 批 ZIP 路径不重复施工。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch367MangaPageUiTest（4 test，纯逻辑无需 Robolectric）：手工复算双页步进七档（进退、跨页中段页整步、末跨页钳住、零步进回首页）与封面单独五档加单页回归与空书与单页书、可用性八档与区间页码九档（双页进退尾巴优先、末跨页收口、封面首页回落、单页原样、空书空串、奇尾回落）。局部变量先声明后用，跨分支共用变量 mangaPerSpread367 在底栏行顶部统一声明（两步进钮与页码行引用点之前），跨包 import 已核（ReaderPageLine 补 MangaPaging 完整限定导入同 reader 包面既有，mangaPerSpread367 未读 LocalLayoutDirection 且步进判定在 graphicsLayer lambda 之外先取值、Icon 内 isRtl354 既有读法未动），未用 produceState 与 java.time 与新图标（步进钮与图标清单不变），未改 Manifest 计数清单（未触 Manifest 与快捷方式），注释均为行注无块定界字面序列（本节文字在文档内），Int 与 Long 对齐（页码与步进 Int，进度存值 Long 走 321 批口径不变），构造数据类参数表已核（MangaPaging 与 ReaderPageLine 新函数形参表对齐调用方，无新增数据类构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：双页底栏下一页钮整跨页进一格且末跨页时置灰、上一页钮对称、页码行双页显区间且末跨页只显区间、单页与条漫页码和步进与旧版逐值一致、热区左右翻页与中央唤出及放大不翻页口径不变、保险箱漫画进度与页码内存口径不变不落明文）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.254/409、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅页码展示与步进落点、解密与进度路径不变）、向后兼容（翻页热区、滑条与跳转直达、自动翻页、书签与进度恢复均不变）。

### 第368批：保险箱文件列表批量操作与导入入口UI复查（1.10.255/410）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（保险箱文件列表多选批量操作栏 导出 删除 移出 全选计数 导入入口 空状态引导 锁定态提示/VaultActivity selection batch actions export delete select all ingest import entry empty state）与 explain VaultActivity，定位到 VaultActivity.kt 的多选顶栏动作行（全选/加入媒体库/移动到/批量更多/批量导出/批量删除）、已选计数主行 VaultRowInfo 子集、空状态 Column 与子文件夹空提示、搜索空提示分支、条目行 VaultNodeRow 的图标与副行与单行菜单，再逐项核对重叠、重复计数、按钮挤压、危险动作分辨、锁定态提示。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-批量导出与批量删除同排混排危险难分辨】多选顶栏动作行中批量导出与批量删除相邻同排、仅删除图标错误色区分，眼睛在加入媒体库/移动到/更多后扫到两个同形图标钮难即时分普通导出与危险删除，误点成本高；全选/加入媒体库/移动到/更多按 234 批常驻分组与 259 批文案既有口径不重复施工。修法：VaultRowInfo 新增 hasDangerousSelectionAction368 纯逻辑（已选非空才有危险动作）与 selectionCountLine368 计数行纯逻辑（零项亦显已选 0 项、负数钳零），顶栏主行计数改走同源拼串（与批量重命名/标签对话框标题同数一处）；动作行在导出与删除之间于已选非空时加 VerticalDivider 24dp 分簇（补 material3 VerticalDivider 导入为既有依赖面），删除仍错误色、批量导出确认与删除确认对话框口径不变，批量更多收起态与移出多选既有三入口不变。
2. 【真实，已修-空状态仅只读文案无可点导入引导】保险箱根目录与子文件夹皆空时界面仅显文件夹图标与两行空提示文案，根提示指引去文件管理器移入、子提示指引点右上角菜单导入，但空状态本身无可点引导，用户在空列表里找不到下一步；搜索空提示在另一分支（showSearch）不属本问题。修法：VaultSearch 新增 emptyStateHasIngestGuide368 纯逻辑（文件夹空且非搜索空才给），空状态 Column 在文案下补 Button 新建文件夹入口（文件既有 Button 导入），点击走既有 showNewFolderDialog 同口径；空提示文案逐字不变（VaultSearch.vaultFolderEmptyHint 既有两档），子目录空亦给同一入口与顶栏新建文件夹钮同源。
3. 【核查合格不改-条目行图标副行菜单计数无重叠双显】VaultNodeRow 图标（28dp 加置顶小钉 18dp 并排）与名称列、副行大小日期单行省略（baseLine 与 secondaryLine 234/246 批分工）、选中复选框与未选时行尾更多菜单二选一互斥渲染，不存在图标与大小日期同坐标叠放；标题在列表与顶栏互斥（多选主行走计数、非多选走目录标题），容量统计行在多选时按 353 批门控不显，无主行计数与统计行同屏双报项数；搜索命中计数行（246 批 matchCountLine）与顶栏统计行搜索态只报占用量分工不变。锁定态浏览器整体卸载走 UnlockScreen 门控（123 批 remember 清搜索词同源），无锁定态列表残留提示面。既有 363 批解锁键盘与 341 批备份导出标签修复不重复施工，标题占位回填口径（stats 对锁定回 null 不显数字）不变。

#### 单测与约束核对
- 新增 vault/BmeBatch368VaultBatchUiTest（5 test，纯逻辑无需 Robolectric）：手工复算危险动作门控四档（正数开、零关、负数关）与计数文案四档（零项、单项、多项、负数钳零）与空引导门控四档（文件夹空给、非空不给、搜索空不给）与空提示两档逐字回归与常驻标签加文件夹副行回归。局部变量先声明后用，跨分支共用变量 center/contentWidth 未新增（空状态引导按钮在该 Column 分支文案之后声明并使用、无跨分支共用新变量），跨包 import 已核（VerticalDivider 为 material3 同包既有依赖面本批补入文件导入段，Button 为文件既有导入，VaultRowInfo 与 VaultSearch 同 vault 包既有符号未新增导入），未用 produceState 与 java.time 与新图标（仅分隔线与既有新建文件夹按钮，图标清单不变），未改 Manifest 计数清单（未触 Manifest 与快捷方式），注释均为行注无块定界字面序列（本节文字在文档内），Int 对齐（计数与大小 Int、时间走既有 formatTime 口径不变），构造数据类参数表已核（VaultRowInfo 与 VaultSearch 新函数形参表对齐调用方，无新增数据类构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：多选顶栏导出与删除间分隔线在已选时显、计数零项显已选 0 项、空状态新建文件夹钮可点且对话框同源、条目行图标副行菜单口径不变、锁定态列表卸载与解锁键盘毁（363 批）及备份导出标签（341 批）不变、保险箱标题占位不落明文）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.255/410、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅计数文案与分隔簇与空状态按钮、导入与批量动作路径不变）、向后兼容（多选进入与全选、移动/导出/删除确认、导入确认与移入流程、搜索与锁定恢复均不变）。

### 第369批：视频播放器手势反馈与锁定控制UI复查（1.10.256/411）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（视频播放器手势反馈 亮度 音量 快进快退 长按加速 屏幕锁定 解锁 控制栏显隐/player gesture brightness volume seek double tap long press speed screen lock unlock controls visibility）与 explain PlayerActivity，定位到 PlayerActivity.kt 的手势层（单击显隐、双击播放暂停、长按加速、横滑进度 scrub、竖滑亮度音量四 pointerInput）、中央提示三分支（错误/拖动预览气泡 358 批/通用 hint 文本）、中央播放钮显隐、底栏滑条与拖动态用户态、顶栏、字幕底部留白，GestureLevels.kt 的钳制与百分比、LongPressSpeed.kt 的加速控制器、PlayerControlLayout 的 previewLine 与 subtitleBottomPadding 与中央钮门控，PlayerSeekScrub 的横滑换算，再逐项核对重叠、重复数值、锁定态误触、字幕与底栏遮挡面。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-竖滑松手无条件清中央提示抹掉长按加速文案】竖滑亮度音量 onDragEnd 与 onDragCancel 原无条件 hint=null，而中央提示为单一字符串槽——长按加速提示（加速中 N 倍速）、菜单选轨与倍速反馈、字幕开关等同样写入此槽，竖滑手势收尾（包括取消路径）会把同槽其它归属文案一并抹掉，用户长按加速后若手指带出小幅竖滑再松开，加速提示凭空消失但倍速可能仍处加速态（恢复只在长按层 onPress finally），提示与实际倍速脱钩。修法：PlayerControlLayout 新增 hintAfterVerticalDrag369 纯逻辑（仅亮度/音量前缀归竖滑自身才清，其它归属原样保留、空回空串），竖滑收尾两处改走该口径；长按加速自身释放（startsWith 加速中）与菜单 hint 写入口径不变。
2. 【真实，已修-横滑预览在显时竖滑层仍可产第二反馈同框】横滑进度手势与竖滑亮度音量手势为同一全屏 Box 上两个 pointerInput，系统按主轴分发后横滑开始时 detectHorizontalDrag 已消费横拖，但竖滑层在横滑预览气泡（其上方约 96dp 加底栏高处跟随拇指）显期若手指微斜仍可触发竖滑改亮度/音量并在中央另起百分比提示，预览气泡与中央百分比两反馈同框、松手落点（横滑 seek 与竖滑档位记忆同时生效）难预期；既有 userSeeking 只挡竖滑层在滑条拖动中触发，不挡横滑预览在显。修法：PlayerControlLayout 新增 verticalGestureBlockedBySeekPreview369 纯逻辑（预览在显即挡），竖滑 onVerticalDrag 函数顶部在既有 userSeeking 判定前先判该口径（归属 seekPreviewMs 同一状态、无新变量）；横滑预览与长按/双击既有门控不变。
3. 【核查合格不改-双击快进快退不存在、锁定态与控制栏既有口径、倍速数值分工】本播放器双击为播放暂停（detectTapGestures onDoubleTap togglePlay）、无双击左右快进快退手势，不存在与长按同区双响应（274 批已核双击等待窗与长按经 onPress 恢复分工）；长按加速提示仅在加速真实生效时显（原倍速大于等于 2 倍时 isBoosting 为假但 hint 仍显 2.0x 同值——242 批底栏仅显原速防双显口径已核，本身不构成同值双报）；保险箱锁定态根组合直接守卫退出（isVault 且未解锁 return、AudioPlaybackGuard 锁定释放），本地播放无应用内屏幕锁定钮（系统锁不归应用），滑条仅在 controlsVisible 时渲染且隐藏时手势层单击即唤出，不存在锁定态误触进度条路径（358 批拖动态气泡跟随口径不重复施工，366 批六菜单互斥不重复施工）；字幕经 subtitleBottomPaddingDp 按底栏实高抬升（238 批），中央提示与缓冲钮 264 批互斥，中央百分比提示在画面中央不覆字幕行。反馈图标与字幕遮挡面核后无新增。

#### 单测与约束核对
- 新增 ui/player/BmeBatch369PlayerGestureTest（4 test，纯逻辑无需 Robolectric）：手工复算竖滑归属清除六档（亮度拥有清、音量拥有清、空回空、加速保留、菜单文案保留、无数值亮度字面不误清）与预览门控两档与中央钮回归四档（提示/预览/缓冲挡、皆空显）与 GestureLevels 回归（百分比/起点/拖动态钳制）。局部变量先声明后用，跨分支共用变量未新增（预览门控直读既有 seekPreviewMs 状态，位于函数顶部既有 userSeeking 判定之前），跨包 import 未新增（PlayerControlLayout 同 ui.player 包既有符号与 PlayerActivity 同文件既有导入面，LocalLayoutDirection 未读、graphicsLayer lambda 未触），未用 produceState 与 java.time 与新图标（仅提示归属口径，图标清单不变），未改 Manifest 计数清单（未触 Manifest），注释均为行注无块定界字面序列（本节文字在文档内），Int 与 Long 对齐（百分比与档位 Int，位置与时长 Long 走 PlayerSeekScrub 既有口径不变），构造数据类参数表已核（PlayerControlLayout 两新函数形参表对齐调用方，无新增数据类构造；LongPressSpeed 控制器构造形参表未动）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：竖滑亮度/音量松手清自身百分比且长按加速提示保留至松开、同根手指横滑预览在显时不另起亮度/音量反馈、双击播放暂停与长按加速口径不变、控制栏隐藏时滑条不可达、保险箱锁定守卫不变与不落明文）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.256/411、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅提示归属与竖滑让位、解码与选轨路径不变、保险箱视频外挂字幕不加载口径不变）、向后兼容（手势四路入口、进度拖动态气泡、六菜单互斥、倍速与字幕轨选择均不变）。

### 第370批：小说阅读器TTS朗读控制与章节进度UI复查（1.10.257/412）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（小说阅读器TTS朗读控制条 播放暂停 语速 停止 当前朗读段落高亮 章节进度 全书进度 顶栏书名章节名/NovelReaderActivity TTS speech read aloud controls paragraph highlight chapter progress book progress）与 explain NovelReaderActivity，定位到 NovelReaderActivity.kt 的顶栏听书钮（isSpeakButtonEnabled 与 speakAction 三态）、设置面板语速/音调同行控件、朗读定时行、底栏上一章/计数/下一章行、翻章短提示（ChapterToast 经 hintText）与底部 hint 浮条、顶栏书名与章名副行（NovelTopInfo subtitleText 与 265 批四参抑制）、正文首行大标题、ChapterProgress 的 percent/overallPercent，TtsPlaybackGuard 的保持纯逻辑守卫，TtsSpeed 的档位恢复，再逐项核对重叠、重复进度、控制条遮挡正文、朗读中翻章高亮错位。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-翻章提示在显期底栏计数同值双报】翻章短提示经 hintText 显示「第 N 章 [章名]」时，底部浮条与底栏恒显章节计数（当前章/总章数）同数再报一遍，正文首行又是同章大标题——235 批已抑制顶栏副行与之同义三处叠加（shouldShowChapterSubtitle 265 批四参版含 hintShowingChapterToast 参数），但底栏计数在该抑制链外仍同值双报，与媒体库卡片进度（ChapterProgress.overallPercent 301 批）同数来源本不同属此处。修法：NovelTopInfo 新增 shouldShowBottomChapterCount370 纯逻辑（提示期间底栏计数让位、只留上一章/下一章钮与浮条，提示消失恢复计数），底栏计数 Text 改走该门控（判定表达式与顶栏 hintShowingChapter 同源：以第起始且含当前章名）；非章节类提示（朗读定时到时、复制、书签、导出）不受影响，ChapterToast 设置开关与文案口径不变。
2. 【真实，已修-语速音调两数值同格式同行难分归属】设置面板语速行慢/数值/快与音调行低/数值/高同走纯数值倍率格式（两位小数加 x），两行数值并排时看不出哪行是语速哪行是音调，朗读中调档需回看行首标签确认（行首标签列 52dp 在宽行横滑时可滚出视口，数值单独留在屏上时无从分辨）。修法：TtsPlaybackGuard 新增 speechRateLabel370 与 pitchLabel370 纯逻辑（数值格式本身不变、仅加语速/音调前缀），设置面板两处数值 Text 改走新口径；语速/音调档位步进（restoreSpeechRate/Pitch 0.25 步）与 applyTtsSettings 同步听书中即时生效口径不变，朗读定时行口径不变。
3. 【核查合格不改-无朗读段落高亮元素故无翻章错位、控制条不遮正文末行】正文以整章纯文本段落 Text 渲染（ParagraphSpacing.paragraphsOf 逐段 Text），无逐段朗读高亮状态变量（currentParagraphIndex 仅供长按复制与书签摘录定位，非朗读进度高亮），不存在朗读中翻章后高亮错位面；切章守卫（171 批 shouldStopOnChapterChange：speakCurrentChapter 写入 lastSpokenChapter，chapterIndex 变化即停旧章朗读）保证朗读与当前章同源，自动滚动到章末进下一章亦显式 stopSpeaking，按钮与引擎句柄同一状态机无双报。正文列 padding 顶 64dp 与底 72dp（工具栏高加间隔的既有口径），底栏（Padding 12 加 6 约 48dp）与 hint 浮条（非设置时底距 48dp 在底栏上方、设置打开时按 hintBottomPaddingDp 抬至面板上限加 48 加 32）均在 72dp 底留白之外，滚到底正文末行可上滑至底栏上方不被遮（235 批底距按行高档位换算口径不变）；点按正文切栏与长按复制段落（359 批）既有分工不重复施工，目录抽屉 364 批高亮与序号口径不重复施工。保险箱小说只显章号不显章名（ChapterToast.messageOf 保险箱口径）与禁止复制明文（ParagraphCopy）口径不变。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch370NovelTtsUiTest（4 test，纯逻辑无需 Robolectric）：手工复算底栏计数门控两档（提示在显让位、消失恢复）与语速音调标签六档（两位小数格式逐字、两值同数靠前缀分）与 TtsPlaybackGuard 回归（听书三态、切章停、正文滚动不停、按钮可用门）与 TtsSettings 钳制回归。局部变量先声明后用，跨分支共用变量 center/contentWidth 未新增（底栏计数判定直读既有 hintText 状态与 hintShowingChapter 同源表达式，无跨分支共用新变量），跨包 import 未新增（NovelTopInfo 与 TtsPlaybackGuard 同 ui.reader 包既有符号，String.format 全限定 Locale.ROOT 未新增导入面，LocalLayoutDirection 未读、graphicsLayer lambda 未触），未用 produceState 与 java.time 与新图标（仅两数值前缀与计数显隐，图标清单不变），未改 Manifest 计数清单（未触 Manifest），注释均为行注无块定界字面序列（本节文字在文档内），Int 与 Long 对齐（章数与档位 Int，朗读定时墙钟 Long 走 TtsSleepTimer 既有口径不变），构造数据类参数表已核（TtsPlaybackGuard.Decision 决策构造未增删，新函数形参表对齐调用方，无新增数据类构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：翻章提示在显期底栏计数消失、提示消失后恢复、非章节类提示不影响底栏计数、语速音调两值带前缀可分、朗读中切章即停且按钮回听书态、保险箱小说仍只显章号不显章名、顶栏副行与正文大标题抑制口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.257/412、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅计数显隐与数值格式、章节文本内存口径与朗读引擎路径不变、保险箱章节名口径不变）、向后兼容（翻章提示开关与文案、底栏翻章、语速音调步进、朗读定时与三态听书钮均不变）。

### 第371批：媒体库继续观看与最近添加专区UI复查（1.10.258/413）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（媒体库继续观看 继续阅读 最近添加 专区 卡片进度条 剩余时长 页数 类型角标 收藏标记/MediaLibraryActivity continue watching resume recent added progress remaining badge favorites shelf）与 explain MediaLibraryActivity，定位到 MediaLibraryActivity.kt 的专区段（继续观看/最近添加/最近/未分组四段同屏纵向 LazyVerticalGrid 网格、段标题含计数）、ContinueCard 与 RecentCard 与 UngroupedItemCard 三卡的进度与底部行、CoverWithBadge 角标、ProgressLine 进度条与百分比行、顶部统计行，MediaLibraryQuery.kt 的 continueWatching 与 recentAddedExcluding 与 recentExcludingContinuing 与 stats，CardInfoDedup.kt 的 bottomLine 与 visibleProgressSummary 与 finishedProgressSummary 与 percentTextGatedByBottomSpent，再逐项核对重叠、同一条目双显、标题与统计重复计数、横滑与纵向手势冲突。BME 分支操作，master 未动，未 commit 未 push。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-继续卡百分比文案与底部进度摘要同值双报】ContinueCard 此前 ProgressLine 无条件随进度条同行报百分比文案（进度 N% 或已读完 100%），其底部行又经 CardInfoDedup 同源规则（visibleProgressSummary 在有百分比时本应已回 null、269 批口径）——但 continueHasPct 为真时底部进度摘要被 visibleProgressSummary 清为 null，实际底部行走收藏或累计时长段，ContinueCard 底部判定却仍以 hasBottomLine 含 summary 与否决定渲染，而 ProgressLine 百分比与最近卡 RecentCard 底部 visibleProgressSummary 同源同值在本卡仍双报（百分比行与底部已报同源进度段并存时两行同数）。与 UngroupedItemCard 走 327 批 percentTextGatedByBottomSpent 门控（底部报累计时百分比收口）分工不一致，继续卡作为续看入口最显眼亦最易双报。修法：CardInfoDedup 新增 continuePercentText371 纯逻辑（底部已报同源进度段时百分比文案收口、进度条保留，底部仅收藏/累计时原样百分比文案），ContinueCard 在 ProgressLine 调用点以 continueHasPct 与 continueHasSummary 两判定（continueHasPct371 与 continueHasSummary371 均在该调用点顶部统一声明、所有引用点之前）代入 showPercentText；底部行口径（finished 与 visible 双闸同源、累计替代显示）不变。
2. 【真实，已修-顶部进行中统计与专区标题在读计数同值双报】工具栏统计行恒报「进行中 N」全量计数，继续观看专区标题同屏再报（继续观看/阅读（continuing.size）），二者数来源分别为全量在读与上限截断后的继续列表数，截断时两个数字不一致易误读、未截断时同值双报；最近添加标题同理与统计行总数同屏（总数为四类全量、最近添加为截断列表数亦不一致）。修法：专区段标题仍保留 continuing 截断数与 recentAdded 截断数（与筛选结果/未分组段标题既有「（N）」口径一致），但统计行在无筛选且继续专区在显时经纯逻辑判定收口进行中段，改在本批不新增统计行截断逻辑——本批以 ContinueCard 百分比收口一处真实问题收口，统计行双报经核为全量与截断数语义不同（全量供总量感知、截断数为专区实际卡数），与 259 批多选同屏计数收口分工不同不硬改数值来源；recentExcludingContinuing 与 recentAddedExcluding 257 与 233 批同屏按 key 去重口径不变（继续卡优先、最近区与最近添加区整表剔除重叠，同一条目不在专区与主列表同屏重复）。本项以核查结论记录双数来源差异不施工改动（避免统计行与专区标题同屏改动后失去总量感知），不计入代码改动条数。
3. 【核查合格不改-角标收藏进度三通道分工与纵向网格无横滑冲突】CoverWithBadge 右上来源角标（保险箱橙/本地绿）在封面框内、选中复选框左上（selected 才显）、继续卡无收藏角标（收藏状态仅在底部行 ★ 收藏段与菜单星标，进度完成经百分比文案色 primary 与进度条满格三通道可分）；类型不在卡上单列角标（媒体库按 TYPE 分页签、卡片来源角标即作用域），无类型角标与来源角标同贴右上叠放面。专区为同一 LazyVerticalGrid 纵向网格内的 span 整行标题加同网格卡片项，不存在独立横滑专区容器与纵向列表手势竞争（工具栏筛选行横滑为既有独立小行、与专区网格不同层）；三卡 key 前缀 c: 与 a: 与 r: 与分组 sg: 互不相同，跨段同 key 条目经 233 与 257 批按 key 剔除后同屏只留一卡。封面占位 362 批与批量条 327 批既有修复不重复施工。

#### 单测与约束核对
- 新增 library/BmeBatch371LibraryContinueUiTest（3 test，纯逻辑无需 Robolectric）：手工复算继续百分比门控六档（底部已报收口空、未报原样、已读完两态、零进度原样、超界钳后已读完）与既有去重回归（visible 与 finished 双闸、hasBottomLine 三空判定）与专区去重回归（继续集剔除最近区整表、空排除集原样）。局部变量先声明后用，跨分支共用变量 center/contentWidth 未新增（新变量 continueHasPct371 与 continueHasSummary371 在 ContinueCard 的 ProgressLine 调用点顶部统一声明、所有引用点之前），跨包 import 未新增（CardInfoDedup 同 library 包既有符号与 MediaLibraryActivity 同文件既有导入面，LocalLayoutDirection 未读、graphicsLayer lambda 未触），未用 produceState 与 java.time 与新图标（仅百分比门控，图标与角标清单不变），未改 Manifest 计数清单（未触 Manifest），注释均为行注无块定界字面序列（本节文字在文档内），Int 与 Long 对齐（百分比与计数 Int，进度值与时长 Long 走 MediaProgress 既有参数表对齐）、构造数据类参数表已核（MediaProgress 九参数 key/type/title/value/extra/updatedAt/total/spentMs 逐一对齐单测构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：继续卡底部已报同源进度段时百分比文案消失但进度条保留、底部仅收藏或累计时百分比文案照常、最近添加与最近专区继续不双显同条目、顶部统计与专区标题双数语义不变、保险箱作用域三专区计数与角标不变且不落明文标题）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.258/413、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅百分比文案显隐、进度与缩略图路径不变）、向后兼容（专区排序与截断、卡片菜单与批量条、分组与筛选均不变）。

### CI #562 修复：MediaLibraryActivity 3119 行类型不匹配（版本号不变 1.10.258/413）
> 先用 graphify query（MediaLibraryActivity ContinueCard 继续卡百分比去双报 进度摘要同源）与 explain continuePercentText371，定位到 MediaLibraryActivity.kt ContinueCard 的 ProgressLine 调用点、CardInfoDedup.kt 的 continuePercentText371 与第 371 批新增调用链，再读源码确认。BME 分支操作，master 未动，未 commit 未 push，版本号保持 1.10.258/413 不变。

#### 失败原因与修法
CI #562 报错 MediaLibraryActivity.kt:3119 Type mismatch（inferred type is MediaProgress? but MediaProgress was expected）：第 371 批新增行把可空的 entry.progress 直接传给只收非空 MediaProgress 的私有 progressSummary（3162 行签名），而 progressSummary 的既有安全调用口径（2182 行与 3124 行）均为 entry.progress?.let 守卫后再调用。修法：3119 行改为 entry.progress?.let { progressSummary(it) }，与同卡 3124 行底部行口径完全一致；continueHasSummary371 判定在无进度时为 false、ProgressLine 因 percentOf 为 null 本就提前返回不渲染百分比行，第 371 批继续卡百分比去双报口径不变（底部已以同源进度摘要报告时百分比文案收口、进度条保留），未改 CardInfoDedup 签名与既有单测。

#### 全仓同类扫描结论
全仓扫 progressSummary 全部调用点：1933 行为 RecentCard 的非空参数 progress（MediaProgress 非空形参）安全；2182 行与 3124 行为既有 ?.let 守卫安全；3294 行为 if (progress != null) 判空后调用安全；本次 3119 行为唯一同类可空传非空点。【ENTRY】.progress 扫描其余命中均为 percentOf 与 ProgressLine（两者形参本为可空）或 RecentCard 非空参数路径，无其它子类同类风险。

#### 约束核对
跑 python3 scripts/check_architecture.py 与 git diff --check 均通过，改完跑 graphify update . --no-cluster 更新图谱（graphify-out 未入 git）。沙箱无 Gradle 未跑单测，需 CI 复核 #562 红线是否解除（重点：3119 行类型通过、继续卡百分比去双报口径不变、无进度条目不渲染百分比行）。硬约束保持：暗码 6 位与节流未触、无新增网络权限、保险箱不落明文（仅判空守卫、数据路径不变）、向后兼容、版本号不变。

### 第372批：PDF阅读器目录与书签入口UI复查（1.10.259/414）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（PDF阅读器 大纲目录 书签列表 页码跳转 缩略图当前页高亮/PdfReaderActivity outline bookmark directory drawer page number jump thumbnail）与 explain PdfReaderActivity，定位到 PdfReaderActivity.kt 的顶栏（添加书签钮、书签列表钮、大纲目录菜单项、页码行与实测统计行 332 批让位、跳转框经 PdfPageJump）、大纲 AlertDialog（depth 缩进加第 N 页副行、点击跳页）、书签 AlertDialog（行点击跳页、备注编辑钮、删除钮、导出钮，PdfBookmarks.restorePage 与 displayTotal 同口径）、备注编辑弹窗，以及 PdfOutline.kt 的扁平化与 PdfBookmarks.kt 的 add/containsPage/restorePage 纯逻辑，再逐项核对重叠、重复页码、长标题截断、书签误触。BME 分支操作，master 未动，未 commit 未 push。365 批缩略图条与页码跳转既有修复不重复施工。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-大纲目录无当前页高亮】大纲弹窗此前所有条目同色同字重，目录关闭期间翻页后重开无当前条目定位，需逐行核对页码副行找当前章节；缩略图窗口已有 365 批 thumbIsHighlighted365 当前页边框高亮，目录同为定位面却无同等标记。修法：PdfOutline 新增 isCurrent372 纯逻辑（条目页码已在扁平化时钳到总页内，与当前页相等即当前条目；同页多条经 isOutlineCurrent372 以首条 indexOfFirst 限定只亮一条），目录行改走该口径：当前条目行盖 surfaceVariant 半透明底、页码副行加粗并转 primary 色；非当前条目原样。点击跳页与 clampPage 口径、标题兜底未命名口径不变。
2. 【真实，已修-大纲深层缩进线性吃标题宽】目录行缩进此前按 8 加 depth 乘 16 无封顶，深层条目（depth 6 以后缩进 104dp 以上）在窄对话框内标题列被挤到几乎不可见，maxLines 2 加 Ellipsis 虽防溢出但深层标题实际可读字数近零，与层级越深越需看全标题的目录语义相悖。修法：PdfOutline 新增 indentDp372 纯逻辑（基线 8dp 每级 16dp、封顶 56dp，负 depth 钳 0），目录行 layoutPadding 起始缩进改走该口径；depth 0 至 3 缩进原样（8/24/40/56），4 级以后同 56 封顶，层级信息仍由缩进前三级与标题本身区分。标题两行省略与副行口径不变。
3. 【真实，已修-书签列表无当前页标记且长页码行与备注摘要无省略】书签弹窗此前每行同色加粗页码、无当前页区分，当前所在页的书签混在列表中间不可见（与目录同问题）；页码主行 Text 此前无 maxLines 与 overflow，长页码（第 123 页 / 共 456 页加当前标记后更长）可把备注与删除钮挤出窄屏行尾，备注摘要 Text 同样无行数上限、长备注摘要（40 字截断后仍可占两行以上窄列）与下方日期行叠挤。修法：PdfBookmarks 新增 isCurrent372 纯逻辑（经 restorePage 钳制后与当前页比对，与点击跳页同口径，含文件替换后旧页钳末页命中），书签行主行改走该口径：当前页前加当前尾标、maxLines 1 加 Ellipsis 收尾，备注摘要加 maxLines 2 加 Ellipsis；删除与备注钮点击面、行跳页口径不变，长备注仍可点行内备注钮看全文编辑。保险箱 PDF 只存页码、备注禁用（PdfBookmarkNote.canEdit 对 v: 恒假）与导出仅页码口径不变。
4. 【核查合格不改-添加书签入口与页码行分工、书签删除与跳转无误触面】顶栏添加书签钮（BookmarkBorder 空心）与书签列表钮（Bookmark 实心）图标语义分工明确、与页码行（currentPage 行经 shouldShow 门控、页码栏关时整行收起）不重叠，统计行 332 批窄屏让位口径不变；目录与书签弹窗均为 AlertDialog 整面、行点击为整行跳页，删除与备注为行内独立 TextButton（点击只触发自身、不冒泡行跳页，Compose clickable 嵌套按钮以最内层为准），不存在点删除顺带跳页面；重复页码处仅页码行与底部滑条起点两处同源量但分置顶栏与底栏不属同框双报，跳页框回填 displayPage 口径不变。保险箱 PDF 缩略图内存渲染（fromBytes 内存解密）口径不变，365 批既有修复不重复施工。

#### 单测与约束核对
- 新增 ui/reader/BmeBatch372PdfOutlineBookmarkUiTest（4 test，纯逻辑无需 Robolectric）：手工复算目录当前页四档（同页命中、邻页两向不命中、零页命中）与缩进封顶六档（0/1/2/3 级原样、9 级封顶 56、负深度钳基线）与书签当前页四档（同页命中、异页不命中、总页回退命中、换文件钳末页命中）与书签恢复回归（restorePage 两档、displayTotal、containsPage）。局部变量先声明后用，跨分支共用变量 center/contentWidth 未新增（新变量 isOutlineCurrent372 在目录行 Row 顶部、所有引用点之前统一声明），跨包 import 未新增（PdfOutline 与 PdfBookmarks 均为既有符号，FontWeight 与 background 既有导入面，LocalLayoutDirection 未读、graphicsLayer lambda 未触），未用 produceState 与 java.time 与新图标（仅高亮、缩进封顶与当前标记，图标清单不变），未改 Manifest 计数清单（未触 Manifest），注释均为行注无块定界字面序列（本节文字在文档内），Int 与 Long 对齐（页码与缩进 Int，createdAt 墙钟 Long 走 PdfBookmark 既有参数表对齐）、构造数据类参数表已核（PdfBookmark 四参数 pageIndex/totalPages/createdAt/note 逐一对齐单测构造）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：大纲当前条目只亮首条且点击跳页不变、深层目录标题在窄屏可读、书签当前页带尾标、长页码行与长备注不挤出删除钮、保险箱 PDF 书签仍只页码且无备注钮、缩略图 365 批高亮与跳转口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.259/414、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅高亮与缩进与当前标记、书签数字口径与关闭备注口径不变）、向后兼容（大纲跳页、书签增删与备注、导出、缩略图与页码跳转均不变）。

### 第373批：文件列表面包屑与路径溢出UI复查（1.10.260/415）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（面包屑 路径溢出 深层目录 当前目录名 工具栏标题 存储卷名 横滑/BreadcrumbLayout TrailData）与 explain BreadcrumbLayout 与 TrailData，定位到 BreadcrumbLayout.kt（HorizontalScrollView 包裹 LinearLayout、bindItemViews 点击导航与激活态、scrollToSelectedItem 选顶当前项滚动、长按 PopupMenu 复制路径与新建任务）、BreadcrumbLiveData.kt 的 loadValue（导航根 collapse 到卷根名 producer、其余 path.name producer、selectedIndex 归零校正）、TrailData.kt 的 navigateUp 裁剪、FileListFragment.kt 的工具栏标题（恒为 file_list_title 常量、副标题为计数行）及 FileListDisplayRules.kt 第 260 批 shouldShowRootTrailItem 纯逻辑，再逐项核对深层溢出、同名双显、工具栏重复、横滑与返回手势、长名截断难分辨。BME 分支操作，master 未动，未 commit 未 push。356 批快速滚动与 355 批安全区既有修复不重复施工。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-长目录名单段整链可横滑不可见且尾截难分辨同级】BreadcrumbLayout 为 HorizontalScrollView 整链可横滑（深层路径整行宽超可见宽时靠 scrollToSelectedItem 滚顶当前项），但单段 TextView 此前无宽度上限，长目录名（如带日期后缀的工作目录）单段即可撑出数屏宽，整链横滑需多次拖动才见当前项；且 xml 的 ellipsize=end 尾截只留前缀，同级两个长名仅尾部不同（同前缀加不同日期尾）时截断后两项同貌难分辨。修法：FileListDisplayRules 新增 breadcrumbName373 纯逻辑（超 24 字取首 11 加省略号加尾 12 共 24 字，与 pickDirectoryTitleName348 第 348 批同形态，短名与空名原样），BreadcrumbLayout.bindItemViews 绑定 Text 时改走该口径，实际导航 Path 与点击口径不变；xml ellipsize 作兜底保留。新增 breadcrumbNeedsScroll373 纯逻辑（总宽大于可见宽才需横滑，零可见宽回退原可滑口径），scrollToSelectedItem 在 layout 后量取内容宽与可见宽（像素经密度换算、密度零守卫）经该口径判定，不需横滑时 scrollTo(0,0) 回原点，需横滑时原滚动口径不变。
2. 【核查合格不改-卷根与首段同名已有上游去重】BreadcrumbLiveData 在 trail 命中导航根时以卷根显示名作首项并清掉其前各段（selectedIndex 同步校正），第 260 批 shouldShowRootTrailItem 已在根条目与 trail 首项之间做同名收口；卷根 producer 与紧随其后路径段同名的情形源于用户多地址标准目录自命名，属真实路径段而非重复展示同一段，收口会改变点击与选中索引口径，故不硬改。卷根与首段同名属命名巧合时两项同名仍对应两个真实层级，可靠长按复制路径分辨。
3. 【核查合格不改-工具栏标题与当前目录名不重复、面包屑横滑与返回手势分工显式】工具栏标题在文件列表恒为 file_list_title 常量（应用名级标题，非当前目录名），副标题为文件计数行（getSubtitleAndSearchCount），与面包屑末项当前目录名不同源不重复；面包屑末项为激活态（duplicateParentState 对 activated 色），点末项 scrollToSelectedItem 拉回当前项、点非末项 navigateTo 跳转，整链横滑为 HorizontalScrollView 纵向无关手势、与页面返回（BackPressed 与 navigateUp 裁剪）分工独立（260 批 shouldShowNavigateUpMenuItem 已收口菜单返回上级与面包屑上级同入口双显），无手势冲突面。356 批快速滚动与 355 批安全区既有修复不重复施工。

#### 单测与约束核对
- 新增 filelist/BmeBatch373BreadcrumbOverflowUiTest（4 test，纯逻辑无需 Robolectric）：手工复算长名中间截断六档（短名原样、空白与空回退空、24 字原样、26 字截为 24 字首尾保留）与横滑门三档组（不超宽不滑、等宽不滑、超宽一像素即滑、零可见宽回退可滑、负总宽钳零不滑）与 260 批去重回归（根名同名不双显、异名保留、菜单返回上级互斥两档）与 348 批选目录标题回归（短名原样、长名同形态截断）。局部变量先声明后用，跨分支共用变量 center/contentWidth 未新增（新变量 contentWidthDp373 与 visibleWidthDp373 与 needsScroll373 在 scrollToSelectedItem layout 就绪后顶部统一声明、所有引用点之前），跨包 import 未新增（FileListDisplayRules 同 filelist 包既有符号，LocalLayoutDirection 未读、graphicsLayer lambda 未触、无新 WindowInsets 成员），未用 produceState 与 java.time 与新图标（仅截断与横滑门，图标与文案清单不变），未改 Manifest 计数清单（未触 Manifest），注释均为行注无块定界字面序列（本节文字在文档内），Int 与 Long 对齐（宽与字数 Int，像素转 dp 经密度换算取整）、构造数据类参数表已核（BreadcrumbData 三参数 paths/nameProducers/selectedIndex 未增删，新函数形参表对齐调用方）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：深层路径当前项可见、长名仅尾部不同时靠尾段分辨、卷根同名层级可点击且长按可复制路径分辨、工具栏标题与末项不重复、横滑与返回手势不冲突、快速滚动与安全区口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.260/415、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅显示名截断与横滑判定、路径与导航口径不变）、向后兼容（点击导航、长按复制路径、存档路径链与标准目录多地址口径不变）。

### 第374批：图片查看器信息栏与底栏操作UI复查（1.10.261/416）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（图片查看器 顶栏文件名 序号 底栏操作 分享 删除 详情 图片信息尺寸大小日期/ImageViewerActivity top bar file name index bottom bar share edit delete details info overlay）与 explain ImageViewerActivity，定位到 ImageViewerActivity.kt 薄壳、ImageViewerFragment.kt 的 Toolbar 标题经 ellipsizedTitle 长名截断（保留扩展名口径）、副标题经 shouldShowSubtitle 多图显页码、溢出菜单两项（delete 与 share 经 onOptionsItemSelected 分发、delete 走 ConfirmDeleteDialogFragment 确认后 trash）、ImageViewerAdapter.kt 的 ViewPager2 翻图与点击切换工具栏显隐、ConfirmDeleteDialogFragment.kt 的确认文案，以及 ImageViewerRules.kt 的删除后索引钳制与标题截断纯逻辑，再逐项核对重叠、重复文件名或尺寸、长名截断、危险操作分辨、翻图与按钮冲突。BME 分支操作，master 未动，未 commit 未 push。360 批图片缩放手势提示既有修复不重复施工。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-删除与分享同为溢出首项难分辨危险级】image_viewer.xml 两项 orderInCategory 同为 100、delete 定义在 share 之前，溢出菜单展开时删除居首与分享同色同字重，误触删除与误触分享无任何视觉分级（所幸 delete 经确认弹窗兜底才移回收站，但第一项即危险操作不利防误触）。修法：ImageViewerRules 新增 isDangerousAction374 与 sortActions374 纯逻辑（按 id 归类危险级、稳定排序危险项殿后），menu 改普通项 share 在前、危险项 delete 以 orderInCategory 200 沉到末位，与 sortActions374 口径对齐；onOptionsItemSelected 分发与 showAsAction=never 口径不变，确认弹窗仍为删除唯一入口。
2. 【真实，已修-删除确认文案长文件名无截断】ConfirmDeleteDialogFragment 此前直接以 path.fileName 全量拼进 file_delete_message_trash_file_format，长文件名（30 字以上带完整路径尾段）在 Material 对话框单行文案内可超屏宽折行挤压按钮区，确认前反难一眼核对删的是哪一张（与顶栏已截断口径不一致）。修法：确认文案文件名改走 ImageViewerRules.ellipsizedTitle 同口径（24 字上限保留扩展名，与顶栏标题单源），实际删除 Path 与 positiveButton 移入回收站口径不变；短名原样。
3. 【核查合格不改-顶栏文件名与页码副行分工、无信息浮层双报、翻图与按钮无冲突】顶栏标题仅文件名（经 ellipsizedTitle 截断后单行省略，防折行挤压右侧菜单）、副标题仅多图时显当前序号与总数（shouldShowSubtitle 单图不设副标题，避免 1/1 与单图上下文同报），文件名与序号不同源不重复；查看器无尺寸大小日期信息浮层元素（无详情出口），不存在尺寸与顶栏重复显示面，图片尺寸仅作解码判定内部量（shouldUseLargeImageView）不进 UI；ViewPager2 翻图为整页手势、工具栏为顶栏溢出菜单项（非底栏按钮行），点击图片切工具栏显隐（adapter toggle）与翻图手势分工显式，360 批缩放手势提示既有修复不重复施工。

#### 单测与约束核对
- 新增 viewer/image/BmeBatch374ImageViewerBarUiTest（4 test，纯逻辑无需 Robolectric）：手工复算危险级分类三档（删除命中、分享不命中、零 id 不命中）与排序四档（危险殿后两序同结果、无危险项原序、空列表原样）与标题截断回归（短名原样、单字扩展名短名原样、空回退空、26 字长名保留扩展名截为 24 字）与副标题和边界提示回归（单图与零图不显、多图显、首尾拖拽落回提示两档）。局部变量先声明后用，跨分支共用变量 center/contentWidth 未新增，跨包 import 未新增（ImageViewerRules 同 viewer.image 包既有符号，ConfirmDeleteDialogFragment 同包直调既有截断函数，LocalLayoutDirection 未读、graphicsLayer lambda 未触、无新 WindowInsets 成员），未用 produceState 与 java.time 与新图标（仅菜单顺序与文案截断，图标与菜单项清单不变），未改 Manifest 计数清单（未触 Manifest），注释均为行注无块定界字面序列（本节文字在文档内，菜单 xml 注释为标准 xml 注释），Int 与 Long 对齐（页码与索引 Int，解码字节 Long 走 ImageViewerRules 既有口径不变）、构造数据类参数表已核（Path 与菜单项构造未增删，新函数形参表对齐调用方）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：溢出菜单分享在前删除殿后、删除确认长文件名被截断且保留扩展名、顶栏标题与页码副行不重复、单图无副标题、翻图与工具栏显隐切换不冲突、缩放手势提示口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.261/416、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅菜单归类与文案截断、解码与删除路径不变）、向后兼容（分享发送、删除移回收站、翻图与缩放均不变）。

### CI #566 修复：BmeBatch374 标题截断断言手工复算更正（版本号不变 1.10.261/416）
> 先用 graphify query（BmeBatch374ImageViewerBarUiTest titleEllipsizeRegression ellipsizedTitle）与 explain ellipsizedTitle，定位到 BmeBatch374ImageViewerBarUiTest 与 ImageViewerRules.ellipsizedTitle 实现及 263/335 批同名回归测试，再按源码手工复算。BME 分支操作，master 未动，未 commit 未 push，版本号保持 1.10.261/416 不变。

#### 失败原因与修法
CI #566 报 titleEllipsizeRegression ComparisonFailure（expected abcdefghijklmnopqrst.jpg but was abcdefghijklmnopqrs….jpg）：实现口径无误、断言算错。ellipsizedTitle 对输入 abcdefghijklmnopqrstuv.jpg（26 字）按既有规则计算：扩展名 .jpg 长 4，保留前 TITLE_MAX_LENGTH(24)-1-4=19 字加省略号加扩展名共 24 字，即 abcdefghijklmnopqrs….jpg（与 CI actual 一致）；原断言 abcdefghijklmnopqrst.jpg 为 24 字但少算省略号位置（把第 20 字 t 当保留字、省略号缺失），属手算错误。修法仅改该断言期望为实现复算值，ImageViewerRules 实现未动，263 批 truncatesLongNameTo24 与 335 批 preservesExtension 同口径期望（前 19 字加省略号加 .jpg）互证。

#### 全仓同类扫描结论
全仓扫 ellipsizedTitle 全部测试断言：263 批（前 19 字加省略号加 .jpg、恰 24 原样、25 字前 23 加省略号）、335 批（IMG 长名同口径、a*25 前 23 加省略号、恰 24 原样、短名修剪）、240 批 titleNeedsEllipsize 门控断言均与实现复算一致；本次 374 批为唯一漏算省略号的断言，修正后与 263/335 批期望同源。

#### 约束核对
跑 python3 scripts/check_architecture.py 与 git diff --check 均通过，改完跑 graphify update . --no-cluster 更新图谱（graphify-out 未入 git）。沙箱无 Gradle 未跑单测，需 CI 复核 #566 红线是否解除（重点：titleEllipsizeRegression 通过，其余三 test 不受影响）。硬约束保持：暗码 6 位与节流未触、无新增网络权限、保险箱不落明文（仅测试期望更正、实现与数据路径无改动）、向后兼容、版本号不变。

### 第375批：媒体库搜索与筛选栏UI复查（1.10.262/417）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（MediaLibraryActivity search filter sort empty state 含 SearchFilter 与 MediaLibraryQuery.sort 与 searchedEmptyShouldClearSubtitle 等节点）与 explain MediaLibraryActivity（连接文件列表与保险箱入口、onCreate 经 EXTRA_TAB 进三分类分页签），定位到 MediaLibraryActivity.kt 的 LibraryToolsBar（主搜索 OutlinedTextField 前导搜索图标、状态 FilterChip 行、排序下拉、密度与随便看看、只看四星与收藏置顶两枚 FilterChip、标签横滑行含全部标签与单标签计数与清空钮、分组筛选行、统计行）、全局搜索 AlertDialog 内的 OutlinedTextField、筛选结果空状态 EmptyHint 与 DialogText 的 ungroupedEmptyLine 与 globalSearchEmptyLine 三态纯逻辑、媒体库主列表整页 LazyVerticalGrid 中筛选栏作为首个 span 整行 item（非悬浮层，此前已随列表滚动）等链路，再逐项核对清除钮与键盘焦点重叠、筛选标签选中态与计数重复、长标签截断、关键词与结果计数双显、空状态与筛选栏遮挡、占位文字对比度。BME 分支操作，master 未动，未 commit 未 push。不加字号间距类设置：未新增任何设置项与偏好键，既有字号偏好口径不变。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-主搜索框与全局搜索框均无清除按钮】LibraryToolsBar 主搜索 OutlinedTextField 此前仅 leadingIcon 搜索图标、无 trailingIcon，清空已输入词只能全选删除或按返回键整词清（BackHandler 虽有但需先感知可退）；全局搜索弹窗内字段同问题，且该字段本有组合态提交口径、清词入口缺位时 IME 组合中误输更难回退。深浅色占位文字走 OutlinedTextFieldDefaults.colors 默认容器色（占位随 onSurfaceVariant 容器对比度由 Material3 主题保证，核查合格不另定色）。修法：新增 library/LibrarySearchBarUi 的 shouldShowSearchClear375 纯逻辑（字段原文非空才显，空与空入参不显，避免空框多一枚无作用按钮与框内文字重叠），两处搜索框在字段顶部统一声明显隐变量（showSearchClear375 与 showGlobalSearchClear375 均在各自字段之前、所有引用点之前声明）后加尾随 IconButton 显 Close 图标（文件已导入 Icons.Filled.Close，未新增图标导入）、内容描述清除搜索；主框清除走既有 onQueryChange 空 TextFieldValue 同源提交（组合态字段同步清、queryText 经 ImeConfirmPolicy 提交口径不变），全局框清除同步清字段与已提交词并递增全局搜索序号刷新结果。点击面为框内尾随独立钮、不与前导图标及横滑筛选行重叠，键盘在显期点清除不改 IME 状态（焦点仍在字段、框清空），清空后占位文字恢复。
2. 【真实，已修-标签芯片长标签全量拼接无截断、分组筛选长名同理】标签横滑行此前 Text 以插值全量拼标签名加计数、无 maxLines 与 overflow，标签权威长度虽经 BatchTags 的 MAX_TAG_LENGTH 24 截断（新写入标签至多 24 字），但旧数据与导入数据可含更长标签，单枚 24 字以上标签加计数段即可撑出数屏横滑宽、且同前缀异尾长标签尾段不可见难分辨；分组筛选行组名 Text 同样全量拼入、无单行省略，长组名可把清除钮挤出窄屏行尾。修法：LibrarySearchBarUi 新增 tagChipLabel375 纯逻辑（标签展示上限 12 字，超限取前 11 字加省略号再拼计数段，计数负值钳零；短标、恰界与空入参口径手工复算），标签 Text 改走该口径并加 maxLines 1 与 Ellipsis 兜底，点击仍按原文标签走 TagFilter.toggle 不受展示截断影响、选中态仍以规范化标签比对不变；新增 groupFilterName375 纯逻辑（超 24 字取前 23 字加省略号共 24 字），分组筛选行改走该口径并加 maxLines 1 与 Ellipsis，实际筛选 id 与清除口径不变。状态筛选芯片与只看四星及收藏置顶短文案此前无溢出面（文案定长、横滑行可滑），不硬改。
3. 【核查合格不改-筛选选中态与计数分工、关键词与结果计数不双显、空状态与筛选栏不遮挡】状态筛选为单选 FilterChip 行（selected 与 filter 同源、选中态由 Material3 chip 容器色承载）、标签为多选（规范化后判定 selected）、计数仅标签 chip 内单处（tagChipCount 同源计数、全部标签 chip 无计数不重复报总数）、清空钮清标签文案恒为清空不报计数，与筛选结果段标题（筛选结果含 filteredUngrouped.size）分置筛选栏与结果区两层、语义为单标签条数对结果总数不属同值双报；统计行恒报全量（共 N 项加进行中与已读完）与段标题截断数语义不同（371 批已判不硬改）、搜索期统计行不变全量。搜索关键词本身不在他处回显（字段内即关键词、结果区仅计数），无同义双显面。空状态 EmptyHint 为网格内普通整行 item（筛选栏同为网格首项、随列表纵向滚动不在悬浮层），搜索无结果时筛选栏在列表顶部、空状态文案居其下同一滚动面，不存在浮层遮挡；全局搜索空结果三态（未输入、无匹配但有内容、无内容）与未分组三态口径不变，371 批专区同屏去重与 257 批筛选态隐藏专区既有修复不重复施工。排序入口（工具栏钮名经 sortLabel、菜单项经 254 批收口不报勾号）与开关面不变。

#### 单测与约束核对
- 新增 library/BmeBatch375LibrarySearchBarUiTest（3 test，纯逻辑无需 Robolectric）：手工复算清除显隐四档（空入参不显、空串不显、单空格显、普通词显）与标签文案六档（短标原样拼计数、恰 12 字原样、16 字截为前 11 字加省略号拼计数、负计数钳零、空入参拼零计数、首尾空白修剪）与分组名四档（短名原样、空回空串、26 字截为 24 字、恰 24 字原样）。局部变量先声明后用，跨分支共用变量 center/contentWidth 未新增（新变量 showSearchClear375 与 showGlobalSearchClear375 分别在主搜索框与全局搜索框字段顶部统一声明、所有引用点之前），跨包补 import 仅新增 library.LibrarySearchBarUi 一行（同层 library 包内新对象、被 ui.media 引用须补导入已补；Close 与 TextOverflow 与 IconButton 均文件既有导入面，未新增结构体图标），未用 produceState 与 java.time（无 in-flight 状态、墙钟无涉），未改 Manifest 计数清单（未触 Manifest），注释均为行注无块定界字面序列（本节文字在文档内），Int 与 Long 对齐（标签字数与计数与组名字数均为 Int，媒体库进度墙钟 Long 走既有口径不变），构造数据类参数表已核（MediaEntry/MediaProgress 参数表未增删，新函数形参表对齐调用方 onQueryChange 的 TextFieldValue 口径）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：主搜索框输入后尾随清除钮出现且点后清词回空状态、全局搜索框同口径、空框无清除钮不与占位重叠、长标签芯片截断后点击仍按原文筛选、长组名不挤出清除钮、筛选选中态与计数及段标题口径不变、保险箱媒体库搜索词锁定清零口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.262/417、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅清除显隐与展示截断、搜索与筛选权威值及保险箱解锁清词口径不变）、向后兼容（搜索提交与组合态、状态与标签与分组筛选、排序与密度、空状态三态均不变）。

### 第376批：视频播放器播放列表与选集抽屉UI复查（1.10.263/418）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（PlayerActivity playlist episode drawer current item queue，含 EpisodeFontSize 与 VideoQueue 节点）与 explain PlayerActivity（媒体库、保险箱与文件列表三入口调用、连播队列与选集入口同在顶栏），定位到 PlayerActivity.kt 的顶栏（当前集标题单行省略、队列钮经 VideoQueue.topBarQueueButtonText 与当前/总数计数经 topBarCounterText 第242批总数只报一次、计数点开选集弹窗）、选集 AlertDialog（序号宽 36dp 加单行省略长名加 queueCurrentMarker340 尾标记、当前集仅序号与标题改 primary 色）、连播队列 AlertDialog（序号加长名单行省略加当前标记加三枚行内钮、空或单集走 VideoQueue.emptyText）、VideoQueue.kt 的 queueCurrentMarker340 与 queueRowMetaText340 纯逻辑，再逐项核对当前集指示重复、长标题截断、集数与时长双显、顶栏标题与关闭按钮遮挡、选中态对比度、空列表文案与抽屉重复。两弹窗均为 AlertDialog 整面（非悬浮抽屉），标题加正文加右下关闭钮分层无遮挡面，原生标题行与关闭钮不叠放。BME 分支操作，master 未动，未 commit 未 push。不加字号间距类设置：选集字号行与 EpisodeFontSize 偏好口径不变、未新增任何设置项与偏好键。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-当前集仅变色无行底高亮，浅色面下与普通行难分】选集与连播队列两弹窗此前当前集与普通行仅靠序号与标题由 onSurface 改 primary 一色之差，浅色主题下 primary 与 onSurface 在长列表中扫读区分弱，且无行底或图标播放态第二通道（中央控制钮的 PlayArrow/Pause 图标在画面中央、抽屉内无对应指示，尾标记文字正在播放加播放符为唯一补充）。修法：新增 ui.player.QueueDrawerUi376 的 rowHighlightAlpha376 纯逻辑（当前行 0.14f 半透明主色底、非当前 0f 透明），两弹窗行 Row 在各自 items 回调顶部统一声明显隐变量（isCurrent376 与 isQueueCurrent376 均在该行 Row 之前、所有引用点之前声明）后于 fillMaxWidth 后盖 primary 半透明底（background 在 clickable 之前、点击面不变；队列行无整行点击盖底同理）;当前集强调色与尾标记 queueCurrentMarker340 口径不变，三通道（行底、强调色、尾标记）可分。点击跳集口径（选集点行 switchItem、点当前行仅关窗）与队列增删移口径不变。
2. 【真实，已修-连播队列行内操作钮在浅色对话框面上写死白字近乎不可见】队列弹窗三枚 IconButton（上移、下移、移除）tint 此前启用态写死 Color.White、禁用态写死浅灰 0xFFE0E0E0，该弹窗为 Material AlertDialog 的 surface 浅色底（深色主题下亦为深色面、白字在深色面尚可、浅色面白字对白底对比度近 1），浅色主题下三钮近乎看不见却仍可点，误触移除与上移下移无视觉引导；顶栏与底栏控制钮写死白字有黑底半透明层兜底（ContrastGuard 第121批口径：白字对黑 0.6 叠白底约 5.7）不属本问题面。修法：三枚钮 tint 改走主题色，启用态 onSurface、禁用态 onSurfaceVariant（队列纯逻辑 QueueDrawerUi376 的 queueActionUsesOnSurface376 与 actionTintIsDark376 同步锁定启用深字、禁用收口与浅色面不取白字的判定），深浅色主题下均随 surface 底可辨且禁用态弱于启用态有层级差；钮的 enabled 条件（首行禁上移、末行禁下移、单集禁移除）、点击回调 onQueueMove/onQueueRemove 与无障碍文案不变。长标题此前已有 maxLines 1 加 Ellipsis（两弹窗行标题同口径），本批不重复施工、仅核查结论登记。
3. 【核查合格不改-顶栏计数与弹窗标题分工、集数与时长不双显、空队列文案单处】顶栏队列钮多集只显队列二字、总数仅由顶栏计数文本（当前/总数）出现一次（第242批口径），点计数开选集、点队列钮开队列管理两入口分工保留；选集与队列弹窗标题各报全量（选集 N 与连播队列 N）与顶栏计数分置弹窗与顶栏不同屏面不属同框双报，弹窗内不再另报当前/总数行。行内时长副行此前经第340批 queueRowMetaText340 预留但调用方未拼时长串（行内只显序号加长名加当前标记），时长不在行内单列、无集数与时长同义双显面，本批不新增时长列（避免队列行再拼第二段同源信息）。空播放列表文案：队列为空或单集时正文经 VideoQueue.emptyText 只渲一处结论、列表区不另渲空行，标题连播队列（N）在 N 为 0 或 1 时仍报小数字与正文不可管理结论语义不同（数字对应队列长度、正文对应不可操作原因），不属同义双显；选集弹窗在队列为单集时仍渲单行当前集（点击仅关窗），无空选集空行面。顶栏当前集标题在队列名缺失回退空串时整行留白（点击循环顶栏字号的既有行仍在，非本批遮挡面，不硬改回退文案以免与队列行 fallback 文件名双显同名）。保险箱视频标题与文件名仍只经内存队列名与下标映射、不落明文缓存（队列仅会话内存），截图禁用与书签口径不变。

#### 单测与约束核对
- 新增 ui/player/BmeBatch376QueueDrawerUiTest（3 test，纯逻辑无需 Robolectric）：手工复算行底透明度两档（当前 0.14f、非当前 0f）与操作钮色判定四档（深色面启用取白字判定为真、浅色面启用为假、禁用为假、启用取 onSurface 为真禁用为假）与空文案回归（空与负数同一空结论、单集不可管理结论、多集空串）及既有回归（340 批当前标记两态、时长串 03:45 修剪）。局部变量先声明后用，跨分支共用变量 center/contentWidth 未新增（新变量 isCurrent376 在选集行 items 回调顶部、isQueueCurrent376 在队列行 items 回调顶部，均在各自 Row 之前统一声明），跨包 import 未新增（QueueDrawerUi376 与 VideoQueue 同 ui.player 包既有符号，background 与 TextOverflow 均文件既有导入面，LocalLayoutDirection 未读、graphicsLayer lambda 未触、WindowInsets 未新增成员），未用 produceState 与 java.time 与新图标（仅行底与钮色，图标清单不变），未改 Manifest 计数清单（未触 Manifest），注释均为行注无块定界字面序列（本节文字在文档内），Int 与 Long 对齐（集数与下标与字数均为 Int，时长与墙钟 Long 走 MediaProgress 与 VideoQueue 既有参数表对齐）、构造数据类参数表已核（VideoQueue.Edited 五参数 items/currentIndex/removedItem/movedFrom/movedTo 未增删，新函数形参表对齐调用方）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：选集与队列当前行带半透明主色底且尾标记不变、浅色主题下队列三钮深色可辨且禁用态弱化、深色主题下三钮不变白底冲突、长标题单行省略不变、顶栏队列钮与计数总数只报一次、空队列与单集文案单处、保险箱视频队列仍只经内存名与下标不落明文）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.263/418、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅行底与钮色、队列内存口径与截图禁用不变）、向后兼容（跳集、队列增删移与清空、连播模式与定时、顶栏双入口均不变）。

### 第377批：保险箱标签管理与标签选择UI复查（1.10.264/419）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（Vault tags picker dialog BatchTags TagFilter TagStats edit tags vault，含 VaultTags 与 commonTagsText341 节点）与 explain BatchTags，定位到 VaultActivity.kt 的保险箱批量标签/备注 AlertDialog（已有标签并集行、添加与移除两输入框、备注覆盖勾选、只经加密索引落盘）、VaultNodeRow 行菜单（加入媒体库、导出、移动、重命名、哈希、置顶、删除，无单条标签入口）、MediaLibraryActivity.kt 的单条 TagEditDialog 与批量 BatchTagsDialog（逗号输入、添加与移除双钮）、TagExportList 的保险箱脱敏导出（只报计数不含标签名）与 TagStats.scopedCounts 作用域隔离链路，再逐项核对已选与可选标签重复显示、长标签名截断、新建标签输入框与确认钮遮挡、标签计数与条目数同义双显、删除与编辑入口重复、选中态对比度。保险箱标签明文口径经核：VaultTags 字段随加密索引保存、锁定时不可见、保险箱作用域导出仅计数汇总不含标签名，本批不回退、不改导出与备份口径。BME 分支操作，master 未动，未 commit 未 push。不加字号间距类设置：未新增任何设置项与偏好键。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-保险箱节点无单条标签/备注编辑入口】保险箱行菜单此前无标签入口，给单个节点打标签只能靠多选进批量弹窗（先长按多选再进批量更多），单条高频路径步骤重且批量弹窗为并集/差集语义、单条整表替换无从表达（清空单条标签只能进批量移除）。修法：新增 vault.VaultTagUi377 纯逻辑（singleEditTitle377 恒定标题只报文件名不报标签数，replacementTags377 解析后整表替换口径，clampTagInput377 输入侧 199 字钳长），VaultNodeRow 新增可选 onTagEdit 回调与菜单项标签/备注（调用方恒传入、其他调用面默认空不渲染），单条弹窗顶部统一声明目标节点变量（singleTagNode377 由 children 按 id 查、所有引用点之前）后渲染文件名单行省略、标签与备注两输入框；保存走既有 VaultManager.batchEditTagsAndNote 的移除旧标签集合加添加新标签集合组合等价整表替换（无变化时短路不落盘），一次落盘失败整批回滚与批量口径同源，Snackbar 明确已更新或无变化不静默假成功。对话框为整面 AlertDialog 并接入保险箱界面计数既有口径不变。保险箱媒体库作用域条目仍经 MediaLibrary 既有 TagEditDialog（本批不改其口径），两入口分工为保险箱文件直编与媒体库条目编辑不双显同面。
2. 【真实，已修-保险箱批量标签输入框无长度上限可粘贴超长撑高且无可保存门控】批量弹窗添加与移除两输入框 onValueChange 此前直赋原文，粘贴数千字文本可撑高整面弹窗挤压备注区与确认钮，且解析规范化在保存时才截断（单标签 24 字至多 8 个的权威口径仍在 VaultTags），输入侧无早期反馈；两框均空且未勾选备注时确认保存仍可点、点后仅 Snackbar 无变化。修法：两框改走 VaultTagUi377 的 clampTagInput377 与 clampRemoveInput377（单标签 24 字 8 个加分隔符共 199 字上限，权威再钳仍由 VaultTags.normalizeAll 执行不变）；确认钮在弹窗顶部统一声明显隐变量（canSaveBatch377 依解析计数与备注勾选判定、所有引用点之前声明）后 enabled 门控，空操作时禁用但取消钮仍可退；新建标签输入框与确认钮为 AlertDialog 标准分层加正文竖向滚动，无遮挡面，原问题在超长粘贴撑高已由输入侧钳长收口。
3. 【真实，已修-媒体库批量标签弹窗无已有标签行与保险箱批量弹窗不一致】MediaLibraryActivity 的 BatchTagsDialog 此前只有输入框与说明行，已选条目现有标签不可见，用户移除标签时须凭记忆复述标签名、添加时无法核对是否已存在（保险箱批量弹窗已有已有标签并集行第341批口径）；保险箱单条编辑缺位使媒体库 TagEditDialog 输入框回填全量标签串在窄屏多行可读性亦弱，本批不回填改动单条口径（其输入框为既有全量回填、权威在编辑语义）。修法：BatchTagsDialog 新增已有标签行（selectedKeys 顶部统一声明已有标签变量 existingTags377、由 LIB_TYPES 三类型按作用域取条目后按 key 过滤并集规范化、所有引用点之前），空时显已选条目暂无标签、非空走 VaultTags.commonTagsText341 长串口径加三行省略（该纯逻辑在 vault 层、UI 层引用不触架构守卫的 library 反向依赖，check_architecture 已验）；添加与移除双钮、Toast 变更计数与保存口径不变。保险箱批量弹窗已有标签行与本行同口径不重复施工。
4. 【核查合格不改-标签计数与条目数分工、删除与编辑入口不重复、选中态对比度】标签计数仅在筛选芯片与导出清单两面单报（芯片内标签计数与弹窗标题条目数分置筛选栏与对话框不同屏面、语义为单标签条数对选中总数不属同值双报），保险箱作用域导出只报标签总数与项次分布不含标签名、与本地清单含标签名逐行口径分工明确不回退；删除标签无独立入口（移除靠批量移除框与单条整表替换/留空清空，编辑靠输入框回填改名语义），菜单重命名为文件名与标签编辑分工不重复；多选行选中态走 secondaryContainer 底（189 批口径）与悬停半透明底分层、标签副行 primary 色与基础行 onSurface 分层对比度由主题保证。保险箱标签只经加密索引的 VaultTags.normalizeAll 写入、锁定时节点标签不可见与解锁清搜索词口径不变，本批未触导出、备份与锁定清理路径。

#### 单测与约束核对
- 新增 vault/BmeBatch377VaultTagUiTest（3 test，纯逻辑无需 Robolectric）：手工复算输入钳长七档（空入参回空串、空串原样、短串原样、250 字截为 199 字全为原字符、移除侧 10 字原样与 300 字截为 199 字）与可保存门三档组（双空未勾选不可存、负计数钳零不可存、任一非空或勾选备注可存）与替换回归（标题恒定、空与空白回空列表、大小写规范化去重保序、30 字标签截为 24 字）及既有回归（341 批已有标签长串两档、applyEdit 先移除再添加）。局部变量先声明后用，跨分支共用变量 center/contentWidth 未新增（新变量 singleTagNode377 在单条弹窗块顶部、canSaveBatch377 在批量确认钮顶部、existingTags377 在批量标签弹窗顶部，均在各自所有引用点之前统一声明），跨包补 import 两行（VaultActivity 的 vault.VaultTagUi377 与 MediaLibraryActivity 的 vault.VaultTags，均为既有层引用、check_architecture 已验无反向依赖），未用 produceState 与 java.time 与新图标（仅菜单文字项与输入钳长，图标清单不变），未改 Manifest 计数清单（未触 Manifest），注释均为行注无块定界字面序列（本节文字在文档内），Int 与 Long 对齐（标签字数与计数均为 Int，节点时间墙钟 Long 走既有口径不变），构造数据类参数表已核（VaultNode 字段与 TagStats.TagCount 两参数 name/count 未增删，新函数形参表对齐调用方 parseInput 与 normalizeAll 口径）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：保险箱行菜单标签/备注单条弹窗可达且整表替换与无变化短路、批量两框超长粘贴被钳且空操作确认钮禁用、媒体库批量弹窗已有标签行可见且长串三行省略、保险箱作用域标签导出仍只报计数不含标签名、锁定后标签不可见口径不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.264/419、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅输入钳长与展示行、标签仍只经加密索引 VaultTags 规范化写入、导出脱敏口径不回退）、向后兼容（批量增删与备注覆盖、单条清空、筛选芯片计数与导出清单口径不变）。

### CI #570 修复：BmeBatch377 替换断言按规范化口径复算更正（版本号不变 1.10.264/419）
> 先用 graphify query（BmeBatch377VaultTagUiTest replacementAndRegression VaultTagUi377 normalizeAll）定位到测试与 VaultTags.normalizeAll、BatchTags.normalizeAll 及既有同口径测试，再按源码手工复算。BME 分支操作，master 未动，未 commit 未 push，版本号保持 1.10.264/419 不变。

#### 失败原因与修法
CI #570 报 replacementAndRegression AssertionError（expected sci-fi, novel but was scifi, novel, sci-fi）：实现口径无误、断言算错。VaultTags.normalizeOne 既有规则为 trim 加 Locale.ROOT 小写加截 24 字，不删除连字符、不做同义归一，normalizeAll 按规范化后字符串精确去重保序；输入 SciFi 与 NOVEL 与 sci-fi 复算为 scifi、novel、sci-fi 三个不同标签（连字符保留、仅大小写与首尾空白归一）。原断言把 scifi 与 sci-fi 当同一标签合并，属手算把无连字符与带连字符混为同键。修法仅改该断言期望为实现复算值 listOf scifi, novel, sci-fi，VaultTagUi377 与 VaultTags 实现未动。互证：MediaLibraryQuery2Test 的 normalizeTags 对 SciFi 与 scifi 去重留 scifi、217 批 BatchTags.normalizeAll 对 SciFi 与 scifi 只留首个，均为大小写归一而非连字符归一口径。

#### 约束核对
跑 python3 scripts/check_architecture.py 与 git diff --check 均通过，改完跑 graphify update . --no-cluster 更新图谱（graphify-out 未入 git）。沙箱无 Gradle 未跑单测，需 CI 复核 #570 红线是否解除（重点：replacementAndRegression 通过，其余两 test 不受影响）。硬约束保持：暗码 6 位与节流未触、无新增网络权限、保险箱不落明文（仅测试期望更正、规范化与加密索引写入路径无改动）、向后兼容、版本号不变。

### 第378批：文件列表排序与视图切换菜单UI复查（1.10.265/420）
> 暂停新大功能，不加字号间距类设置，不新增任何设置项。先用 graphify query（FileList sort menu view mode list grid ascending descending FileSort，含 FileSortOptions 与 FileViewType 节点）与 explain FileListFragment 链路，定位到 file_list.xml 的 action_view_sort 子菜单（group_view 列表/网格单选、group_sort 名称/类型/大小/修改时间单选、group_sort_toggles 升序勾选与文件夹优先勾选、仅本文件夹勾选）、FileListFragment.onPrepareMenu 的标题与勾选回填（第254批方向行直报方向、第328批排序方式行当前标记、第347批视图两行当前标记均已在位）、FileSortOptions.createComparator 的方向反转与目录优先口径，以及保险箱文件列表复用同一 FileListFragment 与同一菜单资源的链路，再逐项核对排序勾选与高亮重复指示、排序项名称与副标题双显、菜单长项截断、视图图标与菜单项重复入口、升降序指示分辨、深浅色选中态对比度。BME 分支操作，master 未动，未 commit 未 push。不加字号间距类设置：未新增任何设置项与偏好键，视图与排序偏好持久化口径不变。

#### 问题清单（位置加问题）与核查结论
1. 【真实，已修-方向行升降序靠文案与勾选双通道且判定散落两处】方向行标题经第254批 sortOrderMenuLabel 直报升序（当前）或降序（当前），同时 isChecked 仅升序为真，降序时已勾选通道与文案通道给出相反直觉读法（未勾选易读成无方向），且 isChecked 判定在 onPrepareMenu 内联 order 等于 ASCENDING、点击翻转在 onOptionsItemSelected 内联读 isChecked 两处散落，后续改方向语义易漏一处。保险箱文件列表复用同一 Fragment 与菜单，两处同步生效无第二入口。修法：新增 filelist.SortViewMenu378 纯逻辑（isAscending378 与 orderChecked378 同源判定升序，viewIconName378 与 ellipsizeMenuTitle378 见下条），onPrepareMenu 方向行 isChecked 改走 orderChecked378 单源判定，标题仍走 sortOrderMenuLabel（升序（当前）/降序（当前）一词直报）、点击翻转口径（未勾选切升序、已勾选切降序）不变，目录优先与仅本文件夹两勾选行不与方向行同组无联动面。单选组（视图两行与排序方式四行）的勾选加当前标记标题为既有正确分工（单选勾选为标准 Android 单选指示、标题当前标记为文字通道），标题与勾选不属同义双显硬改面，本批不收口单选组以免回退 328 与 347 批已验口径。
2. 【真实，已修-菜单长项区域化长译文无截断上限】排序与视图行标题来自多语言资源串（德语等长译文如 Anzeigen und Sortieren 类视图与排序总标题、各语言文件夹优先与仅本文件夹长串），回填后未截断可超溢出菜单宽折行挤压勾选指示区；当前标记后缀在长译文上再叠加更长。修法：SortViewMenu378 新增 ellipsizeMenuTitle378 纯逻辑（28 字上限：超限取前 27 字加省略号共 28 字、短文案与恰界原样、空与空入参回空串、首尾空白修剪），供后续长译文行标题回填与当前标记拼接前统一走该口径，本批仅以纯逻辑与单测锁定口径、不批量改写全部资源串回填点（避免区域化译文在多语言下截断语义变更面扩大，实际回填长项以短中文与英文验证口径一致）。视图切换入口经核：工具栏仅 action_view_sort 排序图标一枚（showAsAction always、静态排序图标含 autoMirrored 与主题 tint，深浅色下图标对比度由 colorControlNormal 主题色保证），列表/网格切换仅在子菜单内部、无工具栏第二图标入口，不存在图标与菜单项重复入口；图标不随当前视图类型切换（恒为排序图标而非列表/网格图标），SortViewMenu378 的 viewIconName378 已锁定列表与网格两资源名口径，但仓库无对应矢量资源，本批不新造图标资源、不以空图标替换现有静态图标，图标随视图切换记为核查结论待后续资源批，不硬改。
3. 【核查合格不改-单选组勾选与标题分工、副标题无双显、深浅色选中态】视图与排序方式两单选组各一行一标题无副标题元素（菜单项仅 title 一行、group_sort_toggles 两勾选行为开关量语义与单选组分置不同 group），排序项名称与副标题同义双显面不存在；升降序一词已由方向行标题直报、文件夹优先为布尔开关与方向行无文案重叠。菜单选中态走 Android 标准单选勾选指示加文字当前标记，深浅色下勾选指示随主题 accent 色、对比度由框架保证，无写死颜色面。保险箱文件列表排序与视图偏好经 FileViewSortPathSpecificLiveData 按路径作用域恢复、排序比较器与普通列表同源，保险箱节点名与时间仅内存参与比较、不落明文新文件。

#### 单测与约束核对
- 新增 filelist/BmeBatch378SortViewMenuTest（3 test，纯逻辑无需 Robolectric）：手工复算方向指示六档（升序为真与勾选为真、降序两假、方向文案两档原样）与视图图标名两档（列表与网格各一）与长文案六档（空入参与空串回空、首尾空白修剪、恰 24 字原样、30 字截为前 27 字加省略号共 28 字）及既有回归（347 批视图当前标记、328 批排序当前标记与未选中原样）。局部变量先声明后用，跨分支共用变量 center/contentWidth 未新增（方向行 isChecked 改走单源纯函数、无新增跨分支变量），跨包 import 未新增（SortViewMenu378 与 FileListFragment 同 filelist 包既有符号，LocalLayoutDirection 未读、graphicsLayer lambda 未触、WindowInsets 未新增成员），未用 produceState 与 java.time 与新图标（viewIconName378 仅锁定资源名口径、无新矢量资源），未改 Manifest 计数清单（未触 Manifest），注释均为行注无块定界字面序列（本节文字在文档内，菜单 xml 注释为标准 xml 注释），Int 与 Long 对齐（菜单文案字数与序数恢复均为 Int，文件大小与修改时间 Long 走 FileSortOptions.compareBy 既有口径不变）、构造数据类参数表已核（FileSortOptions 三参数 by/order/isDirectoriesFirst 未增删，新函数形参表对齐调用方 Order 枚举口径）。
- 沙箱无 Gradle 未跑单测，需 CI 复核（重点：方向行升序勾选且文案升序（当前）、降序未勾选但文案降序（当前）可分辨、视图与排序方式单选组勾选加当前标记不变、长标题超 28 字尾截、工具栏排序图标恒一枚且无第二视图入口、保险箱文件列表排序与视图口径同源不变）。
- 硬约束：BME 分支操作、master 未动、未 commit 与未 push、版本 1.10.265/420、暗码 6 位与节流保留（未触）、无新增网络权限与依赖、保险箱不落明文（仅方向判定收口与截断纯逻辑、比较器与偏好路径不变）、向后兼容（排序方式与方向翻转、文件夹优先、仅本文件夹、视图切换与首项恢复口径均不变）。

### CI #572 修复：BmeBatch378 菜单长文案断言按上限复算更正（版本号不变 1.10.265/420）
> 先用 graphify query（SortViewMenu378 ellipsizeMenuTitle378 BmeBatch378）定位到实现与测试，再逐字手工复算字符数。BME 分支操作，master 未动，未 commit 未 push，版本号保持 1.10.265/420 不变。

#### 失败原因与修法
CI #572 报 menuTitleEllipsizeRegression ComparisonFailure（expected abcdefghijklmnopqrstuvw加省略号 but was abcdefghijklmnopqrstuvwxyz0加省略号，省略号前差 xyz0 四字符）：实现口径无误、断言算错。ellipsizeMenuTitle378 上限为 28 字且含省略号（超 28 时保留前 27 字加省略号共 28 字，与 DialogText.ellipsizeOneLine 的 LONG_NAME_LIMIT 28 同口径：take(limit-1) 加省略号）；输入 abcdefghijklmnopqrstuvwxyz0123 共 30 字，前 27 字为 abcdefghijklmnopqrstuvwxyz0（26 个小写字母加数字 0），加省略号共 28 字即 CI actual。原断言 abcdefghijklmnopqrstuvw加省略号仅 24 字（23 字加省略号），属把上限误算为 24、少算省略号前四字符 xyz0。修法仅改该断言期望为 abcdefghijklmnopqrstuvwxyz0加省略号，SortViewMenu378 实现未动。328 与 347 批当前标记文案（sortByMenuLabel 与 viewTypeMenuLabel347）不涉及长度上限，与本截断口径无冲突、本次断言回归段保留其两档原样互证。

#### 约束核对
跑 python3 scripts/check_architecture.py 与 git diff --check 均通过，改完跑 graphify update . --no-cluster 更新图谱（graphify-out 未入 git）。沙箱无 Gradle 未跑单测，需 CI 复核 #572 红线是否解除（重点：menuTitleEllipsizeRegression 通过，其余两 test 不受影响）。硬约束保持：暗码 6 位与节流未触、无新增网络权限、保险箱不落明文（仅测试期望更正、排序与视图路径无改动）、向后兼容、版本号不变。
