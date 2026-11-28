# MobileBox 📱

<p align="center">
  <a href="README.md">English</a> | <strong>简体中文</strong>
</p>

> 一款基于现代 Android 架构规范深度打造的高性能影视流媒体移动客户端。遵循 **Clean Architecture (整洁架构)** 与响应式单向数据流 (UDF)，采用纯 **Jetpack Compose** 与 **Material Design 3** 构建。

---

## ✨ 核心特性

### 1. 🛡️ 纯净合规与私有凭据隔离 (Zero-Config & Privacy)
- **开源代码零预置**：代码库与公开分发版本不携带任何预置的视频源链接或私有 API Key，100% 纯净合规。
- **灵活凭据机制**：
  - **本地编译注入**：支持在本地 `local.properties` 中配置 `DEFAULT_SUB_URL` 与 `TMDB_TOKEN`，编译时自动硬编码进自用 APK；
  - **客户端自由配置**：支持在 App 内「设置」页手动配置个人 TMDB API Key 与 TVBox 订阅源，配备智能空状态引导与网络容灾提示。

### 2. 🎬 TMDB 智能影视刮削与海报墙 (TMDB Media Scraping)
- **多维度推荐**：首页聚合热播电影、热门剧集、正在热映榜单；
- **沉浸式演职人员墙**：支持演员详情页全屏海报背景墙、自适应白纱渐变遮罩以及个人影视时间轴作品履历；
- **网络防投毒容灾**：集成内置 IP 直连 DNS 解析接管与后备 Cloudflare Worker 容灾通道，无梯环境下亦可顺畅刮削。

### 3. 🖼️ 全黄金比例海报与 3D 景深视差 (Golden Ratio Posters)
- **统一 2:3 黄金比例**：全站封面严格对齐统一竖版比例，告别拉伸变形；
- **硬件陀螺仪 3D 视差**：结合手机硬件陀螺仪角速度传感器，呈现细腻的 3D 景深悬浮倾斜与流光高光反射。

### 4. 🍿 沉浸式详情页与原地播放 (Immersive Movie Detail)
- **层次化视觉转场**：海报共享元素飞入转场，A 层固定主画 + B 层内容随手势滚动上移，遮罩随滚动平滑淡入；
- **原地播放状态机**：点播详情页内直接无缝起播，支持同片多播放源自动接力换源、选集切换与集数记忆；
- **色调自适应**：按海报整体明暗自动调谐字色（黑/白），保证任何背景下极致的可读性。

### 5. 📺 专业级移动多媒体内核 (Mobile Video Player)
- **Media3 (ExoPlayer) 单内核驱动**：深度优化的低延迟点播与直播播放；
- **手势与操控体系**：屏幕左侧垂直滑动调节亮度，右侧滑动调节音量，横向滑动精确 Seek，双击暂停/播放；
- **真正的横屏直播适配**：全屏横屏时左侧选台抽屉与顶栏自动避让摄像头挖孔（`displayCutoutPadding`），底栏右侧设置「节目单」拇指便捷药丸按钮，大屏操控顺手惬意；
- **全场景播放支持**：系统级画中画 (PiP) 小窗播放、后台音频播放以及软硬件解码无缝切换。

### 6. 🕒 观看历史与追剧看板 (Watch History & Tracking)
- **行业级 16:9 截图呈现**：观看历史统一采用 16:9 横版真实视频截图，去除生硬边框与冗余操作图标；
- **画面进度物理绑定**：播放进度条紧密吸附在缩略图底部，进度与画面融为一体；
- **毫秒级断点续播**：自动记忆上次播放点位，追剧清单与在看剧集状态联动更新。

### 7. 🔍 轻量现代搜索与站点管理 (Modern Search & Sources)
- **Tonal/Filled 面状通透设计**：无粗糙边框的极浅灰搜索框，高对比度筛选标签（TMDB / TVBox 配置数据源）；
- **全站多仓解析**：支持多仓/单仓 TVBox 规则一键订阅与离线缓存，冷启动秒开，断网不丢源；
- **告别弹窗打扰**：全面治理自动弹窗逻辑，所有配置与引导仅在用户主动点击时友好展现。

---

## 🏗️ 架构概览

```
com.damon.mobilebox
├── data
│   ├── tmdb         # TMDB API 客户端、智能匹配、海报缓存、DNS 直连解析
│   ├── tvbox        # TVBox 订阅解析、采集站网络层、多仓多源状态管理
│   └── watch        # 播放设置持久化、观看历史记录、追剧清单 DataStore
├── ui
│   ├── category     # 影视分类与双层过滤筛选
│   ├── components   # 3D 海报卡片、下拉刷新、壁纸氛围、通用弹窗容器
│   ├── detail       # 沉浸式影视详情页（原地播放、演职员墙）
│   ├── main         # 导航容器、首页 TMDB 推荐、直播预览
│   ├── player       # Media3 播放器组件、全屏手势、横屏避让与换台
│   ├── profile      # 观看历史页、收藏追剧看板、偏好设置
│   ├── search       # 双源综合搜索与站点过滤
│   └── theme        # Material 3 深浅主题、动态取色、极光氛围
```

- **UI 呈现层**：基于 Jetpack Compose + Material Design 3，搭配 Coil 异步图像加载；
- **领域与数据层**：基于 Kotlin Coroutines + Flow，采用 Clean Architecture 单一真实状态源；
- **依赖注入**：全面集成 Google Hilt。

---

## 🛠️ 本地构建与配置指南

### 1. 编译前置要求
- Android Studio Iguana / Ladybug 或更高版本；
- JDK 17 (推荐 Eclipse Temurin 17)；
- Android SDK 34 (Android 14) 及构建工具。

### 2. 注入自用凭据（可选）
如果您需要在编译自用版本时直接内置 TMDB Key 或 TVBox 订阅，只需在工程根目录下创建或编辑 `local.properties`（已被 Git 忽略，绝不会被推送到公开仓库）：

```properties
sdk.dir=/path/to/your/android/sdk

# 自用默认 TVBox 订阅地址（选填，留空则保持纯净版）
DEFAULT_SUB_URL=https://your-domain.com/tvbox.json

# 自用 TMDB v4 Read Access Token（选填，留空则由用户在 App 内配置）
TMDB_TOKEN=eyJhbGciOi...
```

### 3. 执行打包
```bash
# 构建 Debug 测试版
./gradlew assembleDebug

# 构建 Release 正式分发版（已自动启用 R8 代码与资源压缩优化）
./gradlew assembleRelease
```

产物输出路径：`app/build/outputs/apk/release/app-release.apk`。

参与维护前，请查看[工程治理台账](engineering/README.md)，其中记录了当前架构、构建约束和各批次的验证结果。

---

## 📄 开源协议与免责声明

本项目遵循开源规范构建，代码仅供个人软件架构学习、Jetpack Compose 进阶与 Android 媒体技术演进研究使用。所有影视数据与播放链接均由用户自行配置或来自公开第三方网络源，本项目不内置、不分发任何版权音视频资源。
