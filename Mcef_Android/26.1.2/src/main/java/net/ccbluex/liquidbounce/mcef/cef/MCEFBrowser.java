/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef.cef;

import com.mcefandroid.mcef.MCEFClient;
import com.mcefandroid.mcef.listeners.MCEFCursorChangeListener;
import net.ccbluex.liquidbounce.mcef.cef.backend.BrowserBackend;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * LB 的浏览器门面，包在本体 {@code com.mcefandroid.mcef.MCEFBrowser} 外面。
 *
 * <p>为什么是<b>包装</b>而不是继承：LB 用的 API 与本体差别很大 ——
 * LB 用 {@code addOnPaintListener} 回调拿帧、用 {@code getViewRect} /
 * {@code zoomLevel} 这类属性，而本体是 {@code getTextureID} 驱动的拉取模型。
 * 继承无法把这些映射出来，包装加转换才自然。</p>
 *
 * <p>帧数据流：本体的渲染器持有 CEF 上传的 GL 纹理；这里在 {@link #tick()}
 * 时把「有新帧」转成 {@code onPaint} 回调（带 BGRA 像素），
 * 这样 LB 的 {@code addOnPaintListener} 能照常工作。</p>
 *
 * <p>Android 上 LB 实际走的是 WebView 后端（见 {@code MCEFPlatform}），
 * 所以本类主要用于让代码编译通过、以及在 WebView 不可用时作为回退。</p>
 */
public class MCEFBrowser implements BrowserBackend {

    private final com.mcefandroid.mcef.MCEFBrowser delegate;
    private final List<Consumer<PaintInfo>> paintListeners = new CopyOnWriteArrayList<>();
    private final List<Consumer<AcceleratedPaintInfo>> acceleratedPaintListeners =
            new CopyOnWriteArrayList<>();

    private volatile double zoomLevel = 0.0;
    private volatile int width;
    private volatile int height;
    private volatile boolean valid = true;
    private volatile MCEFRenderer lbRenderer;
    private volatile long lastPumpNanos;

    /** 上一次派发出去的画面尺寸，用来判断是否需要重新分配缓冲。 */
    private int lastPaintedWidth = -1;
    private int lastPaintedHeight = -1;

    public MCEFBrowser(MCEFClient client, String url, boolean transparent,
                       MCEFBrowserSettings browserSettings) {
        this(client, url, transparent, 1280, 720, browserSettings);
    }

    /**
     * 带初始尺寸的构造器。
     *
     * <p><b>创建时就必须知道尺寸</b> —— 因为 create 命令在这一刻就发给宿主了。
     * 之后再 {@code resize()} 只是补一次 setSize，宿主会先按默认尺寸建一遍
     * 再改，白渲染一次；而且如果宿主不理会后续 setSize（画质档强制覆盖），
     * 最终尺寸就永远是默认值。</p>
     *
     * <p>这就是之前「视口 1400x630、画布 1920x1080」的成因。</p>
     */
    public MCEFBrowser(MCEFClient client, String url, boolean transparent,
                       int width, int height, MCEFBrowserSettings browserSettings) {
        this.delegate = new com.mcefandroid.mcef.MCEFBrowser(
                client, url, transparent, width, height, true);
        this.width = width;
        this.height = height;
        // 让本体知道自己的包装层是谁 —— 派发 JCEF 回调时要传这个，
        // 因为 LB 反查浏览器用的是包装类的引用相等。
        this.delegate.setOuterWrapper(this);
    }

    // ── 本体访问 ──

    /** 底层的本体实例。需要本体独有能力时用它。 */
    public com.mcefandroid.mcef.MCEFBrowser getDelegate() {
        return delegate;
    }

    /** LB 侧的渲染器包装。每次调用返回同一个实例（LB 会持有它）。 */
    public MCEFRenderer getRenderer() {
        pumpIfNeeded();
        if (lbRenderer == null) {
            lbRenderer = new MCEFRenderer(
                    (com.mcefandroid.mcef.MCEFRenderer) delegate.getRenderer());
            lbRenderer.setBrowserOwner(this);
        }
        return lbRenderer;
    }

    // ── 帧回调 ──

    /**
     * 注册画面回调。LB 用它比对画面尺寸与视口。
     *
     * <p>回调在 {@link #tick()} 里触发，不在 CEF 的渲染线程 ——
     * UI 侧改东西不会撞进 native。</p>
     */
    @Override
    public void addOnPaintListener(Consumer<PaintInfo> listener) {
        if (listener != null) {
            paintListeners.add(listener);
        }
    }

    @Override
    public void removeOnPaintListener(Consumer<PaintInfo> listener) {
        paintListeners.remove(listener);
    }

    /** 注册加速绘制回调。Android 无共享纹理，它永远收不到事件。 */
    public void addOnAcceleratedPaintListener(Consumer<AcceleratedPaintInfo> listener) {
        if (listener != null) {
            acceleratedPaintListeners.add(listener);
        }
    }

    public void removeOnAcceleratedPaintListener(Consumer<AcceleratedPaintInfo> listener) {
        acceleratedPaintListeners.remove(listener);
    }

    /**
     * 主动拉一次帧。
     *
     * <p><b>为什么要这个</b>：LB 的 {@code CefBrowser} 从不调用
     * {@code browserApi.tick()} —— 它只在 {@code texture} 属性里读
     * {@code renderer.getTextureSetup()}。而我们的帧要靠 tick() 去
     * 宿主进程拉（IPC 是应答式的，不是我推你收）。
     *
     * <p>不补这一步，表现就是：宿主进程一直在推帧（mcef-bridge.log 里
     * 能看到 frame hdr #N），但 MC 侧永远拿不到，画面全黑。</p>
     *
     * <p>节流到最多每 16ms 一次 —— LB 在一帧里可能多次读 texture 属性。</p>
     */
    /** 供 MCEFRenderer 调用的公开入口。 */
    public void pumpIfNeededPublic() {
        pumpIfNeeded();
    }

    private void pumpIfNeeded() {
        final long now = System.nanoTime();
        if (now - lastPumpNanos < 16_000_000L) {
            return;
        }
        lastPumpNanos = now;
        try {
            delegate.tick();
        } catch (Throwable ignored) {
            // 拉帧失败不该中断渲染，下一帧会重试。
        }
    }

    /**
     * 每帧调用。把本体的「是否需要重绘」转成 LB 的 paint 回调。
     *
     * <p>这里不复制像素 —— LB 只读 {@code width/height} 做尺寸比对；
     * 真要取像素走 {@code getRenderer().getTextureID()} 那条路。
     * 传 null 的 pixels 是明确的「只用尺寸」语义。</p>
     */
    public void tick() {
        delegate.tick();
        pumpIfNeeded();

        final int w = delegate.getBounds().width;
        final int h = delegate.getBounds().height;
        if (w <= 0 || h <= 0) {
            return;
        }
        if (w == lastPaintedWidth && h == lastPaintedHeight) {
            return;
        }
        lastPaintedWidth = w;
        lastPaintedHeight = h;

        final PaintInfo info = new PaintInfo(w, h, null);
        for (Consumer<PaintInfo> l : paintListeners) {
            try {
                l.accept(info);
            } catch (Throwable ignored) {
                // 单个监听器抛异常不该影响其它监听器，也不该中断渲染循环。
            }
        }
    }

    // ── 导航 ──

    @Override
    public void loadUrl(String url) {
        delegate.loadURL(url);
    }

    public void loadURL(String url) {
        delegate.loadURL(url);
    }

    @Override
    public void reload() {
        delegate.loadURL(delegate.getURL());
    }

    public void reloadIgnoreCache() {
        // 本体的 IPC 协议没有「忽略缓存重载」命令，退化为普通重载。
        // 对 LB 的用途（热更新界面）足够。
        reload();
    }

    @Override
    public void goBack() {
        // 本体目前不实现前进/后退（IPC 协议无对应命令）。
        // 保留方法让 LB 的按钮不崩，行为是无操作。
    }

    @Override
    public void goForward() {
    }

    @Override
    public void stopLoading() {
    }

    @Override
    public void evaluateJavaScript(String script) {
        delegate.executeJavaScript(script, delegate.getURL(), 0);
    }

    /**
     * 清空画面。
     *
     * <p>LB 在切换页面或隐藏浏览器时调它，期望把纹理内容清掉。
     * 本体没有对应的 IPC 命令，这里只把尺寸标记重置 ——
     * 下一次 {@link #tick()} 会重新派发一次 paint 回调，
     * 让 LB 那侧重新取帧。</p>
     *
     * <p>不置 valid=false：clear 是「清空」不是「关闭」，
     * 之后还能继续加载页面。</p>
     */
    public void clear() {
        lastPaintedWidth = -1;
        lastPaintedHeight = -1;
    }

    @Override
    public void close() {
        valid = false;
        delegate.close();
        paintListeners.clear();
        acceleratedPaintListeners.clear();
    }

    // ── 尺寸 ──

    @Override
    public void resize(int width, int height) {
        this.width = width;
        this.height = height;
        // 走本体的 resize，不要直接 setCanvasSize ——
        // resize 里有「消费方是否显式设过画布」的判断，直接调 setCanvasSize
        // 会把那个标志置位，导致后续 resize 全部失效。
        delegate.resize(width, height);
    }

    /** LB 用这个拿视口尺寸做画面比对。签名带 CefBrowser 参数，与官方一致。 */
    public java.awt.Rectangle getViewRect(org.cef.browser.CefBrowser browser) {
        return new java.awt.Rectangle(0, 0, width, height);
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public int getHeight() {
        return height;
    }

    // ── 输入 ──

    @Override
    public void sendMouseEvent(int x, int y, int buttons) {
        delegate.sendMouseMove(x, y);
    }

    @Override
    public void sendMouseDrag(int x, int y) {
        delegate.sendMouseMove(x, y);
    }

    @Override
    public void sendMouseClick(int x, int y, int button, boolean pressed) {
        if (pressed) {
            delegate.sendMousePress(x, y, button);
        } else {
            delegate.sendMouseRelease(x, y, button);
        }
    }

    public void sendMouseMove(int x, int y) {
        delegate.sendMouseMove(x, y);
    }

    public void sendMousePress(int x, int y, int button) {
        delegate.sendMousePress(x, y, button);
    }

    public void sendMouseRelease(int x, int y, int button) {
        delegate.sendMouseRelease(x, y, button);
    }

    public void sendMouseWheel(int x, int y, double amount) {
        delegate.sendMouseWheel(x, y, amount, 0);
    }

    @Override
    public void sendKeyPress(int keyCode, long scanCode, int modifiers) {
        delegate.sendKeyPress(keyCode, scanCode, modifiers);
    }

    @Override
    public void sendKeyRelease(int keyCode, long scanCode, int modifiers) {
        delegate.sendKeyRelease(keyCode, scanCode, modifiers);
    }

    @Override
    public void sendKeyTyped(char character, int modifiers) {
        delegate.sendKeyTyped(character, modifiers);
    }

    @Override
    public void setFocus(boolean focused) {
        delegate.setFocus(focused);
    }

    // ── 状态 ──

    @Override
    public String getUrl() {
        return delegate.getURL();
    }

    public String getURL() {
        return delegate.getURL();
    }

    /** 实例标识。LB 用它区分多个浏览器。 */
    public int getIdentifier() {
        return System.identityHashCode(this);
    }

    @Override
    public boolean isValid() {
        return valid;
    }

    @Override
    public boolean isPaintReady() {
        return getRenderer().isTextureReady();
    }

    public double getZoomLevel() {
        return zoomLevel;
    }

    public void setZoomLevel(double zoomLevel) {
        this.zoomLevel = zoomLevel;
        delegate.setDeviceScaleFactor(Math.pow(1.2, zoomLevel));
    }

    public MCEFCursorChangeListener getCursorChangeListener() {
        return delegate.getCursorChangeListener();
    }

    public void setCursorChangeListener(MCEFCursorChangeListener listener) {
        delegate.setCursorChangeListener(listener);
    }

    public boolean isTextureReady() {
        return getRenderer().isTextureReady();
    }

    /** 加速绘制帧信息。Android 上不会产生，保留类型定义。 */
    public static class AcceleratedPaintInfo {
        public final int width;
        public final int height;

        public AcceleratedPaintInfo(int width, int height) {
            this.width = width;
            this.height = height;
        }
    }
}
