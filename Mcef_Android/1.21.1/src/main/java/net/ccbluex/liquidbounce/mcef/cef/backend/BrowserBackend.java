/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef.cef.backend;

import java.nio.ByteBuffer;
import java.util.function.Consumer;

/**
 * 浏览器后端的抽象。
 *
 * <p>LB 用它在 CEF 与 WebView 两种实现之间切换。Android 上
 * {@code MCEFPlatform.isAndroid()} 恒为 true，走的是 WebView 分支 ——
 * 但接口本身要存在，否则 LB 编译不过。</p>
 */
public interface BrowserBackend {

    void loadUrl(String url);

    void reload();

    void goBack();

    void goForward();

    void stopLoading();

    void evaluateJavaScript(String script);

    void close();

    void resize(int width, int height);

    void sendMouseEvent(int x, int y, int buttons);

    void sendMouseDrag(int x, int y);

    void sendMouseClick(int x, int y, int button, boolean pressed);

    void sendKeyPress(int keyCode, long scanCode, int modifiers);

    void sendKeyRelease(int keyCode, long scanCode, int modifiers);

    void sendKeyTyped(char character, int modifiers);

    void setFocus(boolean focused);

    void addOnPaintListener(Consumer<PaintInfo> listener);

    void removeOnPaintListener(Consumer<PaintInfo> listener);

    String getUrl();

    boolean isValid();

    int getWidth();

    int getHeight();

    boolean isPaintReady();

    /** 一帧画面。BGRA 排列，与 CEF 的 OSR 输出一致。 */
    class PaintInfo {
        public final int width;
        public final int height;
        public final ByteBuffer pixels;

        public PaintInfo(int width, int height, ByteBuffer pixels) {
            this.width = width;
            this.height = height;
            this.pixels = pixels;
        }
    }
}
