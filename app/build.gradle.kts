plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "io.github.lfysbnzkdxr.ledgerflow.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.lfysbnzkdxr.ledgerflow.app"
        // miuix-blur 需要 API 33；以真机最低系统为准，不做 overrideLibrary 强压
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // 仅 debug 构建：跳过生物锁 UI gate，便于自动化真机测试。release 恒为 false。
            buildConfigField("boolean", "SKIP_BIOMETRIC_GATE", "true")
        }
        release {
            isMinifyEnabled = true
            buildConfigField("boolean", "SKIP_BIOMETRIC_GATE", "false")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        // Miuix 0.9.4 内联字节码为 JVM 21；AGP 要求 Java/Kotlin target 一致，故同为 21（需 JDK 21+ 构建）
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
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

kotlin {
    compilerOptions {
        // Miuix 0.9.4 内联字节码为 JVM 21，Kotlin 编译目标必须一致
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

dependencies {
    implementation(project(":shared"))

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.navigation.compose)

    // Room + SQLCipher：16KB 合规（sqlcipher-android 4.21.0 已验证支持）
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.sqlite)
    implementation(libs.sqlcipher.android)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.biometric)

    // 官方 Miuix 0.9.4：主题/悬浮下拉/NavDisplay 转场/Pager 弹簧手势/液态玻璃。
    // 注：Miuix 传递引入 material3-window-size-class（仅 WindowSizeClass 工具类，
    // 不含 MaterialTheme / 不覆盖 LocalIndication）；为保持官方库内部布局完整，不做 exclude。
    implementation(libs.miuix.ui)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.icons)
    implementation(libs.miuix.nav)
    implementation(libs.miuix.blur)
    implementation(libs.kotlinx.serialization.json)

    // Hilt 依赖注入（替代手写 AppContainer）
    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // Compose UI test artifacts; versions come from the Compose BOM applied above.
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
