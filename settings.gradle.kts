pluginManagement {
    repositories {
        maven { url = uri("https://maven.aliyun.com/repository/gradle-plugin") }
        maven { url = uri("https://maven.aliyun.com/repository/google") }
        maven { url = uri("https://maven.aliyun.com/repository/public") }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven { url = uri("https://maven.aliyun.com/repository/google") }
        maven { url = uri("https://maven.aliyun.com/repository/public") }
        google()
        mavenCentral()
    }
}

//  JVM 目标通过 compilerOptions.jvmTarget 指定，不使用 jvmToolchain(...)：
//  这样任何 >= 目标的 JDK（CI 的 Temurin 21、本地 JBR 25）都能构建，无需 toolchain resolver。

rootProject.name = "ledger-flow"
include(":app", ":hook", ":shared")
