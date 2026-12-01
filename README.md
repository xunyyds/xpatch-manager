# XPatch

<p align="center">
  <b>免 Root 的 Xposed 框架</b><br/>
  <i>Rootless Xposed framework for Android</i>
</p>

<p align="center">
  <a href="#-兼容性"><img alt="Platform" src="https://img.shields.io/badge/Android-10%20~%2017-3DDC84?logo=android&logoColor=white"></a>
  <a href="#-致谢"><img alt="Hook" src="https://img.shields.io/badge/Hook-LSPlant%20%2B%20Dobby-6C5CE7"></a>
  <a href="#-构建"><img alt="Language" src="https://img.shields.io/badge/Kotlin%20%7C%20Java-11-7F52FF?logo=kotlin&logoColor=white"></a>
  <a href="#-构建"><img alt="Build" src="https://img.shields.io/badge/Build-Gradle-02303A?logo=gradle&logoColor=white"></a>
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/badge/License-MIT-2F81F7"></a>
  <a href="#-状态"><img alt="Status" src="https://img.shields.io/badge/Status-active-2EA043"></a>
  <a href="docs/CONTRIBUTING.md"><img alt="PRs" src="https://img.shields.io/badge/PRs-welcome-brightgreen"></a>
</p>

<p align="center">
  <a href="README.md">简体中文</a> ·
  <a href="docs/README.en.md">English</a> ·
  <a href="docs/README.zh-TW.md">繁體中文</a> ·
  <a href="docs/README.ja.md">日本語</a>
</p>

---

XPatch 让应用在不 Root、不刷机、不安装 Magisk / LSPosed 的前提下运行 Xposed 模块：
把模块入口注入目标应用，在内核启动的最早时机接管类加载与方法调用。

兼容 **Android 10 ~ 17**。

## ✨ 特性

| | |
|---|---|
| **免 Root** | 注入发生在重打包后的应用内，不依赖任何提权组件；可选接入 Shizuku 作为安装通道 |
| **基于 LSPlant** | ART Hook 由 LSPlant 提供，内联 Hook 由 Dobby 提供；原生层以 C++ 编写，在两者之上实现注入、过签与模块加载 |
| **原位注入** | 采用 zip 原位替换（In-place patching），只改写受影响条目，不重建整个 APK；产物体积与原包基本一致 |
| **覆盖安装** | 支持与其它补丁方案共存迁移，剥离旧注入层后按同一签名重签，安装即覆盖，本地数据保留 |
| **完整模块能力** | Java / Native 方法 Hook、deopt、模块自带原生库与资源 |
| **模块 API 分级** | 按模块的 API 形态自动切换 Legacy 与 libxposed 封装层，兼容不同世代的模块 |
| **多进程安全** | 主进程与子进程并发初始化互不破坏 |
| **可验证** | 内置 ART 离线校验探针，安装前即可确认产物能被系统接受 |

## 🔧 工作原理

```mermaid
flowchart LR
    A[目标应用<br/>Target App] --> B[引导桩<br/>Bootstrap Stub]
    B --> C[内核<br/>Kernel]
    C --> D[Hook 引擎<br/>Hook Engine]
    C --> E[模块加载器<br/>Module Loader]
    E --> F[模块 APK<br/>Module]
```

内核以内存加载方式启动（不落盘），随后挂载 Hook 引擎并重建模块类加载器。

## 📱 兼容性

| 项目 | 范围 |
|---|---|
| Android | 10 ~ 17 |
| ABI | arm64-v8a / armeabi-v7a / x86_64 / x86 |
| 模块 API | Legacy Xposed API · Modern API (libxposed) |
| 安装通道 | 常规安装 · Shizuku |

## 🚀 快速开始

1. 安装管理器（Manager）APK；
2. 选择目标应用，按需配置模块作用域（Scope）；
3. 注入并安装 —— 已由其它方案注入过的应用会自动剥离旧层后重签覆盖。

## 📂 仓库结构

```
XPatch/
├── hook/native-core/  # 原生内核（C++ + Rust），第三方依赖以源码内置
├── core/runtime/      # 运行时内核源码（Java）
├── core/file_provider/ # 文件提供器 dex 源码
├── app/               # 管理器 Compose 应用
├── stub/              # 引导桩源码
├── wrapper/           # 模块 API 兼容层
├── build-logic/       # 构建约定插件与 Gradle 任务
├── tools/             # 注入、签名、交付门禁、dex 校验
├── docs/              # 文档：构建、架构约定、致谢、版本适配
└── README.md          # 仓库入口
```

## 🛠 构建

```powershell
./gradlew.bat :app:assembleRelease
```

需要 Android SDK、NDK、CMake/Ninja、Rust 工具链（含 `cargo-ndk` 与 android target）与 JDK 17+。
Gradle 用仓库自带 wrapper（9.7.1）。完整流程见 [`docs/build.md`](docs/build.md)。

## 🤝 参与贡献

**Issue**：使用中遇到问题、发现异常行为，或对功能有建议，都欢迎提交
[Issue](https://github.com/xunyyds/xpatch-manager/issues)。提交前请尽量说明设备型号、
Android 版本、复现步骤与相关日志，这样能大幅加快定位。

**Pull Request**：欢迎有能力、有意愿的开发者参与共建。修复缺陷、完善适配、
改进界面与文档的 PR 都欢迎；涉及内核与注入流程的改动，请先在 Issue 里沟通方案。
分支约定、提交信息格式与代码风格见 [`docs/CONTRIBUTING.md`](docs/CONTRIBUTING.md)。

## 🙏 致谢

XPatch 的 ART Hook 能力由 **LSPlant** 提供，内联 Hook 由 **Dobby** 提供。
注入流程、过签方案、模块加载与 API 封装层在实现过程中参考了 **FPA**（`fun.fpa`）等
优秀项目的设计；同时受益于 LSPatch、NPatch、LSPosed、XposedBridge、libxposed、
AndroidLiquidGlass、Miuix、Shizuku 等开源项目。
更多说明见 [`docs/ACKNOWLEDGEMENTS.md`](docs/ACKNOWLEDGEMENTS.md)。

## ⚖️ 许可与声明

- 本项目自身代码以 **MIT** 发布，全文见 [`LICENSE`](LICENSE)；
- 内核与部分组件来自第三方，版权归各自作者，**不在本项目 MIT 授权范围内**，详见致谢清单；
- 本项目为个人技术研究项目，与 Google、LSPosed、LSPatch、NPatch、FPA 官方均无隶属关系；
- 若您是权利人，认为本项目包含未获授权的内容，请邮件联系 **3069670151@qq.com**，
  我们会在核实后尽快处理（下架 / 补充署名 / 替换实现）。

<div align="center"><sub>Made with ❤️ for the Android modding community</sub></div>
