# NFC 兼容性与证据

调研日期：2026-10-12。本文件为第一阶段预研，不替代设备测试。

| 能力 | 当前项目 | 免 Root 公开 Android 能力 |
|---|---|---|
| NFC-A 元数据读取 | 已实现，用户实卡实机通过 | Reader Mode / Tag / NfcA |
| MIFARE Classic 扇区读取 | 未实现 | 依赖实际硬件与 MifareClassic 技术支持，并须已知合法密钥 |
| 任意固定 4 字节 UID 发射 | 未实现、未证实 | 标准 HCE 无 UID 设置接口 |
| ISO-DEP / ISO 7816-4 APDU | 0.2.0 前台测试原型，协议软件测试通过，射频待验 | HostApduService；NFC-A 必需，NFC-B 可选，须核验设备 |
| NFC-F HCE | 未实现 | 独立 HostNfcFService / 硬件特征，不等于 Classic |
| MIFARE Classic 协议模拟 | 不支持 | 标准 HCE 不覆盖 Classic 的底层协议 / Crypto1 |
| 安全元件正式凭证 | 不支持 | 需要发卡方、平台及安全元件授权签发与生命周期管理 |

## Pixel 9 Pro + Android 17 能否免 Root 模拟 4 字节 UID？

**目前不能承诺。普通应用使用标准公开 HCE API 不能指定任意固定 UID。** Android 官方要求 HCE UID 按随机值处理，不应把 UID 当认证标识。对已连接的实际 Android 17 Pixel 只读复核后，发现 OEM 的 `emulateNfcTechnologyATag` 候选方法含 nfcid1 参数，实际服务要求 WRITE_SECURE_SETTINGS。尚未调用，公开受支持的接口契约、完整恢复和外部射频结果均未验证；不能据此宣称成功，也不能泛化为所有免 Root 场景绝不可能。详见 [本机复核报告](CAMPUS_EMULATION_RESEARCH.md)。

获批隔离实验包的临时权限诊断已完成：OEM 读取接口可访问，模拟方法签名可见，路由和 8 条 RF 发现配置已读；权限撤销后验证为未授予。完整 NFC-A 原监听参数仍未备份，模拟接口未调用，没有 UID 发射实测。见 [诊断结果](UID_DIAGNOSTIC_RESULTS.md)。

AOSP 的 NfcOemExtension 存在部分带 feature flag 的扩展；控制器/路由相关方法有 WRITE_SECURE_SETTINGS 或系统权限条件。路由控制不等价于任意 UID 设置，源码中的符号不证明零售 Pixel 对普通应用开放支持。第一阶段代码不调用 OEM 扩展、反射或隐藏 API，也不申请这些权限。

Emula 作者公开说明宣称 Android 15+ 可免 Root UID 模拟，并要求一次 ADB WRITE_SECURE_SETTINGS 授权；这只是作者声明，不是 Pixel 9 Pro Android 17 的可重复验证。未复制其专有代码，未假定实现可复用。后续需获取其明确 API 技术说明、硬件条件和恢复行为，不能只凭宣传授予权限。

TensorCardEmulator 自述依赖 Root 模块，测试 stock Android 16，且仅模拟 UID，不包含密码学或应用认证。其路径与本项目不 Root 要求不符。

## 控制器与实卡证据

只读 ADB 已连接用户 Pixel 9 Pro（caiman），确认 Android 17 / API 37，构建 CP3A.260905.009。`/vendor/etc/libnfc-hal-st.conf` 使用 `/dev/st21nfc` 和 `nfc_nci.st21nfc.default`，`STNFC_FW_BIN_NAME="/st54l_fw.bin"`、`STNFC_FW_CONF_NAME="/st54l_conf.bin"`。因此**厂商配置指向 STMicroelectronics ST54L 系列**；ST21 是驱动名，不能将其直接当芯片型号。固件目录只读访问被拒绝，未提升设备权限。Android 公共 API 未提供芯片直接查询，确切硬件修订未证实。

系统特征声明 NFC / HCE / HCE-F / eSE / com.nxp.mifare。`com.nxp.mifare` 是兼容性特征名，不证明芯片来自 NXP。NFC 服务基线为 on，Secure NFC=false，Observe Mode 支持=true、启用=false，默认钱包角色持有者与支付服务为 Google Play services / Google Pay。只是状态快照，不是支付交易成功证据。原始 dumpsys 保存在 Git 忽略的私有诊断目录，不上传。

用户提供实体卡实扫：Android 报告 MifareClassic / NfcA，4 字节 UID（不披露值）、ATQA 0400（API 原始字节顺序）、SAK 08、容量 1024 字节、16 扇区。卡片已经本地加密保存并在重启后重载。没有进行扇区认证，也未与独立读卡器比对。Classic 1K 部分空间是制造商块和扇区访问控制，不等于 1024 字节自由数据；SAK 特征不是芯片真实性证明。

## 为什么不能直接复制校园卡到 Google Wallet？

保存 UID 不会复制受保护扇区、密钥、认证状态或校园发卡方的授权。Classic 与 HCE 的 ISO-DEP/APDU 协议层不同。Google Wallet 并没有通用的 Classic 原卡导入接口；其校园 ID 等凭证要由支持的机构通过正式流程签发。普通钱包票券的展示内容也不能替代门禁或余额凭证。本项目不接入支付，不提取任何校园卡密钥或余额。

## 来源

- [Android HCE 官方说明](https://developer.android.com/develop/connectivity/nfc/hce)：协议、UID、AID、钱包角色与锁屏行为。
- [MifareClassic 官方 API](https://developer.android.com/reference/android/nfc/tech/MifareClassic)：可选硬件支持、容量、认证模型。
- [Android NFC 基础](https://developer.android.com/develop/connectivity/nfc/nfc)：Android 17 的 NFC intent 分发变化；本项目使用 Reader Mode，不注册标签 intent。
- [AOSP NfcOemExtension 源码快照](https://android.googlesource.com/platform/frameworks/base/+/d8cb30fe53b75fc3f2f4f9ad540c18a2ea3b71c7/nfc/java/android/nfc/NfcOemExtension.java)：权限与 feature flag；不能单独证明 Pixel 支持。
- [Emula 作者公开说明](https://www.reddit.com/r/NFC/comments/1wvof7a/i_built_emula_nfc_uid_emulation_app_on_android_15/)：声明，尚未复现。
- [TensorCardEmulator 仓库](https://github.com/eXtreames/TensorCardEmulator)：Root 要求与 UID-only 限制。
- [Google Wallet 校园 ID 帮助](https://support.google.com/wallet/answer/12059409?hl=en)：正式机构支持要求，后续调研需按所在学校核验。
