plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.github.lfysbnzkdxr.ledgerflow.hook"
    compileSdk = 37

    defaultConfig {
        minSdk = 23
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":shared"))
    // Xposed / libxposed API 仅 compileOnly：模块运行时由 Hook 框架提供
    compileOnly("de.robv.android.xposed:api:82")
}
