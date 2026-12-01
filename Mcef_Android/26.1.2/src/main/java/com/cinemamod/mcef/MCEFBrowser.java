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
 * 我们的实现上。大部分方法靠继承就够，本类只补<b>签名跨包不一致</b>的几处 ——
 * 那些方法的参数或返回值是本包的类，父类给的是 {@code com.mcefandroid} 的，
 * 描述符对不上，消费方调就是 {@code NoSuchMethodError}。</p>
 *
 * <p>类型很重要：WebDisplays 用 {@code instanceof MCEFBrowser} 判断，
 * 所以本体创建实例时必须返回本类型 —— 见 {@link MCEF} 静态块注册的
 * {@code BrowserFactory}。</p>
 */
public class MCEFBrowser extends com.mcefandroid.mcef.MCEFBrowser {

    // ── 构造器 ──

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

    // ── 签名跨包不一致、必须显式声明的方法 ──

    /**
     * 光标变化监听。
     *
     * <p>WebDisplays 的 {@code ScreenData.createBrowser} 调的是
     * {@code setCursorChangeListener(com.cinemamod.mcef.listeners.MCEFCursorChangeListener)}。
     * 父类那个接收 {@code com.mcefandroid.mcef.listeners.MCEFCursorChangeListener}，
     * 描述符不同。</p>
     *
     * <p>本包的监听器接口本身继承本体接口（见 {@code listeners/}），
     * 所以直接传下去即可，不需要适配器。</p>
     */
    public void setCursorChangeListener(MCEFCursorChangeListener listener) {
        super.setCursorChangeListener(
                (com.mcefandroid.mcef.listeners.MCEFCursorChangeListener) listener);
    }

    /** 取回本包类型。父类返回本体类型，本包接口是它的子类型，强转安全。 */
    public MCEFCursorChangeListener getCursorChangeListener() {
        return (MCEFCursorChangeListener) super.getCursorChangeListener();
    }

    /**
     * 返回本包的渲染器类型。
     *
     * <p>WebDisplays 调的是
     * {@code getRenderer()Lcom/cinemamod/mcef/MCEFRenderer;}，父类返回本体类型。
     * 这里协变覆盖 —— 返回值是父类返回值的子类型，Java 允许，
     * 字节码会额外生成一个 bridge 方法兼顾两条调用路径。</p>
     *
     * <p>前提是实例本身就得是子类，靠 {@code MCEF} 静态块注册的
     * {@code RendererFactory} 保证。</p>
     */
    @Override
    public MCEFRenderer getRenderer() {
        final com.mcefandroid.mcef.MCEFRenderer r = super.getRenderer();
        if (r instanceof MCEFRenderer) {
            return (MCEFRenderer) r;
        }
        // 不可达：构造浏览器时工厂就造好了子类。留这条是为了把原因说清楚 ——
        // 直接抛 ClassCastException 只会让人以为是类型写错了。
        throw new IllegalStateException(
                "MCEF 渲染器类型不对：期望 " + MCEFRenderer.class.getName()
                        + "，实际 " + (r == null ? "null" : r.getClass().getName())
                        + "。RendererFactory 未生效，请连同日志反馈。");
    }
}
