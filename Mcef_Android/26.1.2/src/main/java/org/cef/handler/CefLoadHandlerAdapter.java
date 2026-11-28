/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef.handler;

import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;

import org.cef.network.CefRequest;

/**
 * {@link CefLoadHandler} 的空实现基类。
 *
 * <p>消费方继承它，只覆盖关心的回调。</p>
 */
public abstract class CefLoadHandlerAdapter implements CefLoadHandler {

    @Override
    public void onLoadingStateChange(CefBrowser browser, boolean isLoading,
                                     boolean canGoBack, boolean canGoForward) {
    }

    @Override
    public void onLoadStart(CefBrowser browser, CefFrame frame,
                            CefRequest.TransitionType transitionType) {
    }

    @Override
    public void onLoadEnd(CefBrowser browser, CefFrame frame, int httpStatusCode) {
    }

    @Override
    public void onLoadError(CefBrowser browser, CefFrame frame,
                            CefLoadHandler.ErrorCode errorCode,
                            String errorText, String failedUrl) {
    }
}
