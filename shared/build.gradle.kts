plugins {
    alias(libs.plugins.kotlin.jvm)
}

// shared 是纯 Kotlin JVM 领域内核，不含 Android 依赖。
// app 与 hook 都依赖它，保证金额规则与事件协议完全一致。

kotlin {
    jvmToolchain(17)
}

dependencies {
    testImplementation(kotlin("test"))
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
