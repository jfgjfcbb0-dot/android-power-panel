# Android 功耗管理面板（Root）

## 这是什么

两个在 Root 环境下用 `pm suspend` 挂起后台应用、需要时再恢复的 Android 小工具：

- `panel_apk/`：**手动面板**。 List apps，勾选想冻结的应用，点「一键启动」挂起、点「一键关闭」恢复。
- `saving_power_apk/`：**省电自动脚本**。按内置保护名单和跳过名单批量挂起候选后台应用。

> `pm suspend` 是 Android 系统自带的“暂停应用”机制（类似被数字健康/省电模式挂起）；不是卸载，也不是杀进程。**只应在能随时恢复的测试设备上使用。**

## 目录

```text
panel_apk/
  proj_panel/AndroidManifest.xml  面板应用清单
  proj_panel/src/...              Java 源码
  panel_suspend.sh                挂起脚本
  panel_resume.sh                 恢复脚本
  buildall.append.txt             原构建脚本里的追加片段（仅作记录）
saving_power_apk/
  proj_power/AndroidManifest.xml  省电应用清单
  proj_power/src/...              Java 源码
  power_save.sh                   省电挂起脚本
  power_save_skip.txt.example     跳过列表示例
  buildall.append.txt             原构建脚本里的追加片段（仅作记录）
```

## 怎么编译

仓库只包含源码和脚本，**不含 APK、签名文件，也不包含原作者私有的 `one` 构建脚本**。可以任选一种方式：

- **Android Studio（推荐）**：新建一个空 Android 项目，把对应 `proj_*/src` 下的 Java 源码和 `AndroidManifest.xml` 复制进去，包名保持 `com.panelapp.panel` 或 `com.panelapp.power`，编译 Debug APK。
- **命令行**：使用 Android SDK 的 `aapt2`、`javac`、`d8`、`zipalign`、`apksigner` 按常规 Android Java 工程编译；`buildall.append.txt` 只是给原环境 `buildall.sh` 的提示，不是必需文件。

## 使用前必看

| 配置/路径 | 在哪里改 | 说明 |
|---|---|---|
| 应用数据目录 | `MainActivity.java` 的 `DIR` | 默认 `/sdcard/Download/panel/`，脚本需要能读写这里 |
| 预选应用 | `panel_apk/proj_panel/src/.../MainActivity.java` 的 `PRESET` | 默认为空，按自己设备填写包名；也可以启动后在界面里动态勾选 |
| 保护名单 | `power_save.sh` / `panel_suspend.sh` 的 `PROTECT` | **不要挂起**输入法、浏览器、Termux/Shizuku、桌面启动器、宿主助手 |
| 跳过名单 | `saving_power_apk/power_save_skip.txt.example` | 复制为实际使用的名单文件，按脚本里的 `LIST` 路径摆放 |
| 日志 | 脚本同目录/系统日志 | 面板尾部可查看执行日志 |

## 注意

- 需要 Root（`su`）才能执行 `pm suspend`；普通应用无法挂起其他应用。
- 挂起系统组件可能导致桌面/通知/通讯异常；先保留恢复入口，使用前确认能恢复，必要时重启设备。
- 不同 Android 版本的 `pm suspend` 参数和 X 可能不同，先拿一个测试应用验证。
