/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef.event;

/**
 * 滚轮事件。
 *
 * <p>继承 {@link CefMouseEvent}：滚轮事件同样带坐标与修饰键，
 * 消费方会先当鼠标事件用、再读滚动量。</p>
 */
public class CefMouseWheelEvent extends CefMouseEvent {

    public final int deltaX;
    public final int deltaY;

    public CefMouseWheelEvent(int x, int y, int modifiers, int deltaX, int deltaY) {
        super(MOUSE_MOVED, x, y, 0, -1, modifiers);
        this.deltaX = deltaX;
        this.deltaY = deltaY;
    }

    public int getDeltaX() {
        return deltaX;
    }

    public int getDeltaY() {
        return deltaY;
    }
}
