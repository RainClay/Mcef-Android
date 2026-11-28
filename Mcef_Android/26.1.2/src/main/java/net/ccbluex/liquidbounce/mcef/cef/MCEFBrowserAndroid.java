/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef.cef;

import com.mcefandroid.mcef.MCEFClient;

/**
 * Android 专用浏览器。
 *
 * <p>LB 在 Android 上（{@code MCEFPlatform.isAndroid()} 为 true）会走
 * WebView 后端，用这个类。它比 {@link MCEFBrowser} 多的是
 * 「从 WebView 拉帧」的能力，而那部分在 ZL2 的宿主进程里 —— 这里只保留
 * LB 会调用的接口，渲染仍在 {@code CefBrowserOsr} 那条路上完成。</p>
 *
 * <p>所以它继承 {@link MCEFBrowser}：所有方法直接可用，
 * 只额外提供 WebView 相关的那几个。</p>
 */
public class MCEFBrowserAndroid extends MCEFBrowser {

    public MCEFBrowserAndroid(MCEFClient client, String url, boolean transparent,
                              MCEFBrowserSettings browserSettings) {
        super(client, url, transparent, browserSettings);
    }

    /**
     * 当前 URL。
     *
     * <p>声明一次是为了让字节码里本类直接有这个方法 —— LB 按
     * {@code MCEFBrowserAndroid} 类型调用时，JVM 走的是本类的
     * invokevirtual，虽然继承也能找到，显式声明更稳妥。</p>
     */
    @Override
    public String getUrl() {
        return super.getUrl();
    }
}
