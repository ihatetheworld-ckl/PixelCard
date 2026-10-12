# 前台测试卡 · 0.2.0

用户交互：打开 PixelCard → 选择独立的 PixelCard 测试卡 → 开始使用测试卡 → 贴近自有读卡器。停止、离开实验室、切到后台、锁屏或两分钟超时后停止应答；返回不自动激活。等待期间只对当前应用窗口保持亮屏，未修改系统屏幕超时设置。

实体 MIFARE Classic 卡仍只保存元数据，不能在校园终端使用。打开应用不能突破 UID / Classic 协议限制。

## 隔离机制

- HostApduService 默认 disabled；手动开始后只启用本应用测试组件，正常停止注销组件。
- XML category=other，仅私有测试 AID `F0504958454C4341524401`，无支付 AID、默认钱包请求或 setPreferredService。实验 ID 不作为正式生产注册 AID 使用。
- 进程内前台许可使用单调时间，最多两分钟，重启后为空。服务每条 APDU 都检查许可，切换许可后必须重新 SELECT。
- 进程异常死亡可能留下组件的 enabled 覆盖状态，但新进程没有许可，拒绝所有测试应答；打开应用时再次注销。组件启用与应答授权分别控制，不能仅看系统“注册”就声称可用。
- BIND_NFC_SERVICE 是服务绑定保护，不是向本应用授予特殊系统权限。只允许系统绑定服务。
- 不修改实体卡 UID，不从卡包读取 UID/密钥，不发送校园卡内容。

## 协议

| 命令 | 响应 |
|---|---|
| SELECT `00A404000BF0504958454C4341524401`（可加 Le=00） | ASCII `PixelCard/1` + `9000` |
| 选择后 `8010000008` + 8 字节随机测试挑战 | 原挑战 + `9000` |
| 未开始/已停止/已过期/未选择 | `6985` |
| 错误 SELECT | `6A82`，同时清除已选择状态 |
| 错误长度/类/指令/参数 | `6700` / `6E00` / `6D00` / `6A86` |

SELECT 只选择测试应用，挑战用于验证双向通信，不是门禁认证方案；测试数据无安全凭证价值。

## 自有外部读卡器

使用支持 Android ISO-DEP/HCE 的自有 PC/SC 非接触读卡器（并非所有 PC/SC 设备都支持），按 [pyscard 官方文档](https://pyscard.sourceforge.io/user-guide.html) 安装驱动和 pyscard。

```powershell
python .\scripts\TestHceReader.py --reader "你的读卡器名称的唯一片段"
```

仅将 PixelCard 测试卡贴到自有读卡器，遇到错误立即停止，不枚举真实凭证或尝试其他 AID。没有外部读卡器时只完成软件协议与注册/注销验证，不能标记“已通过实际测试”。本次没有外部射频读卡器，因此不声称 APDU 空中通信、校园门禁或 UID 模拟已通过。

## 前台生命周期检查脚本

解锁 Pixel，在模拟实验室手动开始测试卡后运行：

```powershell
.\scripts\TestHceLifecycle.ps1 -Adb "你的 adb.exe 路径" -Serial "adb devices 列出的设备标识"
```

脚本通过本应用按钮测试停止、重复开始、后台注销、返回不自动开始，最后启动两分钟超时会话。界面树与 dumpsys 留在 Git 忽略的 diagnostics/private；遇到锁屏停止测试，不把它算为通过。系统组件注销异步，最多等待几秒复核，不能在 Home 按键发出瞬间就假定完成。

## Wallet 验证

对比安装前、手动开始期间、停止后、切后台后：默认钱包角色与支付组件、Secure NFC、Observe Mode、NFC 全局开关。停止后测试服务不应出现在活动 HCE 服务列表。真实支付只能由用户在正常使用中验证，不能凭 dumpsys 相同宣称支付共存成功。

来源：[Android HCE 官方说明](https://developer.android.com/develop/connectivity/nfc/hce)。
