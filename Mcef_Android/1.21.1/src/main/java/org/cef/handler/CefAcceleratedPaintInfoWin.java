/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef.handler;

/**
 * Windows 的 GPU 纹理共享信息（D3D11 共享句柄）。
 *
 * <p>Android 上永远为空 —— 只保留字段让桌面代码能编译。</p>
 */
public class CefAcceleratedPaintInfoWin extends CefAcceleratedPaintInfo {

    /** D3D11 共享纹理句柄。 */
    public long shared_texture_handle;

    public CefAcceleratedPaintInfoWin() {
        super();
    }
}
