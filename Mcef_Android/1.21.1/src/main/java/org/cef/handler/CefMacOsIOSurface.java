/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef.handler;

/**
 * macOS 专用的 IOSurface 绑定工具。
 *
 * <p>Android 上不可用。方法保留签名让桌面代码能编译；调用会抛
 * {@link UnsupportedOperationException}，因为 Android 没有 IOSurface，
 * 静默返回反而会让调用方以为绑定成功了。</p>
 */
public final class CefMacOsIOSurface {

    private CefMacOsIOSurface() {
    }

    /** 把 IOSurface 绑定到当前 GL 纹理。Android 上不支持。 */
    public static boolean bindToCurrentTexture(long ioSurface, int plane, int textureTarget) {
        throw new UnsupportedOperationException(
                "CefMacOsIOSurface is macOS-only; Android uses CPU off-screen frames");
    }
}
