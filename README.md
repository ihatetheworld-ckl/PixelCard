# PixelCard · 0.2.0

独立 Android NFC 元数据读卡器与本地加密卡包，面向 Pixel 9 Pro，Kotlin / Compose / Material 3。并非 Google Wallet 或校园发卡方产品。

## 当前功能

- 前台 Reader Mode，自动获取 UID（保留原字节顺序与前导零）、技术列表、NfcA ATQA / SAK。
- Android 报告 MifareClassic 时显示扇区数与容量。只有 SAK 特征时标注“疑似”，容量为标称值，不确认芯片真实性。
- 卡片命名、卡片封面、多卡查看、删除、清空；扫描结果需主动保存。
- Android Keystore AES-256-GCM 加密整个卡包（含 UID / 名称），AtomicFile 提交；无网络权限、无账户、无备份。
- 六个页面：我的卡包、添加 NFC 卡、卡片详情、模拟实验室、设备兼容性检测、设置与隐私。

不认证或读取受保护扇区，不提供钥匙导入、写卡、校园门禁模拟或特殊权限实验。实体卡模拟仍不可用。

0.2.0 增加独立的前台测试 HCE 卡：打开模拟实验室 → 手动开始 → 等待自有读卡器；停止、离开、切后台或两分钟超时后停止。保留 Google Wallet 为默认钱包；无支付 AID 或前台钱包优先服务请求。状态“支持测试用 HCE”不代表已通过射频验证。协议及自有读卡器脚本见 [HCE_TESTING.md](HCE_TESTING.md)。

## 构建

JDK 17（推荐维护版本）、Android SDK Platform 36、Build Tools 36.0.0；minSdk 28 / targetSdk 36。可在 Android 17 上安装，但未完成 API 37 真机验证。

将 SDK 路径放入未提交的 `local.properties`：`sdk.dir=D\:/YourAndroidSDK`。Windows：

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest
```

应用 APK：`app/build/outputs/apk/debug/app-debug.apk`；交付副本见 `deliverables/`。测试 APK 不能替代应用 APK。

本机工具已迁移至 `D:\RuntimeEnvironment`，不提交到 Git。使用 `scripts/Build.ps1` 自动选用迁移后的 JDK、Gradle 缓存和短临时目录；SDK 路径由未提交的 `local.properties` 指定。布局及复现说明见 [RUNTIME_ENVIRONMENT.md](RUNTIME_ENVIRONMENT.md)。换电脑需自行配置 SDK。构建过程需要网络下载依赖，应用运行不需要网络。

## 使用

安装 Debug APK（由用户在系统安装器中确认）→ 添加 NFC 卡 → 将实体卡靠近背部 → 查看元数据 → 命名并保存。离开读卡页后再使用 Google Wallet。无需将 PixelCard 设置为默认钱包。

删除单卡重新加密卡包；清除全部数据同时删除 Keystore 密钥。卸载会删除私有数据，禁用备份。无法解密时保留原文件并阻止新扫描覆盖，用户可确认清除后重建。

本版本没有应用锁，解锁手机后能查看卡片详情。Keystore 不保证每个设备均使用 StrongBox；不声称防御已解锁设备上拥有系统权限的攻击者。

## 验证范围

参阅 [DEVELOPMENT_LOG.md](DEVELOPMENT_LOG.md)、[TEST_PLAN.md](TEST_PLAN.md)。第一阶段已在 Pixel 9 Pro / Android 17 验证 Classic 1K 元数据、保存重载及 Reader Mode 生命周期；0.2.0 已通过 31 项 JVM 测试、Lint 和实机 Keystore 回归。校园门禁、UID 发射、HCE 射频通信及 Google Wallet 交易未验证，不能据此声称“刷卡成功”。

协议与权限结论见 [NFC_COMPATIBILITY.md](NFC_COMPATIBILITY.md)；安全边界见 [SECURITY.md](SECURITY.md)；后续见 [ROADMAP.md](ROADMAP.md)。

## 隔离只读诊断包

`uidlab` 是独立应用 dev.pixelcard.uidlab，与正常卡包隔离。用户批准后已完成短时 WRITE_SECURE_SETTINGS 诊断并撤销权限；没有修改 NFC 配置或调用 UID 模拟。诊断 APK：deliverables/PixelCard-UIDLab-0.1.1-debug.apk，不是校园卡模拟 APK。结果见 [UID_DIAGNOSTIC_RESULTS.md](UID_DIAGNOSTIC_RESULTS.md)。单独构建：`gradlew.bat :uidlab:assembleDebug :uidlab:testDebugUnitTest :uidlab:lintDebug`。

用户现已重新要求连接 Pixel 开发，恢复普通安装和只读设备验收；这不扩大此前特权诊断授权至 NFC 配置写入。`RunUidReadOnlyDiagnostics.ps1` 会授予特殊权限，不能因普通设备调试而直接运行。

0.3.0 新增 [合法已知密钥单块只读诊断](AUTHORIZED_READ_DIAGNOSTICS.md)，密钥与结果均不持久化。APK 见 deliverables/PixelCard-0.3.0-debug.apk。完整校园卡复制及模拟尚未实现，不能把数据读取或界面状态当作刷卡成功。

0.4.0 应用户新增授权范围加入 [10 个公开候选认证](PUBLIC_KEY_TESTING.md)，仅对所选卡片一个扇区的 Key A 做有限认证，不读数据块；支持进度、取消、匹配/断链/超时停止。APK：deliverables/PixelCard-0.4.0-debug.apk。没有实现无限穷举或完整校园卡模拟。
