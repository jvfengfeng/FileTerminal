# AGENTS.md — 给接手本项目 AI 的交接说明

> 你是接手「文件终端 / File Terminal」开发的 AI。**先读完本文件**，再按需查阅 [`docs/build.md`](docs/build.md)（按时间顺序的完整变更与测试记录）和 [`docs/adr/`](docs/adr)（架构决策记录）。
> 用户以中文沟通，回复用简体中文。

## 0. 项目一句话

基于 [zhanghai/MaterialFiles](https://github.com/zhanghai/MaterialFiles) v1.7.0 改造的 **完全离线** Android 本地文件管理器 + 隐私保险箱，GPL-3.0 许可，应用名「文件终端」。

| 项 | 值 |
|---|---|
| 仓库 | `https://github.com/jvfengfeng/FileTerminal`（`master`）；上游保留为 `upstream` remote |
| applicationId / 包名 | `com.files.explorer` / `me.zhanghai.android.files` |
| 当前版本 | `versionName 1.7.7` / `versionCode 42`（`app/build.gradle`） |
| SDK / 语言 | minSdk 21，target & compileSdk 34；Kotlin 1.9.22，Compose BOM 2024.02.02 + Material3 |
| 主要依赖 | BouncyCastle 1.77（Argon2id）、Media3 ExoPlayer 1.3.1、commons-compress 1.26.1、junrar 7.5.5、`io.github.petretiandrea:android-pdf-viewer:4.0.0`（含 pdfium 4 ABI） |
| 签名/产物 | 签名密钥与 APK **不在仓库**；本机 `out/FileManager-release.apk`，对外发布走 GitHub Releases |

核心功能：完全离线（0 网络权限）、Argon2id + AES-256-GCM 分块保险箱、内置视频/小说/漫画/PDF 阅读器、本地与保险箱双作用域媒体库、标准文件夹多地址、常见文件类型直接内置打开。

## 1. 红线（必须遵守）

1. **保持完全离线**：不新增网络权限/网络依赖。每次 release 后用 `aapt2 dump badging` 确认无 `INTERNET` / `ACCESS_NETWORK_STATE`（构建后可用 `tools:node="remove"` 处理合并进来的权限，但优先从源头避免）。
2. **绝不提交机密**：`keystore/`、`signing.properties`、`local.properties`、`out/`、`*.apk`、`*.log` 已在 `.gitignore`。也不要把密钥口令、测试暗码写进文档/注释/提交信息。
3. **保留 GPL-3.0 与上游署名**：不删除 `LICENSE`、README 中的上游版权说明；新增代码同样以 GPL-3.0 发布。
4. **安全基线**：新增 Activity 一律 `exported="false"`；保险箱相关界面（保险箱、保险箱媒体库、所有打开保险箱文件的查看器）设 `FLAG_SECURE` 并接入 `VaultManager.onVaultUiStarted/Stopped` 会话计数。
5. **写盘必须原子且可恢复**：`tmp + flush/fd.sync + rename`；修改内存索引前考虑快照/回滚；失败要给用户明确 Snackbar/Toast，不允许静默吞错后假装成功。
6. **保险箱明文不落盘**（唯一例外：保险箱内 zip/cbz 与 rar/7z 阅读时的应用私有缓存，必须在 `lock()` / 删除节点时清理）。
7. **每次用户可见的改动**：在 `docs/build.md` 末尾追加一节说明 → 递增 `versionCode`/`versionName` → 构建 release → 在模拟器实测 → 然后**立即提交并推送到 GitHub（`origin` 的 `master` 分支）**，再向用户汇报。**用户明确要求：以后每一次更改都要上传到 GitHub**，不要只留在本地。
   - 提交前检查 `git status --short`，确保没有把 `keystore/`、`signing.properties`、`out/`、APK、日志等被忽略的文件加进来（`git add -A` 后可用 `git diff --cached --name-only | grep -iE "signing\\.properties|keystore|\\.apk$|\\.log$"` 复查）。
   - 推送后确认远端已更新：`git status -sb` 不显示 ahead、`git ls-remote origin refs/heads/master` 与本地 `git rev-parse HEAD` 一致。
   - 若 `git push` 报网络错误（本机环境变量里的代理端口可能已失效），用可用的本地代理：`git -c http.proxy=http://127.0.0.1:7897 push origin master`。

## 2. 源码地图（`app/src/main/java/me/zhanghai/android/files/`）

### vault/ — 保险箱
| 文件 | 职责 |
|---|---|
| `VaultCrypto.kt` | Argon2id 派生 KEK（默认 m=64MiB, t=3, p=1）、AES-256-GCM seal/open、分块 nonce、`hasEnoughHeapForArgon2` 堆余量预检 |
| `VaultHeader.kt` | `vault.json` 头部：创建/序列化/严格边界校验（iterations 1..10、memoryKiB 8MiB..256MiB、parallelism 1..4、chunkSize 64KiB..16MiB）、`unwrapMasterKey`；超限/版本不符抛 `VaultUnsupportedException` |
| `VaultIndex.kt` | 加密索引：节点树（id/parentId/name/isDirectory/size/mtime/wrappedDek）、`uniqueName`、`rename`、`move`、`remove`（返回被删子树）、`fromJson` 快照 |
| `VaultManager.kt` | 单例状态机：`createVault`（事务：先写空索引、最后写 header 作提交点）、`unlock`（`lastUnlockError: VaultUnlockError`）、`lock`、`onVaultUiStarted/Stopped` 自动上锁（界面计数归零 60s 后在后台线程 `lock()`）、`ingest`（导入：加密/删原件在全局锁外，`ingestRunning` 保护主密钥，`lockAfterIngest`、`cancelIngest`、`IngestResult`）、`createDirectory/rename/move/moveMany/delete`（保存索引失败回滚；`rename` 返回 `VaultRenameResult(status, finalName)`；`moveMany` 整批一次落盘、快照回滚，返回 `VaultMoveResult(movedCount, skipped, failed)`）、`writeAtomically`、`export` |
| `VaultReader.kt` | 随机访问解密 blob 的 `InputStream`/`Seekable`，缓存当前明文块，切换与 `close()` 时 `fill(0)` 清零 |
| `ui/vault/VaultActivity.kt` | Compose 保险箱主界面：解锁/创建、浏览、长按多选（全选/批量移动到文件夹/批量加入保险箱媒体库/退出多选）、导入导出、进度全屏 `Dialog`（拦截穿透，含进度条/已处理字节/速度/预计剩余时间与“取消导入”按钮）、重命名/删除/移动/加入媒体库、文本/图片预览（采样解码、2MB 截断） |
| `ui/vault/VaultMoveDialog.kt` | 保险箱内「移动到…」单个/批量对话框（面包屑、仅子文件夹、排除被选节点自身及整个子树、全部已在原目录时禁用） |
| `VaultDataSource.kt` | Media3 `DataSource`（`vault://<nodeId>`），视频播放用 |
| `ui/player/PlayerActivity.kt` | Media3 播放器（本地与保险箱视频/音频），手势、倍速、连播、续播，进度写入 `MediaLibrary` |
| `ui/` | 保险箱相关 Compose 小组件 |

### reader/ — 内置阅读器
| 文件 | 职责 |
|---|---|
| `Books.kt` | `BookLoader`：TXT（BOM/UTF-8/GBK、正则分章）+ EPUB（container→OPF→spine→NCX，单条目 ≤8MiB、总量 ≤64MiB，超限返回明确提示单章）；`readAll` 超限抛 `IOException` |
| `ui/reader/NovelReaderActivity.kt` | 小说阅读器（目录、翻章、设置、TTS、进度） |
| `MangaBooks.kt` | 漫画书源：图片文件夹、ZIP/CBZ（本地 `ZipFile`；保险箱流式解密到缓存 `varc_<gen>_<hash>/archive.ext` 后 `ZipFile`）、RAR（junrar）/7z（commons-compress）解到 `x_v_<gen>_<hash>` / `x_l_<hash>`；`MAX_ENTRY_COUNT=5000`、单页 48MiB、解包总量 512MiB；缓存 TTL 7 天 + 总容量 512MiB；`vaultCacheGen` 代次防上锁清理误删新缓存（`newVaultGeneration()` 在 `lockLocked()` 持锁时同步递增，`clearVaultCache(context, gen)` 后台只删旧代次目录）；`evictCache/pruneCache` |
| `ui/reader/MangaReaderActivity.kt` | 漫画阅读器（单页/双页/条漫、RTL、整页/适应宽度、失败重试、进度） |
| `ui/reader/PdfReaderActivity.kt` | PDF 阅读器（AndroidPdfViewer/pdfium）：本地 `fromFile`，保险箱内存解密 `fromBytes`；竖向滚动、适应宽度、夜间、页码+Slider |

### library/ — 媒体库
| 文件 | 职责 |
|---|---|
| `MediaLibrary.kt` | `files/library.json` + `.bak` + `.corrupt`：分组（`MediaGroup` 带 `scope = local/vault`）、媒体库条目登记表 `items`（`libraryItems`，可不属于任何分组；旧版 JSON 从分组自动补登记；`ungroupedItems` 取未分组条目）、最近/进度（key 形如 `f:<绝对路径>` 或 `v:<nodeId>`）、标题；`addToLibrary/removeFromLibrary`、`setItemGroups` 不选分组也登记为媒体库条目；批量 `addToLibrary` 按 key 去重并返回 `MediaLibraryAddResult(added, alreadyPresent)`，不重复登记；**单线程后台 writer**（dirty 合并、退避重试 500ms→30s、失败 Toast、`.bak` 原子轮换、`mainFileValid` 保护） |
| `ui/media/MediaLibraryActivity.kt` | 三列书架网格：最近（可折叠/清除）、未分组（直接加入媒体库但未分组的条目，可“加入分组…”/“移出媒体库”）、分组拼贴、分组详情（添加内容/重命名/删除/连播）；顶栏“添加到媒体库”扫描候选直接入库（不分组）；`EXTRA_SCOPE` 决定本地/保险箱（保险箱模式 `FLAG_SECURE` + 会话联动） |
| `ui/media/GroupPicker.kt` | `GroupPickerDialog`（加入分组/新建分组，按 key 前缀自动作用域；不勾选分组保存＝仅加入媒体库不分组，可选 `onSaved` 回调）、`AddToGroupDialog`（扫描候选 + 已选，保存 `MediaLibrary.setGroupItems`）、`AddToLibraryDialog`（扫描候选直接加入媒体库、不入分组；已存在项自动跳过并显示准确数量） |
| `MediaScanner.kt` | `scan(scope, type)`：vault 遍历 `VaultManager.listAllNodes()`；local 从外部存储 DFS（跳过隐藏/Android，上限 30000 目录/500 结果，`isImageFolder` 图片占多数才认作漫画文件夹且继续下钻） |
| `ui/media/MediaThumbnails.kt` | 封面缩略图：24MB LruCache、最长边 420；漫画首页、视频首帧（保险箱用 `VaultMediaDataSource`）；失败 60 秒后可重试；`clearVault()` 上锁时清保险箱内存缓存 |

### 底座上的关键改动（非新增目录）
- `filelist/FileListFragment.kt`：搜索框提交暗码解锁（`vaultUnlockInFlight` 防重，错误暗码当普通搜索）；`openFile` 拦截：图片→`ImageViewerActivity`、文本/代码→`TextEditorActivity`、音频→`PlayerActivity`、PDF→`PdfReaderActivity`、漫画→`MangaReaderActivity`、`.zip` 含图片→漫画阅读器；行内菜单「加入媒体库」「用漫画阅读器打开」。
- `filelist/TrailData.kt`：`navigateUp()` 裁剪 trail（修复返回后面包屑残留）。
- `navigation/NavigationItems.kt`、`AndroidManifest.xml`、`res/xml/shortcuts.xml`、`res/menu/file_item.xml`：移除 FTP 入口/组件，新增菜单。
- `settings/` + `navigation/StandardDirectoryPaths.kt`：`Settings.STANDARD_DIRECTORY_PATHS`（key `key_standard_directory_paths`，每行 `key\t/path`），标准文件夹多地址与编辑对话框（含选择文件夹）。
- `app/AppInitializers.kt`：组合根；先后安装 `VaultCacheHooks`、初始化 `VaultManager` 并注册 `ContentStores.vault`、初始化 `MediaLibrary`，再后台执行漫画缓存 `pruneCache`。
- 所有 `res/values*/strings.xml` 的 `app_name` 已改为「文件终端」。
- `app/proguard-rules.pro`：BouncyCastle Argon2、junrar、commons-compress、pdfviewer/pdfium 的 keep 规则；`app/build.gradle` 中 `lint { checkReleaseBuilds false }`（离线环境缺 lint-gradle）。

## 3. 关键不变量（改代码前必读）

- **保险箱目录**（应用私有 `filesDir/vault/`）：`vault.json`（头）+ `index.bin`（用主密钥加密的索引 JSON）+ `b/<nodeId>.bin`（每文件独立 DEK 的分块密文）。`nodeId` 不随重命名/移动变化，因此媒体库分组（`v:<id>`）、进度、缩略图仍然有效。
- **自动上锁**：只看 `vaultUiCount`（在屏保险箱相关界面数）；计数归零后 60 秒，在后台线程上锁。导入进行中不启动计时（`ingestRunning`）；导入中显式上锁会取消导入并设 `lockAfterIngest`，用户重新进入（`onVaultUiStarted`）则清除它。
- **媒体库作用域隔离**：`scope=local` 只处理非 `v:` 条目，`scope=vault` 只处理 `v:` 条目；锁定时本地媒体库不得显示保险箱标题/记录。
- **漫画缓存命名**：`cacheDir/manga/varc_<gen>_<hash>/archive.<ext>`、`x_v_<gen>_<hash>`、`x_l_<hash>`；删除旧代次时不能碰当前代次（`vaultCacheGen` 只增不减；递增必须在 `lockLocked` 持锁阶段同步完成，再交给后台线程清理）。
- **启动清理**：`VaultManager.init`（仅进程首次初始化）删除 `vault/`、`b/` 下 `*.tmp`，并调用 `MangaBooks.resetVaultCacheOnProcessStart` 清掉上一进程遗留的全部 `varc_*`/`x_v_*` 缓存（跨进程内存代次会归零，不能只靠代次比较；清理时把内存代次抬到不低于旧目录最大代次）；`createVault` 成功后清空旧 `b/`；`unlock` 成功后删除不在索引内的孤儿 `*.bin`；`MediaLibrary.init` 删除 `library.json.tmp`/`.bak.tmp`；`MangaBooks.pruneCache` 删除缓存目录内 `*.tmp`（与解包/归档缓存同锁）。
- **导入预扫描**：`ingest` 先发 `preparing=true` 的 `IngestProgress`（界面“正在统计文件…”），`scanTotalBytes` 迭代遍历、不跟随符号链接、支持取消；`importRecursive` 拒绝导入符号链接。
- **大小上限**：EPUB 单条 8MiB/总 64MiB；漫画单页 48MiB、解包总 512MiB、页数 5000、缓存总 512MiB/TTL 7 天；保险箱归档缓存 512MiB；书籍 128MiB；预览图片最长边 2048、文本 2MiB 截断提示。
- **失败语义**：`VaultManager.createDirectory/rename/move/delete` 返回 false / `FAILED`、`moveMany` 返回 `failed=true` 时内存索引必须已经回滚，与磁盘一致；`MediaLibrary` 写失败要保留 dirty 并重试。
- **Locale**：扩展名/排序/`String.format` 一律 `Locale.ROOT`。

## 4. 构建

本机（原开发机）路径：
- 工程：`D:\MYAI\AGENT TOOL\Projects\FileManager`
- JDK 17：`D:\MYAI\AGENT TOOL\jdk-17.0.20.1+1`
- Android SDK：`D:\MYAI\AGENT TOOL\android-sdk`（platform 34、build-tools 34.0.0、NDK 26.2.11394342、CMake 3.22.1）

```bash
export JAVA_HOME="/d/MYAI/AGENT TOOL/jdk-17.0.20.1+1"
./gradlew :app:assembleRelease --offline --console=plain
cp app/build/outputs/apk/release/app-release.apk out/FileManager-release.apk
# 校验
"/d/MYAI/AGENT TOOL/android-sdk/build-tools/34.0.0/apksigner.bat" verify --print-certs out/FileManager-release.apk
"/d/MYAI/AGENT TOOL/android-sdk/build-tools/34.0.0/aapt2.exe" dump badging out/FileManager-release.apk | grep -E "^package:|uses-permission"
sha256sum out/FileManager-release.apk
```

- **签名**：`signing.gradle` 读取根目录 `signing.properties`（`storeFile/storePassword/keyAlias/keyPassword`），不存在时读环境变量 `STORE_FILE/STORE_PASSWORD/KEY_ALIAS/KEY_PASSWORD`，否则交互提示。**密钥文件不在仓库**；在新机器上要么向用户索取，要么自建 keystore 并说明换签后无法覆盖安装旧版。
- `local.properties`（`sdk.dir=...`）不入库，新机器需自行创建或设 `ANDROID_HOME`。
- `--offline` 仅适用于依赖已缓存的本机；新机器首次构建去掉 `--offline`，国内网络需代理（原环境 Clash `127.0.0.1:7897` 写在 `~/.gradle/gradle.properties`；拉新依赖时曾临时改用当前代理端口，拉完恢复）。
- 新依赖必须来自 Maven Central/Google Maven 且能被 R8 处理；若用 JNI 库记得补 `proguard-rules.pro` keep。项目没有启用 Git LFS，不要提交二进制大文件。
- 每次发版：改 `app/build.gradle` 的 `versionCode`/`versionName`（`app_version` 字符串自动生成）。

## 5. 模拟器测试（原环境：MuMu 模拟器 Android 15，实例 1）

- 启动：`cd /d/mumu/MuMuPlayer/nx_main && ./MuMuManager.exe control -v 1 launch`；adb：`adb connect 127.0.0.1:16416`。实例偶发卡住（launch 返回 0 但没起来）→ `MuMuManager.exe main kill` 后重试。
- 安装与授权：`adb install -r out/FileManager-release.apk`；`adb shell appops set com.files.explorer MANAGE_EXTERNAL_STORAGE allow`；冷启动会弹通知权限，点「允许」（约 720,1416，2400x3200 设备坐标）。
- 应用渲染在 MuMu 动态虚拟显示上，**`input` 必须带 `-d <displayId>`**，且 displayId 随 Activity 切换变化（用工作区 `.workbuddy/dev.sh` 的 `did()`/`tapx`/`keyx`/`textx`/`uitree`，`.workbuddy/uitap.sh` 按文案点击）；跨 Activity 的 PowerShell 脚本不要硬编码 display id。
- 截图：`screencap` 截不到动态显示，用工作区 `.workbuddy/restorewin.ps1` + `.workbuddy/capwin.ps1 -Out x.png` 抓 MuMu 窗口。
- **保险箱界面是 `FLAG_SECURE`，截图是黑屏**：靠 `uiautomator dump` 的文本/bounds、`dumpsys activity activities` 和 logcat 验证。
- `uiautomator dump` 对 y>1440 的弹窗节点 bounds 可能为 0，此时按窗口截图换算坐标。
- 测试用 `adb root` 后可以直接读写 `/data/data/com.files.explorer/` 做故障注入（如 `mkdir library.json.tmp` 阻塞媒体库写盘、篡改 `vault.json`、`rm`/`cp` 缓存目录）。**测试结束务必 `pm clear com.files.explorer` 并删除 `/sdcard` 下自建测试目录/文件**，再向用户汇报。
- 回归测试数据可自行用 `dd`/python 生成（图片 zip、测试 TXT/EPUB/PDF、大文件等）；可用 `adb push` 到 `/sdcard/Download/`。测试时注意 `/sdcard` 与 `/data` 共享模拟器磁盘空间（约 8GB 级别），大文件测完即删。
- 每次测试后检查 `adb logcat -d | grep -E "FATAL EXCEPTION|ANR in com.files.explorer|OutOfMemoryError"`（排除 `uiautomator` 自身日志）。

## 6. 已知限制与建议的后续工作（按价值排序）

1. `library.json` 中保险箱条目的标题/进度仍为应用私有目录明文（沙盒内），如需更强隐私可整体加密媒体库或仅加密 `v:` 元数据。
2. `MediaScanner.scan` 无进度/取消，整盘扫描在大型设备上可能较慢（当前上限 30000 目录/500 结果）。
3. PDF 阅读器未保存页码/进度；TTS 状态未细化（切章/暂停状态）。
4. 保险箱导入可按分块取消当前条目（每读一块检查 `cancelIngest`，取消后整项回滚并删临时密文、原件保留）；但无失败重试队列。
5. 保险箱解锁后的缩略图/媒体库内存缓存、最近记录等按现有设计保留；上锁清理为异步（已用代次 + 同步递增防竞态）。
6. `.zip` 漫画判定 `zipContainsImages` 会扫描整个条目表，超大 zip 可能有轻微延迟。
7. 底座保留了 `QUERY_ALL_PACKAGES`、`REQUEST_INSTALL_PACKAGES`、`MANAGE_EXTERNAL_STORAGE`（文件管理器功能所需）；如要上架应用商店需评估政策。
8. 远程存储（FTP/SFTP/SMB/WebDAV 与 FTP Server）Provider、界面和第三方依赖已裁剪；旧配置由 `AppUpgraders.removeUnsupportedRemoteStorages()` 兼容过滤。架构约束见 `docs/architecture.md`，改代码后运行 `python scripts/check_architecture.py`。
9. 自动化测试缺失：目前只有手工模拟器实测；可补单元测试（VaultCrypto/VaultHeader/VaultIndex、MediaLibrary 持久化、Books/MangaBooks 解析）与 CI（`.github/workflows/android.yml` 仍是上游的 debug 构建配置）。

## 7. 交接检查清单

- [ ] 读 `docs/build.md` 最后一节（最近一次改动/验证状态），读本文件。
- [ ] `git log --oneline -5`、`git status` 确认工作区干净、分支为 `master`、`origin` 指向 `jvfengfeng/FileTerminal`、`upstream` 指向 `zhanghai/MaterialFiles`。
- [ ] 确认 `signing.properties`、`keystore/release.keystore`、`out/FileManager-release.apk` 是否在本地（不在仓库里）。
- [ ] 按用户新需求改代码 → 更新 `docs/build.md` → 递增版本 → 构建 release → 模拟器实测 → 汇报（含 APK 大小、SHA-256、版本号、实测项）。
- [ ] 提交并推送（**每次更改都必须推送到 GitHub，不得只留本地**）：`git add -A && git commit -m "..." && git push`。不要提交任何被 `.gitignore` 忽略的文件（如确需改 `.gitignore` 规则先想清楚是否含机密）。
