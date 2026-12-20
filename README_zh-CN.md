# 文件终端（File Terminal）

[English](README.md)

> 本项目是 [zhanghai/MaterialFiles](https://github.com/zhanghai/MaterialFiles) **v1.7.0** 的修改分支，以 **GPL-3.0** 许可证发布。
> 原项目版权归 Hai Zhang 及贡献者所有；本分支的修改部分同样以 GPL-3.0 发布。详见 [LICENSE](LICENSE)。

一个**完全离线**的 Android 本地文件管理器与隐私保险箱：在 Material Files 成熟的文件管理能力之上，移除全部网络存储与统计代码，新增移入式加密保险箱、内置阅读器与媒体库。

## 主要特性

- **零联网**：不申请 `INTERNET` / `ACCESS_NETWORK_STATE` 权限，移除 FTP / SFTP / SMB / WebDAV 入口与 Firebase 统计。
- **移入式加密保险箱**
  - 文件加密后从公共目录移入应用私有保险箱，原件删除；
  - Argon2id（64 MiB 内存、3 轮）派生密钥 + 每文件随机 DEK + AES-256-GCM 1 MiB 分块加密，文件名索引整体加密；
  - 搜索框输入暗码进入；离开界面 60 秒自动上锁；保险箱界面禁止截屏（`FLAG_SECURE`）；
  - 支持导入 / 导出、新建文件夹、重命名、移动到文件夹、删除、加入媒体库与文本 / 图片预览。
- **内置视频播放器**：基于 Media3 ExoPlayer，直接解密读取保险箱视频，支持手势快进、亮度 / 音量调节、倍速、连播与续播。
- **内置小说阅读器**：TXT（UTF-8 / GBK 等编码识别、正则分章）与 EPUB（container / OPF / NCX 解析），支持目录、下一章、阅读设置、系统 TTS 与进度记忆。
- **内置漫画阅读器**：图片文件夹、ZIP/CBZ、CBR/RAR、7z；单页 / 双页 / 条漫、日漫右→左、整页 / 适应宽度、进度记忆与失败重试。
- **内置 PDF 阅读器**：竖向滚动、适应宽度、夜间模式与页码跳转。
- **媒体库**：普通与保险箱两套互相隔离的媒体库，支持分组、封面网格、最近记录（可折叠 / 清除）与阅读进度。
- **标准文件夹多地址**：长按标准目录可编辑并添加多个目标路径；常见文件类型在应用内直接打开，不弹系统选择框。

## 构建

环境要求：

- JDK 17
- Android SDK Platform 34、Build-Tools 34.0.0
- NDK 26.2.11394342、CMake 3.22.1

```bash
# Debug
./gradlew :app:assembleDebug

# Release（需要本地签名配置，见下）
./gradlew :app:assembleRelease
```

Release 签名配置：复制 `signing.properties.example` 为 `signing.properties` 并填写 keystore 路径、口令与 alias。`signing.properties`、`keystore/`、`local.properties`、`out/` 与构建产物均已加入 `.gitignore`，**不会也不应提交到仓库**。

## 下载

在 GitHub Releases 中下载已签名的 `FileManager-release.apk`（仓库不包含签名密钥）。

## 隐私与已知限制

- 保险箱密文、加密索引与媒体库均存放在应用私有目录；`library.json` 中保险箱条目的标题与阅读进度为明文（应用沙盒私有）。
- 暗码没有找回功能，忘记暗码后保险箱内容无法恢复；卸载应用或清除应用数据同样会永久丢失保险箱内容。
- 从保险箱打开的 ZIP/RAR/7z 漫画在阅读期间会在应用私有缓存目录生成临时副本，上锁或删除条目时会自动清理。
- 非 root 设备上无法访问 `/data` 等系统目录；「根目录」需要 root 权限。

## 文档

- [构建与测试记录](docs/build.md)
- [给接手 AI 的交接说明](AGENTS.md)
- 架构决策记录：[docs/adr](docs/adr)

## 许可证

基于 [zhanghai/MaterialFiles](https://github.com/zhanghai/MaterialFiles) v1.7.0，以 [GPL-3.0](LICENSE) 发布。

    Copyright (C) 2018 Hai Zhang
    Copyright (C) 2026 File Terminal contributors

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.

使用的主要开源组件：AndroidX / Jetpack Compose / Material 3、Media3 ExoPlayer、BouncyCastle（Argon2id）、[android-pdf-viewer](https://github.com/petretiandrea/android-pdf-viewer)（Apache-2.0）、junrar、Apache Commons Compress 等，版权归各自作者所有。
