/*
 * MCEF for Android —— 上游 CinemaMod 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package com.cinemamod.mcef;

import com.mcefandroid.mcef.MCEFClient;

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
        setOuterWrapper(this);
    }

    public MCEFBrowser(MCEFClient client, String url, boolean transparent, boolean autoDSF) {
        super(client, url, transparent, autoDSF);
        setOuterWrapper(this);
    }

    public MCEFBrowser(MCEFClient client, String url, boolean transparent,
                       int width, int height, boolean autoDSF) {
        super(client, url, transparent, width, height, autoDSF);
        setOuterWrapper(this);
    }
}
