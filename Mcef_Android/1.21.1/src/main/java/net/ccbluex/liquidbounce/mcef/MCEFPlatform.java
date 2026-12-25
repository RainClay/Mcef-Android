/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef;

/**
 * 运行平台。LB 用 {@link #isAndroid()} 在 Android 上切到 WebView 后端。
 *
 * <p>这里返回值固定：本库只为 Android 编译，不存在其它平台的可能。</p>
 */
public final class MCEFPlatform {

    private static final MCEFPlatform PLATFORM = new MCEFPlatform();

    private MCEFPlatform() {
    }

    public static MCEFPlatform getPlatform() {
        return PLATFORM;
    }

    public boolean isAndroid() {
        return true;
    }

    public boolean isWindows() {
        return false;
    }

    public boolean isLinux() {
        return false;
    }

    public boolean isMacOs() {
        return false;
    }

    @Override
    public String toString() {
        return "android";
    }
}
