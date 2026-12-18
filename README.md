# LX Music Native Android

Kotlin + Jetpack Compose + Material 3 的 LX Music Android 原生重构工程。

## 当前状态

- 应用 ID：`com.selwiro.lxmusic`（新应用身份，不覆盖安装旧版）
- 最低系统：Android 6.0（API 23）
- 编译/目标 SDK：compileSdk 37，targetSdk 36
- 当前完成 **M1 第一迭代（M1.1）**：KW 搜索、自定义源管理、搜索曲目经自定义源解析 URL 并用 Media3 播放单曲，以及基础播放页。
- M1 其余部分、M2/M3 能力尚未实现；当前仍不是功能完整的音乐应用。
- 旧 React Native 源码保留在 [`legacy-rn/`](legacy-rn/) 供迁移对照，不参与 Gradle 构建。

### 已实现

- 4 个 Material 3 顶层入口：搜索、歌单、排行榜、我的；歌单/排行榜仍为占位。
- KW 搜索 UI：输入与 IME 搜索、加载/错误/空状态、结果卡片、分页“加载更多”。
- 自定义源管理：文件选择器导入、粘贴导入、头部注释元数据解析、本地持久化、活动源切换/删除、QuickJS 加载与能力展示、错误重试。
- 单曲播放链路：搜索结果点击 → 活动自定义源 `musicUrl` → 解析 URL → Media3 `PlaybackService`；无活动源、源不支持、无共同音质、解析/播放错误展示。
- 迷你播放条与“正在播放”页：显示当前曲目/歌手/专辑、播放/暂停、解析中状态和错误提示。
- 自定义源存储：`filesDir/custom_sources/` 下保存脚本与 `index.json`，脚本上限 1 MiB。

### 尚未实现

- 其余 4 个平台的搜索、歌单/排行榜读取、自建播放列表、本地音乐、歌词、评论、同步、备份导入导出、桌面歌词。
- 播放队列/自动下一首、跨源回退、URL 缓存、音质设置、定时、倍速、完整设置 UI。
- 真实第三方自定义源脚本的完整兼容回归，以及 `formData`、`binary` 等脚本桥能力。
- 运行时 `POST_NOTIFICATIONS` 权限请求 UI；手动/仪器测试通过 `UiAutomation` 授权。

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

- app 单元测试 21 个通过；core:source 固定测试 4 个通过，另有 1 个可选真实网络测试默认跳过。
- app 仪器测试 4 个通过；core:script 仪器测试 3 个通过。
- 仪器测试平台：Android 14（API 34）arm64 模拟器。

CI 配置见 [`.github/workflows/android.yml`](.github/workflows/android.yml)。CI 执行构建、单元测试和 lint；仪器测试目前需本地设备/模拟器。

## 当前目录

```text
app/                              原生 Android 应用
  src/main/kotlin/com/selwiro/lxmusic/
    MainActivity.kt / LxMusicApplication.kt
    data/search/                  搜索仓库（KW）
    data/source/                  自定义源脚本解析、文件存储、QuickJS 加载仓库
    data/playback/                曲目→脚本参数映射、MediaController 播放控制
    feature/search/               搜索 ViewModel / UiState
    feature/source/               自定义源管理 ViewModel / UiState
    feature/player/               播放状态 ViewModel
    playback/PlaybackService.kt   Media3 MediaSessionService
    ui/                           Material 3 外壳、主题、搜索/音源/播放/我的页面
  src/main/res/                   中文、繁体中文、英文字符串、图标
  src/debug/assets/smoke_tone.wav 仅调试包的播放验证音频
core/script/                      QuickJS 自定义源运行时（Kotlin 宿主）
core/source/                      源中立搜索接口与 KW 适配器
gradle/libs.versions.toml         版本目录
legacy-rn/                        旧 React Native 源码归档，不参与构建
```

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
- 单曲播放目前不包含队列、自动下一首和跨源回退；这些能力在 M1.2 实现，不把当前临时流程当作最终队列架构。

## 上游与许可

本项目是 [LX Music Mobile](https://github.com/lyswhut/lx-music-mobile) 的原生重构，源码基线来自 [`Selwiro/lx-music-android`](https://github.com/Selwiro/lx-music-android)。

- 许可证：[LICENSE](LICENSE)（Apache License 2.0）
- 保留的原上游 README 与补充条款：[`legacy-rn/README.md`](legacy-rn/README.md)
- 归属说明：[NOTICE](NOTICE)
