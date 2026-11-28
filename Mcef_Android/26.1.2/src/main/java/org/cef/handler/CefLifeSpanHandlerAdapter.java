/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef.handler;

import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;

/**
 * {@link CefLifeSpanHandler} 的空实现基类。
 *
 * <p>消费方继承它，只覆盖需要的方法 —— 这是 JCEF 的标准用法
 * （LiquidBounce 就是 {@code object : CefLifeSpanHandlerAdapter() { ... }}）。</p>
 */
public abstract class CefLifeSpanHandlerAdapter implements CefLifeSpanHandler {

    @Override
    public boolean onBeforePopup(CefBrowser browser, CefFrame frame,
                                 String targetUrl, String targetFrameName) {
        return false;
    }

    @Override
    public void onAfterCreated(CefBrowser browser) {
    }

    @Override
    public void onAfterParentChanged(CefBrowser browser) {
    }

    @Override
    public boolean doClose(CefBrowser browser) {
        return false;
    }

    @Override
    public void onBeforeClose(CefBrowser browser) {
    }
}
