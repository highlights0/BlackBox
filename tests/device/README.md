# Android 17 启动崩溃回归

2026-12-18 在 OnePlus PJE110（Android 17 / API 37 / arm64）上复现：
《曙光英雄》`cn.jj.log` 的 `LaunchScreenActivity` 在应用主题初始化阶段退出。

异常链路：

```text
TaskDescriptionCompat.fix -> getApplicationIcon
ApplicationPackageManager.getUserBadgedIcon
OplusMultiAppManager.getService
IBinder.getExtension
java.lang.IllegalStateException: Method is not implemented
```

框架把 `BinderInvocationStub` 放入系统服务缓存，但只代理了旧版 `IBinder` 的方法。
ColorOS 查询系统服务的扩展 Binder 时，调用了新版 `IBinder.getExtension()` 的默认实现，
该实现直接抛异常。此次崩溃发生在 Unity 引擎启动之前。

修复在 `BinderInvocationStub` 中实现 `getExtension()` 并转发给真实 Binder。
项目仍使用旧 SDK 编译，因此通过反射调用隐藏接口，不加 `@Override`；旧系统没有该接口时
返回 null。真实服务抛出的 `RemoteException`、运行时异常和 Error 保持原样传递。

## 构建独立测试版

按照根目录 AGENTS.md 配置 JDK 11、Android SDK、NDK 与 CMake 后执行：

```powershell
.\gradlew.bat -Pandroid17Test :app:assembleBlackBox64Debug
.\gradlew.bat -Pandroid17Test :app:lintBlackBox64Debug
adb install -r app/build/outputs/apk/BlackBox64/debug/app-BlackBox64-debug.apk
```

独立包名为 `top.niunaijun.blackboxa64.android17`，名称为“BlackBox Android17测试”。
仅指定 `-Pandroid17Test` 时启用独立包名，原安装包与其数据可同时保留。

## Binder 接口设备测试

先构建 debug APK，再连接一台有 `IBinder.getExtension()` 的设备：

```powershell
.\tests\device\run-binder-tests.ps1 -Sdk <Android-SDK目录> -Jdk <JDK11目录> -Apk <debug-APK路径>
```

脚本要求 SDK Platform 28 与 Build Tools 30.0.3。它只编译测试入口，通过 `app_process`
加载所选 APK 中的实际框架类；不安装 APK，也不修改应用数据。

测试验证系统 `IBinder` 接口的实际方法分发、扩展 Binder 的对象身份、null 扩展，以及三类异常的
原样传递。原手机 APK 在第一项测试中复现同一 `Method is not implemented`；修复 APK 五项全部通过。

原有 `tests/compat/ClientTransactionCompatTest.java` 的 15 项 JVM 回归也全部通过。
独立测试版已在同一手机上进入 Unity 游戏画面，完成资源解压并进入着色器编译，未再出现启动页闪退。
完整登录与对局尚未验证，也未据此宣称覆盖其他 Android 17 ROM 或全部游戏。
两次 APK 构建成功。Lint 任务完成，但报告仍有四项旧代码的 `Iterable.forEach` 最低 API 报错及
两项第三方 Lint 版本警告；均不位于本次修改的 Binder 代理中。
