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
        final com.mcefandroid.mcef.MCEFRenderer r = super.getRenderer();
        if (r instanceof MCEFRenderer) {
            return (MCEFRenderer) r;
        }
        // 理论不可达：本类构造器会先确保工厂注册（见构造器里的
        // ensureRendererFactory()）。留这条分支只为把错误说清楚，
        // 而不是抛一个看不出所以然的 ClassCastException。
        throw new IllegalStateException(
                "MCEF 渲染器类型不对：期望 " + MCEFRenderer.class.getName()
                        + "，实际 " + r.getClass().getName()
                        + "。这是 RendererFactory 未生效的迹象 —— "
                        + "请把这条信息连同日志一起反馈。");
    }

    /** 取回本包类型。父类返回的是本体类型，本包接口是它的子类型，强转安全。 */
    public MCEFCursorChangeListener getCursorChangeListener() {
        return (MCEFCursorChangeListener) super.getCursorChangeListener();
    }
}
