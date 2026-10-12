# 本机构建环境

运行环境统一放在 `D:\RuntimeEnvironment`，源码放在 `D:\CodexWorkspace\PixelCard`。保留该目录原有 Git、mise、Node.js、AutoHotkey，不更改全局 PATH、默认 Java 或系统代理。

| 目录 | 内容 |
| --- | --- |
| Android/sdk | Android SDK、命令行工具、平台工具、Platform 36、Build Tools、模拟器及已有系统镜像 |
| Java/temurin-17.0.20.1 | 本项目使用的 JDK 17 |
| Gradle/gradle-8.13 | Gradle 8.13 解压分发包 |
| Gradle/cache | Gradle 用户缓存、Wrapper 分发包与依赖 |
| Archives/PixelCard | SDK 命令行工具、JDK、Gradle 安装归档及原校验文件 |
| Temp | Gradle JVM 的短路径临时目录 |
| GitHubCLI | 官方 GitHub CLI，登录由用户完成 |

本机 `local.properties`（不提交）：

```properties
sdk.dir=D\:/RuntimeEnvironment/Android/sdk
```

在项目根目录执行：

```powershell
.\scripts\Build.ps1
# 此电脑依赖下载需要本地代理时：
.\scripts\Build.ps1 -ProxyHost 127.0.0.1 -ProxyPort 10808
# 仅重新执行电脑上的单元测试：
.\scripts\Build.ps1 -Tasks ':app:testDebugUnitTest', ':uidlab:testDebugUnitTest', '--rerun-tasks'
```

脚本仅在当前构建进程设置 JAVA_HOME、GRADLE_USER_HOME 和 JAVA_TOOL_OPTIONS，退出时恢复。缓存中的 Gradle 本机代理配置为 127.0.0.1:10808；换电脑或停用代理时，应调整或删除 `Gradle/cache/gradle.properties` 的 systemProp 代理项。此配置不随 Git 发布。

默认任务编译主应用、隔离诊断包和仪器测试 APK，运行 JVM 测试与 Lint；不会连接 Pixel、安装 APK、授予特殊权限或运行仪器测试。使用其他目录可传入 `-RuntimeRoot`，使用其他 JDK 可传入 `-JavaHome`。其他电脑仍需在 local.properties 配置实际 SDK 路径。

SDK 包与依赖由官方 SDK Manager 和 Gradle 管理；Gradle Wrapper 固定分发 SHA-256。工具、缓存、安装归档、local.properties、原始设备诊断和 GitHub 登录凭据均不纳入源码仓库。
