# PixelCard · 第一阶段

独立 Android NFC 元数据读卡器与本地加密卡包，面向 Pixel 9 Pro，Kotlin / Compose / Material 3。并非 Google Wallet 或校园发卡方产品。

## 当前功能

- 前台 Reader Mode，自动获取 UID（保留原字节顺序与前导零）、技术列表、NfcA ATQA / SAK。
- Android 报告 MifareClassic 时显示扇区数与容量。只有 SAK 特征时标注“疑似”，容量为标称值，不确认芯片真实性。
- 卡片命名、卡片封面、多卡查看、删除、清空；扫描结果需主动保存。
- Android Keystore AES-256-GCM 加密整个卡包（含 UID / 名称），AtomicFile 提交；无网络权限、无账户、无备份。
- 六个页面：我的卡包、添加 NFC 卡、卡片详情、模拟实验室、设备兼容性检测、设置与隐私。

本阶段不认证或读取受保护扇区，不提供钥匙导入、写卡、校园门禁模拟、HCE 服务或特殊权限实验。兼容性页只展示本机系统特征，不把 HCE 特征视为验证通过。模拟状态默认“未检测”。

## 构建

JDK 17（推荐维护版本）、Android SDK Platform 36、Build Tools 36.0.0；minSdk 28 / targetSdk 36。可在 Android 17 上安装，但未完成 API 37 真机验证。

将 SDK 路径放入未提交的 `local.properties`：`sdk.dir=D\:/YourAndroidSDK`。Windows：

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest
```

应用 APK：`app/build/outputs/apk/debug/app-debug.apk`；交付副本见 `deliverables/`。测试 APK 不能替代应用 APK。

本次工具隔离在开发工作目录 `.tools/`，不提交到 Git。迁移到 D 盘后 `local.properties` 仍指向该实际 SDK；换电脑需自行配置 SDK。构建过程需要网络下载依赖，应用运行不需要网络。

## 使用

安装 Debug APK（由用户在系统安装器中确认）→ 添加 NFC 卡 → 将实体卡靠近背部 → 查看元数据 → 命名并保存。离开读卡页后再使用 Google Wallet。无需将 PixelCard 设置为默认钱包。

删除单卡重新加密卡包；清除全部数据同时删除 Keystore 密钥。卸载会删除私有数据，禁用备份。无法解密时保留原文件并阻止新扫描覆盖，用户可确认清除后重建。

本版本没有应用锁，解锁手机后能查看卡片详情。Keystore 不保证每个设备均使用 StrongBox；不声称防御已解锁设备上拥有系统权限的攻击者。

## 验证范围

参阅 [DEVELOPMENT_LOG.md](DEVELOPMENT_LOG.md)、[TEST_PLAN.md](TEST_PLAN.md)。17 项 JVM 单元测试、Lint 和最终 APK 构建通过；已安装到 Pixel 9 Pro / Android 17，真实 Keystore 仪器测试通过。实卡读取到 Classic 1K、4 字节 UID、ATQA/SAK、16 扇区/1024 字节，保存并重启后重载正常；前台/后台 Reader Mode 启停及钱包基线未变已检查。未测试校园门禁或 Google Wallet 交易，不能据此声称“刷卡成功”。

协议与权限结论见 [NFC_COMPATIBILITY.md](NFC_COMPATIBILITY.md)；安全边界见 [SECURITY.md](SECURITY.md)；后续见 [ROADMAP.md](ROADMAP.md)。
