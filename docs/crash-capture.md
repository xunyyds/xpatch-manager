# 宿主崩溃捕获

宿主进程的崩溃捕获完全在注入宿主的 runtime dex 与 hook_core 内存活：与宿主同进程、同 UID，不需要使用情况访问，也不需要任何系统权限。

## 捕获类型

| 类型 | 机制 |
|---|---|
| `java` | `Thread.setDefaultUncaughtExceptionHandler` 记录异常链与全线程栈，再链回原 handler |
| `native` | `sigaction` 六个信号 + 备用信号栈 + ucontext 栈展开 |
| `anr` | 用户态 watchdog 线程向主线程 Looper 投探针，超时抓全线程栈 |
| `exit` | 下次启动读本进程的 `ActivityManager.getHistoricalProcessExitReasons`，无需权限 |
| `startup` | 最早入口写 boot.state，逐 stage 推进，下次启动发现未完成即补记录 |

## 记录格式 XCR1

纯文本 UTF-8，文件名 `<timeMillis>-<pid>-<tid>-<kind>.xcr`，首行 `XCR1 <kind>`，其后
`key=value` 行，`---` 之后为正文。目录为宿主自己的
`Android/data/<pkg>/.crash/`（回退 `files/xpatch-crash/`）。文末为 `crc32=<hex>`、
`bytes=<n>`、`XCR1-END` 三行，解析器校验长度与 CRC32，不完整的记录判 Unreadable。

## 入口

`CoreEntry.loadAppInPack` 在 `XpInit.startInit()` 之前调用 `CrashCapture.install`；
`XpInit.runStep` 推进 startup stage，成功后 `CrashCapture.complete()`。
`hook_core.so` 加载后由 `CrashCapture.onNativeLoaded()` 调用 `NativeCalls.crash_init`。
