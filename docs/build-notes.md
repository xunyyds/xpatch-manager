# 构建备注（沙箱 / CI）

无图形界面、受限文件系统的环境跑 `assembleRelease` 时参考这里。常规构建流程见 [`build.md`](build.md)。

## 环境变量

| 变量 | 作用 |
| --- | --- |
| `GRADLE_USER_HOME` | Gradle 缓存与 wrapper 发行版目录，指向一个可写位置 |
| `GRADLE_RO_DEP_CACHE` | 可选，只读依赖缓存 |
| `JAVA_HOME` | JDK 17+，Gradle 与 `d8` 都需要 |

```powershell
$env:GRADLE_USER_HOME = '<可写的缓存目录>'
$env:JAVA_HOME        = '<JDK 17+ 安装目录>'
```

仓库自带 Gradle wrapper（9.7.1），`GRADLE_USER_HOME/wrapper/dists/` 里已有发行版时无需联网。

## 常用参数

```powershell
./gradlew.bat :app:assembleRelease -Dkotlin.compiler.execution.strategy=in-process
```

沙箱里 Kotlin 守护进程起不来时，用上面的参数改为在 Gradle 进程内编译。

| 参数 | 作用 |
| --- | --- |
| `-Pxp.stub.javaVersion=` / `-Pxp.stub.minApi=` | 覆盖引导桩的 javac 版本（默认 11）与 d8 `--min-api`（默认 29） |
| `-Pxp.stub.verifyStrict=false` | 放宽 `verifyStubDex` 的签名校验 |
| `-Pxp.cargo=` / `-Pxp.cargoHome=` / `-Pxp.rustupHome=` | 覆盖 Rust 工具链路径 |
| `-Pxp.cargoOffline=true` | cargo 离线构建 |
| `--no-problems-report` | 跳过 Gradle 问题报告写盘 |
