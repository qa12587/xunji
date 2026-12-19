plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.xunji.note"
    compileSdk = 37
    compileSdkMinor = 2
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "com.xunji.note"
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    // 构建环境里的 NDK llvm-strip / llvm-objcopy 是 x86_64 ELF，在本机（proot）起不来 ——
    // 一跑 stripReleaseDebugSymbols 就 "starting process ... llvm-strip" 直接失败。
    // 保留这些 .so 的调试符号 = AGP 不再调外部 strip 工具。
    // 代价可以忽略：整个 App 只有 4 个 .so（androidx.graphics.path，每个 7-10KB）。
    packaging {
        jniLibs {
            keepDebugSymbols += "**/*.so"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        // 日志/崩溃报告里要写版本号，所以生成 BuildConfig
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/DEPENDENCIES")
        }
    }

    lint {
        abortOnError = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21
    }
}

dependencies {
    implementation("androidx.activity:activity-compose:1.13.0")
    // 指纹 / 人脸解锁系统提示（androidx 官方封装，国产 ROM 兼容性好）。
    // 注意：它依赖 androidx.fragment，且宿主必须是 FragmentActivity —— 请求码冲突的绕过处理见 MainActivity。
    implementation("androidx.biometric:biometric:1.2.0-alpha05")
    // 显式把 fragment 提到 1.8.9：biometric 默认拖的是 1.2.5，那个老版本的 FragmentActivity
    // 只接受低 16 位请求码，会和 androidx.activity 1.13 的大随机码冲突 → 相册/文件选择器闪退。
    // 1.8.9 已删除该限制（onActivityResult / onRequestPermissionsResult 都只调 super）。
    implementation("androidx.fragment:fragment:1.8.9")

    implementation("top.yukonga.miuix.kmp:miuix-ui-android:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-preference-android:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-nav-android:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol-android:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-squircle-android:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-blur-android:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-glass-android:0.9.5-rc06")

    // 材质与渐进模糊：与 Pexiov（Rinrroy）同一套上游库
    //   softglass —— 柔光/液态/清透磨砂/无材质四档的玻璃渲染引擎（采样、折射、模糊金字塔）
    //   nexioui   —— ProgressiveBlurTopBar（默认样式 AGSL / COUI 样式两遍可变半径高斯）与材质门面
    implementation("com.github.HaoZai000.SoftGlass:softglass:0.1.9")
    implementation("com.github.HaoZai000.NexioUI:nexioui:0.1.11")

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
