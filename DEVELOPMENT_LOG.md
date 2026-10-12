# 开发记录 · 2026-10-12

## 第一阶段交付内容

Kotlin / Compose / Material 3 Android 项目与 Gradle Wrapper（8.13，官方 SHA-256 固定），AGP 8.13.2，Kotlin 2.2.21，compile/target SDK 36，minSdk 28。实现前台 NFC 元数据读取、六页界面、命名保存、多卡查看、删除/清空和 Keystore 加密卡包。

协议判定谨慎：MifareClassic 由技术接口确认；仅 SAK=08 的 NFC-A 卡标记“疑似 1K”，标称容量不等于实测。没有 connect / authenticate / transceive / 写卡或模拟服务。

## 构建与调试

- 原电脑仅有 Java 17.0.2 和 Git；项目目录下载官方 Android SDK、Gradle 与独立 Temurin JDK 17.0.20.1，没有更改全局 JDK。
- Java Windows AF_UNIX 的默认临时路径导致 loopback 错误，通过仅当前进程的 JAVA_TOOL_OPTIONS 指定短项目临时目录解决。构建依赖使用电脑已有本地代理，仅项目构建缓存配置；不更改手机。
- 第一次构建过程中调整了测试存储隔离，导致应用类与测试类编译时版本不一致；统一源码后重新编译通过。Lint 发现 Windows SDK 路径转义错误，已修正，未使用 baseline 隐藏错误。
- 补充 Android 12+ 云备份/设备迁移排除规则，避免旧 allowBackup 行为差异。
- 最终 `gradlew.bat --no-daemon assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest`：BUILD SUCCESSFUL，46 秒。
- 17 项 JVM 单元测试全部通过：UID/卡型 7、固件证据解析 3、AES-GCM 7。Lint 0 错误、4 项依赖更新提示。见 `validation/`。
- AAPT 验证 APK 权限：NFC，以及 AndroidX 自动生成的本包专用 signature 级动态接收器权限；无 INTERNET / WRITE_SECURE_SETTINGS。

## 实际设备证据

用户随后授权设备调试。只读 ADB 识别 Pixel 9 Pro / caiman，Android 17 / API 37，CP3A.260905.009。厂商 ST HAL 配置的 `st54l_fw.bin` / `st54l_conf.bin` 指向 ST54L 系列，不是公共 API 直接读取芯片 ID。固件目录不可读，未提升权限。

系统声明 NFC、HCE、HCE-F、eSE 与 com.nxp.mifare；后者是特征名，不等于 NXP 芯片。基线默认支付服务为 Google Play services 的 Google Pay，NFC=on，Secure NFC=false，Observe Mode=false。

Debug APK 和隔离测试 APK 已安装到 Pixel。Android 仪器测试 `VaultStoreTest`：OK (1 test)，真实 Keystore 加密/重载、密文随机、篡改拒绝及清除测试文件/密钥通过。测试使用独立存储名，不修改正式卡包。

首页启动成功并目视检查截图；安装后的 NFC/安全 NFC/Observe Mode/默认支付服务与基线一致。早期页面操作被自动锁屏打断，未将这些尝试计为成功；用户再次解锁后继续完成验证。

用户实际贴卡并保存，详情显示 MIFARE Classic 1K、4 字节 UID（报告隐藏值）、ATQA 0400（API 原始顺序）、SAK 08、MifareClassic 与 NfcA 技术、16 扇区、1024 字节。没有认证或读取扇区内容。强制停止并重新启动应用后仍能查看该卡及详情，确认真实卡片加密保存/重载有效。

NFC 服务验证：添加页前台 flags=143、mEnableReader=true、mTechMask=15；离开页面 flags=0、默认掩码恢复。切到后台同样 mEnableReader=false；返回添加页可恢复读卡，最终退出后 mEnableReader=false、mTechMask=default。默认支付组件与钱包角色仍为 Google Play services / Google Pay；NFC、Secure NFC、Observe Mode 与基线一致。未进行真实 Wallet 付款，不能把状态相同当作交易共存成功。

独立仪器测试包已卸载，保留 PixelCard 和用户保存的实体卡元数据，最终停留于卡包并释放读卡模式。没有授予特殊权限或修改持久系统配置。

## 尚未验证

受保护扇区读取、真实终端 UID 发射、APDU 射频通信、MIFARE Classic 模拟、Wallet 实际支付和特殊权限实验。没有 Root / Bootloader / 特殊权限授予 / 持久系统配置改动。实卡元数据并未与另一独立读卡器比对，当前证据来自手机 Android NFC API。

## 交付位置

`D:\CodexWorkspace\PixelCard`：Git 仓库、源码、所需文档、验证记录和 `deliverables/PixelCard-0.1.0-debug.apk`。SHA-256 见 deliverables/SHA256SUMS.txt。开发工具缓存不进 Git，实际 SDK 路径由 local.properties 指定。
