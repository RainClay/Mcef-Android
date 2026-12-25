# MCEF for Android

把 **Cefrium**（Chromium Embedded Framework 的原生 Android 移植）包装成
**JCEF 的 Java API**，让依赖 `org.cef.*` 的 mod 能跑在 Android 上的
Minecraft 里，**不改一行消费方代码**。

# 声明

本项目使用AI制作，感谢理解。
如果有疑问请提交Issue

两套已验证的组合：

| 组合                              | 消费方                    | 状态        |
| --------------------------------- | ------------------------- | ----------- |
| MC **1.20.1** / Forge 47.4.28     | WebDisplays               | ✅ 实机验证 |
| MC **26.1.2** / Fabric 0.20.1     | LiquidBounce 0.38.0       | ✅ 实机验证 |
| MC **1.21.1** / NeoForge 21.1.268 | WebDisplays(NeoForge移植) | ✅ 实机验证 |

宿主环境：Zalith Launcher 2 + MobileGlues。

> 理论上Fold Craft Launcher + MobileGlues也可以用
> 如果遇到警告请选择无视风险! 因为FCL查modid 本mod还是上游的modid

---

## 仓库结构

```
Mcef_Android/
├── 1.20.1/        MC 1.20.1 / Forge 工程
├── 26.1.2/        MC 26.1.2 / Fabric 工程
└── 1.21.1/        MC 1.21.1 / NeoForge 工程
plugin/            引擎插件 APK：host 服务 + Cefrium + libcef.so
native/
└── mcef_bridge/   libmcef.so 的 C++/JNI 源码
docs/
├── mod.md          1.20.1 的详细文档（架构、三重包名、帧驱动、踩坑）
├── fabric-26.1.2.md 26.1.2 的差异与渲染管线对接
├── plugin.md       插件的安装、设置、IPC 协议与握手
└── native.md       native 层的设计决定与握手协议
```

各工程独立构建，只有 IPC 协议（握手版本号）需要同步。

---

## 三重包名

实现只写一份，用转发层适配不同消费方的包名。

```
com.mcefandroid.mcef      本体 —— 12 个类，所有实现都在这里
├── com.cinemamod.mcef    转发 —— WebDisplays 按上游 CinemaMod 的包名编译
└── net.ccbluex...mcef    转发 —— LiquidBounce 按 CCBlueX 的包名编译
```

转发方式分两种，取舍不同：

| 类                                                                   | 方式         | 本体加方法时                           |
| -------------------------------------------------------------------- | ------------ | -------------------------------------- |
| `MCEFBrowser` / `MCEFRenderer` / `MCEFClient` / `MCEFApp` / listener | **继承本体** | 自动可用                               |
| `MCEF` / `McefNative`                                                | **静态转发** | 要手工补一个，否则 `NoSuchMethodError` |

**`MCEFBrowser` 不能只做委托。** LB 有三处依赖它是
`org.cef.browser.CefBrowser` 的子类型：`onAfterCreated` / `onLoadEnd` 的形参、
`getBrowserByApi` 的反查、`markInitialized` 的置位。写成「独立类 + delegate
转发」时 `instanceof` 为 false，反查永远落空，表现是 30 秒后超时报错、之后点什么都没反应。

也**不能直接继承本体** —— 本体的 `getRenderer()` 返回本体渲染器类型，
Java 不允许只按返回类型重写，而 LB 需要自己的渲染器类型。
最终写成 `extends CefBrowserOsr implements BrowserBackend`，内部持有 delegate。

JNI 侧 `kTargetClasses` 登记三个包名，`RegisterNatives` 对三者都生效。

---

## 架构

```
MC JVM（纯 OpenJDK，加载不到 android.*）
  └── 消费方（WebDisplays / LiquidBounce）
        └── com.mcefandroid.mcef.*    零 android 依赖
              ├── org.cef.*           JCEF API 兼容层
              └── McefNative（JNI）
                    └── libmcef.so    ← 引擎插件 APK 的 lib/arm64-v8a/
                          └── IPC socket 127.0.0.1:39090
                                └── host 进程（引擎插件内）
                                      ART + Cefrium + libcef
```

**Cefrium 只跑在引擎插件的 host 进程里，MC 侧完全不接触它。**
Cefrium 的 API 签名里有 `android.content.Context`、`android.view.KeyEvent`，
而 MC 跑在纯 OpenJDK JVM 里，直接引用就是 `NoClassDefFoundError`。

### 帧驱动：拉取式

```
MC 侧 tick()  →  getFrameInfo()  →  copyFrame()  →  onPaint()
                                                      ├── 裸 GL 上传（WebDisplays 用）
                                                      └── FrameListener → GpuTexture 上传（26.x 用）
```

IPC 是**应答式**的 —— 不发 `getFrameInfo` 就不给帧。所以消费方必须有东西
去驱动 `tick()`。LB 从不调 `tick()`，只在 `texture` 属性里读渲染器，
于是我们把驱动点放在 `getRenderer()` / `getTextureSetup()` 里。

---

## 构建

### 1.20.1 / Forge

```bash
cd Mcef_Android/1.20.1
bash gradlew build
# 产物：build/libs/mcef-forge-2.4.0-1.20.1-android.jar
```

Java 17+，ForgeGradle 6。`libs/` 是可选本地覆盖入口。

### 26.1.2 / Fabric

```bash
cd Mcef_Android/26.1.2
bash gradlew build
# 产物：build/libs/mcef-fabric-26.1.2-android-2.4.0.jar
```

**JDK 25 + Gradle 9.5.1**（MC 26.x 的 class 文件是 version 69）。
26.x 的 Fabric 与 1.x 有四处不同，照抄 1.20.1 会直接构建失败：

1. 插件 id 是 `net.fabricmc.fabric-loom`（没有 `-remap` 后缀）
2. 依赖用 `implementation` 而非 `modImplementation`
3. 不写 `mappings` 行 —— 26.1 起 MC 不再混淆
4. 要用 `HudElementRegistry`，`HudRenderCallback` 已被移除

### native 桥

```bash
cd native/mcef_bridge
clang++ -shared -fPIC -O2 -std=c++17 -fvisibility=hidden \
  -I include src/*.cpp -llog -o libmcef.so
```

CMake 3.22+ / NDK / `arm64-v8a` / `android-24`，产物约 135 KB。

### 引擎插件

```bash
cd plugin
bash gradlew :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk（约 160 MB）
```

预编译产物见 [Releases](../../releases)。

---

## 能力边界

> 下表是**本项目当前实现**的能力边界，不代表 Cefrium 的上限。
> 标注「本项目未升级」的项，引擎侧已有 API，只是 host 还没接。

| 功能                      | 状态                   | 说明                                                                                     |
| ------------------------- | ---------------------- | ---------------------------------------------------------------------------------------- |
| **画面渲染**              | ✅                     | OSR；1.20.1 走裸 GL，26.1.2 走 `GpuTexture`                                              |
| **鼠标**                  | ✅                     | move/down/up/wheel，含 LB 的 `sendMouse*` 四参形态                                       |
| **键盘**                  | ✅                     | 字符走 `imeCommitText`，按键走 `sendKeyEvent(KeyEvent)`。**五参版要 Windows 键码，别用** |
| **JS 查询**               | ✅                     | `cefQuery` 往返                                                                          |
| **JCEF 生命周期回调**     | ✅                     | `onAfterCreated` / `onLoadEnd` 由转发层主动派发                                          |
| **IPC 握手**              | ✅                     | 首包必须 `{cmd:hello, protocol, token}`，3 秒超时断开                                    |
| **画质档**                | ✅                     | 720p / 900p / 1080p / 1440p / **自动（跟随消费方）**                                     |
| **帧率上限**              | ✅                     | 15 / 30 / 60 / 不限                                                                      |
| **暂停保护**              | ✅                     | 暂停时仍拉帧，但跳过 GL 上传                                                             |
| **`N_DoMessageLoopWork`** | ⚠️ 空实现              | 宿主进程自己挂在 Android Looper 上，MC 侧没有循环可泵                                    |
| **标题回调**              | ❌ `getTitle()` 恒空串 | Cefrium 0.21.0 已提供，本项目未升级                                                      |
| **光标监听**              | ❌ 不会触发            | 两侧都没有 cursor 命令                                                                   |
| **资源拦截**              | ⚠️ 只能放行/拦截       | Cefrium 0.21.0 的 `CefriumResourceInterceptor` 可改写响应，本项目未升级                  |
| **子 frame**              | ⚠️ 只支持主 frame      | Cefrium 0.19.0 起有 `PopupHandler.onCreateWindow`，本项目未接入                          |
| **前进/后退**             | ❌ 空实现              | IPC 协议没有这两个命令                                                                   |

---

## 踩过的坑

按代价排序，每一条都真实咬过人。

**JVM 按「全限定名 + 描述符」匹配方法，差一个字符就是不匹配。**
下面这些都表现为 `NoSuchMethodError` / `NoClassDefFoundError`，
**编译期发现不了**（消费方不在编译 classpath 上），只有实跑才暴露：

| 写的                                              | 该写的                              | 差异                         |
| ------------------------------------------------- | ----------------------------------- | ---------------------------- |
| `getSettings()` 返回内部类 `MCEF.Settings`        | 顶层 `MCEFSettings`                 | 嵌套类 ≠ 顶层类              |
| `setOkHttpClient(Object)`                         | `setOkHttpClient(OkHttpClient)`     | 参数类型是签名的一部分       |
| `getClient()` 返回 `com.mcefandroid...MCEFClient` | `net.ccbluex...cef.MCEFClient`      | 返回类型同理                 |
| `void addLifeSpanHandler(...)`                    | `CefClient addLifeSpanHandler(...)` | 上游支持链式调用             |
| `sendMouseMove` 靠继承                            | 本类必须声明                        | LB 用 `invokevirtual` 到本类 |

**还有一类更隐蔽：源码对、字节码错。** 顶部写了
`import com.mcefandroid.mcef.MCEFClient;` —— **单类型导入优先级高于同包类**，
于是源码里的 `public static MCEFClient getClient()` 被静默解析成父类类型。
编译期不报（方法体返回父类实例给父类返回类型，合法），只有消费方按它
编译时的描述符调用才炸。

所以这类转发层**改完必须 `javap` 验证**：

```bash
javap -p com/cinemamod/mcef/MCEFBrowser.class | grep -F 'getRenderer'
# 协变覆盖应该看到两个签名，少一个就不对
```

**工厂不能用 `ThreadLocal`。** 转发包的静态块在 `modloading-worker` 线程
执行，浏览器在 `Render thread` 创建 —— ThreadLocal 在后者读到 `null`，
工厂静默失效，表现为 `ClassCastException`。用 `static volatile`。

**JSON 解析别停在「值」上。** `{"event":"url","id":1,"url":"http://..."}`，
朴素地 `find("\"url\"")` 会先命中 `event` 的**值** `"url"`，解析出来就是
字面量 `url`。然后 `reload()` 把这个错值回灌进 `pendingUrl`，自我污染后
再也恢复不了。判据是「候选位置后面紧跟 `:` 才算键」。

**画布尺寸必须在构造时传。** `create` 命令在构造那一刻就发给宿主了，
事后 `resize()` 只是补一次 `setSize`——宿主会先按默认尺寸建一遍再改，
而且画质档还可能直接忽略后续 `setSize`。

**画布尺寸也不是坐标空间。** WebDisplays 的 `hit2pixels()` 按
`方块尺寸 * 16 - 4 再 * 8` 算出 resolution（1×1 屏幕是 96×96），
交给鼠标方法的坐标范围是 `0..resolution`。但 LiquidBounce 自己已经
按 `viewport * quality` 换算过了 —— 再换一次就错得更多。
「WD 兼容」这个开关管的就是这个区别。

**`sendKeyEvent` 有两个重载。** 五参版要 Windows 虚拟键码；按
`(keyCode, scanCode, modifiers, action, char)` 猜着传会让 `type` 位置
收到键码值，非法 type 让 native 直接崩 —— 无 Java 异常、无 `hs_err`。
用 `sendKeyEvent(android.view.KeyEvent)`。

**`GL_UNPACK_*` 会被污染。** MobileGlues 的 `mg_upload_fix_t` 按
`ROW_LENGTH` / `ALIGNMENT` / `SKIP_ROWS` / `SKIP_PIXELS` 推算源步长，
别的 mod 留下的非默认值会让它按错误步长读，越过 buffer 末尾。
上传前后必须隔离并还原。

**26.x 的 `writeToTexture` 参数顺序没有文档。**
`(texture, buffer, format, mipLevel, 占位, x, y, width, height)` ——
`mipLevel` 后面有一个不用的参数必须占位。少传一个就整体左移，
错误信息是 `Dest texture (1280x720) is not large enough to write
a rectangle of 720x0 at 0x1280`。

**26.x 的 `lwjgl-freetype` 拉不下来。**
`org.lwjgl:lwjgl-freetype:3.4.1-mojang-2.15.0.3` 是 Mojang 对 LWJGL 的
rebuild，只在 `libraries.minecraft.net` 上，而那个 maven 没有 Gradle
需要的元数据索引。声明多少次仓库都解析不到 —— 只能手动下载 jar 到
`libs/`，用 `exclude` + `files()` 补回来。

**别用 `catch (Throwable ignored)` 吞掉渲染异常。**
有一轮画面全黑、日志干干净净，就是因为 `writeToTexture` 的异常被静默
吞了。加了日志一次就定位到。

更多见 `docs/mod.md` 的「实战踩坑记录」。

---

## 与上游的关系

| 项         | 上游 CinemaMod mcef-forge | 本项目                                    |
| ---------- | ------------------------- | ----------------------------------------- |
| 底层       | JCEF → libcef（桌面 C++） | libmcef.so → IPC → 引擎插件里的 Cefrium   |
| 平台       | 桌面（Windows/Mac/Linux） | **仅 Android**                            |
| 引擎初始化 | MCEF 自己下载/加载 libcef | 引擎插件负责，MC 侧只连 IPC               |
| 包名       | `com.cinemamod.mcef`      | 三重：`com.mcefandroid`（本体）+ 两个转发 |
| JNI 绑定   | 无                        | `JNI_OnLoad` 动态注册（符号名不含包名）   |

`org.cef.*` 是**按 JCEF 的公开 API 重新写的实现**，不是拷贝；
`com.cinemamod.mcef.*` / `net.ccbluex...mcef.*` 保持同名同签名以兼容消费方。
上游代码一行没用。

---

## 版权

- 本仓库代码：见 [LICENSE](LICENSE)（GPL-3.0）
- JCEF 的 API 形状来自 Chromium/CEF（BSD-3-Clause）
- 上游 [CinemaMod MCEF](https://github.com/CinemaMod/mcef) 为 LGPL-2.1

### Cefrium

[Cefrium](https://cefrium.com/)（Android 原生 CEF 移植）是**双许可**的
（[原文](https://codeberg.org/cefrium/cef-android/src/branch/android-port/LICENSE-CEFRIUM.md)）：

| 许可                   | 适用                                                                                                    |
| ---------------------- | ------------------------------------------------------------------------------------------------------- |
| **LGPL-3.0-or-later**  | 所有人，含商业与闭源应用。改动 SDK 本身需以同许可共享；应用代码可保持闭源                               |
| **Cefrium Commercial** | 无法满足 LGPL 条款的产品（如消费级设备不提供 Installation Information），属 Production / Fleet 支持计划 |

`libcef.so` 内部的第三方组件另有其许可，例如 FFmpeg 为 LGPL-2.1，
这些义务不因商业许可而变化。

### 二进制分发

**引擎插件 APK 里确实打包了 Cefrium 二进制**，并在 Releases 分发：

```
lib/arm64-v8a/libcef.so          201.8 MB
assets/icudtl.dat                  8.9 MB
assets/resources.pak               1.2 MB
assets/*.pak                       0.5 MB
```

这正是 LGPL-3.0 的适用场景 —— 分发二进制时需一并满足其条款：

- 提供对应源码（Cefrium 的 [cef-android](https://codeberg.org/cefrium/cef-android) 仓库）
- 保留版权与许可声明（`LICENSES/` 目录、REUSE 元数据）
- 允许使用者替换/重新链接该库（LGPL 第 4 条，共享库形式即可满足）

本仓库自身代码按 GPL-3.0 发布；插件里那部分二进制仍归 Cefrium 的
LGPL-3.0（或另取的商业许可）。

---

## 相关项目

- [Releases](https://github.com/RainClay/Mcef-Android/releases) —— 预编译的 jar、so 与插件 APK
- [WebDisplays](https://github.com/CinemaMod/webdisplays)（MIT）—— 1.20.1 的消费方
- [LiquidBounce](https://github.com/CCBlueX/LiquidBounce)（GPL-3.0）—— 26.1.2 的消费方
- [CinemaMod MCEF](https://github.com/CinemaMod/mcef)（LGPL-2.1）—— 同类项目的桌面实现，本项目未复用其代码
