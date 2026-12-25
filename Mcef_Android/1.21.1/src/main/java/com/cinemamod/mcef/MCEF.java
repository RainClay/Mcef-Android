/*
 * MCEF for Android —— 上游 CinemaMod 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package com.cinemamod.mcef;

import com.cinemamod.mcef.listeners.MCEFInitListener;
import com.mcefandroid.mcef.MCEFApp;
import org.cef.CefSettings;

/**
 * {@code com.mcefandroid.mcef.MCEF} 的包名适配。
 *
 * <p>全部是静态转发，没有逻辑。真实实现在本体里，所以两边行为必然一致。</p>
 *
 * <p><b>维护约定</b>：本体新增公开方法时这里跟着加。忘了加的表现是
 * 消费方 {@code NoSuchMethodError}。</p>
 */
public final class MCEF {

    static {
        // 让本体创建浏览器时返回**本包**的 MCEFBrowser。
        //
        // 为什么必须这么做：WebDisplays 用 instanceof 判断浏览器类型
        // （ScreenBlockEntity 里 `scr.browser instanceof MCEFBrowser`），
        // 如果本体返回的是 com.mcefandroid.mcef.MCEFBrowser，
        // 那个判断会失败，WD 就认为屏幕上没有浏览器 —— 表现为点了没反应。
        com.mcefandroid.mcef.MCEF.setBrowserFactory((u, t) -> new MCEFBrowser(getClient(), u, t));

        // 同理，client 也要返回**本包**的子类。
        //
        // WebDisplays 的 WDBrowser.createBrowser 里是：
        //   com.cinemamod.mcef.MCEF.getClient()
        // 而 getClient() 的返回类型是我们这个子类。若本体返回父类实例，
        // 方法体在链接期才会失败 —— 报 NoSuchMethodError 而不是 ClassCastException，
        // 很容易误判成方法签名不对。
        com.mcefandroid.mcef.MCEF.setClientFactory(c -> new MCEFClient(c));

        // 渲染器也要造本包的子类，否则 getRenderer() 的描述符对不上
        // （WD 要 com/cinemamod/mcef/MCEFRenderer，父类给的是 com/mcefandroid 的）。
        com.mcefandroid.mcef.MCEFBrowser.setRendererFactory(MCEFRenderer::new);
    }

    private MCEF() {
    }

    public static final String DEFAULT_IPC_ENDPOINT = com.mcefandroid.mcef.MCEF.DEFAULT_IPC_ENDPOINT;

    public static boolean initialize(String endpoint) {
        return com.mcefandroid.mcef.MCEF.initialize(endpoint);
    }

    public static boolean initialize() {
        return com.mcefandroid.mcef.MCEF.initialize();
    }

    public static void ensureInitialized() {
        com.mcefandroid.mcef.MCEF.ensureInitialized();
    }

    public static boolean isInitialized() {
        return com.mcefandroid.mcef.MCEF.isInitialized();
    }

    public static String getIpcEndpoint() {
        return com.mcefandroid.mcef.MCEF.getIpcEndpoint();
    }

    public static MCEFClient getClient() {
        // 工厂已注册（见静态块），本体一定返回本包实例；强转是给编译器看的。
        return (MCEFClient) com.mcefandroid.mcef.MCEF.getClient();
    }

    public static MCEFBrowser createBrowser(String url, boolean transparent) {
        // 本体已通过 setBrowserFactory 把实例类型换成本包的 MCEFBrowser，
        // 所以这里直接返回即可。
        return (MCEFBrowser) com.mcefandroid.mcef.MCEF.createBrowser(url, transparent);
    }

    public static MCEFBrowser createBrowser(String url, boolean transparent, int width, int height) {
        // 带尺寸的重载不走工厂（本体的注释里写明了），这里自己构造。
        com.mcefandroid.mcef.MCEF.ensureInitialized();
        return new MCEFBrowser(getClient(), url, transparent, width, height, true);
    }

    public static CefSettings getSettings() {
        return com.mcefandroid.mcef.MCEF.getSettings();
    }

    public static MCEFApp getApp() {
        return com.mcefandroid.mcef.MCEF.getApp();
    }

    public static void scheduleForInit(MCEFInitListener listener) {
        com.mcefandroid.mcef.MCEF.scheduleForInit(listener);
    }

    public static void shutdown() {
        com.mcefandroid.mcef.MCEF.shutdown();
    }
}
