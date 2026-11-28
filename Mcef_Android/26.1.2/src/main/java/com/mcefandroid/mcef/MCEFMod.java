/*
 * MCEF for Android —— Fabric / MC 26.1.2 入口
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package com.mcefandroid.mcef;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fabric 的 mod 入口。
 *
 * <p>这个类只做两件事，都在 {@link #onInitializeClient()} 里：</p>
 * <ol>
 *   <li>注册帧开始的回调 —— {@link MCEFRenderer#beginMinecraftFrame()} 必须在
 *       每帧最开头执行，否则纹理上传会撞进 MC 自己的 GL 状态里；</li>
 *   <li>初始化 IPC 桥。要在 mod 加载阶段完成，原因是 WebDisplays 一类
 *       消费方会在自己的 {@code init} 里挂延迟初始化回调 —— 如果桥没就绪，
 *       那些回调永远不触发，它们的渲染器字段保持 null。</li>
 * </ol>
 *
 * <p>与 1.20.1 版的对应关系：{@code TickEvent.RenderTickEvent.START} 在 26.x
 * 没有直接等价物，用 HUD 元素的 {@code extractRenderState} 代替 ——
 * 它同样在每帧、主渲染线程上跑，且晚于方块与实体绘制。</p>
 *
 * <p>注意 {@code HudRenderCallback} 在 26.1.2 已从 Fabric API 移除，
 * 只剩 {@code HudElementRegistry} 这条新路。</p>
 */
public class MCEFMod implements ModInitializer, ClientModInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger("MCEF");

    /** HUD 元素标识。用本 mod 的命名空间，避免和别的 mod 撞。 */
    private static final Identifier MCEF_FRAME_HOOK =
            Identifier.fromNamespaceAndPath("mcef", "frame_hook");

    @Override
    public void onInitialize() {
        LOGGER.info("MCEF (Android/Cefrium) initializing for Fabric");
    }

    @Override
    public void onInitializeClient() {
        // 每帧递增帧序号 —— MCEFRenderer 用它判断是否该上传纹理。
        //
        // 挂到 HUD 链的最前面：越早执行，纹理上传越早，
        // MobileGlues 的 GL 状态此时最干净。
        HudElementRegistry.addFirst(MCEF_FRAME_HOOK, (graphics, deltaTracker) -> {
            MCEFRenderer.beginMinecraftFrame();
        });

        // 桥要在 mod 加载时就初始化。
        //
        // 踩过的坑：原来只在第一次 createBrowser 前初始化，结果 WebDisplays
        // 在 SharedProxy.init 里挂的 scheduleForInit 回调一直排队不触发，
        // 它的 onCefInit 不执行、laserPointerRenderer 恒为 null，
        // 手持激光笔直接 NPE（ClientProxy.java:704）。
        try {
            final boolean ok = MCEF.initialize();
            LOGGER.info("MCEF bridge initialize at mod load -> {}", ok);
        } catch (Throwable t) {
            LOGGER.warn("MCEF bridge initialize failed, will retry on first browser", t);
        }
    }
}
