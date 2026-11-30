/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef;

import net.ccbluex.liquidbounce.mcef.cef.MCEFApp;
import net.ccbluex.liquidbounce.mcef.cef.MCEFBrowser;
import net.ccbluex.liquidbounce.mcef.cef.MCEFClient;
import net.ccbluex.liquidbounce.mcef.cef.MCEFBrowserAndroid;
import net.ccbluex.liquidbounce.mcef.cef.MCEFBrowserSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * LB 的 MCEF 入口，单例。
 *
 * <p><b>所有签名逐字对齐官方 MCEF 3.3.1</b> —— LB 是按那份 jar 编译的，
 * 差一个返回类型就是运行期 {@code NoSuchMethodError}。第一次实跑时
 * {@code getSettings()} 返回内部类而不是顶层 {@link MCEFSettings}，直接挂。</p>
 *
 * <p>实现全部转给 {@code com.mcefandroid.mcef}，这一层只做类型转换与
 * LB 侧的字段管理。</p>
 */
public final class MCEF {

    public static final MCEF INSTANCE = new MCEF();

    /** 与官方同名同类型，LB 会读它。 */
    public final Logger LOGGER = LoggerFactory.getLogger("MCEF");

    private final MCEFSettings settings = new MCEFSettings();
    private final List<MCEFBrowser> browsers = new ArrayList<>();
    private volatile MCEFDownloadManager resourceManager;
    private volatile boolean initialized;
    private volatile MCEFApp lbApp;
    private volatile MCEFClient lbClient;

    private MCEF() {
    }

    public Logger getLogger() {
        return LOGGER;
    }

    public MCEFSettings getSettings() {
        return settings;
    }

    /**
     * 创建资源管理器。
     *
     * <p>官方签名是 {@code throws IOException} —— 它会去探测/下载 JCEF。
     * Android 上没有这一步，但异常声明要保留，否则 LB 的调用点编译不过。</p>
     */
    public MCEFDownloadManager newResourceManager() throws IOException {
        if (resourceManager == null) {
            resourceManager = new MCEFDownloadManager(settings);
        }
        return resourceManager;
    }

    /** 已创建的资源管理器；未创建时为 null（与官方一致）。 */
    public MCEFDownloadManager getResourceManager() {
        return resourceManager;
    }

    /**
     * 初始化。
     *
     * <p>不需要参数：端点与路径由宿主进程决定。LB 传的那些目录在
     * Android 上无意义 —— CEF 跑在另一个进程里。</p>
     */
    public boolean initialize() {
        if (initialized) {
            return true;
        }
        try {
            initialized = com.mcefandroid.mcef.MCEF.initialize();
        } catch (Throwable t) {
            LOGGER.warn("MCEF bridge initialize failed", t);
            initialized = false;
        }
        return initialized;
    }

    public boolean isInitialized() {
        return initialized && com.mcefandroid.mcef.MCEF.isInitialized();
    }

    public void shutdown() {
        com.mcefandroid.mcef.MCEF.shutdown();
        initialized = false;
    }

    /** 返回 LB 侧的包装类型（LB 的字节码要求 cef/MCEFApp）。 */
    public MCEFApp getApp() {
        if (lbApp == null) {
            final com.mcefandroid.mcef.MCEFApp a = com.mcefandroid.mcef.MCEF.getApp();
            if (a != null) {
                lbApp = new MCEFApp(a.getHandle());
            }
        }
        return lbApp;
    }

    /** 返回 LB 侧的包装类型（LB 的字节码要求 cef/MCEFClient）。 */
    public MCEFClient getClient() {
        if (lbClient == null) {
            final com.mcefandroid.mcef.MCEFClient c = com.mcefandroid.mcef.MCEF.getClient();
            if (c != null) {
                lbClient = new MCEFClient(c.getHandle());
            }
        }
        return lbClient;
    }

    /** 三参数重载（官方也有）。默认尺寸取 1280x720。 */
    public MCEFBrowser createBrowser(String url, boolean transparent,
                                     MCEFBrowserSettings browserSettings) {
        return createBrowser(url, transparent, 1280, 720, browserSettings);
    }

    /**
     * 创建浏览器。
     *
     * <p>返回的是 LB 的包装类，不是本体类型 —— 两者 API 不同。</p>
     */
    public MCEFBrowser createBrowser(String url, boolean transparent, int width, int height,
                                     MCEFBrowserSettings browserSettings) {
        initialize();
        // 尺寸必须在构造时传进去 —— create 命令这一刻就发给宿主了，
        // 事后再 resize 宿主可能不理会（画质档会强制覆盖）。
        final MCEFBrowser b = new MCEFBrowser(
                com.mcefandroid.mcef.MCEF.getClient(), url, transparent,
                width, height, browserSettings);
        browsers.add(b);
        return b;
    }

    /**
     * 创建 Android 专用浏览器。
     *
     * <p>LB 在 Android 上走 WebView 后端时用这个。注意官方这个重载
     * <b>没有</b> browserSettings 参数。</p>
     */
    public MCEFBrowserAndroid createAndroidBrowser(String url, boolean transparent,
                                                   int width, int height) {
        initialize();
        final MCEFBrowserAndroid b = new MCEFBrowserAndroid(
                com.mcefandroid.mcef.MCEF.getClient(), url, transparent,
                new MCEFBrowserSettings(settings != null ? 30 : 30, false));
        b.resize(width, height);
        return b;
    }

    /** 当前 JCEF 的 git commit。Android 上无意义，返回 null（与官方「无」一致）。 */
    public String getJavaCefCommit() throws IOException {
        return null;
    }
}
