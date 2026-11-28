/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef;

import java.io.File;
import java.io.IOException;

/**
 * CEF 资源管理器。
 *
 * <p>官方实现的职责是「探测本机有没有 JCEF，没有就下载解压」。
 * Android 上这件事由引擎插件负责 —— {@code libcef.so} 与 {@code libmcef.so}
 * 都在 APK 里，随插件一起安装。所以这里：</p>
 *
 * <ul>
 *   <li>{@link #isSystemCompatible()} 恒 true —— 引擎插件在就说明可用；</li>
 *   <li>{@link #requiresDownload()} 恒 false —— 没有要下东西；</li>
 *   <li>{@link #downloadJcef()} 空操作 —— LB 看到 false 就不会调它，</li>
 * </ul>
 *
 * <p>签名逐字对齐官方，否则 LB 那侧是 {@code NoSuchMethodError}。</p>
 */
public class MCEFDownloadManager {

    public int hostCounter = 0;

    private volatile net.ccbluex.liquidbounce.mcef.listeners.MCEFProgressListener progressListener;

    private final MCEFSettings settings;

    public MCEFDownloadManager(MCEFSettings settings) {
        this.settings = settings;
    }

    /** 平台目录。Android 上是应用私有目录下的 cef 文件夹。 */
    public File getPlatformDirectory() {
        return settings != null ? settings.getCacheDirectory() : null;
    }

    /** 当前 CEF 提交目录。Android 上不存在独立提交，返回平台目录。 */
    public File getCommitDirectory() {
        return getPlatformDirectory();
    }

    /**
     * 本机是否能跑 CEF。
     *
     * <p>恒 true —— 能加载到这个 mod 就说明引擎已经装好。</p>
     */
    public boolean isSystemCompatible() {
        return true;
    }

    /** 是否需要下载。Android 上永远不需要。 */
    public boolean requiresDownload() throws IOException {
        return false;
    }

    /** 下载 JCEF。Android 上无意义，保留供调用。 */
    public void downloadJcef() throws IOException {
        // 引擎在 APK 里，没有可下载的东西。
    }

    /**
     * 注册下载进度回调。
     *
     * <p>LB 在 {@code CefBrowserBackend} 里注册它，把下载进度转到自己的
     * Task 系统。Android 上没有下载步骤，所以这个监听器<b>不会被触发</b>
     * —— 保留是为了让 LB 的调用点能通过。</p>
     */
    public void registerProgressListener(
            net.ccbluex.liquidbounce.mcef.listeners.MCEFProgressListener listener) {
        this.progressListener = listener;
    }

    /** 当前注册的进度回调。 */
    public net.ccbluex.liquidbounce.mcef.listeners.MCEFProgressListener getProgressListener() {
        return progressListener;
    }

    /** 可用主机列表。官方用于分布式下载，这里返回空数组。 */
    public String[] getHosts() {
        return new String[0];
    }
}
