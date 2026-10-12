# 安全与隐私

## 本阶段边界

Manifest 请求普通 NFC 权限及 AndroidX 本包动态接收器保护；无 INTERNET、WRITE_SECURE_SETTINGS、默认钱包角色请求、支付 AID、Root 或 Bootloader 修改。实体卡数据取自 Android 元数据接口；不 connect / transceive / authenticate，不读写受保护扇区。

0.2.0 的 HostApduService 只实现自有测试卡，使用 category=other。服务绑定由 BIND_NFC_SERVICE 保护，该声明是要求调用者拥有系统权限，未向本应用授予此权限。服务默认禁用，用户只在前台实验室手动启用本应用组件。退出、后台或两分钟超时清除内存授权并禁用组件；崩溃重启即无授权，重新打开时再次禁用。没有更改持久 NFC 全局设置或默认钱包。详情见 HCE_TESTING.md。

独立 uidlab 模块是用户明确批准的例外：声明 WRITE_SECURE_SETTINGS，仅用于短时受保护接口只读诊断。普通 app 模块未添加此权限。诊断调用白名单拒绝所有模拟、配置写入、原始 NCI 和 Binder 调用；完成采集后已撤销权限并验证。安装诊断 APK 本身不授予权限。见 UID_DIAGNOSTIC_RESULTS.md。

默认离线、无账户、无追踪 SDK、不记录卡片 UID 到日志。卡片信息仅存在进程内存和应用私有加密文件。UI 详情会显示 UID，系统截屏仍可包含它；共享前需自行遮挡。

## 存储

- AES-256-GCM，AndroidKeystore 非导出密钥，随机 12 字节 IV，128 位认证标签。
- AAD 固定绑定 PixelCard Vault v1；文件版本、IV、密文组成封装，任何认证失败拒绝加载。
- 整个 JSON 加密，无明文 UID 索引；保存在 noBackupFilesDir，allowBackup=false。
- AtomicFile 事务写入；失败尝试回滚。损坏或丢失密钥不会被当作空卡包覆盖。
- 全部清除删除密文和 Keystore 密钥；单卡删除不能保证存储芯片历史页被物理覆写。卸载/清除不保证闪存级擦除，密钥销毁提供加密删除边界。
- 不强制 StrongBox，不声称 Keystore 能抵御已控制系统的攻击者；不启用每次解密生物识别，后续可增加应用锁。

## Google Wallet

Reader Mode 是前台临时会话，不属于持久系统配置修改，但可能暂时阻止同一手机的卡模拟。仅在添加 NFC 卡或授权只读诊断页启用，页面离开/onPause 禁用，进程死亡由 Android 释放。付款前退出读卡页。未实际测试 Google Wallet 支付，不能保证所有终端与锁屏组合。

## 第三阶段审批条件

先提交具体设备构建、要调用的 API、用途、影响范围、只读基线、可执行恢复步骤及撤销方案，取得用户明确批准才实验。没有批准时不得 pm grant、settings put/delete、更改路由/固件/控制器参数或启停系统 NFC。

若以后批准 WRITE_SECURE_SETTINGS：它可修改广泛的安全系统设置，并非普通读卡需要。试验前记录每项拟改配置的原值及“原键不存在”的状态。退出/失败按原值恢复，不存在的键应删除；恢复失败立即停用并明确提示，权限撤销不等于设置自动还原。恢复完成后才由批准流程执行 `adb shell pm revoke <实验包名> android.permission.WRITE_SECURE_SETTINGS`。当前包未申请该权限，不能用于此实验。

0.3.0 已加入已知密钥单块诊断，用户提供获授权密钥并限定范围，一次明确操作，不枚举/猜测密钥，不保存密钥，不提供余额修改、支付复制或原卡写入功能。生命周期、在途取消和内存清理边界见 AUTHORIZED_READ_DIAGNOSTICS.md。

用户后来确认安全测试授权并要求公开候选测试，0.4.0 新增限定 10 个公开值的认证模式，详见 PUBLIC_KEY_TESTING.md；这调整了此前不自动尝试候选的范围，不授权无限穷举、控制器写入或原卡/余额修改。本模式无 readBlock、写块或值操作调用，认证失败或断链不产生“模拟成功”状态。
