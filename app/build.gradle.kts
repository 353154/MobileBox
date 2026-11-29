import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

// 分发用的默认订阅源不写进代码（避免把源地址提交到公开仓库），
// 从 local.properties 读取注入 BuildConfig。未配置时为空 = 保持「无内置源」行为。
val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val defaultSubUrl: String = localProps.getProperty("DEFAULT_SUB_URL", "").trim()
// TMDB v4 Read Access Token 只放 local.properties，编译期注入 BuildConfig.TMDB_TOKEN，
// 也就是把真实 key 直接硬编码进本地 APK（个人自用，不下发到公开仓库）。
// GitHub 上的 TmdbConfig.kt 只保留一串待填写占位符，见该文件注释。
// 仓库是公开的：任何写进源码的字面量都会被推到 GitHub。留空即关闭 TMDB 刮削。
// 转义是防止将来换成含引号 / 反斜杠的凭据时生成不合法的 Java 常量。
val tmdbToken: String = localProps.getProperty("TMDB_TOKEN", "").trim()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

android {
    namespace = "com.damon.mobilebox"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.damon.mobilebox"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // 首启若用户没有配置过订阅，就用它自动订阅一次（为空则保持空白引导）
        buildConfigField("String", "DEFAULT_SUB_URL", "\"$defaultSubUrl\"")
        buildConfigField("String", "TMDB_TOKEN", "\"$tmdbToken\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // 用 debug 密钥签名：产物可直接安装到别人的手机上做测试分发。
            // 正式上架前必须换成自己的 keystore（见 HANDOVER 第九章）。
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        // 告警即失败：B16 把告警清零过，不设闸门的话同一批噪声会重新长回来。
        // 依赖升级带来的新废弃 API 会在这里正面暴露，而不是混进日志。
        allWarningsAsErrors = true
    }
    buildFeatures {
        // 单 Activity + 纯 Compose：全仓无 View 布局、无 ViewBinding、无 Fragment。
        // 新增 XML 布局属于架构回归，verifyArchitecture 会拦下。
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = libs.versions.composeCompiler.get()
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    // material 只为了 themes.xml 的 Theme.Material3.* 父样式（启动窗口底色）；
    // 页面渲染全部走 Compose。去掉它需要同时换平台主题并真机验收，见 TASKS.md A-6。
    implementation(libs.google.material)
    implementation(libs.androidx.navigation.compose)

    // DataStore 偏好存储
    implementation(libs.androidx.datastore.preferences)

    // Jetpack Compose 套件
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.animation)

    // 图片异步加载 Coil
    implementation(libs.coil.compose)

    // 视频播放器 AndroidX Media3 (ExoPlayer)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.common)

    // 网络请求与 JSON (TVBox 协议支持)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)

    // 进程级服务都是 object + 显式 init（见 MobileBoxApp），没有 DI 框架参与：
    // 曾经挂在这里的 Hilt/KSP 在唯一注入点被删除后已是纯构建开销（D-9）。

    // JVM 单元测试：只测纯逻辑（时间格式、路由编解码、解析器、匹配算法）
    testImplementation(libs.junit)

    // 仪器化测试：跑在真机上，补 JVM 测不了的两类东西 —— 依赖 Android API 的解析
    // （android.util.Xml / Uri / gzip 流）与「点了界面还在不在」。命令见 engineering/RULES.md。
    // CI 不跑（runner 上没有设备），只做本地回归。
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(libs.okhttp.mockwebserver)
}

// ---------------------------------------------------------------------------
// 架构防回归闸门（机器可执行版；规则正文与理由见 engineering/RULES.md）
//
// 只收录「当前代码已经 100% 满足」的规则：闸门一旦引入就必须是绿的，否则会被
// 当成噪声关掉。每批治理删掉一类混乱后，就在这里补上对应规则并同步 RULES.md。
// ---------------------------------------------------------------------------
data class ArchitectureRule(
    val extension: String,
    val pattern: Regex,
    val message: String,
    val allowedPrefix: String? = null,
    val requiredPath: Regex? = null
)

val archRules = listOf(
    ArchitectureRule("kt", Regex("""import\s+androidx\.(fragment|leanback)\.|\bFragment\(\)"""),
        "禁止 Fragment / Leanback：单 Activity + Compose（R1）"),
    ArchitectureRule("kt", Regex("""import\s+androidx\.appcompat\.|import\s+com\.google\.android\.material\."""),
        "禁止 AppCompat / Material Views 导入（R2）"),
    ArchitectureRule("kt", Regex("""\bR\.(layout|menu|navigation)\."""),
        "禁止引用旧 UI 布局、菜单和导航资源（R3）"),
    ArchitectureRule("kt", Regex("""setContentView\s*\(|ViewBinding"""),
        "禁止 setContentView / ViewBinding（R3）"),
    ArchitectureRule("kt", Regex("""startActivityForResult\s*\("""),
        "使用 ActivityResultContracts，不用 startActivityForResult（R4）"),
    ArchitectureRule("xml", Regex("""android:focusable\s*=\s*"true""""),
        "禁止恢复旧 XML 焦点声明（R5）"),
    ArchitectureRule("kt", Regex("""\b(?:navigate|composable)\s*\(\s*(?:route\s*=\s*)?""""),
        "使用 ui/navigation/Routes.kt，不在跳转或目的地注册时手写路径（R10）"),
    ArchitectureRule("kt", Regex("""\bSimpleDateFormat\s*\(|%(?:02)?d:%02d"""),
        "日期与播放时间格式收敛到 core/format（R8）",
        allowedPrefix = "src/main/java/com/damon/mobilebox/core/format/"),
    ArchitectureRule("kt", Regex("""\bcom\.damon\.mobilebox\.ui\.\w"""),
        "数据层不能引用表现层（R12）",
        requiredPath = Regex("""src/[^/]+/(?:java|kotlin)/com/damon/mobilebox/data/.*""")),
    ArchitectureRule("kt", Regex("""\bcom\.damon\.mobilebox\.data\.(?:tmdb|watch)\b"""),
        "共享设置不能反向引用 TMDB 或观影数据（R13）",
        requiredPath = Regex("""src/[^/]+/(?:java|kotlin)/com/damon/mobilebox/data/settings/.*""")),
    ArchitectureRule("kt", Regex("""\bcom\.damon\.mobilebox\.data\.tmdb\b"""),
        "观影数据不依赖 TMDB 包，片名归一用 core/text（R14）",
        requiredPath = Regex("""src/[^/]+/(?:java|kotlin)/com/damon/mobilebox/data/watch/.*""")),
    ArchitectureRule("kt", Regex("""\bcom\.damon\.mobilebox\.data\.tvbox\b"""),
        "TMDB 元数据层不依赖采集源包，找源编排放 data/source（R15）",
        requiredPath = Regex("""src/[^/]+/(?:java|kotlin)/com/damon/mobilebox/data/tmdb/.*""")),
    // 只盯已经收敛成令牌的那几个色值：别处再写字面量，就等于把「改一处」变回「改七处」。
    ArchitectureRule("kt", Regex("""(?i)0xFF(?:111418|5A616B|EDF1F7|A9B2C0|1B2028|8E8E93)\b"""),
        "海报字色与语义色只在 ui/theme 定义，别处引用令牌（R16）",
        allowedPrefix = "src/main/java/com/damon/mobilebox/ui/theme/"),
    // B42 删掉 Hilt/KSP 之后补的闸门：进程级服务是 object + 显式 init，没有容器。
    // 有人想「顺手加个 @Inject」时，这里会在编译前失败，而不是悄悄把注解处理器装回来。
    ArchitectureRule("kt", Regex("""import\s+dagger\.|@HiltAndroidApp|@AndroidEntryPoint|@HiltViewModel|@Module\b|@Provides\b"""),
        "不使用依赖注入框架：进程级服务用 object + 显式 init（R17）"),
    // B45–B50 把 TMDB 包里的七份「TTL 只判不删」内存缓存收进 TmdbMemoryCache。
    // 内联的 `now - at < TTL` 就是那类缓存的指纹：它只决定「返不返回旧值」，
    // 不负责清理，也不设上限。冷却/熔断那类「未来时刻」比较写成 `>` 或 `>=`，不会被这条误伤。
    ArchitectureRule("kt", Regex("""SystemClock\.elapsedRealtime\(\)\s*-\s*[\w.]+\s*<"""),
        "有过期语义的内存缓存统一走 TmdbMemoryCache，不内联新鲜度判断（R18）",
        requiredPath = Regex("""src/[^/]+/(?:java|kotlin)/com/damon/mobilebox/data/tmdb/.*""")),
    // B52：条目唯一键 `mediaType:tmdbId` 曾在 21 处手写（去重、LazyColumn key、转场 seed、
    // 缓存索引）。改一处格式不会带动其余二十处，症状是「命中率莫名下降、列表滚动错位」这类
    // 很难归因的问题。定义只在 TmdbMeta.keyOf 一份。
    ArchitectureRule("kt", Regex("""\$\{[^}]{0,40}\.mediaType\}:\$\{[^}]{0,40}\.tmdbId\}"""),
        "条目唯一键只在 TmdbMeta.keyOf 定义，别处引用（R19）"),
    // B55：按压反馈曾在 14 处手写（MutableInteractionSource + collectIsPressedAsState +
    // animateFloatAsState(spring)），两档曲线、三种启用条件各写一遍。统一走 rememberPressScale。
    // 定义文件自身要豁免——它正是那段 animateFloatAsState。
    ArchitectureRule("kt", Regex("""targetValue\s*=\s*if\s*\([^)]*[Pp]ressed[^)]*\)\s*MotionTokens\.PressScale"""),
        "按压反馈统一走 rememberPressScale，不手写 collectIsPressedAsState + animateFloatAsState（R20）",
        allowedPrefix = "src/main/java/com/damon/mobilebox/ui/components/PressScale.kt"),
    // B56：播放器数据源（移动端 UA / 跨协议重定向 / 超时）曾在直播预览与播放器里各写一遍，
    // 一字不差。一处漏改的症状是「预览能播、点进去播不了」，最难归因。
    ArchitectureRule("kt", Regex("""DefaultHttpDataSource\.Factory\(\)"""),
        "播放器数据源统一走 ui/components/PlayerDataSources.kt（R21）",
        allowedPrefix = "src/main/java/com/damon/mobilebox/ui/components/PlayerDataSources.kt"),
    // B58：TMDB Key 的两个弹窗曾在主页/搜索页/设置页各装配一遍，其中一处读的是
    // TmdbRepository.hasBuiltInKey()（纯转发），另两处读 TmdbConfig.hasDefaultToken。
    // 锚定 `hasBuiltInDefault =`：定义处的参数声明不含等号，不会误报。
    ArchitectureRule("kt", Regex("""hasBuiltInDefault\s*="""),
        "TMDB Key 弹窗统一经 TmdbKeyDialogs 装配（R22）",
        allowedPrefix = "src/main/java/com/damon/mobilebox/ui/main/TmdbKeyDialogs.kt"),
    // B59：17sp + Bold 的标题曾在 11 处手写（首页三行、分类页、展开页、搜索结果、错误空态）。
    // 锚定 `fontSize = 17.sp` 这个唯一数值；`lineHeight = 17.sp` 是正文行高，不在管辖内。
    ArchitectureRule("kt", Regex("""fontSize\s*=\s*17\.sp"""),
        "17sp 标题统一走 AppTypography.title()，不手写字号与字重（R23）",
        allowedPrefix = "src/main/java/com/damon/mobilebox/ui/theme/Typography.kt")
)

val verifyArchitecture by tasks.registering {
    group = "verification"
    description = "扫描源码禁止项，防止已消除的架构混乱重新进入"
    val moduleDir = projectDir
    val sources = fileTree("src") {
        include("*/java/**/*.kt", "*/java/**/*.java", "*/kotlin/**/*.kt", "*/res/**/*.xml", "*/AndroidManifest.xml")
        exclude("test*/**", "androidTest*/**", "testFixtures/**")
    }
    val legacyViewResource = Regex("""src/[^/]+/res/(?:layout|menu|navigation)(?:-[^/]+)?/.*\.xml""")
    inputs.files(sources)
    doLast {
        val problems = mutableListOf<String>()
        for (src in sources.files.sorted()) {
            val path = src.relativeTo(moduleDir).invariantSeparatorsPath
            if (legacyViewResource.matches(path)) {
                problems += "$path:1  禁止恢复 XML 布局、菜单或导航资源（R3）"
            }
            val text = src.readText()
            // Java 与 Kotlin 共用旧 UI 导入/调用检查；路由仍以 Kotlin 为主。
            val kind = if (src.extension == "java") "kt" else src.extension
            archRules.filter { it.extension == kind && it.requiredPath?.matches(path) != false }.forEach { rule ->
                if (rule.allowedPrefix?.let(path::startsWith) != true) {
                    rule.pattern.findAll(text).forEach { hit ->
                        val line = text.take(hit.range.first).count { it == '\n' } + 1
                        problems += "$path:$line  ${rule.message}  →  ${hit.value.trim()}"
                    }
                }
            }
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "架构闸门未通过（${problems.size} 处），规则见 engineering/RULES.md：\n" +
                    problems.joinToString("\n") { "  $it" }
            )
        }
        logger.lifecycle("verifyArchitecture: 通过（${archRules.size} 条规则）")
    }
}

// 每次编译前先过闸门：规则被破坏时在几秒内失败，而不是等整包编译完。
tasks.named("preBuild") { dependsOn(verifyArchitecture) }
