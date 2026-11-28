/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package org.cef.event;

/**
 * 鼠标事件。
 *
 * <p>字段名与 JCEF 上游保持一致 —— 消费方的字节码按名字取字段，
 * 改名就是 {@code NoSuchFieldError}。</p>
 */
public class CefMouseEvent {

    /** 鼠标移动（无按键状态变化）。 */
    public static final int MOUSE_MOVED = 0;
    /** 左键。 */
    public static final int BUTTON1_MASK = 1;
    /** 右键。 */
    public static final int BUTTON2_MASK = 2;
    /** 中键。 */
    public static final int BUTTON3_MASK = 4;

    /** 事件类型，见 {@link #MOUSE_MOVED}。 */
    public final int type;
    public final int x;
    public final int y;
    /** 点击次数。 */
    public final int clickCount;
    /** 触发的按键编号，-1 表示无。 */
    public final int button;
    /** 按键掩码，见 {@code BUTTON*_MASK}。 */
    public final int modifiers;

    public CefMouseEvent(int type, int x, int y, int clickCount, int button, int modifiers) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.clickCount = clickCount;
        this.button = button;
        this.modifiers = modifiers;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getModifiers() {
        return modifiers;
    }
}
