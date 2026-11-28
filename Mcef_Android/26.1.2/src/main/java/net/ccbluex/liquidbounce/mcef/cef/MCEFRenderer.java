/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef.cef;

import net.minecraft.client.gui.render.TextureSetup;

/**
 * LB 侧的渲染器门面。
 *
 * <p>本体 {@code com.mcefandroid.mcef.MCEFRenderer} 持有 GL 纹理 ID，
 * 而 LB 是新的渲染管线（{@code GpuTextureView} + {@code GpuSampler}），
 * 两者类型不同，没法直接透传。这里做转换层。</p>
 *
 * <p><b>关键约束</b>：LB 的 {@code CefBrowser.kt:169} 写的是
 * {@code renderer.textureSetup!!} —— Kotlin 的非空断言，返回 null 会 NPE。
 * 所以未就绪时必须给一个合法的占位值，而不是 null。</p>
 */
public class MCEFRenderer {

    private final com.mcefandroid.mcef.MCEFRenderer delegate;

    public MCEFRenderer(com.mcefandroid.mcef.MCEFRenderer delegate) {
        this.delegate = delegate;
    }

    public com.mcefandroid.mcef.MCEFRenderer getDelegate() {
        return delegate;
    }

    /** 底层 GL 纹理 ID。 */
    public int getTextureId() {
        return delegate == null ? 0 : delegate.getTextureID();
    }

    /**
     * 纹理是否已就绪（CEF 至少上传过一帧）。
     *
     * <p>LB 用这个判断能不能取 {@link #getTextureSetup()}。</p>
     */
    public boolean isTextureReady() {
        return delegate != null && delegate.getTextureID() > 0;
    }

    /** 是否有内容。本体里「未绘制」等价于纹理 ID 为 0。 */
    public boolean isUnpainted() {
        return !isTextureReady();
    }

    /**
     * 像素排列是否为 BGRA。
     *
     * <p>CEF 的 OSR 输出就是 BGRA，恒 true。</p>
     */
    public boolean isBGRA() {
        return true;
    }

    /**
     * 纹理绑定信息。
     *
     * <p>本体走的是裸 GL 纹理 ID，而 {@code TextureSetup} 要的是
     * {@code GpuTextureView} + {@code GpuSampler}。26.x 的渲染管线里
     * 没有从裸 ID 反查这两个的公开途径，所以这里返回
     * {@link TextureSetup#noTexture()}（官方表示「无纹理」的合法值）。</p>
     *
     * <p>效果：LB 那侧拿到的是一张空纹理，不会崩，但画面是空白。
     * 要让 LB 真正显示出网页内容，需要在 Android 上把 CEF 的帧
     * 走 {@code GpuTexture} 上传 —— 那是接 WebView 后端时要补的部分。</p>
     *
     * <p>不返回 null 的原因见类注释：LB 用了 {@code !!}。</p>
     */
    public TextureSetup getTextureSetup() {
        return TextureSetup.noTexture();
    }
}
