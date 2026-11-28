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
 *
 * <p>{@link Support} 的 {@code isSupported()} / {@code isBeta()} 是 LB
 * 字节码里直接调用的（{@code CefBrowserBackend.kt:201}），必须有。</p>
 */
public final class MCEFAccelerationSupport {

    /** 加速支持等级。 */
    public enum Support {
        /** 不支持，用 CPU 帧。 */
        NONE(false, false),
        /** 支持（桌面平台的 DMA-BUF / D3D / IOSurface）。 */
        SUPPORTED(true, false),
        /** 实验性支持。 */
        BETA(true, true),
        /** 未知。 */
        UNKNOWN(false, false);

        private final boolean supported;
        private final boolean beta;

        Support(boolean supported, boolean beta) {
            this.supported = supported;
            this.beta = beta;
        }

        /** 是否能走加速路径。 */
        public boolean isSupported() {
            return supported;
        }

        /** 是否是实验性支持（LB 会弹提示）。 */
        public boolean isBeta() {
            return beta;
        }
    }

    private MCEFAccelerationSupport() {
    }

    public static Support getAccelerationSupport() {
        return Support.NONE;
    }
}
