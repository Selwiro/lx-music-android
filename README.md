# LX Music Native Android

Kotlin + Jetpack Compose + Material 3 的 LX Music Android 原生重构工程。

## 当前状态

- 应用 ID：`com.selwiro.lxmusic`（新应用身份，不覆盖安装旧版）
- 最低系统：Android 6.0（API 23）
- 编译/目标 SDK：compileSdk 37，targetSdk 36
- 当前为 **M0 阶段**：原生工程骨架、Material 3 主题和 4 个顶层入口已完成；播放、搜索等仍是原型/占位，不是可用音乐应用。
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
  src/main/res/              中文、繁体中文、英文字符串与启动资源
gradle/libs.versions.toml    版本目录
legacy-rn/                   旧 React Native 源码归档，不参与构建
```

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
