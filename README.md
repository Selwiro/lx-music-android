# LX Music Native Android

Kotlin + Jetpack Compose + Material 3 的 LX Music Android 原生重构工程。

## 当前状态

- 应用 ID：`com.selwiro.lxmusic`（新应用身份，不覆盖安装旧版）
- 最低系统：Android 6.0（API 23）
- 编译/目标 SDK：compileSdk 37，targetSdk 36
- 当前为 **M0 阶段**：原生工程骨架、Material 3 主题、4 个顶层入口、QuickJS 自定义源运行时、Media3 后台播放原型和 KW 搜索适配器已完成；搜索/播放界面仍为占位，不是可用音乐应用。
- 旧 React Native 源码保留在 [`legacy-rn/`](legacy-rn/) 供迁移对照，不参与 Gradle 构建。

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

`minSdk 23` 约束下的依赖选择：

- Navigation Compose 使用 `2.9.8`；`2.10.x` 要求 minSdk 24。
- Core KTX 使用 `1.19.1`；`1.20.0` 要求 minSdk 24。
- 后续如引入要求 minSdk 24 的库，需先确认最低系统版本决策。

## 本地构建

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

本项目在 `gradle.properties` 中使用 `kotlin.compiler.execution.strategy=in-process`，以避免独立 Kotlin 编译守护进程；CI 使用同一配置。

CI 配置见 [`.github/workflows/android.yml`](.github/workflows/android.yml)。

## 当前目录

```text
app/                         原生 Android 应用
  src/main/kotlin/
    com/selwiro/lxmusic/
      MainActivity.kt
      LxMusicApplication.kt
      ui/LxMusicApp.kt       Material 3 外壳、导航、迷你播放条占位
      ui/navigation/         4 个顶层目的地
      ui/theme/              Material 3 主题与动态取色
      playback/PlaybackService.kt
                             Media3 MediaSessionService 播放原型
  src/main/res/              中文、繁体中文、英文字符串与启动资源
  src/debug/assets/smoke_tone.wav
                             仅调试包包含的播放验证音频
core/script/                 QuickJS 自定义源脚本运行时（Kotlin 宿主）
core/source/                 源中立接口与 KW 搜索适配器
gradle/libs.versions.toml    版本目录
legacy-rn/                   旧 React Native 源码归档，不参与构建
```

## M0 验证

### QuickJS 自定义源脚本

- `./gradlew :core:script:connectedDebugAndroidTest`
- Android 14（API 34）arm64 模拟器：3 个仪器测试通过。
- 覆盖：旧版 preload 初始化、`kw`/`musicUrl`/`128k` 能力声明、脚本经原生 OkHttp 桥访问测试服务器并返回播放 URL、脚本 reject 的错误回传、未初始化时的加载超时。
- 详细边界见 [`core/script/README.md`](core/script/README.md)。

### Media3 后台播放

- `./gradlew :app:connectedDebugAndroidTest`
- Android 14（API 34）arm64 模拟器：1 个仪器测试通过。
- 覆盖：`PlaybackService` 提供 Media3 会话；播放本地 smoke 音频后按 Home 切到后台仍保持播放；系统媒体通知出现且带媒体操作；暂停、继续、停止；清理通知。
- `PlaybackService` 使用 `ExoPlayer`、音频焦点处理、`handleAudioBecomingNoisy`、唤醒模式和 Media3 默认通知；清单包含媒体播放前台服务权限和 `MediaButtonReceiver`。
- 运行时 `POST_NOTIFICATIONS` 授权流程尚未接入 UI；测试通过 UiAutomation 授权。实际界面触发播放和队列解析属于 M1。

### KW 搜索适配器

- `./gradlew :core:source:testDebugUnitTest`
- 固定夹具测试 4 个通过、1 个可选真实网络测试默认跳过；覆盖请求参数、两首歌曲解析、HTML 实体、歌手分隔、时长、音质与 HTTP/响应失败。
- 2026-12-18 手动执行 `LX_LIVE_SOURCE_CHECK=1 ./gradlew :core:source:testDebugUnitTest --tests '*KwLiveSearchTest*'` 通过：返回 2 条，`total=3292`，首条为“发如雪 - 周杰伦”。
- 真实网络测试默认跳过，不进入 CI 门禁。接口和边界见 [`core/source/README.md`](core/source/README.md)。

## 设计边界

- 最终应用不包含 React Native、Hermes 或 WebView。
- 旧版自定义源脚本是 JavaScript，兼容它们需要脚本引擎。采用“Kotlin 原生宿主 + 内嵌 QuickJS 脚本运行时”，宿主能力全部原生实现。
- 不内置播放 URL 或第三方自定义源脚本。
- 应用身份与发布签名独立于旧版；旧数据通过备份导入或同步迁移。

## 上游与许可

本项目是 [LX Music Mobile](https://github.com/lyswhut/lx-music-mobile) 的原生重构，源码基线来自 [`Selwiro/lx-music-android`](https://github.com/Selwiro/lx-music-android)。

- 许可证：[LICENSE](LICENSE)（Apache License 2.0）
- 保留的原上游 README 与补充条款：[`legacy-rn/README.md`](legacy-rn/README.md)
- 归属说明：[NOTICE](NOTICE)
