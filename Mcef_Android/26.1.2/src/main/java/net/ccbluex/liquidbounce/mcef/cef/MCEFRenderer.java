/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef.cef;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.gui.render.TextureSetup;

import java.nio.ByteBuffer;

/**
 * LB 侧的渲染器门面 —— 把本体的 CPU 帧喂进 26.x 的 GPU 渲染管线。
 *
 * <h3>为什么要这一层</h3>
 *
 * <p>本体 {@code com.mcefandroid.mcef.MCEFRenderer} 用的是老式裸 GL 纹理
 * （{@code glGenTextures} + {@code glTexImage2D}），而 26.x 换成了
 * {@code GpuDevice}/{@code GpuTexture} 抽象层。两者类型不通，必须转换。</p>
 *
 * <h3>数据通路</h3>
 *
 * <pre>
 * CEF (host 进程)  --IPC-->  byte[] BGRA 帧
 *       --> ByteBuffer
 *       --> CommandEncoder.writeToTexture(GpuTexture, ByteBuffer, RGBA, ...)
 *       --> GpuTexture
 *       --> GpuTextureView + GpuSampler
 *       --> TextureSetup   （交给 LB 画）
 * </pre>
 *
 * <h3>坑</h3>
 *
 * <ul>
 *   <li>LB 的 {@code CefBrowser.kt:169} 是 {@code textureSetup!!} ——
 *       任何时候都不能返回 null。</li>
 *   <li>CEF 给的是 BGRA，{@code TextureFormat.RGBA8} 要 RGBA，
 *       所以上传前要逐像素换序。</li>
 *   <li>{@code GpuTexture} 一旦创建就不能改尺寸 —— 画面尺寸变了要重建。</li>
 * </ul>
 */
public class MCEFRenderer {

    private static final org.slf4j.Logger LOG =
            org.slf4j.LoggerFactory.getLogger("MCEF-Renderer");

    /** 日志节流：每 N 帧打一次，避免刷屏。 */
    private static final int LOG_EVERY = 60;

    private int frameCounter;
    private boolean loggedFirstFrame;
    private boolean loggedThreadMismatch;

    private final com.mcefandroid.mcef.MCEFRenderer delegate;

    /** 所属浏览器，用来主动拉帧。setBrowserOwner 设置。 */
    private MCEFBrowser owner;

    public void setBrowserOwner(MCEFBrowser browser) {
        this.owner = browser;
    }

    // 26.x 的 GPU 资源。尺寸变化时整体重建。
    private GpuTexture texture;
    private GpuTextureView textureView;
    private GpuSampler sampler;
    private TextureSetup textureSetup;
    private int allocatedWidth;
    private int allocatedHeight;

    /** 复用同一个 ByteBuffer，避免每帧分配几 MB。 */
    private ByteBuffer uploadBuffer;

    public MCEFRenderer(com.mcefandroid.mcef.MCEFRenderer delegate) {
        this.delegate = delegate;
        if (delegate != null) {
            // 挂上帧监听：CEF 每来一帧就顺手传给 26.x 的 GPU 纹理。
            // 本体自己的裸 GL 上传照常跑，两条路互不影响。
            delegate.setFrameListener(this::uploadFrame);
        }
    }

    public com.mcefandroid.mcef.MCEFRenderer getDelegate() {
        return delegate;
    }

    /** 底层裸 GL 纹理 ID。仍保留，某些路径可能还需要。 */
    public int getTextureId() {
        return delegate == null ? 0 : delegate.getTextureID();
    }

    /** 纹理是否已就绪（CEF 至少上传过一帧）。 */
    public boolean isTextureReady() {
        return textureSetup != null;
    }

    /** 是否有内容。 */
    public boolean isUnpainted() {
        return !isTextureReady();
    }

    /** CEF 的 OSR 输出是 BGRA，恒 true。 */
    public boolean isBGRA() {
        return true;
    }

    /**
     * 纹理绑定信息。LB 拿它画画。
     *
     * <p>永远不返回 null —— LB 用了 {@code !!}。未就绪时返回
     * {@link TextureSetup#noTexture()}。</p>
     */
    public TextureSetup getTextureSetup() {
        // 主动拉一次帧。LB 从不调 tick()，这里是我们唯一的驱动点。
        if (owner != null) {
            owner.pumpIfNeededPublic();
        }
        if (textureSetup == null) {
            if (frameCounter <= 5) {
                LOG.warn("getTextureSetup 被调用但还没有纹理（frameCounter={}）", frameCounter);
            }
            return TextureSetup.noTexture();
        }
        return textureSetup;
    }

    /**
     * 把一帧 BGRA 像素上传到 GPU。
     *
     * <p>由 {@code MCEFBrowser.tick()} 每帧调用。尺寸变化时重建纹理。</p>
     *
     * @param bgra   BGRA 排列的像素，长度必须是 width*height*4
     * @param width  宽
     * @param height 高
     */
    public void uploadFrame(ByteBuffer bgra, int width, int height) {
        frameCounter++;
        if (bgra == null || width <= 0 || height <= 0) {
            if (frameCounter <= 3) {
                LOG.warn("uploadFrame 参数无效: buffer={} {}x{}", bgra, width, height);
            }
            return;
        }
        final int needed = width * height * 4;
        if (bgra.remaining() < needed) {
            return;
        }

        if (!loggedFirstFrame) {
            loggedFirstFrame = true;
            LOG.info("第一帧到达: {}x{} thread={} remaining={}",
                    width, height, Thread.currentThread().getName(), bgra.remaining());
        }

        // 尺寸变了要重建 —— GpuTexture 创建后尺寸不可改。
        if (texture == null || width != allocatedWidth || height != allocatedHeight) {
            recreate(width, height);
            LOG.info("GPU 纹理已创建: {}x{} ok={}", width, height, texture != null);
        }
        if (texture == null) {
            if (frameCounter <= 3) {
                LOG.warn("纹理创建失败，帧丢弃");
            }
            return;
        }

        // BGRA -> RGBA。
        //
        // 不能直接在调用方传进来的 buffer 上改（那是 CEF 的帧缓冲），
        // 所以拷到自己的复用 buffer 里再换序。
        if (uploadBuffer == null || uploadBuffer.capacity() < needed) {
            uploadBuffer = ByteBuffer.allocateDirect(needed);
        }
        uploadBuffer.clear();
        final ByteBuffer src = bgra.duplicate();
        src.position(0);
        src.limit(needed);
        for (int i = 0; i < needed; i += 4) {
            final byte b = src.get(i);
            final byte g = src.get(i + 1);
            final byte r = src.get(i + 2);
            final byte a = src.get(i + 3);
            uploadBuffer.put(i, r);
            uploadBuffer.put(i + 1, g);
            uploadBuffer.put(i + 2, b);
            uploadBuffer.put(i + 3, a);
        }
        uploadBuffer.position(0);

        try {
            final GpuDevice device = RenderSystem.getDevice();
            if (device == null) {
                return;
            }
            final CommandEncoder encoder = device.createCommandEncoder();
            // 参数顺序（从字节码的 iload 位置反推出来的，文档没写清）：
            //   (texture, buffer, format, mipLevel, ?, x, y, width, height)
            //
            // 第 5 个参数不用，但必须占位 —— 之前少传一个，导致
            // width 被当成 y、height 被当成 width，报
            //   "Dest texture (1280x720) is not large enough to write
            //    a rectangle of 720x0 at 0x1280"
            encoder.writeToTexture(
                    texture,
                    uploadBuffer,
                    NativeImage.Format.RGBA,
                    0,          // mipLevel
                    0,          // 未使用，占位
                    0, 0,       // x, y
                    width, height);
        } catch (Throwable t) {
            // 上传失败不该中断渲染循环，但必须记录下来 —— 之前静默吞掉，
            // 表现就是「画面全黑且日志里什么都没有」。
            if (frameCounter <= 3 || frameCounter % LOG_EVERY == 0) {
                LOG.error("writeToTexture 失败 (frame #{}, {}x{})", frameCounter, width, height, t);
            }
        }

        if (frameCounter == 1 || frameCounter % LOG_EVERY == 0) {
            LOG.info("帧 #{} 上传完成 {}x{} thread={}",
                    frameCounter, width, height, Thread.currentThread().getName());
        }
    }

    /** 按当前尺寸重建 GPU 资源。 */
    private void recreate(int width, int height) {
        closeGpuResources();
        try {
            final GpuDevice device = RenderSystem.getDevice();
            if (device == null) {
                return;
            }
            texture = device.createTexture(
                    "mcef-browser",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                    TextureFormat.RGBA8,
                    width, height,
                    1,   // depthOrLayers
                    1);  // mipLevels
            textureView = device.createTextureView(texture);
            sampler = device.createSampler(
                    AddressMode.CLAMP_TO_EDGE,
                    AddressMode.CLAMP_TO_EDGE,
                    FilterMode.LINEAR,
                    FilterMode.LINEAR,
                    1,                    // maxAnisotropy
                    java.util.OptionalDouble.empty());
            textureSetup = new TextureSetup(textureView, textureView, textureView,
                    sampler, sampler, sampler);
            allocatedWidth = width;
            allocatedHeight = height;
        } catch (Throwable ignored) {
            closeGpuResources();
        }
    }

    /** 释放 GPU 资源。 */
    public void close() {
        closeGpuResources();
    }

    private void closeGpuResources() {
        if (textureView != null) {
            try {
                textureView.close();
            } catch (Throwable ignored) {
            }
            textureView = null;
        }
        if (texture != null) {
            try {
                texture.close();
            } catch (Throwable ignored) {
            }
            texture = null;
        }
        sampler = null;
        textureSetup = null;
        allocatedWidth = 0;
        allocatedHeight = 0;
    }
}
