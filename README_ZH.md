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


<div align="center">
  <img src="screenshots/home.jpg" width="30%" alt="首页" />
  <img src="screenshots/detail.jpg" width="30%" alt="详情页" />
  <img src="screenshots/person.jpg" width="30%" alt="演员页" />
</div>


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
