/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef.event;

/**
 * 键盘事件。
 *
 * <p>三种类型对应 CEF 的 {@code KEYDOWN} / {@code KEYUP} / {@code CHAR}。
 * 打印字符时 CEF 期望「按下 + 字符」两条，见
 * {@code MCEFBrowser.sendKeyPress} 的实现。</p>
 */
public class CefKeyEvent {

    /** 按下。 */
    public static final int KEY_PRESS = 0;
    /** 抬起。 */
    public static final int KEY_RELEASE = 1;
    /** 字符输入（不含按键本身）。 */
    public static final int KEY_TYPE = 2;

    public final int type;
    /** 平台键码（Windows 虚拟键码或 Android KeyEvent 键码，取决于调用方）。 */
    public final int keyCode;
    /** 产生的字符；非打印键为 0。 */
    public final char character;
    /** 修饰键掩码。 */
    public final int modifiers;

    public CefKeyEvent(int type, int keyCode, char character, int modifiers) {
        this.type = type;
        this.keyCode = keyCode;
        this.character = character;
        this.modifiers = modifiers;
    }

    public int getType() {
        return type;
    }

    public int getKeyCode() {
        return keyCode;
    }

    public char getCharacter() {
        return character;
    }

    public int getModifiers() {
        return modifiers;
    }
}
