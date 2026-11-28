/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef.handler;

/**
 * Linux 的 GPU 纹理共享信息（DMA-BUF）。
 *
 * <p>Android 上永远为空 —— 这里只保留字段定义让桌面代码能编译。</p>
 */
public class CefAcceleratedPaintInfoLinux extends CefAcceleratedPaintInfo {

    public int plane_count;
    /** 每个 plane 的 DMA-BUF fd。 */
    public int[] plane_fds = new int[0];
    /** 每个 plane 的字节偏移。 */
    public long[] plane_offsets = new long[0];
    /** 每个 plane 的行跨度。 */
    public int[] plane_strides = new int[0];
    /** DRM 格式修饰符。 */
    public long modifier;

    public CefAcceleratedPaintInfoLinux() {
        super();
    }

    public boolean hasDmaBufPlanes() {
        return plane_count > 0 && plane_fds != null && plane_fds.length > 0;
    }
}
