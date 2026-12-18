import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

/**
 * 高德 key 放在 local.properties（不进版本库）：`amap.key=你的key`。
 *
 * 没配也能编译、能装、能用 —— 只是「内置地图」会显示一段配置指引，
 * 详情页跳转外部地图不受影响。这样换电脑 / 重建 debug keystore 时不会整个工程卡住。
 */
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val amapKey: String = (localProps.getProperty("amap.key") ?: "").trim()

/**
 * 发布签名：证书和密码放在 rootProject 的 keystore.properties（已在 .gitignore 里）。
 *
 * 不用 debug 证书的原因：`~/.android/debug.keystore` 是**每台机器**首次构建时随机生成的，
 * 换电脑或重装 IDE 就换了一张证书，SHA1 跟着变，高德 key 立刻失效（地图白屏 + INVALID_USER_SCODE）。
 * 固定证书的 SHA1 一辈子不变，key 只需要登记一次。
 *
 * 文件不存在时不创建签名配置，release 产物退化成未签名 —— 换个环境 clone 下来
 * 至少 `assembleDebug` 和单测还能正常跑，不会因为缺别人机器的密码而整个构建失败。
 */
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

/**
 * 三种情况严格区分，别让「构建成功但产物未签名」这种事蒙混过去：
 *  1. keystore.properties 不存在 → 视为他人环境，release 保持未签名，不报错；
 *  2. 配置在但证书文件找不到 → 直接失败并说明路径，否则会静默产出 unsigned 包；
 *  3. 都在 → 正常签名。
 */
val hasReleaseKey: Boolean = run {
    if (!rootProject.file("keystore.properties").exists()) return@run false
    val name = keystoreProps.getProperty("storeFile")
    val cert = name?.takeIf { it.isNotBlank() }?.let { rootProject.file(it) }
        ?: throw GradleException("keystore.properties 缺少 storeFile")
    if (!cert.exists()) {
        throw GradleException("storeFile 指向的证书不存在：${cert.absolutePath}")
    }
    true
}

android {
    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    namespace = "com.chocay.lumigallery"
    compileSdk = 35

    // 纯逻辑单测（扫描/解析）里会碰到 android.util.Log：默认会抛「not mocked」，
    // 打开 returnDefaultValues 让它返回默认值，测试才能跑真实代码路径。
    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    defaultConfig {
        applicationId = "com.chocay.lumigallery"
        minSdk = 30
        targetSdk = 35
        // 版本号从 1.2.0 起只走最后一位：**修 bug 和小功能都 PATCH +1**（1.2.0 → 1.2.1 → 1.2.2），
        // MINOR/MAJOR 只留给真正的大改版，避免版本号越涨越夸张。
        // versionCode 与名字解耦，单独严格单调 +1（安装升级只认它）。
        versionCode = 10773
        versionName = "1.2.370"

        buildConfigField("String", "AMAP_KEY", "\"$amapKey\"")
        manifestPlaceholders["amapKey"] = amapKey

        // 只留 arm64-v8a：v7a 那份高德 so 有 8.8MB，而 2020 年后的机器全是 64 位。
        // 代价是 32 位老机器装不上（会提示「与设备不兼容」），这是明确取舍。
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    buildTypes {
        release {
            // R8：删无用代码 + 混淆 + 资源瘦身。Compose/Kotlin 项目收益很大（20MB dex → 几 MB）
            isMinifyEnabled = true
            isShrinkResources = true
            // 缺 keystore.properties 时保持未签名，不阻断构建
            if (hasReleaseKey) signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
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
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}")
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.foundation:foundation")
    // 页面转场（AnimatedContent / fade / slide）。material3 会传递带进来，
    // 但直接依赖更稳：哪天 material3 换了依赖树，这里不会莫名编译不过。
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.exifinterface:exifinterface:1.4.0")

    // Coil：万级相册缩略图专用双档缓存（RGB_565 + 200MB 磁盘池 + MediaStore loadThumbnail）
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-video:2.7.0")

    // 高德 3D 地图：只为「内置地图」这一个页面。跳转外部 App 不需要它
    implementation("com.amap.api:3dmap:9.8.3")
    // 高德搜索：详情页把经纬度逆地理编码成地名（「地点」那一行）。
    // 和 3dmap 共用同一份 key / 隐私合规接口；不集成地图也能单独用。
    implementation("com.amap.api:search:9.7.1")

    testImplementation("junit:junit:4.13.2")
}
