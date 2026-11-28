/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef.browser;

import org.cef.handler.CefAcceleratedPaintInfo;

import java.awt.Rectangle;

/**
 * 加速绘制帧事件（GPU 共享纹理）。
 *
 * <p>桌面平台用它在进程间传纹理句柄（DMA-BUF / D3D / IOSurface）。
 * Android 走的是普通 OSR，不会产生这个事件 —— 保留类型是为了让
 * 依赖它的消费方（LiquidBounce 注册了 {@code addOnAcceleratedPaintListener}）
 * 能编译并运行。</p>
 */
public class CefAcceleratedPaintEvent {

    private final CefBrowser browser;
    private final boolean popup;
    private final Rectangle[] dirtyRects;
    private final CefAcceleratedPaintInfo acceleratedPaintInfo;

    public CefAcceleratedPaintEvent(CefBrowser browser, boolean popup,
                                    Rectangle[] dirtyRects,
                                    CefAcceleratedPaintInfo acceleratedPaintInfo) {
        this.browser = browser;
        this.popup = popup;
        this.dirtyRects = dirtyRects;
        this.acceleratedPaintInfo = acceleratedPaintInfo;
    }

    public CefBrowser getBrowser() {
        return browser;
    }

    public boolean getPopup() {
        return popup;
    }

    public Rectangle[] getDirtyRects() {
        return dirtyRects;
    }

    public CefAcceleratedPaintInfo getAcceleratedPaintInfo() {
        return acceleratedPaintInfo;
    }

    /** 帧宽度。信息缺失时返回 0。 */
    public int getWidth() {
        return acceleratedPaintInfo == null ? 0 : acceleratedPaintInfo.width;
    }

    /** 帧高度。信息缺失时返回 0。 */
    public int getHeight() {
        return acceleratedPaintInfo == null ? 0 : acceleratedPaintInfo.height;
    }
}
