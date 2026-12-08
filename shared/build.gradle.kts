plugins {
    alias(libs.plugins.kotlin.jvm)
}

// shared 是纯 Kotlin JVM 领域内核，不含 Android 依赖。
// app 与 hook 都依赖它，保证金额规则与事件协议完全一致。

kotlin {
    // CI 与本地构建统一使用 JVM 21 目标（Miuix 0.9.4 内联字节码为 JVM 21）。
    // 用 compilerOptions.jvmTarget 而不是 jvmToolchain(21)：后者要求本机恰好装有
    // JDK 21 toolchain，JBR 25 或其他更高版本无法直接满足；jvmTarget 只决定字节码
    // 目标版本，任何 >=21 的 JDK（含 CI 的 Temurin 21、本地 JBR 25）都能编译。
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

dependencies {
    testImplementation(kotlin("test"))
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}
