# 洛天依陪跑 · Android 原生版

洛天依语音、音乐与节拍器，陪你迈出每一步。

**v2.0.0 · Android 8.0 及以上** · [下载 APK](https://github.com/lvwei114/luotianyi-running-app/releases/download/v2.0.0/Luotianyi-Running-v2.0.0.apk) · [Release / SHA256](https://github.com/lvwei114/luotianyi-running-app/releases/tag/v2.0.0) · [更新日志](android-native/docs/v2.0.0更新说明.md)

## 2.0 有什么变化？

- **按自己的目标跑**：新增定距离跑；定时／定距离跑只把主体训练算进目标，热身和放松单独设置、单独记录。
- **给今天定个小目标**：新增「打卡」页和每日计划，可按时间或距离安排，也可设休息日；首页可以直接按今日计划开跑。
- **按自己的节奏跑**：手动设置节拍，或用最近最多五次有效训练的主体步频推荐；「提高步频训练」默认关闭。心率用于提醒和暂停保护，不再用来催快节拍。
- **界面与陪伴更新**：浅色毛玻璃界面，可自选背景并调节模糊；新版首页、跑步页和记录页，新增 20 条陪跑语音，保留字幕。
- **歌单和记录更好整理**：支持导入音频或 ZIP，开跑不会自动播放内置歌单；设置新增备份与恢复。备份保存训练记录、歌单关联、设置和每日计划，音频与图片要另存。

| 首页 | 跑步 | 打卡 |
| --- | --- | --- |
| <img src="android-native/docs/images/v2.0.0/home.png" width="260" alt="首页：问候语、今日计划和四种跑法"> | <img src="android-native/docs/images/v2.0.0/workout.png" width="260" alt="跑步：天依陪跑、时间、距离和配速"> | <img src="android-native/docs/images/v2.0.0/checkin.png" width="260" alt="打卡：运动日历和每日计划"> |

*图片来自原生 Compose 界面的自动渲染，使用示例运动数据，不是真机截图。*

## 安装与开始

1. 下载 APK。以前从本仓库安装、且使用同一签名的 Android 原生版可以直接覆盖升级，无需卸载；Web／Capacitor 版不是同一个安装包。
2. 按需授权定位、身体活动、蓝牙和通知。定位用于记录距离；心率功能需要支持标准 BLE 心率广播的设备。
3. 在首页选跑法或按今日计划开跑。想听内置播放器里的音乐，可以在「音乐」页导入并手动播放；节拍器与语音陪跑不要求先导入音乐。

## 开发与仓库结构

[原生项目构建说明](android-native/README.md) · [历史版本](https://github.com/lvwei114/luotianyi-running-app/releases) · [原版 README](docs/README-upstream.md)

- `android-native/`：本 fork 维护的 Kotlin／Jetpack Compose 原生项目，使用 Room、DataStore 和 Media3。
- 根目录 `index.html`、`core/`、`android/` 等：保留 Cory 的上游 Web／Capacitor 项目和提交历史，不是原生编译入口。

## 作者、资源与许可

- **原生版作者：绿卫。** 原项目作者：**Cory**（哔哩哔哩：本人内心十分开朗），见 [上游项目](https://github.com/w8888-hh/luotianyi-running-app)。
- 代码采用 [MIT License](LICENSE)。[GPT-SoVITS 洛天依语音模型](https://github.com/xdedmmc2/GPT-SoVITS-Luo-Tianyi) 作者：只想干饭的麦克斯韦妖。
- 洛天依的声音与形象版权归上海禾念信息科技有限公司所有；代码许可证不改变语音、图片等资源的权利归属。

欢迎通过 [Issues](https://github.com/lvwei114/luotianyi-running-app/issues) 反馈，建议附上应用版本、手机型号、Android 版本和复现步骤。
