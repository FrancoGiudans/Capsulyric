# Privacy Policy / 隐私政策 / 隱私權政策 / プライバシーポリシー

**Language / 语言 / 語言 / 言語**：[English](#english) · [简体中文](#简体中文) · [繁體中文](#繁體中文) · [日本語](#日本語)

---

## English

### Capsulyric Privacy Policy

**Last Updated: December 2026**

Capsulyric respects and protects your privacy. This application follows a **local-first** architecture—the developer does not operate any remote servers to collect, store, or analyze your personal listening habits. This policy explains in detail how Capsulyric reads, stores, transmits, and exports your data during operation.

#### 1. Data Read and Stored Locally

##### 1.1 Real-Time Playback, Lyrics, and Media Controls
* **Data Processed**: Once you grant the system "Notification Access" permission, the app reads the active media player's package name, song title, artist, album, cover art, duration, playback progress, and player-provided media ID or URI via Android `MediaSession`. Depending on your configuration, the app also receives lyrics, translations, or transliterations from car lyrics protocols, SuperLyric, Lyric Getter, or Lyricon.
* **Purpose**: To display lyrics and playback information in real time across system notifications, capsules, Super Island, floating windows, and the lock screen (depending on your system and app settings).

##### 1.2 Player Recognition and Device Adaptation
* **Data Processed**: Player recognition and device adaptation onboarding query launchable apps and media services visible to the app as permitted by the system, reading their names, package names, and icons for your selection, and saving parsing rules for selected players locally. When "New Player Alert" is enabled, the app also remembers alerted or ignored package names locally.
* **Device Parameters**: For compatibility checks, diagnostics, and UI calibration, the app reads your Android version, ROM information, device model, and screen parameters.

##### 1.3 Playback Recovery, Lyric Cache, and Settings History
* **Playback Recovery State**: Even when local listening history is disabled, the app stores parsing states for up to the 5 most recent players locally (including package name, song title, artist, duration, and write timestamp). When system memory reclamation is triggered on supported devices, the app may also write current lyrics, translations, playback progress, and track metadata locally for recovery.
* **Cache and Search History**: Using online lyrics stores a local cache of lyrics and track identifiers; using in-app settings search saves search terms locally.

##### 1.4 Local Listening History and Profile
* **Records Stored**: Only after you manually enable local listening history and allow specific players will the app save tracks, playback timestamps, actual listening duration, player package names, and available track identifiers in a local database to generate local footprints, charts, and statistics.
* **Local Profile**: Depending on your usage and settings, the app may also store album thumbnails, a user-set nickname, a cropped avatar image, and custom track or artist merge rules and aliases locally.

##### 1.5 User-Selected Files and Directories
* **Local File Access**: Only after you actively select or authorize them does the app read corresponding lyric directories, lyric files, custom fonts, avatar images, and imported files; system permissions for certain directories or files are persisted for future use. You may also authorize the app to write fetched lyrics to a selected directory.
* **Third-Party Data Import**: You can choose to import Apple Music privacy-exported playback history and library matching data, Lyricify lyric databases, Lyrimuse lyrics, and optional Last.fm credentials.

##### 1.6 Shizuku Permission and System Service Control (Optional)
* **Trigger and Interaction**: Executed only after you manually enable the corresponding feature and grant Shizuku permission. Capsulyric queries the app UID of the Xiaomi system service (XMSF) locally and passes that UID along with the network toggle state via the local Shizuku service to temporarily restrict its network access and attempt restoration according to your chosen mode. All operations occur strictly locally on your device without any network upload.
* **Storage and Impact Notice**: The app saves your selected recovery mode locally, and local diagnostic logs may also record the XMSF UID, operation results, and error messages. While XMSF network access is restricted, push notifications relying on that service may be delayed.

#### 2. Network Features and Third-Party Service Interactions

Network connections to third-party servers are initiated only when you actively use the following features (and have not enabled "Full Offline Mode"):

##### 2.1 Online Lyrics and Manual Matching
* **Data Transmitted**: During automatic matching or manual lyric searches, the app sends the song title, artist, or search query to your active lyric sources; depending on service requirements, this may also include album name, duration, or track ID. When smart matching and fallback are enabled, multiple lyric services may be queried sequentially. External cover art services may also be queried when displaying album covers.

##### 2.2 Apple Music Lyrics Login
* **Handling**: When you sign in to your Apple account via the in-app WebView, the app processes Apple login cookies, extracts the account token (`media-user-token`), and stores it encrypted locally. The token is sent to Apple servers only when querying account-restricted lyrics or verifying your account region. Importing Apple Music listening history only reads local export files you select and involves no account network requests.

##### 2.3 Last.fm and ListenBrainz Sync
* **Credentials and Sync**: When linking an account, the app verifies your credentials with the respective platform and stores them encrypted locally. Once sync is enabled, the app sends Now Playing status and listening records (including song, artist, album, duration, and applicable playback timestamp) to the selected platform. External cover services may also be queried when displaying covers.
* **ListenBrainz Two-Way Sync and Public Visibility Notice**: For ListenBrainz, the app can also read your account history, charts, and footprints, cache results locally per account, maintain a pending upload queue, and batch-upload local history or import cloud history locally upon your action. **Please note: Listening records uploaded to ListenBrainz become publicly visible under that platform's rules.**

##### 2.4 Version Updates, Community Content, and Remote Images
* **Network Activity**: After completing initial onboarding, if "Full Offline Mode" is not enabled, the app checks for updates from GitHub or Gitee automatically by default. Manually checking for updates, opening the community page, or loading remote images in update announcements also triggers network requests. Those servers receive standard request metadata such as your source IP address.

#### 3. Data Export, Sharing, and System Backup

##### 3.1 Diagnostics, Logs, and Log Export
* **Log Contents**: Depending on the build type and log level, local diagnostic logs may contain song titles, artists, player package names, and internal processing details (as well as XMSF UID, operation results, and error messages if Shizuku adaptation is enabled).
* **Export Scope and Destination**: When you manually export logs, the generated ZIP archive also includes your device model, Android and ROM versions, system build fingerprint, and all key-value pairs from the app's main settings. You can save the exported ZIP to your Downloads directory or share it with a chosen app via the system share sheet.

##### 3.2 Copying and Sharing Lyrics
* You can copy selected lyrics to the system clipboard or generate a lyric image to share via the system share sheet. What the recipient receives depends on your chosen share style and target app.

##### 3.3 In-App Backup and OOBE Restore
* **Backup Contents**: Manually exported backup ZIPs may contain app settings, player rules, lyric cache, local listening history, and cover art. Only when you explicitly check the option and set a backup password will the app encrypt and include Last.fm, ListenBrainz, and Apple Music credentials in the ZIP.
* **Security and Onboarding Notice**: Unencrypted general listening data can be read by anyone in possession of the ZIP file—please store your backups securely. On the welcome screen of the initial onboarding (OOBE), you can directly select, preview, and restore an existing backup (this entry appears prior to the privacy notice on the permissions screen).

##### 3.4 Android System Backup and Device Migration
* Project configuration allows Android to back up or migrate eligible data according to system settings. Current backup rules exclude the three types of third-party account credentials and standalone local listening settings, and the listening history database is stored in a directory excluded from system backup. However, general app settings, player parsing states, lyric cache, and persistent logs are not excluded by current rules and may leave your original device if you enable system cloud backup or use device transfer tools.

#### 4. Your Data Controls and Deletion

* **Offline Operation**: You can enable "Full Offline Mode" in app settings at any time to prevent automatic update checks and other online requests.
* **Data Clearing and Unbinding**: You can clear lyric cache, search history, diagnostic logs, or all local listening history inside the app at any time, and unbind Last.fm, ListenBrainz, or Apple Music at any time to delete locally encrypted credentials.
* **System Permissions and Uninstallation**: You can revoke Notification Access, storage directory permissions, or Shizuku authorization in system settings at any time; uninstalling Capsulyric deletes all local data stored in the app's private directory.

#### 5. Policy Updates and Contact

When feature updates change how data is handled, we will update this privacy policy accordingly and revise the "Last Updated" date. If you have any questions or feedback regarding this policy, you can reach the developer via:

* **GitHub Repository**: [https://github.com/FrancoGiudans/Capsulyric](https://github.com/FrancoGiudans/Capsulyric)

[Back to Top](#privacy-policy--隐私政策--隱私權政策--プライバシーポリシー)

---

## 简体中文

### Capsulyric 隐私政策

**更新日期：2026 年 12 月**

Capsulyric 尊重并保护你的隐私。本应用采用**本地优先**架构，开发者不运营任何用于收集、存储或分析个人收听习惯的远端服务器。本政策旨在详细说明 Capsulyric 在运行过程中如何读取、保存、传输及导出你的数据。

#### 1. 本机读取与保存的数据

##### 1.1 实时播放、歌词与媒体控制
* **处理内容**：在你授予系统“通知访问权限”后，应用通过 Android 媒体会话（MediaSession）读取当前活跃播放器的包名、歌曲名、歌手、专辑、封面、时长、播放进度，以及播放器提供的媒体 ID 或 URI。按你的配置规则，应用还会从车载歌词协议、SuperLyric、Lyric Getter 或 Lyricon 接收歌词、译文或音译。
* **使用目的**：在系统通知、胶囊、超级岛、悬浮窗及锁屏界面（取决于你的系统与本应用设置）实时呈现歌词与播放信息。

##### 1.2 播放器识别与设备适配
* **处理内容**：播放器识别与设备适配引导会查询系统允许应用看到的可启动应用和媒体服务，读取名称、包名及图标供你选择，并在本机保存选中播放器的解析规则。启用“新播放器提醒”后，应用还会在本机记住已提醒或已忽略的应用包名。
* **设备参数读取**：在进行兼容性判断、诊断和界面校准时，应用会读取设备的 Android 版本、ROM 信息、设备型号及屏幕参数。

##### 1.3 播放恢复、歌词缓存与设置历史
* **播放恢复状态**：即使未开启本机收听记录，应用也会在本机保存最近最多 5 个播放器的解析状态（包括包名、曲名、歌手、时长和写入时间）。在支持的设备触发系统内存回收时，应用还可能在本机写入当前歌词、译文、播放进度及曲目信息供恢复使用。
* **缓存与搜索历史**：使用在线歌词功能会在本机保存歌词与曲目标识缓存；使用设置内搜索功能会在本机保存历史搜索词。

##### 1.4 本机收听记录与个人资料
* **记录内容**：仅在你手动开启本机收听记录并允许对应播放器后，应用才会在本机数据库保存曲目、播放时间、实际收听时长、播放器包名及可用的曲目标识，用于生成本地足迹、排行和统计。
* **本地资料**：根据你的使用与设置，应用还可能在本机保存专辑缩略图、用户设置的昵称、裁剪后的头像图片，以及自定义的曲目或艺人合并规则与别名。

##### 1.5 用户选中的文件与目录
* **本地文件读写**：应用仅在你主动选择或授权后，读取对应的歌词目录、歌词文件、自定义字体、头像图片和导入文件；部分目录或文件的系统授权会持久化保留供下次使用。你也可以授权应用将获取的歌词写入选定目录。
* **第三方数据导入**：你可以主动选择导入 Apple Music 隐私导出的播放记录及匹配用的曲库资料、Lyricify 歌词数据库、Lyrimuse 歌词，以及可选的 Last.fm 凭据。

##### 1.6 Shizuku 权限与系统服务控制（可选功能）
* **触发与交互**：仅在你主动启用对应功能并授予 Shizuku 权限后执行。Capsulyric 会在本机查询小米系统服务（XMSF）的应用 UID，并通过本机 Shizuku 服务传递该 UID 和联网开关状态，用于临时限制其联网，再按你所选的模式尝试恢复。上述操作仅在设备本地完成，不涉及网络上传。
* **存储与影响提示**：应用会在本机保存你所选的恢复模式，本机诊断日志中也可能记录该 XMSF UID、操作结果和错误信息。在限制 XMSF 联网期间，依赖该服务的系统或应用消息推送可能会出现延迟。

#### 2. 联网功能与第三方服务交互

仅当你主动使用以下功能（且未开启“完全离线模式”）时，应用才会向对应第三方服务器发起网络连接：

##### 2.1 在线歌词与手动匹配
* **传输内容**：自动匹配或手动查找歌词时，应用会向你实际启用的歌词源发送曲名、歌手或搜索词；视具体服务要求，还可能包含专辑名、时长或曲目 ID。开启智能匹配和回退机制时，可能会依次查询多个歌词服务。展示封面时，部分情况下也可能请求外部封面服务。

##### 2.2 Apple Music 歌词登录
* **处理方式**：你在应用内网页（WebView）登录 Apple 账号时，应用会处理 Apple 登录 Cookie，并从中提取账号令牌（`media-user-token`）加密保存在本机。仅在查询受账号限制的歌词或验证账号地区时，应用才会将该令牌发送给 Apple 服务器。导入 Apple Music 收听历史仅读取你选中的本地导出文件，不涉及账号联网。

##### 2.3 Last.fm 与 ListenBrainz 同步
* **凭据与同步**：绑定账号时，应用会向对应平台验证凭据并在本机加密保存。启用对应同步后，应用会向所选平台发送正在播放信息和收听记录，包括歌曲、艺人、专辑、时长及适用的播放时间。展示封面时，还可能请求外部封面服务。
* **ListenBrainz 双向交互与公开性提示**：针对 ListenBrainz，应用还可以读取你的账号历史、排行和足迹，按账号在本地缓存结果、保留待上传队列，并在你主动操作后将本机历史批量上传，或把云端历史导回本机。**请注意：上传到 ListenBrainz 的收听记录会遵循该平台规则对外公开。**

##### 2.4 版本更新、社区内容与远程图片
* **网络交互**：完成初次引导后，在未启用“完全离线模式”时，应用默认会自动向 GitHub 或 Gitee 检查版本更新；你手动检查更新、打开社区页或加载更新公告中的远程图片时也会产生联网请求。上述相关服务器会收到你的连接来源 IP 等常规网络请求信息。

#### 3. 数据导出、分享与系统备份

##### 3.1 诊断、日志与日志导出
* **日志内容**：取决于构建类型和日志级别，本机诊断日志中可能包含曲名、歌手、播放器包名及内部处理细节（若启用了 Shizuku 适配功能，也可能包含 XMSF UID、操作结果与错误信息）。
* **导出范围与去向**：当你主动导出日志时，生成的 ZIP 压缩包还会附上设备型号、Android 和 ROM 版本、系统构建指纹，以及应用主设置中的全部键值。导出的 ZIP 文件可由你保存到系统“下载”目录，或通过系统分享交给选定的应用。

##### 3.2 复制和分享歌词
* 你可以将选中的歌词写入系统剪贴板，或生成歌词图片交给系统分享。接收方获取的内容随你选择的分享样式和目标应用而定。

##### 3.3 应用内备份与 OOBE 恢复
* **备份内容**：你主动导出的备份 ZIP 可包含应用设置、播放器规则、歌词缓存、本机收听历史及封面。仅当你显式勾选并设置备份密码后，应用才会使用该密码加密导出 Last.fm、ListenBrainz 和 Apple Music 凭据。
* **安全与引导提示**：未加密的普通收听数据可被任何持有该 ZIP 文件的人读取，请妥善保管备份文件。在首次启动引导（OOBE）的欢迎页中，你可以直接选择、预览并恢复已有备份（该入口早于权限页上的隐私声明）。

##### 3.4 Android 系统备份与换机迁移
* 项目配置允许 Android 按系统设置备份或迁移符合条件的数据。当前备份规则已排除上述三类第三方账号凭据和独立的本机收听设置，收听历史数据库等也存放在系统不备份的目录中。但应用普通设置、播放器解析状态、歌词缓存和持久日志未被当前规则排除，若你开启了系统云备份或使用换机迁移功能，这些数据可能会随系统机制离开原设备。

#### 4. 你的数据控制权与清除方式

* **离线运行**：你随时可以在应用设置中开启“完全离线模式”，阻止应用发起自动更新检查及其他在线请求。
* **数据清理与解绑**：你随时可以在应用内清除歌词缓存、搜索历史、诊断日志或全部本机收听记录，也可以随时解除 Last.fm、ListenBrainz 或 Apple Music 的绑定以删除本地加密凭据。
* **系统权限与卸载**：你可以在系统设置中随时撤销通知访问权限、存储目录授权或 Shizuku 授权；卸载 Capsulyric 将删除应用私有目录内的全部本地数据。

#### 5. 政策更新与联系我们

当应用功能更新导致数据处理方式发生变化时，我们会同步更新本隐私政策并标注最新更新日期。如果你对本政策有任何疑问或建议，可通过以下方式联系开发者：

* **GitHub 仓库**：[https://github.com/FrancoGiudans/Capsulyric](https://github.com/FrancoGiudans/Capsulyric)

[返回顶部](#privacy-policy--隐私政策--隱私權政策--プライバシーポリシー)

---

## 繁體中文

### Capsulyric 隱私權政策

**更新日期：2026 年 12 月**

Capsulyric 尊重並保護你的隱私。本應用程式採用**本機優先**架構，開發者不營運任何用於收集、儲存或分析個人收聽習慣的遠端伺服器。本政策旨在詳細說明 Capsulyric 在運作過程中如何讀取、儲存、傳輸及匯出你的資料。

#### 1. 本機讀取與儲存的資料

##### 1.1 即時播放、歌詞與媒體控制
* **處理內容**：在你授予系統「通知存取權」後，應用程式透過 Android 媒體工作階段（MediaSession）讀取目前活躍播放器的套件名稱、歌曲名稱、歌手、專輯、封面、時長、播放進度，以及播放器提供的媒體 ID 或 URI。依你的設定規則，應用程式還會從車載歌詞協定、SuperLyric、Lyric Getter 或 Lyricon 接收歌詞、譯文或音譯。
* **使用目的**：在系統通知、膠囊、超級島、懸浮視窗及鎖定畫面（取決於你的系統與本應用程式設定）即時呈現歌詞與播放資訊。

##### 1.2 播放器識別與裝置適配
* **處理內容**：播放器識別與裝置適配引導會查詢系統允許應用程式看到的可啟動應用程式和媒體服務，讀取名稱、套件名稱及圖示供你選擇，並在本機儲存所選播放器的解析規則。啟用「新播放器提醒」後，應用程式還會在本機記住已提醒或已忽略的應用程式套件名稱。
* **裝置參數讀取**：在進行相容性判斷、診斷和介面校準時，應用程式會讀取裝置的 Android 版本、ROM 資訊、裝置型號及螢幕參數。

##### 1.3 播放恢復、歌詞快取與設定歷史
* **播放恢復狀態**：即使未開啟本機收聽記錄，應用程式也會在本機儲存最近最多 5 個播放器的解析狀態（包含套件名稱、曲名、歌手、時長和寫入時間）。在支援的裝置觸發系統記憶體回收時，應用程式還可能在本機寫入目前歌詞、譯文、播放進度及曲目資訊供恢復使用。
* **快取與搜尋歷史**：使用線上歌詞功能會在本機儲存歌詞與曲目標識快取；使用設定內搜尋功能會在本機儲存歷史搜尋詞。

##### 1.4 本機收聽記錄與個人資料
* **記錄內容**：僅在你手動開啟本機收聽記錄並允許對應播放器後，應用程式才會在本機資料庫儲存曲目、播放時間、實際收聽時長、播放器套件名稱及可用的曲目標識，用於產生本機足跡、排行和統計。
* **本機資料**：根據你的使用與設定，應用程式還可能在本機儲存專輯縮圖、使用者設定的暱稱、裁剪後的頭像圖片，以及自訂的曲目或藝人合併規則與別名。

##### 1.5 使用者選取的檔案與目錄
* **本機檔案讀寫**：應用程式僅在你主動選取或授權後，讀取對應的歌詞目錄、歌詞檔案、自訂字型、頭像圖片和匯入檔案；部分目錄或檔案的系統授權會持久化保留供下次使用。你也可以授權應用程式將取得的歌詞寫入指定目錄。
* **第三方資料匯入**：你可以主動選擇匯入 Apple Music 隱私匯出的播放記錄及比對用的曲庫資料、Lyricify 歌詞資料庫、Lyrimuse 歌詞，以及可選的 Last.fm 憑據。

##### 1.6 Shizuku 權限與系統服務控制（可選功能）
* **觸發與互動**：僅在你主動啟用對應功能並授予 Shizuku 權限後執行。Capsulyric 會在本機查詢小米系統服務（XMSF）的應用程式 UID，並透過本機 Shizuku 服務傳遞該 UID 和連網開關狀態，用於暫時限制其連網，再依你所選的模式嘗試恢復。上述操作僅在裝置本機完成，不涉及網路上傳。
* **儲存與影響提示**：應用程式會在本機儲存你所選的恢復模式，本機診斷日誌中也可能記錄該 XMSF UID、操作結果和錯誤訊息。在限制 XMSF 連網期間，依賴該服務的系統或應用程式訊息推播可能會出現延遲。

#### 2. 連網功能與第三方服務互動

僅當你主動使用以下功能（且未開啟「完全離線模式」）時，應用程式才會向對應第三方伺服器發起網路連線：

##### 2.1 線上歌詞與手動比對
* **傳輸內容**：自動比對或手動搜尋歌詞時，應用程式會向你實際啟用的歌詞來源傳送曲名、歌手或搜尋詞；視具體服務要求，還可能包含專輯名稱、時長或曲目 ID。開啟智慧比對和備援機制時，可能會依序查詢多個歌詞服務。顯示封面時，部分情況下也可能請求外部封面服務。

##### 2.2 Apple Music 歌詞登入
* **處理方式**：你在應用程式內網頁（WebView）登入 Apple 帳號時，應用程式會處理 Apple 登入 Cookie，並從中提取帳號權杖（`media-user-token`）加密儲存在本機。僅在查詢受帳號限制的歌詞或驗證帳號地區時，應用程式才會將該權杖傳送給 Apple 伺服器。匯入 Apple Music 收聽歷史僅讀取你選取的本機匯出檔案，不涉及帳號連網。

##### 2.3 Last.fm 與 ListenBrainz 同步
* **憑據與同步**：綁定帳號時，應用程式會向對應平台驗證憑據並在本機加密儲存。啟用對應同步後，應用程式會向所選平台傳送正在播放資訊和收聽記錄，包含歌曲、藝人、專輯、時長及適用的播放時間。顯示封面時，還可能請求外部封面服務。
* **ListenBrainz 雙向互動與公開性提示**：針對 ListenBrainz，應用程式還可以讀取你的帳號歷史、排行和足跡，依帳號在本機快取結果、保留待上傳佇列，並在你主動操作後將本機歷史批次上傳，或把雲端歷史匯回本機。**請注意：上傳到 ListenBrainz 的收聽記錄會遵循該平台規則對外公開。**

##### 2.4 版本更新、社群內容與遠端圖片
* **網路互動**：完成初次引導後，在未啟用「完全離線模式」時，應用程式預設會自動向 GitHub 或 Gitee 檢查版本更新；你手動檢查更新、開啟社群頁面或載入更新公告中的遠端圖片時也會產生連網請求。上述相關伺服器會收到你的連線來源 IP 等常規網路請求資訊。

#### 3. 資料匯出、分享與系統備份

##### 3.1 診斷、日誌與日誌匯出
* **日誌內容**：取決於建置類型和日誌層級，本機診斷日誌中可能包含曲名、歌手、播放器套件名稱及內部處理細節（若啟用了 Shizuku 適配功能，也可能包含 XMSF UID、操作結果與錯誤訊息）。
* **匯出範圍與去向**：當你主動匯出日誌時，產生的 ZIP 壓縮檔還會附上裝置型號、Android 和 ROM 版本、系統建置指紋，以及應用程式主設定中的全部鍵值。匯出的 ZIP 檔案可由你儲存到系統「下載」目錄，或透過系統分享交給選定的應用程式。

##### 3.2 複製和分享歌詞
* 你可以將選取的歌詞寫入系統剪貼簿，或產生歌詞圖片交給系統分享。接收方取得的內容隨你選擇的分享樣式和目標應用程式而定。

##### 3.3 應用程式內備份與 OOBE 恢復
* **備份內容**：你主動匯出的備份 ZIP 可包含應用程式設定、播放器規則、歌詞快取、本機收聽歷史及封面。僅當你明確勾選並設定備份密碼後，應用程式才會使用該密碼加密匯出 Last.fm、ListenBrainz 和 Apple Music 憑據。
* **安全與引導提示**：未加密的一般收聽資料可被任何持有該 ZIP 檔案的人讀取，請妥善保管備份檔案。在首次啟動引導（OOBE）的歡迎頁面中，你可以直接選取、預覽並恢復已有備份（該入口早於權限頁面上的隱私聲明）。

##### 3.4 Android 系統備份與換機遷移
* 專案設定允許 Android 依系統設定備份或遷移符合條件的資料。目前備份規則已排除上述三類第三方帳號憑據和獨立的本機收聽設定，收聽歷史資料庫等也存放在系統不備份的目錄中。但應用程式一般設定、播放器解析狀態、歌詞快取和持久日誌未被目前規則排除，若你開啟了系統雲端備份或使用換機遷移功能，這些資料可能會隨系統機制離開原裝置。

#### 4. 你的資料控制權與清除方式

* **離線運作**：你隨時可以在應用程式設定中開啟「完全離線模式」，阻止應用程式發起自動更新檢查及其他線上請求。
* **資料清理與解除綁定**：你隨時可以在應用程式內清除歌詞快取、搜尋歷史、診斷日誌或全部本機收聽記錄，也可以隨時解除 Last.fm、ListenBrainz 或 Apple Music 的綁定以刪除本機加密憑據。
* **系統權限與解除安裝**：你可以在系統設定中隨時撤銷通知存取權、儲存目錄授權或 Shizuku 授權；解除安裝 Capsulyric 將刪除應用程式私有目錄內的全部本機資料。

#### 5. 政策更新與聯絡我們

當應用程式功能更新導致資料處理方式發生變化時，我們會同步更新本隱私權政策並標註最新更新日期。如果你對本政策有任何疑問或建議，可透過以下方式聯絡開發者：

* **GitHub 儲存庫**：[https://github.com/FrancoGiudans/Capsulyric](https://github.com/FrancoGiudans/Capsulyric)

[返回頂部](#privacy-policy--隐私政策--隱私權政策--プライバシーポリシー)

---

## 日本語

### Capsulyric プライバシーポリシー

**最終更新日：2026年12月**

Capsulyric はユーザーのプライバシーを尊重し、保護します。本アプリは**ローカルファースト**設計を採用しており、開発者は個人の再生履歴を収集・保存・分析するためのリモートサーバーを一切運営していません。本ポリシーでは、Capsulyric の動作中にデータがどのように読み取り、保存、送信、エクスポートされるかを詳しく説明します。

#### 1. 端末内で読み取り・保存されるデータ

##### 1.1 リアルタイム再生、歌詞、およびメディアコントロール
* **処理されるデータ**：システムの「通知へのアクセス」権限を許可すると、本アプリは Android のメディアセッション（`MediaSession`）を通じて、現在再生中のプレイヤーのパッケージ名、曲名、アーティスト、アルバム、カバー画像、再生時間、再生位置、およびプレイヤーが提供するメディア ID または URI を読み取ります。設定ルールに応じて、車載歌詞プロトコル、SuperLyric、Lyric Getter、または Lyricon から歌詞・対訳・音訳を受け取ることもあります。
* **利用目的**：システム通知、カプセル、Super Island、フローティングウィンドウ、およびロック画面（システムおよび本アプリの設定に依存）に歌詞と再生情報をリアルタイムで表示するため。

##### 1.2 プレイヤーの識別と端末の最適化
* **処理されるデータ**：プレイヤーの識別とセットアップガイドでは、システムにより本アプリからの参照が許可されている起動可能なアプリおよびメディアサービスを照会し、選択用にアプリ名、パッケージ名、アイコンを読み取り、選択されたプレイヤーの解析ルールをローカルに保存します。「新しいプレイヤーの通知」を有効にしている場合、通知済みまたは無視したパッケージ名もローカルに記憶します。
* **端末パラメータの読み取り**：互換性の判定、診断、および UI キャリブレーションのために、端末の Android バージョン、ROM 情報、機種名、画面パラメータを読み取ります。

##### 1.3 再生状態の復元、歌詞キャッシュ、および設定履歴
* **再生復元状態**：ローカル再生履歴が無効であっても、本アプリは直近最大 5 つのプレイヤーの解析状態（パッケージ名、曲名、アーティスト、再生時間、書き込み時刻を含む）をローカルに保存します。対応端末でシステムのメモリ回収が発生した際、復元用に現在の歌詞、対訳、再生位置、楽曲情報をローカルに書き込む場合もあります。
* **キャッシュと検索履歴**：オンライン歌詞機能を使用すると歌詞と楽曲識別子のキャッシュがローカルに保存され、設定画面の検索機能を使用すると検索履歴がローカルに保存されます。

##### 1.4 ローカル再生履歴とプロフィール
* **保存される記録**：ローカル再生履歴を手動で有効にし、対象プレイヤーを許可した場合に限り、ローカルの履歴・ランキング・統計を生成するため、楽曲、再生日時、実際の再生時間、プレイヤーのパッケージ名、および利用可能な楽曲識別子をローカルデータベースに保存します。
* **ローカルプロフィール**：利用状況や設定に応じて、アルバムのサムネイル、ユーザー設定のニックネーム、トリミングされたアバター画像、およびカスタムの楽曲・アーティスト統合ルールや別名をローカルに保存する場合があります。

##### 1.5 ユーザーが選択したファイルとディレクトリ
* **ローカルファイルの読み書き**：ユーザーが明示的に選択または許可した場合にのみ、対象の歌詞ディレクトリ、歌詞ファイル、カスタムフォント、アバター画像、インポートファイルを読み取ります。一部のディレクトリやファイルに対するシステム権限は次回以降の利用のために保持されます。また、取得した歌詞を指定したディレクトリへ書き込むよう許可することもできます。
* **サードパーティデータのインポート**：Apple Music のプライバシーデータからエクスポートされた再生履歴および照合用ライブラリデータ、Lyricify 歌詞データベース、Lyrimuse 歌詞、および任意の Last.fm 認証情報を選択してインポートできます。

##### 1.6 Shizuku 権限とシステムサービス制御（オプション機能）
* **トリガーと処理内容**：ユーザーが該当機能を手動で有効化し、Shizuku 権限を付与した場合にのみ実行されます。Capsulyric は端末内で Xiaomi システムサービス（XMSF）のアプリ UID を照会し、ローカルの Shizuku サービスを通じてその UID と通信切り替え状態を渡すことで通信を一時的に制限し、選択されたモードに従って復元を試みます。これらの操作はすべて端末内のみで完結し、外部へのネットワーク送信は一切行われません。
* **保存と影響に関する注意**：選択された復元モードはローカルに保存され、ローカルの診断ログに XMSF の UID、操作結果、エラー情報が記録される場合があります。XMSF の通信が制限されている間、同サービスに依存するシステムまたはアプリのプッシュ通知が遅延することがあります。

#### 2. ネットワーク機能とサードパーティサービスとの連携

ユーザーが以下の機能を能動的に使用した場合（かつ「完全オフラインモード」が無効の場合）にのみ、該当するサードパーティサーバーへネットワーク接続を行います。

##### 2.1 オンライン歌詞と手動検索
* **送信されるデータ**：自動マッチングまたは手動での歌詞検索時、有効になっている歌詞ソースへ曲名、アーティスト、または検索語句を送信します。サービスの仕様によってはアルバム名、再生時間、トラック ID が含まれる場合があります。スマートマッチングやフォールバックが有効な場合、複数の歌詞サービスへ順次照会することがあります。カバー画像の表示時に外部カバーアートサービスへリクエストを行う場合もあります。

##### 2.2 Apple Music 歌詞ログイン
* **処理方法**：アプリ内 WebView で Apple アカウントにサインインする際、本アプリは Apple のログイン Cookie を処理してアカウントトークン（`media-user-token`）を抽出し、暗号化してローカルに保存します。このトークンは、アカウント制限付きの歌詞を照会する際やアカウントの地域を確認する際にのみ Apple のサーバーへ送信されます。Apple Music の再生履歴インポートは選択されたローカルのエクスポートファイルを読み取るのみであり、アカウントのネットワーク通信は発生しません。

##### 2.3 Last.fm および ListenBrainz との同期
* **認証情報と同期**：アカウント連携時に該当プラットフォームで認証情報を検証し、暗号化してローカルに保存します。同期を有効にすると、再生中（Now Playing）のステータスおよび再生履歴（曲名、アーティスト、アルバム、再生時間、該当する再生日時）を選択したプラットフォームへ送信します。カバー表示時に外部カバーサービスへリクエストする場合もあります。
* **ListenBrainz の双方向連携と公開に関する注意**：ListenBrainz については、アカウントの履歴、ランキング、足跡を読み取り、アカウントごとにローカルへキャッシュしたり、送信待ちキューを保持したり、ユーザーの操作によってローカル履歴を一括アップロードまたはクラウド履歴をローカルへインポートすることも可能です。**ご注意：ListenBrainz にアップロードされた再生履歴は、同プラットフォームの規約に基づき一般公開されます。**

##### 2.4 バージョン更新、コミュニティコンテンツ、リモート画像
* **ネットワーク通信**：初回セットアップ完了後、「完全オフラインモード」が無効の場合、デフォルトで GitHub または Gitee に対して自動的にアップデートを確認します。手動でのアップデート確認、コミュニティページの閲覧、更新のお知らせ内のリモート画像の読み込み時にもネットワーク通信が発生します。これらのサーバーには接続元 IP アドレスなどの一般的なリクエスト情報が送信されます。

#### 3. データのエクスポート、共有、およびシステムバックアップ

##### 3.1 診断、ログ、およびログのエクスポート
* **ログの内容**：ビルド種別やログレベルに応じて、ローカルの診断ログには曲名、アーティスト、プレイヤーのパッケージ名、内部処理の詳細（Shizuku 連携機能を有効にしている場合は XMSF UID、操作結果、エラー情報を含む）が記録される場合があります。
* **エクスポート範囲と出力先**：手動でログをエクスポートすると、生成される ZIP アーカイブには機種名、Android および ROM バージョン、システムビルドフィンガープリント、およびアプリのメイン設定の全キー・バリューも含まれます。エクスポートした ZIP ファイルはシステムの「ダウンロード」ディレクトリに保存するか、システム共有シートを通じて選択したアプリへ渡すことができます。

##### 3.2 歌詞のコピーと共有
* 選択した歌詞をシステムのクリップボードにコピーしたり、歌詞画像を生成してシステム共有シートから共有したりできます。送信先が受け取る内容は、選択した共有スタイルと対象アプリによって異なります。

##### 3.3 アプリ内バックアップと OOBE 復元
* **バックアップ内容**：手動でエクスポートするバックアップ ZIP には、アプリ設定、プレイヤールール、歌詞キャッシュ、ローカル再生履歴、カバー画像を含めることができます。明示的にチェックを入れ、バックアップパスワードを設定した場合に限り、Last.fm、ListenBrainz、Apple Music の認証情報もそのパスワードで暗号化して ZIP に含めます。
* **セキュリティとセットアップに関する注意**：暗号化されていない通常の再生データは、該当 ZIP ファイルを所持する誰でも閲覧できるため、バックアップファイルは厳重に保管してください。初回セットアップ（OOBE）のウェルカム画面から既存のバックアップを直接選択・プレビュー・復元できます（この入口は権限画面のプライバシー説明より前に表示されます）。

##### 3.4 Android システムバックアップと端末移行
* プロジェクト構成上、システム設定に応じて条件を満たすデータの Android バックアップおよび端末移行が許可されています。現在のバックアップルールでは、上記 3 種類のサードパーティ認証情報および独立したローカル再生設定が除外されており、再生履歴データベース等もシステムバックアップ対象外のディレクトリに保存されています。ただし、アプリの一般設定、プレイヤー解析状態、歌詞キャッシュ、永続ログは現在のルールで除外されていないため、システムのクラウドバックアップや端末移行機能を使用すると、これらのデータが元の端末から外部へ転送される場合があります。

#### 4. データの管理と削除方法

* **オフライン動作**：アプリ設定からいつでも「完全オフラインモード」を有効にし、自動アップデート確認やその他のオンラインリクエストを停止できます。
* **データの消去と連携解除**：アプリ内からいつでも歌詞キャッシュ、検索履歴、診断ログ、またはすべてのローカル再生履歴を消去でき、Last.fm、ListenBrainz、Apple Music の連携を解除してローカルの暗号化認証情報を削除できます。
* **システム権限とアンインストール**：システム設定からいつでも通知へのアクセス、ストレージディレクトリの権限、または Shizuku の許可を取り消すことができます。Capsulyric をアンインストールすると、アプリ専用ディレクトリ内のすべてのローカルデータが削除されます。

#### 5. ポリシーの改定とお問い合わせ

機能のアップデートに伴いデータの取り扱い方法が変更される場合、本プライバシーポリシーを更新し、最終更新日を改定します。本ポリシーに関するご質問やご意見は、以下より開発者までお問い合わせください。

* **GitHub リポジトリ**：[https://github.com/FrancoGiudans/Capsulyric](https://github.com/FrancoGiudans/Capsulyric)

[トップへ戻る](#privacy-policy--隐私政策--隱私權政策--プライバシーポリシー)

---

Back to README / 返回 README / 返回 README / README に戻る: [README.md](../README.md)