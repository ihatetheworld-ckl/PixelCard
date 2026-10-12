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

## 0.2.0 · 用户要求前台手动使用

新增独立 PixelCard 测试卡，HostApduService 默认禁用，前台手动开始才启用本包组件与进程内两分钟授权。停止、离开实验室或 onPause 清除许可、禁用服务；返回不自动开始。等待时仅本窗口保持亮屏。无 setPreferredService、钱包角色请求、支付 AID、特殊权限或 OEM API 调用。

协议只提供私有测试 SELECT 与 8 字节挑战回显，绝不读取/发送实体卡 UID 或凭证。错误命令与过期许可拒绝；新许可/链路断开要求重新选择。实体卡详情明确显示尚不能模拟。

编译 `assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest`：BUILD SUCCESSFUL，55 秒。31 项 JVM 单元测试通过（原有 17 + 协议 14）；Lint 0 错误、5 提示（4 依赖更新，1 API 31 属性在较低系统被忽略；前台许可与 onPause 仍约束低版本）。PC/SC 读卡脚本语法检查通过，未连接外部读卡器执行。

0.2.0 已升级安装到 Pixel，原卡包保留；真实 Keystore 隔离回归 OK (1 test)。尚未验证 APDU 射频通信，不能宣称 UID / Classic / 校园门禁可用。

实机观察开始后本应用服务只注册 category=other 的私有测试 AID；默认支付服务仍为 Google Pay。自动化生命周期脚本在处理异步注销时序后通过手动停止、重复开始、后台注销、返回不自动开始。早期锁屏中断和立即查询产生的未稳定状态没有被计为成功。用户无第二台自有读卡设备，射频通信仍待验。

两分钟期限后检查测试服务已注销；当时手机已自动锁屏，因此不把它单独作为前台定时器作用的证明，精确期限由 APDU 许可单元测试覆盖。最终支付组件、钱包角色、NFC/Secure NFC/Observe Mode 与基线一致。测试包已卸载，原卡包保留。交付新增 deliverables/PixelCard-0.2.0-debug.apk；原 0.1.0 留存。

## 校园卡模拟后续 · 只读准备

用户要求继续开发校园卡模拟。只读审查实际 Android 17 NFC 框架，发现 emulateNfcTechnologyATag / nfcid1 候选；实际服务要求 WRITE_SECURE_SETTINGS，会改变控制器参数，不属于普通 HCE。没有授予权限或调用接口。读取到的 AOSP main OEM 类为 SystemApi，当前公共 SDK/文档契约及完整恢复未证实；API 37 下载包本次未找到，未伪装验证完成。

新增 CAMPUS_EMULATION_RESEARCH.md 与 UID_EXPERIMENT_PLAN.md，明确限定初始诊断权限申请，不授权控制器写入，并记录撤销和恢复条件。现有代码未变，构建/Lint 12 秒通过，主要检查使用缓存；未发布假校园卡模拟 APK。下一步依最初要求等待用户明确批准第三阶段特权诊断。

## 获批第三阶段只读诊断

用户批准独立包特权诊断，明确暂不修改 NFC 配置。新增 uidlab 模块（dev.pixelcard.uidlab / 0.1.1-diagnostics）、严格只读反射白名单、4 项安全测试和独立仪器测试。修正界面变量命名编译错误；仅对已批准的特殊权限 Manifest 元素标注 ProtectedPermissions 预期 Lint 例外，无全局错误忽略。最终构建 35 秒成功，Lint 0 错误/5 提示：PrivateApi 内部接口访问、缺少诊断图标、3 项文本本地化。PrivateApi 警告保留，接口成功访问不等于稳定公共 API。

最终 APK 在授权前、临时 WSS 后、撤销后运行同一 ProbeTest，三次 OK (1 test)。受保护的 OEM 读取接口成功，读取 8 项 RF 技术/频率参数和 4 项默认路由；候选模拟方法仅做签名查询，未调用。最终权限序列 false/true/false。NFC、安全 NFC、Observe Mode、技术掩码、Reader Mode、默认支付服务与基线相同，未做支付交易。

完整原 NFC-A 监听参数没有备份，真实恢复/UID 发射仍不能开始。测试包卸载；诊断包保留，已无特殊权限；正常 PixelCard 卡包不变。新增交付 APK、UID_DIAGNOSTIC_RESULTS.md 和脱敏三阶段报告。未执行配置写入、原始 NCI、反射模拟、校园认证或余额操作。

用户最后调整为仅进行项目开发，不连接 Pixel 测试。收到调整时临时权限已经撤销、隔离测试包已清理。之后未执行 ADB，仅整理项目并运行本地构建/单元测试。后续设备实验需用户重新明确要求，控制器写入仍未授权。

调整后在电脑重新执行 :app:testDebugUnitTest 与 :uidlab:testDebugUnitTest --rerun-tasks，48 项任务实际执行、26 秒通过。普通模块 31 项、诊断模块 4 项，总计 35 项 JVM 测试全部通过；没有连接设备。记录见 validation/local-regression。

## 运行环境迁移与 GitHub 发布准备

按用户要求将 SDK、Temurin JDK 17.0.20.1、Gradle 8.13、依赖缓存及安装归档从项目 .tools 迁移至 D:\RuntimeEnvironment。保留原有软件，不更改全局 PATH、默认 Java 或系统代理；更新本机 SDK 路径与构建脚本，新增 RUNTIME_ENVIRONMENT.md。旧 ADB 电脑服务占用少量工具文件，仅通过进程管理停止旧服务并校验迁移，没有连接设备或调用 ADB。

使用迁移后的环境重跑全部编译、JVM 测试、Lint 和测试 APK 编译：59 秒成功，158 项任务实际执行，35 项 JVM 测试通过。保留此前诊断模块的内部接口 Lint 提示；没有执行仪器测试或宣称新增实机验证。记录见 validation/runtime-migration。上传前私有路径及令牌/私钥模式检查通过；GitHub CLI 来自官方发布并核对官方 SHA-256，发布需完成用户浏览器登录。
