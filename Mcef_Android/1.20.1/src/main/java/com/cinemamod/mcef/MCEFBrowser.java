/*
 * MCEF for Android —— 上游 CinemaMod 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package com.cinemamod.mcef;

import com.cinemamod.mcef.listeners.MCEFCursorChangeListener;


/**
 * {@code com.mcefandroid.mcef.MCEFBrowser} 的包名适配。
 *
 * <p>WebDisplays 等消费方按上游 CinemaMod 的包名编译，这里让它零改动跑在
 * 我们的实现上。本体继承 {@code CefBrowserOsr}，这个类再继承本体 ——
 * 所有方法（含将来新增的）自动可用，不必逐个转发。</p>
 *
 * <p><b>类型很重要</b>：WebDisplays 用 {@code instanceof MCEFBrowser} 判断，
 * 所以本体创建实例时必须返回本类型 —— 见 {@link MCEF} 静态块里注册的工厂。</p>
 */
public class MCEFBrowser extends com.mcefandroid.mcef.MCEFBrowser {

    public MCEFBrowser(MCEFClient client, String url, boolean transparent) {
        super(client, url, transparent);
    }

    public MCEFBrowser(MCEFClient client, String url, boolean transparent, boolean autoDSF) {
        super(client, url, transparent, autoDSF);
    }

    public MCEFBrowser(MCEFClient client, String url, boolean transparent,
                       int width, int height, boolean autoDSF) {
        super(client, url, transparent, width, height, autoDSF);
    }

    // ── 需要显式声明的方法 ──
    //
    // 大部分方法靠继承就够了，但这两类不行：
    //
    // 1) 参数/返回类型是**本包**的类（MCEFCursorChangeListener、
    //    MCEFRenderer）。父类方法签名用的是 com.mcefandroid 那套，
    //    描述符对不上，消费方按自己的包名调用就是 NoSuchMethodError。
    //
    // 2) 返回本包类型的（getRenderer）。同上。

    /**
     * 光标变化监听。
     *
     * <p>WebDisplays 的 {@code ScreenData.createBrowser} 调的是
     * {@code setCursorChangeListener(com.cinemamod.mcef.listeners.MCEFCursorChangeListener)}。
     * 父类那个接收 {@code com.mcefandroid.mcef.listeners.MCEFCursorChangeListener}，
     * 描述符不同，必须在这里接一次。</p>
     *
     * <p>本包的接口本身继承本体接口（见 {@code listeners/MCEFCursorChangeListener}），
     * 所以直接传下去就行，不需要适配器。</p>
     */
    public void setCursorChangeListener(MCEFCursorChangeListener listener) {
        super.setCursorChangeListener(
                (com.mcefandroid.mcef.listeners.MCEFCursorChangeListener) listener);
    }

    /**
     * 返回本包的渲染器类型。
     *
     * <p>WebDisplays 调的是
     * {@code getRenderer()Lcom/cinemamod/mcef/MCEFRenderer;}，
     * 父类返回本体类型，描述符不同。这里协变覆盖 —— 返回值是父类返回值的
     * 子类型，Java 允许，而且字节码会生成 bridge 方法兼顾两条路径。</p>
     *
     * <p>前提是实例本身就得是子类，靠 {@code MCEF} 静态块里注册的
     * {@code RendererFactory} 保证。</p>
     */
    @Override
    public MCEFRenderer getRenderer() {
        return (MCEFRenderer) super.getRenderer();
    }

    /** 取回本包类型。父类返回的是本体类型，本包接口是它的子类型，强转安全。 */
    public MCEFCursorChangeListener getCursorChangeListener() {
        return (MCEFCursorChangeListener) super.getCursorChangeListener();
    }
}
