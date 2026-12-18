# core:script

旧版 LX Music 自定义源脚本的 Kotlin 原生宿主。模块内嵌 QuickJS 只负责执行用户 JavaScript；网络、加解密、线程、事件与生命周期都由原生代码实现。

## 当前实现

- `LegacyScriptSource`：加载一个 `ScriptDescriptor`，执行旧版 preload 脚本与用户脚本，等待 `inited` 事件，然后可按 `source`/`quality` 调用 `musicUrl` 动作。
- `ScriptCrypto`：提供旧 preload 使用的 Base64、MD5、AES、RSA 辅助能力。
- `user-api-preload.js`：来自上游 `legacy-rn/android/app/src/main/assets/script/user-api-preload.js` 的兼容脚本；保留原内容以便核对，未重写其中的协议语义。
- 网络桥接使用 OkHttp：脚本的 `lx.request(url, options, callback)` 会经原生线程发请求，再回填 `statusCode`、`statusMessage`、`headers`、`body`；JSON 响应体会尝试解析为对象，其他情况保留字符串。

## 最小使用方式

`LegacyScriptSource.open(...)` 与 `resolveMusicUrl(...)` 是阻塞 API，应从后台线程调用，不能从脚本回调所在的 JavaScript 线程调用。

```kotlin
LegacyScriptSource.open(context, descriptor).use { source ->
    val url = source.resolveMusicUrl(
        source = "kw",
        quality = "128k",
        musicInfo = buildJsonObject { put("songmid", "123") },
    )
}
```

## M0 验证范围

已由 `core/script/src/androidTest/.../LegacyScriptSourceTest` 在 Android 14（API 34）arm64 模拟器上验证：

1. 使用旧版 preload 的脚本发送 `inited`，声明 `kw` 源、`musicUrl` 动作与 `128k` 音质后，由 Kotlin 宿主读取能力。
2. 脚本通过 `lx.on(EVENT_NAMES.request, ...)` 接收原生请求，调用 `lx.request` 访问本地 MockWebServer；原生 HTTP 结果回到 JavaScript Promise，最终由 Kotlin 拿到测试播放 URL。
3. 脚本显式 reject 时，错误信息能传回 Kotlin 调用方。
4. 脚本不发送 `inited` 时，加载按配置超时并失败。

运行：

```bash
./gradlew :core:script:connectedDebugAndroidTest
```

需要已启动的 Android 设备/模拟器。

## 兼容边界与已知缺口

以下能力**尚未验证或尚未实现**，进入 M1 前必须继续处理：

- 尚未使用真实第三方自定义源脚本做回归；当前只证明旧 preload 协议的最小路径可运行。
- `formData` 未实现；`binary` 请求/响应未实现。POST、普通 form 与 JSON body 已有路径，但缺少完整测试。
- 旧脚本常用的完整加密工具组合、Cookie/重定向、压缩响应、取消语义和大响应处理尚未逐项对照上游行为。
- 定时器由原生调度，但脚本无限循环/死循环没有强制中断 API；当前只能依赖脚本可信度和 `initTimeoutMs`/请求超时，不能把它当成安全沙箱。
- 尚未验证加密算法测试向量，也未用真实脚本验证超时、取消、Header 大小写和多来源切换。
- 尚未接入 Hilt、UI 或播放器；`LegacyScriptSource` 是 M0 原型 API。

## 原生库与 16 KB 页大小

- 依赖：`wang.harlon.quickjs:wrapper-android:3.2.3`
- 选择 3.2.3 而非旧版 2.4.0：2.4.0 的 ELF `PT_LOAD` 对齐为 `0x1000`；3.2.3 的 `arm64-v8a`、`armeabi-v7a`、`x86`、`x86_64` 均为 `0x4000`（16 KB）。
- ABI：`arm64-v8a`、`armeabi-v7a`、`x86`、`x86_64`。
- 功能包已包含四个 ABI 的 `libquickjs-android-wrapper.so`。
- 对 debug APK 执行 `zipalign -c -P 16 -v 4 app-debug.apk` 验证通过。

## 线程与资源约束

- 每个 `LegacyScriptSource` 拥有一个专用 JS 线程和定时器线程；`QuickJSContext` 只在 JS 线程访问。
- OkHttp 回调、定时器事件都先切回 JS 线程再触碰上下文。
- 关闭时取消待处理 HTTP 调用、失败挂起请求、销毁 QuickJS 上下文；关闭后的异步回调不会继续调用上下文。
