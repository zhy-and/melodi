# Melodi B 面与 Minty 差异核查

对照本机 Minty 的 `dev_new_pipe_outune` 分支 `97f38c7` 和 Melodi 的 `new_dev` 分支 `46ccca6`，含各自工作区未提交的源码。本轮复核分流、页面入口、播放与统计。广告位不在本轮范围内。

## 结论

**两个项目目前正常启动均直接进入 B 面。** 即使首次安装无来源、AF 未返回或返回 Organic，首页仍选 B。两个强制写入点都在 `src/main`，没有 `BuildConfig.DEBUG` 条件，按当前源码构建 Release 也会执行。

B 面的 15 个 Activity 均已注册，启动模式与参考版本一致。搜索、歌手、专辑、歌单、曲风、新发行、历史、收藏、队列和播放页面均有对应实现。差异主要集中在应用入口、首页与服务的连接方式、桌面组件和退出流程。之前的设备验证见 [B 面真机测试](playback-device-test.md)。

## AF 与安装来源分流

两边使用各自应用内的 MMKV 布尔值 `is_non_organic`，默认值为 false。启动时的实际顺序如下。

- Melodi 主进程在 [GlobalMusApp.kt](../app/src/main/java/com/extraordinary/weaves/tendency/application/GlobalMusApp.kt#L188) 读取缓存来源，缺失时传入空串。[PlaybackSide.kt](../app/src/main/java/com/extraordinary/weaves/tendency/PlaybackSide.kt#L21) 在判空前就执行 `selectPlaybacks()`，随后才初始化 AF。[AppStart.kt](../app/src/main/java/com/extraordinary/weaves/tendency/AppStart.kt#L193) 按标记选首页。
- Minty 在 `application/App.kt:329 → 146–155 → 162` 的初始化路径直接写入 true，然后启动 AF。`view/AppStart.kt:100` 读取此值。第 148 行的类似代码已注释，第 162 行仍有效。
- 两边均未发现普通归因、失败或超时把该值写回 false 的路径。**即使以后移除强制写入，已有 true 的安装仍会进 B**。验证自然量应区分全新安装与保留旧数据的升级安装。无法只凭该布尔值区分曾经强制进入与真实渠道命中。

### 单独看正常匹配条件

下表假设无历史 B 标记且排除两处强制写入。任一条件满足就选 B，全部未命中才留在 A。两边都没有要求 `is_first_launch`，也不要求多个字段同时命中。

| 输入 | 两边共同条件 | 容易误判的情况 |
| --- | --- | --- |
| AF `af_status` | 严格等于 `Non-organic` | `non-organic` 单独不能命中 |
| AF `media_source` | 包含 `facebook` 或 `google`，忽略大小写 | Minty 额外写的 `googleadwords_int` 已被 `google` 覆盖。即使状态为 Organic，渠道含 Google 也会命中 |
| AF `campaign` | 包含 `0006` | `ad-0006-us` 可以命中 |
| Play Install Referrer | 区分大小写，按 `facebook`、`instagram`、`gclid` 顺序匹配子串 | 单独的 AF 渠道 `instagram` 不能命中，但来源串含小写 `instagram` 可以 |

推送和远程配置使用独立的 `UserSegmentHelper.segmentForRefer()`。例如只有 `utm_source=other` 时，推送可标为 paid，播放的来源条件不命中。推送分组不能用来统计实际进入 B 面的人数。

### 同样的匹配条件下，哪些情况会出现差异

| 场景 | Melodi | Minty |
| --- | --- | --- |
| 仅有旧安装来源，无 B 标记且本次没收到回调 | 启动重新判断本地缓存，命中可进 B | 选面代码未重判旧来源，依赖新回调 |
| AF 监听 | SDK 6.16.2，`init` 传监听器后 `start` | SDK 6.17.5，先 `start` 再注册监听器。实际回调是否有时间差需实测 |
| 字段类型异常 | 各字段用 `as? String`，异常字段按缺失处理，继续判断 | `as String?` 失败会跳到整个回调的 catch。若 `af_status` 为数字，后续 Google 来源可能未被判断 |
| A 首页已显示才收到有效归因 | 创建或恢复 A 首页时立即转 B，保留 extras。首次标记 B 还刷新组件和运行中的工具栏 | 恢复 A 首页时显示加载层，约 2 秒后用新 Intent 转 B，未复制 extras |
| 快捷入口遇到开屏提前结束 | 超时和提前结束统一走 `enterHome()`，转发播放器及组件请求 | 计时路径转发请求，`MintyApi.kt:571`、`SpeMintyTools.kt:657` 两处直接启动首页，未携带请求 |

两边都没有在 AF 回调里强行切换当前前台页面。假设移除强制写入，若回调在普通启动的第 12 秒才到，且没有提前结束或权限等待，Melodi 的 10 秒计时可能已选 A，Minty 默认 15 秒计时仍可能选到 B。

### 首次进入 B 的统计

两边在 B 首页恢复时调用 `pageBEventsUpload()`，使用事件 10009 和 Firebase 事件 `app_minty`。Melodi 的 [ApiStudios.kt](../app/src/main/java/com/extraordinary/interstings/studios/services/ApiStudios.kt#L294) 发送 `currentUserPage=online` 和原值字段 `mediaSource/campaign/afUser`。Minty 的 `media/library/manager/MintyApi.kt:223–239` 读取页面值 `minty`，使用 `mintyMediaSource/mintyCampaign/mintyAFUser`，字段值也拼接了前缀。Melodi 额外用 `pageBInFlight` 防止并发重复提交。

两边都可能在 AF 返回前成功上报并写入 `page_event_b=true`，之后收到归因不会自动重报该事件。分析渠道时应区分首页实际选择和首次上报时可用的归因数据。后端解析情况未验证。

## 用户能感知的差异

| 场景 | Minty | Melodi 现状与建议 |
| --- | --- | --- |
| 桌面组件和退出挽留 | 标题和歌手居中，绿色按钮和弹窗，组件点击进入播放器 | 两面共用 Melodi 带图标的横排信息区及紫色系弹窗。点击目标已分流。需要视觉一致时应只给 B 面增加独立布局和配色，保留 A 面。见 `res/layout/widget_music_player.xml`、`dialog_widget_exit_retain.xml`、`widget/WidgetEntryUi.kt:30`。 |
| 开屏与系统入口 | 启动页有专属主题及动画，正常倒计时读取 `lauch_time`，默认 15 秒。声明音乐应用类别、音乐播放器和 VIEW 等入口 | 沿用 Melodi 启动页，常规倒计时 10 秒，清单启动页只声明 MAIN 和 LAUNCHER。部分系统音乐入口匹配范围不同。两边广告回调都可能提前结束计时。见 `AppStart.kt:186` 和两边的 `AndroidManifest.xml`。 |
| 归因晚到 | 本地首页恢复时检测到 B 资格，会显示加载层，约 2 秒后跳转 | `HomeActivity.kt:653` 在创建或恢复时直接转入 B。若用户一直停留在已显示的 A 首页，单独收到归因回调不会立即跳转。两边在这个场景都依赖后续生命周期事件。Melodi 还会读取升级前保存的安装来源。 |
| 切后台后返回 | `application/App.kt:282` 的后台回调在次数和时间限制内延迟约 300 毫秒关闭页面 | 已按 Minty 调整 A、B 两面，在 `GlobalMusApp.onBackground` 中按 `BackgroundClosePolicy` 安排关页。300 毫秒内返回前台仍可能关掉刚恢复的页面，已在真机复现。 |
| 通知栏搜索和收藏 | 直接启动目标页 | `playbacks/runtime/PlaybacksToolbar.kt:56` 经 singleTask 首页，等播放器连接完成再打开目标页。冷启动可以先有播放器，热启动可能清掉首页上方的详情页，返回路径会变。建议保留冷启动保障，单测热启动返回栈。 |
| 首页绑定服务 | 首页每次开始时绑定，停止时解绑 | 后续已按 [InterTune 的连接周期](playback.md#b-面播放服务) 调整。首页开始时创建 MediaBrowser，停止时释放，重新建立播放连接前清理旧监听和订阅。 |
| 首页返回 | 检查四组返回广告位限额，返回时使用缓存横幅会跳过下一次补载 | 已改为检查四组返回位置，返回时取出的首页缓存横幅不自动补载。新 ID 下发前第二至第四组共享限额。广告位映射见 [播放接入说明](playback.md)。 |

## 按要求保留的差异

- A 面继续使用现有 MediaPlayer、AIDL 和原有数据库。B 面使用 Media3 ExoPlayer 和独立 Room 数据库。当前工作区的 `PlaybackSide.recordReferrer()` 有临时强制 B 面的调试调用，详见[分流说明](playback.md#分流)。
- 共用启动页、应用图标和隐私地址保持不变。B 面首页、搜索、详情、播放控件、弹窗及加载动画已改用 Melodi 风格。常驻工具栏沿用 A 面卡片样式，保留搜索、曲库和收藏入口。
- 首次 B 面事件沿用 10009 和 Firebase 事件名 `app_minty`。Melodi 采用自己的请求结构，`currentUserPage` 取值为 `online`，与参考工程的 `minty` 有别。服务端是否按预期识别还需核对。A 面未增加 Minty 的 `app_local` 上报。
- Melodi 原生广告按钮使用广告自身文案。Minty 支持配置覆盖按钮文字。推送的文案、图标与轮播规则也有差异，这些按业务配置保留。

## 稳定性风险

以下是源码检查发现的风险，尚未在本次检查中复现故障。

1. **切面期间的旧播放状态**。A 面的 `notification/localpush/PlaybackBridgeReceiver.kt:10` 无条件写入桌面组件和播放推送状态，B 面的 `playbacks/service/MusicService.kt:592` 也写入同一状态。若断开 A 后仍有在途广播，可能短暂覆盖 B。应按当前实际播放服务归属验证，避免只依赖可能提前变化的归因标志。
2. **进程回收后直接恢复子页面**。B 面播放器和详情页依赖首页静态连接。系统直接恢复子页面时，首页未必已创建。`SecPlayer.kt:455` 在连接为空时直接跳过订阅。此依赖在两边都存在。
3. **反复打开播放器**。初查时两边都创建独立协程作用域并注册匿名监听。Melodi 后续改为随播放页生命周期收集收藏状态，销毁时移除播放器监听。
4. **首页反复断网重试**。两边的 `HomeViewModel.kt:126` 将错误状态设为 true，却没有在下一次加载时重置。连续失败可能不会再次触发界面更新。首页还在 `homePage.collect` 内长期收集 `explorePage`，第一次成功后可能无法继续接收新的首页内容。见 `MelodiSecMainPage.kt:337、362、383、500`。

## 本轮验证

- 对照两个清单，映射包名和产品名后，15 个 B 面 Activity 的名称和启动模式一致。统一产品名后，`corelib` 的 77 个 Kotlin 文件和 `klib` 的 20 个 Kotlin 文件一致，12 个 Room schema 对应。Melodi 多出 `MediaControllerViewModel.kt`。Minty 首页直接绑定服务，Melodi 通过 MediaBrowser 获取 Binder。Melodi 的播放页在销毁时移除播放器监听，重新订阅收藏时取消旧任务。
- 使用临时 Kotlin 程序提取两边的匹配和启动写入代码，以内存存储替代 MMKV，省略 Android UI 刷新。462 组 AF 字符串或缺失字段组合结果一致，其中 342 组命中。12 组安装来源判断一致。带上启动写入后，12 组在 AF 回调前和收到 Organic 后均为 B。另测数字状态配合 Google 渠道，单独执行回调时结果不同。未修改两个项目的分流代码。
- 在 Melodi 重跑 `bash gradlew --offline :app:testDebugUnitTest --rerun :corelib:test --rerun`，应用 46 项通过，corelib 1 项通过、13 项跳过。已有 `PlaybackAttributionTest` 只测试匹配函数，不能据此断言自然量实际进入 A。此次未接入真实 AF、安装商店或服务端，也未做 Release 包或真机回归。

## 历史核查记录

- 统一名称及包路径后，`corelib` 的 77 个和 `klib` 的 20 个主源码文件内容相同。移除包声明、导入、注释行和空白，并映射广告接口及资源名称后，`second` 中 44/45 个文件的方法主体一致，例外为首页。`service` 中 10/11 个文件一致，例外为加入分流保护和图标替换的 MusicService。上述计数为初查结果，早于 InterTune 连接管理调整。此比较无法证明运行时依赖行为完全相同。
- 28 个数据库源码文件对应，12 个 Room schema 内容逐个一致。初查时 37 个由 B 面页面和共享控件引用的布局均有对应文件，后续界面已重新设计。检查未做截图逐像素比较。
- 本次重新运行应用单元测试 31 项和 corelib 客户端序列化测试 1 项，全部通过。上轮 Android 13 真机验证覆盖了两面启动、服务连接、部分页面、快捷入口参数及静音播放控制。
- 仍需实测真实归因延迟、系统回收、桌面组件实际放置、线上歌曲播放、弱网重试、服务端统计以及混淆后的 Release 包。静音播放只能验证播放器控制，不能证明线上歌曲可播。
