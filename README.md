# LX Music Native Android

Kotlin + Jetpack Compose + Material 3 的 LX Music Android 原生重构工程。

## 当前状态

- 应用 ID：`com.selwiro.lxmusic`（新应用身份，不覆盖安装旧版）
- 最低系统：Android 6.0（API 23）
- 编译/目标 SDK：compileSdk 37，targetSdk 36
- 当前完成 **M1 第一迭代（M1.1）**：KW 搜索、自定义源管理、搜索曲目经自定义源解析 URL 并用 Media3 播放单曲，以及基础播放页。
- **M1.2 第一切片**已实现：从搜索结果建立播放队列、自动下一首、上一首/下一首、单曲循环/列表循环/顺序播放、随机播放和队列页。
- **M1.2 搜索扩展（T013）**已实现：KW/KG/TX/WY/MG 五个平台的原生搜索适配器、搜索结果来源切换、分页搜索，以及与来源相关的曲目元数据传递。
- **M1.2 搜索历史与热门搜索（T014）**已实现：KW/KG/TX/WY/MG 原生热搜词接口、当前平台热门搜索、持久化搜索历史、去重/上限/清空和静态建议回退。
- **M1.2 全来源聚合搜索（T015）**已实现：来源 chips 增加“全部来源”，并发查询五个平台并交错合并首屏结果，混合结果卡片显示曲目来源。
- **M1.2 核心设置与主题偏好（T016）**已实现：设置页可从“我的”进入，支持跟随系统/浅色/深色主题、搜索页热搜与历史显示开关、自定义音源入口和关于/版本信息；主题与开关均持久化。
- **M1.2 排行榜读取与播放（T017）**已实现：“排行榜”顶层页接入 KW/KG/TX/WY/MG 的榜单列表和榜单歌曲，支持切换来源/榜单、点击播放与播放全部；每来源提供常用榜单前 50 首。
- **M1.2 推荐歌单读取与详情（T018）**已实现：“歌单”顶层页接入 KW/KG/TX/WY/MG 的推荐/热门歌单列表与歌单歌曲详情，支持切换来源、打开/返回歌单、播放单曲和播放全部；每来源最多 20 个推荐歌单，每歌单最多 100 首。
- **M1.2 基础音乐库与自建播放列表（T019）**已实现：播放页可收藏当前歌曲或加入自建歌单，“我的”页接入我喜欢的音乐、最近播放和我的歌单；最近播放自动记录，自建歌单支持创建、重命名、删除、增删歌曲与播放，数据写入 `files/music_library.json` 并跨重启保留。
- **M1.2 歌词读取、翻译与同步展示（T020）**已实现：KW/KG/TX/WY/MG 歌词读取与 LRC 解析，支持翻译/罗马音字段；播放页可进入歌词页，按进度高亮当前行并自动滚动，含加载/空/错误/重试状态。
- **M1.2 播放增强（T021）**已实现：搜索结果支持“下一首播放/加入播放队列”，队列与模式持久化并可在重启后恢复；设置页可选播放音质；播放 URL 写入本地缓存并支持回退；Android 13+ 首次播放时请求通知权限。
- **M1.2 系统媒体控制（T022）**已实现：系统媒体通知提供上一首/下一首按钮，蓝牙/耳机媒体按键的上一首/下一首接入应用队列；播放/暂停继续由 Media3 默认处理。
- **M1.2 自适应布局（T023）**已实现：按 Material 3 `WindowSizeClass` 在紧凑屏使用底部导航、中等屏使用 NavigationRail、宽屏使用 PermanentNavigationDrawer；宽屏播放页改为封面/信息与进度/控制的双栏布局。
- **M1.2 最终验收（T024）**已完成：完整自动化测试、五平台真实网络检查、Debug/Release 构建与设备冒烟回归通过；验收范围与保留边界见下文。
- **界面视觉重构（T012）**已完成：跟随系统明暗的自定义 Material 3 配色、氛围渐变背景、封面式渐变占位图、悬浮迷你播放条、沉浸式播放页、真实播放进度与队列/搜索/我的/音源页面统一视觉。
- M1.2 目标范围已于 2026-12-19 通过最终验收；未纳入本轮验收的扩展项与 M2/M3 能力尚未实现，当前仍不是功能完整的音乐应用。
- 旧 React Native 源码保留在 [`legacy-rn/`](legacy-rn/) 供迁移对照，不参与 Gradle 构建。

### 已实现

- 4 个 Material 3 顶层入口：搜索、歌单、排行榜、我的；歌单与排行榜均已接入真实内容。
- 五平台搜索 UI：KW、KG、TX、WY、MG 与“全部来源” chips、大标题与氛围背景、当前平台热搜词、持久化搜索历史、静态建议回退、输入与 IME 搜索、加载/错误/空状态、带封面式占位图的结果卡片、“播放全部”、分页“加载更多”；来源名称和结果总数随平台更新。
- 全来源聚合：`AggregateSearch` 并发查询五个来源，单次聚合页按来源数量分配小页并交错合并结果，任何来源仍有下一页时继续加载；单个来源失败时保留成功来源，全部失败才返回错误。混合结果卡片在歌手/专辑前显示来源名称。
- 多平台搜索适配器：`core:source` 提供 KW/KG/TX/WY/MG 的独立原生适配器；TX 发送当前 `zzc` 签名请求，MG 发送带 MD5 签名的移动端请求，WY 使用公开搜索端点，搜索结果映射为 `MusicTrack`/`TrackId`；各适配器同时提供热搜词接口。
- 搜索历史与热搜词：`SearchHistoryRepository` 通过 SharedPreferences 保存最近 10 条去重搜索历史，支持清空；`SearchViewModel` 在初始化/切换来源时加载当前平台热搜词、记录搜索词，并在热搜失败时回退到内置建议词。
- 设置与主题：`UserSettingsRepository` 持久化主题模式、两个搜索显示开关和播放音质偏好；`MainActivity` 在根节点应用主题并同步系统栏图标明暗。设置页提供外观、搜索、音质、音源与关于区域，版本来自 `BuildConfig.VERSION_NAME`。
- 排行榜：`MusicSource` 增加 `charts()` / `chartSongs()`，KW/KG/TX/WY/MG 适配器提供榜单入口和歌曲解析；`MusicCatalogRepository` 路由读取，`LeaderboardViewModel` 驱动 `LeaderboardScreen`（来源 chips、榜单 chips、榜单歌曲、播放/重试状态）。
- 推荐歌单：`MusicSource` 增加 `recommendedPlaylists()` / `playlistSongs()`，五个适配器读取推荐/热门歌单与歌单歌曲；`SonglistViewModel` 驱动歌单列表和歌单详情（来源切换、返回、播放全部、加载/错误/重试）。
- 音乐库与自建歌单：`FileMusicLibraryRepository` 持久化收藏、最近播放（最近 100 首）与自建歌单；`PlayerViewModel` 在曲目变化时记录最近播放，`PlayerScreen` 提供收藏和加入歌单入口；`LibraryViewModel` 驱动我喜欢的音乐、最近播放与我的歌单页面，歌单支持创建、重命名、删除、增删歌曲与播放。
- 歌词：`core:source` 新增 `Lyrics`/`LyricLine`/`LrcParser`，五个平台适配器提供歌词读取（KW 解压解码、KG 搜索并下载、TX/WY 公开接口、MG 使用搜索/详情附带的 `lrcUrl`）；`PlayerScreen` 增加歌词入口，`LyricsViewModel`/`LyricsScreen` 高亮并自动滚动当前行。
- 播放增强：`PlaybackQueue` 支持追加与下一首插入及快照恢复；`FilePlaybackStateStore` 将队列、当前项、重复/随机模式写入 `files/playback_state.json`，重启后恢复为暂停状态并可继续播放；`FilePlaybackUrlCache` 保存 24 小时内最多 200 条播放 URL，解析失败时按同曲目/同音质优先，其次同名同歌手跨来源回退；`PlayerViewModel` 推送设置页音质偏好，`TrackPlaybackRequestFactory` 在可用时优先使用；`LxMusicApp` 在播放开始时请求 `POST_NOTIFICATIONS`。
- 系统媒体控制：`PlaybackService` 为 Hilt 服务，向 `TrackPlaybackController` 派发上一首/下一首；`MediaSession.Callback` 在 `onCustomCommand` 中处理通知按钮自定义命令，在 `onMediaButtonEvent` 中截获 `KEYCODE_MEDIA_NEXT/PREVIOUS` 与 `KEYCODE_MEDIA_SKIP_FORWARD/BACKWARD`；通过 `setMediaButtonPreferences` 将自定义上一首/下一首放入媒体按钮的 back/forward 槽位。
- 自适应布局：`MainActivity` 计算 `WindowSizeClass` 并传入 `LxMusicApp`；紧凑屏保留底部导航，中等屏显示 `NavigationRail`，宽屏显示 `PermanentNavigationDrawer`；顶层页面在中等/宽屏使用内容列底部迷你播放条；`PlayerScreen` 在展开宽度拆为左侧封面/曲目信息、右侧进度/状态/控制/队列与歌词入口的双栏布局。
- 播放参数来源字段：`MusicTrack.extra` 携带 `hash`、`strMediaMid`、`albumMid`、`songId`、`copyrightId`、`lrcUrl` 等来源字段，并在生成旧版 `musicInfo` 时合并，支持自定义源按平台解析 URL。
- 自定义源管理：文件选择器导入、粘贴导入、头部注释元数据解析、本地持久化、活动源切换/删除、QuickJS 加载与能力展示、错误重试。
- 单曲播放链路：搜索结果点击 → 活动自定义源 `musicUrl` → 解析 URL → Media3 `PlaybackService`；无活动源、源不支持、无共同音质、解析/播放错误展示。
- 播放队列：点击搜索结果时以当前可见结果建立队列；支持自动下一首、上一首/下一首、单曲循环、列表循环、顺序播放、随机播放和队列项切换。
- 悬浮迷你播放条：封面式占位图、当前曲目/歌手、播放/暂停、真实播放进度和解析中/错误状态。
- “正在播放”页：沉浸式背景、大封面、标题/歌手、队列位置、实时进度与时间、上一首/下一首、播放/暂停、随机/顺序/列表循环/单曲循环、队列入口和错误提示。
- 队列页：列出队列曲目、高亮当前播放项，点击可切换。
- 自定义源存储：`filesDir/custom_sources/` 下保存脚本与 `index.json`，脚本上限 1 MiB。

### 尚未实现

- 平台歌单分类/标签/排序、批量操作、本地音乐、评论、同步、备份导入导出、桌面歌词。
- 跨源实时回退、播放位置恢复、定时、倍速。
- 当前设置页覆盖主题、搜索显示开关、音质偏好、音源入口与版本；缓存管理、通知等设置将随对应功能接入。
- 真实第三方自定义源脚本的全量兼容回归，以及 `formData`、`binary` 等脚本桥能力。
- 通知权限在 API 33+ 首次播放时请求一次；尚缺设置页权限状态与再次请求入口。
- 真实专辑封面加载：当前搜索结果未提供封面，UI 使用本地生成的渐变封面占位。
- WY 公开搜索响应不返回音质权限信息，当前结果展示通用 128K/320K/FLAC/24bit 音质占位；实际播放仍由活动自定义源能力和可用 URL 决定。

## 工程环境

| 工具 | 版本 |
| --- | --- |
| JDK | 17 |
| Gradle Wrapper | 9.6.0 |
| Android Gradle Plugin | 9.5.0（内置 Kotlin） |
| Kotlin / Compose 编译器插件 | 2.4.21 |
| Android SDK Platform | 37.0（`platforms;android-37.0`） |
| Android SDK Build Tools | 36.0.0 |
| Compose BOM | 2026.09.00 |
| Media3 | 1.11.1 |
| QuickJS wrapper | 3.2.3 |

`minSdk 23` 约束下的依赖选择：

- Navigation Compose `2.9.8`；`2.10.x` 要求 minSdk 24。
- Core KTX `1.19.1`；`1.20.0` 要求 minSdk 24。
- 后续如引入要求 minSdk 24 的库，需先确认最低系统版本决策。

## 本地构建与测试

需要 JDK 17 和 Android SDK；本地 SDK 路径写入 `local.properties`（该文件不入库）。

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug

# 需要已连接的 Android 设备或模拟器
./gradlew :core:script:connectedDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest
```

Debug APK 输出：`app/build/outputs/apk/debug/app-debug.apk`。

当前测试规模（2026-12-18）：

- app 单元测试 77 个通过；core:source 固定测试 33 个通过，另有 25 个可选真实网络测试默认跳过（设置 `LX_LIVE_SOURCE_CHECK=1` 后运行，搜索、热搜、榜单、歌单与歌词的 KW/KG/TX/WY/MG 检查均通过）。
- app 仪器测试 5 个通过；core:script 仪器测试 3 个通过。
- 仪器测试平台：Android 14（API 34）arm64 模拟器。

CI 配置见 [`.github/workflows/android.yml`](.github/workflows/android.yml)。CI 执行构建、单元测试和 lint；仪器测试目前需本地设备/模拟器。

## 当前目录

```text
app/                              原生 Android 应用
  src/main/kotlin/com/selwiro/lxmusic/
    MainActivity.kt / LxMusicApplication.kt
    data/search/                  搜索仓库、平台路由与搜索历史持久化
    data/catalog/                 排行榜/内容目录仓库
    data/library/                 收藏、最近播放与自建歌单持久化
    data/settings/                主题模式与搜索显示开关持久化
    data/source/                  自定义源脚本解析、文件存储、QuickJS 加载仓库
    data/playback/                曲目→脚本参数映射、播放队列、MediaController 播放控制
    feature/search/               搜索 ViewModel / UiState
    feature/leaderboard/          排行榜 ViewModel / UiState
    feature/songlist/             歌单 ViewModel / UiState
    feature/library/              音乐库 ViewModel
    feature/lyrics/               歌词 ViewModel / UiState
    feature/settings/             设置 ViewModel / UiState
    feature/source/               自定义源管理 ViewModel / UiState
    feature/player/               播放状态 ViewModel
    playback/PlaybackService.kt   Media3 MediaSessionService
    ui/                           Material 3 外壳、主题、搜索/音源/播放/我的页面
  src/main/res/                   中文、繁体中文、英文字符串、图标
  src/debug/assets/smoke_tone.wav 仅调试包的播放验证音频
core/script/                      QuickJS 自定义源运行时（Kotlin 宿主）
core/source/                      源中立搜索接口与 KW/KG/TX/WY/MG 搜索适配器
gradle/libs.versions.toml         版本目录
legacy-rn/                        旧 React Native 源码归档，不参与构建
```

## M1.2 第一切片验证

- 自动化：`PlaybackQueueTest` 8 个（队列替换/跳转、自动下一首、单曲循环、列表循环、随机顺序）；`QueuePlaybackTest` 在模拟器验证第一首播放结束后自动切到队列第二首；`SearchViewModelTest` 验证点击搜索结果时把当前可见结果作为队列传入。
- 手动模拟器验证（2026-12-18）：
  - 搜索 `Jay Chou` 后点击“晴天”，播放队列显示 30 首，当前为第 1 首。
  - 当前设计下迷你播放条聚焦封面、曲目、播放/暂停与进度；`正在播放` 页显示队列位置、随机/顺序或循环模式图标、“播放队列（30）”入口。
  - 打开队列页，当前项高亮；点击列表项会切换当前曲目并回到队列位置；上一首/下一首按钮可切换索引；重复点击播放模式按钮会在“顺序播放 → 列表循环 → 单曲循环 → 顺序播放”间变化。
- 外部真实自定义源仅作为测试用途在设备/临时目录运行，未进入仓库、APK 或测试资产：8 个源完成导入与 QuickJS 能力识别，7 个源解析出 KW 播放 URL；2 个源通过系统文件选择器实际导入；1 个源完成 Media3 真实播放，另 1 个源解析成功但音频 CDN 返回 HTTP 410。测试后已清理设备数据。

### 界面视觉验证（T012）

- 自动检查：`./gradlew testDebugUnitTest lintDebug assembleDebug :core:script:connectedDebugAndroidTest :app:connectedDebugAndroidTest` 通过；app 单元测试 31 个、app 仪器测试 5 个、core:script 仪器测试 3 个通过。
- 手动模拟器验证（Android 14，arm64）：
  - 深色模式：搜索首页的建议关键词可触发搜索；“播放全部”进入队列并播放首曲；搜索页、我的、播放页、队列页、自定义源页均使用新视觉。
  - 浅色模式：搜索页、我的、迷你播放条、播放页、队列页与自定义源页均完成截图核验，保持相同层级和对比度。
  - 播放页实时显示进度/时间；上一首、下一首、随机、顺序/列表循环/单曲循环、队列入口可用。
- 参考 Spotify 的沉浸式播放器与悬浮迷你播放，以及网易云音乐的卡片式音乐库层级；使用自有配色/渐变/占位封面，不复制第三方商标、实际封面或版权素材。

### 搜索扩展验证（T013）

- 自动检查：`./gradlew testDebugUnitTest lintDebug assembleDebug :core:script:connectedDebugAndroidTest :app:connectedDebugAndroidTest` 通过；app 单元测试 35 个（含新增来源切换测试）、core:source 固定测试 9 个通过、app 仪器测试 5 个、core:script 仪器测试 3 个通过；lint 0 error、13 warning。
- 可选真实网络检查：`LX_LIVE_SOURCE_CHECK=1 ./gradlew :core:source:testDebugUnitTest --tests 'com.selwiro.lxmusic.core.source.PlatformLiveSearchTest'` 中 KG、TX、WY、MG 四个平台均真实搜索成功；KW 既有真实检查也通过。
- 手动模拟器验证（Android 14，arm64，深色）：
  - 搜索页显示五个来源 chips；选择 KG 后点击建议词，结果摘要为“酷狗音乐 · 共 480 首”，再依次切到 TX/WY/MG，摘要分别变为“QQ 音乐 · 共 997 首”“网易云音乐 · 共 276 首”“咪咕音乐 · 共 174 首”。
  - 切入 MG 结果后点击首曲，迷你播放条显示曲目，`dumpsys media_session` 状态为 `PLAYING(3)`；播放使用只存在于临时目录和设备缓存的测试脚本，不进入仓库、APK 或测试资产。
  - 搜索结果同时出现 24bit/FLAC/320K/128K 四个音质徽章时，使用 FlowRow 自动换行；当前深色模拟器中四项徽章可在卡片内完整显示，不再逐字竖排。
- T013 时点限制：TX 的签名搜索协议依赖上游非公开接口；WY 搜索结果的音质是通用占位；搜索历史、热门搜索、全来源聚合、歌单/排行榜等当时尚未实现（其中搜索历史与热门搜索已由 T014 完成）。

### 搜索历史与热门搜索验证（T014）

- 自动检查：`./gradlew testDebugUnitTest lintDebug assembleDebug :core:script:connectedDebugAndroidTest :app:connectedDebugAndroidTest` 通过；app 单元测试 39 个、core:source 固定测试 14 个、app 仪器测试 5 个、core:script 仪器测试 3 个通过；lint 0 error、13 warning。
- 可选真实网络检查：`LX_LIVE_SOURCE_CHECK=1 ./gradlew :core:source:testDebugUnitTest --tests 'com.selwiro.lxmusic.core.source.PlatformHotSearchLiveTest'` 中 KW/KG/TX/WY/MG 五个平台热搜均返回词条。
- 手动模拟器验证（Android 14，arm64，深色）：
  - 冷启动后落地页由原静态建议切换为 KW 真实热搜（白日梦醒/恋火的飞蛾/纷飞的记忆），标题显示“热门搜索”。
  - 点击热搜“白日梦醒”触发搜索并进入结果页；清空输入后页面出现“搜索历史 / 清空”和“白日梦醒”历史 chip，同时保留当前热搜。
  - 强制停止并重启应用后历史仍存在；点击“清空”后历史区消失，再次重启确认未恢复。
  - 切换到 KG 来源后，热搜更新为 KG 词条（人生棋子/一眼万年等）。
- 未手动模拟断网场景；`SearchViewModelTest` 覆盖热搜请求失败后词条为空、加载状态停止，UI 会回退到内置建议词。

### 全来源聚合搜索验证（T015）

- 自动检查：`./gradlew testDebugUnitTest lintDebug assembleDebug :core:script:connectedDebugAndroidTest :app:connectedDebugAndroidTest` 通过；app 单元测试 44 个、core:source 固定测试 14 个、app 仪器测试 5 个、core:script 仪器测试 3 个通过；lint 0 error、13 warning。
- 新增 `AggregateSearchTest` 覆盖并发合并、交错排序、总量求和、各来源仍有下一页时继续加载、全部分页结束停止加载、部分来源失败保留成功来源、全部失败抛错；`SearchViewModelTest` 覆盖选择全部来源后按当前查询重新搜索。`SearchPage` 增加显式 `hasMore` 字段以支持聚合分页语义，既有单个来源默认行为保持不变。
- 手动模拟器验证（Android 14，arm64，深色）：选择“全部来源”后落地页回退静态建议；点击“周杰伦”触发聚合搜索，摘要显示“全部来源 · 共 5219 首”，首屏卡片依次来自酷我、酷狗、QQ 音乐、网易云音乐并显示各自来源标签，随后继续展示其他来源；混合结果卡片布局与单来源一致。
- 手动验证未逐页点击“加载更多”；聚合分页的 `hasMore`、请求页码和每来源小页逻辑由单元测试覆盖，复用既有搜索页加载更多交互。

### 核心设置与主题验证（T016）

- 自动检查：`./gradlew testDebugUnitTest lintDebug assembleDebug :core:script:connectedDebugAndroidTest :app:connectedDebugAndroidTest` 通过；app 单元测试 46 个、core:source 固定测试 14 个、app 仪器测试 5 个、core:script 仪器测试 3 个通过；lint 0 error、13 warning。
- 新增 `SettingsViewModelTest` 覆盖初始设置状态以及主题/两个搜索显示开关更新。
- 手动模拟器验证（Android 14，arm64）：
  - 系统浅色、模式为“跟随系统”时应用为浅色；选择“深色”后即时切换，`user_settings.xml` 写入 `theme_mode=DARK`，强制停止重启后系统仍为浅色但应用保持深色。
  - 选择“浅色”并将系统切到深色后应用仍保持浅色（`theme_mode=LIGHT`）；选择“跟随系统”并在系统深色下恢复为深色。
  - 通过 KW 热搜词生成历史后，在设置页关闭“显示热门搜索”和“显示搜索历史”；返回搜索页后两个区域均隐藏，强制停止重启后仍隐藏。重新开启后两个区域恢复显示，偏好文件中的两个布尔值同步变化。
  - “自定义音源”入口可进入既有音源管理页；“关于”显示版本 `0.1.0-M0`。

### 排行榜验证（T017）

- 自动检查：`./gradlew testDebugUnitTest lintDebug assembleDebug :core:script:connectedDebugAndroidTest :app:connectedDebugAndroidTest` 通过；app 单元测试 51 个、core:source 固定测试 19 个、app 仪器测试 5 个、core:script 仪器测试 3 个通过；lint 0 error、13 warning。
- 新增 `PlatformChartSourceTest` 覆盖五个平台榜单请求与响应解析，`PlatformChartLiveTest` 覆盖五平台真实榜单读取，`LeaderboardViewModelTest` 覆盖首屏加载、来源/榜单切换、失败重试和播放全部；`LeaderboardScreen` 替换原排行榜占位页。
- 手动模拟器验证（Android 14，arm64，深色）：打开排行榜后 KW 自动加载飙升榜及 50 首歌曲；依次切换到 KG/TX/WY/MG，分别加载其首个榜单（如 TOP500、热歌榜、新歌榜）；切换 MG 榜单 chip 到热歌榜后列表刷新。点击“播放全部”后首曲“尘埃”在带有临时测试源的应用中进入 `PLAYING(3)`，点击榜单歌曲也进入播放流程；测试源仅存在于临时目录和设备，不进入仓库/APK/测试资产。
- 当前限制：每个来源提供 6 个常用榜单入口，每个榜单最多读取前 50 首；未覆盖完整榜单集合、历史期数和分页。

### 推荐歌单验证（T018）

- 自动检查：`./gradlew testDebugUnitTest lintDebug assembleDebug :core:script:connectedDebugAndroidTest :app:connectedDebugAndroidTest` 通过；app 单元测试 57 个、core:source 固定测试 24 个、app 仪器测试 5 个、core:script 仪器测试 3 个通过；lint 0 error、13 warning。
- 新增 `PlatformPlaylistSourceTest`（五平台推荐歌单与歌单歌曲夹具）、`PlatformPlaylistLiveTest`（五平台真实网络）和 `SonglistViewModelTest`（首屏加载、来源切换、歌单详情/返回、列表/歌曲失败重试、播放全部）；`SonglistScreen` 替换原歌单占位页。
- 手动模拟器验证（Android 14，arm64，深色）：打开“歌单”后 KW 推荐列表加载；切换 KG/TX/WY/MG 均显示各自歌单列表；打开 KW 歌单显示 100 首歌曲并返回列表，打开 MG 歌单显示 12 首歌曲，“播放全部”进入 PLAYING，点击第二首后媒体会话元数据切到“迟迟 / 薛之谦 / 天外来物”。测试源仅存在于临时目录和设备，不进入仓库/APK/测试资产。
- 当前限制：仅有推荐/热门歌单列表（每来源最多 20 个），没有平台歌单分类、标签、排序、分页与批量操作；每歌单最多读取前 100 首。

### 音乐库与自建歌单验证（T019）

- 自动检查：`./gradlew testDebugUnitTest lintDebug assembleDebug :core:script:connectedDebugAndroidTest :app:connectedDebugAndroidTest` 通过；app 单元测试 62 个、core:source 固定测试 24 个、app 仪器测试 5 个、core:script 仪器测试 3 个通过；lint 0 error、13 warning。
- 新增 `FileMusicLibraryRepositoryTest`（收藏持久化、最近播出去重与清空、歌单创建/重命名/增删歌曲/删除、损坏文件回退）和 `PlayerViewModelTest`（曲目切换时记录最近播放）；`LibraryViewModel`、`FavoritesScreen`、`RecentScreen`、`UserPlaylistsScreen` 接入“我的”页，`PlayerScreen` 增加收藏/加入歌单入口。
- 手动模拟器验证（Android 14，arm64，深色）：播放榜单歌曲后，播放页爱心切换为“取消收藏”，加号打开“添加到歌单”并可将当前歌曲加入预先创建的 `MyList`；自动下一首期间最近播放累计 7 首；我喜欢的音乐、最近播放和我的歌单页面显示正确数据。强制停止并重启后收藏 1 首、最近 7 首与 `MyList` 1 首歌曲均保留；随后通过 UI 重命名 `MyList` 为 `Renamed`、确认删除，二者均反映到持久化文件。测试源仅存在于临时目录和设备，不进入仓库/APK/测试资产。
- 当前限制：收藏/加入歌单入口目前只在播放页；最近播放保留最近 100 首；本地音乐与本地文件导入尚未接入。

### 歌词验证（T020）

- 自动检查：`./gradlew testDebugUnitTest lintDebug assembleDebug :core:script:connectedDebugAndroidTest :app:connectedDebugAndroidTest` 通过；app 单元测试 64 个、core:source 固定测试 33 个、app 仪器测试 5 个、core:script 仪器测试 3 个通过；lint 0 error、13 warning。
- 新增 `LrcParserTest`（时间精度、多时间标签、offset、元数据过滤、静态歌词、翻译/罗马音合并）、`PlatformLyricsSourceTest`（五平台歌词响应与请求夹具）、`PlatformLyricsLiveTest`（五平台真实网络）和 `LyricsViewModelTest`（曲目切换加载、失败重试）；`PlayerScreen` 增加歌词入口。
- 手动模拟器验证（Android 14，arm64，深色）：从“排行榜”播放歌曲，播放页底部显示“播放队列/歌词”两个按钮；进入 KW 歌词页后显示真实中文歌词，当前行以主色放大显示并随时间滚动。音频 20 秒自动下一首时，歌词页标题和内容切换到下一首，并在 `15.055s` 高亮对应行；返回播放页正常。测试源仅存在于临时目录和设备，不进入仓库/APK/测试资产。
- 当前限制：仅展示 LRC 行级同步；KRC 逐字高亮、点击歌词跳转、字号与歌词偏移设置未接入；翻译/罗马音仅在来源提供时展示（当前 WY/TX 解析字段，KW/MG 通常无翻译）。

### 播放增强验证（T021）

- 自动检查：`./gradlew testDebugUnitTest lintDebug assembleDebug :core:script:connectedDebugAndroidTest :app:connectedDebugAndroidTest` 通过；app 单元测试 77 个、core:source 固定测试 33 个、app 仪器测试 5 个、core:script 仪器测试 3 个通过；lint 0 error、13 warning。
- 新增 `PlaybackQueueTest` 的追加/下一首/快照恢复用例、`PlaybackStateStoreTest`（保存/恢复/清空/损坏回退）、`PlaybackUrlCacheTest`（同曲目优先、跨来源同名回退、TTL/清空）、`TrackPlaybackRequestFactoryTest` 音质偏好用例、`SearchViewModelTest` 队列动作用例，以及 `PlayerViewModelTest`/`SettingsViewModelTest` 的音质与最近播放更新。
- 手动模拟器验证（Android 14，arm64，深色，临时合成测试源）：
  - 设置页选择“高品质 320K”，`user_settings.xml` 写入 `audio_quality=HIGH_320`；随后的 URL 缓存条目记录音质为 `320k`。
  - 首次播放出现系统通知权限弹窗，点击“允许”后 `POST_NOTIFICATIONS` 授权状态为 granted。
  - 搜索 `Jay` 后通过曲目卡片菜单选择“下一首播放”和“加入播放队列”，队列由 50 首变为 52 首，插入项位于当前项之后、追加项位于队尾，并写入 `playback_state.json`。
  - 强制停止并重启后，迷你播放条恢复上次队列与当前曲目；播放页显示“第 7 首 / 共 52 首”，点击播放进入 `PLAYING(3)`。
  - 清除活动自定义源并重启后再次播放同一歌曲，仍通过缓存 URL 进入 `PLAYING(3)`，验证缓存回退。
- 当前限制：队列持久化不保存播放进度；缓存回退基于已缓存 URL（同曲目优先，或同名同歌手跨来源缓存），不做实时跨源搜索解析；缓存过期后不刷新；未提供缓存管理 UI。

### 系统媒体控制验证（T022）

- 自动检查：`./gradlew testDebugUnitTest lintDebug assembleDebug :core:script:connectedDebugAndroidTest :app:connectedDebugAndroidTest` 通过；app 单元测试 77 个、core:source 固定测试 33 个、app 仪器测试 5 个、core:script 仪器测试 3 个通过；lint 0 error、13 warning。
- 手动模拟器验证（Android 14，arm64，深色，临时合成测试源）：
  - `dumpsys media_session` 的应用会话显示 custom actions `上一首` 与 `下一首`，图标与媒体控制按钮已注册。
  - 使用 `adb shell cmd media_session dispatch next` / `previous` 发送系统媒体按键，`playback_state.json` 的 `currentIndex` 依次从 0→1→0，队列元数据与播放同步。
  - 展开系统通知栏可见媒体卡片：上一首、暂停/播放、下一首按钮齐全；点击通知中的下一首与上一首后，`currentIndex` 依次从 3→4→3，播放保持正常。
  - 播放/暂停仍由 Media3 默认媒体会话处理；通知栏截图见 [媒体通知](../docs/assets/ui-media-notification.png)。
- 当前限制：队列边界处按钮仍显示（由应用层 `playNext`/`playPrevious` 决定是否可切换）；Media3 服务仍只持有当前媒体项，队列与自动切歌继续由应用层控制器维护；系统媒体按键走 `MediaSession.Callback`，尚未单独验证蓝牙硬件实体按键；媒体通知按钮文案来自当前应用语言。

### 自适应布局验证（T023）

- 自动检查：`./gradlew testDebugUnitTest lintDebug assembleDebug :core:script:connectedDebugAndroidTest :app:connectedDebugAndroidTest` 通过；app 单元测试 77 个、core:source 固定测试 33 个、app 仪器测试 5 个、core:script 仪器测试 3 个通过；lint 0 error、13 warning。
- 手动模拟器验证（Android 14，arm64，深色，临时合成测试源）：
  - 默认 `1080x2400`（约 411dp 宽）为紧凑布局：底部保留 4 个导航项；进入播放页后仍是单栏，封面、进度、控制与队列/歌词按钮正常。
  - `wm size 1600x2400`（约 609dp 宽）为中等布局：左侧显示 [NavigationRail](../docs/assets/ui-adaptive-rail.png)，内容区底部显示迷你播放条，点击“排行榜”可正常切换顶层页面。
  - `wm size 2400x1600`（约 914dp 宽）为宽屏布局：左侧显示 [PermanentNavigationDrawer](../docs/assets/ui-adaptive-drawer.png)，点击抽屉中的“搜索”可切换页面。
  - 宽屏播放页显示 [双栏布局](../docs/assets/ui-player-wide.png)：左侧封面/曲名/队列位置，右侧进度、播放控制与“播放队列/歌词”入口；恢复默认尺寸后播放页仍为单栏。
- 当前限制：详情页与播放页隐藏侧边导航（使用顶部返回）；宽屏下仅播放页采用双栏，搜索/歌单/排行榜/设置等内容仍为单栏；内容未设置最大宽度约束；自适应状态尚未增加 Compose UI 自动化测试。

### M1.2 最终验收（T024）

- 验收范围：M1.2 的五平台搜索与来源切换、搜索历史/热门与聚合搜索、排行榜、推荐歌单、基础音乐库与自建歌单、歌词、设置/主题/音质、播放增强（队列追加/持久化、音质、缓存回退、通知权限、系统媒体控制）与自适应布局。
- 自动化：`./gradlew testDebugUnitTest lintDebug assembleDebug :core:script:connectedDebugAndroidTest :app:connectedDebugAndroidTest` 通过；app 单元测试 77 个、core:source 固定测试 33 个、app 仪器测试 5 个、core:script 仪器测试 3 个通过；lint 0 error、13 warning。
- 真实网络：`LX_LIVE_SOURCE_CHECK=1 ./gradlew :core:source:testDebugUnitTest --rerun-tasks` 通过；core:source 58 个测试全部执行并通过（含搜索/热搜/榜单/歌单/歌词的 KW/KG/TX/WY/MG 可选检查）。
- 构建：`:app:assembleDebug` 与 `:app:assembleRelease` 均成功；Release 生成未签名 `app-release-unsigned.apk`（未配置发布签名）。
- 设备冒烟（Android 14 API 34 arm64 模拟器，深色，临时合成测试源）：搜索 `Jay`（KW）返回 3292 首并播放；媒体会话进入 `PLAYING(3)`；从播放页进入歌词页并加载《夜曲》真实歌词；自动切到第 3/30 首后强制停止重启，队列与当前曲目《夜曲》恢复。各功能任务的专项手动验证（队列菜单、320K 音质、缓存回退、通知权限、通知/媒体按键、三档宽度布局）均已记录在上文对应章节。
- 结论：M1.2 目标范围验收通过。保留边界：平台歌单分类/标签/排序/批量操作、实时跨源解析回退、播放位置恢复、缓存管理 UI、逐字歌词/跳转/字号、本地音乐、评论、同步/备份、完整设置页、蓝牙硬件实体按键与内容页宽屏双栏仍未实现。
## M1.1 验证

- 自动化：`SingleTrackPlaybackTest` 覆盖“导入自定义源 → 启用 → 解析脚本返回的 URL → Media3 播放/暂停/继续”；`KwMusicSourceAndroidTest` 覆盖主线程协程恢复时不在主线程读取网络响应。
- 手动模拟器验证（2026-12-18）：
  - 从“我的”进入自定义源页，通过系统文件选择器导入包含 `musicUrl` 处理的测试脚本；界面显示元数据、能力 `kw: musicUrl [128k/320k/flac/flac24bit]` 并自动启用。
  - 在搜索页输入 `Jay`，原生 KW 搜索首屏显示多首歌曲（截图时为 4 首）及音质徽标；点击“发如雪”后经活动自定义源解析 URL 并播放。
  - `dumpsys media_session` 显示 `state=PLAYING(3)`、曲目元数据“发如雪 / 周杰伦 / 十一月的萧邦”，媒体通知包含该曲目。
  - 点击迷你播放条进入“正在播放”页，显示歌曲信息和播放/暂停控制。
- 验证过程中发现并修复两个实际运行问题：
  - KW 响应读取在协程恢复后落入主线程，Android 上触发 `NetworkOnMainThreadException`；已将读取与解析切到 IO 调度器。
  - 单元测试环境访问 `android.util.Log` 抛异常，导致错误状态未更新；已为 app 单测开启 `isReturnDefaultValues`，使错误路径测试通过。

### M0 验证（保留）

- QuickJS 旧 preload 最小路径的初始化、请求、错误、超时：3 个仪器测试通过。
- Media3 后台播放、系统媒体通知、暂停/继续：仪器测试通过。
- QuickJS 四个 ABI 的 `.so` 为 16 KB 对齐；`zipalign -c -P 16` 通过。
- Debug APK 不含 React Native/Hermes 依赖。

## 设计边界

- 最终应用不包含 React Native、Hermes 或 WebView。
- 旧自定义源脚本是 JavaScript，兼容它们需要脚本引擎。采用“Kotlin 原生宿主 + 内嵌 QuickJS 脚本运行时”，宿主能力全部原生实现。
- 不内置播放 URL 或第三方自定义源脚本。
- 应用身份与发布签名独立于旧版；旧数据通过备份导入或同步迁移。
- 播放 URL 仍由活动自定义源提供；内置五平台搜索适配器只负责元数据检索，不内置或下载第三方自定义源脚本。

## 上游与许可

本项目是 [LX Music Mobile](https://github.com/lyswhut/lx-music-mobile) 的原生重构，源码基线来自 [`Selwiro/lx-music-android`](https://github.com/Selwiro/lx-music-android)。

- 许可证：[LICENSE](LICENSE)（Apache License 2.0）
- 保留的原上游 README 与补充条款：[`legacy-rn/README.md`](legacy-rn/README.md)
- 归属说明：[NOTICE](NOTICE)
