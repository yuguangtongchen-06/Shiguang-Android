# 拾光 · 校园日程

一款 Android 12 及以上设备可用的本地日程应用。Kotlin、Jetpack Compose、Material 3。

[下载最新正式版](https://github.com/yuguangtongchen-06/Shiguang-Android/releases/latest) · [更新记录](https://github.com/yuguangtongchen-06/Shiguang-Android/releases)

## 使用

- 今日和月历可点选日期，查看当日课程、考试与待办。勾选重复待办会生成下一项。点名称编辑或删除。统计页显示周和月完成情况。
- 校园 → 课程表。手动填写首次上课日期、时间、地点、频率与持续周数。隔周从首次上课算起，持续 5 周会在第 1、3、5 周上课。编辑和删除会影响该条课程的全部周次。
- 校园 → 考试。填写科目、日期、时间、考场与座位。时间重叠时可查看冲突提示。
- 校园 → 学分。填写课程和学分，按学期分类，勾选计入已修。可设置目标学分。
- 设置 → 壁纸与外观。可用系统相册选择图片，调整模糊、亮度和透明度，也可切换内置壁纸。应用内提醒仅在前台生效。

## 本地备份与迁移

在「设置 → 数据备份」选择导出，将 ZIP 保存到自己的安全位置。备份包含日程、学分目标、提醒开关、外观及保留的相册壁纸。文件未加密，不要公开分享。恢复时选原 ZIP，核对各类记录数量后确认覆盖。恢复不会合并两份记录，请先为当前数据另存备份。

正式版包名为 `io.github.yuguangtongchen06.shiguang`。早期调试版使用 `com.example.shiguang`。有旧数据时请保留原应用，用原调试签名的迁移版覆盖旧版，导出 ZIP 后，在正式版恢复。确认记录和壁纸完整后再决定是否卸载迁移版。新用户只需正式版。

## 网络和更新

手动记录保存在本机，无需学校账号。正式版默认在启动时每日检查一次 GitHub Releases，可随时关闭或手动检查。「更新日志」打开 GitHub 发布页。查询和下载会向 GitHub 发送常规网络请求，不上传个人记录或备份。无法联网时仍可管理日程。

只有点击下载才会获取 APK。下载完成后验证字节数、GitHub 资产的 SHA-256、包名、版本和签名证书。点击安装后由 Android 确认更新。若系统询问来源权限，可自行决定是否允许。请勿信任要求卸载正式版才能升级的安装包。

## 开发与发布

1. Android Studio 打开项目根目录，使用 SDK 37.0、Build Tools 36.0.0 和 Gradle Wrapper。测试命令为 `gradlew.bat :app:testDebugUnitTest`。在专用的空白模拟器上可运行 `gradlew.bat :app:connectedDebugAndroidTest`。
2. 更新 app/build.gradle.kts 的 versionName（三段数字）和 versionCode（逐版递增）。运行 `gradlew.bat :app:assembleRelease`。调试构建使用迁移版包名和调试签名，不可作为正式更新。
3. 维护者在已配置 JAVA_HOME、ANDROID_HOME 和原签名身份的 Windows 机器上运行 `./scripts/Sign-Release.ps1`。脚本核对 signer.sha256 里的公开证书指纹，输出到 release-output。私钥、签名密码和本机配置均不进入仓库。其他开发者可改用自己的包名、签名与更新地址。
4. 在发布对应的 Git 提交后，发布非预览版 GitHub Release。示例标签 `v1.1.0`，资产名称 `Shiguang-1.1.0.apk` 和 `Shiguang-1.1.0.apk.sha256`。请填写更新说明，确认 latest 指向正式版本且资产提供 SHA-256。

## 图片来源

晨曦壁纸由 Daniil Silantev 拍摄，来自 [Unsplash](https://unsplash.com/photos/sunrise-over-layered-mountain-ranges-with-pink-sky-Si_d5AFaS_c)，详见 credits.json。校园功能独立编写，不含第三方校园助手代码。
