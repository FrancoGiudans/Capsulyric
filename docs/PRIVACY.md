# Privacy Policy (隐私说明)

> Full version of the privacy summary in the README. / README 中隐私摘要的完整版本。

## English

This app needs to read notifications to get lyrics and playback information.

We only read media playback notification content, including: album art, artist, song title, album name, and the package name of the app currently playing media.

The above information is used solely for:
- Reading and displaying playback information
- Extracting lyrics from media notifications
- Recording eligible listens on your device when you enable on-device history and allow the player
- Matching online lyrics when Online Lyrics is enabled
- Sending playback updates to Last.fm or ListenBrainz when the account is connected and enabled for that player
- App self-logging for diagnostics

We do NOT read chat messages, verification codes, emails, or any non-media notifications. Processing stays on your device by default. Network requests support features you enable, such as Online Lyrics and connected listening accounts.

For Last.fm, Capsulyric uses API credentials supplied by the user. When enabled, it may send track title, artist, album, duration, and playback timestamp to Last.fm for now-playing updates and scrobbles. Last.fm API credentials and session keys are encrypted locally with Android Keystore-backed AES-GCM storage and excluded from Android backup/device-transfer rules. Normal Capsulyric setting exports omit them; users can explicitly include them only in a password-encrypted sensitive-data backup entry.

For ListenBrainz, Capsulyric encrypts your verified token on the device and uses it to send playback updates and retrieve recent listens, totals, and charts. A full history import requires your consent and may request an export from ListenBrainz, which may email you when it is ready. Capsulyric imports temporary archives into an on-device, per-account database of listens, track details, and related statistics. The history stays on the device, outside backups, and powers offline browsing, rankings, and listening footprints. When showing album art online, the app requests images from Cover Art Archive using public release and image identifiers. Clearing the account cache removes the downloaded history, statistics, and temporary archives. Disconnecting also removes credentials. Playback records sent to ListenBrainz are public there. [MetaBrainz privacy information](https://metabrainz.org/gdpr)

Eligible ListenBrainz uploads are queued in private storage for the authorized account, including during a network outage. The queue keeps the original playback time, track details, duration, player app, and upload status until the matching listen is read back from ListenBrainz. Pending uploads resume when that account and player are authorized and a network is available. Disconnecting or switching accounts pauses the original account’s queue until it is reconnected. Automatic and manual backups exclude the upload queue.

### On-device listening history

On-device history is off by default. You can enable it in Listening Sync and choose which players may record. Eligible listens are stored in a separate private database with track and album details, the playback time, player package name, and playback and listening durations. Recording and browsing work in Full Offline Mode, with or without a connected account. On-device history is never sent to listening services. Optional conservative normalization, duplicate suggestions, and manual merge/alias rules for songs, artists, and albums run strictly on your device without making network requests; original playback metadata stays intact so merges can be split back anytime. When you already have matching local lyric or track-alias cache entries, Capsulyric may passively reuse cached recording identifiers (such as ISRC or provider track IDs) inside the private on-device database to improve offline duplicate suggestions. You can delete individual listens or clear the entire history (optionally keeping merge rules) from the app.

After an eligible listen is saved on-device or accepted by ListenBrainz, Capsulyric can store a small thumbnail from that player's media session. The shared thumbnail database is used for on-device history and as a local fallback for ListenBrainz. Thumbnail images are never uploaded, including during ListenBrainz reporting. The cache automatically evicts older unused entries when it reaches its limit. You can clear it from Cache Management. Clearing on-device history also clears thumbnails when no verified ListenBrainz account is connected. Clearing the ListenBrainz cache or disconnecting automatically clears thumbnails when on-device recording is off and the on-device history is empty.

Android automatic cloud backup and device transfer exclude the on-device history, the ListenBrainz mirror, and the shared thumbnail database. In Backup & Restore, you may explicitly include on-device history or thumbnails in a manual ZIP. Both are unchecked by default, and anyone with the exported ZIP can read the selected data. Importing the ZIP leaves the destination's on-device recording switch as set on that device.

### Online Lyrics Sources

When Online Lyrics is enabled, Capsulyric sends the current song title and artist to the online lyric providers you enable (in order: QQ Music, Netease, Kugou, SodaMusic, LrcApi, LRCLIB, Apple Music, Musixmatch) to match and fetch lyrics.

- **Apple Music**: Apple only returns lyrics when the request carries a login token (`media-user-token`) from a signed-in Apple Music web session; anonymous mode can search songs but cannot fetch lyrics. You can sign in inside the app (an in-app WebView) or paste the token manually. The in-app WebView stores cookies in the app's private session only and does not affect your system browser. If you import a `media-user-token`, Capsulyric uses it solely to request lyrics from Apple and to resolve your account region, stores it encrypted on-device with Android Keystore-backed AES-GCM, excludes it from Android backup/device-transfer rules and normal setting exports, and includes it only in a password-encrypted sensitive-data backup entry when you explicitly choose so. The token is short-lived (expires within a few hours); lyrics stop working until you sign in again.
- **Musixmatch**: requests are sent to Musixmatch's desktop lyric endpoint with browser-like headers. Musixmatch may challenge automated requests (captcha); matching depends on song title and artist.

## 中文

本应用需要读取通知以获取歌词与播放信息。

我们仅会读取媒体播放通知的内容，包括：专辑图片、歌手、歌名、专辑名，以及正在播放媒体的应用包名。

上述信息仅用于以下用途：
- 播放信息的读取和显示
- 媒体通知歌词的提取
- 开启本机记录并授权播放器后，在本机保存达标的收听
- 开启在线歌词后用以匹配在线歌词
- 向已连接且获准同步该播放器的 Last.fm 或 ListenBrainz 账号发送播放记录
- 应用记录自身日志

我们不会读取您的聊天消息、验证码、邮件等非媒体类通知。数据默认在本机处理。开启在线歌词或连接听歌服务账号后，相关功能可发起网络请求。

Last.fm 使用由用户自行提供的 API 凭据。开启后，Capsulyric 可能会将歌名、歌手、专辑、时长和播放时间发送给 Last.fm，用于正在播放状态和 scrobble 记录。Last.fm API 凭据与 session key 会使用 Android Keystore 支持的 AES-GCM 存储在本机，并排除在 Android 备份/设备迁移规则之外。Capsulyric 常规配置导出不会包含这些数据；只有用户主动选择敏感数据并设置备份口令时，才会写入加密备份项。

Capsulyric 在本机加密保存已验证的 ListenBrainz 令牌，用于上报播放及读取最近记录、统计和榜单。经你同意后才会导入完整听歌历史。需要历史导出时，ListenBrainz 可能在导出完成后发送邮件。应用从临时归档导入播放记录、曲目信息和相关统计，按账号存入本机数据库，用于离线翻页、榜单和收听足迹。历史仅存于本机，排除在备份之外。在线显示封面时，应用通过公开的发行和图片编号向 Cover Art Archive 请求图片。清除账号缓存会删除本机下载的历史、统计和临时归档，断开连接还会清除凭据。上报到 ListenBrainz 的记录在该平台公开。[MetaBrainz 隐私说明](https://metabrainz.org/gdpr)

已授权发给 ListenBrainz 的达标收听会先按账号暂存在应用私有目录，设备断网时也可入队。暂存项包含原始播放时间、曲目信息、时长、播放器和上报状态，直到从 ListenBrainz 回读到对应记录后才移除。联网且账号和播放器均获准同步时，应用会继续处理待上传记录。解绑或切换账号后，原账号的队列暂停，重新连接该账号后恢复。暂存队列不包含在自动备份或应用内手动备份中。

### 本机听歌记录

本机记录默认关闭。你可以在「听歌同步」开启记录，并选择允许记录的播放器。达标的收听写入独立的应用私有数据库，包含歌曲和专辑信息、播放时间、播放器包名、曲目时长及实际收听时长。完全离线模式下也可记录和查看，无需连接账号。本机听歌历史不会发送给听歌服务。歌曲、歌手与专辑的保守自动归并、重复项建议及手动合并/别名规则全部仅在本机离线运行，不会发起网络请求；原始播放元数据始终保留，合并随时可拆分还原。若本机已有对应的歌词或曲目标识缓存，应用仅以只读方式被动复用已缓存的录音标识（如 ISRC 或曲库曲目 ID）存入本机私有库，以提升离线重复建议准确度；合并与别名规则也会随手动导出的本机听歌记录 ZIP 备份一并迁移。你可以在应用中删除单条记录或清空全部本机记录（二次确认时可选择是否保留合并规则）。

本机记录成功保存，或 ListenBrainz 接受达标的收听后，Capsulyric 可以从播放器的媒体会话保存小尺寸封面。共享缩略图库用于展示本机记录，也为 ListenBrainz 提供本机封面兜底。封面图片不会上传，ListenBrainz 上报也不包含图片。缓存达到上限时会淘汰最久未使用的条目，你也可以在「缓存管理」中清空。清空本机记录时，若没有已验证的 ListenBrainz 账号，应用会一并清理缩略图。清理 ListenBrainz 缓存或断开连接时，若本机记录关闭且本机历史为空，应用会自动清理缩略图。

本机听歌历史、ListenBrainz 历史镜像及共享缩略图库均排除在 Android 自动云备份和设备迁移之外。你可以在「备份与恢复」中手动选择将本机记录或封面缩略图导出到 ZIP，两项默认不选。持有 ZIP 的人可以读取所选数据。导入此类备份时，本机采集开关沿用目标设备已有的设置。

### 在线歌词源

开启在线歌词后，Capsulyric 会把当前歌曲的歌名与歌手发送给按顺序启用的在线歌词源（QQ 音乐、网易云、酷狗、SodaMusic、LrcApi、LRCLIB、Apple Music、Musixmatch），用于匹配并获取歌词。

- **Apple Music**：Apple 只有在请求携带已登录 Apple Music 网页会话的登录凭据（media-user-token）时才返回歌词，匿名模式只能搜索到歌曲、无法获取歌词。您可以在应用内通过网页登录（应用内 WebView），也可以手动粘贴该值。应用内 WebView 的 Cookie 仅保存在应用私有会话中，不影响系统浏览器。若您导入 media-user-token，Capsulyric 仅用它向 Apple 请求歌词并解析账号地区，并使用 Android Keystore 支持的 AES-GCM 加密存储在本机；该值排除在 Android 备份/设备迁移规则与常规设置导出之外，仅在您明确选择时写入密码加密的敏感数据备份项。该凭据时效很短（几小时内过期），歌词失效后请重新登录获取。
- **Musixmatch**：请求以浏览器 UA 形式发送到 Musixmatch 桌面歌词接口。Musixmatch 可能会对自动化请求进行验证码挑战；匹配结果取决于歌名与歌手。

---

Back to README / 返回 README: [README.md](../README.md)
