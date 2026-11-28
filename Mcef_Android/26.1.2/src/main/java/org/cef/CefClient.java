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

import org.cef.handler.CefContextMenuHandler;
import org.cef.handler.CefLifeSpanHandler;
import org.cef.handler.CefDisplayHandler;
import org.cef.handler.CefLoadHandler;
import org.cef.handler.CefMessageRouterHandlerAdapter;
import org.cef.handler.CefQueryCallbackHandler;
import org.cef.handler.CefResourceHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * CefClient —— 每个浏览器一个的 handler 容器。
 *
 * <p>JCEF 里 handler 挂在 client 上，创建 browser 时把 client 传进去。
 * 这里保持同样的用法，但<b>不在这里分发事件</b>：事件由 MCEFBrowser 内部
 * 从 Cefrium 的回调转进来后，遍历本 client 上注册的 handler 逐个通知。
 * 这样与 JCEF 的语义一致（一个 client 可以挂多个 handler）。</p>
 */
public class CefClient {

    private final List<CefLoadHandler> loadHandlers = new ArrayList<>();
    private final List<CefDisplayHandler> displayHandlers = new ArrayList<>();
    private final List<CefQueryCallbackHandler> queryHandlers = new ArrayList<>();
    private final List<CefResourceHandler> resourceHandlers = new ArrayList<>();
    private final List<CefContextMenuHandler> contextMenuHandlers = new ArrayList<>();
    private final List<CefLifeSpanHandler> lifeSpanHandlers = new ArrayList<>();

    /**
     * 添加浏览器生命周期回调。
     *
     * <p>LB 用它拿 {@code onAfterCreated} —— 那是「浏览器真正就绪」的信号，
     * 比 {@code loadURL} 返回更准确。</p>
     */
    public CefClient addLifeSpanHandler(CefLifeSpanHandler handler) {
        if (handler != null && !lifeSpanHandlers.contains(handler)) {
            lifeSpanHandlers.add(handler);
        }
        // 返回 this 支持链式调用 —— LB 的字节码按 (handler)CefClient 匹配。
        return this;
    }

    /** 移除生命周期回调。 */
    public boolean removeLifeSpanHandler(CefLifeSpanHandler handler) {
        return lifeSpanHandlers.remove(handler);
    }

    /** 已注册的生命周期回调。 */
    public List<CefLifeSpanHandler> getLifeSpanHandlers() {
        return lifeSpanHandlers;
    }

    /**
     * 添加右键菜单回调。
     *
     * <p>Android 侧不弹原生菜单，handler 会被保存但不会被调用 ——
     * 保留是为了让注册它的消费方（如 LiquidBounce 的 MCEF）能正常运行。</p>
     */
    public void addContextMenuHandler(CefContextMenuHandler handler) {
        if (handler != null && !contextMenuHandlers.contains(handler)) {
            contextMenuHandlers.add(handler);
        }
    }

    /** 移除右键菜单回调。 */
    public boolean removeContextMenuHandler(CefContextMenuHandler handler) {
        return contextMenuHandlers.remove(handler);
    }

    /** 取已注册的右键菜单回调（供将来接 Cefrium 的菜单事件）。 */
    public List<CefContextMenuHandler> getContextMenuHandlers() {
        return contextMenuHandlers;
    }

    /**
     * 派发「浏览器已创建」。由 MCEFBrowser 在首帧就绪时调用。
     *
     * <p>上游 JCEF 这个回调来自 native，我们这边是轮询模型，所以在
     * 合适的时机主动触发。LiquidBounce 的 {@code markInitialized} 就在
     * 这个回调里 —— 不触发它，LB 会一直卡在「Waiting for browser to be
     * initialized」直到 30 秒超时。</p>
     */
    public void dispatchAfterCreated(org.cef.browser.CefBrowser browser) {
        for (CefLifeSpanHandler h : new ArrayList<>(lifeSpanHandlers)) {
            try {
                h.onAfterCreated(browser);
            } catch (Throwable ignored) {
                // 单个 handler 出错不能影响其它 handler。
            }
        }
    }

    /**
     * 派发「页面加载完成」。由 MCEFBrowser 在首次拿到 URL 时调用。
     *
     * <p>LB 的 {@code updateStateForBrowser(Success)} 在这里，
     * 不触发它 {@code browser.state.isCompleted} 永远为 false。</p>
     */
    public void dispatchLoadEnd(org.cef.browser.CefBrowser browser,
                                org.cef.browser.CefFrame frame,
                                int httpStatusCode) {
        for (CefLoadHandler h : new ArrayList<>(loadHandlers)) {
            try {
                h.onLoadEnd(browser, frame, httpStatusCode);
            } catch (Throwable ignored) {
            }
        }
    }

    /** 派发「开始加载」。 */
    public void dispatchLoadStart(org.cef.browser.CefBrowser browser,
                                  org.cef.browser.CefFrame frame) {
        for (CefLoadHandler h : new ArrayList<>(loadHandlers)) {
            try {
                h.onLoadStart(browser, frame, org.cef.network.CefRequest.TransitionType.TT_EXPLICIT);
            } catch (Throwable ignored) {
            }
        }
    }

    /** 添加页面加载回调。 */
    public void addLoadHandler(CefLoadHandler handler) {
        if (handler != null && !loadHandlers.contains(handler)) {
            loadHandlers.add(handler);
        }
    }

    /** 移除页面加载回调。 */
    public boolean removeLoadHandler(CefLoadHandler handler) {
        return loadHandlers.remove(handler);
    }

    /** 添加显示回调（标题等）。 */
    public void addDisplayHandler(CefDisplayHandler handler) {
        if (handler != null && !displayHandlers.contains(handler)) {
            displayHandlers.add(handler);
        }
    }

    /** 移除显示回调。 */
    public boolean removeDisplayHandler(CefDisplayHandler handler) {
        return displayHandlers.remove(handler);
    }

    /**
     * 添加 JS 查询处理器。
     *
     * <p>注意这个重载收的是 {@link CefMessageRouterHandlerAdapter}（WebDisplays 传的就是它）；
     * 内部同样存成 {@link CefQueryCallbackHandler}，因为 Adapter 实现了那个接口。</p>
     */
    public void addMessageRouterHandler(CefMessageRouterHandlerAdapter handler) {
        if (handler != null && !queryHandlers.contains(handler)) {
            queryHandlers.add(handler);
        }
    }

    /**
     * 添加消息路由器（JCEF 的注册方式）。
     *
     * <p>WebDisplays 的实际调用：
     * {@code client.getHandle().addMessageRouter(CefMessageRouter.create(WDRouter.INSTANCE))}。
     * 这里把路由器里的处理器取出来放进本 client 的查询列表 —— 桥接层只认列表。</p>
     */
    public void addMessageRouter(org.cef.browser.CefMessageRouter router) {
        if (router == null) return;
        CefQueryCallbackHandler h = router.getHandler();
        if (h != null && !queryHandlers.contains(h)) {
            queryHandlers.add(h);
        }
    }

    /** 移除消息路由器。 */
    public void removeMessageRouter(org.cef.browser.CefMessageRouter router) {
        if (router == null) return;
        CefQueryCallbackHandler h = router.getHandler();
        if (h != null) {
            queryHandlers.remove(h);
        }
    }

    /** 添加 JS 查询处理器（直接实现接口的写法）。 */
    public void addQueryHandler(CefQueryCallbackHandler handler) {
        if (handler != null && !queryHandlers.contains(handler)) {
            queryHandlers.add(handler);
        }
    }

    /** 移除 JS 查询处理器。 */
    public boolean removeMessageRouterHandler(CefQueryCallbackHandler handler) {
        return queryHandlers.remove(handler);
    }

    /** 添加资源拦截处理器。 */
    public void addResourceHandler(CefResourceHandler handler) {
        if (handler != null && !resourceHandlers.contains(handler)) {
            resourceHandlers.add(handler);
        }
    }

    /** 取已注册的加载回调（只读视图，供桥接层遍历）。 */
    public List<CefLoadHandler> getLoadHandlers() {
        return loadHandlers;
    }

    /** 取已注册的显示回调。 */
    public List<CefDisplayHandler> getDisplayHandlers() {
        return displayHandlers;
    }

    /** 取已注册的查询处理器。 */
    public List<CefQueryCallbackHandler> getQueryHandlers() {
        return queryHandlers;
    }

    /** 取已注册的资源处理器。 */
    public List<CefResourceHandler> getResourceHandlers() {
        return resourceHandlers;
    }
}
