/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef.handler;

import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;
import org.cef.callback.CefContextMenuParams;
import org.cef.callback.CefMenuModel;

/**
 * 右键菜单回调。
 *
 * <p>Android 侧不弹原生菜单，这三个方法目前不会被调用 —— 保留接口是为了
 * 让注册了 handler 的消费方能编译并运行。Cefrium 若后续暴露 context menu
 * 事件，接上即可，消费方无需改动。</p>
 */
public interface CefContextMenuHandler {

    /**
     * 菜单即将弹出。
     *
     * <p>消费方可往 {@code model} 里加条目。返回 {@code false} 表示
     * 自行处理、不弹默认菜单。</p>
     */
    default void onBeforeContextMenu(CefBrowser browser, CefFrame frame,
                                     CefContextMenuParams params, CefMenuModel model) {
    }

    /**
     * 某条目被点击。
     *
     * @return true 表示已处理，不再走默认行为
     */
    default boolean onContextMenuCommand(CefBrowser browser, CefFrame frame,
                                         CefContextMenuParams params,
                                         int commandId, int eventFlags) {
        return false;
    }

    /** 菜单关闭。 */
    default void onContextMenuDismissed(CefBrowser browser, CefFrame frame) {
    }
}
