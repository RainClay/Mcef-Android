/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef.handler;

/**
 * GPU 加速绘制的帧信息（平台无关的基类）。
 *
 * <p><b>Android 上不会用到。</b> Cefrium 只有 OSR 的 CPU 帧（
 * {@code OnPaint} 给的 BGRA buffer），没有共享纹理通道。
 * 保留这个类型是为了让依赖它的桌面 MCEF 代码能编译。</p>
 *
 * <p>如果将来 Cefrium 暴露了 AHardwareBuffer 或 EGLImage，可以在这里
 * 扩展一个 Android 子类，而不必改动消费方。</p>
 */
public class CefAcceleratedPaintInfo {

    /** 纹理格式。0 表示未知。 */
    public int format;
    /** 纹理宽度（物理像素）。 */
    public int width;
    /** 纹理高度（物理像素）。 */
    public int height;

    public CefAcceleratedPaintInfo() {
    }

    public CefAcceleratedPaintInfo(int format, int width, int height) {
        this.format = format;
        this.width = width;
        this.height = height;
    }
}
