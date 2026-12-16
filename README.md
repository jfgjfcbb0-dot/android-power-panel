# Android 功耗管理面板（Root）

在 Root 环境下对后台应用做挂起（`pm suspend`）/ 恢复的两个小工具：

- `panel_apk/`：面板 APK。列出已安装应用，勾选需要挂起的后台应用；一键挂起 / 一键恢复，开机自启恢复上次状态。
- `saving_power_apk/`：省电 APK。按内置保护名单 + 用户跳过名单，批量挂起候选后台应用，日志在面板尾部展示。

## 目录

- `panel_apk/proj_panel/`：面板 APK 源码（Java + `panel_suspend.sh` / `panel_resume.sh`）
- `saving_power_apk/proj_power/`：省电 APK 源码（Java + `power_save.sh`）
- `power_save_skip.txt.example`：用户跳过列表示例

## 配置

- 应用数据目录：`/sdcard/Download/panel/`
- 保护名单写在 `power_save.sh` / `panel_suspend.sh` 的 `PROTECT` 变量中，请勿把输入法、浏览器、Termux/Shizuku、宿主助手挂起。
- 候选挂起清单默认留空；可由面板按已安装应用动态勾选，或在脚本 `LIST` 中填写。

## 注意

- 需要 Root（`su`）才能执行 `pm suspend`。
- 挂起系统组件有导致桌面/通讯异常的风险，使用前先确认可恢复。
