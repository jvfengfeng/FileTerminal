# File Terminal (文件终端)

[简体中文](README_zh-CN.md)

> This project is a modified fork of [zhanghai/MaterialFiles](https://github.com/zhanghai/MaterialFiles) **v1.7.0**, released under the **GPL-3.0** license.
> Original work © Hai Zhang and contributors; modifications in this fork are also licensed under GPL-3.0. See [LICENSE](LICENSE).

A **fully offline** Android local file manager with a privacy vault: built on Material Files' mature file management, with all network storage and analytics removed, plus a move-in encrypted vault, built-in readers and a media library.

## Features

- **Zero network access**: no `INTERNET` / `ACCESS_NETWORK_STATE` permissions; FTP / SFTP / SMB / WebDAV entries and Firebase analytics are removed.
- **Move-in encrypted vault**
  - Files are encrypted and moved from public storage into the app-private vault (originals are deleted);
  - Argon2id (64 MiB, 3 iterations) key derivation + per-file random DEK + AES-256-GCM chunked encryption (1 MiB chunks), encrypted file-name index;
  - Open it by typing the passcode in the search box; auto-locks 60 seconds after leaving; screenshots are blocked (`FLAG_SECURE`);
  - Import / export, create folders, rename, move to folder, delete, add to media library, text / image preview.
- **Built-in video player**: Media3 ExoPlayer reading vault videos through decryption; gesture seeking, brightness / volume, playback speed, continuous playback and resume.
- **Built-in novel reader**: TXT (encoding detection, chapter splitting) and EPUB (container / OPF / NCX), table of contents, reading settings, system TTS and progress.
- **Built-in manga reader**: image folders, ZIP/CBZ, CBR/RAR and 7z; single / double page / webtoon modes, RTL, fit page / fit width, progress and retry.
- **Built-in PDF reader**: vertical scrolling, fit width, night mode and page jumping.
- **Media library**: separate local and vault libraries with groups, cover grid, collapsible / clearable recents and reading progress.
- **Multiple paths per standard directory**; common file types open directly in built-in viewers.

## Build

Requirements: JDK 17, Android SDK Platform 34, Build-Tools 34.0.0, NDK 26.2.11394342, CMake 3.22.1.

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease   # requires local signing config
```

For release signing, copy `signing.properties.example` to `signing.properties` and fill in your keystore path, passwords and alias. `signing.properties`, `keystore/`, `local.properties`, `out/` and build outputs are git-ignored and must never be committed.

## Download

Grab the signed `FileManager-release.apk` from GitHub Releases. Signing keys are not part of this repository.

## Privacy notes & limitations

- Vault ciphertext, the encrypted index and the media library live in app-private storage; titles and reading progress of vault items in `library.json` are stored in plaintext inside the app sandbox.
- The passcode cannot be recovered. Forgetting it, uninstalling the app or clearing app data permanently loses the vault contents.
- ZIP/RAR/7z manga opened from the vault are temporarily extracted into the app-private cache while reading; the cache is cleared on lock or when the node is deleted.
- System directories such as `/data` require root.

## Documentation

- [Build & test notes (Chinese)](docs/build.md)
- [Handoff notes for AI agents (Chinese)](AGENTS.md)
- Architecture decision records: [docs/adr](docs/adr)

## License

Based on [zhanghai/MaterialFiles](https://github.com/zhanghai/MaterialFiles) v1.7.0, licensed under [GPL-3.0](LICENSE).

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

Main open-source components: AndroidX / Jetpack Compose / Material 3, Media3 ExoPlayer, BouncyCastle (Argon2id), [android-pdf-viewer](https://github.com/petretiandrea/android-pdf-viewer) (Apache-2.0), junrar, Apache Commons Compress, and others. All rights belong to their respective authors.
