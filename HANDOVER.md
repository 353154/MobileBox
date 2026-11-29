# MobileBox 交接与开发维护文档

## 新机器怎么用这份文档（先看这里）

本节由 `353154/mobilebox-handover` 仓库维护，该仓库与本工程 clone 在同一父目录下。

1. **拿凭据**：`mobilebox-handover` 仓库根目录的 `secrets/local.properties` 里有可直接使用的
   `TMDB_TOKEN` 与 `DEFAULT_SUB_URL`，复制到本工程根目录的 `local.properties` 即可；
   或直接运行该仓库的 `tools/bootstrap.sh`，它会自动完成并补上本机 `sdk.dir`。
   clone 私有仓库与推送所用的 GitHub PAT 在同目录的 `secrets/github-token`。
2. **配环境**：依赖清单、构建、装机命令与常见报错见该仓库的 `QUICKSTART.md`。
3. **自检**：该仓库的 `tools/doctor.sh` 只读检查目录布局、相对路径、凭据与订阅源连通性。

### 文档同步规范（强制）

本文件与 `CHANGELOG.md` 在 MobileBox 仓库和 `mobilebox-handover` 仓库各存一份，是**镜像关系**。
任何一边改了，另一边必须立刻跟上并推送到 GitHub —— 否则新机器 clone 到的是旧版本，比没有文档更误导。

**改完文档必须做的事**（在 `mobilebox-handover` 仓库根目录执行）：

```bash
./tools/sync.sh --push
```

它从同级的 `MobileBox` 仓库复制 `HANDOVER.md`、`CHANGELOG.md` 与 `docs/` 下四个文档，
自动把家目录绝对路径（`/Users/…`）改写成相对路径，检查残留，然后提交并推送。

| 改了什么 | 要做什么 |
|---|---|
| `HANDOVER.md`、`CHANGELOG.md`、`docs/*.md` | 在 `mobilebox-handover` 里跑 `./tools/sync.sh --push` |
| `mobilebox-handover` 的 README / QUICKSTART / secrets / tools | `git add -A && git commit && git push` |

**不要手工复制文件**——手工复制必然漏掉路径改写，换台机器后全是指向原机器家目录的死链。

> `docs/` 下四个文档只存在于 `mobilebox-handover` 仓库（MobileBox 的 `.gitignore` 忽略了 `/docs/`）。
> 本文件里的路径引用统一写成 `../../MobileBox/...`，前提是两个仓库 clone 在同一父目录。

---

> **文档版本**：v3.46（11-29 架构治理轮：41 个批次 B1–B40 已**合入 `main` 并推送到 origin**，`6892f98..3d067e2`。11-09 19:53 那轮「已提交代码全部验收通过」的结论适用于 `main` 上的代码；**本轮新增代码尚未经用户真机验收**，只有构建闸门与测试网背书。P2 批次2 弹幕/浮窗、批次3 DLNA/双核仍未开工。本轮变化见**第十三章**）
> **更新时间**：2026-11-29
> **分支**：`main`（治理在隔离 worktree `~/Documents/MobileBox/.claude/worktrees/arch-governance` 的分支 `worktree-arch-governance` 上完成，收尾时快进合入）｜ **远端**：`https://github.com/353154/MobileBox.git`（私有仓库 Private）
> **当前规模**：97 个 Kotlin 主源码文件（约 29.3k 行）；17 个 JVM 测试类 + 4 个仪器化测试类
> **本轮验证绿线**：127 个 JVM 用例、21 个真机仪器化用例、13 条架构规则（`verifyArchitecture`）、Debug 与 Release Kotlin 编译全通过
> **安全声明**：MobileBox 远端仓库代码纯净无任何内置配置/私有 Token，凭据仅在本地 `local.properties` 自用注入或在 App 内由用户自行配置。跨机取用的凭据副本存放于 mobilebox-handover 私有仓库的 `secrets/` 下（见本文档开头的上手说明）。
> **真机验证**：`CPH2723`（Android 17 / arm64-v8a，设备号 `3B1F67EA9BBUHK76`）

本文档面向「接手继续开发的人或 Agent」。

> **【开工前必做 —— 用户 2026-11-07 明确要求】** 每个接手的 Agent 在**动手改任何代码之前**，必须先向用户**书面汇报**三件事：
> 1. **你读到的当前进度**——读了哪些文档（本文件、`.workbuddy/memory/MEMORY.md`、当日日志、`docs/REFACTOR_ROADMAP.md`），代码现状与你的理解是否一致；
> 2. **遗留问题清单**——第十二章「已知问题」里哪些还没解决、哪些是未验收状态、工作区是否有未提交改动（`git status`）；
> 3. **你打算做什么、不动什么**——让用户有机会纠正方向，再开工。
>
> 汇报完等用户确认再动手。不要读完文档直接开干。

> **【2026-11-29 架构治理轮 · 先读这条再读第二章】**
> 11-28~11-29 在隔离 worktree 上做了一轮架构治理（B1–B40，41 个独立提交，**已快进合入 `main` 并推送**），**大量文件位置变了、几个大文件被拆开、若干死代码被删**。本文件第二～十二章记的是治理**之前**的形态与踩坑经验，经验仍然有效，但**路径与文件职责要以第十三章和 [`engineering/ARCHITECTURE.md`](engineering/ARCHITECTURE.md) 为准**。判断「某个类现在在哪」，先看第十三章的目录变化表，不要按第二章的旧路径去找。

**第四章（详情页）与第五章（转场/3D 定案）是踩坑最多的部分，动这两块之前必须先读完**，里面每一条负面清单都是真实回归过的。

---

## 一、项目速览

基于 **Jetpack Compose + Material 3 + Media3 (ExoPlayer)** 的原生竖屏影视客户端，数据侧直连 TVBox 订阅源（JSON 配置 → 站点规则 → 列表/详情/播放地址）。

| 维度 | 现状 |
| :--- | :--- |
| UI | 单 Activity + Compose + Navigation，五大 Tab（首页/分类/直播/设置/我的）由 `HorizontalPager` 承载；搜索页与详情页是独立路由 |
| 主题 | 默认 / 动态取色 / 自定义 HSV 色盘，深浅双模式，`DataStore` 持久化。深色 `background #0D1117` / `surface #161B22`，浅色 `background #F2F2F7` / `surface #FFFFFF`（`AppTheme.kt` 为准，文档旧版写的 `#0E121A` 是错的） |
| 播放 | **Media3 ExoPlayer 单内核**。点播已在详情页内做**原地播放**（不跳独立播放页，见 10.4）；直播 / 横屏与点播共用同一个 `MobileVideoPlayer` 层，按带默认值参数接入。旧的独立播放页壳 `PlayerDetailScreen` 是永不可达死链，**14:05 已删除**（见 8.43；历史章节里「直播 / 横屏仍用 PlayerDetailScreen」的描述全部作废）。全屏手势（亮度/音量/Seek/双击暂停）+ 画中画 PiP 见第十章。设置页「播放设置」卡片里只有**画中画小窗**与**后台播放**两个真开关（`PlaybackSettings`，见 8.10）；内核**不可配置**，设置页不再有任何内核相关条目（假开关与只读行均已删除，见已知问题 1） |
| 直播 | 频道分组 + 静音预拉流高斯模糊预览 + Bing 动态壁纸 + EPG 节目单 + 同频道多线路自动切换 |
| 数据 | 纯客户端直连，无后端；`TvBoxParser` 解析订阅，`TvBoxRepository` 统一状态源 |
| 依赖注入 | Hilt |

---

## 二、模块地图

| 路径 | 职责 | 注意点 |
| :--- | :--- | :--- |
| `MobileBoxApp.kt` / `ui/main/MainActivity.kt` | 应用入口、Hilt、Edge-to-Edge | — |
| `ui/main/AnimatedMainScreen.kt` | **五大 Tab 容器**（Pager + 底栏 + 各页组合） | 底栏图标自绘、跨 Tab `scrollToPage`、直播页所有状态都在这 |
| `ui/navigation/AppNavigation.kt` | `NavHost` + `SharedTransitionLayout` + detail 路由 | 转场时长统一 280ms；`DisposableEffect` 维护 `SharedPosterTransition.activeKey` |
| `ui/components/StandardPosterCard.kt` | **全局唯一海报卡片** | 3D 视差 + `sharedBounds` + `parallaxWeight` 抑制，层级结构不可随意调整 |
| `ui/components/ParallaxEffect.kt` | 陀螺仪角度（相对握持基线）+ 应用级常驻监听 | 见 7.3 |
| `ui/components/PosterTone.kt` | 海报明暗采样，决定叠在海报上的字色 | 见第六章 |
| `ui/detail/MovieDetailScreen.kt` | **详情页（A/B 层级 + 整屏遮罩 + 交错入场 + 原地播放状态机 + 播放源自动接力）** | 全项目最敏感的文件，改之前读第四章与 10.4 / 10.5 |
| `ui/search/SearchScreen.kt` | 全站搜索页（页面本体，治理轮拆成 11 个文件后只剩 512 行） | **刻意不自动聚焦**，原因见 8.4；输入框 / 结果卡 / 空态 / 骨架等已按职责拆出，见第十三章 |
| `ui/components/StandardPullToRefreshBox.kt` | 自研下拉刷新（内容跟手位移） | 不要换成 M3 `PullToRefreshBox` |
| `ui/components/ImageUrlCompat.kt` | 图片 URL 降级 + 失败重试 | 采集站 CDN 只支持 http |
| `ui/components/LiveStreamPreview.kt` | 直播静音预拉流 + 实时模糊 | TextureView（SurfaceView 无法被 Compose 模糊） |
| `ui/components/BingWallpaper.kt` | 5 张 Bing 壁纸缓存 + 轮播 + Ken Burns + `AmbientBackdrop`（海报模糊 / 壁纸回落） | 首帧回调后淡出；氛围底只覆盖视频下方，见 10.4 |
| `ui/components/NavGlyphIcon.kt` | 5 枚自绘底栏图标（线框/实心双态） | 线宽统一靠这里 |
| `ui/components/HorizontalScrollFadingEdge.kt` | 横向滚动双向渐隐 | 按可滚方向动态 |
| `ui/player/MobileVideoPlayer.kt` | **点播/直播播放层**：ExoPlayer 封装 + 直播多线路自动切换状态机 + 全屏手势 + 手势 HUD + 加载态 / 失败上报 + P2 截图入口与时移回看行 | 切换相关状态不能 `remember(streamUrl)`，见 3.1；手势性能结构见 10.1；新增 4 个受控参数与判重坑见 10.5；`isCurrentMediaItemSeekable` 对 IPTV 会假阳性，必须实测校验，见 8.44 |
| `ui/player/PipController.kt` | 画中画状态与参数（playerActive / 画面比例 / visibleRoute 校验） | 见 10.2 |
| `ui/player/PlayerModels.kt` | 播放数据模型：`VideoEpisode` / `VideoRoute` / `VideoDetailData` | `VideoRoute.displayName()` 是播放源名称唯一出口；`VideoDetailData` 被解析层 / 仓库 / 观影记录 / 详情页广泛引用，**不可删**。`createFromMovie()` 是详情页「查无任何数据」时的兜底 mock，属既有行为，未动 |
| `ui/player/VideoFrameCapture.kt` | **P2 播放截图**：`PixelCopy` 抓 `PlayerView` 的 Surface 存相册 `Pictures/MobileBox` | **绝不要改成 `surface_type = texture_view`**（会动已验收的比例 / 性能 / HDR 链路）；只抓视频帧，不含控制条 / HUD，见 8.44 |
| ~~`ui/player/PlayerDetailScreen.kt`~~ | **已删除**（14:05 全量收尾） | 旧独立播放页壳，唯一调用点在 `AnimatedMainScreen` 的永不可达分支；连同 `PlayerActionButton` 一并移除，见 8.43 |
| `data/tvbox/TvBoxParser.kt` | 订阅 JSON / M3U / XMLTV 解析 | EPG 三种格式都在这里 |
| `data/tvbox/TvBoxRepository.kt` | **唯一数据源**（列表/详情/EPG/全站搜索/选中站点） | `cacheInitialized` 保证 `initFromCache` 幂等，见 7.2；首启自动订阅见 8.5 |
| `data/watch/WatchStore.kt` | 追剧收藏 / 播放历史（**独立** `watch_prefs` DataStore + 共享 StateFlow） | 见 8.6；不要复用订阅或主题的 DataStore；`importBackup()` 是 WebDAV 合并的唯一写入口 |
| `data/settings/PlaybackSettings.kt` | 播放行为开关（画中画 / 后台播放，**独立** `playback_prefs` + `StateFlow` + 同步快照） | 见 8.10；MainActivity 前后台状态也走这里。**治理轮从 `data/watch` 移到 `data/settings`**（偏好类归一处），见第十三章 |
| `data/watch/WebDavConfig.kt` · `WebDavSync.kt` | WebDAV 配置（`webdav_prefs`）与同步内核（GET/PUT/MKCOL + Basic Auth + 并集合并） | 见 8.13；应用密码明文存本机 |
| `ui/components/StandardDialog.kt` | **全应用唯一弹窗容器**（`surface` + 6dp tonalElevation + 20dp 圆角） | 新增弹窗必须走 `StandardDialog` / `StandardDialogSurface`，别再写裸 `AlertDialog`，见 8.14 |
| `ui/components/WebDavSyncDialog.kt` | 云端同步弹窗（未配置展开表单 / 已配置只显摘要卡 + 三个同步动作） | 见 8.13 |
| `ui/profile/ProfileScreen.kt` | 「我的」页统计 / 收藏 / 历史，全部由真实播放记录推导 | `stats` 是可空覆盖入口，正常业务不传；时长口径见 8.7 / 8.11 |
| `ui/profile/WatchListScreen.kt` | 历史 / 追剧清单 / 在看共用的列表页（`WatchListType` 枚举 + `watchlist/{type}` 路由） | 只存最小展示字段，进详情前按片名现取线路，见 8.7 / 8.9 |

---

## 三、五大页面现状

- **首页**：双列 2:3 海报网格；下拉刷新内容跟手；程序化加载不显示顶部圈；3D 陀螺仪视差。
- **搜索**：首页顶栏放大镜进入；并发查所有站点、按片名跨站去重；点结果直进详情（搜索结果自带选集，无需再查详情接口）。
- **分类**：两级 FilterChip（分类/排序）+ 双层缓存（内存 + `TvBoxRepository`），返回 0ms 恢复。
- **直播**：分组 chips → 频道列表；右侧详情区静音预拉流并实时高斯模糊，加载期 Bing 壁纸轮播；**点播放按钮才开始播放**；EPG 有数据才显示，没有就整行不出现。同一频道配置了多条线路时**自动切换**（见 3.1）。
- **设置**：主题、色盘、3D 开关、播放行为（画中画小窗 / 后台播放）、云端同步（WebDAV）、订阅源管理。开关状态一律走 `StateFlow`（见 7.4 / 8.10）；左侧图标统一走 `SettingLeadingIcon`（24dp 占位 / 22dp 绘制）。生物识别隐私锁占位项已于 2026-11-07 删除（见 8.15）。
- **我的**：「全部观看」总时长 + 电影 / 剧集 / 直播三类分类时长（见 8.11）、历史观看 / 追剧清单 / 在看剧集三段同构卡片（见 8.9 / 8.11）。
- **搜索**（独立路由 `search`，不在 Tab 内）：首页顶栏图标进入，并发查询所有可搜索站点、按片名去重，结果 2 列网格复用 `StandardPosterCard`；从详情页返回保留上次结果、不重查、不弹键盘（见 8.4）。

### 3.1 直播多线路自动切换
`live.txt` / `live.m3u` 里同一个频道通常配了 3 条以上线路，`deduplicateGroups` 会把它们聚合成 `LiveChannel.urls`。播放器按这个顺序当备用源：

- 触发条件三条：`onPlayerError`（还有备用线路就直接跳，不弹错误面板）、**起播超时 9s**（握手成功、播放列表能拉到，但分片永远拉不下来 —— 播放器不报错只转圈，这是免费源最常见的失败形态）、**卡顿超时 12s**（出过画面后长时间停在 buffering）。全部试完才提示「所有线路均不可用（共 N 条）」。
- 切换后顶部弹胶囊「已切到线路 2/4 · 起播超时」，2.6s 自动消失；日志 `MB-LIVE`。
- `LiveSourceMemory` 记住每个频道上次播通的线路，下次进同台优先用它，省掉重复超时等待。
- **状态坑**：`onPlayerError` 注册在 `DisposableEffect(exoPlayer)` 里只注册一次。任何在回调里读写的状态都不能用 `remember(streamUrl)`（换台后对象被重建，回调会写到废弃的 State 上，表现为换台后重试/切换逻辑失灵）。新增状态一律不带 key，换台时用 `LaunchedEffect(streamUrl/activeSourceUrl)` 显式重置。
- **能力边界**：只能处理「超时 / 卡顿 / 报错」。**「能播但播错台」识别不了** —— 例如源里 `CCTV-1` 三条线路分别指向 `cctv14hd`/`cctv17hd`/`cctv12hd`（2026-11 实测，源方无可用 CCTV-1 用别的台占位），客户端没有依据判断画面内容，要查就去改源。
- `LiveBlurPreview`（右侧静音模糊预览）**仍只用第一条线路**，不参与切换；换台抽屉的「当前台」判断用的是 `channel.url`，也不受影响。

---

## 四、详情页规范（A/B 层级）

**这是用户逐帧对照参考视频定下的规范，不是个人审美，改之前先确认。**

### 4.1 A 层：只有海报
- 全屏固定海报（`fillMaxSize`，`ContentScale.Crop`，只裁左右，纵向完整），**零 `translationY`**，绝不随手势上移。
- `Alpha` 恒为 1，不做淡入淡出。
- 滚动时只做 `1.0 → 1.06` 的轻微放大（`graphicsLayer`，`p = scroll / heroHeight`）。
- 内层 `sharedBounds(key = "poster_{movieId}")`，`ResizeMode.ScaleToBounds()`，`clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(0.dp))`。
- **A 层不允许出现任何文字**（片名、年份、评分都属于 B 层）。

### 4.2 遮罩层：整屏均匀交叉淡入
- 一层全屏矩形，颜色取 `MaterialTheme.colorScheme.surface`，`drawBehind { drawRect(surface.copy(alpha = p)) }`，`p = scroll / (heroHeightPx * 0.65f)`。
- **浅色主题 = 整屏变白**；**深色主题 = 整屏压暗**。两者都是「均匀交叉淡入」，不是面板从下往上盖。
- 禁止写法：`Box(background(Black)).graphicsLayer { alpha = p }` —— 会把整层盖成不透明纯黑。

### 4.3 B 层：只有 Y 位移
- 独立 `fillMaxSize().verticalScroll()`，声明在遮罩之后，因此绘制在其上。
- 首块是 `height(heroHeight - statusBarTop)` 的**透明** Box（片名底部对齐），其后是简介 / 播放资源 / 演职人员 / 分类 / 预告片 / 剧照 / 操作行。
- 内容面板**完全透明**，不加任何背景。
- **顶部安全区（Step 2.3，2026-11-07 验收）**：B 层是全屏滚动视口，视口上沿原本就是 y=0，内容滚到顶会画进状态栏/挖孔。修法是**移动视口而不是移动内容** —— `Column` 加 `.padding(top = statusBarTop)`，同时首块高度减去同一个 `statusBarTop`，保证 `statusBarTop + (heroHeight - statusBarTop) = heroHeight`，片名位置分毫不动。
  - `statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()`，`enableEdgeToEdge()` 已开启，返回值含挖孔安全区；若某设备返回 0 会自动退回原样。
  - **反例**：只给内容加 padding 而不减首块高度 —— 片名整体下移、脱离海报底部，首屏就变形了。

### 4.4 禁止添加的装饰（都被用户明确要求删过）
铺满首块的黑阶、片名局部暗底、内容面板「透明→白」空间渐变、衔接暗色层、纯白硬切面板、随滚动加深的黑 Scrim、132dp 大留白、浮动按钮。这些都会切出水平硬边或脏灰带。

### 4.5 字色
- `LocalBTextColors`（`MovieDetailScreen.kt`）提供 `primary/secondary`。**必须是 `compositionLocalOf`（动态）而不是 `staticCompositionLocalOf`**：值随滚动每帧变化，静态版本会让所有读取者无条件整页重组；动态版本只重组真正读它的节点。
- **起点**由海报亮度决定（见第六章）：深色海报 → 白字；浅色海报 → 近黑字。
- **终点**跟随主题：`surface.luminance() > 0.5` → `BTextPrimary/BTextSecondary`（近黑/中灰），否则 `BTextPrimaryDark/BTextSecondaryDark`（近白/浅灰）。
- 中途 `lerp(起点, 终点, veilProgress)`。
- **压在固定浅底上的文字必须用固定 `BTextPrimary`**：`立即播放` 按钮（容器 `#E4E7EE`）、演职人员头像首字（固定莫兰迪底色）。跟随动态字色会在深色主题下变成白字压浅灰。
- 状态栏图标：浅色主题 `prefersDarkSystemBar || veil > 0.5`；深色主题 `prefersDarkSystemBar && veil < 0.5`（滚上去背景变暗必须换回浅色图标）。

### 4.6 交错式入场
- 时钟：`entrance: Animatable<Float>` 从 `0 → EntranceTotalMs` 线性推进，**缓动在各组切片内单独做**（避免双重缓动糊掉层次）。
- 8 组按视觉顺序：片名区 → 简介 → 播放资源 → 演职人员 → 分类 → 预告片 → 剧照 → 操作行。
- 参数（`MovieDetailScreen.kt` 末尾）：`EntranceStartDelayMs = 200f`（海报转场 280ms 的 ~72% 处接力）、`EntranceRiseDurationMs = 320f`、`EntranceStaggerMs = 40f`，`EntranceTotalMs = 320 + 40*7 = 600ms`。
- 动势：`alpha 0→1` + 自下而上 `30~34dp`，组内 easeOutCubic。
- 实现：`Modifier.entranceMotion(entranceClock, order, rise)` 在 `graphicsLayer` 里读 lambda → **绘制阶段取时钟，动画每帧只重绘不重组**。
- **打断条件绝不能用 `scrollState.isScrollInProgress`**：页面刚组合时它会瞬间为 `true`，`snapTo(终值)` 会把整段动画一帧跳过（表现为文字 3 帧全亮，极易误判成「动画没接上」）。必须用 `snapshotFlow { scrollState.value }.first { it > 0 }`。
- **显示结果绝不能只依赖入场协程是否跑完**（2026-11-07 16:26 修复，用户三张截图反馈「有些详情页下半部分字变白、显示到分类就没了，有些完全正常」）：`entrance.value` 被并发打断 / 后台冻结时停在中间值，后半段组（order 大）算出的 alpha 极低 —— 深色字低 alpha 叠白遮罩看着像「字变白了」，alpha≈0 的组连色块都看不见、像「内容缺失」，**实际内容早已组合出来，不是数据问题也不是字色逻辑错**。定案：`entranceClock = { if (scrollState.value > 0) EntranceTotalMs else entrance.value }`，用户一滚过就在绘制层落定终值，与动画状态彻底解耦；8 处 `entranceMotion` 一律传这个 lambda，**不要改回 `{ entrance.value }`**。
- 「滚动打断」必须独立成 `LaunchedEffect`，**不要放回主动画 effect 内的 `launch` 子协程**：主 `animateTo` 结束 / 被取消时会连带取消子协程，打断反而不生效（本次故障的可疑根因之一）。屏外 5 组的 `offscreenReady` 除「入场跑完 + 滚动立即补齐」外，还要有一条 `delay(200+600+400)` 的**绝对时间兜底**，防止动画卡住时内容永久不组合。
- `EntranceTotalMs = 600f` 正好让最后一组（order 7，start 280）跑到 alpha=1；调参数时别让末组落不到 1。

---

## 五、共享元素转场 + 3D 视差（定案，别再翻案）

### 5.1 现象与结论
用户反复报告「进入/返回详情页时，只有点进去的那张卡片抖一下」，并给出关键判据：**关掉 3D 开关就完全不抖**。

**根因**：`sharedBounds` 在转场期间把匹配元素提升进 `SharedTransitionLayout` 的全局 Overlay 重放，而两端绘制内容天生不一致——首页卡片带 3D 透视/角标/流光，详情页 A 层是纯海报。全屏只有被点中那张有匹配 key，所以只有它经历这次内容切换。把 3D 放内层 = 跳变落在起始帧；放外层 = 跳变落在收尾帧。**挪层级只是挪动跳变位置，不解决问题。**

### 5.2 现行解法
- `object SharedPosterTransition { val activeKey = mutableStateOf<String?>(null) }`
- `AppNavigation` 的 detail composable 用 `DisposableEffect(movieId)` 写入/清空。NavHost 要等 280ms 返回动画跑完才 dispose，所以**整个转场期间 key 都为真，Overlay 消失之后才清空**——时序天然对齐。
- 卡片用 `snapshotFlow { activeKey == posterKey }.distinctUntilChanged()` 驱动 `Animatable parallaxWeight`：命中详情页立即 `snapTo(0f)`（Overlay 第一帧就是纯海报），清空后不立即恢复。
- **返回后绝不播放定时恢复动画**。实测：画面静止 3 帧后定时恢复才启动，放大 + 倾斜 + 流光一起出现——这就是用户看到的那一「抖」。正确做法是只置 `waitingForMotion` 并记录基线角度，等用户真的倾斜（`|Δroll| + |Δpitch| > 0.05`）才 260ms 补上权重。
- 所有 3D 量（rotation / translation / 1.04 scale / 评分角标位移 / 流光位置与 alpha）统一乘 `w = parallaxWeight`。

### 5.3 负面清单（每条都回归过）
1. **不要用 `sharedTransitionScope.isTransitionActive` 开关 3D**——它是整个布局级别的全局状态，会让**全屏所有卡片**同帧跳变。
2. **不要靠挪 3D 的层级治抖动**（内层/外层都试过，都抖）。
3. **不要给返回加定时恢复动画**。
4. 3D `graphicsLayer` 仍在 `sharedBounds` 内层、与 `clip` 一起被提升进 Overlay——保证 Overlay 与卡片本体是同一份绘制。
5. `cameraDistance` 是绝对像素值，与 `ScaleToBounds` 的 bounds 缩放复合后透视强度非线性变化，是让这一帧更显眼的原因之一，不要单独去调它。
6. **不要把详情页 8 组内容拆成「每帧组合一组」去摊首帧开销**（2026-11-07 试过）。单组组合只要 5~9ms，但每加一组整帧就涨到 30~50ms，转场会从「一帧跳到终点」退化成「30fps 的多次跳跃」，更难看。正确做法是首帧只留前 3 组、后 5 组等入场结束再一次性补齐。
7. **详情页不要放可视化返回按钮**（用户明确要求）：返回交给系统手势/返回键，`BackHandler` 保留，播放器打开时先关播放器。

---

## 六、海报明暗自适应字色（`PosterTone.kt`）

问题：首屏片名/元信息直接压在海报上（不允许任何暗底），浅色海报 + 白字必然糊。

实现：
1. Coil 以 `72×108` + `allowHardware(false)` 再解一次同一 URL（走磁盘缓存，约百毫秒）。
2. 逐像素算 sRGB 线性化的**相对亮度**。
3. 只在**文字实际覆盖的条带**统计：`[heroFraction - 0.22, heroFraction]`，横向留白 10%。海报 `Crop` 只裁左右，所以图片纵向比例 == 屏幕纵向比例，可直接用屏幕坐标当图片坐标。
4. 取 20/80 分位，用 **WCAG 对比度**判定：白字 vs 条带最亮处、近黑字 vs 条带最暗处。谁先满足 3:1 用谁；都不满足（花海报）取对比度更高的一侧。
5. 顶部 16% 条带同样采样 → `prefersDarkSystemBar`，让状态栏图标在浅色海报上起手就深色。
6. 结果按 `url#条带位置` 缓存在 64 条 LRU，重进详情页不会先白后黑闪一下。
7. 日志：`MB-TONE: url=... Tone(darkText=..., darkBar=..., textBand=a..b, top=c)`。

**坑**：`remember { derivedStateOf { posterTone.xxx } }` 会一直捕获首次组合的 `posterTone`（那时 `analyzed=false`），必须写 `remember(posterTone)`，否则浅色海报永远不触发。

已知极限：条带里同时有亮区和深色人影的海报，深字压上去个别字会被吃掉。要彻底解决只能加极淡文字阴影或暗底——**用户明确禁止暗底/渐变**，所以保持现状，别自作主张加。

---

## 七、全局状态与传感器

### 7.1 主题状态
`ThemeManager.appThemeStateFlow` 是 `stateIn(Eagerly)` 的 **StateFlow**。所有订阅点一律 `collectAsState()`。

**不要写 `collectAsState(initial = AppThemeState())`**：默认值里 `parallaxEnabled = true`，会让设置页首帧渲染「开」再动画到「关」（用户描述为「我没碰它，开关自己动了一下」）。

### 7.2 数据源选择
`TvBoxRepository` 持久化 `KEY_SELECTED_SITE_KEY`，`applySingleConfig` 保留已选站点，`cacheInitialized` 用 `AtomicBoolean` 保证幂等。历史 bug：返回首页/重启后回落到默认「暴风影视」。

### 7.3 视差传感器
监听器**应用级常驻**（`ParallaxRuntime` 引用计数），不要随页面组合 `onDispose` 注销——首页被 NavHost 移出后重新注册会让 `smoothX/Y` 从旧值收敛，表现为「返回后全屏卡片一起缓缓转一下」。只在用户主动关闭 3D 开关时注销。重新注册首帧直接锚定当前姿态，输出加短低通抹平单帧不连续。

### 7.4 两个易被「顺手优化」掉的功能
- **下拉刷新必须内容跟手**：`StandardPullToRefreshBox` 是自研 `nestedScroll` + `graphicsLayer { translationY }`。M3 官方 `PullToRefreshBox` 只弹指示器、内容不动。
- **3D 陀螺仪**：历史上被转场重构删过两次。转场出问题应调幅度，不要整段删除。

---

## 八、数据链路

### 8.1 订阅与解析
`TvBoxParser` 解析 TVBox JSON（`sites` / `lives` / `parses`）与 M3U；`TvBoxRepository` 暴露 `realVodList` / `categoryVodList` / `selectedDetail` / `epgPrograms` 等 StateFlow。

### 8.2 EPG
- **两个来源，全局 XMLTV 优先**（2026-11-07 起）：
  1. `data/tvbox/EpgGlobalSource.kt` —— 公开 XMLTV `cdn.jsdelivr.net/gh/fanmingming/live@main/e.xml`（135 频道 / 3.6 万档）。OkHttp 流式 `XmlPullParser` 解析，只保留 `[今天 00:00, +36h)`；按天落盘 `cache/epg_global_v1.txt`（约 220KB，头行带日期，12h 内直接读盘）；`Mutex` + memo 保证多频道并发只下载解析一次，失败记 `failedDay` 当天不重试。冷缓存首启约 3s，命中缓存约 120ms。
  2. 订阅模板（`lives[].epg` / M3U `url-tvg`，`{name}` `{date}` 替换）：只作为**兜底**，用于全局源没有的频道（凤凰系等）。模板连续失败 3 次本次会话跳过，避免每频道白等握手超时。
- `prefetchDefaultChannels()` 用全局源一次性铺满所有频道（实测 35/54），不依赖页面组合时机；订阅里没有 EPG 地址时也照样预取。
- 匹配走 `EpgPrograms.normalize`（去大小写/横线/清晰度/「卫视」「台」），`CCTV-1` ↔ `CCTV1`、`CCTV-5+` ↔ `CCTV5+` 都对得上。
- 匹配不到就返回 null，UI 整行不显示，**绝不回填假数据**。
- 日志：`MB-EPG`。
- **历史坑**：订阅里原有的 `xyzweb.cyou/tvbox/epg` 会恒定返回 `{"epg_data":[]}`（上游后端空了），`epg.112114.xyz` 域名已不可达 —— 排查时先用手机 `curl` 验源，别怀疑自己的解析。核对解析结果要看设备侧 `cache/epg_global_v1.txt`，本机 curl 拿到的 jsdelivr 副本可能是旧日期的。

### 8.3 图片 CDN 兼容（`ImageUrlCompat.kt`）
`p.bfvp26.com` 等采集站 CDN：https 端口 SSL 握手直接失败、且会间歇返回 200 + `text/html` 拦截页。
- `String.toLoadableImageUrl()`：https 统一降级 http（Manifest 已开 `usesCleartextTraffic`）。
- `rememberRetryableImageRequest()`：`onError` 换新 key 重试，最多 4 次；缓存键与 URL 保持一致，首页成功加载后详情页可直接命中内存缓存。
- 日志：`MB-IMG: OK/FAIL url attempt=n`。

> 若海报「不显示」，先查这里，**不要因为黑屏就把详情页 Hero 搬回滚动流**（那会让海报跟手移动）。

### 8.4 全站搜索
- `TvBoxRepository.searchAll(keyword)`：并发请求所有 `searchable` 站点（`ac=videolist&wd=`，各取第一页），带 `callTimeoutMs = 8_000` 封顶；合并后按片名去重、保留总集数最多的一条，名称完全匹配的排最前。
- 返回 `SearchHit(detail, siteKey, siteName)`，列表 key 用 `站点_站内id` —— **各站自增 id 会互相撞**，直接用 `detail.id` 会让 LazyGrid 因重复 key 崩溃。
- 搜索接口本身也返回 `vod_play_url`，所以结果点进详情直接有选集，不需要额外请求详情接口。
- `SearchMemory`（进程内单例）记住上次查询与结果，从详情页返回时列表原样还在、不重查。
- **不要给搜索框加自动聚焦**：进页面就 `requestFocus()` 会出现「输入框已聚焦但输入法没弹」的僵持态（导航转场期间系统会丢掉 IME 的 show 请求），此时用户再点同一个输入框不产生新的焦点事件，表现为「点了没反应」。交给用户点击触发最稳。
- 排查提示：`mInputShown=true` 但屏幕上没有键盘时，先用**另一个 App + 同一个输入法**做对照，别急着判定输入法坏了。

### 8.5 首启自动订阅与测试分发
给他人打包测试时，App 不能是「装上打开一片空白、还要自己找源」的状态。机制如下：

- **源地址不进代码**：`local.properties` 里配 `DEFAULT_SUB_URL=https://...`（该文件本就被 `.gitignore` 忽略），`app/build.gradle.kts` 在配置阶段读它并 `buildConfigField("String", "DEFAULT_SUB_URL", ...)` 注入。别人 clone 仓库编译时该值为空，行为退回原本的空白引导，**不会泄露源地址**。
- **首启自动订阅**：`TvBoxRepository.initFromCache` 里，若 DataStore 没有保存过订阅且 `BuildConfig.DEFAULT_SUB_URL` 非空，就自动 `loadSubscription` 一次（日志 tag `MB-SUB`）。成功后写入 DataStore，之后走正常恢复路径；失败只记日志，**绝不伪造任何数据**。
- **注意 AGP 8 默认关闭 BuildConfig 生成**，必须在 `buildFeatures` 里显式写 `buildConfig = true`，否则 `BuildConfig.DEFAULT_SUB_URL` 编译不过。
- **release 可安装**：`release` 原本没有 signingConfig，产出的是 unsigned APK（装不上）。现在 `signingConfig = signingConfigs.getByName("debug")`，产物可直接发给别人装。**上架前必须换成自己的 keystore**，debug 证书不能发布。
- 打包：`./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk`。首次全量约 6 分钟；`gradle.properties` 已开 `org.gradle.caching`，零改动重建约 1 分钟。
- 接收方注意：需要在系统里允许「安装未知来源应用」；若之前装过同包名但不同签名的版本，会提示「应用未安装」，先卸载旧的。
- **与 debug 包签名相同**（都是 debug keystore），两者会互相覆盖，不能共存。

### 8.6 观影记录本地持久化（`WatchStore`，2026-11-07 新增，用户真机验收通过）
- 独立 DataStore `watch_prefs`（`data/watch/WatchStore.kt`），**刻意不复用**订阅用的 `tvbox_subscription_prefs` 与主题用的 `settings`：订阅是可丢弃缓存，`TvBoxRepository` 清订阅时会 `prefs.remove(...)`，观影记录不能跟着一起没。依赖早已在 `libs.versions.toml`（DataStore Preferences 1.1.1 + Gson 2.10.1），本轮**没有新增任何依赖**。
- `MobileBoxApp.onCreate` 调一次 `WatchStore.init(this)`，由 `ds.data.collect` 驱动两个共享 `StateFlow`（`favorites` / `history`）。**不要在各页面各自 `collectAsState(initial=...)` 读冷流** —— 会先渲染一帧空列表，切 Tab 时收藏数自己跳一下（`ThemeManager` 踩过同款坑，见 7.1）。
- 收藏 `FavoriteItem(videoId / title / posterUrl / addedAt)` 只存展示所需最小字段，详情仍从订阅源现取；`toggleFavorite` 按 `videoId` 幂等。两个详情页（`MovieDetailScreen` 与遗留 `PlayerDetailScreen`）共用同一份表，退出页面 / 切 Tab / 重启都保留。
- 播放历史 `WatchRecord` 只在 `MobileVideoPlayer.onFirstFrameRendered` **真正出画面时**落地：加载失败与自动换源期间不记。**一条记录 = 一个「影片 + 集数」**，不是一次播放会话（16:38 用户反馈同一集播 4 次出现 4 行，已改为稳定 id 归并，详见 8.8）。`MovieDetailScreen` 用普通类 `PlaySession` + `DisposableEffect(playTarget)` 结算 `watchedMs` 与播放位置（换集 / 换源 / 退出播放 / 页面销毁都会 dispose），计时用 `SystemClock.elapsedRealtime`。**同一会话内首帧回调可能多次触发**，`recordId == null` 是唯一幂等门；历史上限 50 条。
- `watchedMs` 是会话墙上时间，含暂停 / 后台，是**上界近似值**，不是解码器精确播放时长。`ProfileScreen.buildViewingStats(history)` 据此推导统计卡片的「时长 / 部 / 集」、近 7 天曲线与 24h 柱状图；`ViewingStats` 默认值一律 0，删掉了原来的 `(2..5).random()` 和写死的 12.5 小时 / 14 部 / 3 部。minSdk 24，用 `Calendar` 而不是 `java.time`，不引入 desugaring。**首版时长口径是「小时 · 1 位小数」，已按用户反馈改为分钟级，见 8.7**。
- **遗留播放页 `PlayerDetailScreen`（直播 / 横屏）只接了收藏，没接播放历史**：点播现行入口是详情页原地播放（见 10.4），避免把直播频道混进影片历史。
- WebDAV 同步（Step 5.2）已按本条派生落地，见 8.13；列表页与统计精度见 8.7，分类统计见 8.11。`WatchStore.importBackup()` 是同步合并时唯一允许绕过 `recordPlayback` 的写入口（列表整体替换，不累加）。

### 8.7 观影列表页与分钟级统计（2026-11-07 16:19 新增，用户真机验收通过）
- **精度问题的根因不是没记上，是单位被四舍五入吃掉**：首版 `hoursOf()` 把毫秒换成小时后 `round1()`（0.1 小时 = 6 分钟），看几分钟显示 `0.0 小时`，曲线数组也被 round 成 0、`StatBarChart` 的 `value > 0f` 不成立所以柱子不画。现统一改为**分钟**：`ViewingStats` 的时长字段存毫秒（`last7DaysMillis / weekMillis / todayMillis`），卡片用 `formatWatchDuration(millis)` 显示 `X 分钟`（不足 1 分钟显示 `X 秒`）；曲线数组以分钟浮点存储且**不再 round1**，看几分钟也有可见柱高。三张卡片字号分别 28 / 24 / 24sp 并加 `maxLines = 1`，防止中文单位撑破左栏。
- `ui/profile/WatchListScreen.kt` 用 `WatchListType`（`HISTORY / FAVORITES / WATCHING`，2026-11-07 18:37 由四种并为三种，`PENDING` 已删，见 8.9）区分数据源，共用一个列表页：**历史按影片 + 集数一条**（2026-11-07 16:51 改，原来按会话一条，见 8.8）、追剧清单 = 收藏表全量按加入时间、在看按 `videoId` 聚合取最近一条。每行显示海报（复用 `toLoadableImageUrl` + `rememberRetryableImageRequest`）、片名、集数 / 播放源、时间戳、观看时长与**播放进度条**，右上角显示条数，空态有专属文案。
- `ProfileScreen` 三个入口（历史卡片、追剧清单卡片、在看剧集卡片）统一走 `onOpenList(WatchListType)` 回调，经 `AnimatedMainScreen.onNavigateToWatchList` 上抛，由 `AppNavigation` 的 `watchlist/{type}` 路由打开列表页。**CTA 胶囊原先只是装饰（`EmptyStateCta` 没有 `onClick`），18:37 起与卡片同源可点**；`ProfileScreen` 不再需要 `onShowToast`。
- **跳详情必须现取线路**：Store 只存最小展示字段，`resolveDetail()` 先查 `selectedDetail / realVodList / categoryVodList`（要求 `routes.isNotEmpty()`），没命中再 `TvBoxRepository.searchAll(title)` 取片名**精确同名**的第一条，8s 超时；命中后由路由层写回 `selectedDetail` 再 navigate。**绝不能用 `VideoDetailData.createFromMovie` 兜底** —— 那份带的是官方测试流，点开会放错片；查找失败只弹「未找到该影片的可用播放源」，不硬跳。
- 已知取舍：列表页在 NavHost 里是独立路由，从列表点进详情再返回会回到列表页；但继续返回到 `home` 时 `HorizontalPager` 会重组回第 0 页（既有行为，其它 Tab 进详情也一样），本轮未改主界面 Pager 状态。

### 8.8 观影记录去重、播放进度与「我的」页排版修复（2026-11-07 16:51 新增，用户真机验收通过，提交 `c6f2797`）
- **用户 16:38 两张截图 + 四点反馈**：同一剧集同一集重复记成多条；拖动到 30 分记录里看不到位置（「应该记录看到了哪里」而不是「看了多久」）；「我的收藏 / 在看剧集」字体被裁、要换排版；顺带让 Agent 自查其它问题。
- **去重**：`WatchStore.recordPlayback` 的 id 由 `videoId_episodeId_时间戳` 改为稳定的 `videoId_episodeId`，同集反复播放只把这一条提到列表头、刷新元信息，`watchedMs` 累计而非覆盖。`decodeHistory` 新增 `normalizeHistory`：每次读盘按同一 key 归并旧数据（时长求和、元信息与位置取最近一次），**老记录无需手动清理即自动收敛**，写回列表永远「一集一条」。
- **播放进度**：`MobileVideoPlayer` 新增 `onProgressChanged(positionMs, durationMs)`，在既有 500ms 轮询里、且 `hasFirstFrame && position > 0 && duration > 0` 时上报；`MovieDetailScreen.PlaySession` 用普通字段接住（**不进 State、不写盘**），`DisposableEffect.onDispose` 调 `finishSession(id, 墙上时长, position, duration)` 一次落盘。`WatchRecord` 新增 `positionMs / durationMs`，Gson 缺字段按 0 处理，兼容旧包数据。拖动进度条 / 手势 seek 会在下一次轮询覆盖位置。
- **列表展示**：`WatchListScreen` 每行底部加「进度条 + `看到 30:12 / 45:00`」（`formatMediaTime`，超 1 小时用 `h:mm:ss`），行高由固定 96dp 改 `wrapContentHeight`、海报固定 76dp，避免加一行后裁字；「在看剧集」由「共 N 次」改为「共 N 集」（按 `episodeId` 去重）；历史行把「观看 X」降级为「累计 X」。
- **「我的」页排版与图表**：① 两张计数卡片改 `WatchCountCard`（图标 + 数字 + 标签横排、`heightIn(min=84dp)` 自适应），替换原来 72dp 硬塞 26sp + 12sp 导致字体放大被裁；② 历史观看卡片改两行，第二行显示「看到 30:12 / 45:00 · 累计 X」；③ `StatBarChart` 零值只画浅色圆点，不再无条件画满高槽轨（原来 7 天里 6 天没数据也显示 6 根等高柱）；④ 「稳步上升」徽章由最近两天真实数据推导（暂无记录 / 开始记录 / 稳步上升 / 略有回落 / 保持稳定）；⑤ `formatWatchDuration` 超 1 小时拆成「X 小时 Y 分钟」，三张统计卡片字号降到 24 / 22 / 22sp 并加 `softWrap=false + overflow=Ellipsis`。
- **本轮明确未做（等用户拍板）**：点历史条目**续播**（要动播放器起播 seek 与自动换源链路）；两张统计卡片「最近 7 天 / 本周观看」目前共用同一份 `weekMillis` 与 `last7DaysData`，数字与曲线重复，改口径属产品决策；清空 / 删除单条历史；从列表进详情返回 `home` 落回 Pager 第 0 页（既有行为）。

### 8.9 「追剧清单」合并与追剧入口上移（2026-11-07 18:48 用户真机验收通过，提交 `d3f6379`）
- **起因**：「我的」页的「待看片单」胶囊写着「去追剧」却是死链，且点进去只有「收藏了但没看过」的派生列表；用户提出「把收藏接进这个列表、删掉我的收藏按钮」。
- **合并**：`WatchListType.PENDING` 与 `WatchStore.clearPending()` 一并删除，`FAVORITES` 改标题「追剧清单」；列表行 `detailLine` 取原 `FAVORITES` 的「已有观看记录 / 收藏后尚未播放」（信息量大于 `PENDING` 的单一文案），删除单条仍落 `removeFavorite`，清空改 `clearFavorites`（**语义从「只删未看」变强为整表清空，确认文案已同步**）。
- **数据层零改动**：待看本来就是 `favorites` 的内存派生视图，没有自己的存储，也没有迁移；WebDAV 只同步 `favorites`，不受影响。
- **「我的」页三段同构**：新增 `ProfileSectionCard` 骨架（标题 + 36dp 圆形图标 + 主副两行 + CTA 胶囊），「历史观看 / 追剧清单 / 在看剧集」共用，间距与字号完全一致。追剧清单主行「N 部影片」、副行「M 部还没开始看」；在看剧集主行取最近一条**点播**记录（直播不计入）「片名 · 第 N 集」，副行「看到 mm:ss / 总时长 · 共 N 集」。原 `WatchCountCard` 双计数卡与待看卡片行已删。
- **追剧按钮上移**：从底部操作行（原 `DetailAction` 第 8 组、要滚两屏）移到「立即播放」右侧 —— `Row { Button(weight(1f), 48dp) + 12dp + FavoriteToggle(48dp 圆形) }`。容器沿用播放按钮的固定浅灰 `Color(0xFFE4E7EE)`（**不跟主题取色**，否则深色模式浅底浅字），已追剧换实心 `Bookmark` + `primary`。
- **播放态补偿**：`立即播放` 那一行只存在于浏览态，播放态改在「选集」标题右侧放 32dp 裸 `IconButton`（`SectionTitle` 新增可选 `trailing` 槽位），不新增行高、不打断「播放器 → 选集 → 播放源」的顺序（10.4 的用户要求）。两处共用同一个 `toggleFavorite` lambda 与 toast 文案。
- **未动**：`PlayerDetailScreen`（直播 / 横屏）底部操作行仍是原来的 4 项，按用户「那个不改了」保持原样。

### 8.10 播放行为开关：画中画 / 后台播放（2026-11-07 17:33 新增，用户真机验收通过）
- 新增 `data/watch/PlaybackSettings.kt`：独立 `playback_prefs` DataStore（**不复用**主题的 `settings`，避免清主题数据时连坐），同时暴露两种读取口 —— `prefsFlow: StateFlow`（设置页 `collectAsState()`，切 Tab 不回默认值，见 7.1）与 `@Volatile` 同步快照（`MainActivity.onUserLeaveHint`、播放器生命周期回调不在 Compose 作用域里，必须立刻读到最新值）。`MobileBoxApp.onCreate` 调一次 `init(this)`。
- **画中画小窗**（默认开）：`PipController.tryEnterPip()` 先校验 `PlaybackSettings.pipEnabled`，关掉后按 Home 只是普通退后台（日志打 `skip: pip disabled`）。
- **后台播放**（默认关）：`MainActivity.onStart/onStop` → `PlaybackSettings.onAppForeground/onAppBackground()` 维护 `appInBackground`（Compose state），`MobileVideoPlayer` 用 `LaunchedEffect(backgroundPlayEnabled, appInBackground, isInPip)` 决定暂停 / 续播：切后台且开关关闭 → 记 `resumeOnReturn = isPlaying` 再 `pause()`，回前台只在本来在播时 `play()`；开关开启 → **完全不干预 ExoPlayer**，并 `setWakeMode(C.WAKE_MODE_NETWORK)` 抬起网络唤醒锁（Manifest 已加 `WAKE_LOCK`），锁屏可继续出声。
- **PiP 必须优先短路**：少数 ROM 进小窗也会走 `onStop`，判断顺序是「先看 `isInPip`（小窗内一律不暂停、该恢复就恢复）→ 再看 `appInBackground`」，否则小窗会被自己的后台逻辑暂停。
- 组合行为：都关＝按 Home 暂停、回来续播；只开后台＝纯音频继续；只开画中画＝小窗播放；都开＝优先小窗（系统托管 PiP，不参与暂停判断）。
- **能力边界**：后台播放没有前台服务，长时间锁屏仍可能被系统回收进程。

### 8.11 「全部观看」统计与分类时长（2026-11-07 16:59 需求 + 17:1x 修复，用户真机验收通过）
- 第一张统计卡片由「最近 7 天」改为**「全部观看」**：不按时间窗过滤，显示累计总时长 + **电影 / 剧集 / 直播三类各自时长**，去掉右侧柱状图；第二 / 第三张（本周观看 / 今天）的曲线保持原样。
- 分类口径：`ViewingStats` 新增 `movieMillis / seriesMillis / liveMillis`，按历史记录的内容类型归集；直播记录由 `LiveScreenContent` 写入（`isLive = true`），所以**直播时长从这一版才开始累计**，老数据里没有。
- **「电影 1 秒」是格式化的假象，不是统计算错**（17:1x 用户截图反馈）：`formatWatchDuration` 里有 `seconds.coerceAtLeast(1L)`，把 0 毫秒强行显示成「1 秒」，于是一条剧集记录下面凭空多出「电影 1 秒 / 直播 1 秒」。修法两条：① 0 毫秒如实显示「0 秒」，只有真 >0 但不足 1 秒才显示「1 秒」；② 「全部观看」只列出**有观看时长**的分类，全空时显示「暂无观看记录」。
- 三个分类行加了显式 `lineHeight`，190dp 卡片内三行不再被裁（此前第三行「直播」会被切掉）。
- 四类列表（历史 / 收藏 / 待看 / 在看）同期补了**单条删除与整表清空**（顶部按钮 + 二次确认 `StandardDialog`），历史行点击走**续播**（带 `resumeRecord` 回详情页自动起播对应集与位置），其余类型点击进播放详情页。待看已于 18:37 合并进「追剧清单」，见 8.9。

### 8.12 订阅弹框：剔除直播源 + 排版重构（2026-11-07 17:1x 装机，用户真机验收通过）
- **直播源混进「可用影视站点」**：订阅里有一项「专属直播频道（实测…）`CMS-XML`」，它的 `api` 指向 `live.txt` / `live.m3u`，没有点播分类与搜索接口 —— 切过去首页全空，跨站聚合还会白等一次 8s 超时。新增 `TvBoxSite.isLiveOnlySite`（名称含「直播 / 电视频道 / 电视台」，或 api 以 `.m3u/.m3u8` 结尾、含 `/live.txt`、`live.m3u`），在**订阅解析**与**缓存恢复**两处过滤，弹框列表与计数只用点播站。
- **直播功能不受影响**：频道来自同一份配置的 `lives` 字段，独立解析（实测 54 个频道），与 `sites` 过滤无关。
- **排版**：原来是 `AlertDialog` 的 text 槽放 `LazyColumn`，没有高度上限 —— 站点一多整框撑满屏幕，列表末尾被裁、「完成」按钮孤零零压在空白下面。改为自定义 `Dialog` + `StandardDialogSurface`：固定 **88% 屏高**，标题与底部按钮常驻，中部 `LazyColumn` 滚动。

### 8.13 WebDAV 云端同步（Step 5.2，2026-11-07 18:30 用户真机验收通过，提交 `65ee4b5`）
- 纯客户端直连，标准 WebDAV `GET / PUT / MKCOL` + Basic Auth，复用已存在的 OkHttp 4.12 / Gson，**没有新增任何依赖**。配置存独立 `webdav_prefs`（`WebDavConfig.kt`，含 `clear()`），`MobileBoxApp` 初始化。
- 产物是 `{服务地址}/{目录}/backup.json`，只装 `favorites` 与 `history`（待看 / 在看是派生视图，不单独存）。三个动作：**上传备份**（本机 → 云端）、**下载恢复**（云端 + 本机合并）、**双向同步**（拉取合并 → 写本机 → 推回云端；云端无备份时自动降级为上传）。
- **合并规则**：按 `videoId_episodeId` 取并集；`watchedMs / durationMs` 取较大值（避免两端重复累加翻倍）；播放进度与元信息取较新那条；上限沿用 50 条历史 / 200 条收藏。写回本机走 `WatchStore.importBackup()`（列表整体替换，**不经过 `recordPlayback` 的累加逻辑**）。
- **上传前必须先 MKCOL**：早期版本只在 PUT 返回 409/404 时才补建目录，某些服务（含当初的临时测试服务）在目录不存在时直接拒，且不消费请求体 → keep-alive 连接里残留的 body 会污染后续请求。现在无条件先 `MKCOL`（已存在返回 405，忽略）再 `PUT`，并对每个响应消费 body。
- **配置态两分**：已配置时打开弹窗只显示轻量摘要卡（地址 / 账号 / 目录 / 完整 `backup.json` 路径 + 「已配置」徽章）+ 三个同步按钮 + 「删除配置 / 新建配置」；未配置或点新建才展开四项表单。删除只清本机配置，**云端文件不动**。
- **已知取舍**：① **删除不跨设备同步** —— 合并是纯并集，A 端删掉的记录会被云端那份带回来；要支持需墓碑标记并改 `WatchStore` 的删除方法。② 应用密码明文存本机 `webdav_prefs`。③ 全部手动触发，无后台自动同步、无前台服务。
- 坚果云可用：地址 `https://dav.jianguoyun.com/dav/`，账号填邮箱，密码必须用网页端「第三方应用管理」生成的**应用密码**（填登录密码必 401）；单文件 500M、免费版每 30 分钟 600 次请求，`backup.json` 只几十 KB，一次同步最多 3 个请求。

### 8.14 全应用统一弹窗容器 `StandardDialog`（2026-11-07 18:30 装机，用户真机验收通过，提交 `65ee4b5`）
- **问题**：用户反馈「关于我们弹窗没取色，和云端同步弹窗颜色不一样」。根因是三种容器并存：`AlertDialog` 纯 `surface` 无 tonal elevation（看着是「死」底色，28dp 圆角）、订阅弹框 `surface + 2dp`（24dp 圆角）、同步弹窗 `surface + 6dp`（20dp 圆角）。
- **定案**：`ui/components/StandardDialog.kt` 定义唯一基准 —— `MaterialTheme.colorScheme.surface` + **固定 6dp tonalElevation** + **20dp 圆角** + 20dp 内边距 + 12dp 元素间距。这个组合会跟随浅色 / 深色、动态取色、自定义主题色一起变。导出两个：`StandardDialog`（常规弹窗）与 `StandardDialogSurface`（三段式 + 滚动内部的容器外观，内部布局不动）。
- 6 处全部接入：关于我们、主题选择、主题色色盘、观影列表清空确认、TVBox 订阅配置、WebDAV 同步。色盘弹窗**关掉外层滚动**，避免拖动取色与列表滚动抢手势。
- 约定：**新增弹窗必须走这两个组件**，不要再写裸 `AlertDialog`，否则又会退回到三套颜色。

### 8.15 设置页清理：删生物识别锁占位 + 图标统一（2026-11-07 17:51 提交 `cd06307`，当日验收通过）
- **删除「生物识别隐私锁 (Biometric)」整块**（Row + 分隔线 + `isBiometricEnabled` state + 相关 toast）：用户明确「没什么意思，直接删除这个设置」。删除前它只是占位 —— 纯 `remember`、不持久化、无 `androidx.biometric` 依赖、无 `USE_BIOMETRIC` 权限，也**没有任何「成人 / 私密分类」可锁**。分组标题随之由「安全与系统关于」改为「系统关于」。
- **图标统一**：原来左侧 7 个图标代码里都写 `24.dp`，真正不统一的是「关于 MobileBox」走 `SettingRowItem`（22dp 且灰色），右侧箭头还有 `20/18dp` 混用。新增 `SettingLeadingIcon`（固定 24dp 容器 + 22dp 绘制 + 统一主题色），8 行全部走同一个组件；箭头统一 18dp，主题色圆球 20 → 18dp。
- 顺带删掉删除后变成未使用的 `onShowToast` 参数，编译警告归零（只剩图标 `AutoMirrored` 弃用警告）。

### 8.16 TMDB 元数据增强（Step 4.2 前半，2026-11-07 21:30 提交 `b93037a`，用户自测）
- **凭据内建，无开关**：用户定案「直接编进 app，删掉选项，反正就我自己用」。`TmdbConfig.ACCESS_TOKEN` 是 v4 JWT（`api_read` 只读），设置页「元数据」分组、`TmdbSettingsDialog`、`TmdbSettings` DataStore 全部删除。**公开分发前必须先清空这个字面量**，否则等于把额度送人。
- **两条路线，直连优先**：国内 `api.themoviedb.org` 只被 **DNS 投毒**，链路本身通 —— `TmdbDns` 用内置 A 记录（`3.169.231.17/97/116/119`）绕开污染，实测无代理 0.7 秒返回。`workers.dev` 是 **SNI 阻断**，只有挂代理才通，所以 Cloudflare Worker（`tools/tmdb-proxy/`）只作后备，不是主路。`image.tmdb.org` 可直连，`img.youtube.com` / `www.youtube.com` 不可达。
- **匹配**：`ACCEPT_SCORE = 45`，**标题必须完全相同或包含**（删掉了「4 字公共前缀 +12」分支，防《名侦探柯南》这类误配）；年份只参与打分**不过滤**（`first_air_date_year` 是精确匹配，会把结果打成 0）；三轮 `tv → movie → /search/multi`。
- **一次拿全**：`append_to_response=images,credits` + `include_image_language=zh,en,null`。**预告片已整体删除**（TMDB 只给 YouTube key，国内打不开，留一排死卡片不如不留）。
- **采纳规则**：评分需 `voteCount >= 10` 才覆盖源站（1 票 10.0 会把 8.1 盖掉）；海报仍用源站（TMDB 中文海报覆盖率低）；类型 TMDB 优先 + 语义去重（「科幻」vs「科幻片」）+ `take(6)`。
- **缓存**：`tmdb_cache.json`，500 条 / 30 天 / miss 7 天，`STRATEGY_VERSION` 变化时启动即清空（**改匹配逻辑或数据结构必须升版本**）。
- **详情页**：演职人员走 `credits`（导演 / 剧集 `created_by` 主创排前，演员按 `order`，共 12 条，带 `w185` 头像与角色名）；剧照全量横滑（不再 `take(6)`），点击进全屏 `HorizontalPager`（左右滑、点屏 / 返回键 / 右上 × 关闭、顶部 `i / n`，**底色必须 0xFF 纯黑**，半透明会把下层内容透上来）；简介固定 3 行，用 `hasVisualOverflow` 判断真实截断，截断时整段可点并弹 `StandardDialog` 看全文。
- **假数据全部删除**：`TestCast`（假人名）、`TestDescription`（编造的病毒剧情）、`TestTags`（凑数的三个分类）。刮不到就整块隐藏 —— 少一个区块比给用户看编的内容好。分类 / 简介为空时连 `SectionTitle` 一起隐藏，入场 `order` 槽位保留不重排。
- **未做 / 已知限制**：预告片播放（YouTube 不可达，除非自建转发且违反 Cloudflare 条款）；`tools/tmdb-proxy/worker.js` 里的 `/yt/thumb` 路由已成死代码；token 明文在 APK 内，仅限自用。

### 8.17 首页 Hero 轮播 + TMDB 条目详情（2026-11-07 21:55 装机，用户自测）
- **版式**（对齐用户给的参考图）：全屏大图顶到状态栏（高 = 屏高 × 0.68，clamp 420~700dp），底部 62% 高的四段黑渐变，上压 34sp 标题 / 「电影 · 年份 · ★评分」/ 两行简介，再往下是圆点，之后才是海报网格。顶部另压 150dp、0.42 透明度的渐变，否则浅色海报会把状态栏的白字吃掉。
- **数据**：`/3/trending/all/week`（`TmdbRepository.trending`），1 小时内存缓存，只收同时有 backdrop 与 overview 的条目。信息行**不显示类型**——trending 只给 `genre_ids`，要拿中文类型名得再打 8 次详情，不值。
- **零请求进详情**：`idIndex`（LRU 60）存整份 meta；`load()` 的规则是「缺 cast 且缺 stills 才重拉」——轮播那份来自 trending，本来就没有演职员和剧照。
- **无限循环**用「页数 = size×5000 + 取模」，不要滚到末页再倒带；4.5 秒自动切、手指按着时跳过；图片以 0.35 倍速反向视差，位移**封顶在放大余量内**，文案层不动。
- **首页结构变化**：`Column{TopBar; Grid}` → `Box{Grid; TopBar}`，网格左右 contentPadding 归零、列间距改由卡片自己留（首列 16/6、次列 6/16），Hero 才能 edge-to-edge 跨两列。TopBar 在 Hero 上白字、滚到列表切回主题色（判断条件是 `firstVisibleItemIndex==0 && offset < 0.8*heroHeight`）。无 Hero 时 `listTopPadding = 状态栏 + 64dp`，观感与旧版一致。
- **点击进详情**：新路由 `detail/tmdb/{type}/{tmdbId}`。展示数据全来自 TMDB（`tmdbOnlyData` 造空线路壳，**绝不用 `createFromMovie`**，那份带测试流会放错片）；同时 `TmdbSourceFinder` 拿中文片名回订阅源找可播条目：**先查当前站（1 个请求），没命中才并发全站**，匹配沿用「标题必须相同或包含 + 年份打分」阈值 45，找到后用 `withTmdbCopy` 合成（线路用源站、文案评分用 TMDB）。
- **空线路不能崩**：`currentRoute` 由 `routes.first()` 改为 `firstOrNull() ?: EmptyRoute`；选集 id 后到时用 `LaunchedEffect(mergedData.routes)` 归位。播放资源区区分「正在搜索播放源…」与「订阅源里没找到」，两者混用会让用户不知道是该等还是换源。
- **收藏 / 追剧 key 用 `finalData.id`**（不是 `movieId`）：TMDB 入口的 movieId 是 `tmdb:movie:123`，写进收藏后追剧清单点进去必然找不到片。
- **已知限制**：源站没有的片只能看详情、不能播（会明确提示）；找源最坏 6~8 秒（当前站 6s + 全站 8s 兜底）。
- **已被 8.18 取代**：顶部栏（数据源名 + 搜索按钮）与「Hero 下方接采集源海报网格」的版式已删除，不要再按本条的 `Column{TopBar; Grid}` 理解首页。

### 8.18 首页改为纯 TMDB：A/B 层级版式 + 横滑榜单（2026-11-07 22:1x 装机，用户自测）
- **需求原话**：「第一页纯纯展示 TMDB 数据」「首页的大海报是 A 层级，其他所有元素是 B 层级」。
- **顶部栏整块删除**：`OptimizedTopBar` 与首页的 `heroUnderTopBar` 判色逻辑一并移除（首页不再有数据源名、下拉箭头、搜索按钮）。采集源切换仍在「设置」页；`TvBoxSubscriptionDialog` 未动。
- **搜索入口迁到「分类」页**：首页没有顶栏后 `search` 路由会失去唯一入口，因此在 `CategoryScreen` 顶部加了一行「分类 + 搜索图标」（`onSearchClick` 参数），分类页空态文案从「请前往首页添加订阅」改成「请前往设置页」。
- **首页数据全换 TMDB**：`HomeGridContent`（采集源双列网格 + 首屏加载 / 空态 / 下拉刷新采集源）整体删除，改为 `ui/main/TmdbHomeContent.kt`，首页状态（轮播 + 三行榜单 + 刷新）自持，`AnimatedMainScreen` 不再保存任何首页 state。
- **层级模型（照抄详情页，改之前先读文件头注释）**：
  - **A 层** `HeroPosterPager`：只有海报本体，固定底层，**不随滚动做 Y 位移、Alpha 恒为 1、不淡出**，上滑只做 `1.0 → 1.06` 放大（Crop，不露底色）。底部厚渐变（0.74 高）最后一档直接写 `HomeBaseColor`（不透明），让海报溶进页面底色。
  - **B 层**：片名 / 信息行 / 两行简介 / 圆点 / 三行横滑，全部在独立的全屏 `Column(verticalScroll)` 里。首块是 `height(heroHeight)` 的**透明** Box，文案底部对齐 —— scroll=0 时看起来仍压在海报下缘，滚动后整体上移经过海报。
  - **两层之间**夹一层整屏暗遮罩，alpha 随滚动 `0 → 1`（在 62% 屏高内走完），把海报均匀压成底色。**不要用「铺满首块的黑阶渐变」**：矩形边界会切出水平硬线。
  - ⚠️ 这一条已被 **8.19** 取代：现在是「模糊延续 + 压暗 + `surface` 遮罩」，不再压成不透明底色。
- **为什么废掉了 22:0x 的「模糊底图 + 大图淡出」**：那一版把「海报 + 文案」放进 LazyColumn 随滚动淡出，露出底下的模糊图层；模糊图层亮度永远接不上海报底边，22:01 截图里就是一条明显断层。**A 层不位移、不淡出才是详情页的手感，别退回去。**
- **B 层首块上的手势层**：A 层的 Pager 关掉了 `userScrollEnabled`（整屏滚动层在它上面，它永远收不到指针），横向翻页由 `detectHorizontalDragGestures` 代理到 `pagerState.dispatchRawDelta`，抬手 `animateScrollToPage` 吸附到最近页；整块海报 `clickable` 进详情。翻页页数用 `size * 1000`、数据到位后 `scrollToPage(size * 500)` 挪到中段，保证左右都能循环。
- **三行数据**：`正在热映` = `/3/movie/now_playing`、`正在播出` = `/3/tv/on_the_air`、`高分佳作` = `/3/movie/top_rated`，各 14 条、30 分钟内存缓存（`rowCache`），**必须有竖版海报**（横滑缺图会露空槽）、标题去重。
- **降级**：trending 挂了但榜单通 → 用「正在热映」里有大图 + 简介的条目顶替轮播；四个接口全挂才显示「内容加载失败 + 重试」，不做假数据兜底。首屏有骨架屏。
- **Worker 白名单**已加 `/3/movie/(now_playing|upcoming|popular|top_rated)` 与 `/3/tv/(on_the_air|airing_today|popular|top_rated)`，部署版本 `db75a0f5`（直连仍是主路，Worker 只是兜底）。
- **状态栏图标**：`TmdbHomeContent` 进来强制 `isAppearanceLightStatusBars = false`，`onDispose` 还原（与详情页同一套）。
  - ⚠️ 这条写法有问题（会被 `AppTheme` 的 SideEffect 覆盖，实测深色图标压在暗海报上），**8.19 已改**。
- **性能**：滚动位置只在 `graphicsLayer` 的 draw 阶段读（遮罩 alpha、海报放大），**不要**在组合阶段读 `scrollState.value` / `listState.firstVisibleItemScrollOffset`，否则每滚一帧整页重组。

### 8.19 首页背景改「海报模糊延续」+ 白遮罩 + 透明 PNG 片名（2026-11-07 22:2x 装机，用户自测）
- **需求原话**：「标题和介绍下方的区域展示海报高斯模糊的样子不要显示纯黑色背景」「随着用户滑动，b 层级背景逐渐变成白色（应该是加了遮罩）」「banner 下面的点点没有在中间」「tmdb 可以提供彩色的 png 剧名？如果可以就把剧名替换成透明 png」「刷新按钮会一直存在」「状态栏沉浸也有问题」。
- **A 层变成三块（顺序不能换）**：
  1. `HeroPosterPager` 清晰海报，固定不位移、只做 1.0→1.06 放大（不变）。
  2. `HeroBlurBackdrop` **海报的模糊延续**：同一张 backdrop 全屏 `blur(40dp)`，用 **DstIn 竖向 alpha 遮罩**从 `0.55×heroHeight` 渐到 `1.0×heroHeight` 显形。画在**海报之上**是关键 —— 同一张图同一位置，衔接处是「清晰→模糊」的连续过渡，不是「图→另一张图」。22:01 的断层就是后者。
  3. `HomeScrim` 一整条竖向压暗：`0.38×hero` 不动图 → 片名附近 0.62 → **海报下缘 0.86** → 榜单区回落到 **0.58/0.54**（用户明确要「看到模糊纹理，不要纯黑」）。**必须一条连续渐变**，拼接两块会在 heroHeight 处切出横线。
  - API 31 以下没有 RenderEffect（`blur` 是 no-op），退化成 `alpha .42` 的压暗图，不会露出锐利重复图。
- **遮罩（变白）**：整屏 `drawRect(colorScheme.surface, alpha = 滚动进度)`，`0.65×heroHeight` 走完。浅色主题就是「逐渐变白」，深色主题是「逐渐压暗」，与详情页 4.3 同一套口径。
- **字色跟着遮罩走**：`homeTextColors(progress, lightSurface)` 把白 → `#111418`（深色主题 → `#EDF1F7`）做 lerp，行标题与海报下片名都吃这套，否则滚到白底就是白底白字。进度**量化成 24 档**再插值：连续 float 会让整页每滚一帧重组。
- **片名区域整体淡出**：`HeroHeadline(fadeAlpha = …)` 在 `0.55×heroHeight` 内把整块（含圆点）alpha 从 1 降到 0。透明 PNG logo 是白色的，遮罩变白前必须先退场，否则糊成一片白。
- **圆点居中**：`HeroHeadline` 里给圆点套 `Box(fillMaxWidth, contentAlignment = Center)`；标题仍左对齐（用户 22:19 圈出来的问题）。
- **透明 PNG 片名**：`TmdbMeta` 新增 `logoUrl` / `logoAspect`，数据来自 `images.logos`。挑选规则在 `TmdbRepository.pickLogo`：**只收 `.png`**（TMDB 混着 `.svg`，Coil 没有 SVG 解码器）、语言 zh > en > 无语言、同语言取最宽、宽高比 < 1.1 的方图跳过。轮播来自 `/trending`（列表接口不带 images），所以 `withLogos()` 并发补查 `/3/{type}/{id}/images`，按 id 永久缓存（含负结果）。UI 里 `AsyncImage(Fit + CenterStart, 高 56dp, 宽 82%)`，缺失或加载失败**无痕退回文本标题**。
- **下拉刷新转圈卡死（根因 + 三处兜底）**：
  - 根因：`refreshing = false` 写在加载协程最后一行，请求挂住 / 协程被取消就永远执行不到，指示器定格在 56dp（22:13 截图顶部那颗白圆）。
  - ① `withTimeoutOrNull(15s)` 整体超时 + `try/finally` 收尾；② 四个请求各自 `safe{}` 吞异常但**放行 CancellationException**（不放行会让超时失效）；③ `StandardPullToRefreshBox` 加自愈协程：非刷新态、手指离开 >1.2s、无动画在跑，就把 offset 强制归零。
  - 顺带：下拉刷新现在**强制绕过 30 分钟 `rowCache`**（`trending/list` 新增 `force` 参数），否则「刷新」其实什么都没拉。
- **状态栏沉浸两个问题**：
  - 图标颜色：`AppTheme` 有个祖先 `SideEffect` 按主题写 `isAppearanceLightStatusBars`，把首页设的值覆盖了（22:18 截图里深色图标压在暗海报上）。改成首页用 **`SideEffect` + 上次值去重**（子节点的 SideEffect 晚于祖先执行，稳定拿最后一次写入权），`onDispose` 还原。规则：浅色主题且遮罩进度 > 0.5 才用深色图标；深色主题恒浅色。
  - 内容钻进状态栏：B 层视口加 `padding(top = statusBar 高度)`，首块高度相应减去 `statusBarTop`，片名底部仍与海报底部对齐（首屏观感不变），滚上去的内容止步于状态栏下沿。
- **缓存版本 6 → 7**（`TmdbMeta` 加了 logo 字段，旧条目没有，bump 一次让 logo 立即生效）。
- **构建**：`assembleDebug` BUILD SUCCESSFUL + `adb install -r` Success。未提交，等用户自测。

### 8.20 首页：片名秒出 + banner 手势重做 + 文案跟手横滑（2026-11-07 22:4x 装机，用户自测）
- **需求原话**：「进入首页后片名好久才加载上来」「首页很难滑动 banner，不知道是不是自动滚动打断了还是手势区域不对」「滑动的时候片名信息电影介绍应该跟着海报一起左右滚动」。
- **片名慢的三层原因与修法**：
  1. 首屏等四个榜单全部 `await` 完才 `heroEntries = …` → 首屏时间 = 最慢的那个请求。改成**轮播先到就先出海报和片名**（`firstLoad = false` 提前），三行榜单随后补。
  2. `withLogos()` 要等 8 条 `images` 请求全部返回才整批替换。改成 `TmdbRepository.logoOf(meta)` **单条接口**，UI 层 `forEach { launch { … } }` 并发跑，谁先回来先替换谁（`withLogos` 已删除）。
  3. **最要命的一条**：`HeroTitle` 原来在 `logoUrl` 非空时直接画 `AsyncImage`，PNG 还没下载完就是**一块空白** —— 用户看到的是「文本标题 → 空白 → logo」。现在文本先垫在下面，`onSuccess` 之后才 `alpha` 接管，`onError` 退回文本。
- **banner 难滑的三个原因与修法**：
  1. `detectHorizontalDragGestures` 只在「横向先撞到 touchSlop」时成立，斜向划一下就被外层 `verticalScroll` 抢走，且没法主动让位。改用自写 `Modifier.heroSwipe`（`awaitEachGesture`）：累计位移判主轴，**横向占优才消费**，纵向占优一个事件都不消费直接退出。**抬手必须立刻 `break`**，否则会在事件流上挂死、点击也等不到后续事件。
  2. 原吸附阈值是 `currentPageOffsetFraction > 0.5`，等于**必须拖过半屏**才翻页。改成「甩动速度 > 400dp/s 或位移 > 25%」。
  3. 自动轮播 `delay(4500)` 的定时器可能正好在用户拖到一半时 `animateScrollToPage`，把手势抢走；且 `dragging` 原来靠 `onDragStart`（要过 slop）才置位，空档期保护不到。现在**手指落下即 `dragging = true`**，循环条件加 `pagerState.isScrollInProgress`，任一成立就重新计时；手指落下时还 `snapJob?.cancel()` 掐掉上一轮吸附动画（否则动画每帧写回 offset，拖动被盖掉）。
- **文案跟手横滑**：`HeroHeadline` 改签名 `entries + pagerState`，内部叠「当前页」与「邻页」两块文案，各自按 `currentPageOffsetFraction` 平移**整屏宽**（不能用文案区宽度：左右各 20dp 会让邻页提前 40dp 冒头）。拖过一半 `currentPage` 翻转、偏移反号，两层内容互换，几何完全连续。邻页用 `matchParentSize` 包一层底部对齐容器，避免两页行数不同导致整块高度抖动。**不要退回 `settledEntry` 单条渲染**——那样滑动中途文案是定住的。圆点不参与平移。
- **构建**：`assembleDebug` BUILD SUCCESSFUL + `adb install -r` Success。未提交，等用户自测。

### 8.21 首页磁盘快照 + 底部导航栏沉浸（2026-11-07 23:0x 装机，用户自测）
- **需求原话**：「把下载的各种首页数据做个缓存，这样可以避免用户首页进来是空白的」「刚进来的时候图标显示突兀因为有大白底，直到往上划的时候才算和谐」。
- **`HomeCache`（新文件 `data/tmdb/HomeCache.kt`）**：把「轮播 + 三行榜单」整份写成 `filesDir/home_snapshot.json`。`TmdbRepository.init` 里同步 `HomeCache.init(context)`。
  - **不设硬过期**。快照只负责挡空白，新鲜度交给 `TmdbRepository` 的 1 小时 / 30 分钟内存 TTL —— 几天前的海报墙也比白屏强。
  - **写盘合并**：`save()` 连续调用时只调度一次，900ms 后写当时的最新内存快照（八条 logo 陆续到只落盘一次）。
  - **空内容不覆盖**：一次全挂的加载不会把好快照冲成空文件。
  - `VERSION` 字段：`TmdbMeta` 结构变化时 bump，旧文件直接作废。
- **加载顺序（四层）**：
  1. **内存快照**（`HomeCache.peek()`，同步）→ 同进程切 Tab 回来首帧就有内容，不闪骨架。
  2. **磁盘快照**（`HomeCache.load()`，IO）→ 冷启动几十毫秒铺出上次画面。
  3. **网络**：轮播先到就先替换首屏；一条都没回来时**保留快照**不冲空。
  4. **下拉刷新**：`force = true` 绕过内存 TTL，不读快照（避免旧内容盖新内容）。
- **`keepLogos`**：`/trending` 与榜单接口都不带 `images`，网络刷新拿到的新对象 `logoUrl` 为空。覆盖前把旧数据里已查到的 logo 搬过来，否则片名会从艺术字退回文本再查一次，肉眼闪一下。
- **拉取时机（定案）**：冷启动/进首页 → 快照先渲染 + 静默网络刷新（不显示下拉圈）；进程内 30 分钟 / 1 小时内再进 → 纯内存命中，零请求；下拉 → 强制刷新并回写快照。
- **底部导航栏沉浸**：
  - Pager 不再统一 `padding(bottom = bottomBar)`，首页铺到导航栏底下（导航栏透明时透出的正是海报下方的模糊延续）；其它四页在 `else` 分支里自己让出这段高度，观感不变。首页底部 `Spacer` 改成 `108.dp + bottomInset`，最后一行能滚出来。
  - `homeScrollState` 提升到 `AnimatedMainScreen`，导航栏读它判断：**第 1 页且滚动 < 0.5 × VEIL_FRACTION × heroHeight** 时 `immersive = true`。
  - 沉浸态：导航栏背景 / 顶部分割线 → `Color.Transparent`，图标与文字 → 白色（选中纯白、未选中 72% 白），`NavGlyphIcon` 的 `knockout` → `HomeBaseColor`（否则实心电视机会掏出一个白三角）。全部走 `animateColorAsState(320ms)`，不做逐帧插值（逐帧读 scrollState 会让导航栏每滚一帧重组）。
  - `VEIL_FRACTION` / `HERO_SCREEN_FRACTION` 从 `private` 改 `internal`，供主屏复用同一组阈值。
- **构建**：`assembleDebug` BUILD SUCCESSFUL + `adb install -r` Success。未提交，等用户自测。


### 8.22 底部导航栏改「悬浮圆角玻璃板」（2026-11-07 22:5x 装机，用户自测）
- **需求原话**：「导航栏是实底，可以改成透明玻璃吗？并且用圆角矩形，直接悬浮在页面上」。
- **结构**：原来的 `Column{分割线; Row(navigationBarsPadding)}` 铺满屏宽到底整块删除，改成一个透明 `Box` 承载的悬浮 `Row`：
  - 左右留白 `NavBarSideMargin = 16dp`、底部留白 `NavBarBottomGap = 10dp` + 系统手势条高度；
  - 高度 `62dp`、圆角 `26dp`、`shadow(14dp, clip=false)` + `border(1dp)`，面板内左右 6dp。
  - 这几个常量在文件顶部，`NavBarSideMargin` / `NavBarBottomGap` 为 `internal`，方便别处对齐。
- **玻璃质感三件套**：`panelBase`（沉浸态 `HomeBaseColor@46%`，普通态 `surface@78%`）+ 竖向渐变（上 84% alpha、下 100%，模拟厚度衰减）+ 1dp 描边（沉浸白 22%，浅色黑 7%，深色白 12%）。全部走 `animateColorAsState(320ms)`。
- **不是真的实时背景模糊**：纯 Compose 无法对「背后内容」做高斯模糊（`Modifier.blur` / `RenderEffect` 只作用于自身图层），要真模糊得引 Haze 之类的库或做 RenderNode 快照。首页底图本身已经是海报的模糊延续，所以看上去就是玻璃；其余页底部内容由 `contentPadding` 让开，面板下方是纯底色，不需要模糊。
- **替代掉的分割线**：原顶部 0.5dp 分割线删掉（悬浮面板靠描边+阴影定边界），沉浸态不再需要「分割线变透明」这套逻辑。
- **沉浸判据不变**：`selectedIndex == 0 && scroll < heroHeightPx * VEIL_FRACTION * 0.5f`。沉浸时面板走深色玻璃 + 白字，普通态浅色玻璃 + 主题色图标。
- **布局联动**：左右/底部留白写在 `bottomBar` 内部，因此 `Scaffold` 的 `calculateBottomPadding()` 自动变成 `62 + 10 + 手势条`，各页 `contentPadding` 与首页 `Spacer(108.dp + bottomInset)` 全部自动跟上，无需改调用方。
- **构建**：`assembleDebug` BUILD SUCCESSFUL + `adb install -r` Success。未提交，等用户自测。


### 8.23 导航栏去面板定案：只保留图标与文字（2026-11-07 23:40 提交，用户自测）
- **问题现象**：分类页 / 设置页底部，圆角矩形之外还有「一层铺满屏宽的白」，首页则看不出异常。
- **定位过程**（用户要求做隔离实验）：
  1. 先把整条 `bottomBar` 摘掉（临时开关）→ 白层消失，确认是导航栏自己画的。
  2. 再把面板填充 / 折射 / 外缘全部跳过、只留图标文字 → 两页都干净。
- **根因**：`Modifier.shadow(elevation = 18dp, clip = false)` 的阴影图层按**整行宽度**合成，
  叠加半透明面板（普通态 `surface@38%`，在白色页面上几乎等于白），浅色页面上就是一块白板；
  深色海报上因为 tint 走 `HomeBaseColor@22%` 与背景同色，所以只有首页看不出问题。
- **定案**：`NavBarGlassPanel = false` —— **不画任何托底**，只有 5 个图标 + 文字浮在页面上
  （两侧 16dp、底部 10dp + 手势条、高 62dp）。用户 23:36「可以非常完美呢」。
- **保留的部分**：玻璃实现（`clip(NavBarShape)` → `drawBehind{填充 + 9dp 竖直渐变折射带 + 1dp 边缘光}`）
  整段留在开关后面，翻 `true` 即可回来。**顺序必须是先 clip 再 draw** ——
  上一版是 `shadow → drawWithCache → clip`，绘制发生在裁切之前，这正是白层的结构成因。
- **顺带修掉的**：首页底部渐隐层的终点改为跟随 `bottomInset`（= bottomBar 高度）。
  原来硬编码 104dp，而导航栏上沿在 ~120dp，玻璃背后「上半截是渐显内容、下半截是纯底色」，
  那道斜接边界会被半透明面板再透一次，形成横条。
- **构建**：`assembleDebug` BUILD SUCCESSFUL + `adb install -r` Success。


### 8.24 分类页换成「数据源真实分类 + 行内横滑海报」（2026-11-08 00:08 验收通过）

**版式**（`SourceCategoryScreen.kt`，新建）：与首页第二屏以下同一套 —— 没有大海报，
只有「分类名 + 一行可横滑的竖版海报」，海报 112dp / 2:3 / 间距 12dp / 边距 20dp / 行距 24dp。
底部 110dp 渐隐，终点正好落在导航栏上沿。

**数据源**
- 左上角标题 = **当前数据源名字**（18sp 粗体 + 下拉箭头）。26sp 会把标题行撑成广告牌并挤掉搜索入口，已下调。
- 点标题弹 `ModalBottomSheet` 列出 `currentSites`，当前项打勾；选中走 `TvBoxRepository.selectSite()`，
  它会持久化选择、清空分类与片单缓存、重拉片库与分类树 —— 全局生效，不用手动刷新。
- 行 = `realCategories` 里的顶层分类（`typePid == 0`；平铺表或无顶层时退回整张表），同名去重。
- 行内 = `fetchCategoryVodList(site, typeId)`，一行一个 `LaunchedEffect`，`LazyColumn` 只组合屏幕内的行。

**踩到的坑：并发把源打吐**
- 现象：进分类页后前几行（欧美剧 / 台湾剧 / 泰剧 / 韩剧 / 纪录片）只有标题、没有海报。
- 实测：逐个请求 `?ac=detail&t=32/34/35/38/28` **每个都能返回 20 条**；
  但 4 个并发发出去，第一轮必有一个**返回空 body**（连 JSON 都不是，解析失败）。
- 修：`Semaphore(2)` 限制两路并发 + 空结果等 500ms 重试一次；两次都空才判定「这个分类没片」，
  此时**整行隐藏（连标题一起）**，不再留一串光秃秃的标题。

**海报占位图**（`PosterPlaceholder.kt`，新增）
- 采集源的 `vod_pic` 经常为空或死链。两张电影主题图（场记板 / 放映机）转成 2:3 webp
  放在 `res/drawable-nodpi/`，各 5K 左右。
- `PosterPlaceholderArt.pick(seed)` 用条目 id 的散列取模挑图 —— **稳定散列，不是真随机**：
  同一部片永远同一张，滚动 / 重进不会换图。
- `PosterImage(url, title, seed)` 统一「有图显示图、空或加载失败显示占位」。占位图**垫在最底层**，
  真图叠上去，加载空窗期不会露灰板。
- 覆盖：分类页行海报、`StandardPosterCard`（首页 / 搜索 / 我的 / 旧分类页全跟着生效）、首页 TMDB 海报行。

**开关**：`AnimatedMainScreen.kt` 顶部 `CategoryVariant`，`0` 采集源版（默认）/ `1` TMDB 版 / `2` 旧网格版。
TMDB 版（`TmdbCategoryScreen.kt`）与旧网格版（`CategoryScreen.kt`）代码整份保留，翻数字即可切回。


### 8.25 直播 / 搜索版式统一、缺失图骨架化与分类行进程级缓存（2026-11-08 00:5x 用户验收通过并提交）

**直播页（`AnimatedMainScreen.kt`）**
- **播放器逻辑一行未动**。播放器下方由「全部分类 + 下拉 + 网格」改成按分组横滑的海报行，一行一组；少数源只给平铺列表时兜一行「全部频道」，不再额外铺一遍「全部」重复全集。
- `LiveChannelCard` 统一 **112dp 宽 / 2:3 / 12dp 圆角**，与首页、分类页同一套尺寸；左右边距 20dp、卡间距 12dp、行距 20dp。
- 底部渐隐 `LIVE_FADE_HEIGHT = 110.dp`，列表 `contentPadding` 底部让出 `LIVE_FADE_HEIGHT + 16.dp`，否则最后一行的台名会被渐隐吞掉。
- **选中框乱**：`clickable` 默认 ripple 会铺满整张卡，看起来像多出一层乱框；改 `MutableInteractionSource + indication = null`，只留自绘选中态。
- 新增 `ChannelLogo.kt`：`tvg-logo` 有值且加载成功显示真台标；空 / 死链 / 加载中都垫 `PosterPlaceholder` 骨架，不会露灰板。骨架上叠极淡频道名水印（`ShowChannelWatermark` 可关），真台标成功后撤水印，避免透明 PNG 后面透出文字。

**搜索页（`SearchScreen.kt`）**
- 2 列结果网格换成「**站点名 + 一行横滑海报**」，比例与排版对齐首页 / 分类 / 直播；`poster_{id}` 共享元素 key 保留，跳详情的转场不受影响。缺图同样走 `PosterImage` → 骨架。

**海报缺失统一骨架（`PosterPlaceholder.kt` 重做）**
- 用户定调三条：色彩克制（Muted Palette）、渐变有方向性（对角线）、有动态质感（柔和扫光）。8.24 那两张电影主题占位图**全部停用**。
- `SkeletonPalette`：浅色 `#F2F2F7 → #E5E6EA`、深色 `#2C2C2E → #1C1C1E`，`Brush.linearGradient(Offset.Zero → Offset(w,h))`；扫光白 12% / 深色 5%，2600ms 线性无限循环。
- 明暗**不看** `isSystemInDarkTheme()`，改看 `MaterialTheme.colorScheme.background.luminance()` —— 手动切主题 / 动态取色 / 自定义色都跟得上当前色板。
- `phase` 由条目 id（seed）稳定散列，各卡扫光不同步、滚动不换相；`progress` 在 draw phase 读取，不触发重组。`SkeletonShimmerEnabled` 可整体关扫光，`label` 是默认关闭的极淡水印。
- 覆盖：分类页、首页 TMDB 海报行、`StandardPosterCard`（我的 / 旧分类 / 搜索）、直播台标、搜索结果。

**从搜索返回分类「卡一下」（`SourceCategoryScreen.kt`）**
- **根因**：`home` 是 NavHost 的独立 destination，跳去搜索 / 详情时整棵组合树移出，页面内 `remember { mutableStateMapOf(...) }` 的行片单缓存随之销毁；回来首屏可见行全部重新请求 —— 先露骨架，再过 `Semaphore(2)` 排队，碰到空结果还要等 500ms 重试，视觉上就是「重新加载」。
- **定案**：`CategoryRowCache` 进程级 object（`ConcurrentHashMap` + `SystemClock.elapsedRealtime()` 30 分钟 TTL），按 `site.key + typeId` 分桶，`peek / put / invalidate(site.key)`；只在 `reloadTick == 0` 时读缓存，下拉刷新按站点清空并强制重拉。返回首帧直接铺上次海报，零网络。

**遗留**
- `res/drawable-nodpi/` 下 `poster_placeholder_a.webp` / `_b.webp`（已随 `ecb60c9` 入库）**都没有代码引用**，只是中间产物，留着不影响构建。**10:13 用户确认「占位图也没有问题」→ 保留，不清理**，也不排期。原未入库的 `channel_logo_default.webp` 已于 **02:52 移入废纸篓**（见 8.33 遗留 2）。
- 线上 TMDB Worker 未部署（APK 直连 TMDB 是主路），不影响本轮功能。


### 8.26 TMDB 凭据移出源码 + 搜索页「最近搜索」（2026-11-08 01:07 装机，用户自测中）

**密钥泄露事故（公开仓库，读前必看）**
- 事实：`TmdbConfig.kt` 里曾硬编码 v4 Read Access Token（239 字符 JWT），由 `b93037a` 引入，**已推送到公开仓库** `353154/MobileBox`（public、2 forks），`origin/main` 的历史里仍能看到。
- 影响：token 只读（`api_read`），不涉及账号写权限，后果是额度被别人白嫖。
- 用户拍板：**只清空当前源码字面量**，**不重写 Git 历史、不 force push**（重写会改写 `882463c` 等所有 commit hash，且 fork / 已 clone 副本 / 缓存仍可能留着旧串）。
- ⚠️ **本节 09:53「硬编码原 token」定案已被 11-09 10:57 的「零配置默认态」覆盖作废，以 8.36 为准**（历史记录保留备查；`local.properties` 现为空、未配置不给数据）。
- **09:53 最终定案（覆盖 01:07「到后台轮换」与 02:52「确认撤销」两个中间决定）**：用户明确「tmdb 硬编码，反正我自己用，就用原来的 token」—— **保留公开历史里那枚原 token 继续使用，不撤销、不轮换、不换 key**。理由：纯个人自用，token 只读（`api_read`），最坏后果是额度被别人白嫖；撤销反而会立刻打断本机 APK 的全部 TMDB 链路。风险由用户自行承担。
- 事实仍成立：**代码清空不会让旧串失效**，公开历史 `b93037a`（含 fork）里那串至今有效；将来若要让它失效，**唯一动作**仍是 TMDB → Settings → API → 撤销 / 重新生成 v4 Read Access Token，**当前不执行**。`TmdbConfig.kt` / `app/build.gradle.kts` 注释里「必须撤销 / 轮换」是 01:11~02:52 的安全建议，属历史提示，**以本节 09:53 决策为准**（未改代码，避免无功能变化的重编译）。

**代码定案**
- `local.properties`（`.gitignore` 已忽略）新增 `TMDB_TOKEN=`；`app/build.gradle.kts` 照 `DEFAULT_SUB_URL` 的模式读它并 `buildConfigField("String", "TMDB_TOKEN", …)`；`TmdbConfig.ACCESS_TOKEN` 由 `const val` 字面量改为 `val = BuildConfig.TMDB_TOKEN`（引用 Java 静态常量不能用 `const`）。
- 旧凭据已由脚本原样搬进 `local.properties`，**本次装机功能不中断**；**09:53 决策是继续沿用这一枚，不改这一行、不重编译**（只读复核见 8.33：`BuildConfig.java` 里的常量与它逐字节一致，现机 APK 就是这枚原 token）。留空则 `isConfigured = false`，刮削整体关闭；将来若换 key，只需替换这一行再重新编译。
- **仍存在的边界**：token 编译进 APK（BuildConfig 是编译期常量），反编译可提取。对外分发必须改走 `tools/tmdb-proxy/worker.js`，把 token 放 Worker 环境变量 —— 当前是个人自用直连，不做。
- `MobileBoxApp.kt` 注释同步改为「凭据由 local.properties 注入 BuildConfig」。
- 复核：`app/src/main` 与 `tools` 里已无 JWT 字面量，只剩 `TmdbClient.isBearerToken()` 的 `startsWith("eyJ")` 判断与 Worker 注释。

**最近搜索**
- 新增 `data/search/SearchHistoryStore.kt`：独立 `search_prefs` DataStore（与 `watch_prefs` 分开），最多 10 条、大小写不敏感去重、最新在前；`Application.onCreate` init 一次，共享一份 StateFlow，UI 用 `collectAsState()` 不带 initial。
- `ui/search/SearchScreen.kt`：只在未搜索的空状态显示「最近搜索」chips（`FlowRow` + `InputChip`），点 chip 回填关键词并直接搜索，右侧 × 删单条、右上角「清空」；`submit()` 发起时写入，不记空词、不记结果对象。结果页不叠历史，避免挡住海报行。
- 会话内免重查仍由进程级 `SearchMemory` 负责，两者职责不混。
- **编译坑**：`Modifier.weight` 是 `ColumnScope` 的成员扩展，**不要** import `androidx.compose.foundation.layout.weight`（该顶层符号是 internal，导入即编译失败）。

**状态**：`assembleDebug` BUILD SUCCESSFUL + `adb install -r` Success（01:07）；按约定未自测。**未 commit、未 push、ROADMAP 未勾**，等用户真机验收。


### 8.27 详情页搜索转圈 + GitHub 版凭据占位符（2026-11-08 01:11 装机，用户自测中）

**详情页「正在搜索播放源」加转圈**
- 所有影片详情入口（TMDB 首页 / 采集源 / 搜索结果 / 观影列表）共用 `MovieDetailScreen`，
  「播放资源」区块在 `routes.isEmpty() && sourceState == SourceLookup.Searching` 时显示「正在搜索播放源…」。
  原来只有一行静态文字，看着像卡住；现在文字左侧挂 **16dp `CircularProgressIndicator`**（2dp 线宽，
  颜色取 `LocalBTextColors.primary@70%`，与文字同色）。`NotFound / Idle` 仍是纯文字，
  `NotFound` 的副提示「换一个订阅源…」原样保留。
- **未动**：播放态「正在尝试 X」由播放器自带 buffering 菊花；搜索页「正在搜索全部站点…」本来就有转圈；
  `PlayerDetailScreen` 的「正在搜索局域网电视设备」是 DLNA toast，不是搜资源。

**GitHub 版凭据改成显式占位符（用户 01:08 定案）**
- 用户要求：真实 key **直接硬编码进本地 APK**（自用），但**不提交 GitHub**，
  GitHub 上的代码里用「一串待填写字符」代替并写好注释。
- `TmdbConfig.kt` 入库版：
  ```kotlin
  const val PLACEHOLDER_TOKEN = "YOUR_TMDB_V4_READ_ACCESS_TOKEN_HERE"
  val ACCESS_TOKEN: String = BuildConfig.TMDB_TOKEN.ifBlank { PLACEHOLDER_TOKEN }
  val isConfigured: Boolean get() = ACCESS_TOKEN.isNotBlank() && ACCESS_TOKEN != PLACEHOLDER_TOKEN
  ```
  注释里写明「禁止把真实 token 写进本文件 / 真实值只在 `local.properties` / 编译期注入 BuildConfig /
  对外分发必须改 Worker 代理」。`app/build.gradle.kts` 的注释同步为「本地构建把真实 key 编译期硬编进 APK」。
- **`isConfigured` 必须排除占位符**：否则拿一串假 token 去打 TMDB 会 401，并触发 `tokenInvalid`
  让本次进程内所有刮削停摆。
- 链路效果：本地 `local.properties → BuildConfig.TMDB_TOKEN → 编译期常量进 APK`；
  GitHub 上 `TmdbConfig.kt` 只有占位符 + 注释，`build.gradle.kts` 只有读取逻辑，无明文。
- ⚠️ **占位符只对新提交生效**：公开仓库历史里 `b93037a` 的旧明文仍在（用户决定不重写历史）。
  **09:53 定案：不撤销、不轮换**，这枚旧串继续作为本机自用凭据（见 8.26 / 8.33）。
  唯一能让它失效的动作仍是维护者到 TMDB 后台撤销 / 轮换，**当前不执行**。

**状态**：`assembleDebug` BUILD SUCCESSFUL + `adb install -r` Success（01:11），未自测；
待入库文件复核无 JWT 明文。**未 commit、未 push、ROADMAP 未勾**，等用户真机验收。

### 8.28 演员作品时间轴（2026-11-08 01:24 装机，用户自测中）

> ⚠️ **02:06 覆盖**：本节「页面」小节里关于**人物信息属于 A 层**、**海报墙 4 行错落网格 / 26s 呼吸漂移 / 1.35 倍放大**、
> **动画值必须在 composition 层读成普通 Float** 的描述已全部作废，以 **8.30** 为准。
> 入口、数据层、三层遮罩（01:45 定案）、时间轴行、灰框与评分徽章的结论仍然有效。

**需求**（用户给三张参考图）：点详情页的演员信息，**能从 TMDB 查到资料才展开**一个时间轴页；
上半屏是该演员参演作品海报的拼接、缓慢移动，时间轴里的作品点进去能看影片详情页。

**入口与「查得到才展开」**
- `MovieDetailScreen` 的 `CastRow` 头像可点（关 ripple：`indication = null`，与直播卡片同款）。
  点击后**先在详情页异步预查** `TmdbRepository.personProfile(personId, name)`：查得到才回调
  `onPersonClick(personId, name)` 让导航层跳页；查不到只弹一句 Toast「TMDB 暂无该演职人员的作品资料」，
  **不跳进空壳页面**。预查期间头像上叠半透明黑底 + 22dp 白转圈，避免用户以为没点上；
  `AtomicBoolean` 防连点。两个 detail 路由都接了同一个回调。
- 预查结果填进 `TmdbRepository` 的进程缓存，时间轴页 `peekPerson(personId)` 命中即**首帧有数据**；
  只有杀进程后直达 / 6 小时缓存过期才由页面自己再拉一次（内含加载态与空态兜底）。
- `TmdbPerson` 新增 `personId`：从 credits 的 cast/crew `id` 带出，详情页点头像直接按 id 查人，
  不做姓名歧义。订阅源 `actor` 文本回退出来的人 `personId = 0`，才走 `/3/search/person`
  （同名时按「姓名完全一致 → 表演部门 → 热度」取第一个）。旧缓存缺该字段由 Gson 反射赋 0，兼容。

**数据层**
- 新增响应模型：`TmdbPersonSearchResponse` / `TmdbPersonDetailResponse` /
  `TmdbCombinedCredits` / `TmdbCreditItem` / `TmdbExternalIds`；对外模型
  `TmdbPersonProfile`（personId / 姓名 / 头像 / 部门 / X / IG / works）与 `TmdbPersonWork`。
- 主请求：`/3/person/{id}?language=zh-CN&append_to_response=combined_credits,external_ids`，
  复用 `TmdbRepository.request` 的直连 → Worker 降级、熔断、`isConfigured` 检查。
  `tools/tmdb-proxy/worker.js` 白名单补 `/3/search/person` 与 `/3/person/{id}`（线上 Worker 仍未部署）。
- `buildWorks()`：cast + 主要 crew（只留导演/编剧/制作人/主创等，`TmdbJobNames` 白名单）按
  `type:id` 合并，同一部片既演又导合成一条、身份并列；日期按 ISO 字符串倒序（无日期排最后），
  `genre_ids` 经 `TmdbGenreNames` 翻中文取 2 个，上限 60 条。评分只原样保留，
  票数太少由 UI 决定是否显示。
- 缓存：`personCache`（`ConcurrentHashMap`，6h TTL，key = `id:` / `name:`）+ `personNameIndex`（姓名→id）。
  **不落盘**：作品年表会随 TMDB 更新，没必要塞进 500 条的 `tmdb_cache.json`。

**页面 `ui/person/PersonTimelineScreen.kt`**
- 结构是 `Box` **三层**（01:45 最终定案，照搬详情页 A/B 层级，见下方追记）：
  ① **A 层** = 固定的 `PersonHeader`（高 `screenHeightDp × 0.52`，360~520dp），**一动不动、自身也不淡出**；
  ② **整屏遮罩** = 全屏纯 `colorScheme.surface` 矩形，
  `drawBehind { drawRect(surface.copy(alpha = veilProgress)) }`，
  `veilProgress = scrolled / (headerHeightPx × 0.9)` 随滚动 0→1 **均匀交叉淡入**
  （不是面板从下往上盖、也不是空间渐变起始段，整屏同一个 alpha，任何时刻都没有边界）；
  ③ **B 层** = 完全透明的 `LazyColumn`，第 0 项只是等高透明 `Spacer`，**所有行与卡片都不画背景**。
- 海报墙：取年表里前 18 张有海报的作品，走 `TmdbImage.posterSmall`（w185，一屏十几张省一个数量级流量）；
  4 行错落网格（4/5/3/4 列）+ 每张 ±4.5° 稳定散列微倾斜，`graphicsLayer` 放大 1.35~1.43 倍留出漂移余量，
  `rememberInfiniteTransition` 单程 26 秒（`RepeatMode.Reverse`，一来回 52 秒），横移 ±85px / 纵移 ±45px
  + 缓慢呼吸缩放，相邻两行再反向轻移 ±28px。**放大留边是硬要求**：不做的话漂移时会露出底色。
  缺图一律 `PosterImage` 垫 Muted Palette 骨架。
- 遮罩：`Brush.verticalGradient`，**终点必须是不透明的 `colorScheme.background`**，
  否则海报墙与时间轴之间会切出水平硬线（首页底部渐隐层踩过同一个坑）；顶部压暗保证状态栏图标可读。
- 头像（96×128dp 圆角）/ 姓名 / 「N 部作品」/ X、IG 账号压在墙上下缘；返回按钮是独立悬浮的
  半透明白圆底 + 近黑箭头，带 `statusBarsPadding()`，不随列表滚动。
- 时间轴行固定 122dp：左侧 62dp 画 1dp 竖线 + 圆点（`drawBehind`），显示年 / 月；右侧卡片
  （68dp 宽 2:3 海报 + 片名 + 「电影/电视剧 · 类型 · ★评分」+ 身份；评分 `voteCount >= 10`
  才显示，01:39 起并入类型行纯文本、不再有独立徽章），**整行与卡片完全透明**（01:45 定案），
  `indication = null`。点卡片走 `detail/tmdb/{type}/{tmdbId}` —— 复用首页轮播那条路由，
  详情页自己补元数据并回订阅源搜可播线路。

**01:30 排版修复（用户截图反馈：两个灰色框）**
- **现象**：时间轴每张卡片左侧多一格浅灰框、真海报被挤到右侧，文字区变窄导致「饰演 Prue McKeel (voi…」被截断；上半屏演员头像上方也多一块大灰框，姓名 / 作品数 / 社交行被整体下推。
- **根因**：`PosterImage` 输出的是**两个平级节点**（`PosterPlaceholder` 骨架 + `AsyncImage` 真图），靠调用方把它们放进 `Box` 叠放。首页 / 分类页 / 搜索页原本都是 `Box + fillMaxSize()`，所以一直正常；新页面在 `Column` / `Row` 里直接调用，骨架就被当成独立一格排出来。**不是缺图、也不是骨架色板问题**。
- **修法**：`PersonTimelineScreen` 三处（头像、海报拼接墙每格、时间轴卡片海报）各包一层 `Box`，尺寸 / 圆角 / 倾斜挂外层 Box，`PosterImage` 只传 `Modifier.fillMaxSize()`。**公共组件 `PosterImage` 一行未动**，不影响已验收的首页 / 分类 / 搜索。
- 顺带说明：卡片里的「TMDB 7.x」小灰条是评分徽章（`voteCount >= 10` 才显示），不是灰框；01:30 未改，01:39 依用户反馈去掉。

**01:39 三项修复（用户截图反馈：卡片右侧黑框 / 海报墙不动 / 墙跟着用户上滑）**
- **「黑框」不是缺图**：是 TMDB 评分徽章。时间轴行固定 122dp、卡片内边距 10dp → 内容区 102dp，
  片名 + 两行说明 + 7dp 间距 + 徽章总高溢出，`Column` 垂直居中后被裁掉下半截，
  只剩一条带半截文字的灰底圆角块，看起来像莫名的空框。
  **修法**：删掉独立徽章 `Box`，评分以 `★ x.x` 纯文本并入类型行（`voteCount >= 10` 口径不变），
  行高 122dp 与 68×102 的 2:3 海报比例都不动。
- **墙「不动」**：原漂移只有 60px / 42 秒（≈1.4px/s），叠加 1.35 倍缩放后肉眼几乎无法察觉；
  且动画 State 只在 `graphicsLayer` 的 draw-phase block 里读，订阅关系不稳。
  **修法**：`rememberInfiniteTransition` 与 `drift` 的读取提到 `PersonHeader` 的 composition 层，
  以普通 `Float` 传进 `PosterCollage`；单程 26 秒（`RepeatMode.Reverse`，一来回 52 秒），
  横移 170px / 纵移 90px、缩放 1.35→1.43 缓慢呼吸、±0.5° 微转，
  相邻两行再反向轻移 ±56px，静看几秒可辨流动又不跳帧。
- **墙「跟着滚」**：原实现把 `PersonHeader` 当 `LazyColumn` 第 0 项，必然一起被推走。
  **修法**：`PersonHeader` 移到 `Box` 固定底层，`graphicsLayer.alpha` 由
  `derivedStateOf { firstVisibleItemScrollOffset / (0.95 × headerHeightPx) }` 线性归零 ——
  **墙留在原地慢慢淡出**（头像 / 姓名 / 作品数一起淡出，不做任何 translationY）；
  列表第 0 项改等高透明 `Spacer`，每个 `TimelineRow` 整行刷不透明页面背景，
  内容上滑时盖住正在淡出的墙，不会行间漏图。返回按钮仍独立悬浮。
  - ⚠️ **本条的「行背景盖墙」与「header 自身 alpha 淡出」已被 01:45 推翻**：
    行背景会随滚动冒出一堆矩形块并切出硬分界线。最终方案见下方 01:45，以三层结构为准。
- 改动只落在 `ui/person/PersonTimelineScreen.kt` 一个文件，TMDB 数据层 / 导航 / 公共组件均未动。

**01:45 最终修正（用户截图：滑动时突然出现长方块移动、上下分界线太明显；提示「还记得 AB 层级动画时 A 层怎么隐藏的吗」）**
- **根因**：01:39 用「每个 `TimelineRow` 整行刷不透明页面背景」去掩盖固定底层，等于让一串
  122dp 矩形块随滚动一块块冒出来，块顶就是那条明显的水平分界线；同时卡片自己的
  `background(surface)` 在海报墙区域也是一块白矩形。这是用「内容去盖 A 层」，方向就错了。
- **照搬详情页 A/B 定案**（`MovieDetailScreen` 第 902–915 行）：A 层海报墙**固定不动、自身不淡出**，
  隐藏它的是**一层全屏纯 `colorScheme.surface` 色矩形**，靠 `drawRect(surface.copy(alpha = p))`
  让 alpha 随滚动 0→1 **均匀交叉淡入** —— 整屏同一个 alpha，无面板边界、无渐变起始段、无灰带。
  B 层内容面板完全透明。浅色主题「变白」、深色主题「压暗」。
- **具体改动**（仍只动 `PersonTimelineScreen.kt`）：
  ① 删 `headerAlpha` 与 `PersonHeader` 的 `alpha` 参数 / `graphicsLayer.alpha`，A 层不再自己淡出；
  ② `headerAlpha` 换成 `veilProgress = scrolled / (headerHeightPx × 0.9f)`（详情页用 0.65，这里放慢到 0.9 保持「慢慢隐藏」），
  在 A 层与 `LazyColumn` 之间插一层 `Box(Modifier.fillMaxSize().drawBehind { drawRect(veilColor.copy(alpha = veil)) })`，
  `veil` 在 composition 层读成普通 Float 再进 draw lambda（避免 draw-phase 订阅不稳）；
  ③ 删掉 `TimelineRow` 的整行 `.background()`、参数 `backgroundColor`，以及卡片的
  `.clip(RoundedCornerShape(12.dp)) + .background(cardColor)` —— **B 层全透明**，
  文字 / 海报直接浮在遮罩上；圆点外圈改用 `veilColor`；空态 `Column` 的背景也一并删掉。
- 遮罩色取 `surface`（不是 `background`）：与详情页一致，卡片不再有独立底色后也不会出现色差块。
  头部渐变终点仍是不透明 `background`（保证首屏零接缝），被整屏遮罩均匀覆盖后自然收敛到 `surface`。

**状态**：首轮 `assembleDebug` BUILD SUCCESSFUL + `adb install -r` Success（01:24），中途修了一个误 import `androidx.compose.foundation.lazy.item`（`item` 是 `LazyListScope` 成员方法，不需要导入）。
排版修复版 `assembleDebug` BUILD SUCCESSFUL（01:29 产物）；第一次 install 时设备短暂离线（`adb devices -l` 为空），01:30 复查设备已重新上线并 **`adb install -r` Success**。
01:39 三项修复版 `assembleDebug` BUILD SUCCESSFUL（17s）+ **`adb install -r` Success**。
01:45 整屏遮罩版 `assembleDebug` BUILD SUCCESSFUL（17s）+ **`adb install -r` Success**（01:45），已装到真机。
待入库文件复核无 JWT 明文。**02:45 用户验收通过，ROADMAP 已勾，随本轮提交推送**（全程按约定未自测 / 未截图，验收由用户发起）。

### 8.29 详情页剧照 / 相关作品 / 分集卡片（2026-11-08 01:58 装机，用户自测中）

**需求**（用户给两张参考图）：详情页剧照按参考图放大；剧照下面新增「相关作品」可左右滑；
删除最下方的「离线缓存 / DLNA投屏 / 分享」；**如果有数据**给每一集补海报（分集剧照）和每集简介，
简介显示不完整时**点简介本身**查看更多、**不要任何提示按钮**。

**数据层（新增，不动 `TmdbMeta` / 磁盘缓存）**
- 对外模型 `TmdbRelatedWork`（id / type / 片名 / 海报 / 评分 / 年份 / 简介）、
  `TmdbEpisodeInfo`（采集站集号 / 集名 / 简介 / `stillUrl` / 播出日期 / 时长）；
  内部响应 `TmdbSeasonListResponse` / `TmdbSeasonBrief` / `TmdbSeasonResponse` / `TmdbSeasonEpisode`。
- `TmdbRepository.relatedWorks(type, id)`：`/3/{type}/{id}/recommendations` 优先、空结果回退
  `/similar`（Worker 白名单**本来就已放行**这两条），只留有标题 + 有海报的条目、去重取 12 条；
  `media_type` 响应里没有，沿用当前影片类型。空结果也缓存，避免每次进页面打两遍接口。
- `TmdbRepository.episodeInfos(tmdbId, episodeCount)`：**仅 TV + 多集**。先取 `/3/tv/{id}` 顶层的
  `seasons`（排除 season 0），单季剧按 `episode_count == 源站集数` 精确命中，多季剧按季序累加、
  **最多拉 3 季**防请求风暴；再逐季 `/3/tv/{id}/season/{n}` 取 `still_path / overview / air_date / runtime`，
  按连续编号映射回采集站集号。`worker.js` 白名单补 `/3/tv/\d+/season/\d+`（线上 Worker 仍未部署，直连为主路）。
- 两份数据都是**进程级 6h 缓存**（`relatedCache` / `episodeCache` / `seasonBriefCache`），
  不落盘：分集资料会随 TMDB 更新，且不该撑大 500 条的 `tmdb_cache.json`。
  拿不到一律返回空，UI 整块隐藏 —— 沿用「TMDB 是增强，不是功能依赖」。

**页面 `MovieDetailScreen.kt`**
- 剧照 `StillsRow`：从 200×112dp 小卡改成 **屏宽 78% 的 16:9 大横图**（`aspectRatio(16f/9f)`），
  右边露出下一张一角；缺图 / 死链改走 `PosterImage` 骨架（必须放 `Box` 叠放两节点），不再留灰板。
- 新增 `RelatedWorksRow`（剧照下方）：248×96dp 横滑卡片，左侧 54dp 竖版海报 + 片名 / ★评分·年份 / 两行简介，
  `indication = null`；点卡片经新增的 `onOpenRelated` 回调由 `AppNavigation` 两个 detail 路由接走，
  复用 `detail/tmdb/{type}/{id}`。**与剧照共用 `entranceMotion(order = 6)`，不新增入场组**。
- **删除底部整行**「离线缓存 / DLNA投屏 / 分享」三个 `DetailAction` 及 `DetailAction` 函数本身、
  三个 icon 与 `ImageVector` import。`EntranceGroupCount = 8` **保持不变**，order = 7 留空槽，
  整条 600ms 入场编排一个数字没动（高频雷区）。
- 新增 `EpisodeCards`：**只在 `episodeInfos` 非空时**出现，播放态与浏览态各挂在 `EpisodeChips` 之后。
  236dp 横滑卡片 = 16:9 分集剧照 + 播出日期 + 「第 N 集 · X 分钟」+ 集名 + 简介。
  简介 `maxLines = 2`，`onTextLayout` 记录 `hasVisualOverflow`，**点简介文字本身**在 2 行 ↔ 12 行间展开/收起，
  没有「查看全文」之类任何提示按钮；外层卡片点其它区域仍是 `startPlayback + onPlayEpisode` 播该集
  （内层 `clickable` 优先消费简介点击）。选中集用 1dp 淡描边，不铺底色。
  集号先按 `episodeId` 取，取不到按列表顺序兜底；完全没有资料的集不出卡片，选集 chips 与播放逻辑零改动。

**状态**：`assembleDebug` BUILD SUCCESSFUL（32s，一次通过，仅 1 条无关的 `OpenInNew` 弃用警告）
+ `adb install -r` Success（01:58），已装机。改动文件：`TmdbModels.kt` / `TmdbRepository.kt` /
`MovieDetailScreen.kt` / `AppNavigation.kt` / `tools/tmdb-proxy/worker.js`。
待入库文件复核无 JWT 明文。**02:45 用户验收通过，ROADMAP 已勾，随本轮提交推送**（全程按约定未自测 / 未截图，验收由用户发起）。

---

### 8.30 演员页层级重排 + 倾斜传送带海报墙 + 社交跳转（2026-11-08 02:06 装机，用户自测中）

> ⚠️ **02:22 覆盖**：本节「背景墙」小节的**「两遍首尾拼接 + 整块一次性平移 + 6 列 × 6 张 × 1.7 倍」**
> 与 **`headerHeight = 0.62` 屏高、A 层只占 `headerHeight`** 全部作废 —— 真机上整块内容移出可见区后
> 第二组补不进来，演员上方整片露白（用户截图反馈）。以 **8.31** 的逐格取模方案为准。
> 人物信息与时间轴同层、X/IG 跳转、三层遮罩、渐变终点不透明 background 等结论仍然有效。

**需求**（用户 02:02 口述）：① 演员信息和下面时间轴放在**同一个层级**，刚进入时这个层级**更靠屏幕下一些**；
② 该演员有 X / Instagram 信息时**点击可以跳转**；③ 背景墙整体**逆时针旋转约 -15°**；
④ 墙没有做任何对角线计算，只是**顺着自己内部 Y 轴向上匀速平移**，倾斜后看起来是向左上方斜向滑动；
⑤ 移动由**独立时间动画**驱动、与手指无关，靠**取模 / 首尾拼接**让最上面一排滑出后从最下方重新出现，无限无缝循环；
⑥ 拼接方式是**多个垂直列**的超大网格，相邻列有**固定初始 Y-Offset**形成砖块交错。

**层级（覆盖 8.28 的旧描述，三层遮罩不动）**
- A 层 `PersonHeader` **只剩海报墙 + 渐变 + 加载转圈**：固定底层、自身不位移不淡出，整屏 `surface` 遮罩
  （`veilProgress = scrolled / (0.9 × headerHeightPx)`，01:45 定案）仍按滚动均匀淡入。
- B 层 `LazyColumn` **完全透明**，顺序为：第 0 项等高透明 `Spacer` → **第 1 项新增 `PersonInfoBlock`**
  （96×128 头像 + 姓名 + 「N 部作品」+ X / IG）→ 时间轴行 / 空态。
  即人物信息与时间轴**同为列表项、一起随手指滚动**，不再压在 A 层墙上被遮罩盖掉。
- `headerHeight` 由 `screenHeightDp × 0.52`（360~520dp）改成 **`× 0.62`（420~600dp）**：
  A 层墙高与 B 层占位等高，人物信息正好从墙的下缘（渐变已收敛成纯 `background`）开始，
  文字直接用 `onSurface / onSurfaceVariant`，不画任何背景块，浅色 / 深色都读得清。

**背景墙 `PosterCollage`（整段重写）**
- 静态 `graphicsLayer { rotationZ = -15f; scaleX/scaleY = 1.7f }` 加在整个网格容器上。
  放大是为了让旋转后的四角仍被海报覆盖、绝不露底色；**渐变层不跟着转**。
- 不做对角线计算：唯一动画是 `Row` 的 `graphicsLayer { translationY = -drift.value × 一组高度 }`，
  沿容器自身 Y 轴**匀速向上**；容器本身是斜的，用户看到的就是向左上方的斜向流动。
  `rememberInfiniteTransition` + `tween(38_000, LinearEasing)` + **`RepeatMode.Restart`**，与列表 / 手指完全无关。
- **无缝循环**：每列把同一组海报**首尾拼接渲染两遍**（`row % perColumn` 保证第 7~12 张复刻第 1~6 张），
  一组 = 6 张 × (144dp + 10dp) = **924dp**，两遍 ≈ 1838dp；向上平移恰好一组高度后 Restart 回 0，
  两组内容完全一致 → 重启瞬间没有跳帧（等价于取模传送带）。任何 drift 值下可见区域都被盖满。
- **交错列拼接**：6 个垂直 `Column`（每列 96dp 宽、2:3 海报 96×144dp、10dp 间距），
  奇数列用静态 `offset(y = -77dp)` 整体上移半张形成砖块错落；**负偏移**是为了平移时顶部永远有海报。
- 海报取年表前 **30 张**（原 18 张）`posterSmall`（w185），缺图仍走 `PosterImage` 垫 Muted Palette 骨架；
  每个 tile 都包 `Box` 叠放 `PosterImage` 的两个节点。
- **动画读取位置更正**：这次传的是 `State<Float>` 的**引用**，只在唯一一个 `graphicsLayer` 的 draw 阶段读 `.value`，
  70 多个 tile **不参与每帧重组**、只重绘一层变换。01:39 判「墙不动」的真实原因是幅度太小（60px / 42s），
  不是 State 订阅失效 —— 这次单程 924dp / 38s 位移足够明显。8.28 / TECH_NOTES 19 里
  「必须在 composition 层读成普通 Float」那句作废。

**社交跳转**
- `TmdbPersonProfile.twitterId / instagramId` 来自 `external_ids`，**有值才显示**；
  `SocialHandle` 用下划线 + `↗` 提示可点，关 ripple，不画背景块（避免 B 层出现长方块）。
- `openSocialLink()` 去 `@` 前缀 → `https://x.com/{id}` / `https://www.instagram.com/{id}/`，
  `Intent.ACTION_VIEW` + `FLAG_ACTIVITY_NEW_TASK` + `runCatching`，交给系统决定开 App 还是浏览器。

**状态**：`assembleDebug` BUILD SUCCESSFUL（20s，一次通过）+ `adb install -r` Success（02:06）。
改动**只落在 `ui/person/PersonTimelineScreen.kt` 一个文件**（TMDB 数据层 / 导航 / 公共组件均未动，
社交字段本来就由 8.28 的数据层带出）。待入库文件复核无 JWT 明文。
**02:45 用户验收通过，ROADMAP 已勾，随本轮提交推送**（全程按约定未自测 / 未截图，验收由用户发起）。
**02:22 追记**：用户真机截图反馈上半屏一片灰白、演员头像上方全空 → 见 8.31。

---

### 8.31 演员页露白修复：逐格取模传送带 + 墙铺满全屏（2026-11-08 02:22 装机，用户自测中）

**用户反馈（附截图）**：① 演员位置太靠下，头像背景一开始是纯白、上方整片空白；
② 海报墙一移动就变白，**「独立于前景的无限循环 / 首尾拼接」并没有实现**。

**根因（两条叠加）**
- 02:06 的 `PosterCollage` 是「每列 12 张超高 `Column` + 整块 `Row` 一次性 `translationY` 平移」，
  1838dp 高的子 layer 在旋转 / 缩放的父 layer 里被裁掉，内容移出可见区后第二组补不进来 → 露白。
- A 层 `PersonHeader` 只占 `headerHeight`（0.62 屏高），渐变终点又是不透明背景色，
  于是头像上方本来就是「墙没画出来 + 渐变」的一整块灰白。
- 另一条隐患：海报 URL 全空时 `PosterCollage` 直接铺一整片全屏 `PosterPlaceholder`，
  那只是一块平滑渐变白板，没有网格、也看不出流动 —— 截图观感与它完全一致。

**修法（仍只改 `ui/person/PersonTimelineScreen.kt`）**
- **逐格取模，替代整块拼接**：`y = ((baseY - drift × 周期) mod 周期)`，每格用
  `Modifier.offset { }` 的 **layout 阶段** lambda 读 `State<Float>.value` 定位（只重放 offset、不重组）。
  周期 = 5 格 × 154dp = **770dp**；7 个垂直列 × 每列 5 格 = **35 个 tile**（原 72 个），
  奇数列 `baseY` 错开半格形成砖块交错。滑出上边界的那一格立刻从循环底部补回，
  可见区（倾斜缩放后约 y ∈ [157, 643]dp）任何 drift 下都铺满；`drift=1` 与 `drift=0` 的
  取模结果完全相同 → `RepeatMode.Restart` 零跳帧。仍是 38s 单程 `LinearEasing` 时间动画、与手指无关。
- **墙铺满全屏**：A 层 `PersonHeader` 从 `.height(headerHeight)` 改 `fillMaxSize()`，
  放大 1.7 → **1.8 倍**、旋转仍 -15°。
  ❌ **本节「渐变在 B 层占位（0.56）附近收敛成不透明 background」已于 02:31 作废** ——
  用户截图指出那样会从演员头像中部就开始发白；改为「白纱起点精确对齐时间轴首行」，见 **8.32**。
  「渐变终点必须不透明 background」这条本身仍成立。
- **演员上移**：`headerHeight` 从 `0.62`（420~600dp）回到 **`0.50`（360~480dp）**，
  B 层占位与人物信息整体上移约一截。
- **空数据保险**：`posters` 为空不再 early-return 整片骨架，改用 `urls = listOf("")` 照常铺 35 格，
  每格走 `PosterImage` 的 Muted Palette 骨架（`seed = "wall-$col-$row"` 保证相位错落）。

**状态**：`assembleDebug` BUILD SUCCESSFUL（20s，一次通过）+ `adb install -r` Success（02:22）。
三层遮罩、B 层全透明、X/IG 跳转、时间轴行、评分并入类型行均未动。
待入库文件复核无 JWT 明文。**02:45 用户验收通过，ROADMAP 已勾，随本轮提交推送**（全程按约定未自测 / 未截图，验收由用户发起）。
**02:31 追记**：用户反馈「背景从演员中部就开始模糊，希望从时间轴开始的位置才模糊」→ 见 8.32。

---

### 8.32 演员页白纱起点对齐时间轴首行（2026-11-08 02:31 装机，02:45 验收通过）

**用户反馈（附截图）**：海报墙从**演员头像中部**就开始变白/发糊，红圈标出头像与姓名周围那圈白雾；
要求「从时间轴开始的位置才模糊」—— 即演员头像 / 姓名 / 作品数 / X·IG 整块后面都应是清晰海报，
白化只在时间轴首行以下出现。

**根因**：8.31 的 A 层渐变用了整屏相对 stop（`0.34 黑0.26 → 0.56 不透明 background`），
`0.34 ~ 0.56` 正好落在头像中部到姓名之间；而且 stop 从「半透明黑」插值到「不透明白」，
RGB 一起变化，中间态掺出灰雾 —— 用户看到的「模糊」其实是这层灰白纱，不是真的 blur。

**定案（02:31）**：渐变拆成互不重叠的两层，都在 `PersonHeader` 里、都不跟着列表滚动。
1. **顶部压暗**：`Brush.verticalGradient` 的 `startY = 0f / endY = fadeStartPx × 0.5f`，
   `黑 0.34 → 黑 0.10 → 黑 alpha 0`，之后 clamp 成全透明，只负责状态栏图标可读。
2. **底部白纱**：`startY = fadeStartPx`（**时间轴首行的 y**），`endY = fadeStartPx + 120dp`，
   颜色只从 `background.copy(alpha = 0f)` 到不透明 `background` —— **只变 alpha、不变 RGB**，
   所以没有灰雾；终点之后 clamp 保持纯色，时间轴文字仍落在纯背景上，首屏零接缝。

**`fadeStartPx` 怎么来**：`headerHeightPx`（等高占位）+ `infoBlockHeightPx`。
后者由 `PersonInfoBlock` 外层 `Modifier.onGloballyPositioned { it.size.height }` 实测，
初值 268dp 兜底 —— 有无 X/IG、字体缩放、不同机型都自动对齐，不写死屏高比例。
高度不随滚动变化，所以回调不会造成反复重组。

**人物信息文字（配套改）**：既然压在清晰海报上就不能再用 `onSurface` 深色字。
`PersonInfoBlock` 用 `lerp(Color.White, primary, veil)` / `lerp(白 0.82, secondary, veil)`，
首屏白字 + `Shadow(黑 0.55, offset(0,2), blur 8)`；用户上滑时整屏 `surface` 遮罩淡入，
文字同步过渡到深色，不会「白字掉进白底」。社交链接同样带阴影，下划线 + ↗ 与跳转逻辑不变。

**状态**：`assembleDebug` BUILD SUCCESSFUL（14s；中途修了一个 `LocalTextStyle` 的包名 ——
它在 `androidx.compose.material3` 而不是 `androidx.compose.ui.text`）+ `adb install -r` Success（02:31）。
改动**只落在 `ui/person/PersonTimelineScreen.kt` 一个文件**：三层遮罩、墙的取模传送带、
B 层全透明、时间轴行、X/IG 跳转全部未动。待入库文件复核无 JWT 明文。
**02:45 用户验收通过，ROADMAP 已勾，随本轮提交推送**（全程按约定未自测 / 未截图，验收由用户发起）。

---

### 8.33 收尾两批 + 批量验收（2026-11-08 02:34 / 02:40 装机，02:45 验收通过）

**02:34 白纱过渡上移**（只改 `ui/person/PersonTimelineScreen.kt`）：用户「模糊效果过渡下调了，
再往上一点，大概在时间轴刚开始的位置」。02:31 把 `startY` 精确设成 `fadeStartPx` 后，
120dp 过渡整段压在时间轴首行**下方**、首行上半还透着清晰海报，观感偏低。改法**不是**把起点
写回屏高比例（会重演 8.31「演员中部发白」），而是整段渐变前移固定 88dp：
`gradientStartPx = (fadeStartPx - 88.dp).coerceAtLeast(0f)`，`startY = gradientStartPx`、
`endY = gradientStartPx + 120.dp` → 首行顶端约 73% 不透明、再 32dp 完全纯色，
起点仍在头像下方且 alpha≈0。顶部压暗层、整屏 `surface` 遮罩、取模墙、B 层全透明均未动。

**02:40 选集胶囊条件化**（只改 `ui/detail/MovieDetailScreen.kt`）：用户截图指出「第01/02/03/04 集」
胶囊与下方分集剧照卡片重复，要求刮削出每集简介和内容时取消、没刮削出来就保留。定案拆两个布尔：
- `showEpisodeCards = episodeInfos.isNotEmpty()` —— 卡片显示条件保持原样。
- `hideEpisodeChips = episodeInfos 非空 && currentRoute.episodes.withIndex().all { 按 episodeId 或 index+1 命中 info } && 至少一条 info 带 overview/stillUrl`，`remember(episodeInfos, currentRoute)` 缓存。

**必须是 `all` 不是 `any`**：`episodeInfos()` 最多取 3 季、连续编号只覆盖到源站集数；
若 TMDB 只覆盖前 8 集而源站有 20 集，撤掉胶囊会让后 12 集彻底失去选集入口。
浏览态与播放态两处 `EpisodeChips` 都包 `if (!hideEpisodeChips)`；播放态「选集」标题**保留**
（`FavoriteToggle` 挂在 trailing，不能一起删），胶囊隐藏后卡片不再叠 16dp。

**02:45 批量验收**：01:07 ~ 02:40 共 11 批改动一次性验收通过，ROADMAP 四条补充迭代
（含 01:39 / 01:45 / 02:06 / 02:22 / 02:31 / 02:34 / 02:40 全部追记）已勾、CHANGELOG 已收口，
随本轮提交推送。详见 CHANGELOG 02:45 条与 TECH_NOTES 20 / 23。

**遗留（不属于本轮代码）**
1. **TMDB 凭据 —— 09:53 最终定案：保留原 token，不撤销、不轮换、不重写历史、不 force push**。（⚠️ 已被 11-09 10:57 零配置默认态覆盖作废，见 8.36）
   用户「tmdb 硬编码，反正我自己用，就用原来的 token」推翻了 01:07「到后台轮换」与
   02:52「确认撤销」两个中间决定。`local.properties` 的 `TMDB_TOKEN` **保持原值不动**，编译期注入
   `BuildConfig.TMDB_TOKEN` → `TmdbConfig.ACCESS_TOKEN`，**硬编码进本机 APK**；GitHub 入库版仍只有
   `YOUR_TMDB_V4_READ_ACCESS_TOKEN_HERE`（`.gitignore` 覆盖 `local.properties`）。
   - ⚠️ **风险已知并自担**：公开历史 `b93037a` 里的同一枚 token 仍在 public 仓库（含 fork）且**继续有效**，
     token 只读（`api_read`），最坏后果是额度被别人白嫖；反编译本机 APK 也能提取。纯个人自用、
     不对外分发，故不处理。代码清空不会让旧串失效。
   - **02:52 只读复核仍成立（且正是保留的理由）**：本机 `local.properties` 与 `b93037a` 泄露的是
     **同一枚**（长度 239、逐字节相同，比对未输出明文）→ 一旦撤销，首页 / 分类 / 详情搜源 /
     剧照 / 相关作品 / 演员时间轴 / 分集资料会**立刻全部失效**。当前不执行撤销，
     **APK 无需重装**（02:42 构建产物里的 `TMDB_TOKEN` 已复核与 `local.properties` 一致）。
   - 将来若真要换：① 后台生成新 v4 Read Access Token → ② 只改 `local.properties` 那一行
     （禁止贴进对话 / 文档 / 提交）→ ③ `assembleDebug` + `adb install -r`。
     **不要先撤销再慢慢换**。
2. ~~`channel_logo_default.webp` 等用户决定是否清理~~ —— **02:52 已清理**：代码零引用复核通过后
   移入 macOS 废纸篓（`~/.Trash/channel_logo_default_2026-11-08_0252.webp`，可恢复），
   未入库、未提交，工作区已干净。
3. `docs/` / `CHANGELOG.md` / `/.workbuddy/` 是本地私密文档，绝不 `git add -f` 强推。
4. 线上 TMDB Worker 未部署（用户明确 APK 直连 TMDB），白名单改动仅作备用路径。
   **15:30 补注**：客户端侧已实现 `TmdbClient.Route.PROXY` 备用线路 + 双线路熔断（见 8.35 ②），
   但部署状态以实际为准；Worker 没上线时不要把 PROXY 当成可用兜底去排查 401 / 超时。

---

### 8.35 UI 轻量化 / 全屏体验 / 零配置安全隔离 / CI（2026-11-08 15:30 提交 `c852103` + `3457384`）

> **本节是 11-09 由接手 Agent 补录的**：这批代码提交时只改了 HANDOVER 头部 17 行（版本号 /
> Private / 安全声明），**正文没有对应章节**，CHANGELOG、ROADMAP、`.workbuddy/memory/` 也全部停在
> 10:13。属于文档链路滞后，不是代码缺失。本节按 `git show c852103` 与当前源码逐条核对写成。
> 范围：42 文件 **+6777 / −1366**（Kotlin 64 个、约 21k 行），紧随其后 `3457384` 修 CI 仓库解析。
> 编号说明：**8.34 曾用于 10:09「体验小修包三项勘察」，10:13 用户判定三项现象均不存在后整节删除**，
> 本轮不复用该编号，直接起 8.35。

**① 零配置安全隔离（凭据优先级已变，排查 TMDB 前必读）**
- `TmdbConfig.kt`：`ACCESS_TOKEN` 改为 **用户在「设置 → 影视数据源 → TMDB API 密钥」填的自定义 Key 优先**，
  为空才回落编译期 `BuildConfig.TMDB_TOKEN`（`DEFAULT_TOKEN`）。`isConfigured` 仍排除
  `PLACEHOLDER_TOKEN`；新增 `hasDefaultToken` 与运行时 `tokenInvalid` / `markInvalid()` / `clearInvalid()`。
- `PlaybackSettings.customTmdbKey`（`PlaybackSettings.kt:43`）持久化；`TmdbRepository.onApiKeyChanged()`
  在用户改 / 清空 Key 时清失效标记并**重置两条线路熔断冷却**。
- `TmdbApiKeyConfigDialog` / `TmdbKeyGuideDialog` 只在**用户主动点击**时出现；「未配置 Key」与
  「网络超时」状态解耦，删掉冗余主动弹窗。**别再加自动弹窗**（同 8.4 搜索框不自动聚焦的教训）。
- ⚠️ 09:53「保留原 token、不撤销不轮换」定案 **11-09 10:57 已被零配置默认态覆盖作废**（见 8.36）；
  **排查 401 时要先看设置页是否有一枚自定义 Key 覆盖了编译期默认值**，不要只盯 `local.properties`。
- 仓库 11-08 起改为 **Private**；`local.properties` 仍被 `.gitignore` 忽略，`DEFAULT_SUB_URL` /
  `TMDB_TOKEN` 只在本机编译期注入；README / README_ZH 中英重写，明确「开源代码零预置」。

**② TMDB 网络容灾：DNS 直连接管 + 双线路熔断**
- 新增 `data/tmdb/TmdbDns.kt`（OkHttp `Dns` 实现，内置真实 A 记录绕开 DNS 投毒，注释记的实测直连约 0.7s）；
  `TmdbClient.kt` 按 `Route.DIRECT / PROXY` 选 base，`DIRECT` 挂 `.dns(TmdbDns)`，内置 IP 失败
  `markBuiltinFailed()` 后回落系统 DNS。
- `TmdbRepository.Health` 给两条线路各记 **10 分钟 cooldown**（`healthOf(route)`）；任何一条失败都
  **不抛给 UI**，详情页保持订阅源数据 —— 刮削是增强，不是功能依赖（仓库类注释维持不变）。

**③ 首页 / 分类扩展：`TmdbSectionScreen` 与 discover 分页**
- 新增 `ui/main/TmdbSectionScreen.kt`（712 行）：本周趋势 16:9 横卡、专题合辑、热门人物、
  类型浏览（`GENRE_BROWSE_LIST`）、高分海报墙（麦穗徽章）、筛选菜单、分页 footer、网格 / 人物 tile。
- `TmdbModels.kt` 增 `TmdbRegionFilter`（FOLLOW 跟系统语言 / 设置项）、`TmdbSortOption`、
  `TmdbPageResult<T>`；`TmdbRepository.kt`（+789）接 `/3/discover/movie|tv` 的 `sort_by` 与
  语种 / 原产国参数，`/3/trending/all/week` 作 fallback，`trendingRegionKey` 防重复请求。
- `HomeCache.kt` / `TmdbCache.kt` / `TmdbMatcher.kt` / `TmdbSourceFinder.kt` 同步；新增按片名从
  已缓存刮削条目取 16:9 backdrop 的入口，供观看历史用。
- `NavGlyphIcon.kt` 自绘图标重做（Search / Live / Settings glyph、圆角播放三角）；
  `LocalParallaxEnabled` + `posterParallax3D()` / `hardwareBlurLayer()` 统一 3D 视差与模糊层
  —— **别退回「每张卡片各自开 graphicsLayer」**。

**④ 观看历史 16:9 横图 + 吸附式进度条**（`WatchListScreen.kt` 重写 447 行）
- 统一 16:9 真实剧照 / backdrop，去生硬边框与冗余操作图标；进度条紧贴缩略图底沿；
  `resolveLandscapeThumb(title, explicitBackdrop)` 从缓存补图。
- ⚠️ 与 8.7 的 2:3 海报列表是**两套版式**：横图只属于观看历史，别把 2:3 规则套过来。

**⑤ 横屏直播：挖孔避让 + 节目单药丸**（`MobileVideoPlayer.kt:950`）
- `.displayCutoutPadding()` 只加在横屏沉浸式顶栏，顶栏不压物理边缘 / 摄像头；底栏右侧加
  「节目单」拇指药丸按钮。10.7 横屏控制条定案不变。

**⑥ TVBox 冷启动持久化恢复**（`TvBoxRepository.kt`）
- `initFromCache()` 全程 `Dispatchers.IO`（数千频道 Gson 反序列化不阻塞冷启动 UI），从
  `KEY_CACHED_SITES` 恢复站点；用 `userCleared` + `savedUrl` + `cachedSitesJson` 区分
  「用户主动清空」与「从未配置」，**绝不伪造数据**。
- 新增独立 `_isSubLoading` 订阅链接 Loading：**不要复用 `fetchRealVodData` 的 loading**
  （会让弹窗按钮卡死）；清订阅时 `CategoryRowCache.clear()`。

**⑦ 搜索页 Tonal 轻量化 + 双源**（`SearchScreen.kt` 改 1089 行）
- 无边框极浅灰搜索框、高对比筛选标签（TMDB / TVBox 配置源）；`SearchServiceMode`、
  `ServiceWarningBanner` / `ServiceUnavailableState` 把「没配 Key」与「服务不可用」分开，
  `TmdbSearchResultRows` / `TmdbSearchPosterTile` 承接 TMDB 结果。

**⑧ 构建 / CI / 发布卫生**
- 新增 `.github/workflows/build.yml`：push `main` / PR / 手动触发 → JDK 17 +
  `gradle/actions/setup-gradle@v4` → `assembleRelease --stacktrace` → 上传 release APK artifact。
- `3457384`：`settings.gradle.kts` 里阿里云镜像改为**仅 `System.getenv("CI") == null` 时启用**，
  CI runner 走 `google() / mavenCentral()` 官方源，修掉镜像拖慢 / 缺包。
- `app/proguard-rules.pro` 新增 release 剥离 verbose / debug 日志；新 adaptive launcher icon
  （foreground / background XML + xxhdpi PNG）；`app/build.gradle.kts` 3 行微调。

**状态与不动清单**
- 已提交并推送：`c852103` + `3457384`，`origin/main = HEAD = 3457384`。**15:30 批的真机验收状态
  文档里没有记录**（APK 产物时间 15:16），待用户确认后才勾 ROADMAP / 写验收条。
  > **【2026-11-09 19:53 验收订正 · 以此为准】** 用户明确「现在提交的代码都验收，我都看过了」，
  > 本批（含「清空本机预置 Key」这一设计）**已全部验收通过**，ROADMAP 对应条目已勾 `- [x]`。
  > 上文「待用户确认」与 8.36 / 8.43 里「未验收 / 保持未勾」均为**当时的历史状态记录**，按项目约定
  > 保留原文不改写；后续 Agent 一律以本条订正为准，不要再判成待验收。
- 11-09 10:05 第一阶段**只补文档**（提交 `a8e0dec` 已推送）；10:19 起第二阶段按用户指令改代码并自测，
  见 **8.36**。本节的验收状态待确认结论在 8.36 里已被实测证据补强：这批确实没验收过。
- 不改：详情页 A/B 层级（第四章）、3D 陀螺仪（第五章）、下拉刷新（8.25）、演员页三层结构
  （8.30~8.32）、TMDB 明文不入库（8.26）。

---

### 8.36 预告片接回（2026-11-09 10:19~10:49；**用户已真机验收通过，ROADMAP 已勾**；14:05 收尾订正文案）

用户 10:19 三条指令：①「所有的代码都验收过了吗」②「提交」③「改一下，改完你测试给我结果」。
③ 承接上一轮推荐的预告片接入，**并明确授权 Agent 自测**（覆盖 10:17 前「不自测」的硬规则，
本轮是用户主动发起）。
**10:49 用户收紧范围：「不要改我原来的逻辑，只改预告片」** —— 10:44 版曾顺手改过
`TmdbRepository.request()` 的零配置 / 401 熔断链路，已**逐行还原为 HEAD 原文**。
**10:57 用户纠正凭据定案**：15:30 批改成「**用户未配置 Key 就默认不给数据，需先自行配置**」；
测试时可以**手动在 App 内填写 Key**，而不是把 token 写回 `local.properties`。
据此已把 10:44 恢复进本机忽略文件的那枚原 token **清空撤掉**，`BuildConfig.TMDB_TOKEN`
长度 0、`isConfigured = false`，首页按设计显示配置入口。
**最终 diff 只剩预告片代码，配置层面零预置。以本节 10:57 最终版为准**；
09:53「原 token 硬编码进 APK」定案至此**作废**。

**① 验收状态核查（只读，结论见本节末）**
- 11-07 全天各批、11-08 00:08 分类页（`ecb60c9`）、00:5x 直播/搜索统一（`882463c`）、
  02:45 共 11 批（`0a56d19`）：CHANGELOG / ROADMAP 均有「用户真机验收通过」明确记录。
- `b1f4387` / `ddf9a74` / `a8e0dec` 是纯文档提交，不需要真机验收。
- ⚠️ **11-08 15:30 批（`c852103` + `3457384`）没有任何验收记录**，且本轮实测证实它带回了回归。
- HANDOVER 8.16~8.23 标题仍写「用户自测」而非「验收通过」（旧措辞），但代码已提交且被后续
  批次覆盖，属文档措辞滞后，不是未验收功能。

**② 关于凭据：15:30 把本机预置清空是设计，不是回归**
- `local.properties` 的 `TMDB_TOKEN` 与 `DEFAULT_SUB_URL` 被 15:30「零配置安全隔离」**清空**，
  `BuildConfig.TMDB_TOKEN` 长度 0 → `DEFAULT_TOKEN` 回落占位符 → `isConfigured = false`
  → 首页 / 搜索页显示「未配置 TMDB API 密钥」并给出配置入口，**一条影视数据都不请求**。
- 10:44 我误判成「回归」，按 09:53 旧定案把原 token 写回了本机忽略文件；**10:57 用户明确
  纠正**：这就是 15:30 改过的逻辑 —— **默认不内置 Key、未配置不给数据**，要数据就在
  「设置 → 影视数据源 → TMDB API 密钥」自己填。已把写回的 token 清空撤销。
- 链路：`TmdbConfig.ACCESS_TOKEN` = 设置页 `PlaybackSettings.customTmdbKey`（非空优先）
  → 否则 `DEFAULT_TOKEN`；`isConfigured` 排除占位符。用户填 Key 后为 true，
  `request()` 照常放行，预告片 `/videos` 与其它 TMDB 功能一起恢复，**无需改任何代码**。
- `TmdbRepository.request()` 原有的 `!isConfigured` 拦截与 401 立即 `markInvalid()` 熔断属于
  **15:30 批的既有逻辑**。10:44 版曾短暂改为「零配置放行 + 401 补试 Worker」，
  **10:49 已按用户要求全部撤销，逐行还原**，最终与 `a8e0dec` 完全一致。
- 只读复核：历史 `b93037a` 里那枚原 token（239 字符）**仍然有效**（`/3/movie/550` HTTP 200）。

**③ 最终改动范围（只改预告片）**
- **A 本机凭据**：`local.properties` 的 `TMDB_TOKEN` **最终保持为空**（10:57 撤销 10:44 的恢复），
  `DEFAULT_SUB_URL` 也保持空；`BuildConfig.TMDB_TOKEN` 编译产物长度 **0**。
  **零配置是默认态**：不预置任何 Key，用户自行在 App 内填写；Agent 测试也只手动填 App，
  **不得把 token 写回源码 / `local.properties` / 任何提交**。`TmdbConfig.kt` 头部仍留着 09:53
  旧口径的注释（「本地自用构建把真实 token 填进 local.properties 硬编进 APK」），仅注释、
  不影响行为，按「只改预告片」原则未动，等用户决定是否更正。
- **B 逻辑**：`request()` **零改动**；零配置拦截、401 熔断、熔断注释、路线顺序、公共
  `PosterImage`、播放器、A/B 层级、3D 陀螺仪、下拉刷新、`worker.js` 一律不动。
- **C 预告片**（`TmdbModels.kt` / `TmdbRepository.kt` / `MovieDetailScreen.kt`）：
  - `TmdbVideo` / `TmdbVideoResponse` / `TmdbVideoDto`；`videos(type, id)` 走
    `/3/{type}/{id}/videos`，**刻意不带 `language`** —— 实测 `language=zh-CN` 返回
    `results=[]`，不带参数才有完整列表；只留 YouTube 且 key 为 11 位，官方 / Trailer 优先，
    最多 8 条，6h 进程缓存（空结果也缓存），失败返回空、UI 整块隐藏。
  - 详情页复用 **B 层预留的 `order = 5` 空槽**（分类与剧照之间），`EntranceGroupCount = 8`
    与整条入场时间轴都不动；`TrailerRow` 220dp 16:9 横滑，封面走 Worker 的
    `/yt/thumb/{key}?t=...`（`img.youtube.com` 国内不可达），关 ripple、缺图走 `PosterImage`
    骨架。点击：YouTube App → 浏览器 → 明确 Toast，不留「点了没反应」。
  - `worker.js` **未改**：白名单早已含 `videos`，缩略图转发路由也是现成的。
- 不动：详情页 A/B 层级、3D 陀螺仪、下拉刷新、播放器逻辑、公共 `PosterImage`
  （实测 Worker 缩略图即使被 `toLoadableImageUrl()` 降级成 http 仍返回 200 JPEG）。

**④ 自测结果（用户授权，真机 `3B1F67EA9BBUHK76`）**

> 说明：下表是 10:44 版（含短暂存在的 B 链路改动）跑出的。10:49 还原 B 后按门禁
> **只重新 `assembleDebug` + `adb install -r`，未再次自测**；本机 token 有效时原 `request()`
> 走的就是 `DIRECT(token) -> 200`，预告片 `/videos` 路径不变，结论仍适用。

| 检查 | 结果 |
| :--- | :--- |
| 编译 | `assembleDebug` **BUILD SUCCESSFUL**（首次 4m26s；恢复凭据后增量 10s），仅 2 个既有 warning |
| 装机 | `adb install -r` **Success** |
| 首屏 | 由「未配置 TMDB API 密钥」空状态恢复为「正在热映 / 捕风追影 / 八仙！」；logcat 全 `DIRECT(token) ... -> 200` |
| videos 接口 | `/3/movie/1419406/videos -> 200 5456B` |
| 区块 | 《捕风追影》详情页出现「预告片 · 8 段」，Official Trailer / UK Trailer 两卡，位置在分类与剧照之间 |
| 封面 | 真实 YouTube 缩略图（320×180 JPEG）+ 居中播放三角；剧照 23 张 / 相关作品均正常 |
| 点击 | 唤起 `com.google.android.youtube/...InternalMainActivity`，`MediaFrame 25fps 1280×720` → **真能播**；返回键正常回 App |
| 稳定性 | 无 `FATAL EXCEPTION`，无 401 / `token rejected` |

**⑤ 状态与已知限制**
- **10:49 范围收紧 + 10:57 凭据定案**：`request()` 全量还原、本机预置 Key 清空；
  最终仅 **3 个 Kotlin 文件的预告片代码**，`local.properties` 回到 15:30 的空值默认态。
  10:57 重新 `assembleDebug`（BUILD SUCCESSFUL 31s）+ `adb install -r` Success，
  `BuildConfig.TMDB_TOKEN` 复核长度 0。**未 commit / 未 push / ROADMAP 未勾**，等用户验收；
  文档提交 `a8e0dec` 已 push，`origin/main = HEAD = a8e0dec`。
- **验收入口**：装好后首次进入是「未配置 TMDB API 密钥」空状态（符合设计）；
  在「设置 → 影视数据源 → TMDB API 密钥」填入自己的 Key 后，首页 / 详情 / 预告片才出数据。
- 预告片播放依赖 YouTube 可达：本机这台真机可达且实测出画面；换到不可达网络时会走浏览器 /
  Toast 提示，不会静默失败。Worker 缩略图接口本机首次 curl 曾间歇失败、复测 200，
  偶发失败时由 `PosterImage` 骨架顶上。
- 15:30 批的验收状态：**未验收**；其「清空本机预置 Key」经 10:57 用户确认**是设计而非回归**，
  已恢复该默认态；**链路逻辑按要求未改**，仍需用户真机确认。
  > **【19:53 订正】** 该「未验收」状态已解除：用户确认当前已提交代码全部验收通过，ROADMAP 已勾。

---

### 8.37 修复首页 Banner 滑动时右下半部高斯模糊撕裂闪烁（2026-11-09 11:15）

- **问题现象**：用户录屏反馈，首页 Banner 在左右滑动海报时，右边下半部存在明显的矩形色块闪烁和残影撕裂。
- **逐帧分析**：
  1. 通过 Swift AVFoundation 逐帧截取视频画面，发现闪烁发生在手指从左往右滑动（从《嫁金钗》滑向下一张）时，约第 25~28 帧与第 36 帧；
  2. 上半部分清晰海报在 `HorizontalPager` 内平滑平移；
  3. 下半部分高斯模糊渐变延展层原先由外层的独立 Composable `HeroBlurBackdrop` 渲染，该组件独立遍历 `(current - 1)..(current + 1)` 且通过 `graphicsLayer { translationX = ... }` 手动计算位移；
  4. 根因在于：
     - 外层 `HeroBlurBackdrop` 独立于 Pager，右侧相邻项由于 Z 轴顺序叠在当前项上方；
     - `HeroBlurImage` 的 `RenderEffect.createBlurEffect(68dp)` 半径极大且**未加 `clipToBounds()`**，模糊外溢超过 200px 侵入当前视口；
     - 原逻辑中 `alpha = if (abs(pageOffset) >= 0.999f) 0f else 1f` 的硬切阈值，在 Pager 跨越 0.5 换页瞬时导致右侧相邻卡片的高斯模糊层产生瞬时突现/突灭，在视觉上表现为右下角强烈的抽搐闪烁。
- **修复方案**：
  - **同层原子渲染**：将模糊延展层（`DstIn` 渐变遮罩 + `RenderEffect.createBlurEffect`）直接内嵌到 `HeroPosterPager` 的每一个 `page` Item 内部，与清晰海报置于同一 `Box` 容器中。
  - **原生边界裁剪**：外层容器统一添加 `.clipToBounds()`，随 Compose Pager 原生引擎原子平移，根绝多组件手动位移的时间差与跨组件层级叠压。
  - `HeroBlurBackdrop` 标记为 `@Deprecated` 占位，保持向后兼容（2026-11-28 架构治理 B16 确认已无调用方，占位函数已删除）。
- **涉及文件**：
  - `app/src/main/java/com/damon/mobilebox/ui/components/HeroCarousel.kt`
  - `app/src/main/java/com/damon/mobilebox/ui/main/TmdbHomeContent.kt`
- **构建与部署**：
  - `./gradlew assembleDebug` 编译通过（BUILD SUCCESSFUL in 1m 43s）。
  - `adb install -r app-debug.apk` 成功安装到真机设备 `3B1F67EA9BBUHK76`。
  - 遵循用户「**部署完 debug 应用后不要自己测试**」的铁律，未执行任何 adb 模拟触摸/滑动，等待用户真机自测体验。

---

### 8.38 播放器 P0 全屏控制面板六项（2026-11-09 12:2x，用户验收通过）

> **依据**：用户明确「不要按我们的交接文档来看，要去参考市面上主流 TVBox 播放器」。对照 TVBox OS / takagen99/Box / Fongmi / OK影视 / 影视仓的全屏交互，按调研结论的 **P0 顺序**落地；**不是**第十二章 ROADMAP 待办。用户本轮明确授权「在手机上做好测试，测试考虑到功能可用性、稳定性、UI 布局合理」，故本轮执行 Agent 真机自测（覆盖默认「不自测」门禁）。

- **P0-1 全屏内选集 / 线路浮层**：新增 `ui/player/PlayerMenuPanel.kt`，右侧抽屉横屏 340dp / 竖屏 300dp，全不透明 `Color(0xFF12141A)`；四个 Tab 互通（选集 / 线路 / 倍速 / 比例），任何入口打开都能切到其它面板。选集用 `GridCells.Adaptive(52.dp)` 自适应网格，综艺《你好，星期六》522 集实测滚动不卡；线路列表读详情页真实跨站 routes（电影实测 7 条），选中项主色高亮。
- **P0-2 倍速面板**：`PlayerSpeeds` 七档 0.5 / 0.75 / 1.0 / 1.25 / 1.5 / 2.0 / 3.0x → `ExoPlayer.setPlaybackSpeed()`；换集换源沿用同一个 ExoPlayer 实例，倍速自动保留。
- **P0-3 画面比例 6 档**：`PlayerAspectModes`「默认适应 / 拉伸铺满 / 裁剪铺满 / 4:3 / 16:9 / 1:1」。前 3 档接 `PlayerView.resizeMode`（FIT / FILL / ZOOM），后 3 档用 `BoxWithConstraints` 给渲染视图套指定宽高比约束框，四周黑边。真机 4:3 与拉伸铺满均验证无花屏。
- **P0-4 锁屏防误触**：`isLocked` 时 tap / 双击 / 亮度 / 音量 / 横滑 seek 全部屏蔽，画面只留左上角「点击解锁」；解锁后控制条、1.5x 倍速与 4:3 比例完整恢复。
- **P0-5 上下集 + 自动连播**：面板「播放下一集」与底栏「下一集」都走同一套 `startPlayback`；`Player.STATE_ENDED` + 自动连播开关 → 自动跳下一集（真机标题 20220319 → 20220416）。
- **P0-6 半屏控制栏精简**：竖屏中央只留播放键，底栏「选集 / 倍速 / 全屏」；横屏摊开上一集 / 下一集 / 线路 / 比例 / 选集 / 倍速 / 全屏，实测无重叠、无边缘裁切。
- **接线**：`MobileVideoPlayer.kt` 新增 6 个**全带默认值**参数（episodeOptions / routeOptions / currentEpisodeId / currentRouteIndex / onSelectEpisode / onSelectRoute），直播页、横屏独立播放页、`PlayerDetailScreen` 三条既有调用链零改动；`MovieDetailScreen.kt` 传真实 `currentRoute.episodes` / `mergedData.routes`，选集与上下集复用 `startPlayback`，选线路复用播放源 chip 的「归到新线路第 1 集 + 播放中立刻换流」逻辑，**换源自动接力链路未动**。
- **真机自测结论**：电影《捕风追影》+ 综艺《你好，星期六》两条路径，横竖屏切换、四类面板、锁屏解锁、换源自动接力（FEIFAN → FFM3U8）、上下集、播完自动连播、4:3 / 拉伸铺满、1.25x / 1.5x 倍速全部通过；3 次 `assembleDebug` BUILD SUCCESSFUL + `adb install -r` Success，logcat 无 FATAL / ANR / 进程死亡。
- **自测发现并修掉的 3 个问题**：
  1. 面板打开时底栏按钮从半透明面板底部透出 → 面板打开时整条控制条收起 + 面板背景改全不透明；
  2. 倍速 / 比例选完不自动收起 → 改为选完即收；
  3. 多集影片里「自动连播 / 播放下一集」区块挤占倍速面板只剩 3 档可见 → 收敛为**只在选集面板**显示。
- **测试手法**：播放器 Compose 层不进 `uiautomator` 无障碍树（视频持续重绘），dump 抓不到控制条；改用 `screencap` 原图（竖屏 1216×2640 / 横屏 2640×1216，与屏幕 1:1）+ Python PIL 像素定位按钮、中央蓝色圆 (71,95,139) 判定控制条显隐，tap 后截图闭环验证，未盲发坐标。
- **明确不做**：DLNA 投屏、离线缓存、分享、解码内核切换、弹幕 —— 历史上都是「拨了没反应」的假入口，用户要求删除，本轮不重新引入。
- **遗留**：P1（长按倍速 / 双击快进退 / 顶部网速与分辨率 / 音轨字幕 / 跳过片头片尾 / 直播 EPG）在用户「验收通过，继续 p1」后另起一轮。

---

### 8.39 TMDB 海报 CDN 国内直连与 Coil DNS 注入（2026-11-09 12:45，用户真机验收通过）

- **问题背景**：用户反馈「本地使用没问题，但发给朋友后，朋友手机在普通 5G 网络下首页海报与大图全部无法显示（全白骨架屏），仅文字剧集正常」。
- **根因剖析**：
  1. `TmdbDns` 原先仅对 `api.themoviedb.org` 硬编码了 AWS A 记录 IP，因此文本 JSON 正常连通；
  2. 海报域名 `image.tmdb.org` 此前走系统默认 DNS，在国内各大运营商（尤其是移动蜂窝 5G）遭遇严重 DNS 污染及境外 CDN 阻断；
  3. `ImageUrlCompat.kt` 曾将所有以 `https://` 开头的图片无差别降级为明文 `http://`，导致 TMDB 官方 CDN 图片在 80 端口被移动安全网关丢弃拦截；
  4. Coil 使用系统默认单例，未注入自定义 DNS 解析器。
- **改动落实**：
  - **14 个真实 Anycast 节点接入**：通过全球多 DoH（阿里 DNS / 腾讯 DNSPod / Cloudflare）实测提取 14 个经实际 TLS 握手返回 `HTTP/1.1 200 OK`（延时 730~850ms）的优质 BunnyCDN Anycast 节点（覆盖 143.244.49.x, 143.244.50.x, 169.150.249.x），配置在 `TmdbDns.IMAGE_BUILTIN` 中；
  - **Happy Eyeballs 毫秒级故障转移**：当请求 `image.tmdb.org` 时，按优选列表返回多 IP，OkHttp 天然支持多节点轮询与容灾重试；
  - **全局接管 Coil 引擎**：`MobileBoxApp` 接入 `ImageLoaderFactory`，重写 `newImageLoader()`，注入带有 `TmdbDns` 的 `OkHttpClient`，并开启 128MB 磁盘缓存与 25% 内存缓存；
  - **协议保护**：`ImageUrlCompat.kt` 排除 `image.tmdb.org`，保证海报严格使用原生 HTTPS 访问。

---

### 8.40 详情播放页快速选集（集数 > 4）与全量自适应网格弹窗（2026-11-09 12:55，用户真机验收通过）

- **需求背景**：百集以上的超长剧集（如国漫年番《凡人修仙传》等）在播放器下方单行横向滑动选集极为繁琐，用户要求在播放页旁边添加快速选集按钮，点击弹出全量集数供选择播放。
- **实现细节**：
  - **条件触发与入口**：当有效集数 `currentRoute.episodes.size > 4` 时，在播放器正下方「选集」标题栏右侧（追剧书签左侧）展示 `QuickEpisodeButton` 药丸按钮（带网格图标与精致描边）；浏览态同步提供选集统计与快速入口；
  - **全量网格弹窗 (`QuickEpisodeDialog`)**：基于 `StandardDialogSurface`，采用 4~5 列自适应网格卡片展示所有集数，当前播放中的集数以主题色高亮突出；
  - **自动聚焦滚动**：弹窗打开时通过 `gridState.scrollToItem` 自动平滑定位至当前播放集；
  - **超长剧集分段定位**：当集数大于 30 集时，顶部自动生成 `1-30`、`31-60`... 分段区间 Chips，点击平滑滚动直达；
  - **即选即播**：点击任意集后弹窗立即关闭，播放器原地无缝切换起播对应集。

### 8.41 播放器 P1 六项（2026-11-09 13:30 Agent 真机自测，**13:56 用户验收通过**）

> 依据用户「参考市面主流 TVBox 播放器，不要按交接文档待办」的口径排期，P0 见 8.38。
> 本轮用户明确授权「在手机上做好测试，考虑功能可用性、稳定性、UI 布局合理」，故由 Agent 完成真机自测。

- **改动文件**
  - 新增 `ui/player/PlayerAdvancedSettings.kt`：`player_advanced_prefs` 独立 SharedPreferences，四项标量（跳过片头 / 跳过片尾秒数、长按倍速、双击快进退秒数），不碰 `watch_prefs` / `search_prefs`。
  - `ui/player/PlayerMenuPanel.kt`：面板扩为 6 个 Tab（选集 / 线路 / 倍速 / 比例 / 轨道 / 设置），新增音轨字幕面板与播放设置面板（可滚动，四组档位全部可达）。
  - `ui/player/MobileVideoPlayer.kt`：六项能力全部接在既有播放器上，直播 / 横屏独立页 / `PlayerDetailScreen` 三条调用链用带默认值参数，零改动。
  - `data/tvbox/EpgPrograms.kt`：补 `formatList` 供频道抽屉每行显示「正在播 / 稍后」。
- **六项落地与真机结论**（真机 `3B1F67EA9BBUHK76`，点播用《你好，星期六》522 集、直播用 CCTV-1）
  1. **双击左右分区快退 / 快进**：横屏点播左右各 35% 双击 ±10s，中间 30% 保留双击暂停；竖屏与直播维持原行为。真机右区 01:39→01:50、左区 09:07→08:58，HUD 同步显示目标时间。
  2. **长按临时倍速**：横屏点播长按 2.0x（可设 2.0 / 2.5 / 3.0x），松手恢复常态倍速。HUD「长按倍速 2.0x · 松手恢复」出现/消失均验证。
  3. **顶部状态行**：横屏标题下显示系统时间 / 电量 / 真实视频分辨率 / 实时网速。点播 `15:08 · 100% · 1920×1080 · 1.2→5.0 MB/s`，直播 `13:21 · 100% · 1280×720 · 545 B/s`，数值真实刷新。
  4. **音轨与字幕真切换**：走 `TrackSelectionParameters.setOverrideForType`，列表来自 `currentTracks`，无轨道明确写「列表为空说明片源未内嵌该轨道，客户端不生成假选项」，不造假选项。
  5. **跳过片头 / 片尾**：独立于播放器的四个档位（不启用 / 30 / 60 / 90 / 120 / 180s），片头按钮真 `seekTo`，片尾按钮真换下一集。真机 90s 片头跳到 01:30；180s 片尾从 `20220312` 换到 `20220319` 且 00:00 起播；设置重启后保留。
  6. **直播 EPG 节目单**：横屏左侧抽屉接现成的 `EpgGlobalSource`（XMLTV 流式解析 + 按天缓存），新增「频道列表 / 节目单」两个 Tab；节目单显示当前频道全天时间轴，正在播那档高亮并标「正在播」，打不开数据时明确写「源站未提供 EPG 数据」。真机首屏即定位到 `13:07–13:54 小城良方(14)`，与直播页「当前节目 / 稍后」一致。
- **自测发现并修掉的问题**
  1. 长按倍速最初挂了额外 `pointerInput` 观察器 → **吞掉整条 `onTap` / 控制条按钮点击链**；改 `onPress + tryAwaitRelease()` 仍吞点击。最终定案：**走 Compose 标准 `onLongPress`**，恢复交给 `onTap` / `onDoubleTap` / `onDrag*` 任一后续手势 + 15s 兜底，点击链完全恢复。❌ 不要再挂观察器或用 `onPress`。
  2. `setOverrideForType` 会再次触发 `onTracksChanged`，回调里重置 `selectedTextTrack = 0` 导致刚选的字幕立刻跳回「关闭字幕」→ **删掉回调里的重置**，换源越界由 `applyAudioTrack` / `applyTextTrack` 的 `getOrNull` 兜住。关闭面板重开高亮保持已验证。
  3. 节目单列表从 00:00 开始且不自动定位，13:21 需手滚上百档 → `rememberLazyListState` + `LaunchedEffect(slots) scrollToItem(当前档)`；`nowMillis` 用 `produceState` 每 30s 刷新，跨整点高亮自动跟随。
  4. 抽屉 `Color(0xF210141D)` 留 5% 透明度，密集文字下直播亮画面会透进来 → 改全不透明 `Color(0xFF10141D)`。
  5. 设置面板提示文案过长被裁 → 精简为「列表为空说明片源未内嵌该轨道，客户端不生成假选项」。
- **稳定性**：多次 `assembleDebug` BUILD SUCCESSFUL + `adb install -r` Success；logcat 全程无 FATAL / ANR / 进程死亡；横竖屏反复切换、换源、换集、设置面板滚动、EPG 加载均无卡顿黑屏。
- **✅ Git 状态（门禁已关闭）**：P1 主体代码在开发期间被另一条流程的提交 `8041385`（TMDB CDN 直连 + 播放页快速选集，已推送）**顺带一并提交入库**，当时尚未走 P1 验收门禁；剩余 2 个文件的 5 处真机修复（`MobileVideoPlayer.kt` 轨道选中态不重置 / EPG 自动定位与定时刷新 / 抽屉不透明，`PlayerMenuPanel.kt` 提示文案）连同 8.42 两条订正，在 **2026-11-09 13:56 用户「验收通过提交」后随本次提交一并入库并推送**；ROADMAP 已勾、CHANGELOG 已补。本条保留 Git 的特殊来路说明，避免后续 Agent 误判「P1 只有两个文件」。

### 8.42 PiP 菜单残留与跳过片头片尾自定义时间（2026-11-09 13:52 真机自测，**13:56 用户验收通过**）

> 用户 13:34 两条反馈：①「菜单弹出来的时候用户退出，进入画中画的时候，页面会显示菜单内容，并不是视频画面」；
> ②「跳过视频片头片尾功能，没有用户自定义时间，可以加上当前时间选项」。

- **① PiP 只留视频（根因）**：`PipController.kt` 的架构注释早已写明「进 PiP 时隐藏控制条与选集面板」，但 `MobileVideoPlayer.kt` 的 `LaunchedEffect(PipController.isInPip)` 只收了 `areControlsVisible` 与 `isChannelDrawerOpen`，**漏了 `playerMenu`**；菜单层本身也没有 PiP 门控。菜单开着按 Home 时，小窗里留下的就是右侧面板。
  - 修法（统一门控，不碰播放器换源 / 手势链路）：`LaunchedEffect` 里补 `playerMenu = PlayerMenu.None`；控制条、右侧面板、锁屏解锁按钮、换台抽屉、自动切线路提示五处显示条件都加 `!PipController.isInPip`；右侧面板再叠一层 `Modifier.graphicsLayer { alpha = if (PipController.isInPip) 0f else 1f }` —— 因为 `AnimatedVisibility` 的 ~300ms 退出动画正好覆盖窗口缩小过程，只靠 `visible=false` 仍会把菜单留在小窗上（**这点别退回**）。
  - 真机：菜单开着按 Home → 桌面右下角 PiP 小窗显示**视频画面**，无菜单残留；返回全屏菜单已关闭、锁态保留。
- **② 跳过片头 / 片尾「当前时间」自定义**：原 `PlayerAdvancedOptions.skipSeconds` 只有 `0/30/60/90/120/180` 六档。现在 `PlayerMenuPanel` 接收 `currentPositionMs` / `durationMs`（只在设置面板打开时传实时进度，其它面板不跟着每秒重组），两组各加一枚独立按钮：
  - 片头按钮显示 `当前 mm:ss`，点击把**此刻进度**写入 `introSkipSec`；
  - 片尾按钮显示 `距尾 mm:ss`，点击把 `duration - currentPosition` 写入 `outroSkipSec`；
  - 值不在固定档位里时算「自定义」，所有预设 chip 取消高亮，按钮变 `自定义 Ns` 并高亮；值仍走 `player_advanced_prefs` 持久化，点「不启用」可取消。
  - **UI 定案**：这枚按钮**必须单独占一行**。最初放在 `LazyRow` 末尾，六个固定档位已把 340dp 面板宽度占满，第 7 枚被挤出首屏要横滑才看得到（真机实测发现），已改为档位行下方独立按钮 +「点击设为跳过点」说明小字。
  - 真机：点「当前 00:13」→ 按点击瞬间进度变「自定义 55s」且 90s 取消高亮；片尾「距尾 01:25:13」→「自定义 5077s」且 180s 取消高亮；自定义值确实驱动「跳过片头 / 片尾」按钮出现，点片尾按钮真的换集起播。
  - **测试值已清理**：验证时在片头位置点了片尾的「当前时间」，写入过 `55s / 5077s` 极端值，已删除 `shared_prefs/player_advanced_prefs.xml` 并冷启，恢复默认 `0 / 0 / 2.0x / 10s`。
- **编译中间错误（留档）**：`SettingsChipRow` 新增参数一度放在 `onSelect` 之后，导致 4 处 trailing lambda 被绑到 `onPickCurrent` 上（`No value passed for parameter 'onSelect'`）。**`onSelect` 必须保持为签名最后一个参数**，新参数放它前面并用命名参数传。
- **改动文件**：`MobileVideoPlayer.kt`、`PlayerMenuPanel.kt`（连同 8.41 未提交的修复一起）。`assembleDebug` BUILD SUCCESSFUL + `adb install -r` Success，logcat 无 FATAL / ANR。**13:56 用户验收通过**：三个文件（`HANDOVER.md` + 两个 kt）随本次提交入库并推送，ROADMAP 已勾、CHANGELOG 已补。

### 8.43 全量收尾：文档口径对齐 + 不可达死链清理（2026-11-09 14:05，用户选择「先全量收尾再开 P2」）

> 用户 14:05 指令「所有的代码都要收，开 p2」，在三选一里选了 **「先全量收尾再开 P2」**：先把文档口径、死代码、遗留项收编成一个干净提交，再重新排期 P2。**P2 在本条当时未开工**（该表述仅对 14:05 有效）；15:30 用户已拍板 A 档开工，进度见 **8.44**。弹幕数据源定为第三方弹幕 API，真机自测授权沿用上一轮。

- **① 文档口径对齐（不是重新验收）**：8.36 标题与第十二章已知问题 3 仍写预告片「待用户验收」，而 ROADMAP「补充迭代【预告片接回】」早已标 `- [x] 用户真机验收通过`。以 ROADMAP 为准，把 HANDOVER 两处统一订正为「用户已验收、ROADMAP 已勾」；CHANGELOG 13:56 节里那条「文档口径待核」同步改为已修。**没有改动任何预告片代码，也没有把未验收的东西勾成已验收。**
- **② 死链判定（关键，别把文件加回来）**：
  1. `AnimatedMainScreen.selectedMovieDetail` 全项目**只有 `= null` 赋值**，没有任何非 null 写入 → `selectedMovieDetail != null` 分支恒假；
  2. `currentPlayingEpisode` 只在这个恒假分支里被赋值 → `currentPlayingEpisode != null` 分支同样恒假；
  3. 因此 `PlayerDetailScreen` 的**唯一调用点不可达**；`PlayerDetailScreen.kt` 导出的 `PlayerDetailScreen` / `PlayerActionButton` 两个 composable 也只在该文件内部与死分支被引用；
  4. `AppNavigation` 两处 `MovieDetailScreen(...)` **都不传 `onPlayEpisode`**（默认 `{}`），所以详情页里 6 处 `onPlayEpisode(ep)` 全是 no-op。
- **③ 清理清单**
  - `git rm ui/player/PlayerDetailScreen.kt`（19KB，连同 `PlayerActionButton` 一起移除）。
  - `AnimatedMainScreen.kt`：删 `selectedMovieDetail` / `currentPlayingEpisode` 两个 state、`when` 里两个死分支、3 个无用 import（`PlayerDetailScreen` / `VideoEpisode` / `MovieDetailScreen`）；保留 `onNavigateToDetail` 与两个 shared-transition 参数（搜索页与分类页仍在用）。
  - `MovieDetailScreen.kt`：删 `onPlayEpisode` 参数与 6 处调用，订正第 5 条播放层注释。**只删 no-op，不动 A/B 层级、原地播放、共享转场、选集与自动接力。**
  - `MobileVideoPlayer.kt`：顶部注释「三条调用链」订正为「直播页 / 横屏全屏两条」。
- **④ 明确没动**：`PlayerModels.kt` 的 `VideoDetailData` / `VideoEpisode` / `VideoRoute` / `shortSiteName()` / `displayName()` 是核心数据模型（`TvBoxParser` / `TvBoxRepository` / `WatchStore` / `MovieDetailScreen` 都在用）；`VideoDetailData.createFromMovie()` 是详情页「查无任何数据」时的兜底 mock，属既有行为，按「不要改原来的逻辑」保留。
- **⑤ 历史章节口径统一声明**：一~十二章里「直播 / 横屏仍用 `PlayerDetailScreen` 全屏层」「三条调用链零改动」「遗留播放页只接了收藏」等描述，**均以本条为准作废旧结论** —— 实际直播 / 横屏 / 点播共用同一个 `MobileVideoPlayer`，独立播放页壳从未被活路径调用。历史章节原文保留不改，避免抹掉当时的排障记录。
- **⑥ 编译**：`assembleDebug` **BUILD SUCCESSFUL in 40s**，仅有既有的 2 条 unused parameter、4 条 AutoMirrored deprecation、2 条 Elvis / safe-call 警告，**无新增错误**。装机与真机结论见 CHANGELOG 14:05 条。
- **⑦ 仍未收编 / 不能擅自收编**（14:05 当时状态）：ROADMAP「补充迭代【UI 轻量化 / 全屏体验 / 零配置安全隔离 / CI】」是 `- [ ] 未勾` 且注明「11-09 10:44 实测未验收且带回凭据回归」，**用户本轮没有说这批验收通过，保持未勾**；`docs/REFACTOR_ROADMAP.md` 里 Step 3.1 / 3.3 后半 / 3.4 / 4.x 等空项属未来排期，不是待收编遗留。
  > **【2026-11-09 19:53 订正】** 用户已确认当前提交代码全部验收通过，该批 ROADMAP 已勾 `- [x]`；
  > 「带回凭据回归」早在 10:57 就由用户定性为设计（见 8.36）。本条原文保留作历史记录，不代表现状。

---

### 8.44 P2 批次1：播放截图 + 直播时移回看（2026-11-09 19:39 提交入库 · **19:41 用户验证通过**）

> 用户 15:30 拍板 **A 档**（P2 六项全做，正式解禁 DLNA 投屏与双核解码，弹幕走第三方 API，沿用真机自测授权）。本批只做**批次1**，按用户 19:34 指令「把你的改动提交做好交接，和工作日志记录」提交 `20b7654`；19:41 用户回「时移按钮的点击命中与置灰降级……我验证了，通过」，**批次1 正式验收通过**。**批次2（弹幕 / 应用内悬浮窗）与批次3（DLNA / 双核）一行代码都没写。**

- **① 分支事故与恢复（务必知悉）**：15:16 工作区被另一条流程切到 `feat/emil-ui-motion`，本批代码被 `git stash` 收走。该流程已把 4 个动效文件（`CupertinoSwitch.kt` / `StandardDialog.kt` / `StandardPosterCard.kt` / `MovieDetailScreen.kt`）提交为 `d1189e1`「全局 UI 与交互动效升级」并 push，`main` 与 `feat/emil-ui-motion` 现在同指 `d1189e1`。19:34 `git stash pop` 时 `MobileVideoPlayer.kt` 出现**单处冲突**：上游把 `PlayerControlChip` 的 KDoc 改成「遵循 Emil Kowalski 按压反馈与等宽数字」并在其内部加了 `graphicsLayer` 按压缩放 + `tnum` 等宽数字，本批在同一位置插入了 `LiveTimeshiftRow`。已合并为「`LiveTimeshiftRow` 在前、`PlayerControlChip` 在后并沿用上游新 KDoc」，`findActivity` 的 KDoc 一并补回。
- **② 截图实现（`ui/player/VideoFrameCapture.kt`，新增 110 行）**
  - `PixelCopy` 直接抓 `PlayerView.videoSurfaceView` 的 `Surface`，**刻意不改 `surface_type`**：换 TEXTURE_VIEW 会动到已验收的画面比例 / 解码性能 / HDR 链路，代价远大于收益。
  - 存 `MediaStore` 的 `Pictures/MobileBox`，`MobileBox_yyyyMMdd_HHmmss.jpg`，JPEG 92；API 29+ 走 `IS_PENDING` 事务（失败回滚删除），API 24~28 回退 `insertImage`。
  - 拿不到 `SurfaceView` / Surface 无效 / 首帧未出时**明确 Toast 说明原因**，不静默失败。
  - 入口在设置面板底部新增「播放工具 → 保存当前画面」（带说明文字）；`PlayerMenuPanel` 与 `AdvancedSettingsPanel` 各加一个默认 `{}` 的 `onCaptureFrame` 参数，其余调用链零改动。
- **③ 时移回看实现**
  - 横屏直播控制条上方新增 `LiveTimeshiftRow`：`时移回看 · 落后直播 mm:ss` + `-10s / -30s / -60s` + `回到直播`。
  - 数据源是 `exoPlayer.currentLiveOffset`（距直播边缘毫秒）与 `isCurrentMediaItemSeekable`，每 500ms 的进度轮询里同步，`C.TIME_UNSET / <0` 一律归 0。
  - **关键坑：`isCurrentMediaItemSeekable` 对 IPTV HLS 会假阳性** —— 实测这个 CCTV-1 源声明可 seek 但没有 DVR 缓冲，`seekTo` 后立刻弹回直播边缘。因此 `performLiveShift` 在 seek 后 1200ms 复测 `currentLiveOffset`，若没退回去（`offset < sec * 500`）就置 `liveTimeshiftRejected`、把整行置灰并 Toast「当前直播源没有回看缓冲（DVR），无法时移」，**不留「点了没反应」的假入口**。换台 / 首帧重出时复位再判。
- **④ 验证状态（19:41 用户验证通过，批次1 全绿）**
  - **已验**：截图链路真机通过 —— 点「保存当前画面」后相册生成 `MobileBox_20261109_150406.jpg`，**2640×1101 纯视频帧，无控制条 / HUD / 状态栏**。
  - **已验**：时移行在横屏直播下正确渲染，与「正在直播 · CCTV-1」是上下两行、无重叠、无裁切。
  - **已验（用户 19:41）**：时移按钮的点击命中与置灰降级。此前 Agent 侧因横屏控制条 4 秒自动收起 + 15:16 切分支撤回代码而没跑通，用户手动验证通过。复验方法留档：`uiautomator dump` 拿真实坐标（`-10s` ≈ `(1987,970)`、`节目单` ≈ `(2317,1102)`）后 1 秒内点击；对无 DVR 源应看到整行置灰 + Toast「当前直播源没有回看缓冲（DVR），无法时移」。
- **⑤ 编译与装机**：`assembleDebug` **BUILD SUCCESSFUL in 26s**，只剩 2 条既有警告（`1223` Elvis、`2093` safe call），**无新增警告 / 错误**；`adb install -r` **Success**（`3B1F67EA9BBUHK76`）。按门禁交付时不再逐项自测。
- **⑥ 明确没动**：详情页 A/B 层级与命中判定、原地播放、共享转场、PiP 门控、EPG 抽屉与自动定位、跳过片头片尾与 `player_advanced_prefs`、手势链（`onDoubleTap` / `onLongPress` / 亮度音量横滑）、3D 陀螺仪、下拉刷新、TMDB 零配置凭据链路。`PlayerControlChip` 只沿用上游动效，未回退。
- **⑦ 批次2 / 3 未开工**：弹幕（第三方 API，需先定接口与匹配策略）、应用内悬浮窗（要把播放实例上提到 Activity 级，会碰已验收播放器架构）、DLNA 投屏（SSDP + SOAP）、双核解码（IJK/MPV so + Player 抽象层，包体积与 so 兼容风险最高）。

---

## 九、构建、部署与调试

```bash
# 编译（JDK 17）
export JAVA_HOME=/Users/damon/.tools/jdk-17.0.21+9/Contents/Home
cd /Users/damon/Documents/MobileBox && ./gradlew assembleDebug

# 装机 + 冷启
/Users/damon/platform-tools/adb -s 3B1F67EA9BBUHK76 install -r \
  /Users/damon/Documents/MobileBox/app/build/outputs/apk/debug/app-debug.apk
/Users/damon/platform-tools/adb -s 3B1F67EA9BBUHK76 shell am force-stop com.damon.mobilebox
/Users/damon/platform-tools/adb -s 3B1F67EA9BBUHK76 shell am start \
  -n com.damon.mobilebox/.ui.main.MainActivity
```

### 日志埋点

| Tag | 用途 |
| :--- | :--- |
| `MB-TONE` | 海报明暗采样结果（深/浅字判定） |
| `MB-IMG` | 图片加载成功/失败与重试次数 |
| `MB-EPG` | EPG 模板候选、全局源覆盖数、频道命中/无节目单 |
| `MB-LIVE` | 直播自动切换线路：`自动切线路 2/4 (起播超时)`、`全部线路不可用 (...)` |
| `MB-DETAIL` | 详情页当前海报 URL |
| `MB-SUB` | 首启使用内置默认订阅、以及内置订阅加载失败 |
| `MB-PIP` | 画中画：`onUserLeaveHint playerActive=?`、`enterPictureInPictureMode -> bool, ratio=WxH`、`onPipModeChanged(bool)`、`skip: ...` |
| `MB-XSITE` | 详情页跨站线路聚合：`+N 条线路 / M 个站点` |
| `MB-PLAY` | 播放器失败原始原因（`播放源失败，交外层自动换源`）、`setWakeMode 失败`（后台播放开关接线时） |

> WebDAV 同步**没有 logcat 埋点**：错误原因（401/403/404/超时/证书）直接以中文文案回显在同步弹窗里，排查时看弹窗提示 + 云端 `backup.json` 是否存在。

### 视觉问题排查方法（成本远低于反复改代码试错）
`screenrecord` 录屏 → `ffmpeg` 30fps 抽帧 → 分区逐帧差分（`numpy` 均值差）定位到具体帧 → 裁剪放大拼图看变化形态。
本项目「返回抖动」就是靠这个把范围锁到 f0386–f0390 的孤立峰值（其余区域≈0），一次定位成功。

### adb 界面自动化测试手法（用户授权自测时用）
- 控件坐标用 `adb shell uiautomator dump /sdcard/ui.xml` + 解析 `bounds` 中心，**不要按截图比例换算**（Vision 模型返回的是缩放坐标，实测两次都点偏，dump 一次精确）。
- 设备 1216x2640 / density 476，截图与屏幕 1:1。
- **发现用户正在用手机（弹窗、侧边栏、内容异常）立即停手**，不要继续发 tap/swipe。

---

## 十、播放器：手势、画中画与详情页原地播放（2026-11-07 新增）

### 10.1 全屏手势（Step 3.2）
- 左半屏上下滑 → 屏幕亮度（改 `window.attributes.screenBrightness`，clamp 0.02~1；起点为 -1 跟随系统时先读 `Settings.System.SCREEN_BRIGHTNESS`，否则第一次下滑从 0 跳）。
- 右半屏上下滑 → 媒体音量（`AudioManager.STREAM_MUSIC`，与物理音量键同步）。
- 横滑 → 进度预览，**松手才 `seekTo`**（拖动中反复 seek 会疯狂起播）；灵敏度 = 滑满整屏 ≈ 时长一半，`coerceAtLeast(30s)` 兜底短片；**直播/时长未知不响应横滑**。
- 双击 → 暂停/继续。
- 方向判定：`detectDragGestures` 里自累积 `accX/accY`，超 `touchSlop` 才锁定垂直/水平，避免「想调亮度先把画面拖歪」。
- **性能关键（别再糊回去）**：提示内容与显隐拆两个 state —— `hudContent: MutableState<GestureHint?>` 只在 `GestureHud` 内部读取（`content.value ?: return`），`hintVisible: Boolean` 只在开始/结束变。拖动中每帧只重组胶囊；若合成一个 state，每帧重组这个 1000 行的播放器 composable。拖动会话放普通类 `GestureSession`（非 Compose state）同理。
- 手势开始即 `areControlsVisible = false`（否则 HUD 与中央大播放按钮重叠）；另加 watchdog：`hintVisible && !dragging && 1.2s 无更新` 强制收起——两个 `pointerInput` 的收尾回调偶发丢失会让 HUD 永久挂住。
- **已知取舍**：加 `onDoubleTap` 后单击切控制栏有约 300ms 等待（Compose `detectTapGestures` 等双击判定超时）。若用户嫌钝，改手写 tap 检测（单击立即响应，双击撤销上一次切换），代价是双击瞬间控制栏闪一下。

### 10.2 画中画 PiP（Step 3.3 前半）
- 单 Activity 架构：进 PiP = 整个窗口缩小。详情页播放器层本就 `fillMaxSize + zIndex(10f)` 盖在最上，PiP 时隐藏选集面板、强制播放器 `fillMaxSize`，小窗里自然只剩画面。
- `PipController`（object）：`isInPip`（Compose state）/ `playerActive`（`MobileVideoPlayer` 的 `DisposableEffect` 维护，播放器销毁立即置 false）/ `visibleRoute`（`AppNavigation` 用 `currentBackStackEntryAsState` 上报）。
- **进 PiP 硬校验**：`playerActive && visibleRoute.startsWith("detail")`。路由校验是为了挡住 NavHost 280ms 退出转场期 `playerActive` 残留导致的「首页被缩进小窗」（用户截图实锤过这个现象，正常路径复现不出来，只有转场窗口能解释）。
- 画面比例来自 `onVideoSizeChanged`（乘 `pixelWidthHeightRatio`），`Rational` 必须钳制 0.42~2.39，超范围直接抛异常。
- `MainActivity.onUserLeaveHint` 里 `tryEnterPip()`；Manifest 已加 `supportsPictureInPicture` + `resizeableActivity`。
- PiP 中强关控制条/换台抽屉/手势提示，`onTap/onDoubleTap/onDrag` 全部 `isInPip` 短路，触摸交系统（放大/关闭）。
- **已知风险**：Manifest `screenOrientation="portrait"` 锁方向，部分 ROM 可能拒绝进 PiP（实测 ColorOS 17 正常）。若其它机型进不去：进 PiP 前临时 `requestedOrientation = UNSPECIFIED`、退出还原（会有一次方向跳变，慎用）。
- **弹幕（Step 3.3 后半）未做**：TVBox 采集站不提供弹幕数据，要做先定数据源。

### 10.3 详情页跨站线路聚合
- `TvBoxRepository.searchCrossSiteRoutes(keyword, excludeSiteKey)`：并发查所有 `searchable` 站（6s 超时），**只留片名精确同名**的条目（模糊命中会把「第二季」「剧场版」混进线路列表）。
- 详情页 `mergedData` state + `LaunchedEffect(finalData)` 异步聚合，**不阻塞首屏**：先显示当前站线路，查到再追加 chips；只标 `siteName` + `routeId` 前缀站 key，**不再改 `routeName`**，下游统一用 `displayName()` 展示。
- **切线路必须重置集数**，但 `selectedEpisodeId` **不能用 `selectedRouteIndex` 作 remember key**：自动换源回调发生在组合之外，带 key 会在下一次重组把刚写入的「同一集」覆盖回第一集（见 10.5）。改为无 key + 在 `onSelect` / `startPlayback` / `onSourceFailed` 三处显式重置。
- 线路 chips 已改 `LazyRow`（原来是普通 `Row`，超屏宽的 chip 直接被裁掉）。
- 日志 `MB-XSITE: +N 条线路 / M 个站点`；查不到同名就静默跳过。
- 注意：线路名 FEIFAN/FFM3U8 等是上游 `vod_play_from` 标识，**不代表站点**。
- **线路 chip 统一带来源站点名（2026-11-07，已验收）**：`VideoRoute.siteName` 由数据层 `parseMacCmsVodToDetail(vod, site.name)` 填入，5 个生成入口（首页/分类/跨站搜索/跨站聚合/分类独立拉取）全覆盖；UI 统一走 `PlayerModels.displayName()` = `站名·线路名 标签`（站名截掉括号内营销后缀）。此前只有跨站聚合手工把站名拼进 `routeName`，当前站的 FEIFAN/FFM3U8 没有前缀，用户看不出属于哪个配置源。跨站聚合现在只标 `siteName` + 保留 `routeId` 的站 key 前缀，不再改 `routeName`。详情页 `RouteChips` 与 `PlayerDetailScreen` 播放源列表同步生效；占位/旧数据无 `siteName` 时兜底用当前激活站点名。

- **单线路影片也显示播放源（2026-11-07 已验收）**：播放态（`:724`）与浏览态（`:826`）两处「播放源」区块原本都套着 `mergedData.routes.size > 1`，影片只有一条线路时整块（连 `SectionTitle`）被隐藏；选集块没有这个条件，所以表现成用户看到的「播放后只剩选集」。之前「绝命杀手第二季」有 2 条线路所以一直没暴露。两处统一放宽为 `mergedData.routes.isNotEmpty()`，顺序仍是「选集 → 播放源」；配合 `siteName` / `displayName()`，单线路也能看出当前是哪个站点、哪条源。**注意：独立播放页 `PlayerDetailScreen.kt:226`（直播 / 横屏使用）仍保留 `size > 1`，用户 2026-11-07 15:56 明确「那个不改了」，别顺手统一。**

### 10.4 详情页原地播放（2026-11-07 用户验收通过）
用户称「锚点重置与空间自适应原地播放」。点播放不再弹独立全屏播放页，改为详情页内三相位连续过渡，**这是点播的现行入口，`PlayerDetailScreen` 只在直播 / 横屏使用**。

- **几何由两个 `Animatable` 驱动，动画全程零重组**：`morph` 0→1 时 A 层用 `Modifier.layout` 把高度从父约束 `constraints.maxHeight` 收到 `屏宽×9/16` 并下移一个状态栏高度；B 层首块用**同一份 morph** 从 `heroHeight - statusBar` 收到视频高。两条高度必须同源，否则片名与视频下沿错开。所有进度只在 `layout` / `draw` / `graphicsLayer` 的 lambda 里读 —— 详情页一次重组上百 ms，用 `animateDpAsState` 必卡。
- **归位与收缩并行同长**：`scrollState.animateScrollTo(0, tween(320))` 与 `morph.animateTo(1f, tween(320))` 同时跑，内容从当前 offset 单调移动到贴住视频下沿，方向由当前偏移决定。串行两段（先回顶部再补位）会经过「刚进详情页」这个多余中间态，是用户明确否掉的。注意详情页是 `verticalScroll(ScrollState)` 不是 `LazyColumn`，`animateScrollToItem` 用不了；`animate{}` 的 block 非 suspend，也驱动不了 `scrollTo`。
- **播放器首次挂载必须放在动画结束之后**：`ExoPlayer.Builder` + `PlayerView` 首次 inflate 是 100~300ms 主线程重活，塞进动画窗口会吞掉滚动帧。
- **A/B 层与 SurfaceView 打洞**：播放态 A 层加 `zIndex(1f)`（视频压在内容之上，上滑内容滑进视频后面）；PiP 时 A 层铺满小窗、B 层 alpha=0。`PlayerView` 是 SurfaceView，画框区域内、在 `AndroidView` **之前**绘制的 Compose 内容会被擦掉 —— 所以氛围底必须用 `layout` 裁成「屏高 − 状态栏 − 视频高」并贴底，只覆盖视频下方；画框内要显示的东西（转圈、控制条、错误提示）只能放在播放器内部。想物理合成一张整屏背景就得换 TextureView，已明确排除。
- **氛围底**：`AmbientBackdrop`（`ui/components/BingWallpaper.kt`）由播放器加载态与详情页下方共用：海报 → http 降级 / CDN 拦截页重试 → 彻底失败回落 `BingWallpaperStore` 缓存壁纸 → 放大 1.18 + `blur(18.dp)` + 暗罩。详情页传 `showAmbientBackdrop = false`，画框只用 `playerBackdrop #0A0E17` 纯色，下方氛围底顶部 120dp 用同色不透明起步再渐显海报色，视频下沿同色相接。`Modifier.blur` 仅 Android 12+ 生效，低版本退化为未模糊海报。
- **播放态内容**：详情不删，只是把「选集 → 播放源」提到视频下方最前；唯一去掉的是「立即播放」按钮。播放态字色锁死浅色（浅色主题下整页压暗，继续用近黑字会黑底黑字），状态栏图标强制浅色，单集也显示「正片」chip。选集 / 线路 / 分类 chip 统一 `NeutralChip`（透明底 + 淡描边，选中靠主字色描边与字重区分），不引入主题色。

### 10.5 播放源自动接力与失败终态（2026-11-07 用户验收通过）
- 状态放详情页（只有它持有 `mergedData.routes`）：`attemptAnchor` 本轮起始线路、`attemptCount` 已尝试条数。失败按 `anchor + count` 轮转，集数按 `episodeId → 集名 → 第一集` 兜底，空集线路跳过，**所有线路都试完才出终态**。手动播放（立即播放 / 选集 / 播放源 chip）开启新一轮并清终态。
- 播放器新增 4 个带默认值的参数 `onSourceFailed` / `loadingHint` / `fatalError` / `reloadToken`，直播、横屏、`PlayerDetailScreen` 三条调用链零改动、不回归。

### 10.6 播放失败提示统一（2026-11-07 18:48 用户真机验收通过，提交 `d7c0a59`）
- **问题**：直播页失败时是一张深色卡片（`#161B22` 97% + 55% 黑底），卡片里「重试播放 / 返回详情」两个按钮的文字不渲染，只剩浅蓝底色与白色描边两根空条，用户 18:42 截图反馈「不知道是什么的条条」。
- **定案**：`MobileVideoPlayer` 里原本两套失败 UI（详情页终态 `fatalError` 的裸图标版、直播/横屏 `playbackError` 的卡片版）合并为一套 —— `val playbackErrorText = fatalError ?: playbackError`，只渲染居中的 44dp `ErrorOutline` + 14sp 一行原因，**无卡片、无全屏遮罩、无按钮**。
- **行为变化**：直播失败不再有「返回详情」按钮，退出走系统返回键（`BackHandler` 仍在），换台点下方频道列表；`retryCount` 仍由 SSL 降级重试（`403`）使用，不受影响。
- 遗留（已在 10.8 收尾）：直播失败文案当时仍是通用「播放失败，请更换播放源。」，18:57 已分流为「请切换频道」。
- 尝试期间加载态只有转圈 +「正在尝试 <真实播放源名>」，名称走 `routeDisplayName()`，与播放源 chip 逐字一致；首帧一出自动收起。首帧前整条控制条不显示（用户明确要求不要中央播放键与快进快退）。
- 全部失败后只画一个 `ErrorOutline` 图标 +「播放失败，请更换播放源。」，**无黑框、无卡片、无按钮**；换源点下方 chips，退出用系统返回键。终态一并关闭 PiP 资格、控制条、菊花、加载背景。
- **两个时序坑**：① 同一源重复报错的判重必须用 `activeStreamUrl`（真正送进 `prepare` 的 URL），用外部 `streamUrl` 会在换源重组那一帧连跳两条线路；手动重试同源靠 `LaunchedEffect(streamUrl, reloadToken)` 重置判重。② `selectedEpisodeId` 不能以 `selectedRouteIndex` 作 remember key（原因见 10.3）。
- `reloadToken` 让「点当前高亮 chip 重试同一个源」也能强制重新 prepare —— 此时 `streamUrl` 不变，光靠它不会触发重载。

### 10.7 横屏全屏控制条与「蓝色色块」（2026-11-07 17:1x 装机，用户真机验收通过）
- **用户反馈三点**（横屏全屏截图）：底部时间戳「00:01 / 57:17」贴着屏幕最下沿几乎看不见；右下角全屏切换按钮同样被裁；右上角有一块不知名的蓝色色块。
- **底栏**：横屏沉浸式隐藏系统栏后没有任何 insets，控制条直接压到物理边缘。修法是底栏加 `navigationBarsPadding()`，横屏左右内边距 16 → **32dp**、下内边距 8 → **24dp**；顶栏同样加横屏 32dp / 12dp 避让。
- **蓝色色块**：是控制条右侧那块 `MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)` 的「全屏影院」标签被挖孔 / 边缘裁掉文字后剩下的色块。横屏点播**直接隐藏该标签**（直播仍显示 `LIVE 电视直播` 红色标签）。
- **连带修的底层问题**：详情页横屏播放时，播放层仍按竖屏逻辑收成 16:9 高度，露出底层详情内容半截。现 `isLandscape && playTarget != null` 时播放器层**铺满整窗**，同时 B 层（详情内容）`alpha = 0` 隐藏 —— 与 PiP 的处理同源（`MovieDetailScreen.kt` 里同一个判断条件）。
- 横屏退出仍走 `BackHandler`（先关播放器再退出横屏），与 10.1 的手势互不冲突。

### 10.8 直播选台「一次点亮三行」与直播失败文案（2026-11-07 18:57 装机，18:59 用户真机验收通过，提交 `382c13f`）
- **现象**（用户 18:51 截图）：国际探索分组里 CGTN 法语 / 西班牙语 / 阿拉伯语三个频道**同时**显示为选中（浅紫底 + 蓝色圆形喇叭），顶部只显示一个台名。
- **根因**：`AnimatedMainScreen.kt` 判定当前台用的是 `channel.url == selectedChannel?.url`。而订阅源里这三个频道**主线路 URL 完全相同**（都是 `http://espanol-liveali.cgtn.com/hls/…220802cd.m3u8`），只靠备用线路区分（`0472.org/hls/cgtnx.m3u8`、`cgtna.m3u8`），所以一条 url 命中三行。已用 `adb run-as` 拉 `tvbox_subscription_prefs.preferences_pb` 脱库确认，不是猜的。
- **定案**：当前台判定改为**分组 + 频道名**（`it.name == channel.name && it.group == channel.group`）。`deduplicateGroups` 本来就按「分组名 + 频道名」去重，所以这个组合在列表内唯一；url 不再参与判定。播放器抽屉里的同款判断（`MobileVideoPlayer.kt` 频道列表）原来写的是 `url 相等 || 名字相等`，同样会多点亮，一并改掉。
- **直播失败文案**：`onPlayerError` 里的兜底文案按场景分流 —— 直播「播放失败，请切换频道。」，点播仍是「播放失败，请更换播放源。」。直播页没有播放源 chips，原文案指错了动作（10.6 遗留项收尾）。
- **未改**：「已切到线路 2/2 · 线路报错」这条自动切线路胶囊保持原样（切线路是真实行为，提示有用）；如嫌「线路报错」字样像故障告警，可另议。
- **源数据侧问题（客户端改不了）**：这三个台的主线路都指向 espanol CDN，即便选中法语，起播的第一条流也是西语台，要等自动切到备用线路才正确。属订阅源质量，不在 App 修。


---

## 十一、协作约定（当前维护者的硬性要求）

1. **开工前先汇报**（见文首【开工前必做】）：读到的进度、遗留问题、打算做什么，汇报完等用户确认再动手。
2. **改完只做 `assembleDebug` + `adb install -r`，然后立即交付**。编译是构建必需，保留。
3. **部署后不要自测**：不截图、不录屏、不切页自检、不主动找问题。**测试由用户发起**——只有用户说「你自己测试/帮我测试」或用文字描述不清时，才允许操作设备。（设备常被用户同时使用，盲发 tap/swipe 会误触返回键、滑出多任务。）
4. **Git 门禁**：只有用户明确说「验证通过 / 提交」，才 commit、push、勾 ROADMAP、写 CHANGELOG。
5. **`/docs/` 与 `/CHANGELOG.md` 是私密内部文档**（`.gitignore` 第 23–24 行），只在本地维护，**绝不 `git add -f` 强推**。提交时用 `git add` 明确列出代码文件，不要 `git add .`。同理 `/.workbuddy/`（本地工作记忆）也已加入 `.gitignore`，不要入库。
6. 用户偏好：不喜欢「多余装饰层」。任何背景、渐变、暗底、悬浮按钮都要先问清是否存在，不要叠加补丁。

---

## 十二、已知问题与下一步

**已知问题**
1. ~~设置页「MPV 高性能解码内核」开关是纯 UI 占位~~ —— **已彻底清除，2026-11-07 19:0x 提交 `c9bea6b`**。演进是两段：`a5d8044` 先把假开关降级成「只读状态行」（固定 Media3 ExoPlayer + 徽章），用户随后指出「既然固定，为什么要在设置里占一行」；`c9bea6b` 把该行整块删除，卡片由「播放内核与视频增强」改名「播放设置」，只剩画中画小窗、后台播放两个真开关。**结论：设置页不应出现不可配置的常量**，内核信息只保留在文档与代码注释里。真双核（Step 3.1）用户已明确跳过；若将来要做，得先引入 IJK / MPV 依赖与 `Player` 抽象层，届时再加回真开关。
2. 中间调海报（条带内明暗混杂）字色只能取对比度更好的一侧，个别字仍会偏糊。
3. ~~演职人员、剧照仍是测试数据占位~~ —— **已接 TMDB 真刮削，2026-11-08 02:45 验收通过**（见 8.16 / 8.26~8.33）。~~预告片未接入~~ —— **11-09 已接回、Agent 自测通过且用户真机验收通过，ROADMAP 已勾**（`/3/{type}/{id}/videos` + B 层 `order = 5` 空槽，见 8.36；14:05 收尾订正了本条与 8.36 标题里遗留的「待用户验收」字样，不是重新验收）。演职人员仍只做 cast + 主要 crew，不展示全部幕后名单。
4. **手势单击有 ~300ms 延迟**（`onDoubleTap` 的 Compose 固有行为，见 10.1）。**10:11 / 10:13 用户两次确认自测无此延迟，不排期**；若日后觉得钝，保底方案是改手写 tap 检测（单击立即响应、双击撤销上一次 toggle）。
5. **Step 3.2 手势 / Step 3.3 前半 PiP / 跨站聚合已于 2026-11-07 逐条真机验收通过**（用户 18:2x 明确「验证通过」），ROADMAP 对应条目已勾。原记录的「未实测」作废。
6. 首页部分海报偶发灰底不显示（图片 CDN 问题，查 `MB-IMG`）。
7. 源数据问题（非 App 缺陷，改不了客户端）：FEIFAN 线路对部分剧集报「媒体流编码格式无法识别」，切 FFM3U8 或跨站线路可播；现已由 10.5 的自动接力兜住，无需用户手动切。
8. **「我的」页与追剧的假数据已清除，整批改动 2026-11-07 16:29 用户真机验收通过**（16:05 持久化装机、16:19 列表页与分钟级精度装机、16:26 详情页入场显示兜底装机）：`ProfileScreen.kt` 的 `ViewingStats` 已由 `WatchStore` 真实播放历史推导（默认值全 0，删掉 `(2..5).random()` 与写死的 14 部 / 3 部），两个详情页的 `isFavorite` 已换成持久化收藏；统计时长已改为分钟级，四个入口已能点开列表页。详见 8.6 / 8.7。ROADMAP 对应两条补充迭代已勾选。
   - 残留限制（验收通过但仍是已知取舍）：`watchedMs` 含暂停 / 后台，是上界近似时长；独立播放页（直播 / 横屏）未接播放历史；列表条目跳详情需现取线路（8s 超时，找不到源就提示不跳）；**从列表进详情再返回 `home` 会落回 Pager 第 0 页（首页）**（**10:11 / 10:13 用户确认暂未复现，不排期**），其它 Tab 进详情也有同款既有行为，主界面 Pager 状态本轮未改。
9. **观影记录去重 / 播放进度 / 「我的」页排版修复已验收并提交 `c6f2797`**（2026-11-07 16:51 装机）：同集重复记录、拖动后看不到播放位置、两张计数卡片字体被裁、柱状图空柱误导、写死「稳步上升」徽章均已修，详见 8.8。
10. **「追剧清单」合并与追剧入口上移已验收并提交 `d3f6379`**（2026-11-07 18:37 装机，18:48 验收通过）：`PENDING` 枚举与 `clearPending()` 已删，待看清空语义变为整表清空；追剧按钮从底部操作行移到「立即播放」右侧（播放态在「选集」标题右侧），窄屏文案与暗场图标均未发现问题。详见 8.9。
11. **播放失败提示已统一并提交 `d7c0a59`**（2026-11-07 18:43 装机，18:48 验收通过）：直播 / 横屏的深色错误卡片与两个文字不显示的按钮已删除，改为与详情页终态一致的「图标 + 一行原因」。详见 10.6。
    - 直播场景文案已按 10.8 改为「播放失败，请切换频道。」（18:57 装机，18:59 验收通过，提交 `382c13f`）。
12. **WebDAV 同步的三条取舍**（详见 8.13）：删除不跨设备同步（纯并集合并，A 端删掉的会被云端带回来，要支持需墓碑标记）；应用密码明文存本机 `webdav_prefs`；纯手动触发，无后台自动同步。**没有前台服务**，同步长时间运行时切后台仍可能被系统中断。
13. **「全部观看」的分类时长口径**（详见 8.11）：直播时长从 2026-11-07 这版才开始累计，更早的历史没有直播数据；「电影 / 剧集」按记录的内容类型归集，源站类型字段缺失时可能被算进「剧集」。
14. **旧历史记录没有 `positionMs`**：`WatchRecord` 字段是后加的，Gson 缺字段按 0 处理 —— 老记录要**重新播一次并拖动 / 退出**才会有「看到 mm:ss」与续播能力，不会自动补。
15. **直播源里多频道共用同一条主线路**（订阅源质量问题，客户端改不了）：CGTN 法语 / 西班牙语 / 阿拉伯语三个台的 `url` 都是 `http://espanol-liveali.cgtn.com/hls/…220802cd.m3u8`，只有 `urls` 里的备用线路不同。所以选中法语台时，自动切线路前面的第一段实际是西语流，要靠自动跳线路纠正。选台高亮的误判已由 10.8 修掉，播放内容本身没法在客户端修。

> 详情页 B 层顶部安全区已于 2026-11-07 修复并验收（Step 2.3），见 4.3。

**下一步（按 ROADMAP）**
- **播放器 P0 全屏控制面板六项**：2026-11-09 12:2x 用户「验收通过」，已勾选 ROADMAP 并提交推送，见 8.38。
- **播放器 P1 六项**（长按倍速 / 双击快进退 / 顶部网速与分辨率 / 音轨字幕 / 跳过片头片尾 / 直播 EPG）+ **13:52 两条反馈订正**（PiP 菜单残留、跳过片头片尾自定义时间）：**2026-11-09 13:56 用户「验收通过提交」**，ROADMAP 新增两条补充迭代并勾选、CHANGELOG 已补，`HANDOVER.md` / `MobileVideoPlayer.kt` / `PlayerMenuPanel.kt` 随本次提交入库并推送。主体代码此前已随 `8041385` 入库。见 8.41 / 8.42。
- **全部已提交代码验收通过（11-09 19:53，用户原话「现在提交的代码都验收，我都看过了」）**：此前唯一挂着的「15:30 批 UI 轻量化 / 全屏体验 / 零配置安全隔离 / CI」已勾 ROADMAP；10:44 判的「凭据回归」由 10:57 用户定性为设计（零配置默认态），不是缺陷。**本次验收仅覆盖已提交代码，不含未开工的 P2 批次2/3。**
- **全量收尾（14:05 完成）**：预告片验收口径对齐 ROADMAP、`PlayerDetailScreen` 不可达死链清理，见 8.43；当时 ROADMAP 15:30 批按门禁保持未勾（已于 19:53 关闭，见上条）。
- **P2 已开工（15:30 用户拍板 A 档：六项全做并解禁 DLNA + 双核）**：
  - **批次1 已完成并验收通过（19:39 提交 `20b7654`，19:41 用户验证通过）**：播放截图（`PixelCopy` 抓 `PlayerView` Surface 存相册）+ 直播时移回看（`-10s/-30s/-60s` + 回到直播，含「源无 DVR 就置灰并说明」的实测校验）。截图、时移行渲染、时移点击命中与置灰降级三项均真机通过，见 8.44。
  - **批次2 未开工**：第三方弹幕 API、应用内悬浮窗。
  - **批次3 未开工**：DLNA 投屏（SSDP + SOAP）、双核解码（IJK/MPV + Player 抽象层）。
  - 历史口径：DLNA / 离线缓存 / 分享曾被 8.38 判为「历史假功能不要加回」、Step 3.1 双核曾被用户跳过，**这两条已由 15:30 的 A 档正式解禁**；但解禁 ≠ 已有实现，批次3 仍需从零做真功能，不许加回拨了没反应的假入口。
- **阶段二已全部关闭**（Step 2.1 / 2.2 / 2.3 / 2.4 均验收通过）
- **详情页原地播放 + 播放源自动接力 + 线路 chip 站点名**：2026-11-07 用户验收通过并已提交，见 10.4 / 10.5。
- **单线路影片也显示播放源**：2026-11-07 用户验收通过，见 10.3；独立播放页（直播 / 横屏）维持原样，用户明确不改。
- **Step 3.2 手势 / Step 3.3 前半 PiP / 跨站聚合**：2026-11-07 用户逐条真机验收通过，ROADMAP 已勾（Step 3.3 只有前半勾，弹幕仍空）。
- 追剧 / 播放历史真持久化 + 观影列表页 / 分钟级统计（见 8.6、8.7 与已知问题 8）：**16:29 验收通过，已提交 `cabf434` 并推送**。
- 观影记录去重 + 播放进度 + 「我的」页排版修复（见 8.8 与已知问题 9）：**验收通过，已提交 `c6f2797` 并推送**。
- 「追剧清单」合并 + 追剧入口上移（见 8.9 与已知问题 10）：**18:48 验收通过，已提交 `d3f6379` 并推送**。
- 播放失败提示统一（见 10.6 与已知问题 11）：**18:48 验收通过，已提交 `d7c0a59` 并推送**。
- **Step 5.2 WebDAV 云端同步**（见 8.13 与已知问题 12）：**18:30 验收通过，已提交 `65ee4b5` 并推送，ROADMAP 已勾**。
- 18:30 同批验收的还有：「全部观看」分类统计（8.11）、订阅弹框剔除直播源 + 排版（8.12）、播放行为开关（8.10）、横屏控制条（10.7）、统一弹窗容器（8.14）。
- **MPV 占位开关收尾（18:56 装机，18:59 验收通过，提交 `a5d8044`）**：设置页「MPV 高性能解码内核」假开关改为只读「解码内核 / 固定使用 Media3 ExoPlayer + ExoPlayer 徽章」，`isMpvKernel` state 已删。真双核（Step 3.1）不做。
- **删除解码内核只读行（19:0x 提交 `c9bea6b`）**：用户指出「既然固定用 ExoPlayer，为什么要在设置里占一行」，遂把只读行整块删除，卡片改名「播放设置」，只剩画中画 / 后台播放两个真开关。这是 `a5d8044` 的收尾订正。
- **直播选台高亮修正 + 直播失败文案（18:57 装机，18:59 验收通过，提交 `382c13f`）**：当前台改按「分组 + 频道名」判定，CGTN 三台共用主线路不再同时点亮；直播失败提示改为「请切换频道」。详见 10.8。
- Step 3.1 双核解码 / Step 3.3 后半弹幕：旧结论「用户已明确跳过 / 缺数据源」**已由 15:30 A 档解禁覆盖**，分别归入 **P2 批次3** 与 **P2 批次2**，不再单独排期（ROADMAP 两处旧条目已加注承接关系，避免重复登记）。
- Step 3.4 画质增强（Anime4K/FSR，渲染链路大改，风险最高）→ 排在 P2 之后。
- Step 4.1 Spider 调度 / 4.2 去广告 + TMDB 刮削 / 4.3 离线下载：均卡在外部前置（爬虫执行环境、TMDB key 与广告样本、WorkManager），排在 3.x 之后。
- **Step 4.2 拆开看**：TMDB 刮削部分已完成并**2026-11-08 02:45 验收通过**（见 8.16 / 8.26~8.33，本轮提交）；同一 Step 里的**去广告切片尚未开始**，仍缺广告样本。

---

## 十三、架构治理轮（2026-11-28 ~ 11-29 · B1–B40 · 分支 `worktree-arch-governance`）

> 本章是**当前代码形态**的说明。第二～十二章记的是治理之前的形态与踩坑经验——经验仍然有效，路径与文件职责以本章和 [`engineering/ARCHITECTURE.md`](engineering/ARCHITECTURE.md) 为准。
> 批次细节在 [`engineering/PROGRESS.md`](engineering/PROGRESS.md)，构建闸门在 [`engineering/RULES.md`](engineering/RULES.md)，待办与卡点在 [`engineering/TASKS.md`](engineering/TASKS.md)。

### 13.1 范围与三道闸门

41 个提交（B1–B40，外加一个 T-1 补充），基线 `main@6892f98`。`git diff --stat`：134 个文件、+9759 / −6735。**2026-11-29 已快进合入 `main` 并推送到 origin（`6892f98..3d067e2`）**。

判断一批该不该做的性质：单一事实来源、规范实现（同一个概念只留一份实现）、深模块、高内聚低耦合、改动局部化、删除优先于累积、架构可强制。
每批的硬要求是**闭环**：迁完调用方就删旧实现，不许只立新抽象不迁调用方。明确拒绝的方向：为减少行数牺牲可读性、无价值的目录搬迁、为形式统一合并语义不同的概念。

| 闸门 | 内容 | 触发点 |
| :--- | :--- | :--- |
| `verifyArchitecture` | 13 条文本规则（R1–R5、R8、R10、R12–R16） | 挂在 `preBuild`，任何构建前必跑；CI 里单列一步 |
| `allWarningsAsErrors = true` | 零告警变成编译期硬要求（`b1f35f9` 先把告警清零） | Debug / Release / 单测三个 Kotlin 编译任务 |
| 测试网 | 127 个 JVM 用例（17 类）+ 21 个真机仪器化用例（4 类） | 本地每次改动；CI 跑 JVM 部分 |

### 13.2 找类先看这张表

治理轮里位置或归属变过的：

| 现在在哪 | 原来在哪 | 为什么 |
| :--- | :--- | :--- |
| `ui/navigation/Routes.kt` + `NavArgs.kt` | `AppNavigation.kt` 里的内联拼接与读取 | 路由字符串要单一来源，编码与读取分文件（13.4 第一条） |
| `core/format/DateParse.kt` · `TimeFormat.kt` | 散在 EPG、历史、播放器各页 | 时间契约只有一份，可 JVM 测 |
| `core/text/TitleNormalizer.kt` | TMDB 包内私有 | 片名归一是内容规则，与 TMDB 无关 |
| `core/model/VideoDetailData.kt` | `ui/player/PlayerModels.kt` | 数据层与播放器共用，不能挂在 UI 包下（R12） |
| `data/source/DetailEnrichment.kt` · `TmdbSourceFinder.kt` | TMDB 包内 | TMDB 不该认识采集源；跨包编排放 `data/source` |
| `data/settings/PlaybackSettings.kt` · `TmdbRegionFilter.kt` | `data/watch/` | 偏好类归一处 |
| `ui/detail/DetailHeroChoreography.kt` · `DetailPlaybackRules.kt` | `MovieDetailScreen.kt` 内 | 首屏表现编排 / 可判定的播放规则各成一块 |
| `ui/player/LiveRouteGuard.kt` | `MobileVideoPlayer.kt` 内 | 直播切线判定是纯函数，可测 |
| `ui/settings/SettingsScreen.kt` | `AnimatedMainScreen.kt` 内 | 主页壳只该管 Pager 与底栏 |
| `ui/search/` 11 个文件 | `SearchScreen.kt` 单文件 1806 行 | 拆后页面本体 512 行 |
| `data/tmdb/` 12 个文件 | `TmdbRepository.kt` 单文件 1737 行 | 拆后只剩门面 203 行，35 处调用点一行未改 |
| `data/tvbox/CategoryRowCache.kt` | `TvBoxRepository` 内 | 分类行快照是独立的一层缓存 |
| `ui/theme/PosterInk.kt` · `SemanticColors.kt` | 各页内联色值 | 同语义同数值的颜色只能有一个定义 |
| `ui/components/BouncyClickable.kt` | `ItemAnimationCompat.kt` | 改名为它实际做的事 |

### 13.3 被删掉的东西（别凭旧文档去找）

- **整套遗留 View 体系**：`MainActivity` 的 `activity_main.xml`、`VodFragment` / `LiveFragment` / `SearchFragment` / `MineFragment` 与四个 `fragment_*.xml`、`nav_graph.xml`、`bottom_nav_menu.xml`、`bottom_nav_color_selector.xml`、四个 `ic_nav_*.xml`。
- **两个零调用方的分类页**：`ui/category/CategoryScreen.kt`、`TmdbCategoryScreen.kt` 与 `CategoryVariant` 开关。当前唯一在线分类是搜索页里的 `SourceCategoryScreen`。
- `core/device/DeviceProfileProvider.kt`、订阅解析里无人读取的规则模型、`HeroBlurBackdrop` 占位函数，以及若干无读取的参数。
- ⚠️ `res/drawable-nodpi/poster_placeholder_a.webp` / `_b.webp` 也在 `6edefec` 里被删了，见 13.7。

### 13.4 本轮定下的新硬约定

1. **路由编码只走 `Routes.encode`，解码交给框架一次**。实测契约（`RouteDecodingInstrumentedTest` 钉死）：查询值与路径段**都只做 percent-decode，`+` 不会被还原成空格**。所以空格必须编成 `%20`，`Routes` 不提供 `decode`，读取侧一律 `NavArgs.fromArguments(entry.arguments)` 直读 Bundle。**不要**再反解 `NavBackStackEntry.route`。
2. **`NavDestination.matchDeepLink(NavDeepLinkRequest)` 对 scheme-less 路由返回 null**，测试里必须用 `matchDeepLink(String)` 重载；`navArgument()` 返回的是 `NamedNavArgument` 不是 `NavArgument`。
3. **跑仪器化测试前先杀掉 mobile-mcp 的 `app_process`**，否则 UiAutomation 已被占用，报 `UiAutomationService ... already registered!`。屏幕必须亮着（熄灭时无障碍树整棵为空），并且**不能假设启动就在外壳**——应用会恢复上次所在页面，冒烟用例因此先 `wakeUp()` 再连按 BACK 退回。
4. **`android.injected.androidTest.leaveApksInstalledAfterRun=true` 不许去掉**。AGP 默认在 `connectedAndroidTest` 结束时卸载 app 与 test 两个 APK，卸载会连 `/data/data` 一起删——真机上就是订阅、观看历史、追剧全部归零。
5. **改匹配逻辑或 TMDB 数据结构必须升 `STRATEGY_VERSION`**，否则旧磁盘缓存会被当新结果复用。

### 13.5 验证现状

- 一条命令：`./gradlew :app:verifyArchitecture :app:testDebugUnitTest :app:assembleDebug`。
- 绿线（本轮收尾实测）：127 JVM / 21 仪器化 / 13 条规则 / Debug 与 Release Kotlin 编译，全部通过，工作树干净。
- CI（`.github/workflows/build.yml`）已改成跑架构检查 + JVM 单测 + release 构建。本轮所有结论都来自本地实测，没有拿 CI 结果当依据。
- 真机验过的：B24/B25 的 UI 路径、D-1 的清订阅全流程（备份 → 清空 → 观察三种空态 → 原样恢复，sha256 一致）、B27 的仪器化测试网、B34/B36 的路由与外壳用例。**A-3 的六处拆分没有新增真机冒烟**（用户明确「a3 不用测试」），靠 JVM 用例 + 编译 + 架构规则兜底。

### 13.6 剩余项与卡点

| 编号 | 卡在哪 |
| :--- | :--- |
| T-2 | 远程 CI 没跑过，需要先把 `worktree-arch-governance` 推到 origin |
| D-2 | 正负匹配缓存 / 首页快照 / 分类行 / EPG / 图片五套生命周期合并，先要证明键与失效条件同义，否则会改坏离线首帧 |
| D-6 | 同 ID 不同站点这一路仍未单独验 |
| D-7 | 详情初值来源优先级与样片回退语义，属产品决策 |
| D-9 | 去掉已无注入点的 Hilt/KSP，属技术栈决策 |
| D-10 | `guessType` 的集数推断，缺真实订阅样本 |
| D-13 | `trending` 缓存键不含 `limit`，且全失败时丢旧缓存（与 `list()` 口径相反） |
| D-14 | `TmdbListFeed.rowCache` 无淘汰，注释「最多四个键」已过期 |
| D-15 | `TmdbCache` 磁盘键不含语言；现在 `LANGUAGE` 是常量所以无影响 |
| D-16 | `searchPeople` 的 role 映射缺 `"Production"` 分支，搜索页与人物页显示不一致 |
| T-3 | 换 AST / Lint 规则，只在文本规则出现误报时才做 |
| D-3 余项 | TMDB 双线路切换要人为打挂主线路才能观测 |
| B25 原始观察 | 「人物页 → 详情页 → BACK 无反应」仍未归因；`B35` 修的是可证明的 `morphBusy` 吞键路径，不假装复现了原始现象 |

### 13.7 一处与既有用户指示不一致的删除（已关闭）

`8.25` 记着「`poster_placeholder_a/b.webp` 没有代码引用……**用户 10:13 确认保留，不清理**」。但 `6edefec`（B1 删遗留 View 体系）把这两张图一起删了——按「删除优先于累积」处理了未引用资源，没有先确认这条既有指示。

影响：无。`PosterPlaceholder` 用的是渐变骨架，从不引用这两张图，删后构建与真机都正常。
**用户 2026-11-29 明确指示忽略此条**：不再追问、不再排期、不再进任务池。

### 13.8 合入与推送（已完成）

- **2026-11-29 已合入 `main` 并推送到 origin**：`git push origin HEAD:main` → `6892f98..3d067e2` 快进，没有合并提交、没有改写历史。本地 `main` 与 origin `main` 同指。
- 业务代码与台账都在 `main` 上；`CHANGELOG.md` / `docs/` / `.workbuddy/` 按 `.gitignore` 只在本地，不入库。
- `local.properties`（`TMDB_TOKEN`、`DEFAULT_SUB_URL`）始终未入库，台账里不写凭据与订阅链接。
- 隔离 worktree `~/Documents/MobileBox/.claude/worktrees/arch-governance` 收尾后可删（`git worktree remove`）；分支 `worktree-arch-governance` 的提交已全在 `main` 上。
- **与第十一章第 4 条的偏差，需知悉**：那条规定「只有用户说验证通过才 commit」，本轮按用户明确指令「在隔离 worktree 中执行，每批有效改进独立 commit」执行，因此 41 个提交都没有逐批等人验收，验收被推后到整轮结束。这正是本轮把「构建闸门 + 测试网」摆在前面、并且先在隔离分支做完再一次性合入的原因。

