# FileTerminal 分层架构与依赖解构

> 适用版本：`1.7.7 (42)`
>
> 架构守卫：`python scripts/check_architecture.py`

## 1. 目标与结果

本次解构解决四个问题：

1. `vault`、`library`、`reader` 三个领域包互相直接引用，形成难以测试和演进的循环依赖。
2. 保险箱 Activity、阅读器 Activity、播放器 Activity 混在领域包里，导致领域层反向依赖 Compose/UI。
3. 小说/漫画/视频的扩展名规则、媒体库作用域规则散落在多个包中。
4. 保险箱上锁时必须清理阅读器缓存和媒体缩略图，但领域层不应直接知道这两个上层实现。

解构后的硬约束：

- `core` 不依赖任何功能包；当前只依赖 Android/JVM/AndroidX 与协程。
- `vault`、`library`、`reader` 只依赖 `core`（及自身），三者之间没有直接依赖或循环。
- UI 可以依赖领域层，领域层不能反向依赖 UI。
- 组合根 `app/AppInitializers.kt` 是唯一同时组装保险箱、媒体库、阅读器缓存和 UI 缩略图的位置。
- 架构规则由 `scripts/check_architecture.py` 自动检查，违反时构建前即可失败。

> 本次保持单 Gradle module（`:app`），通过包边界、接口和自动检查完成逻辑分层，避免为纯结构重构引入多模块构建和 R8/资源合并风险。

## 2. 分层总览

```mermaid
flowchart TD
    ROOT[app 组合根<br/>AppInitializers / 初始化顺序]
    FEATURE[功能与界面层<br/>ui.* / filelist / storage / navigation / settings / viewer]
    DOMAIN[领域层<br/>vault / library / reader]
    CORE[核心契约层<br/>core.content / core.cache / core.media / core.ui]
    PLATFORM[平台基础设施<br/>provider / file / filejob / util / compat]

    ROOT --> FEATURE
    ROOT --> DOMAIN
    ROOT --> CORE
    FEATURE --> DOMAIN
    FEATURE --> CORE
    FEATURE --> PLATFORM
    DOMAIN --> CORE
    PLATFORM --> CORE
```

依赖只能从上向下。`core` 不知道任何具体功能，`vault/library/reader` 不知道 UI，也不互相引用。

### 2.1 各层职责

| 层 | 包 | 职责 | 允许依赖 |
|---|---|---|---|
| 组合根 | `app` | 应用启动顺序、依赖注入、生命周期钩子注册 | 所有层 |
| 功能/界面 | `ui.media`、`ui.reader`、`ui.player`、`ui.vault`；以及上游的 `filelist`、`storage`、`settings` 等 | Activity、Compose 页面、交互状态、Intent 路由 | 领域层、核心层、平台设施 |
| 领域层 | `vault`、`library`、`reader` | 保险箱状态机与加密、媒体库持久化与扫描、小说/漫画解析 | 仅 `core` |
| 核心契约层 | `core.content`、`core.cache`、`core.media`、`core.ui` | 内容访问接口、缓存生命周期扩展点、媒体分类规则、共享主题 | 仅 Android/JVM/AndroidX |
| 平台基础设施 | `provider`、`file`、`filejob`、`util`、`compat` | 文件系统 Provider、文件操作、任务队列、通用兼容工具 | 核心层及平台包内部 |

## 3. 核心契约

### 3.1 `ContentNode` / `ContentReader` / `ContentStore`

定义于 `core/content/ContentModels.kt`。领域层只面向抽象：

```kotlin
interface ContentStore {
    val unlocked: StateFlow<Boolean>

    fun findNode(id: String): ContentNode?
    fun listChildren(parentId: String?): List<ContentNode>
    fun listAllNodes(): List<ContentNode>
    fun openReader(nodeId: String): ContentReader?

    fun onVaultUiStarted()
    fun onVaultUiStopped()
}
```

- `VaultNode` 实现 `ContentNode`。
- `VaultFileReader` 实现 `ContentReader`，继续提供分块解密与随机 seek。
- `VaultManager` 实现 `ContentStore`，对原有公开 API 保持兼容。
- `ContentStores.vault` 是组合根注册的唯一内容存储入口。
- `ContentStores.vaultOrThrow` 供 Activity 在初始化完成后使用，能立即暴露错误初始化顺序。

这样 `library.MediaScanner`、`reader.BookLoader`、`reader.MangaBooks`、`MediaThumbnails` 不必再 import `VaultManager`。

### 3.2 `VaultCacheHooks`

保险箱上锁时需要：

1. 同步清空内存中的保险箱缩略图；
2. 同步递增漫画缓存代次；
3. 后台删除旧代次磁盘缓存；
4. 删除保险箱节点时清对应漫画缓存。

如果 `VaultManager` 直接 import `reader.MangaBooks` 和 `library.MediaThumbnails`，依赖方向会变成 `vault -> reader/library`，形成反向依赖。现在改为：

- `core.cache.VaultCacheHandler` 定义 `onProcessStart`、`onBeforeLock`、`onVaultNodeDeleted`；
- `AppInitializers.initializeVault()` 注册具体处理器；
- `VaultManager` 只调用 `VaultCacheHooks`。

锁定时代次递增仍在 `VaultManager` 的锁内同步执行，返回的后台 lambda 只清理旧代次目录，保留原有“上锁后立即重新解锁”的竞态保护。

### 3.3 媒体规则集中

`core/media/MediaFileClassifier.kt` 统一维护：

- 小说：`txt`、`epub`
- 图片：`jpg/jpeg/png/webp/bmp/gif`
- 漫画归档：`cbz/cbr/rar/7z/zip`
- 视频：`mp4/mkv/avi/mov/webm/...`

`MediaTypes` 定义 `TYPE_NOVEL`、`TYPE_MANGA`、`TYPE_VIDEO`、`SCOPE_LOCAL`、`SCOPE_VAULT`。`MediaLibrary` 保留同名常量作为兼容别名，行为不变。

`MediaFileInspector.zipContainsImages()` 单独负责需要读取 ZIP 条目表的检查，避免纯扩展名分类器承担 I/O。

## 4. 模块依赖关系

### 4.1 Kotlin 包依赖

自动检查得到的当前依赖边：

```text
app       -> core, vault, library, reader, ui, 平台设施
ui        -> core, vault, library, reader, 平台设施
filelist  -> core, vault, library, reader, ui, 平台设施
vault     -> core
library   -> core
reader    -> core
core      -> （无内部功能包依赖）
```

关键结果：

- `core` 反向依赖：0
- `vault -> library/reader/ui`：0
- `library -> vault/reader/ui`：0
- `reader -> vault/library/ui`：0
- `vault/library/reader` 循环：0

UI 中只有两类合理的直接领域调用：

- `ui.vault.*` 操作保险箱专属能力（解锁、导入、重命名、批量移动等）；
- `ui.player.PlayerActivity` 使用 `vault.VaultDataSourceFactory` 作为 Media3 的加密数据源适配器；保险箱解锁状态和会话计数通过 `ContentStores` 访问。

### 4.2 第三方依赖边界

| 能力 | 依赖 | 所在层/说明 |
|---|---|---|
| 保险箱 KDF/AEAD | BouncyCastle 1.77（Argon2id）+ Android AES-GCM | `vault` |
| 漫画 RAR/7z | junrar 7.5.5、commons-compress 1.26.1、xz 1.9 | `reader` |
| 视频播放 | Media3 ExoPlayer 1.3.1 | `ui.player` |
| PDF | android-pdf-viewer 4.0.0（Pdfium） | `ui.reader` |
| 图片与缩略图 | Coil、PhotoView、subsampling-scale-image-view | `coil`、`ui`、旧图片查看器 |
| Compose UI | Compose BOM 2024.02.02、Material3 | `ui.*`、旧主题页面 |
| 压缩/文件操作 | libarchive、commons-compress 等 | `filejob`/平台基础设施 |

远程存储裁剪后已移除以下依赖：`dav4jvm`、`smbj`、`sshj`、`dcerpc`、`commons-net`、`jcifs-ng`、`ftpserver-core`、`mina-core`。Guava 33.0.0 Android 保留，因为 Media3 的传递依赖需要它；同时保留 `listenablefuture` 冲突规避项。

两个容易在裁剪时误删的本地解压/日志依赖必须保留：

- `org.slf4j:slf4j-android:1.7.36`：junrar 通过 SLF4J 输出日志，缺少 Android 绑定会在打开 RAR 时 `NoClassDefFoundError`；
- `org.tukaani:xz:1.9`：`commons-compress` 把 xz 声明为 optional，不会传递引入；`SevenZFile` 解压 LZMA/LZMA2 时需要它。1.7.6 裁剪远程存储后曾因缺失导致 7z 漫画崩溃（`NoClassDefFoundError: org/tukaani/xz/LZMA2Options`），1.7.7 已显式声明并回归通过。

## 5. 组合根初始化顺序

`AppInitializers.initializeVault()` 的顺序是架构约束的一部分：

1. 安装 `VaultCacheHandler`；
2. `VaultManager.init(application)`（内部会触发上一进程遗留明文缓存的清理）；
3. `ContentStores.vault = VaultManager`；
4. `MediaLibrary.init(application)`；
5. 后台执行 `MangaBooks.pruneCache(application)`。

不能在注册 `ContentStores` 前启动会访问媒体库或保险箱 UI 的组件；不能把 `VaultCacheHooks.install()` 放到 `VaultManager.init()` 之后，否则进程启动清理不会执行。

## 6. 文件迁移地图

| 迁移前 | 迁移后 | 原因 |
|---|---|---|
| `library/GroupPicker.kt` | `ui/media/GroupPicker.kt` | Compose 对话框属于 UI |
| `library/MediaLibraryActivity.kt` | `ui/media/MediaLibraryActivity.kt` | Activity 属于 UI |
| `library/MediaThumbnails.kt` | `ui/media/MediaThumbnails.kt` | Compose 封面与 Context/Bitmap 属于 UI |
| `reader/MangaReaderActivity.kt` | `ui/reader/MangaReaderActivity.kt` | Activity 属于 UI |
| `reader/NovelReaderActivity.kt` | `ui/reader/NovelReaderActivity.kt` | Activity 属于 UI |
| `reader/PdfReaderActivity.kt` | `ui/reader/PdfReaderActivity.kt` | Activity 属于 UI |
| `vault/PlayerActivity.kt` | `ui/player/PlayerActivity.kt` | 播放器是跨领域 UI |
| `vault/VaultActivity.kt` | `ui/vault/VaultActivity.kt` | 保险箱页面属于 UI |
| `vault/VaultMoveDialog.kt` | `ui/vault/VaultMoveDialog.kt` | Compose 对话框属于 UI |
| `vault/ui/AppTheme.kt` | `core/ui/AppTheme.kt` | 主题被多个 UI 与查看器共用，不专属于保险箱 |

AndroidManifest 中 6 个 Activity 的全限定类名已同步更新，且仍保持 `exported="false"`。保险箱相关页面继续设置 `FLAG_SECURE` 并调用 `onVaultUiStarted/Stopped`。

## 7. 自动架构检查

运行：

```powershell
python scripts/check_architecture.py
```

脚本同时扫描 `import` 和全限定类名引用，检查：

- `core` 不得引用 `vault/library/reader/ui/filelist/filejob`；
- `vault` 不得引用 `library/reader/ui`；
- `library` 不得引用 `vault/reader/ui`；
- `reader` 不得引用 `vault/library/ui`；
- `vault/library/reader` 之间不得出现有向循环。

期望输出：

```text
架构检查通过：
  core=5 个文件，vault=6，library=2，reader=2，ui=61
  core 反向依赖: 0
  vault/library/reader 循环依赖: 0
  vault/library/reader 仅依赖 core（及自身）
```

## 8. 后续演进建议

1. `VaultManager.kt` 目前仍是约 940 行的对外门面，承担状态机、导入、导出和索引持久化。本次为降低行为回归风险没有拆分内部类；后续可在保持 `ContentStore` API 不变的前提下抽出 `VaultIndexStore`、`VaultImportService`。
2. JVM 单元测试最小集已落地（`app/src/test`，见第 1 项）：`VaultCryptoTest`（纯 JVM）、`VaultHeaderAndIndexTest`（Robolectric 34）、`UnlockThrottleTest`、`NaturalOrderTest`（纯 JVM）。后续可继续补 `MediaFileClassifier`、`MediaLibrary` 去重逻辑的测试。
3. `MediaThumbnails` 仍在 `ui.media`，其加密随机读取只依赖 `ContentReader`/`ContentStores`；若未来需要被非 UI 模块调用，可将纯缓存接口进一步下沉到 `core.media`。
4. 上游遗留的文件系统 Provider 仍较多。远程存储已裁剪为离线实现；后续如需继续瘦身，应逐个删除 Provider 前先确认旧配置迁移和 `AppUpgraders` 的兼容过滤。注意：`storage/FtpServer.kt`、`SftpServer.kt`、`SmbServer.kt`、`WebDavServer.kt` 及 `provider/ftp|sftp|smb|webdav/client/` 下的 DTO **不是死代码**——它们是旧偏好反序列化/清理的兼容层（类名与字段布局须与已发布版本一致），删除将破坏 `removeUnsupportedRemoteStorages()` 的升级路径。`provider/remote/`（约 1,900 行 RPC 层）也被 `provider/root/` 使用，同样不可删。
