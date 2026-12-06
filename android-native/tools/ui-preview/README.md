# 本地 HTML 预览

用户已要求：今后的 UI 预览以可直接打开的本地 HTML 文件交付，不使用网站地址或本地服务器。

- 生成入口：`app/build/qa/offline-preview/界面预览.html`。生成物不提交；`docs/界面预览.html` 是历史预览，不会被覆盖。
- 每次按当前原生源码生成画面，不把旧的设计 HTML 作为已实现界面的证据。
- `CompleteUiSnapshotTest.kt` 是离线原生画面采集流程；运行时临时放入测试源码目录，结束后删除临时副本，保留本目录原件。
- 采集后，从 `android-native/` 运行 `python tools/ui-preview/build_offline_preview.py`（需 Pillow），将画面嵌入离线 HTML 并生成版本归档。
- 可选检查：在 Node.js 可解析 `playwright` 的环境运行 `node tools/ui-preview/check_offline_preview.cjs`。可以通过 `PREVIEW_BROWSER_EXECUTABLE` 指定已安装的 Chromium 系浏览器。
- HTML 中不得引用网络图片、字体、脚本、样式或必须通过服务器才能使用的资源。
- 预览使用隔离的示例数据，标注自动渲染与真机截图的区别。此流程不修改应用功能、不更新版本、不打包 APK。
