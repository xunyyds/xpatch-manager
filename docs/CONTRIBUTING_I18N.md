# 翻译贡献指南

## 目录规范

`app/src/main/res/values/strings.xml` 是唯一的中文源语言基线，未限定 locale 时显示。其他语言放在标准 locale 目录：`values-en`（英文全文译文）、`values-zh-rTW`、`values-ja`、`values-ru`、`values-in` 等。

- 目录名必须是 Android 标准限定符；不得写 `values-id`，印尼语是 `values-in`。
- 新增 key 先加入默认 `values/strings.xml`，其他语言只能翻译已存在的 key。
- 目标语言的 key 是默认文件的子集；缺失译文允许回退默认中文。
- 占位符集合必须与默认资源一致；顺序不同、集合相同即放行。

`.github/workflows/i18n.yml` 在每次 PR 与 main push 上执行五项门禁：

1. 所有 `values*/strings.xml` 可被 XML 解析。
2. 目标语言 key 是默认 `values/strings.xml` 的子集。
3. 占位符集合与默认资源一致（顺序不同放行）。
4. 语言目录名在白名单内，拦截 `values-id` 这类错误。
5. 仅由资源文件构成的 PR 只允许改 `values*/strings.xml`；夹带代码改动的代码 PR 不受此限。

## 贡献流程

- 只改目标语言的 `strings.xml`，不改代码，不改默认源 `values/strings.xml`。
- 保留占位符（`%1$s`、`%2$d`）、XML 标签、转义字符和复数结构。
- 不重排 key，不整文件格式化。
- 一个 PR 聚焦一种语言或明确范围；附界面截图更佳。
- 提交前在本地跑检查：`python3 tools/check_i18n.py xml`、`python3 tools/check_i18n.py keys`、`python3 tools/check_i18n.py placeholders`、`python3 tools/check_i18n.py dirs`。

## PR 审查清单

- [ ] 只改翻译资源，没有夹带代码改动。
- [ ] 占位符、XML 标签、转义完整。
- [ ] key 顺序和文件结构稳定。
- [ ] 语言目录命名正确。
- [ ] 缺失译文回退默认中文，而不是留空或写错。

## 发布前检查

- 构建确认资源合并无冲突：`./gradlew.bat :app:assembleRelease`。
- 抽查 Manager 设置页的语言切换对新语言生效。
- README 多语言链接与新增语言同步。

## 资源组织与语言选择

- 语言目录与命名见「目录规范」；英文译文在 `app/src/main/res/values-en/strings.xml`。
- 品牌与专有名词（XPatch、GitHub Releases 等）标 `translatable="false"`，不翻译。
- 资源文件不写注释；需要说明的内容写在本文件或提交信息里。
- 新增 key 沿用所在页面的既有前缀（`home_`、`config_`、`logs_` 等）。
- 应用内语言由 `AppLanguage` 枚举统一管理（`app/src/main/java/io/xpatch/data/AppLanguage.kt`），每种语言有 code、显示名资源与 locale。
- 语言选择含「跟随系统」，按系统首选语言匹配 `AppLanguage`，系统语言不受支持时回退默认中文。
- 新增语言：枚举里加一项、在 `values-<locale>/strings.xml` 补全全部 key、在 `R.string.language_*` 添加该语言的显示名。

## 译者署名

译者署名统一记录在本文档

- 简体中文 / XPatch 项目
- English / GAK747 (PR #6)
