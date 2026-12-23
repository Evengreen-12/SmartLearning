import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Release 签名信息来自本地 keystore.properties（已在 .gitignore 中排除，不进入版本库）
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.zhixing.smartlearning"
    compileSdk = 35
    buildToolsVersion = "34.0.0"

    lint {
        // targetSdk=30 是课程设计要求（目标 Android 11 / 模拟器 API 30），
        // 不面向 Google Play 上架，因此关闭“目标版本过期”这一商店策略检查。
        disable += "ExpiredTargetSdkVersion"
        // 存在未修复的历史告警时只报告不中断，真正的 error 仍会失败
        abortOnError = true
    }

    defaultConfig {
        applicationId = "com.zhixing.smartlearning"
        // 项目目标版本：Android 11 (API 30)
        minSdk = 30
        targetSdk = 30
        versionCode = 7
        versionName = "1.3.1"

        // 后端 Base URL 唯一配置点（勿在其他文件重复硬编码）。
        // 默认：模拟器访问宿主机 Tomcat（10.0.2.2:8080）。
        // 切换共享联调模式（真机连同一后端）无需改业务代码，构建时覆盖即可：
        //   ./gradlew assembleDebug -PapiBaseUrl=http://192.168.1.100:8080/
        // 或在 gradle.properties 中设置 apiBaseUrl=...
        val apiBaseUrl = (project.findProperty("apiBaseUrl") as? String)
            ?.trim()?.takeIf { it.isNotEmpty() }
            ?: "http://10.0.2.2:8080/"
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")

        // 直播后端（server-live，Spring Boot）地址唯一配置点，默认模拟器访问宿主机 8081
        val liveApiBaseUrl = (project.findProperty("liveApiBaseUrl") as? String)
            ?.trim()?.takeIf { it.isNotEmpty() }
            ?: "http://10.0.2.2:8081/"
        buildConfigField("String", "LIVE_API_BASE_URL", "\"$liveApiBaseUrl\"")
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            // 正式包开启 R8 代码压缩与资源压缩，规则见 proguard-rules.pro
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("release")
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
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // Compose BOM 统一管理 Compose 相关依赖版本
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)

    // 网络请求：Retrofit + OkHttp + Gson
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.gson)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)

    // Media3：视频播放
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.ui)

    // ZEGO Express SDK：直播推拉流
    implementation(libs.zego.express.video)

    // Room：本地学习进度缓存
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
