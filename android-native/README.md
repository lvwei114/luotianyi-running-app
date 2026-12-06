# 洛天依陪跑 · Android 原生版

**v2.0.0** · versionCode `15` · Android 8.0（API 26）及以上。

[下载与安装](../README.md#安装与开始) · [2.0.0 更新说明](docs/v2.0.0更新说明.md) · [离线预览工具](tools/ui-preview/README.md)

这是基于 [Cory 的洛天依陪跑](https://github.com/w8888-hh/luotianyi-running-app) 重写的 Android 原生项目。由绿卫维护，使用 Kotlin、Jetpack Compose、Room、DataStore 和 Media3，不依赖 WebView／Capacitor。作者和资源许可见[仓库首页](../README.md#作者资源与许可)。

## 构建与验证

安装 Android SDK Platform 36。构建需要 JDK 17 或更新版本；发布验证使用 JDK 21。用 Android Studio 打开 `android-native/`，通过环境变量 `JAVA_HOME`、`ANDROID_HOME` 或本机 `local.properties` 配置路径，不提交 SDK 路径和签名密钥。

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --console=plain
```

Linux／macOS 用 `./gradlew`。APK 输出到 `app/build/outputs/apk/debug/app-debug.apk`。自行编译的调试签名可能与官方 Release 不同，不能视为覆盖升级包。对外 APK、校验文件通过 GitHub Releases 分发。

## 源码入口

| 路径 | 职责 |
| --- | --- |
| `app/src/main/java/com/luotianyi/running/nativeapp/ui/` | Compose 页面与 ViewModel |
| 同包下的 `domain/`、`service/` | 训练阶段、有效运动时间与距离、自动节拍、前台服务 |
| 同包下的 `data/`、`app/schemas/` | Room 迁移、设置、备份与恢复 |
| `app/src/test/`、`tools/ui-preview/` | JVM／Robolectric 回归测试、离线界面采集 |

训练记录的正式距离来自有效 GPS，不拼接定位缺失路段；热身、放松不计入定时／定距离跑的主体目标。开跑不自动播放内置音乐。修改这些行为时，先更新对应回归用例，不要在界面层再算一套。

历史发布：[v1.0.0 更新说明](docs/v1.0.0更新说明.md) · [v1.0.0 Release](https://github.com/lvwei114/luotianyi-running-app/releases/tag/v1.0.0) · [早期功能迁移清单](docs/功能迁移清单.md)（历史记录，不代表当前功能）。
