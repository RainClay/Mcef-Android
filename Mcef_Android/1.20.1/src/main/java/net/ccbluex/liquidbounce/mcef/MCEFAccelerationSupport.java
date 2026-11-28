/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef;

/**
 * 加速绘制支持的探测结果。
 *
 * <p>本实现走 Cefrium 的 OSR CPU 帧（{@code OnPaint} 给的 BGRA buffer），
 * 没有 DMA-BUF / IOSurface 那套共享纹理通道，所以恒为 {@link Support#NONE}。
 * LB 拿到 NONE 就会关掉 accelerated 路径，走普通纹理上传 —— 正是我们要的。</p>
 */
public final class MCEFAccelerationSupport {

    /** 加速支持等级。 */
    public enum Support {
        /** 不支持，用 CPU 帧。 */
        NONE,
        /** 支持（桌面平台的 DMA-BUF / D3D / IOSurface）。 */
        SUPPORTED,
        /** 未知。 */
        UNKNOWN
    }

    private MCEFAccelerationSupport() {
    }

    public static Support getAccelerationSupport() {
        return Support.NONE;
    }
}
