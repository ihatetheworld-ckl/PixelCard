# 实机验证摘要（已脱敏）

2026-10-12，用户授权 Pixel 调试；不披露设备序列号、卡片名称或 UID。

| 项目 | 结果 |
|---|---|
| 设备 / 系统 | Pixel 9 Pro / caiman，Android 17，API 37，CP3A.260905.009 |
| 控制器证据 | ST HAL；固件配置 st54l_fw.bin / st54l_conf.bin，指向 ST54L 系列 |
| 安装 / 首页 | Debug APK 安装成功，首页运行，截图目视检查通过 |
| Keystore 仪器测试 | 1 项通过，隔离文件与密钥；测试包随后卸载 |
| 实卡技术 | MifareClassic + NfcA，Classic 1K |
| UID | 4 字节，值隐藏 |
| ATQA / SAK | 0400（API 字节顺序）/ 08 |
| 扇区 / 容量 | 16 / 1024 字节，未读受保护内容 |
| 保存与重载 | 保存成功，强制停止/重新启动后详情保持 |
| 读卡页 | flags=143，mEnableReader=true，mTechMask=15 |
| 离开读卡页 | flags=0，mEnableReader=false，mTechMask=default |
| 切后台 / 恢复 | 后台释放，返回添加页重新启用，最终退出已释放 |
| 默认钱包 / 支付组件 | Google Play services / Google Pay，与基线相同 |
| NFC / Secure NFC / Observe Mode | on / false / false，与基线相同 |
| 真实付款 / 门禁模拟 | 未测试，不能声称已可用 |
| 特殊权限 / Root / 系统持久改动 | 均未执行 |

原始系统日志与含 UID 的界面树只留在开发工作目录 diagnostics/private（Git 忽略），不进入交付仓库。手机上的真实卡包保留。
