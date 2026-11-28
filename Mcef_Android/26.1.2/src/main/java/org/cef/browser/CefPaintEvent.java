/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef.browser;

import java.awt.Rectangle;
import java.nio.ByteBuffer;

/**
 * 一帧绘制事件。
 *
 * <p>CEF 每收到一帧就建一个这个对象，带上像素与脏矩形。
 * LiquidBounce 的渲染路径靠它拿帧数据（通过
 * {@code addOnPaintListener} 的回调）。</p>
 *
 * <p>像素排列是 BGRA，与 CEF 的 OSR 输出一致。</p>
 */
public class CefPaintEvent {

    private final CefBrowser browser;
    private final boolean popup;
    private final Rectangle[] dirtyRects;
    private final ByteBuffer renderedFrame;
    private final int width;
    private final int height;

    public CefPaintEvent(CefBrowser browser, boolean popup, Rectangle[] dirtyRects,
                         ByteBuffer renderedFrame, int width, int height) {
        this.browser = browser;
        this.popup = popup;
        this.dirtyRects = dirtyRects;
        this.renderedFrame = renderedFrame;
        this.width = width;
        this.height = height;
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

    /** BGRA 像素。 */
    public ByteBuffer getRenderedFrame() {
        return renderedFrame;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }
}
