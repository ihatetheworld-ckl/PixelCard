# 0.3.0 本轮实机记录

Pixel 9 Pro / Android 17 / API 37。覆盖安装成功，未清除卡包。Keystore 隔离测试 OK (1 test)，测试包已卸载。诊断页入口和单次默认 Key A / 块 1 操作已执行；用户及界面反馈失败，但当时安装版通用失败文本不能区分认证拒绝和断链，因此不作密钥无效结论。最终错误分类修正 APK 已安装，未重新认证。

NFC on、Secure NFC false、Observe Mode false，默认支付组件和钱包角色仍为 Google Play services。未授予特殊权限、未改持久 NFC 配置、未启用 UID 发射、未写原卡。真实钱包支付没有测试。

电脑 43 项 JVM 测试通过，最终构建/Lint 成功；诊断生命周期完整实机验收、成功受保护读取、HCE 射频和校园卡模拟仍待验。原始界面/系统日志不入 Git。
