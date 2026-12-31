# Melodi 双面播放

A 面保留原来的 `HomeActivity`、`MediaService`、AIDL 和系统 MediaPlayer，使用 `music_database`。B 面以本机 Minty 的 `dev_new_pipe_outune` 分支（97f38c7）为参考，入口是 `playbacks.second.view.MelodiSecMainPage`，使用 Media3 ExoPlayer 和独立的 Room 数据库 `song.db`。两面不共享队列、收藏和历史。

## 分流

`PlaybackSide.kt` 统一处理首页选择。当前工作区的 `recordReferrer()` 含临时调试调用，收到来源回调时会先执行 `selectPlaybacks()`。正常归因规则如下，任意一个条件成立后，MMKV 持久化 B 面选择。普通来源的后续回调不会把 B 改回 A。

- AppsFlyer 的 `af_status` 等于 `Non-organic`。
- `media_source` 包含 facebook 或 google，不区分大小写。
- `campaign` 包含 0006。
- 安装来源字符串包含 facebook、instagram 或 gclid，按上述顺序匹配并区分大小写。升级用户也读取 Melodi 之前保存的来源。

推送和远程配置沿用 `UserSegmentHelper`。开屏计时、配置回退和开屏广告关闭统一调用 `AppStart.enterHome()`。归因晚于首页时，在下次回到 A 面首页或重新打开应用时进入 B，并断开 A 面服务。B 面工具栏和桌面组件先进入首页，等播放器绑定完成再打开目标页。

## 后台关页与热启动

A、B 面统一使用 `GlobalMusApp` 的后台回调。每个主进程只处理前 50 次后台回调，距离上次安排关页不足 2 秒的回调也计数。满足条件时在主线程延迟 300 毫秒关闭全部 Activity。和 Minty 一样，提前返回前台不会撤销已安排的关页任务。见 [真机测试记录](playback-device-test.md)。

冷、热启动共用 Melodi 的 `AppStart`。进程存活且页面已关时，从桌面入口重新启动会走开屏。若上次切后台因频率限制保留了页面，从桌面返回可直接恢复。热启动广告位沿用 `musHotStart()`，能否展示还取决于广告加载与频控。

## B 面播放服务

连接管理参照 InterTune 的 [MediaControllerViewModel](https://github.com/ItzSkyeYT/InterTune/blob/e699371025a73bab1aad8cd517e33b135a456ab9/app/src/main/java/com/dd3boh/outertune/playback/MediaControllerViewModel.kt#L41-L141) 和 [MainActivity](https://github.com/ItzSkyeYT/InterTune/blob/e699371025a73bab1aad8cd517e33b135a456ab9/app/src/main/java/com/dd3boh/outertune/MainActivity.kt#L897-L903)。

- 首页进入 `onStart` 时创建 Media3 `MediaBrowser`，通过仅限本应用的会话命令取得播放器。进入 `onStop` 时释放浏览器或取消尚未完成的连接。
- Melodi 的全屏播放、收藏等页面是独立 Activity。首页仍显式启动 `MusicService`，子页面可在首页不可见时使用原有 `PlayerConnection`。返回首页时先移除旧监听、取消旧订阅，再创建新连接。首页销毁时释放所持连接。
- 服务用于初始化通知的控制器在连接完成后释放。退出播放页时移除该页面的播放器监听和收藏状态订阅。

## B 面常驻栏

`NotificationToolbarHelper` 按选面状态创建常驻工具栏。B 面的 `PlaybacksToolbar` 沿用 A 面的深色卡片和三色按钮，入口依次为搜索、曲库和收藏。三星 Android 14 及以上继续显示系统操作按钮。播放中的 Media3 媒体通知独立于常驻工具栏。

## 广告和统计

[B 面广告位表](../app/src/main/java/com/extraordinary/weaves/tendency/playbacks/ads/PlaybacksAd.kt) 集中管理 30 个场景。下表每行的横幅和进入插屏独立配置。首页进入使用 TopOn，其余 12 个页面使用普通插屏。位置参照 Minty 的 `97f38c7`，未使用它的广告 ID。

| B 面页面 | 横幅 | 进入插屏 | 暂用的 Melodi 配置 |
| --- | --- | --- | --- |
| 首页 | `HOME_BANNER` | `HOME_TOP_ON` | 首页 |
| 搜索历史 | `SEARCH_HISTORY_BANNER` | `SEARCH_HISTORY_INTER` | 搜索结果横幅、搜索插屏 |
| 搜索结果 | `SEARCH_RESULTS_BANNER` | `SEARCH_RESULTS_INTER` | 搜索结果横幅、搜索插屏 |
| 更多艺人作品 | `ARTIST_MORE_BANNER` | `ARTIST_MORE_INTER` | 艺人详情 |
| 歌单详情 | `PLAYLIST_BANNER` | `PLAYLIST_INTER` | 歌单详情 |
| 新发行 | `RELEASES_BANNER` | `RELEASES_INTER` | 专辑详情 |
| 专辑详情 | `ALBUM_BANNER` | `ALBUM_INTER` | 专辑详情 |
| 心情和曲风 | `MOOD_BANNER` | `MOOD_INTER` | 风格详情 |
| 艺人详情 | `ARTIST_BANNER` | `ARTIST_INTER` | 艺人详情 |
| 队列 | `QUEUE_BANNER` | `QUEUE_INTER` | 队列 |
| 播放器 | `PLAYER_BANNER` | `PLAYER_INTER` | 播放器 |
| 历史 | `HISTORY_BANNER` | `HISTORY_INTER` | 曲目列表 |
| 收藏 | `FAVORITES_BANNER` | `FAVORITES_INTER` | 歌单列表 |

| 返回插屏 | 触发页面 | 暂用配置 |
| --- | --- | --- |
| `RETURN_ONE` | 参考项目匹配 `MainPlayer`。两边实际播放器均为 `SecPlayer`，返回时均不触发该组 | 第一组 |
| `RETURN_TWO` | 曲风、新发行、专辑、歌单 | 第二组 |
| `RETURN_THREE` | 队列、艺人、更多艺人作品 | 第二组 |
| `RETURN_FOUR` | 搜索历史、搜索结果、收藏、历史 | 第二组 |

首页返回时按顺序检查四组，使用首个符合限额且广告单元匹配的缓存插屏。无可用插屏时尝试首页缓存横幅，该次曝光后跳过补载。两者均不可用时显示原退出挽留弹窗。A 面的 `backTopOnInter()` 仍用于 A 面。

收到新场景 ID 后，把 `PlaybacksAd.kt` 中对应枚举项的第一个参数换成新 Long 值，并由服务端下发对应的开关、限额和广告单元。共享同一场景 ID 时也共享频控。冷、热启动广告继续使用原配置。联调时核对首页预载、各页展示、返回顺序和曝光归属，尤其检查搜索历史与结果、新发行与专辑是否按新 ID 分开计数。

B 面首次进入事件沿用 10009 和 Firebase 事件名 `app_minty`，通过 Melodi 的统计服务上报。服务端字段映射和广告展示需要联调确认。

## 验证

使用 JDK 17 运行 `bash gradlew :app:assembleDebug :app:testDebugUnitTest :corelib:test`。单元测试覆盖来源匹配、流地址过期、失败后的重试判定、B 面广告位和四组返回规则。线上接口测试保留原工程的忽略标记。
