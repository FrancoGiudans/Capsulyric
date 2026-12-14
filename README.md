# <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground.png" width="60" height="60" valign="middle"> Capsulyric

[![Latest Release](https://img.shields.io/github/v/release/FrancoGiudans/Capsulyric?include_prereleases&style=flat-square&label=Latest&color=orange)](https://github.com/FrancoGiudans/Capsulyric/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/FrancoGiudans/Capsulyric/total?style=flat-square&color=green)](https://github.com/FrancoGiudans/Capsulyric/releases)
[![License](https://img.shields.io/github/license/FrancoGiudans/Capsulyric?style=flat-square&color=blue)](LICENSE)

> **Provides status bar lyrics based on Live Update and Xiaomi Super Island.**

## About (项目介绍)

Capsulyric is an Android app that displays now-playing lyrics on the status bar, notification, and lock-screen area through **Live Update (Android 16+)** and/or **Xiaomi Super Island (HyperOS 3.0+)**. It gathers lyrics from media notifications, online services, and local `.lrc` files, with support for translations and romanization.

Capsulyric 是一款 Android 歌词应用，通过**实况通知（Android 16+）** 和/或 **小米超级岛（HyperOS 3.0+）** 在状态栏、通知栏与锁屏区域显示正在播放的歌词。支持从媒体通知、在线服务与本地 `.lrc` 文件获取歌词，并支持翻译与拼音歌词。

> [!NOTE]
> This project has enter the Long Term Slacking (LTS) phase. The core experience is now relatively stable. Future update frequency will be significantly reduced, and new feature development will proceed at a slower pace.\
> 本项目已进入长周期阶段（LTS，Long Term Slacking），当前阶段为Cyrene_LTS。基础体验已趋于稳定，更新频率将降低，功能开发也将相应放缓。

<details>
<summary><b>Table of Contents (目录)</b></summary>

- [About (项目介绍)](#about-项目介绍)
- [Features (功能特性)](#features-功能特性)
- [Screenshots (效果展示)](#screenshots-效果展示)
- [Modes & Requirements (模式与要求)](#modes--requirements-模式与要求)
- [Lyric Acquisition (歌词获取方式)](#lyric-acquisition-歌词获取方式)
- [FAQ (常见问题)](#faq-常见问题)
- [Privacy (隐私说明)](#privacy-隐私说明)
- [Project Structure (项目结构)](#project-structure-项目结构)
- [Build (构建)](#build-构建)
- [License (开源协议)](#license-开源协议)
- [Credits (致谢)](#credits-致谢)

</details>

## Features (功能特性)

- **Live Update (实况通知)** — System-level dynamic lyrics in the notification and lock-screen area. / 系统级实况通知，在通知栏与锁屏区域显示动态歌词。
- **Xiaomi Super Island (小米超级岛)** — Native island display on HyperOS 3.0+. / HyperOS 3.0+ 原生超级岛展示。
- **Multiple lyric sources (多歌词源)** — Media notifications, online lyrics, Superlyric, Lyric Getter, Lyricon, and local `.lrc`. / 通知栏、在线歌词、Superlyric、Lyric Getter、Lyricon 与本地 `.lrc` 多来源获取。
- **Translations & romanization (翻译与拼音歌词)** — Available with Online Lyrics enabled. / 开启在线歌词后支持翻译与拼音歌词。

---

## Screenshots (效果展示)

*(展示机型：Xiaomi 15 | 系统版本：HyperOS 3.0.300.7 Beta | 展示应用版本：Version.26.6.2.Stable_C488)*

### App UI (界面风格)
<p align="center">
  <b>Material Design</b> &nbsp;&nbsp;vs&nbsp;&nbsp; <b>MIUIX</b><br><br>
  <img src="screenshots/1.png" width="45%" />
  <img src="screenshots/miuix-1.png" width="45%" />
</p>

### Media Control (媒体控制弹窗)
<p align="center">
  <img src="screenshots/4.png" width="45%" />
  <img src="screenshots/miuix-4.png" width="45%" />
</p>

### Notification (通知形态)
<p align="center">
  <b>Live Update (实况通知)</b> &nbsp;&nbsp;vs&nbsp;&nbsp; <b>Xiaomi Super Island (小米超级岛)</b><br><br>
  <img src="screenshots/2.jpg" width="45%" />
  <img src="screenshots/miuix-2.jpg" width="45%" />
</p>

### Capsule (胶囊形态)
<p align="center">
  <img src="screenshots/3.png" width="45%" />
  <img src="screenshots/miuix-3.png" width="45%" />
</p>

---

## Modes & Requirements (模式与要求)

| Mode / 模式 | Requirements / 要求 | Supported Devices / 支持机型 |
| :--- | :--- | :--- |
| **Live Update (实况通知)** | Android 16+ <br> HyperOS 3.0.300+ | Xiaomi HyperOS (Verified) <br> ColorOS, OneUI, AOSP (Community) |
| **Xiaomi Super Island (小米超级岛)** | HyperOS 3.0 <br> & Android 15+ | HyperOS devices with <br> Root or Shizuku |

### 1. Live Update (实况通知)
- **How it works / 工作方式:** System-driven dynamic lyrics in the notification and lock-screen area. / 由系统实况通知机制驱动，在通知栏与锁屏区域显示动态歌词。
- **EN:** Generally supports **Android 16+**. For **HyperOS**, version **3.0.300+** is required.
- **CN:** 一般要求 **Android 16+**。针对小米设备，需要 **HyperOS 3.0.300+** 版本。

### 2. Xiaomi Super Island (小米超级岛)
- **How it works / 工作方式:** Lyrics rendered inside Xiaomi's island capsule. / 在小米超级岛胶囊内渲染歌词。
- **EN:** Requires **HyperOS 3.0** and **Android 15+**. System requires **Root access** or **Shizuku**.
- **CN:** 要求 **HyperOS 3.0** 与 **Android 15+**。系统需要 **Root 权限** 或 **Shizuku** 环境。

> [!NOTE]
> Systems below Android 16 or HyperOS 3.0 do not support native dynamic lyrics.
> 低于 Android 16 或 HyperOS 3.0 的系统不支持原生动态歌词。

---

## Lyric Acquisition (歌词获取方式)

| Method / 方式 | Description / 说明 |
| :--- | :--- |
| **Media Notification** | Detects lyrics from standard notifications. / 从标准通知栏提取。 |
| **Online Lyrics** | Fetches from online servers. Supports translations & romanization. / 从互联网服务器获取，支持翻译与拼音歌词。 |
| **Superlyric API** | High accuracy (Root/LSPosed required). / 准确度高（需 Root/LSPosed）。 |
| **Lyric Getter** | Supports Meizu & LSPatch (non-root). / 支持魅族状态栏歌词及免 Root 注入。 |
| **Lyricon API** | Requires Lyricon or standalone Lyricon Core Service (`core-service`) via Root/LSPosed (System UI scope). / 需通过 Root/LSPosed 启用词幕或官方独立 Lyricon 核心服务（`core-service`，作用域勾选系统界面）。 |
| **Local Lyric** | Based on local .lrc files with auto-matching. / 基于本地 .lrc 歌词文件，支持自动匹配。 |

---

## FAQ (常见问题)

<details>
<summary><b>Q1: How to add parser rules? (如何添加解析规则？)</b></summary>

> **EN:**
> 1. **Enable App Settings**: Ensure "Notification/Car Lyrics" is enabled in your music app.
> 2. **Add Rule**: Manually add or use "Recommend" in the Parser Rules page.
> 3. **Configure**: Select the correct "Separator" and "Order", then restart the music app.
>
> **CN:**
> 1. **开启应用设置**：确认音乐应用内已开启“通知栏歌词”或“车载蓝牙歌词”。
> 2. **添加解析规则**：在“解析规则”页面手动添加或使用“推荐”。
> 3. **配置逻辑**：选择对应的“分隔符”和“顺序”并重启音乐应用。
</details>

<details>
<summary><b>Q2: How to use Xiaomi Super Island? (如何使用小米超级岛？)</b></summary>

> **EN:**
> - **Rooted**: Recommended to use HyperCeiler to bypass the whitelist.
> - **Non-rooted**: Authorize Shizuku and enable "Bypass Xiaomi Super Island Whitelist". Note potential battery impact or message delay.
>
> **CN:**
> - **已 Root**：推荐使用 HyperCeiler 插件解除白名单限制。
> - **未 Root**：授权 Shizuku 并开启“绕过小米超级岛白名单”。注意可能导致耗电增加或消息延迟。
</details>

<details>
<summary><b>Q3: Why can't I see lyrics? (为什么看不到歌词？)</b></summary>

> **EN:**
> 1. **Permissions**: Check "Notification Access".
> 2. **System**: Requires **Android 16+** or **HyperOS 3.0.300+**. HyperOS below 3.0.300 cannot show native live notifications.
> 3. **App Settings**: Ensure lyrics settings are enabled in your music player.
>
> **CN:**
> 1. **检查权限**: 确保“通知使用权”已开启。
> 2. **版本要求**: 需 **Android 16+** 或 **HyperOS 3.0.300+**。低于 3.0.300 的 HyperOS 无法显示原生实况通知。
> 3. **App设置**: 确认音乐 App 的蓝牙/通知歌词开关已打开。
</details>

<details>
<summary><b>Q4: Cannot connect to service? (无法连接服务？)</b></summary>

> **EN:** Permission revoked by system. Please re-grant "Notification Access".
>
> **CN:** 系统回收了权限。请重新手动授予“通知使用权”。
</details>

<details>
<summary><b>Q5: How to backup/restore settings? (如何备份/恢复设置？)</b></summary>

> **EN:** Go to Settings → Backup & Restore. Supports granular category selection (Capsule, Notifications, Appearance, General, Parser Rules, Advanced, etc.) for export/import. Sensitive data such as Last.fm credentials can be included only through an optional password-encrypted backup entry.
>
> **CN:** 前往 设置 → 备份与恢复，支持按类别（胶囊、通知、外观、通用、解析规则、高级等）选择导出或导入。Last.fm 等敏感凭据只有在主动选择并设置备份口令后，才会写入加密备份项。
>
> **EN:** On-device listening history and album thumbnails are separate optional ZIP items, both unchecked by default. Import can merge or replace the selected data. Anyone with the exported ZIP can read the selected history and images.
>
> **CN:** 本机听歌记录与专辑缩略图是可独立选择的 ZIP 备份项，默认均不勾选。导入可合并或覆盖所选数据。持有导出 ZIP 的人可以读取所选的记录和图片。
</details>

<details>
<summary><b>Q6: How to submit feedback? (如何反馈问题？)</b></summary>

> **EN:** Please submit an issue at [GitHub Issues](https://github.com/FrancoGiudans/Capsulyric/issues/new?template=bug_report.yml) with logs from the **Log Console** (tap version/commit to open).
>
> **CN:** 请前往 [GitHub Issues](https://github.com/FrancoGiudans/Capsulyric/issues/new?template=bug_report.yml) 提交反馈，并附带通过点击版本号唤出的 **Log Console** 日志。
</details>

<details>
<summary><b>Q7: After hiding the app icon, how can I reopen Capsulyric? (隐藏桌面图标后如何重新打开应用？)</b></summary>

> **EN:** After hiding the launcher icon, you can still open Capsulyric via:
> 1. **Quick Settings Tile** — Pull down the notification shade and tap the Capsulyric tile.
> 2. **URL Scheme** — Type `capsulyric://settings` in any browser address bar, you can also click [there](capsulyric://settings).
> 3. **Manage Space** — Go to **System Settings → Apps → Capsulyric → Manage Space** to open the **Cache Management** page. Tap the top-left back button there to enter Capsulyric's **App Settings**; using the system Back button returns to System Settings. On some devices (e.g. HyperOS), this button may only appear after tapping "Clear Data".
>
> **CN:** 隐藏桌面图标后，仍可通过以下方式打开 Capsulyric：
> 1. **控制中心磁贴** — 下拉通知栏，点击 Capsulyric 磁贴。
> 2. **URL Scheme** — 在任意浏览器地址栏输入 `capsulyric://settings`，你也可以直接点击[这里](capsulyric://settings)快速进入。
> 3. **管理空间** — 前往 **系统设置 → 应用管理 → Capsulyric → 管理空间**进入**缓存管理**页面。点击页面左上角返回按钮可进入 Capsulyric 的**应用设置**；使用系统返回键则会回到系统设置。部分设备（如 HyperOS）上，该按钮需要点击"清除数据"后才能看到。
</details>

---

## Privacy (隐私说明)


**我们如何处理你的数据**

IslandLyrics 坚持**本地优先**原则，开发者不设任何用于收集用户个人数据的后台服务器。

* **实时播放与歌词展示**：授予“通知访问权限”后，应用仅在本地读取当前播放器的曲目信息、进度及部分协议（如车载歌词、SuperLyric、Lyric Getter、Lyricon）推送的歌词，用于通知、胶囊、超级岛、悬浮窗及锁屏展示。
* **播放器识别与适配**：读取系统已安装的可启动应用与媒体服务列表，仅用于让你选择目标播放器并保存对应的解析规则。
* **本机记录与缓存**：播放恢复状态、歌词缓存、设置搜索词及开启后的“本机收听记录”均保存在你的设备本地。
* **按需联网与第三方服务**：仅在你主动使用在线歌词匹配、登录 Apple Music 获取受限歌词、同步 Last.fm / ListenBrainz（**注意：同步至 ListenBrainz 的记录为公开数据**）或检查版本更新时，才会向对应服务发送必要信息。你也可以随时开启**完全离线模式**。
* **自主导出与清除**：你导出的日志或备份文件完全由你掌控；你随时可以在应用设置中清除本机记录、缓存或删除已保存的账号凭据。

使用即表示你已知悉上述说明。

**How we handle your data**

IslandLyrics takes a **local-first** approach. The developer does not run any backend servers that collect personal data from users.

* **Live playback and lyrics.** After you grant notification access, the app reads track details, playback position, and lyrics from supported sources such as car lyrics, SuperLyric, Lyric Getter, and Lyricon on your device. It uses this information for notifications, the capsule, Super Island, the floating window, and the lock screen.
* **Player detection and setup.** The app reads the list of installed launchable apps and media services so you can choose a player and save its parsing rules.
* **On-device history and caches.** Playback recovery state, cached lyrics, settings search terms, and on-device listening history (when enabled) are stored on your device.
* **Network access and third-party services.** The app sends the necessary information to the relevant services when you match lyrics online, sign in to Apple Music for restricted lyrics, or sync with Last.fm or ListenBrainz. **Listens synced to ListenBrainz are public.** The app also connects when it checks for updates automatically or when you check manually. You can turn on **Full Offline Mode** at any time.
* **Exporting and clearing your data.** You control any logs or backup files you export. In the app settings, you can clear your on-device history and caches or remove saved account credentials at any time.

By continuing to use the app, you acknowledge this notice.

Full privacy policy / 完整隐私说明: [PRIVACY.md](docs/PRIVACY.md)

---

## Project Structure (项目结构)

The Android app is organized by responsibility. Main package groups:
项目主体按职责拆分，主要包职责如下：

| Package / 包 | Responsibility / 职责 |
| :--- | :--- |
| `core/` | Shared platform utilities, settings, logging, cache, update, theme. / 通用平台能力、设置、日志、缓存、更新与主题。 |
| `lyrics/` | Lyric sources, online fetching, parsing, scoring, local lyrics, cache, export. / 歌词来源、在线获取、解析、评分、本地歌词、缓存与导出。 |
| `runtime/` | Foreground services, media-session monitoring, notification control. / 前台服务、媒体会话监听与通知控制。 |
| `feature/` | Screen-level features: settings, parser rules, diagnostics, OOBE. / 设置、解析规则、诊断、缓存管理与首次引导等页面级功能。 |
| `ui/` | Reusable UI, Material/Miuix themes, overlay renderers, capsule, Super Island. / 可复用 UI、Material/Miuix 主题、悬浮层、胶囊与超级岛。 |
| `integration/` | Privileged/external API bridges (Shizuku, system-level). / Shizuku 等特权/外部 API 与系统级集成。 |
| `rules/` | Parser-rule models, matching helpers, rule management. / 解析规则模型、匹配辅助与规则管理。 |

Build configuration is split between `app/build.gradle` and reusable scripts under `gradle/scripts/`, keeping versioning, signing, and Android app options separate. / 构建配置由 `app/build.gradle` 与 `gradle/scripts/` 下的脚本共同维护，用于拆分版本号、签名和 Android 应用配置。

For package boundaries and runtime data flow, see [Architecture](docs/ARCHITECTURE.md). / 更详细的包边界与运行时数据流见 [Architecture](docs/ARCHITECTURE.md)。

When working on Miuix UI, start with the [Miuix UI skill](.agents/skills/miuix-ui/SKILL.md). Follow the [reference setup](.agents/skills/miuix-ui/references/source-lookup.md#prepare-local-reference-sources) to prepare the upstream version needed in a fresh clone. / 维护 Miuix UI 时先阅读技能说明，新工作区可按参考源码指南准备当前任务所需的上游版本。

---

## Build (构建)

**Prerequisites / 环境要求:**
- **JDK 27** (e.g., Temurin 27) — required to compile Java 27 bytecode. / 需要 JDK 27（如 Temurin 27）以编译 Java 27 字节码。
- **Android SDK Platform 37** (API 37) — install via Android Studio SDK Manager. / 通过 Android Studio SDK Manager 安装 API 37 平台。

Lint uses ASM 9.11.1 through the root build script's `androidLintTool` dependency constraints to support JVM 27 bytecode analysis. / Lint 通过根构建脚本中 `androidLintTool` 的依赖约束使用 ASM 9.11.1，以支持 JVM 27 字节码分析。

```bash
git clone https://github.com/FrancoGiudans/Capsulyric.git
cd Capsulyric
./gradlew assembleDebug
```

---

## License (开源协议)

Licensed under [GPL-3.0](LICENSE). / 基于 [GPL-3.0](LICENSE) 开源协议。

Third-party license texts are collected in [LICENSES/](LICENSES/); the full inventory of third-party components (source-tree embeddings and direct Gradle dependencies) is documented in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). / 第三方许可证全文见 [LICENSES/](LICENSES/)；完整第三方组件清单（源码嵌入与直接依赖）见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

---

## Credits (致谢)

- [HChenX/SuperLyric](https://github.com/HChenX/SuperLyric) (GPL-3.0)
- [HChenX/SuperLyricAPI](https://github.com/HChenX/SuperLyricApi) (LGPL-2.1)
- [xiaowine/Lyric Getter API](https://github.com/xiaowine/Lyric-Getter-Api) (LGPL-2.1)
- [wxxsfxyzm/InstallerX Revive](https://github.com/wxxsfxyzm/InstallerX-Revived) (GPL-3.0)
- [WXRIW/Lyricify-Lyrics-Helper](https://github.com/WXRIW/Lyricify-Lyrics-Helper) (Apache-2.0)
- [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix) (Apache-2.0)
  - The self-wrapped controls under `app/src/main/java/com/example/islandlyrics/ui/miuix/` and `ui/material/` (e.g. `MiuixBlurDialog`, `MiuixBlurBottomSheet`, `BlurOverlayDropdownPreference`, `MaterialBlur*`) are modified from or built on miuix components (`OverlayDialog`, `OverlayBottomSheet`, `OverlayDropdownPreference`, `TopAppBar`/`Scaffold`, `MiuixPopupUtils`) and `miuix-blur`. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). 
  - 自封装控件（如 `MiuixBlurDialog`、`MiuixBlurBottomSheet`、`BlurOverlayDropdownPreference`、`MaterialBlur*`）修改自或基于 miuix 组件与 `miuix-blur`，详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
  - Capsulyric uses `miuix-blur` for Frosted glass, `miuix-glass` for Soft glass, and `miuix-material` for glass styles and edge highlights.
  - Capsulyric 使用 `miuix-blur` 实现磨砂玻璃，使用 `miuix-glass` 实现柔光玻璃。玻璃样式和边缘高光由 `miuix-material` 提供。
- [limczhh/miuix-skill](https://github.com/limczhh/miuix-skill) (MIT)
  - Reference for the structure and UI design guidelines of our Miuix skill. / 本项目 Miuix 技能的组织方式与 UI 设计规范参考了该项目。
- [xzakota/HyperNotification](https://github.com/xzakota/HyperNotification) (Apache-2.0)
- Ported/adapted source embeddings (Lyricify-Lyrics-Helper online lyric providers, InstallerX Revived Shizuku helpers, AOSP hidden API stubs) and the full direct-dependency list are documented in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
- 移植/改编的第三方源码（Lyricify-Lyrics-Helper 在线歌词提供方、InstallerX Revived Shizuku 辅助、AOSP hidden API stub）及完整直接依赖清单均记录于 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
