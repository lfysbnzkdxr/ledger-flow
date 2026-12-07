plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "io.github.lfysbnzkdxr.ledgerflow.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.lfysbnzkdxr.ledgerflow.app"
        minSdk = 23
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
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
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
    implementation(project(":shared"))

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation(libs.androidx.core.ktx)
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

    // 官方 Miuix：悬浮下拉/遮罩/主题来自官方库；不改动 Kotlin/AGP/Compose BOM 版本。
    // 注：Miuix 会传递引入 material3-window-size-class（仅 WindowSizeClass 工具类，
    // 不含 MaterialTheme / 不覆盖 LocalIndication）；为保持官方库内部布局完整，不做 exclude。
    implementation(libs.miuix.ui)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.icons)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
