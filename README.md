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

用 [scripts/build.sh](scripts/build.sh) 重建后，与 Release 的 `mm-2.6.8.apk` 逐项比对：

| 项 | 结果 |
| --- | --- |
| `classes.dex` | 逐字节一致（SHA-256 `f787a1c74a4d28812413811186c4a2144e5c5d15c8d4ce2e4f8f681a5b7a5a79`） |
| `resources.arsc` | 逐字节一致（`c8ce8ab2bfb1b1459c4b5b5dfc920780b140c99cb8377d7c4c86367d4bb2f024`） |
| `META-INF/xposed/` 三份配置 | 逐字节一致 |
| `AndroidManifest.xml` | 语义一致（versionCode、versionName、包名、标签、描述、uses-sdk 全同）；二进制因编码与行号记录不同而不等 |
| 整包 | 不同：重建包未签名，且 zip 条目的时间戳不同 |

Gradle 构建在作者本机通过；本仓库未接 CI，这条未经第三方复现。

Release 的 `mm-2.6.8.apk` 已在真机（Android + LSPosed）验证：激励广告自动关闭、奖励正常到账。自行重建的未签名包未做真机验证。

| SHA-256 | 值 |
| --- | --- |
| Release `mm-2.6.8.apk` | `ca40540d10949dc493a68d04085227580077fc6418d84c41ff170ebf2faece4a` |
| 签名证书 | `95b65dbceb9f6aefda120abb462062327e18c82a8ed2ebc1837047114a1ec731` |
