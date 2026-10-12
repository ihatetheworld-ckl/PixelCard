# 获批的隔离只读诊断结果 · 2026-10-12

用户明确批准建立独立实验包、临时授予 WRITE_SECURE_SETTINGS，仅检查受保护接口与恢复可行性，不修改 NFC 配置。本次已按该范围执行完毕。

## 交付与隔离

实验模块 `uidlab`，应用 ID `dev.pixelcard.uidlab`，版本 0.1.1-diagnostics。普通 PixelCard 0.2.0 的权限与卡包不变。实验包没有 HCE 服务、支付 AID、读卡器、原始 NCI、配置写入或 UID 发射代码，没有网络权限。

所有反射调用先经过固定类名/方法名/零参数白名单；只允许 OEM 对象获取、4 个 OEM 只读 getter，以及路由/RF 发现对象的数值 getter。不使用 hidden-API 豁免或原始 Binder 调用。候选模拟方法只读取其签名，不保存为可执行回调、不调用。

## 实际结果

设备为 Pixel 9 Pro / Android 17 / API 37 / CP3A.260905.009。

| 检查 | 结果 |
|---|---|
| getNfcOemExtension | 可访问 |
| emulateNfcTechnologyATag 签名查询 | 可见，参数含 byte[] nfcid1；未调用 |
| getRfDiscoverConfigurations | 成功，8 条 RfDiscoverConfig，技术模式及频率参数可读取 |
| getRoutingStatus | 成功；4 个默认路由 getter 可读取 |
| isAutoChangeEnabled | true，只读结果 |
| hasUserEnabledNfc | true，只读结果 |
| 权限状态 | 授权前 false → 期间 true → 撤销后 false |
| 最终 NFC / Secure NFC / Observe Mode | on / false / false，与前一致 |
| 最终技术掩码 / Reader Mode | default / false，与前一致 |
| 默认支付服务 / 钱包角色 | Google Pay / Google Play services，与前一致 |
| UID 发射 / 校园终端 / Classic 认证 | 均未执行、未验证 |

RF 技术模式原始整数：0、1、2、-128、-127、-126、6、119；频率参数均为 1，不能把此参数解释成射频载频 Hz。4 项默认路由 getter 原始值分别为 0、0、1、1，结果保留 API 原值，不据此推断正式凭证位置。

上述结果证明该构建上可通过受控临时权限访问 OEM 读取接口；不证明模拟调用会成功，也不把 SystemApi 研究接口当成稳定公共 SDK 产品 API。

## 恢复可行性结论

只得到路由和 RF 发现模式，不包含原始 NFC-A bitFrameSdd、platformConfig、selInfo、nfcid1、rats、histBytes 等监听参数的完整备份。没有执行写入，因而也没有做真实恢复测试。

**目前不具备“保证完整恢复后再修改 UID”的前提。** 这表示本诊断尚未获取充分数据，不表示已经证明所有读取/恢复通道不存在。下一步应继续查明原参数读取及恢复契约，并准备自有外部读卡器；未经新的配置修改批准，不启用模拟。若终端使用 Classic 扇区认证，UID-only 也不能代替校园卡。

## 权限与清理

临时权限授予和撤销仅针对独立实验包；撤销后再次在实验包进程内确认 false。测试 APK 已卸载，诊断 APK 保留且无特殊权限。没有需要恢复的本实验 NFC 配置写入。原始 dumpsys 只保存在 diagnostics/private，不进 Git；交付 JSON 不包含校园 UID、密钥、余额或凭证。

如果以后再次授权，必须限定新的范围。仅安装诊断 APK不会自动获得特殊权限，也不会开启模拟。

## 验证

- 编译、4 项只读白名单单元测试通过。
- 最终版实机 ProbeTest 在授权前、临时授权后、撤销后各运行一次，均 OK (1 test)；这是同一仪器测试在三个权限状态下验证，不是射频测试。
- Lint 0 错误、5 个提示：1 项 PrivateApi 反射访问内部接口警告、1 项诊断包图标提示、3 项文本本地化提示。保留 PrivateApi 警告，不能将诊断包当作稳定受支持的公共 SDK 集成。对 Manifest 的 WRITE_SECURE_SETTINGS 仅添加单项 ProtectedPermissions 例外：此开发诊断包由用户明确批准临时 ADB 授权；普通应用未添加该例外或权限。没有全局 Lint baseline。
- APK：deliverables/PixelCard-UIDLab-0.1.1-debug.apk，校验见 SHA256SUMS.txt。

运行脚本：scripts/RunUidReadOnlyDiagnostics.ps1。该脚本会授予权限，仅可在用户明确批准的设备与范围内运行，finally 撤销并核验。
