# mcef-forge-1.20.1

让 **WebDisplays** 这类依赖 JCEF API 的 mod，在 **Android + MC 1.20.1 Forge** 上跑起来。

做法：按 JCEF 的公开 API 重写 `org.cef.*` / `com.cinemamod.mcef.*` 两层，
底层不接 JCEF 的 libcef，而是接引擎插件里跑着的 **Cefrium**（通过 `libmcef.so` 的 IPC）。

- 版本：`2.4.0-1.20.1-android`
- 许可证：[GPL-3.0-or-later](LICENSE)
- 目标：Forge 1.20.1（`47.4.0`），Java 17 字节码
- modId：`mcef`（与上游同名，见下方「与上游的关系」）

---

## 架构

```
MC JVM（纯 OpenJDK，加载不到 android.*）
  └── com.cinemamod.mcef.*        转发层（本文件所在的包）
        ├── com.mcefandroid.mcef.*  本体，所有实现
        ├── org.cef.*             本项目（JCEF API 兼容层）
        └── McefNative（JNI）
              └── libmcef.so
                    └── IPC  socket 127.0.0.1:39090
                          └── 引擎插件的 .cefhost 进程（ART + Cefrium + libcef）
```

## 三重包名

实现只写一份，用转发层适配不同消费方的包名：

```
com.mcefandroid.mcef      本体 —— 所有实现都在这里
├── com.cinemamod.mcef    转发 —— WebDisplays 按上游 CinemaMod 包名编译
└── net.ccbluex...mcef    转发 —— LiquidBounce 按 CCBlueX 包名编译
```

JNI 侧 `kTargetClasses` 登记三个类名，`RegisterNatives` 对三者都生效。
各版本目录共享同一份 `org.cef` 与 `com.mcefandroid`，版本号因此统一。

### 转发层怎么写：继承 + 补类型敏感的几处

绝大多数方法靠继承就够。但有两类必须在本包**显式声明**：

1. **参数或返回值是本包的类** —— 父类签名用的是 `com.mcefandroid` 那套，
   描述符对不上，消费方按自己的包名调就是 `NoSuchMethodError`
2. **返回值需要协变** —— 比如 `getRenderer()` 要返回本包 `MCEFRenderer`

```java
// 参数跨包：本包接口继承本体接口，直接强转转发
public void setCursorChangeListener(MCEFCursorChangeListener listener) {
    super.setCursorChangeListener(
            (com.mcefandroid.mcef.listeners.MCEFCursorChangeListener) listener);
}

// 返回值跨包：协变覆盖，JVM 会自动生成 bridge 兼顾两条路径
@Override
public MCEFRenderer getRenderer() { ... }
```

协变覆盖要求**实例本身就是子类**，光改返回类型不够。所以本体留了三个
工厂钩子，转发包在静态块里注册：

| 工厂                 | 作用                                             |
| -------------------- | ------------------------------------------------ |
| `setBrowserFactory`  | 造本包的 `MCEFBrowser`，让 `instanceof` 判得中   |
| `setClientFactory`   | 造本包的 `MCEFClient`，让 `getClient()` 返回子类 |
| `setRendererFactory` | 造本包的 `MCEFRenderer`，支撑上面的协变覆盖      |

**三个工厂都必须是 `static`，不能用 `ThreadLocal`。** 转发包的静态块通常在
`modloading-worker` 线程执行，浏览器在 `Render thread` 创建 —— ThreadLocal
在后者读到 `null`，工厂静默失效，表现为 `ClassCastException`。

### 改完必须 javap 验证

源码「看起来有方法」和字节码「有那个描述符」是两回事。这个项目里
两个最隐蔽的 bug 都是**源码对、字节码错**：

- 顶部写了 `import com.mcefandroid.mcef.MCEFClient;`（单类型导入优先级高于
  同包类），源码里的 `public static MCEFClient getClient()` 被静默解析成父类
- 局部替换误删了方法声明，父类恰好有同名不同类型的方法，编译期不报

验证方法：

```bash
javap -p com/cinemamod/mcef/MCEFBrowser.class | grep -F 'sendKeyPress(int, long, int)'
javap -p com/cinemamod/mcef/MCEFBrowser.class | grep getRenderer   # 应看到两个签名
```

---

### 为什么不能直接调 Cefrium

MC 跑在**纯 OpenJDK JVM** 里，不是 ART：

```
JRE version: OpenJDK Android Runtime Environment (25.0.5)
Java VM: OpenJDK 64-Bit Server VM ... linux-aarch64
```

而 Cefrium 的 API 签名里带 Android 类型：

```java
public static synchronized boolean Cefrium.initialize(android.content.Context);
public android.os.Bundle CefriumBrowser.saveState();
public void CefriumBrowser.sendKeyEvent(android.view.KeyEvent);
public static CefriumBrowser CefriumBrowser.createWithSurface(android.app.Activity);
```

在 MC 里 `import com.cefrium.Cefrium` 就是运行期 `NoClassDefFoundError: android/content/Context`。

所以 **MC 侧这一整套必须零 `android.*` 依赖**，只能走 JNI + IPC。
可以验证：LiquidBounce 的 `mcef-3.3.1-26.1.jar` 里 `android/` 引用数是 **0**(来自于仓库未公开时的修改)。

---

## 帧驱动：三道闸

这是本项目最容易出错的地方，改之前先读完这一节。

```
RenderTickEvent.START
  └── MCEFRenderer.beginMinecraftFrame()      // 只 ++，不碰 JNI/GL
        │
WebDisplays 渲染屏幕时调 getTextureID()
  └── claimPumpForFrame(minecraftFrameId)     // 同帧只放行一次
        └── MCEFBrowser.tick()
              ├── peekTextureID()             // 不触发 pump，防递归
              ├── getFrameInfo()              // version 没变直接返回
              ├── copyFrame()                 // 复用直接缓冲
              └── MCEFRenderer.onPaint()      // swap + glTexImage2D
```

**三个约束，缺一个就退化：**

1. **`RenderTickEvent.START` 只递增纯 Java 帧号。** 不在这里做 JNI、取帧或 GL。
   在帧最开头上传会和驱动内部状态打架（MobileGlues `libmobileglues.so+0x5971f0` 段错误）。
2. **`getTextureID()` 用帧号去重。** WebDisplays 每个屏幕面、每个渲染 pass 都会调它；
   不去重就是每帧几十上百次 `getFrameInfo`（实测过 62258 次/帧）。
3. **`tick()` 内部一律用 `peekTextureID()`。** 它绝不能回调 `getTextureID()` ——
   那就是 `getTextureID → beforeUse → tick → getTextureID` 自递归，
   实测栈深 6.2 万层，`-Xss512k` 时 7331 层就崩。另用 `AtomicBoolean` 防重入。

版本号守门：`version <= 0`（native 初始化的全透明占位帧）或 `== lastVersion` 时直接返回，
不 copy、不 swap、不上传。`lastVersion` 只在**上传成功后**推进，GL 失败下次还能重试同一帧。

### 宽高比

默认**不限制尺寸**（`-Dmcef.maxDim=0`）。设了上限就按最长边**等比**缩放：

```
1280×720  + -Dmcef.maxDim=512  →  512×288   （保持 16:9）
```

早期版本把宽高分别 clamp 到 512，1280×720 会变成 512×512 —— 网页被压成正方形，已修。

---

## 纹理上传：实测出来的组合

CEF 给的是 BGRA。`MCEFRenderer.onPaint` 做两件事：

```java
swapRgbaInPlace(buffer, width * height);          // CPU 侧 R/B 交换
glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w, h, 0,
             GL_BGRA, GL_UNSIGNED_INT_8_8_8_8_REV, buffer);
```

**这个组合不是按规范推的，是试出来的：**

| 组合                                     | 结果                                                                 |
| ---------------------------------------- | -------------------------------------------------------------------- |
| `GL_RGBA` + `GL_UNSIGNED_BYTE`           | gl4es 崩在 `__memcpy_aarch64_simd`（`R2=0x1400` = 1280×4，正好一行） |
| `GL_BGRA` + `INT_8_8_8_8_REV` 直传       | 不崩，但**红蓝反转**                                                 |
| `GL_BGRA` + `INT_8_8_8_8_REV` + CPU 交换 | ✅ 当前方案                                                          |

也就是说这条驱动路径实际按 RGBA 解释数据，所以先交换再交给它。

`swapRgbaInPlace` 按 `int` 批量处理（小端序 `0xAARRGGBB` → `0xAABBGGRR`）。

> **`MCEFBrowser.onPaint` 覆写点拿到的 buffer 已经交换过**，不是 JCEF 文档里的原始 BGRA。

### GL 状态卫生

- 不设 `GL_UNPACK_ROW_LENGTH`：CEF 的缓冲是紧凑的（`stride == width*4`），GL 默认值本来就对。
  设了 `= width` 不还原会污染 MC 所有 GUI 贴图的上传。
- 上传前后 `GlStateManager._bindTexture(0)` 解绑，不把绑定位留给 MC 后续绘制。
- 纹理创建用 `GlStateManager._bindTexture` + `RenderSystem.texParameter` 而不是裸 GL ——
  它们会同步 MC 自己的 GL 状态缓存。

---

## 用法

```java
// 1) 初始化桥（默认端点 127.0.0.1:39090）
MCEF.initialize();

// 2) 或在桥就绪后做事
MCEF.scheduleForInit(app -> { /* ready */ });

// 3) 建浏览器（WebDisplays 的实际入口）
MCEFBrowser browser = MCEF.createBrowser("https://example.com", true, 1280, 720);

// 4) 渲染：取 GL 纹理 id 直接画
int texId = browser.getRenderer().getTextureID();
RenderSystem._setShaderTexture(0, texId);
// ... 手写 quad ...
```

`getRenderer().getTextureID()` 是唯一需要的入口 —— 它内部会按帧限流拉取并上传最新帧，
**不需要手动调 `tick()`**。WebDisplays 的 `ScreenRenderer` 就是这么用的：
绑原始 GL 纹理 id 直接画，不经过 MC 的 `TextureSetup` / `GuiGraphicsExtractor`。

输入：

```java
browser.setScreenResolution(res.x, res.y); // 先告知屏幕的逻辑分辨率
browser.sendMouseMove(x, y);              // 坐标是 0..resolution，不是画布像素
browser.sendMousePress(x, y, 0);          // button: 0=左 1=中 2=右
browser.sendMouseRelease(x, y, 0);
browser.sendMouseWheel(x, y, 0, -3);      // deltaX, deltaY

browser.sendKeyPress(glfwKey, scanCode, modifiers);   // GLFW 键码
browser.sendKeyRelease(glfwKey, scanCode, modifiers);
browser.sendKeyTyped('a', 0);                          // 直接提交字符
```

坐标为什么不是画布像素：WebDisplays 的 `ScreenBlock.hit2pixels()` 按
`屏幕方块尺寸 * 16 - 4 再 * 8` 算出 resolution（1×1 屏幕是 96×96，
2×1 是 224×96），命中点归一化后乘上它。画布默认 1920×1080，
两边空间不一致，所以由 `clampX/clampY` 按 `screenResolution` 换算。
`resize()` 在 WebDisplays 语境下只记录坐标空间，
真要改画布尺寸用 `setCanvasSize()`。

键盘键码也是两套：Minecraft 在 Android 上仍用 GLFW 键码
（`GLFW_KEY_A = 65`），Cefrium 要 Android KeyEvent 键码
（`KEYCODE_A = 29`）。`GlfwToAndroidKey` 负责换算，未收录的键直接跳过。

导航与脚本：

```java
browser.loadURL("https://example.com");
browser.executeJavaScript("document.title", "", 0);
String url = browser.getURL();
```

---

## 构建

```bash
./gradlew build          # → build/libs/mcef-forge-2.4.0-1.20.1-android.jar
```

运行 Gradle 的 JVM 需要 **JDK 17 或更高**；输出固定为 Java 17 字节码（MC 1.20.1 的 class 是 v61）。

### 依赖

ForgeGradle 6.0.54 从 Maven 解析，干净 clone 可直接构建：

```gradle
plugins {
    id 'java-library'
    id 'net.minecraftforge.gradle' version '6.0.54'
}
minecraft { mappings channel: 'official', version: '1.20.1' }
dependencies {
    minecraft 'net.minecraftforge:forge:1.20.1-47.4.0'
}
```

`libs/` 保留为**可选**的本地覆盖入口，目录不存在也不报错。
Gradle wrapper 已进版本库（`gradle-wrapper.jar` 在 `.gitignore` 里单独放行），
首次构建会下 Gradle 8.8 与 MC/Forge 依赖。

### 为什么不用 `--release 17`

`--release` 把 API 视图锁回 Java 17，classpath 里一旦有更高版本的类就报
`class file has wrong version`。`-source/-target` 只约束输出，不限制输入。
`build.gradle` 里显式写了 `options.release = null`。

产物验证：

```
$ od -An -tx1 -N8 build/classes/java/main/com/cinemamod/mcef/MCEFBrowser.class
  ca fe ba be 00 00 00 3d      ← 0x3d = 61 = Java 17
```

---

## so 从哪来

`libmcef.so` 由 [`libmcef-source`](https://github.com/RainClay/Mcef-Android/tree/libmcef-source) 分支的
`native/mcef_bridge/` 编译（CMake + NDK，`aarch64-linux-android-clang++`）。约 134 KB。

`McefNative.load()` 只有一条路：**`System.loadLibrary("mcef")`**。
引擎插件把 so 放在自己 APK 的 `lib/arm64-v8a/` 里，启动器通过
NativeLibPlugin 协议把该目录加进 MC 进程的 `LD_LIBRARY_PATH`。
失败时抛出的 `UnsatisfiedLinkError` 会带上 `java.library.path` 的实际取值。

**jar 里不带 so。** 早先有过「从 jar 内 `natives/arm64-v8a/` 解压到 `java.io.tmpdir`
再 load」的回退，以及配套的 `-PwithNative` 打包开关，都已删除：

- so 由引擎插件提供，mod jar 再带一份等于有两个版本源；
- JNI 走 `RegisterNatives` 动态注册，版本错配报的是 `UnsatisfiedLinkError`，
  从堆栈上看不出是版本对不上，排查成本远高于省下的那点便利。

构建就是普通的 `./gradlew build`，产物完整可用。

### 桥的 JNI 注册

原来的 `libmcef.so` 每个函数都叫 `Java_net_ccbluex_liquidbounce_mcef_nativebridge_McefNative_init` ——
**符号名里硬编码了 Java 包名**，换包名就 `UnsatisfiedLinkError`。

改成 `JNI_OnLoad` + `RegisterNatives`：

```cpp
const char* const kTargetClasses[] = {
    "com/mcefandroid/mcef/nativebridge/McefNative",
    "net/ccbluex/liquidbounce/mcef/nativebridge/McefNative",   // 既有消费方
    "com/cinemamod/mcef/nativebridge/McefNative",              // 本项目
};
```

注册靠「类名 + 方法名 + 签名」，符号名不再参与匹配。加新包名只需往列表加一行。
代价：`kMethods` 里的签名必须和 Java 的 `native` 声明逐字一致，改 Java 声明时要同步这张表。

### IPC 握手

`39090` 是本机回环端口，**同机任何应用都能连**。而协议里 `input` 能注入事件、
`eval` 能跑任意 JS、`queryReply` 能伪造查询结果 —— 不校验等于把浏览器控制权
交给同机任意进程。

所以连接建立后必须先握手，通过之后才发业务命令：

```
MC (libmcef.so)                          host (引擎插件)
    │                                        │
    ├── connect 127.0.0.1:39090 ───────────>│
    │                                        │
    ├── {"cmd":"hello","protocol":2,         │  ← 校验 token + 协议版本
    │    "token":"mcef-ipc-v2"} ───────────>│     不符即断开
    │                                        │
    │<───────── {"cmd":"hello",              │
    │            "protocol":2,               │  ← 确认对端听得懂协议
    │            "hostVersion":"..."}        │
    │                                        │
    ├── create / loadUrl / input ... ──────>│  ← 握手通过后才发
```

四个校验点：

| 检查                           | 不符时 host 的日志                                                       |
| ------------------------------ | ------------------------------------------------------------------------ |
| 首包必须是 `cmd=hello`         | `handshake rejected: not hello`                                          |
| `token` 必须等于 `mcef-ipc-v2` | `handshake rejected: bad token`                                          |
| `protocol` 必须等于 `2`        | `handshake rejected: protocol N != 2 (mod 与插件版本不匹配，需同时更新)` |
| 3 秒内必须收到首包             | `handshake timeout`                                                      |

**MC 侧在握手完成前不发任何业务命令**，包括重连时的 resync `create`。
先发再校验的话，握手失败时那些命令会被静默丢弃 —— 日志表现为
「连上了但什么都没发生」，排查成本极高。

**改协议字段或语义时必须同步 bump 两边的版本号**（C++ 的 `kProtocolVersion`
与 Kotlin 的 `PROTOCOL_VERSION`）。mod 与插件是分开发布的，版本对不上时
宁可拒绝连接，也好过按旧格式解析出新行为。

token 是固定值而非每设备随机：两个 APK 由同一作者分发，随机 token 需要额外的
分发通道（文件/配置）反而增加攻击面，而静态值仍可被提取。它的实际作用是挡住
误连与协议错配，**不是**抵御有逆向能力的本机进程。

---

## 已知限制

> 下表是**本项目当前实现**的能力边界，不代表 Cefrium 的上限。
> 标注「本项目未升级」的项，引擎侧已有对应 API，只是 host 还没接。

| 功能                          | 状态                       | 原因                                                                                                                                                                                                                                              |
| ----------------------------- | -------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`resize`**                  | ✅ 支持（Cefrium ≥0.15.0） | native 转发 `{"cmd":"resize"}`，host 调 `CefriumBrowser.setSize()`。新尺寸的帧由 host 推回，本地不伪造 —— 伪造会导致「白屏且不再重绘」                                                                                                            |
| **键盘输入**                  | ✅ 支持（Cefrium ≥0.18.0） | 字符走 `imeCommitText`，按键走 `sendKeyEvent(android.view.KeyEvent)`。GLFW 键码由 `GlfwToAndroidKey` 换算。**不要用五参 `sendKeyEvent`** —— 它要的是 Windows 虚拟键码，传 Android 键码会让页面收到 `key='' code=''`，猜错参数位置还会让 native 崩 |
| **标题回调**                  | ❌ `getTitle()` 恒空串     | IPC 桥没有取标题的通道。Cefrium 0.21.0 已提供 `getTitle()`，本项目未升级                                                                                                                                                                          |
| **`sendQuery`**               | ✅ 已通                    | 2.3.0 起与 `cefriumQuery` 是同一条链路的两端，见下节                                                                                                                                                                                              |
| **`CefQueryCallbackHandler`** | ✅ 会被调用                | 每帧从 native 队列取查询分发给处理器，结果经 `queryReply` 回 host                                                                                                                                                                                 |
| **光标监听**                  | ❌ 不会触发                | native 与 host 两侧都没有 cursor 命令，Cefrium 也没暴露回调                                                                                                                                                                                       |
| **资源拦截**                  | ⚠️ 只能放行/拦截           | 桥只给 URL，不能改写响应体。Cefrium 0.21.0 的 `CefriumResourceInterceptor` 可改写响应，本项目未升级                                                                                                                                               |
| **子 frame**                  | ⚠️ 只支持主 frame          | OSR 未区分 frame。Cefrium 0.19.0 起有 `PopupHandler.onCreateWindow`，本项目未接入                                                                                                                                                                 |
| **页面视频**                  | ⚠️ 取决于 Cefrium 版本     | 0.15.0 修了 OSR 视频不显示与全屏崩溃（[cef-android#16](https://codeberg.org/cefrium/cef-android/issues/16)）。0.11.0 及更早仍是有声音无画面                                                                                                       |

鼠标输入的坐标是 **屏幕逻辑分辨率**（`ScreenData.resolution`），
由 `clampX/clampY` 换算到画布。分辨率未知时退回只夹边界。

### 暂停与 GL 状态

游戏暂停时 `getTextureID()` 与 `tick()` 都会提前返回 —— 暂停期间 GL 上下文
处于半冻结状态，此时 `glTexImage2D` 会在 MobileGlues 里崩。

纹理更新走两条路：尺寸没变用 `glTexSubImage2D`（只更新像素），
尺寸变了才 `glTexImage2D`（重新分配）。每帧都重新分配会让驱动不断重算
内部行缓冲，resume 后尤其脆弱。

上传前还会把 `GL_UNPACK_*`（ROW_LENGTH / ALIGNMENT / SKIP_ROWS /
SKIP_PIXELS）显式设为紧凑布局并在 `finally` 还原 —— MobileGlues 的
`mg_upload_fix_t` 会按这些状态推算源数据步长，别的 mod 留下的非默认值
会让它按错误步长读、越过 buffer 末尾。

### 查询链路

页面调 `window.cefQuery(request)` 后，请求要走一个来回 —— 因为只有 host 进程
持有 Cefrium 的 callback 实例，MC 侧算出结果也没法直接回页面：

```
页面 cefQuery(request)
  └── host: setQueryHandler(anyOrigin)            └─ 存 callback 进 entry.pendingQueries
        └── sendQuery → IPC {"event":"query"}         queryId/request/origin/persistent
              └── native: mcef_host_push_query        入队（上限 64，超出丢最旧）
                    └── McefNative.takeQuery(handle)  每帧取，最多 8 条
                          └── CefQueryCallbackHandler.onQuery(...)   业务处理
                                └── McefNative.replyQuery(...)
                                      └── IPC {"cmd":"queryReply"}
                                            └── host: entry.pendingQueries.remove(queryId)
                                                  └── callback.success(result)   页面收到
```

三个设计点：

- **分发在帧版本门控之前**。`tick()` 里若先判 `version == lastVersion` 就返回，
  没有新帧时查询会一直压到下次重绘 —— 而查询本身常常不引起重绘。
- **没人认领就立刻失败**。处理器全返回 `false` 时直接按 `ERR_NOT_FOUND` 回填，
  否则页面的 `cefQuery` 要等到自己超时。
- **重复答复只认第一次**。Cefrium 一条查询只能答复一次，`QueryCallback` 用
  `AtomicBoolean` 挡住第二次。

历史上这里是断的：host 把 query 的 request 当成 DOM 快照 `sendDom` 出去，
再 `callback.success("ok")`，页面拿到的永远是字符串 `ok`，WebDisplays 解析失败后
请求直接作废。2.3.0 修掉了。

---

## 实战踩坑记录

每一条都是实际崩过或黑屏过的。编译期全都发现不了 —— 消费方用的是官方 jar，
链接错误只在运行期炸。

### 1. `constructed 0 mods: [], but had 1 mods specified: [mcef]`

**根因**：`mods.toml` 声明了 modId，但 jar 里没有带 `@Mod("mcef")` 的类。
Forge 不只看 toml，还要找入口类。

**修法**：加 `MCEFMod`。

### 2. `ClassNotFoundException: org.cef.handler.CefMessageRouterHandler`

**根因**：`org.cef.*` 和 `com.cinemamod.mcef.*` 的类没补齐。

**修法**：从 WebDisplays 的 jar 里提取全部引用再逐个核对：

```bash
find wd_extract -name "*.class" | xargs -I{} javap -p -c {} \
  | grep -oE "// (Method|InterfaceMethod|Field) (org/cef|com/cinemamod/mcef)[^ ]*"
```

**结论：不能靠猜，要靠字节码引用核对。**

### 3. `AbstractMethodError: ... 'abstract void onCefInit(MCEFApp)'`

**根因**：`MCEFInitListener` 签名写错。上游是 `void onInit(boolean successful)`，
我写成了 `onCefInit(MCEFApp)` —— 方法名和参数都错。WebDisplays 的 lambda 是针对上游签名生成的。

### 4. `createBrowser failed: handle=0 lastError=mcef is not initialized`

**根因**：WebDisplays 不走 `MCEF.createBrowser()`，而是
`new WDClientBrowser(...)` → `super(...)` → `MCEFBrowser` 构造，
绕开了 `MCEF.createBrowser()` 里的 `ensureInitialized()`。

**修法**：把 `ensureInitialized()` 放进 `MCEFBrowser` 构造函数。

### 5. 黑屏但宿主侧 `paints=8923 frames=768`

**根因**：`MCEFRenderer.initialize()` 从未被调用，
`onPaint` 开头 `if (textureId[0] == 0) return;` 每帧直接丢弃。

**修法**：在 `tick()` 里懒初始化。

### 6. `libmobileglues.so+0x5971f0` 段错误

**根因**：上传时机不对。原来在 `RenderTickEvent.START` 上传 —— 那是帧最开头，
MC 可能还在切 FBO、用别的 texture unit。

**修法**：改到 `getTextureID()` 里按需上传。WebDisplays 调它之后会立刻
`_setShaderTexture(0, texId)` 采样，那一刻 GL 正处于「准备画这张纹理」的完整状态。

### 7. gl4es 下的 `__memcpy_aarch64_simd` 崩溃

**根因**：启动器 GL 渲染器切成 `libng_gl4es.so`，它处理 1280×720（NPOT、3.6 MB）
纹理上传时内部临时缓冲越界（`R2=0x1400=1280*4`，正好一行）。

**修法**：换回 MobileGlues。gl4es 这条路上无解。

### 8. `getTextureID() → beforeUse → tick() → getTextureID()` 自递归

**根因**：`tick()` 里用 `renderer.getTextureID()` 检查纹理是否已创建，
而 `getTextureID()` 又调 `beforeUse`（也就是 `tick()`）。

**修法**：加 `peekTextureID()`（不触发 pump）供内部使用，`AtomicBoolean` 防重入，
`getTextureID()` 按 MC 帧号去重。

---

### 9. `Missing data pack mod:mcef` —— 装了双份

```
Loading mod: mcef-forge-2.1.6-1.20.1.jar          ← 上游 CinemaMod 原版
Loading mod: mcef-forge-2.4.0-1.20.1-android.jar  ← 本项目
Missing data pack mod:mcef
```

两个 jar 的 **modId 都是 `mcef`**（刻意同名，好让依赖它的 mod 找得到）。
同时装会互相覆盖资源与 metadata。日志分析平台会报「可能未安装模组 mcef」，
因为看到的是残缺的那一份。

**删掉上游那个 jar。**

### 10. `NoSuchMethodError: getClient()` —— import 遮蔽同包类

```
java.lang.NoSuchMethodError:
  'com.cinemamod.mcef.MCEFClient com.cinemamod.mcef.MCEF.getClient()'
    at net.montoyo.wd.utilities.browser.WDBrowser.createBrowser(WDBrowser.java:15)
```

查字节码发现实际签名是：

```
public static com.mcefandroid.mcef.MCEFClient getClient();   ← 父类！
```

根源是文件顶部这一行：

```java
import com.mcefandroid.mcef.MCEFClient;
```

**Java 的单类型导入优先于同包类。** 于是源码里写的 `MCEFClient` 指向本体，
`sources` 看着完全正常，字节码是错的。编译期也不报 —— 方法体返回父类实例
给父类返回类型，合法。

修法：删掉这类 import。转发层里凡是同包的类名，一律不加 import。

### 11. `NoSuchMethodError: setCursorChangeListener` —— 参数类型跨包

```
java.lang.NoSuchMethodError:
  'void com.cinemamod.mcef.MCEFBrowser.setCursorChangeListener(
      com.cinemamod.mcef.listeners.MCEFCursorChangeListener)'
```

父类的同名方法接收的是 `com.mcefandroid.mcef.listeners.MCEFCursorChangeListener`，
**描述符不同，继承不抵消**。本包必须重声明一次。

好在本包的监听器接口本身继承本体接口，直接强转转发即可，不需要适配器。

### 12. `ClassCastException: MCEFRenderer` —— ThreadLocal 工厂跨线程失效

```
java.lang.ClassCastException: com.mcefandroid.mcef.MCEFRenderer
    cannot be cast to com.cinemamod.mcef.MCEFRenderer
    at com.cinemamod.mcef.MCEFBrowser.getRenderer(MCEFBrowser.java:76)
```

协变覆盖本身是对的（消费方确实调进来了），炸在强转上 —— 说明拿到的
还是父类实例，`RendererFactory` 没生效。

原因：工厂放进了 `ThreadLocal`。转发包静态块在 `modloading-worker` 线程
执行，浏览器在 `Render thread` 创建，后者读到 `null`。

**改成 `static volatile`。** 整个进程只有一个转发包在起作用（modId 唯一），
不存在需要按线程隔离的场景。

## 与上游 mcef-forge 的差异

| 项                  | 上游 CinemaMod mcef-forge        | 本项目                                  |
| ------------------- | -------------------------------- | --------------------------------------- |
| 底层                | JCEF → libcef（桌面 C++）        | libmcef.so → IPC → 引擎插件里的 Cefrium |
| 平台                | 桌面（Windows/Mac/Linux）        | **仅 Android**（需 Android 启动器）     |
| 纹理上传            | `GL_BGRA + INT_8_8_8_8_REV` 直传 | 同组合 + CPU 侧 R/B 交换                |
| `onPaint` 的 buffer | BGRA                             | 已交换 R/B                              |
| 引擎初始化          | MCEF 自己下载/加载 libcef        | 引擎插件负责，MC 侧只连 IPC             |
| JNI 绑定            | 无                               | `JNI_OnLoad` 动态注册（符号名不含包名） |
| 帧驱动              | 回调                             | 按帧号限流的轮询                        |

---

## 与上游的关系

- `org.cef.*`（22 类）：按 JCEF（Chromium/CEF，BSD-3-Clause）的公开 API
  独立实现，非拷贝。Android 上没有 JCEF 的 Java 运行时，这一层必须重写。
- `com.cinemamod.mcef.*`（7 类）：**独立实现**，不是 [CinemaMod MCEF]
  (https://github.com/CinemaMod/mcef)（LGPL-2.1）的衍生作品。
  类名、包名、方法名刻意保持与上游一致，只为满足 WebDisplays 的字节码引用；
  不包含上游任何源码、注释或实现逻辑。

    兼容面的确定方式：从 WebDisplays 2.0.2 的 jar 中提取字节码引用，
    得到 22 类 / 42 成员；本项目实现的公共 API 面即以此为界。

    如需自行核验：`javap -p -c` 提取 WebDisplays 的引用，与本项目 public 成员比对；
    或对比本仓库与上游的私有字段集合、字符串字面量集合（应为空交集）。

- `libmcef`（C++/JNI）与 `host-plugin`（host 服务从启动器迁出后重写）：本项目原创。

---

## 许可证

| 组件                           | 上游许可证               | 本仓库状态           | 处理                    |
| ------------------------------ | ------------------------ | -------------------- | ----------------------- |
| `org.cef.*`（22 类）           | JCEF / CEF，BSD-3-Clause | 独立实现             | GPL-3.0 头 + 独立性声明 |
| `com.cinemamod.mcef.*`（7 类） | LGPL-2.1-or-later        | 独立实现（API 兼容） | GPL-3.0 头 + 独立性声明 |
| `MCEFMod` / `McefNative`       | —                        | 原创                 | GPL-3.0 头              |
| `native/mcef_bridge/`          | —                        | 原创                 | GPL-3.0 头              |
| `host-plugin` 全部代码         | —                        | **原创**             | GPL-3.0 头              |
| WebDisplays                    | MIT                      | 消费方               | 无需动作                |

本分支整体按 [GPL-3.0](LICENSE) 发布。第三方组件的原始版权与许可声明保留在各文件头中。

### Cefrium：LGPL-3.0-or-later 与商业许可以外的双许可

[Cefrium](https://cefrium.com/)（Android 原生 CEF 移植）是双许可的，
[原文在此](https://codeberg.org/cefrium/cef-android/src/branch/android-port/LICENSE-CEFRIUM.md)：

| 许可                   | 适用                                                                                                                |
| ---------------------- | ------------------------------------------------------------------------------------------------------------------- |
| **LGPL-3.0-or-later**  | 所有人，含商业与闭源应用。改动 SDK 本身需以同许可共享；应用代码可保持闭源                                           |
| **Cefrium Commercial** | 无法满足 LGPL 条款的产品（如消费级设备不提供 Installation Information），属 Production / Fleet 支持计划，不单独出售 |

`libcef.so` 内部的第三方组件另有其许可 —— 例如 FFmpeg 为 LGPL-2.1，
这些义务不因商业许可而变化。

#### 分发义务

**引擎插件 APK 里打包并分发了 Cefrium 二进制**（这也是 LGPL-3.0 的适用前提）：

```
lib/arm64-v8a/libcef.so     201.8 MB
assets/icudtl.dat             8.9 MB
assets/resources.pak          1.2 MB
assets/chrome_*.pak           0.2 MB
assets/stored-locales/*.pak   0.3 MB
```

分发时必须满足：

1. **提供对应源码** —— Cefrium 的 [cef-android 仓库](https://codeberg.org/cefrium/cef-android/tree/android-port)
2. **保留版权与许可声明** —— `LICENSES/` 目录、REUSE 元数据
3. **允许替换/重新链接** —— LGPL 第 4 条。以独立 `.so` 形式放 `lib/arm64-v8a/` 即满足，未静态链接进我们的代码

注意区分：本仓库自己的代码是 GPL-3.0；APK 里的 `libcef.so` 及相关资源
归 Cefrium 的 LGPL-3.0（或另取的商业许可），两者不冲突。

---

## 相关项目

- [libmcef 源码](https://github.com/RainClay/Mcef-Android/tree/libmcef-source) —— `libmcef.so` 的 C++/JNI 实现
- [引擎插件源码](https://github.com/RainClay/Mcef-Android/tree/host-plugin) —— Cefrium Host 侧
- [Releases](https://github.com/RainClay/Mcef-Android/releases) —— 预编译的 jar、so 与插件 APK
- [WebDisplays](https://github.com/CinemaMod/webdisplays)（MIT）—— 消费方，API 面按它的字节码引用裁剪
- [CinemaMod MCEF](https://github.com/CinemaMod/mcef)（LGPL-2.1）—— 同类项目的桌面实现，本项目未复用其代码
