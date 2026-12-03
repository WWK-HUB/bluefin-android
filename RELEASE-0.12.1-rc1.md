# 鳍遇 0.12.1-rc1 发布验收

版本号 35，包名 `com.wwkhub.bluefin`。候选包沿用此前 GitHub 分发证书，目标指纹为 `572ea4e5d924a9bc99e7e4bc1e0733ab4cce36cf906e7273be2d3aaa6cf98c6c`。

## 生成候选包

1. 在受控机器运行 `gradlew assembleRelease -PcloudTtsBase=https://bluefin-tts.pages.dev`。使用 SDK Build Tools 对未签名 APK 做对齐验证，并用此前分发的私钥签名。私钥路径和口令由本机管理，口令通过交互或环境变量读取。
2. 在 Windows 运行 `scripts/Verify-ReleaseApk.ps1 -Apk <签名后的 APK> -BuildTools <SDK Build Tools 目录>`。只在指纹、包名、版本和非调试检查通过后用 `scripts/make-update-manifest.py` 生成候选清单。
3. 以线上 34 安装包在 arm64 真机走应用内下载和覆盖安装，校验原安装里的对话、API Key、人设、角色、音色、各项权限及设置。另验 0.9.0 与 33 直升。记录设备型号、系统版本、包 SHA-256 和实际结果。

## 发布顺序

1. 先在隔离数据上运行 Worker 集成测试和云端删除回归，再部署承载 Durable Object 的 Worker，然后部署 Pages。确认 34 仍可用。用管理接口查看历史清理报告，经核对后开启 90 天清理。
2. 在真机验收全部通过后，把签名 APK 上传至 GitHub `update-channel`，在 APK 下载及 SHA-256 校验通过后才替换清单。保留 34 的下载资产和清单副本。
3. 若切换清单后发现问题，恢复旧清单可暂停未升级用户的更新。已安装 35 的用户使用同证书的更高版本修复包。


## 本地验收记录

- 最终 arm64 APK 的 SHA-256 为 `cd57481583fa048ff0ecff3b176a4e25494f214cb6c2382e9d3abea70713ed7a`，通过原证书、包名、版本、非调试和 ZIP 对齐校验。
- Android JVM 555 项、模拟器仪器测试 3 项、Worker 单测 13 项和集成检查 59 项通过。Android Lint 为 0 错误、416 条警告。
- Android 16 模拟器使用本地模拟服务验证上传前确认、离线删除任务跨重启保存、联网后自动清除 Worker 中的录音。宠物悬浮小球和舞台可挂载，按需看屏得到模拟回复，锁屏后系统共享会话停止。
- 用最终签名包在 Android 16 模拟器覆盖安装 0.9.0（24）、33、34，安装时间、应用 UID 与对话都保留。34 → 35 额外确认原 KeyStore 加密测试 Key 可继续发送、原自定义人设和选中的导入音色可读。
- 本地保留 34 签名包与对应回滚清单。生产 Worker 需要先部署兼容版本并核对清理报告。已开始使用新版存储键时，Worker 回滚版本也需要能读取该键。
- arm64 真机应用内升级、生产部署及更新通道切换待验收。当前 CI 配置已写入仓库，测试结果来自本地执行。
