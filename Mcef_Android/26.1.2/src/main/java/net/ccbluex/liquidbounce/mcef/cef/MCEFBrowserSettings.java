/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef.cef;

import org.cef.CefBrowserSettings;

/**
 * 浏览器设置。LB 只传两个值：帧率与是否启用共享纹理。
 *
 * <p>共享纹理在 Android 上恒不可用（无 DMA-BUF 通道），但字段照收 ——
 * 由 {@link net.ccbluex.liquidbounce.mcef.MCEFAccelerationSupport} 决定
 * 实际走哪条路径。</p>
 */
public class MCEFBrowserSettings extends CefBrowserSettings {

    /** 是否启用共享纹理（GPU 直通）。Android 上会被忽略。 */
    public boolean shared_texture_enabled;

    public MCEFBrowserSettings(int frameRate, boolean sharedTextureEnabled) {
        super();
        this.windowless_frame_rate = frameRate;
        this.shared_texture_enabled = sharedTextureEnabled;
    }
}
