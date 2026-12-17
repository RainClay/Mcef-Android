# MCEF for Android

把 **Cefrium**（Chromium Embedded Framework 的原生 Android 移植）包装成
**JCEF 的 Java API**，让依赖 `org.cef.*` / `com.cinemamod.mcef.*` 的 Minecraft mod
能在 Android 上运行，**不改一行消费方代码**。

首个目标：[**WebDisplays**](https://github.com/CinemaMod/webdisplays) —— 在 MC 世界里
创建浏览器屏幕的 mod。

---

## 文件夹说明

| 文件夹                | 目标平台        | 状态             | 说明                                            |
| --------------------- | --------------- | ---------------- | ----------------------------------------------- |
| `docs`                | —               | —                | 文档 + 架构说明                                 |
| `Mcef-Android/1.20.1` | MC 1.20.1 Forge | **实机验证可用** | 走 JNI + IPC，是最完整的实现                    |
| `Mcef-Android/26.1.2` | MC 26.1.2       | 验证可用         | 同上                                            |
| `native`              | —               | —                | `libmcef.so` 的 C++ 源码（CMake + NDK）         |
| `plugin`              | Android 应用    | **实机验证可用** | 引擎插件 APK：Cefrium + host 服务 + `libcef.so` |

---

## 为什么需要这一层

WebDisplays 依赖 CinemaMod 的 MCEF，而 MCEF 继承自 JCEF 的 `CefBrowserOsr`：

```
WebDisplays
   └──依赖──▶  com.cinemamod.mcef.MCEFBrowser
                    └──extends──▶  org.cef.browser.CefBrowserOsr   (JCEF)
                                        └── JNI ──▶  libcef（桌面 C++）
```

JCEF 只是 libcef 的 Java 胶水，Android 上没有它的运行时。所以本项目做的事是：
**保持上层 API 形状不变，把最底下那层换掉。**

但换法有个硬约束：**Minecraft 跑在纯 OpenJDK JVM 里，不是 ART。**
它加载不到 `android.*` 类 —— 而 Cefrium 的 API 签名里就有：

```java
public static synchronized boolean Cefrium.initialize(android.content.Context);
public android.os.Bundle CefriumBrowser.saveState();
public void CefriumBrowser.sendKeyEvent(android.view.KeyEvent);
```

**所以 MC 侧那一层必须零 `android.*` 依赖。** 验证方法：官方 `mcef-3.3.1-26.1.jar`
里 `android/` 引用数是 **0**。

---

## 最终架构（`1.20.1` 分支）

```
MC JVM（纯 OpenJDK，加载不到 android.*）
  └── com.cinemamod.mcef.*        零 android 依赖
        ├── org.cef.*             JCEF API 兼容层
        └── McefNative（JNI）
              └── libmcef.so      ← 打进引擎插件 APK 的 lib/arm64-v8a/
                    └── IPC  socket 127.0.0.1:39090
                          └── 引擎插件的 .cefhost 进程
                                （ART + Cefrium + libcef）
```

**Cefrium 只跑在引擎插件的 host 进程里，MC 侧完全不接触它。**

---

## 关键设计决定（都有实测依据）

### 1. `org.cef.*` 只实现被真正调用到的成员

不照抄 JCEF 全集。依据是从消费方 jar 里提取字节码引用：

```bash
find wd_extract -name "*.class" | xargs -I{} javap -p -c {} \
  | grep -oE "// (Method|InterfaceMethod|Field) (org/cef|com/cinemamod/mcef)[^ ]*"
```

WebDisplays 2.0.2 的结果：**22 个类引用、42 个成员引用**。多写的成员只会让人
误以为「已经支持了」。**宁可缺，不要假。**

### 2. JNI 用动态注册，符号名不含包名

原来的 `libmcef.so` 每个函数都叫
`Java_net_ccbluex_liquidbounce_mcef_nativebridge_McefNative_init` ——
**包名被编译进符号名**，换个包名就 `UnsatisfiedLinkError`。

改成 `JNI_OnLoad` + `RegisterNatives`：

```cpp
const char* const kTargetClasses[] = {
    "com/mcefandroid/mcef/nativebridge/McefNative",             //所有实现
    "net/ccbluex/liquidbounce/mcef/nativebridge/McefNative",   // MC 26.1.2 侧
    "com/cinemamod/mcef/nativebridge/McefNative",              // 本项目
};
```

加新包名只需往列表加一行，不新增导出符号。

### 3. 帧上传由 `getTextureID()` 驱动，不是 RenderTickEvent

**这是最关键的一条。** 试过在 `RenderTickEvent.START` 上传，那是帧的最开头，
MC 可能还在切 FBO、用别的 texture unit，此时 `glTexImage2D` 在 MobileGlues 上
直接段错误（`libmobileglues+0x5971f0`）。

改成在 `getTextureID()` 里按需上传：WebDisplays 的 `ScreenRenderer` 调用它之后
会立刻 `_setShaderTexture(0, texId)` 采样 —— **那一刻 GL 正处于「准备画这张纹理」
的完整状态**，最安全。

### 4. 纹理格式用 `GL_BGRA + GL_UNSIGNED_INT_8_8_8_8_REV`，但 CPU 侧要换 R/B

`GL_RGBA + GL_UNSIGNED_BYTE`（GLES 原生组合）在 MobileGlues / gl4es 上会崩在
驱动内部 memcpy（`R2 = 1280*4`，正好一行；源地址有效，崩的是驱动内部拷贝目标）。

而 `GL_BGRA` 这条路径上驱动**并没有按 BGRA 语义处理**，而是当 RGBA 读了 ——
所以颜色是反的。解法：CPU 侧先把字节换成 `[R][G][B][A]`，让「按 RGBA 读」的结果
正好正确，同时保留 `GL_BGRA` 格式参数走不崩的那条路。

### 5. so 放 APK 里，不塞 jar

Android 上 `/data/local/tmp` 之类临时目录常挂 `noexec`，从 jar 解压 `.so` 再
`System.load` 会失败。引擎插件把 `libmcef.so` 打进自己 APK 的 `lib/arm64-v8a/`，
`System.loadLibrary("mcef")` 即可 —— 权限和 SELinux 上下文都是对的。

**jar 里不留第二份。** 早先做过「jar 内含 `natives/arm64-v8a/libmcef.so`、
加载时解压到 `java.io.tmpdir`」的回退，以及配套的 `-PwithNative` 打包开关，
都已删除：

- so 由引擎插件提供，mod jar 再带一份等于有两个版本源；
- JNI 走 `RegisterNatives` 动态注册，版本错配报的是 `UnsatisfiedLinkError`，
  从堆栈上看不出是版本对不上，排查成本远高于省下的那点便利。

### 6. 连上先握手，验证通过前不发业务命令

39090 是本机回环端口，**同机任何应用都能连**。协议里 `input` 能注入事件、
`eval` 能跑任意 JS、`queryReply` 能伪造结果 —— 不校验等于把浏览器控制权
交给同机任意进程。

`connect_once()` 成功后立刻跑 `do_handshake()`：

```cpp
// mcef_ipc_client.cpp
constexpr int kProtocolVersion = 2;
constexpr const char* kHandshakeToken = "mcef-ipc-v2";
constexpr const char* kModVersion = "2.4.0";   // 只进日志，不参与校验
constexpr int kHandshakeTimeoutMs = 3000;
```

```
MC (libmcef.so)                          host (引擎插件)
    │                                        │
    ├── connect 127.0.0.1:39090 ───────────>│
    │                                        │
    ├── {"cmd":"hello","protocol":2,         │  ← Host 逐项校验：
    │    "token":"mcef-ipc-v2",              │     cmd / token / protocol
    │    "modVersion":"2.4.0"} ────────────>│     任一不符即断开
    │                                        │
    │<───────── {"cmd":"hello",              │
    │            "protocol":2,               │
    │            "hostVersion":"..."}        │  ← MC 侧也逐项校验
    │                                        │
    ├── resync → create / loadUrl ... ─────>│  ← 握手通过后才发
```

### 回复也要校验，不能只找字符串

早期 MC 侧对回复只做一次 `find("\"hello\"") != npos`。这判据太松：
`{"error":"hello"}` 这类报文也会命中。误判为成功后，后续 `create` 全被
静默丢弃，**表现是「连上了但没画面」，日志里没有任何报错**。

现在要求三项全对才认为握手成功：

| 字段          | 判据                  |
| ------------- | --------------------- |
| `cmd`         | `== "hello"`          |
| `protocol`    | `== kProtocolVersion` |
| `hostVersion` | 非空                  |

任一不符就 `close_current()` 并重连，**不在未校验的连接上发任何命令**。

取值走 `handshake_field()` / `handshake_field_int()`，实现与
`extract_json_string` 同一套逻辑：**候选位置后面紧跟 `:` 才算键**。
这条规则不是多余的 —— 见下面「JSON 解析别停在值上」。

Host 侧把 `modVersion` 写进日志（`handshake ok protocol=2 mod=2.4.0`），
出问题时能一眼看出是 mod 旧了还是插件旧了。

**握手放在 `g_resync_cb()` 之前，不是之后。** resync 会把本地已知浏览器
全部重新 `create` 一遍；如果先发再校验，握手失败时这些命令会被静默丢弃 ——
日志表现为「连上了但什么都没发生」，排查成本极高。

握手走 `write_line_direct()` / `read_line_direct()` 直写 socket，
**不经过发送队列** —— 队列里的消息可能排在业务命令后面，握手必须最先。

Host 侧对应 `PROTOCOL_VERSION` / `HANDSHAKE_TOKEN`（`CefriumHostService`）。
**改协议字段或语义时两边必须同步 bump**：mod 与插件分开发布，
版本对不上时宁可拒绝连接。

---

## JSON 解析别停在值上

这条咬过一整轮排查，值得单独记。

Host 推 URL 变化时发的是：

```json
{"event":"url","id":1,"url":"http://127.0.0.1:44509/..."}
        ↑ 这里有个值也叫 "url"
```

而朴素的取值实现是：

```cpp
size_t p = line.find("\"url\"");        // ← 先命中了 event 的**值**
p = line.find(':', p + pat.size());     // 往后找冒号
p = line.find('"', p + 1);              // 再找引号
// 解析出来是字面量 url
```

于是 `mcef_host_set_url()` 把 `b->url` 覆盖成字符串 `"url"`。之后：

```
getURL() 返回 "url"
  → reload() 调 loadURL("url")
  → b->url = "url"        ← 自我污染，再也恢复不了
```

WebDisplays 不读 URL，所以这个 bug 从加 IPC 起就存在却一直没暴露。
LiquidBounce 拿 URL 建浏览器，一上来就中招 —— 表现为
「Waiting for browser to be initialized」30 秒后超时。

### 判据

**候选位置后面（跳过空白）必须紧跟 `:` 才算键**，否则继续往后找：

```cpp
size_t p = npos, search = 0;
while (true) {
    const size_t cand = line.find(pat, search);
    if (cand == npos) return {};
    size_t after = cand + pat.size();
    while (after < line.size() && (line[after] == ' ' || line[after] == '\t')) ++after;
    if (after < line.size() && line[after] == ':') { p = cand; break; }
    search = cand + 1;
}
```

`extract_json_string` 与 `extract_json_int` 都按这个改，`handshake_field*`
也复用同一套。

---

## 已知限制

| 功能                    | 状态                       | 原因                                                                                                                                                                                                                                                                              |
| ----------------------- | -------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **投屏（MediaRouter）** | ⚠️ 需 stub                 | Cefrium 把 `androidx.mediarouter` 声明为 Maven 依赖；用本地 AAR 文件依赖时该依赖丢失，播放视频会因 `NoClassDefFoundError` 崩溃。0.17.1 实测仍有 21 个 Chromium 类引用它（`BrowserMediaRouter`、`ChromeMediaNotificationControllerDelegate` 等），换成 Maven 坐标才不用自己补 stub |
| **视频画面**            | ⚠️ 取决于版本              | 0.15.0 修了 OSR 视频不显示与全屏崩溃（[cef-android#16](https://codeberg.org/cefrium/cef-android/issues/16)）。0.11.0 及更早是有声音无画面                                                                                                                                         |
| **`resize`**            | ✅ 支持（Cefrium ≥0.15.0） | native 转发 `{"cmd":"resize"}`，host 调 `CefriumBrowser.setSize()`。新尺寸的帧由 host 推回，本地不伪造 —— 伪造会导致「白屏且不再重绘」                                                                                                                                            |
| **键盘输入**            | ✅ 已实现                  | 键码转换由 mod 侧的 `GlfwToAndroidKey` 完成（GLFW → Android），host 侧再包成 `android.view.KeyEvent` 交给 `CefriumBrowser.sendKeyEvent(KeyEvent)`。字符走 `imeCommitText`                                                                                                         |

`libcef.so` 本身**带** H.264 / AAC（`H264Decoder` / `avc1` / `mp4a` 符号都在），
所以视频问题不是编解码器缺失。

---

## 版权

- 本仓库代码：见 [LICENSE](../LICENSE)（GPL-3.0）
- JCEF 的 API 形状来自 Chromium/CEF（BSD-3-Clause）
- 上游 [CinemaMod MCEF](https://github.com/CinemaMod/mcef) 为 LGPL-2.1
- [Cefrium](https://cefrium.com/)（Android 原生 CEF 移植）为
  **LGPL-3.0-or-later 与 Cefrium Commercial 双许可**，
  见 [LICENSE-CEFRIUM.md](https://codeberg.org/cefrium/cef-android/src/branch/android-port/LICENSE-CEFRIUM.md)。
  **引擎插件 APK 里打包并在 Releases 分发** 其二进制（`libcef.so` 201.8 MB
    - `icudtl.dat` / `*.pak`），因此需遵守 LGPL-3.0 的分发义务

`org.cef.*` 是**按 JCEF 的公开 API 重新写的实现**，不是拷贝；
`com.cinemamod.mcef.*` 保持同名同签名以兼容消费方，实现为全新编写。
