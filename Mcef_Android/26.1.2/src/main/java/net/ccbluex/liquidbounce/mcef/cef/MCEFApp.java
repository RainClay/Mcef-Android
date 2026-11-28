/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef.cef;

/**
 * LB 侧的 CefApp 门面。
 *
 * <p>LB 的 {@code CefBrowserBackend} 会取 {@code getApp().getHandle()} 去挂
 * 生命周期回调（见 {@code CefBrowserBackend.kt:161}）。所以这里必须能
 * 交出一个真正的 {@link org.cef.CefApp}。</p>
 */
public class MCEFApp {

    private final org.cef.CefApp handle;

    public MCEFApp(org.cef.CefApp handle) {
        this.handle = handle;
    }

    /** 底层的 CefApp。LB 用它 addLifespanHandler 之类。 */
    public org.cef.CefApp getHandle() {
        return handle;
    }
}
