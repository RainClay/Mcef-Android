/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * LB 的 MCEF 设置对象。
 *
 * <p>字段与方法签名逐字对齐官方 MCEF 3.3.1 —— LB 是按那份 jar 编译的，
 * 签名不一致就是运行期 {@code NoSuchMethodError}（第一次实跑就是这么挂的：
 * {@code MCEF.getSettings()} 返回的是内部类而不是这个顶层类）。</p>
 *
 * <p>Android 上大部分字段只是记录，不生效：CEF 跑在宿主进程里，
 * 缓存目录、库目录、CEF switches 都由那边决定。</p>
 */
public class MCEFSettings {

    private List<String> hosts = new ArrayList<>();
    private String userAgent;
    private List<String> cefSwitches = new ArrayList<>();
    private File cacheDirectory;
    private File librariesDirectory;
    private MultiPartDownloadConfig multiPartDownloadConfig;
    /** 用 Object 而不是 OkHttpClient：本模块对 okhttp 是 compileOnly。 */
    private Object okHttpClient;

    public List<String> getHosts() {
        return hosts;
    }

    public void setHosts(List<String> hosts) {
        this.hosts = hosts == null ? new ArrayList<>() : hosts;
    }

    public void appendHosts(String... hosts) {
        for (String h : hosts) {
            if (h != null && !this.hosts.contains(h)) {
                this.hosts.add(h);
            }
        }
    }

    public void removeHosts(String... hosts) {
        for (String h : hosts) {
            this.hosts.remove(h);
        }
    }

    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }

    public List<String> getCefSwitches() {
        return cefSwitches;
    }

    public void appendCefSwitches(String... switches) {
        for (String s : switches) {
            if (s != null && !cefSwitches.contains(s)) {
                cefSwitches.add(s);
            }
        }
    }

    public void removeCefSwitches(String... switches) {
        for (String s : switches) {
            cefSwitches.remove(s);
        }
    }

    public void setCefSwitches(List<String> cefSwitches) {
        this.cefSwitches = cefSwitches == null ? new ArrayList<>() : cefSwitches;
    }

    public File getCacheDirectory() {
        return cacheDirectory;
    }

    public void setCacheDirectory(File cacheDirectory) {
        this.cacheDirectory = cacheDirectory;
    }

    public File getLibrariesDirectory() {
        return librariesDirectory;
    }

    public void setLibrariesDirectory(File librariesDirectory) {
        this.librariesDirectory = librariesDirectory;
    }

    public MultiPartDownloadConfig getMultiPartDownloadConfig() {
        return multiPartDownloadConfig;
    }

    public void setMultiPartDownloadConfig(MultiPartDownloadConfig config) {
        this.multiPartDownloadConfig = config;
    }

    public Object getOkHttpClient() {
        return okHttpClient;
    }

    public void setOkHttpClient(Object okHttpClient) {
        this.okHttpClient = okHttpClient;
    }
}
