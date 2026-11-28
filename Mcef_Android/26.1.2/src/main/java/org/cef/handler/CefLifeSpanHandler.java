/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef.handler;

import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;

/**
 * 浏览器生命周期回调。
 *
 * <p>消费方用 {@link CefLifeSpanHandlerAdapter} 继承它，只覆盖关心的几个。</p>
 */
public interface CefLifeSpanHandler {

    /** 即将弹出新窗口。返回 true 表示由消费方处理（阻止默认行为）。 */
    default boolean onBeforePopup(CefBrowser browser, CefFrame frame,
                                  String targetUrl, String targetFrameName) {
        return false;
    }

    /** 浏览器创建完成。 */
    default void onAfterCreated(CefBrowser browser) {
    }

    /** 父窗口变化。 */
    default void onAfterParentChanged(CefBrowser browser) {
    }

    /** 即将关闭。返回 true 表示消费方自行关闭。 */
    default boolean doClose(CefBrowser browser) {
        return false;
    }

    /** 已关闭。 */
    default void onBeforeClose(CefBrowser browser) {
    }
}
