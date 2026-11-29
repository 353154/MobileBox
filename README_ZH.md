<div align="center">

# MobileBox

**面向个人手机的原生 TVBox 客户端：TMDB 负责发现，订阅源负责播放。**

![Build](https://img.shields.io/github/actions/workflow/status/353154/MobileBox/build.yml?label=build)
![Language](https://img.shields.io/badge/language-Kotlin-7F52FF?logo=kotlin&logoColor=white)
![Platform](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![License](https://img.shields.io/badge/license-TODO-lightgrey)

<strong>简体中文</strong> | <a href="README.md">English</a>

</div>

---

## 项目简介

TVBox 的订阅源能搜、能播，但界面是给电视遥控器做的；TMDB 有干净的元数据和榜单，却不能播。

MobileBox 把两边拼起来：TMDB 负责发现与展示，订阅源负责真实播放，交互按手机触摸重写，单模块纯 Compose 实现。

<!-- TODO: 补充首页 / 详情页 / 播放器截图或 GIF，建议 3 张并排 -->
<div align="center"><em>截图占位 — 待补充</em></div>

---

## 核心特性

- **零配置纯净仓库** — 代码与发布产物不含任何订阅链接或 API Key；凭据只从本地 `local.properties` 注入，或由用户在应用内填写。
- **沉浸式详情页与原地播放** — 海报共享元素转场，详情页内直接起播，同片多源失败自动接力，字色按海报明暗自适应。
- **专业移动播放内核** — Media3 (ExoPlayer) 单内核：亮度/音量/Seek 手势、双击暂停、画中画、后台播放、播放截图、直播时移回看。
- **直播多线路自动切换** — 起播超时 9s、卡顿 12s、播放报错三类失败自动跳下一条线路，并记住每个频道上次播通的线路。
- **观影记录与追剧看板** — 毫秒级断点续播，历史按「影片 + 集数」归并，支持 WebDAV 云端备份与并集合并。
- **构建期架构闸门** — 13 条架构规则挂在 `preBuild`，配合 `allWarningsAsErrors`，规范不靠人盯。

---

## 快速开始

### 环境要求

| 依赖 | 版本 |
| :--- | :--- |
| JDK | 17 |
| Android SDK | 34（Android 14） |
| 最低运行版本 | Android 7.0（API 24） |
| Gradle | 随仓库 Wrapper 提供，无需单独安装 |

### 构建与安装

```bash
git clone https://github.com/353154/MobileBox.git
cd MobileBox
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

首次启动是空状态引导页：到「设置」配置订阅地址（TVBox JSON / M3U）与 TMDB API Key 后，首页即可出内容。

> [!TIP]
> 不想每次手动配置，可以把订阅地址与 Key 写进 `local.properties` 编译进自用 APK，见下一节。

---

## 配置说明

两项都可以留空。留空时应用进入零配置引导态，不内置任何数据。

### 编译期注入（`local.properties`）

该文件已被 `.gitignore` 忽略，不会被提交。

| 字段 | 类型 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- |
| `sdk.dir` | String | — | Android SDK 路径，由 Android Studio 自动写入 |
| `DEFAULT_SUB_URL` | String | 空 | 首启自动订阅的 TVBox 配置地址；非空时启动自动拉取一次 |
| `TMDB_TOKEN` | String | 空 | TMDB v4 Read Access Token，编译进 `BuildConfig` |

```properties
sdk.dir=/path/to/your/android/sdk
DEFAULT_SUB_URL=https://your-domain.com/tvbox.json
TMDB_TOKEN=<你的 TMDB v4 Read Access Token>
```

### 运行时配置（应用内「设置」）

| 配置项 | 位置 | 说明 |
| :--- | :--- | :--- |
| 订阅地址 | 设置 → 数据源 | 可多选站点，切换后分类与片单立即跟随 |
| TMDB 凭据 | 设置 → 元数据 | 覆盖编译期注入值；未配置时刮削整体关闭 |

---

## 架构与目录

单 Gradle 模块 `:app`，单 `MainActivity`。刻意不引入多模块与通用 ViewModel 层——页面直接消费仓库单例并编排请求。

```text
com.damon.mobilebox
├── core
│   ├── format      # 时间与日期解析的唯一契约
│   ├── model       # 影片详情、线路、分集的共享模型
│   └── text        # 片名归一与年份提取
├── data
│   ├── settings    # 播放、TMDB 地区等偏好（单一事实来源）
│   ├── source      # 跨包编排：把 TMDB 条目映射成订阅源里能播的线路
│   ├── tmdb        # TMDB 查询、鉴权、故障切换与缓存
│   ├── tvbox       # 订阅解析、采集站网络层、EPG
│   └── watch       # 观看统计、收藏、WebDAV 同步
└── ui
    ├── navigation  # 路由字符串与类型化参数的唯一来源
    ├── detail      # 沉浸式详情页、原地播放编排
    ├── player      # Media3 播放层、手势、画中画、直播守护
    ├── main        # 五 Tab 容器与首页 TMDB 内容
    ├── search      # 双源搜索（TMDB / 订阅源）
    └── …           # category / person / profile / settings / theme / components
```

依赖方向是单向的：`ui` 依赖 `data`，`data` 不反向依赖 `ui`，由架构规则 R12 在构建期强制。

---

## 开发与验证

```bash
# 架构规则 + JVM 单测 + 构建，一条命令
./gradlew :app:verifyArchitecture :app:testDebugUnitTest :app:assembleDebug
```

- 当前基线：127 个 JVM 用例、21 个真机仪器化用例、13 条架构规则，Debug 与 Release 编译零告警。
- 改动前先读[工程治理台账](engineering/README.md)：当前架构、依赖方向、构建约束与每批验证结果都在那里。
- 仪器化用例在 `app/src/androidTest`，需要真机。

<details>
<summary>真机跑仪器化用例的四个坑</summary>

1. 屏幕必须亮着——熄屏时无障碍树整棵为空，等待永远超时。
2. 不要假设「启动即外壳」：应用会恢复上次所在页面，用例要先唤醒再退回外壳。
3. 首页有常驻无限动画，别用 `waitForIdle`，用固定短等待。
4. `gradle.properties` 里的 `android.injected.androidTest.leaveApksInstalledAfterRun=true` 不要去掉——AGP 默认在测试结束时卸载 APK，会连带删掉 `/data/data` 里的订阅与观看历史。

</details>

<details>
<summary>常见问题</summary>

**首页能看、点进去提示「订阅源里没找到」**
正常行为。TMDB 有条目而订阅源没有可播资源时，只展示详情并明确提示，不会伪造播放地址。

**海报不显示**
采集站 CDN 的 https 常握手失败。应用会把 https 降级为 http 并自动重试，日志关键词 `MB-IMG`。

**升级后老记录没有「看到 mm:ss」**
`positionMs` 是后加字段，老记录需要重新播一次并退出，才会写入进度。

**为什么没有 MPV / IJK 双内核**
播放内核固定 Media3 ExoPlayer，设置页不提供不可生效的假开关。

</details>

---

## 参与贡献

- 提 PR 前先跑一遍上面的验证命令；架构规则或 `allWarningsAsErrors` 没过不会合并。
- 新增功能请在同一批内迁完调用方并删掉旧实现，不留平行实现。
- 涉及产品口径、持久化格式或播放回退语义的改动，先在 Issue 里记成待确认项。
- 提交信息用 `type(scope): 一句话说明` 格式。

---

## 开源协议与免责声明

<!-- TODO: 选定协议（如 MIT）并添加 LICENSE 文件；在此之前仓库未授予明示授权 -->

当前仓库**没有 LICENSE 文件**，默认保留所有权利。若要允许他人复用，请先补充协议文件，并同步更新本节与顶部徽章。

> [!WARNING]
> 本项目仅供个人软件架构学习与 Android 媒体技术研究。所有影视元数据与播放链接均来自公开第三方来源或由用户自行配置，仓库不内置、不分发任何版权音视频内容。
