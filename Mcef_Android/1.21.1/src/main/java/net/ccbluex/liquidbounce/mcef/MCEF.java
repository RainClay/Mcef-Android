/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef;

import com.mcefandroid.mcef.MCEFApp;
import com.mcefandroid.mcef.MCEFClient;
import net.ccbluex.liquidbounce.mcef.cef.MCEFBrowser;
import net.ccbluex.liquidbounce.mcef.cef.MCEFBrowserSettings;
import net.ccbluex.liquidbounce.mcef.cef.MCEFBrowserAndroid;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * LB 的 MCEF 入口，单例。
 *
 * <p>LB 用 {@code MCEF.INSTANCE} 访问（Kotlin 对 Java 静态单例的写法），
 * 所以这里必须是实例方法而非静态方法 —— 与上游一致。</p>
 *
 * <p>本类把调用转给 {@code com.mcefandroid.mcef.MCEF}，
 * 同时维护 LB 需要的 {@link Settings} 对象（它有自己的字段，
 * 与我们的 {@code HostSettings} 不是一回事）。</p>
 */
public final class MCEF {

    /** Kotlin 侧 {@code MCEF.INSTANCE} 取的就是这个字段。 */
    public static final MCEF INSTANCE = new MCEF();

    private final Settings settings = new Settings();
    private volatile boolean initialized;
    private final List<MCEFBrowser> browsers = new ArrayList<>();

    private MCEF() {
    }

    /**
     * 初始化。
     *
     * <p>不需要参数：路径与端点由宿主进程决定（见 {@code MCEF.initialize()}），
     * LB 传的那些目录在 Android 上无意义 —— CEF 跑在另一个进程里。</p>
     */
    public void initialize() {
        if (initialized) {
            return;
        }
        com.mcefandroid.mcef.MCEF.initialize();
        initialized = com.mcefandroid.mcef.MCEF.isInitialized();
    }

    public boolean isInitialized() {
        return initialized && com.mcefandroid.mcef.MCEF.isInitialized();
    }

    public void shutdown() {
        com.mcefandroid.mcef.MCEF.shutdown();
        initialized = false;
    }

    public Settings getSettings() {
        return settings;
    }

    public MCEFApp getApp() {
        return com.mcefandroid.mcef.MCEF.getApp();
    }

    public MCEFClient getClient() {
        return com.mcefandroid.mcef.MCEF.getClient();
    }

    /**
     * 创建一个浏览器。
     *
     * <p>注意返回类型是 LB 的 {@code cef.MCEFBrowser}（包装类），
     * 不是本体那个 —— 两者的 API 不同，包装类做了转换。</p>
     */
    public MCEFBrowser createBrowser(String url, boolean transparent,
                                     int width, int height,
                                     MCEFBrowserSettings browserSettings) {
        initialize();
        final MCEFBrowser b = new MCEFBrowser(
                com.mcefandroid.mcef.MCEF.getClient(), url, transparent, browserSettings);
        b.resize(width, height);
        browsers.add(b);
        return b;
    }

    /**
     * 创建 WebView 后端浏览器。
     *
     * <p>Android 上 LB 走这条（{@code MCEFPlatform.isAndroid()} 为 true），
     * 实际渲染由 ZL2 的 WebView 桥接完成。这里的实现与
     * {@link #createBrowser} 相同 —— 真正的 WebView 桥在宿主侧。</p>
     */
    public MCEFBrowserAndroid createAndroidBrowser(String url, boolean transparent,
                                                   int width, int height,
                                                   MCEFBrowserSettings browserSettings) {
        initialize();
        final MCEFBrowserAndroid b = new MCEFBrowserAndroid(
                com.mcefandroid.mcef.MCEF.getClient(), url, transparent, browserSettings);
        b.resize(width, height);
        return b;
    }

    /**
     * 创建资源管理器。
     *
     * <p>LB 用 {@code resourceManager.isSystemCompatible} 判断环境是否可用。
     * Android 上 CEF 在宿主进程里跑，这里恒为兼容。</p>
     */
    public ResourceManager newResourceManager() {
        return new ResourceManager();
    }

    /** LB 的 {@code settings} 对象。字段名要与 LB 源码对应。 */
    public static class Settings {
        /** 自定义 User-Agent。 */
        public String userAgent;
        /** 缓存目录。Android 上由宿主进程管理，这里仅记录。 */
        public File cacheDirectory;
        /** CEF 库所在目录。Android 上无意义。 */
        public File librariesDirectory;
        /** 帧率上限。 */
        public int currentFps = 30;
        /** OkHttp 客户端，由 LB 的 HttpClient 注入。 */
        public Object okHttpClient;

        private final List<String> cefSwitches = new ArrayList<>();

        public void appendCefSwitches(String... switches) {
            for (String s : switches) {
                if (s != null && !cefSwitches.contains(s)) {
                    cefSwitches.add(s);
                }
            }
        }

        public List<String> getCefSwitches() {
            return cefSwitches;
        }
    }

    /** 环境兼容性探测结果。 */
    public static class ResourceManager {
        /** Android 上恒为 true —— 引擎插件的存在就是保证。 */
        public boolean isSystemCompatible() {
            return true;
        }

        /** 释放。无实际资源，保留供调用。 */
        public void close() {
        }
    }
}
