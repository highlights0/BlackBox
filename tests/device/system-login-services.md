# 系统登录服务导入与 16 KB 对齐

部分渠道游戏依赖“移动服务”等后台组件。设备设置能看到它们，但旧版导入列表
无条件排除了所有 `FLAG_SYSTEM` 应用，连更新到 `/data/app` 的预装服务也会被隐藏。
无启动图标不是排除条件。

导入方法：打开对应分身空间的添加应用列表，在右上角菜单勾选
“显示系统应用（含登录服务）”，搜索服务名称或包名，再导入到与游戏相同的空间。
此开关会记住选择，CPU 架构兼容检查仍然保留。后台服务无需单独打开，由游戏调用。
列表现在扫描完成后再发布结果，切换开关时保留搜索词；返回页面后也保留正常的观察者生命周期。

本机的 OPPO 渠道还依赖 `com.oplus.account`（账号中心），需要与 `com.heytap.htms`
一起导入游戏所在空间。导入应用不复制手机上的账号数据，首次使用需要在容器内登录。

2026-12-18 在 OnePlus PJE110、Android 17 / API 37、arm64 上验证：

- `com.heytap.htms`（移动服务）带有 `SYSTEM / UPDATED_SYSTEM_APP` 标记，且没有桌面启动 Activity。
- 开启系统应用后可以搜索到并导入 User 0，安装状态已持久化。
- 导入后的包信息保留了两个 split APK；服务清单包含 `MSP_CORE_SERVICE`、`v1_SERVICE` 和
  `KEY_CHAIN_SERVICE` 对应的组件。此检查没有代替真实账号登录验证。

系统兼容性弹窗另外指出 `libpine.so` 与 `libblackbox.so` 的 ELF LOAD 段只有 4 KB 对齐。
两个 CMake 目标现在显式使用 `-Wl,-z,max-page-size=16384`，旧 NDK 构建也能生成 16 KB 对齐的库。
Pine 和 native IO hook 的页大小计算已有 `sysconf(_SC_PAGESIZE)`，不使用固定的 4 KB 页大小。

构建独立测试版并检查最终 APK：

```powershell
.\gradlew.bat -Pandroid17Test :app:assembleBlackBox64Debug
python tests/compat/check_apk_16kb.py app/build/outputs/apk/BlackBox64/debug/app-BlackBox64-debug.apk
```

检查脚本验证 APK 内所有 native 库的 LOAD 段，以及未压缩库在 ZIP 中的文件偏移。
修复前的 APK 因 `LOAD alignment is 0x1000` 失败；修复后两个库均通过，所有 LOAD 段
的 `p_align` 均为 `0x4000`。当前 APK 使用压缩的 native 库，由系统解压后加载。
手机上的安装包 SHA-256 与验证过的 APK 一致，`dumpsys package` 显示 `pageSizeCompat=0`。
原有五项 Binder 扩展接口设备回归测试也通过。

此手机的实际内存页大小为 4096；16 KB 页大小设备上的运行仍需额外验证。

## 渠道登录一直加载

仅显示并导入移动服务，不能保证 SDK 的认证流程正常。Android 17 实机日志定位到以下问题：

- 初始化 guest ApplicationInfo 时缺少 `GET_META_DATA`，SDK 读取不到清单中的客户端配置。
  绑定应用时现在保留元数据，Provider/Application 初始化期间也能读取。
- 虚拟 Provider 的 AttributionSource 被改成宿主 uid，而接收端 Binder hook 返回虚拟调用 uid，
  `AttributionSource.enforceCallingUid` 因此拒绝调用。虚拟调用现在传递 guest 身份，真实 Provider
  使用宿主身份；先复制 AttributionSource，避免污染 Context 缓存的身份、tag 和调用链。
- `queryIntentReceivers` 按精确类型寻找 `Number.class`，无法匹配 Integer/Long，拆箱 null
  导致渠道登录页“跳转失败”。现在通过 Number 的实际值兼容 int/long flags。
- 设备系统设置 `USERCENTER_ACCOUNT_LOGIN=1` 表示手机账号已登录，但容器账号数据库为空。
  SDK 错误走静默认证，返回 `-2007` / `-319003`。六个已知的 OPPO 账号状态设置现在保存在
  对应空间的账号中心数据目录，默认未登录，由现有 SystemCallProvider 在服务端串行持久化。
  服务端根据实际调用进程确定空间，清除/卸载账号中心时这些设置随其数据清除。
  账号状态观察者保留原始 settings URI，登录/退出后通知同一空间的 SDK 更新缓存。

状态设置隔离仅在当前空间已导入且没有配置直通 `com.oplus.account` 时启用，
不改写手机系统设置，也不复制手机账号凭证。其他系统设置保持原有处理逻辑。

设备回归命令：

```powershell
.\tests\device\run-login-tests.ps1 -Sdk <Android-SDK目录> -Jdk <JDK11目录> -Apk <debug-APK路径>
```

脚本加载最终 APK 中的实际实现，35 项测试覆盖 AttributionSource 的复制与身份边界、
广播接收器查询的 int/long flags、账号状态的持久化及空间隔离、观察者通知与注销。
其中八项验证安装包/应用列表的设备实际接口返回类型、数据保留、Parcel 往返与空列表。
旧版 APK 的广播查询回归能复现同一空指针，修复后两种 flags 均通过。
测试只使用临时状态目录和模拟服务，不读取账号或登录凭证。

2026-12-18 实机从渠道游戏拉起容器内账号中心，经过本人登录后，最新测试版已完成渠道认证，
进入游戏的“创建角色”页面。未代为创建角色，尚未验证对局。

## Android 17 安装包查询闪退

游戏启动后，`com.jj.mps.JJMpsRuntime.getInstalledApps` 调用 `getInstalledPackages`，
曾连续触发以下异常：

```text
ClassCastException: Couldn't convert result of type android.content.pm.ParceledListSlice
to android.content.pm.PackageInfoList
```

API 37 设备的 `IPackageManager.getInstalledPackages(long, int)` 返回类型已改为
`PackageInfoList`（继承 `ParceledListSlice`），旧代理仍返回基类，因此在 Java Proxy 返回值
转换处直接崩溃。代理现在根据实际 Method 的返回类型构造列表，不再固定返回基类。
旧系统仍使用原有的 List/ParceledListSlice 分支，不通过 SDK 版本号猜测接口形态。

设备测试经过真实 `IPackageManager` Java Proxy，旧测试 APK 能复现完全相同的异常，
修复 APK 的八项列表测试通过，并保留应用列表隔离及 Parcel 序列化行为。
修复版已覆盖安装到独立测试包；游戏进程持续运行并进入角色创建页，未再复现此闪退。
