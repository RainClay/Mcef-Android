/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef.cef;

import com.mcefandroid.mcef.MCEFClient;
import net.ccbluex.liquidbounce.mcef.cef.backend.BrowserBackend;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefBrowserOsr;

import java.awt.Rectangle;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * LB 侧的浏览器。
 *
 * <h3>为什么继承 CefBrowserOsr 而不是我们的本体</h3>
 *
 * <p>官方 MCEF 这个类就是 {@code extends org.cef.browser.CefBrowserOsr}。
 * LB 有三处依赖它是 {@link CefBrowser} 的子类型：</p>
 *
 * <ol>
 *   <li>{@code onAfterCreated(cefBrowser: CefBrowser)} / {@code onLoadEnd(...)}
 *       的形参类型；</li>
 *   <li>{@code getBrowserByApi(apiInstance: CefBrowser)} 的反查；</li>
 *   <li>{@code markInitialized} 靠反查结果置位 {@code isInitialized}。</li>
 * </ol>
 *
 * <p>写成「独立类 + delegate 转发」时 {@code instanceof CefBrowser} 为 false，
 * 反查永远返回 null，{@code isInitialized} 不置位 —— 表现为
 * 「Waiting for browser to be initialized」30 秒超时、之后点不了东西。</p>
 *
 * <p>也不能直接继承本体 {@code com.mcefandroid.mcef.MCEFBrowser}：
 * 那个类的 {@code getRenderer()} 返回本体渲染器类型，Java 不允许只按
 * 返回类型重写，而我们又必须返回 LB 自己的渲染器类型。</p>
 *
 * <h3>职责划分</h3>
 *
 * <p>画面/输入/导航全部转给 {@link #delegate}（本体）；
 * 本类只额外提供 LB 需要的 GPU 纹理上传与 paint 回调。</p>
 */
public class MCEFBrowser extends CefBrowserOsr implements BrowserBackend {

    private final com.mcefandroid.mcef.MCEFBrowser delegate;
    private final MCEFClient clientRef;
    private final long createdAtMs = System.currentTimeMillis();

    private final List<Consumer<PaintInfo>> paintListeners = new CopyOnWriteArrayList<>();
    private final List<Consumer<AcceleratedPaintInfo>> acceleratedPaintListeners =
            new CopyOnWriteArrayList<>();

    private final MCEFRenderer lbRenderer;
    private volatile double zoomLevel;
    private volatile boolean valid = true;
    private volatile long lastPumpNanos;
    private volatile long lastPumpedAtMs;
    private int width;
    private int height;
    private int lastPaintedWidth = -1;
    private int lastPaintedHeight = -1;

    public MCEFBrowser(MCEFClient client, String url, boolean transparent,
                       MCEFBrowserSettings browserSettings) {
        this(client, url, transparent, 1280, 720, browserSettings);
    }

    public MCEFBrowser(MCEFClient client, String url, boolean transparent,
                       int width, int height, MCEFBrowserSettings browserSettings) {
        super(transparent);
        this.width = width;
        this.height = height;
        this.clientRef = client;
        this.delegate = new com.mcefandroid.mcef.MCEFBrowser(
                client, url, transparent, width, height, true);
        this.lbRenderer = new MCEFRenderer(delegate.getRenderer());
        this.lbRenderer.setBrowserOwner(this);
        this.identifier = System.identityHashCode(this);
    }

    // ── 本体访问 ──

    public com.mcefandroid.mcef.MCEFBrowser getDelegate() {
        return delegate;
    }

    /**
     * 主动拉一次帧。
     *
     * <p>LB 从不调 {@code tick()}，它只在 {@code texture} 属性里读渲染器。
     * 而本体的帧是应答式拉取的，所以必须补这个驱动点。</p>
     */
    public void pumpIfNeeded() {
        // 节流到 8ms：一帧里 LB 可能多次读 texture 属性。
        final long now = System.currentTimeMillis();
        if (now - lastPumpedAtMs < 8L) {
            return;
        }
        lastPumpedAtMs = now;
        try {
            delegate.tick();
        } catch (Throwable ignored) {
        }
        dispatchLifecycleOnce();
    }

    /**
     * 派发 onAfterCreated / onLoadEnd，各一次。
     *
     * <p>放在这里而不是 {@code tick()}：LB 从不调 {@code tick()}，
     * 它只在 {@code texture} 属性里读 {@code renderer.getTextureSetup()}，
     * 那条链会走到 {@link #pumpIfNeeded()}。把派发放 tick 里等于永不执行。</p>
     *
     * <p>必须传 {@code this}：LB 的 {@code getBrowserByApi(instance)} 拿
     * instance 去列表里反查，比的是包装层引用。</p>
     */
    private void dispatchLifecycleOnce() {
        // 创建后 100ms 内不派发。
        //
        // LB 的 createBrowser 是
        //   CefBrowser(...).apply(::addBrowser)
        // 构造完成之后才把浏览器加进 browsers 列表。若在构造期就派发，
        // getBrowserByApi 反查必然落空。等一小会儿让 addBrowser 先跑完。
        if (System.currentTimeMillis() - createdAtMs < 100L) {
            return;
        }
        try {
            if (!delegate.isAfterCreatedDispatched()) {
                delegate.markAfterCreatedDispatched();
                if (clientRef != null) {
                    clientRef.dispatchAfterCreated(this);
                }
            }
            if (delegate.isAfterCreatedDispatched() && !delegate.isLoadEndDispatched()) {
                final String u = delegate.getURL();
                if (u != null && !u.isEmpty()) {
                    delegate.markLoadEndDispatched();
                    if (clientRef != null) {
                        clientRef.dispatchLoadEnd(this, null, 200);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public MCEFRenderer getRenderer() {
        pumpIfNeeded();
        return lbRenderer;
    }

    // ── CefBrowserOsr 的抽象方法 ──

    @Override
    public void onPaint(CefBrowser browser, boolean popup, Rectangle[] dirtyRects,
                        ByteBuffer buffer, int width, int height) {
        final PaintInfo info = new PaintInfo(width, height,
                buffer == null ? null : buffer.duplicate());
        for (Consumer<PaintInfo> l : paintListeners) {
            try {
                l.accept(info);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void onPopupShow(CefBrowser browser, boolean show) {
    }

    @Override
    public void onPopupSize(CefBrowser browser, Rectangle size) {
    }

    // ── paint 监听 ──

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

    public void addOnAcceleratedPaintListener(Consumer<AcceleratedPaintInfo> listener) {
        if (listener != null) {
            acceleratedPaintListeners.add(listener);
        }
    }

    public void removeOnAcceleratedPaintListener(Consumer<AcceleratedPaintInfo> listener) {
        acceleratedPaintListeners.remove(listener);
    }

    /** 每帧调用。派发 paint 回调，并补 JCEF 的生命周期事件。 */
    public void tick() {
        delegate.tick();
        dispatchLifecycleOnce();
        final int w = width;
        final int h = height;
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
        final String u = delegate.getURL();
        if (u != null && !u.isEmpty()) {
            delegate.loadURL(u);
        }
    }

    public void reloadIgnoreCache() {
        reload();
    }

    @Override
    public void goBack() {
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

    @Override
    public void executeJavaScript(String code, String url, int line) {
        delegate.executeJavaScript(code, url, line);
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
        delegate.resize(width, height);
    }

    public Rectangle getViewRect(CefBrowser browser) {
        return new Rectangle(0, 0, width, height);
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

    // ── LB 直接调用的输入方法（签名见 LB 字节码）──
    // 这几个重写时漏了，LB 用 invokevirtual 找本类的方法，继承来的不算。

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

    @Override
    public boolean isValid() {
        return valid;
    }

    @Override
    public boolean isPaintReady() {
        return lbRenderer.isTextureReady();
    }

    // ── 其它 ──

    public double getZoomLevel() {
        return zoomLevel;
    }

    public void setZoomLevel(double zoomLevel) {
        this.zoomLevel = zoomLevel;
        delegate.setDeviceScaleFactor(Math.pow(1.2, zoomLevel));
    }

    public void clear() {
        lastPaintedWidth = -1;
        lastPaintedHeight = -1;
    }

    // ── 其余 CefBrowser 接口方法（转给本体）──

    @Override
    public org.cef.browser.CefFrame getMainFrame() {
        return delegate.getMainFrame();
    }

    @Override
    public boolean isPageLoading() {
        return delegate.isPageLoading();
    }

    @Override
    public void close(boolean force) {
        close();
    }

    @Override
    public boolean isClosing() {
        return !valid;
    }

    @Override
    public String getTitle() {
        return delegate.getTitle();
    }

    @Override
    public Rectangle getBounds() {
        return new Rectangle(0, 0, width, height);
    }

    @Override
    public void sendQuery(String query, int queryId) {
        delegate.sendQuery(query, queryId);
    }

    @Override
    public void sendQuery(String query, int queryId, String request, boolean persistent) {
        delegate.sendQuery(query, queryId, request, persistent);
    }

    @Override
    public java.util.HashMap<String, Object> getQueryHandlers() {
        return queryHandlers;
    }

    @Override
    public void sendMouseMove(int x, int y, int modifiers, boolean leave) {
        delegate.sendMouseMove(x, y, modifiers, leave);
    }

    @Override
    public void sendMousePress(int x, int y, int button, int clickCount,
                               int modifiers, boolean release) {
        delegate.sendMousePress(x, y, button, clickCount, modifiers, release);
    }

    @Override
    public void sendMouseRelease(int x, int y, int button, int clickCount, int modifiers) {
        delegate.sendMouseRelease(x, y, button, clickCount, modifiers);
    }

    @Override
    public void sendMouseWheel(int x, int y, int deltaX, int deltaY, int modifiers) {
        delegate.sendMouseWheel(x, y, deltaX, deltaY, modifiers);
    }

    @Override
    public void sendKeyPress(int keyCode, int modifiers, long scanCode, char character) {
        delegate.sendKeyPress(keyCode, modifiers, scanCode, character);
    }

    @Override
    public void sendKeyRelease(int keyCode, int modifiers, long scanCode, char character) {
        delegate.sendKeyRelease(keyCode, modifiers, scanCode, character);
    }

    @Override
    public void sendKeyTyped(char character, int modifiers, long scanCode) {
        delegate.sendKeyTyped(character, modifiers, scanCode);
    }

    @Override
    public void createImmediately() {
        delegate.createImmediately();
    }

    @Override
    public void setCloseAllowed() {
        closeAllowed = true;
    }

    @Override
    public void setCursorChangeListener(Object listener) {
        if (listener instanceof com.mcefandroid.mcef.listeners.MCEFCursorChangeListener) {
            delegate.setCursorChangeListener(
                    (com.mcefandroid.mcef.listeners.MCEFCursorChangeListener) listener);
        }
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
