# 萌喵漫画·广告跳过

适用于萌喵漫画的 LSPosed 模块。根据原包说明，模块会在激励视频开始播放后自动领取奖励并关闭广告页。

[下载原签名 APK](https://github.com/TimeseekerKK/Fuck-ads-mengmiao/releases/download/v2.6.8/mm-2.6.8.apk) · [查看发布说明](https://github.com/TimeseekerKK/Fuck-ads-mengmiao/releases/tag/v2.6.8)

## 源码来源

本仓库为模块作者提供的工程源码，签名私钥不在仓库内。Release 提供作者签名的成品 APK；自行构建的包需自行签名，使用其他密钥签名的包无法覆盖安装已装版本。

| 项目 | 原包信息 |
| --- | --- |
| 模块包名 | `com.dsh.mmadfree` |
| 模块版本 | 2.6.8（versionCode 44） |
| 目标应用 | 萌喵漫画（`com.documenterltg.app.krl`） |
| Android | minSdk 26，targetSdk 34 |
| Xposed API | 最低版本和目标版本均为 102 |

## 构建 Java 工程

[ModuleEntry.java](src/main/java/com/dsh/mmadfree/ModuleEntry.java) 是模块的实际工程代码，非反编译产物。Gradle 构建把 [module/](module/) 下的应用清单、资源和 LSPosed 配置作为输入。

准备 JDK 21、Android SDK Platform 35 和 Build Tools 35.0.0。用 `ANDROID_HOME` 或本地 `local.properties` 中的 `sdk.dir` 指定 SDK 路径。首次构建需要联网下载 Gradle 和依赖。

在仓库根目录运行以下命令。

```powershell
.\gradlew.bat assembleRelease
```

Linux 和 macOS 使用 `./gradlew assembleRelease`。生成的文件位于 `build/outputs/apk/release/MMAdFree-release-unsigned.apk`。

### 不走 Gradle 的构建路径

只有 JDK、`aapt2`、`zipalign`、`apksigner` 和 `dalvik-exchange`（提供 `dx`）时，可用 [scripts/build.sh](scripts/build.sh)：

```sh
XPOSED_API_JAR=/path/to/api-102-classes.jar \
ANDROID_JAR=/path/to/android.jar \
KEYSTORE=/path/to/your.keystore KS_PASS=*** \
./scripts/build.sh
```

`XPOSED_API_JAR` 是 `io.github.libxposed:api:102.0.0` 那个 `.aar` 里的 `classes.jar`。不设 `KEYSTORE` 时只产出未签名包。生成的文件位于 `build/mm-2.6.8-unsigned.apk`。

## 校验结果

Gradle 构建已通过，生成包中的三份 LSPosed 配置与原包逐字节一致。重建包与原包的二进制内容有差异，未在真机上验证运行效果。

| SHA-256 | 值 |
| --- | --- |
| 原始 APK | `ca40540d10949dc493a68d04085227580077fc6418d84c41ff170ebf2faece4a` |
| 签名证书 | `95b65dbceb9f6aefda120abb462062327e18c82a8ed2ebc1837047114a1ec731` |
