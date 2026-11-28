/*
 * MCEF-Android (Forge 1.20.1)
 * Copyright (C) 2026 Rain_Clay and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * PROVENANCE: the API shape follows JCEF / Chromium Embedded Framework
 * (BSD-3-Clause). This file is an independent Android implementation and
 * contains no JCEF source code. Class, package and method names are kept
 * identical only to satisfy bytecode references from consumers such as
 * WebDisplays.
 */

package org.cef;

import com.mcefandroid.mcef.nativebridge.McefNative;

/**
 * CefApp —— JCEF 里的进程级入口，这里是 Android 版门面。
 *
 * <p><b>与 JCEF 的本质差别</b>：JCEF 里 {@code CefApp.getInstance()} 会加载 libcef
 * 并启动 C++ 侧消息循环；本实现里引擎在<b>启动器的 .cefhost 进程</b>中运行，
 * MC 侧只通过 {@code libmcef.so} 的 IPC 客户端通信。所以本类<b>不启动引擎</b>，
 * 只提供「引擎是否就绪」的门面。</p>
 *
 * <p>用法（与 WebDisplays 里一致）：</p>
 * <pre>
 * CefApp app = CefApp.getInstance(settings);   // 幂等
 * CefClient client = app.createClient();
 * </pre>
 *
 * <p>真正让桥连上需要在更早的地方调
 * {@code com.mcefandroid.mcef.MCEF.initialize(...)}（由 MCEF 的初始化路径完成）。</p>
 */
public class CefApp {

    private static volatile CefApp instance;

    private final CefSettings settings;

    private CefApp(CefSettings settings) {
        this.settings = settings == null ? new CefSettings() : settings;
    }

    /**
     * 取全局实例；首次调用时创建。
     *
     * <p>幂等：重复调用返回同一实例，忽略后续传入的 settings —— 与 JCEF 行为一致，
     * 避免运行期改全局配置带来的不确定状态。</p>
     */
    public static synchronized CefApp getInstance(CefSettings settings) {
        if (instance == null) {
            instance = new CefApp(settings);
        }
        return instance;
    }

    /** 取全局实例（必须先有过一次带参数的调用）。 */
    public static CefApp getInstance() {
        return getInstance(null);
    }

    /**
     * 引擎是否已就绪。
     *
     * <p>对应 {@code McefNative.isInitialized()}，即 IPC 桥是否已连上启动器的
     * CEF 宿主。返回 false 时创建浏览器会失败，所以调用方应在此判断。</p>
     */
    public boolean isInitialized() {
        try {
            return McefNative.isInitialized();
        } catch (Throwable t) {
            // so 没加载起来时 native 方法不可用，按未就绪处理。
            return false;
        }
    }

    /** 创建客户端（每个浏览器一个，内部持有若干 handler）。 */
    public CefClient createClient() {
        return new CefClient();
    }

    /** 当前设置。 */
    public CefSettings getSettings() {
        return settings;
    }

    /**
     * 注册自定义协议处理器。
     *
     * <p>WebDisplays 用它注册 {@code webdisplays://}：
     * {@code MCEF.getApp().getHandle().registerSchemeHandlerFactory("webdisplays", "", factory)}</p>
     *
     * <p><b>Android 上是 no-op</b>：Cefrium 的拦截层只能放行/拦截，不能注入自定义
     * 响应体。返回 true 表示「已记录」而非「已生效」—— 返回 false 会让消费方以为
     * 注册失败而提前 return，反而影响它后续的初始化逻辑。</p>
     */
    public boolean registerSchemeHandlerFactory(String schemeName, String domainName,
                                                org.cef.callback.CefSchemeHandlerFactory factory) {
        if (schemeName == null || schemeName.isEmpty()) return false;
        schemeHandlerFactories.put(schemeName, factory);
        return true;
    }

    /** 取消注册。 */
    public boolean unregisterSchemeHandlerFactory(String schemeName, String domainName) {
        return schemeHandlerFactories.remove(schemeName) != null;
    }

    /** 已注册的协议工厂（诊断用）。 */
    public java.util.Map<String, org.cef.callback.CefSchemeHandlerFactory> getSchemeHandlerFactories() {
        return schemeHandlerFactories;
    }

    private final java.util.Map<String, org.cef.callback.CefSchemeHandlerFactory> schemeHandlerFactories =
            new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * 释放全局资源。
     *
     * <p>只清掉单例引用，不调 {@code McefNative.shutdown()} —— 那会断开 IPC，
     * 让同进程里其它浏览器一起失效。</p>
     */
    public void dispose() {
        synchronized (CefApp.class) {
            instance = null;
        }
    }

    // ── CEF 消息循环 ──
    //
    // 上游 JCEF 这些是 native 方法，直接驱动进程内的 CEF 消息泵。
    // 我们的 CEF 跑在宿主进程（引擎插件）里，MC 侧没有消息循环可泵 ——
    // 宿主那边的 Cefrium 自己跑在 Android 的 Looper 上。
    //
    // 所以这里做成空操作。消费方（LiquidBounce 的 CefBrowserBackend.update）
    // 每帧调一次，只要不抛异常它就能正常工作 —— 帧是靠 IPC 主动推过来的，
    // 不需要 MC 侧拉。

    /** 泵一次 CEF 消息循环。Android 架构下由宿主进程自理，这里是空操作。 */
    public void N_DoMessageLoopWork() {
        // 故意留空，见上面的说明。
    }
}
