# Bookkeeping — 项目骨架

一个无账号、本地优先、纯手动记账的 Android App（Android 16/17）。

## 模块结构（一个仓库，两个产物）

```
bookkeeping/
├── settings.gradle.kts          # include(:app, :hook, :shared)
├── gradle/libs.versions.toml    # 共享版本目录
├── gradlew.bat                  # 本机 Gradle 启动器（指向 E:\gradle-home 的 9.6.1）
├── shared/                      # 纯 Kotlin JVM：领域内核 + 跨产物协议
│   ├── Money.kt                 # 金额值对象（Long 分）
│   ├── PayEvent.kt              # Hook ↔ App 事件契约
│   └── LedgerRules.kt           # 领域不变量（纯函数、可单测）
├── app/                         # 产物①：主 App（Kotlin + Compose + Room + SQLCipher）
│   ├── domain/                  # 领域模型 + Repository 接口（UI→DAO 防腐边界）
│   ├── data/db/                 # Room Entity / DAO / 加密数据库
│   ├── data/bridge/             # Hook 事件入口（signature 权限，首版预留）
│   ├── theme/                   # 皮肤抽象（见下）
│   └── MainActivity.kt          # 首屏 + enableEdgeToEdge
├── hook/                        # 产物②：Xposed Hook 模块（首版空骨架）
    ├── AndroidManifest.xml      # xposedmodule 元数据
    ├── assets/xposed_init       # 入口声明
    └── BookkeepingHook.kt       # 空实现（只读，不 Hook 任何目标）
```

## 技术栈（已锁定）

| 项 | 版本 | 说明 |
|---|---|---|
| Kotlin | 2.4.10 | 与 Hook 模块同源 |
| AGP | 9.3.0 | Android Gradle Plugin |
| Gradle | 9.6.1 | 本机已安装，无需下载 |
| Compose BOM | 2025.11.00 | Material 3 |
| Room | 2.7.1 | + KSP 2.3.12 |
| SQLCipher | 4.21.0 | 16KB page size 合规 |
| JDK | 17 | |
| compileSdk / targetSdk | 37 / 36 | Android 17 / 16 |

## 皮肤/主题架构（为全局皮肤切换预留）

`app/theme/` 的设计目标：**新增皮肤时零业务改动**。

- `SkinDefinition`：皮肤接口。定义 colorScheme / typography / shapes / tokens / 支持的效果能力。
- `SkinTokens`：扩展 token（圆角、悬浮、强调色），业务组件只依赖它。
- `SurfaceEffect`：能力标记（BLUR / LIQUID_GLASS）。业务只声明"我需要什么效果"，皮肤决定如何实现；不支持时自动降级，业务层不写具体模糊/玻璃代码。
- `SkinHost`：唯一宿主，注入 `LocalSkin`。切换皮肤 = 替换 `SkinDefinition` 实例，全树重组。
- `SkinCatalog`：注册表（单一事实源）。新增皮肤 = 实现接口 + 注册一行。

首版只实现 `MaterialSkin`。后续 Miuix / 液态玻璃 / 主题包按此接口扩展。

## 构建与验证

```bat
:: 编译全部模块
.\gradlew.bat :shared:build :app:assembleDebug :hook:assembleDebug --no-daemon

:: 运行领域单测
.\gradlew.bat :shared:test --no-daemon
```

产物：
- `app/build/outputs/apk/debug/app-debug.apk`（主 App）
- `hook/build/outputs/aar/hook-debug.aar`（Hook 模块，首版空）

**已验证**（2026-12-03）：
- 三模块全部编译通过
- 领域单测 5/5 通过
- APK 内全部 8 个 native `.so`（4 ABI × 2 库）的 `PT_LOAD` 对齐均为 16384（16KB 合规）

## 说明

- 文档目录：`docs/product/`（产品）、`docs/architecture/`（架构/质量）
- 测试与报告：`qa/reports/`、`qa/checklists/`、`qa/scripts/`（**测试文件禁止放根目录**）
- 首版功能范围见 [首版极简PRD](docs/product/首版极简PRD.md)
- 技术选型依据见 [技术方案与开源调研报告](docs/architecture/技术方案与开源调研报告.md) §2.0
- 开发目标与验收标准见 [开发目标与验收标准](docs/architecture/开发目标与验收标准.md)
- 测试策略与目录规范见 [测试策略与目录规范](docs/architecture/测试策略与目录规范.md)
- 本仓库未使用 git（工作区未初始化版本控制）；`.gradle/`、`build/` 等构建产物为本地生成
