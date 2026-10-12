# 校园卡模拟可行性复核 · 2026-10-12

本次仅进行只读系统查询、本机静态接口审查与公开资料研究。未授予特殊权限、未调用模拟接口、未改 NFC 配置、未访问校园终端。现有应用仍为 0.2.0 测试 HCE，不是校园卡模拟器。

以上是授权前的静态审查记录。后续用户已明确批准隔离特权只读诊断，临时授予权限并已撤销；未改 NFC 配置。新增实机结果见 [UID_DIAGNOSTIC_RESULTS.md](UID_DIAGNOSTIC_RESULTS.md)。

## 新发现：实际设备存在 NFC-A 模拟候选接口

用户 Pixel 9 Pro / Android 17 / API 37 / CP3A.260905.009 的 `/apex/com.android.nfcservices/javalib/framework-nfc.jar` 包含：

```text
android.nfc.NfcOemExtension.emulateNfcTechnologyATag
(boolean enable, byte bitFrameSdd, byte platformConfig,
 byte selInfo, byte[] nfcid1, byte rats, byte[] histBytes) -> int
```

参数名与签名来自本机 DEX 静态元数据；从未调用此方法。存在 nfcid1 参数，是继续研究 UID 模拟的实质线索，不能被解释为已经发射指定 UID、支持 Classic 认证或通过校园门禁。

实际服务包是 `com.google.android.nfc` 的 NfcNciApexGoogle@372038320；`com.android.nfc` 指向迁移包，不能只分析迁移包便宣称没有接口。

静态检查实际服务 `NfcService.NfcAdapterService.emulateNfcATag`，发现它先调用 enforceAdminPermissions；该检查明确要求 WRITE_SECURE_SETTINGS，然后执行发现模式/控制器配置处理与路由应用。它不只是应用内 UI 或 APDU 状态变化，可能暂时影响全机 NFC。

## 接口发布状态与恢复边界

- 已安装的公共 SDK 36 不包含 NfcOemExtension；本次 sdkmanager 未找到 `platforms;android-37`，因此不能声称已验证 API 37 公共 SDK 的可编译契约。这不证明所有 SDK 渠道都没有 API 37。
- 读取到的 AOSP main 类声明为 `@hide` / `@SystemApi`，并带 feature flag；本次获取的 main 源码没有上述同名模拟方法。设备符号的 Java PUBLIC 可见性不是“对普通第三方应用公开、稳定、受支持”的证明。
- 设备 DEX 对候选方法标有 SDK/TEST-API；这种内部标记同样不替代公开开发文档或运行权限验证。不做 hidden-API 豁免、系统签名伪装或 Binder 权限绕过。
- 方法有 enable=false 的停用分支。但一次静态阅读不能证明它恢复所有此前监听参数、路由、Observe Mode 与 eSE 状态。尚未取得完整控制器基线与恢复验证，禁止将“调用 false”宣称为完整恢复。

## 为什么仍不能宣称“校园卡模拟已实现”

实卡已确认是 Classic 1K，UID 为 4 字节。尚不知道学校终端只比对 UID，还是执行 Classic 扇区认证。UID-only 即使成功，也不能满足后一种终端；更不能复制校园余额或支付凭证。

ST 官方资料列出 ST54L 卡模拟与 MIFARE Classic 密码学硬件能力。这说明不能简单宣称芯片物理上没有相关能力；不证明零售 Pixel 向普通应用开放安全元件、密钥签发或 Classic 模拟接口。[ST 官方产品资料](https://www.st.com/en/secure-mcus/st54l.html)

Emula 作者明确描述为 UID-only，要求 ADB WRITE_SECURE_SETTINGS，并声明兼容性依赖硬件/固件。其列表有 Pixel 9；帖内 Android 17 报告有成功也有失败。这些是公开声明与个体报告，不能替代本机外部读卡器验证；未下载、反编译或复制 Emula 专有代码。[作者公开说明](https://www.reddit.com/r/NFC/comments/1wvof7a/i_built_emula_nfc_uid_emulation_app_on_android_15/)

TensorCardEmulator 要求 Root 且 UID-only，其方案不符合本项目限制。[项目说明](https://github.com/eXtreames/TensorCardEmulator)

标准 HCE 的协议及随机 UID 限制仍然成立，新候选属于另一条需单独审查的 OEM 路径。[Android HCE](https://developer.android.com/develop/connectivity/nfc/hce)

## 可执行的下一步

### 恢复路径静态复核 · 0.3.0 开发期间

再次阅读此前保存的实际 NFC 服务 DEX：候选方法的停用分支设置部分固定值/空数组，然后调用 applyRouting；方法内未看到先读取并保存全部原监听参数、再逐项回放的流程。启用分支还涉及其他监听参数，不能仅由停用分支的存在断言所有原值恢复。此结论来自静态控制流，是恢复风险的证据，不是实机故障或“无法恢复”的证明；原生 HAL/控制器后续行为尚未验证。当前仍不调用该方法，不用 enable=false 代替经过验证的恢复方案。

用户已重新允许连接 Pixel 进行普通开发验收，但没有扩大至控制器配置写入；完整校园卡模拟仍未实现。0.3.0 加入授权单块只读诊断，为合法读取提供入口，不将读取结果映射为 HCE 凭证或校园卡模拟成功。

第三阶段须明确批准后才开发/运行特权设备实验。方案见 [UID_EXPERIMENT_PLAN.md](UID_EXPERIMENT_PLAN.md)。没有自有外部读卡器时只做接口、权限和恢复可行性的诊断，不能启用 UID 发射或标记实测成功。也不得将校园读卡器当默认实验设备。

本次现有项目构建/Lint 检查成功（12 秒，主要任务 UP-TO-DATE）；未改应用代码，沿用已通过的 31 项 JVM 测试及 1 项实机 Keystore 回归，不把缓存结果描述为本次重新执行所有测试。

## 可复核的二进制身份

仅保存本地校验标识；原系统 APK/JAR、反汇编及含私密数据的系统诊断不进入交付 Git。

| 文件 | SHA-256 |
|---|---|
| 实际 framework-nfc.jar | 95f3015b699d89deadfd38e2eb5664db935431a88117e0c6e19138f2e5e7a366 |
| 实际 NfcNciApexGoogle.apk | 91c6178b0d91a2008689ebedf5a88aa363c7bfb82274d207156a2f7b31ac6cfc |

AOSP 对照源：[NfcOemExtension main](https://android.googlesource.com/platform/packages/modules/Nfc/+/refs/heads/main/framework/java/android/nfc/NfcOemExtension.java)。
