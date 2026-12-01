# 贡献指南

## 提交信息

使用[约定式提交](https://www.conventionalcommits.org/zh-hans/v1.0.0/)，标题用中文简洁描述，**不要使用括号**：

```
feat: 模块加载器支持 APK 内原生库
fix: 修复多进程解包同一文件的竞态
docs: 补充 Android 17 兼容性说明
refactor: 重构加载器链
```

## 分支与流程

1. 从 `main` 切出 `feat/xxx` 或 `fix/xxx`；
2. 修改后本地自测：`./gradlew.bat :app:assembleRelease` 能从源码生成内核 dex 与两个 ABI 的 `hook_core.so`（都在 `build-app/generated/xp-assets/xp/`）；
3. 提交 PR，描述里写清楚**现象 / 根因 / 方案 / 验证方式**。
