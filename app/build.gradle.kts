import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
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

    // Hilt 核心注入库与 KSP 编译器
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
}

// ---------------------------------------------------------------------------
// 架构防回归闸门（机器可执行版；规则正文与理由见 engineering/RULES.md）
//
// 只收录「当前代码已经 100% 满足」的规则：闸门一旦引入就必须是绿的，否则会被
// 当成噪声关掉。每批治理删掉一类混乱后，就在这里补上对应规则并同步 RULES.md。
// ---------------------------------------------------------------------------
val archRules = listOf(
    // kind: 只对文件名后缀生效（kt = Kotlin 源码，xml = 资源与清单）
    Triple("kt", Regex("""import\s+androidx\.(fragment|leanback)\.|\bFragment\(\)"""),
        "禁止 Fragment / Leanback：单 Activity + 纯 Compose（RULES R1）"),
    Triple("kt", Regex("""import\s+androidx\.appcompat\.|import\s+com\.google\.android\.material\."""),
        "禁止引入 View 体系库：Compose 之外没有第二套 UI 栈（RULES R2）"),
    Triple("kt", Regex("""\bR\.(layout|menu|navigation|id|drawable|color)\."""),
        "禁止引用 XML 视图资源：界面全部由 Compose 构建（RULES R3）"),
    Triple("kt", Regex("""setContentView\s*\(|ViewBinding"""),
        "禁止 setContentView / ViewBinding：Activity 只做 setContent（RULES R3）"),
    Triple("kt", Regex("""startActivityForResult\s*\("""),
        "禁止废弃 API startActivityForResult：改用 ActivityResultContracts（RULES R4）"),
    Triple("kt", Regex("""navigate\s*\(\s*""""),
        "禁止手写路由字符串：一律用 ui/navigation/Routes.kt 的类型化构造（RULES R10）"),
    Triple("xml", Regex("""android:focusable\s*=\s*"true""""),
        "禁止 D-pad 焦点导航：交互只允许触控（RULES R5）")
)

val verifyArchitecture by tasks.registering {
    group = "verification"
    description = "扫描源码禁止项，防止已消除的架构混乱重新进入"
    val moduleDir = projectDir
    val scanRoots = listOf(
        file("src/main/java"),
        file("src/main/res"),
        file("src/main/AndroidManifest.xml")
    )
    inputs.files(scanRoots.filter { it.exists() })
    doLast {
        val problems = mutableListOf<String>()
        scanRoots.filter { it.exists() }.forEach { root ->
            root.walkTopDown()
                .filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }
                .forEach { src ->
                    val text = src.readText()
                    archRules.filter { it.first == src.extension }.forEach { (_, pattern, message) ->
                        pattern.findAll(text).forEach { hit ->
                            val line = text.substring(0, hit.range.first).count { it == '\n' } + 1
                            problems += "${src.relativeTo(moduleDir)}:$line  $message  →  ${hit.value.trim()}"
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
