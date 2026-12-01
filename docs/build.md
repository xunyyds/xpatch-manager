# 构建

沙箱 / CI 环境的额外说明见 [`build-notes.md`](build-notes.md)。

## 依赖

工具链通过环境变量与 `local.properties` 解析：

- JDK 17+，由 `JAVA_HOME` 指定。
- Gradle：仓库自带 wrapper（9.7.1），缓存目录由 `GRADLE_USER_HOME` 指定。
- Android SDK：由根目录 `local.properties` 的 `sdk.dir` 或 `ANDROID_SDK_ROOT` 指定，Gradle 从中解析 build-tools（`d8`、`zipalign`、`apksigner`）、`android.jar`、NDK 与 CMake/Ninja。
- Rust 工具链：`cargo` / `rustc` / `cargo-ndk`，以及 `aarch64-linux-android`、`x86_64-linux-android` target；可用 `-Pxp.cargo=` 覆盖路径，离线时加 `-Pxp.cargoOffline=true`。

## 1. 构建

```powershell
./gradlew.bat :app:assembleRelease
```

bash / MSYS 用 `./gradlew`。该命令会构建 `hook_core.so`（两个 ABI）、`runtime.dex` 与 `file_provider.dex` 等全部资产，并产出管理器 APK：`build-app/outputs/apk/release/app-release.apk`。各门禁任务随构建自动执行。

## 2. 安装

```powershell
adb install -r build-app/outputs/apk/release/app-release.apk
```
