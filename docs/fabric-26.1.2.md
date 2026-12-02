# mcef-fabric-26.1.2

让 **LiquidBounce** 这类依赖 `org.cef.*` 的 mod，在 **Android + MC 26.1.2 Fabric** 上跑起来。

- 版本：`2.4.0`
- 目标：MC 26.1.2 / Fabric Loader 0.20.1 / Java 25
- modId：`mcef`
- 实机验证：LiquidBounce 0.38.0（MC 26.1.2）

---

## 与 1.20.1 版的差别

架构完全相同（见 [mod.md](mod.md)），差异全在平台层：

| 项 | 1.20.1 / Forge | 26.1.2 / Fabric |
|---|---|---|
| 构建插件 | ForgeGradle 6 | `net.fabricmc.fabric-loom`（**无 `-remap`**） |
| 依赖方式 | `modImplementation` | `implementation` |
| 混淆 | 需要 mappings | **26.1 起不再混淆**，不写 `mappings` 行 |
| JDK | 17 | **25**（class 文件 version 69） |
| Gradle | 8.8 | **9.5.1** |
| 渲染 | 裸 GL（`glTexImage2D`） | `GpuDevice` / `GpuTexture` 抽象层 |
| HUD 钩子 | `RenderTickEvent.START` | `HudElementRegistry` |
| 消费方 | WebDisplays | LiquidBounce 0.38.0 |

### 26.x 构建的四个陷阱

照抄 1.20.1 的 `build.gradle` 会直接失败：

1. 插件 id 是 `net.fabricmc.fabric-loom`，**没有 `-remap` 后缀**
2. 依赖用 `implementation`，不是 `modImplementation`
3. **不要写 `mappings` 行** —— 26.1 起 MC 自身不再混淆
4. `HudRenderCallback` 已被移除，只能用 `HudElementRegistry.addFirst`

### `lwjgl-freetype` 拉不下来

```
org.lwjgl:lwjgl-freetype:3.4.1-mojang-2.15.0.3
```

这是 Mojang 对 LWJGL 的 rebuild，**只在 `libraries.minecraft.net` 上**，
而那个 maven 没有 Gradle 需要的元数据索引。声明多少次仓库都解析不到。

只能手动下载 jar 放 `libs/`，再补回来：

```groovy
implementation files('libs/lwjgl-freetype-3.4.1-mojang-2.15.0.3.jar')
configurations.all { exclude group: 'org.lwjgl', module: 'lwjgl-freetype' }
```

---

## 渲染管线的对接

26.x 的 MC 不再直接暴露 GL 调用，改成 `GpuDevice` 抽象。整条上传链：

```
CEF 的 CPU 帧（BGRA）
  ↓ MCEFRenderer.uploadFrame
BGRA → RGBA 转换（复用 direct buffer）
  ↓ encoder.writeToTexture
GpuTexture
  ↓ createTextureView / createSampler
TextureSetup（MC 的材质系统认识它）
```

### `writeToTexture` 的九参顺序

这个方法**没有文档**，参数顺序是反编译 `iload` 位置推出来的：

```java
encoder.writeToTexture(
    texture, buffer, format,
    0,      // mipLevel
    0,      // ← 占位！必须传，但没用
    x, y, width, height);
```

**第 5 个参数是占位，少传一个整体左移。** 错误信息会误导人：

```
IllegalArgumentException: Dest texture (1280x720) is not large enough
  to write a rectangle of 720x0 at 0x1280
```

看着像尺寸问题，实际是参数错位 —— `height` 传到了 `width` 的位置。

### 驱动点在哪

IPC 是**拉取式**的 —— 不发 `getFrameInfo` 就不给帧。而 LiquidBounce
从不调 `tick()`，只在 `texture` 属性里读渲染器。所以驱动点放在：

```
browserApi.renderer  →  getRenderer()  →  pumpIfNeeded()  →  tick()
```

`pumpIfNeeded()` 节流到 8ms，一帧里多次读 `texture` 不会重复拉取。

---

## LiquidBounce 特有的几件事

### `MCEFBrowser` 必须 `extends CefBrowserOsr`

不能只做委托。LB 有三处依赖它是 `org.cef.browser.CefBrowser` 的子类型：

1. `onAfterCreated(cefBrowser)` / `onLoadEnd(...)` 的形参类型
2. `getBrowserByApi(apiInstance)` 的反查
3. `markInitialized` 靠反查结果置位 `isInitialized`

写成「独立类 + delegate 转发」时 `instanceof` 为 false，反查永远返回
`null`，`isInitialized` 不置位 —— 表现为「Waiting for browser to be
initialized」30 秒超时、之后点不了东西。

也不能直接继承本体：本体的 `getRenderer()` 返回本体渲染器类型，Java
不允许只按返回类型重写。最终写成
`extends CefBrowserOsr implements BrowserBackend`，内部持有 delegate。

### 画布尺寸必须在构造时传

`create` 命令在构造那一刻就发给宿主了。事后 `resize()` 只是补一次
`setSize` —— 宿主会先按默认尺寸建一遍渲染，而且画质档还可能直接忽略
后续 `setSize`。

### 派发要用包装层自己

```java
// 错：LB 用 find { it.browserApi == instance } 反查，比的是包装层引用
c.dispatchAfterCreated(this);   // this 是本体 → 反查失败

// 对：由包装层的 tick() 发起
clientRef.dispatchAfterCreated(this);   // this 就是列表里那个
```

### 派发的时机

LB 的 `createBrowser` 是 `CefBrowser(...).apply(::addBrowser)` ——
构造完成后才加进列表。构造期就派发的话反查必然落空，所以要有最短
存活时间（当前 100ms）。

而且**派发不能放 `tick()` 里** —— LB 从不调 `tick()`，那段代码
一次都不执行。放 `pumpIfNeeded()` 才对。

### 暂停态

`ESC` 会触发 `mc.isPaused()`。早期实现直接 `if (isPaused()) return;`，
于是暂停后什么都不做。但 LB 的 ClickGUI / HUD 本身就是暂停态下的界面。

现在暂停时：帧照拉、数据照给，**只跳过 GL 上传**。

---

## 已知限制

| 功能 | 状态 | 原因 |
|---|---|---|
| 加速绘制 | ❌ 不触发 | Android 没有 DMA-BUF 共享纹理通道，`addOnAcceleratedPaintListener` 永不回调 |
| 前进 / 后退 | ❌ 空实现 | IPC 协议没有这两个命令 |
| `N_DoMessageLoopWork` | ⚠️ 空实现 | 宿主进程自己挂在 Android Looper 上，MC 侧没有循环可泵 |
| `getTitle()` | ❌ 恒空串 | Cefrium 0.21.0 已提供 API，本项目未升级 |
| 光标监听 | ❌ 不触发 | 两侧都没有 cursor 命令 |
| 架构 | 仅 `arm64-v8a` | `libcef.so` 一个架构就 209 MB |

---

## 构建

```bash
cd Mcef_Android/26.1.2
bash gradlew build
# 产物：build/libs/mcef-fabric-26.1.2-android-2.4.0.jar
```

需要 **JDK 25** 与 **Gradle 9.5.1**。首次构建会下载 MC 与 Fabric 依赖。

---

## 版权

- 本仓库代码：见 [LICENSE](../LICENSE)（GPL-3.0）
- JCEF 的 API 形状来自 Chromium/CEF（BSD-3-Clause）
- [Cefrium](https://cefrium.com/) 为 **LGPL-3.0-or-later 与 Cefrium Commercial 双许可**。
  其二进制随引擎插件 APK 一同分发，需遵守 LGPL-3.0 的分发义务
