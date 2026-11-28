/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef.cef;

/**
 * LB 侧的 CefClient 门面。
 *
 * <p>LB 的 {@code CefBrowserBackend.kt:168} 会调 {@code client.addLoadHandler(...)}
 * 监听页面加载，所以这些方法要真的转到 {@link org.cef.CefClient}。</p>
 */
public class MCEFClient {

    private final org.cef.CefClient handle;

    public MCEFClient(org.cef.CefClient handle) {
        this.handle = handle == null ? new org.cef.CefClient() : handle;
    }

    /** 底层的 CefClient。 */
    public org.cef.CefClient getHandle() {
        return handle;
    }

    public void addLoadHandler(org.cef.handler.CefLoadHandler handler) {
        handle.addLoadHandler(handler);
    }

    public boolean removeLoadHandler(org.cef.handler.CefLoadHandler handler) {
        return handle.removeLoadHandler(handler);
    }

    public void addDisplayHandler(org.cef.handler.CefDisplayHandler handler) {
        handle.addDisplayHandler(handler);
    }

    public boolean removeDisplayHandler(org.cef.handler.CefDisplayHandler handler) {
        return handle.removeDisplayHandler(handler);
    }
}
