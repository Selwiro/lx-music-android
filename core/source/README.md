# core:source

源中立的音乐源接口与平台适配器。当前 M0 只实现酷我（kw）搜索，不包含歌单、榜单、歌词、封面、评论和播放 URL 解析。

## 接口

- `MusicSource.searchMusic(query, page, limit)`：挂起函数，返回 `SearchPage`。
- `SearchPage`：源 ID、曲目列表、页码、每页数量、总数和 `hasMore`。
- `MusicTrack`：稳定曲目 ID（源 + 平台 ID）、歌名、歌手、专辑、专辑 ID、毫秒时长、封面 URL、可用音质。
- `AudioQuality`：`flac24bit`、`flac`、`wav`、`ape`、`320k`、`192k`、`128k`。
- 失败统一抛出 `MusicSourceException`；协程取消会取消底层 OkHttp 请求。

## KW 搜索适配器

`KwMusicSource` 移植自 `legacy-rn/src/utils/musicSdk/kw/musicSearch.js` 的搜索路径：

- 请求：HTTPS `https://search.kuwo.cn/r.s`，使用原搜索参数（`client=kt`、`all`、`pn=page-1`、`rn=limit` 等）；不再沿用上游的 HTTP URL。
- 响应：解析 `TOTAL` 与 `abslist`，曲目 ID 去掉 `MUSIC_` 前缀。
- 字段：`SONGNAME`/`ARTIST`/`ALBUM`/`ALBUMID` 做 HTML 实体解码，歌手中的 `&` 规范为 `、`。
- 时长：`DURATION` 秒数转为毫秒。
- 音质：从 `N_MINFO`（缺失时回退 `MINFO`）解析 `bitrate`，映射 `4000→flac24bit`、`2000→flac`、`320→320k`、`128→128k`；结果按 `AudioQuality` 的高→低顺序排序。

当前边界：

- 尚未实现上游的重试/多次尝试语义；错误直接交给调用方处理。
- 尚未验证字段缺失、广告/提示条目、Cookie 和来源接口变更等全部异常形态。
- 尚未实现歌单、榜单、歌词、封面或评论。

## 测试

```bash
./gradlew :core:source:testDebugUnitTest
```

`KwMusicSourceTest` 使用 MockWebServer 固定夹具验证请求参数、两首歌曲解析、HTML 实体、歌手格式、时长、音质和失败路径，不依赖真实网络。

可选真实网络检查（默认跳过，不要放进 CI 门禁）：

```bash
LX_LIVE_SOURCE_CHECK=1 ./gradlew :core:source:testDebugUnitTest --tests '*KwLiveSearchTest*'
```
