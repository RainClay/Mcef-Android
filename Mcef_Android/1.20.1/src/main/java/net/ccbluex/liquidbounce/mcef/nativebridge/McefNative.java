/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef.nativebridge;

/**
 * {@code com.mcefandroid.mcef.nativebridge.McefNative} 的包名适配。
 *
 * <p>LiquidBounce 的 MCEF fork 用这个包名。它的 native 方法签名与我们的
 * <b>逐字一致</b>（init / createBrowser / sendInput / getFrameInfo / copyFrame …），
 * 所以这里只需把调用转给本体。</p>
 *
 * <p><b>JNI 注册说明</b>：{@code libmcef.so} 的 {@code RegisterNatives} 表里
 * 同时登记了本类名与本体类名。也就是说这些方法是 native 直连的，
 * 下面每个方法体都不会被执行 —— 保留它们是为了：
 * <ul>
 *   <li>让消费方能正常符号解析（缺方法就是 UnsatisfiedLinkError）；</li>
 *   <li>在 native 未注册时（比如 so 版本旧）退化成转发到本体，而不是直接崩。</li>
 * </ul></p>
 */
public final class McefNative {

    private McefNative() {
    }

    // ── 常量：与本体保持一致 ──
    public static final int OK = com.mcefandroid.mcef.nativebridge.McefNative.OK;
    public static final int ERR_NOT_INITIALIZED = com.mcefandroid.mcef.nativebridge.McefNative.ERR_NOT_INITIALIZED;
    public static final int ERR_INVALID_ARGUMENT = com.mcefandroid.mcef.nativebridge.McefNative.ERR_INVALID_ARGUMENT;
    public static final int ERR_NOT_FOUND = com.mcefandroid.mcef.nativebridge.McefNative.ERR_NOT_FOUND;
    public static final int ERR_BUFFER_TOO_SMALL = com.mcefandroid.mcef.nativebridge.McefNative.ERR_BUFFER_TOO_SMALL;
    public static final int ERR_CLOSED = com.mcefandroid.mcef.nativebridge.McefNative.ERR_CLOSED;
    public static final int ERR_UNSUPPORTED = com.mcefandroid.mcef.nativebridge.McefNative.ERR_UNSUPPORTED;
    public static final int ERR_INTERNAL = com.mcefandroid.mcef.nativebridge.McefNative.ERR_INTERNAL;

    public static final int INPUT_MOUSE_MOVE = com.mcefandroid.mcef.nativebridge.McefNative.INPUT_MOUSE_MOVE;
    public static final int INPUT_MOUSE_DOWN = com.mcefandroid.mcef.nativebridge.McefNative.INPUT_MOUSE_DOWN;
    public static final int INPUT_MOUSE_UP = com.mcefandroid.mcef.nativebridge.McefNative.INPUT_MOUSE_UP;
    public static final int INPUT_MOUSE_WHEEL = com.mcefandroid.mcef.nativebridge.McefNative.INPUT_MOUSE_WHEEL;
    public static final int INPUT_KEY_DOWN = com.mcefandroid.mcef.nativebridge.McefNative.INPUT_KEY_DOWN;
    public static final int INPUT_KEY_UP = com.mcefandroid.mcef.nativebridge.McefNative.INPUT_KEY_UP;
    public static final int INPUT_CHAR = com.mcefandroid.mcef.nativebridge.McefNative.INPUT_CHAR;

    // ── 方法：转发到本体 ──

    public static int init(String a, String b, String c, boolean d, String e) {
        return com.mcefandroid.mcef.nativebridge.McefNative.init(a, b, c, d, e);
    }

    public static void shutdown() {
        com.mcefandroid.mcef.nativebridge.McefNative.shutdown();
    }

    public static boolean isInitialized() {
        return com.mcefandroid.mcef.nativebridge.McefNative.isInitialized();
    }

    public static long createBrowser(String url, int w, int h, float scale, boolean transparent) {
        return com.mcefandroid.mcef.nativebridge.McefNative.createBrowser(url, w, h, scale, transparent);
    }

    public static int destroyBrowser(long handle) {
        return com.mcefandroid.mcef.nativebridge.McefNative.destroyBrowser(handle);
    }

    public static int resize(long handle, int w, int h) {
        return com.mcefandroid.mcef.nativebridge.McefNative.resize(handle, w, h);
    }

    public static int loadUrl(long handle, String url) {
        return com.mcefandroid.mcef.nativebridge.McefNative.loadUrl(handle, url);
    }

    public static int evaluateJavaScript(long handle, String code) {
        return com.mcefandroid.mcef.nativebridge.McefNative.evaluateJavaScript(handle, code);
    }

    public static int requestDomSnapshot(long handle) {
        return com.mcefandroid.mcef.nativebridge.McefNative.requestDomSnapshot(handle);
    }

    public static int requestElementsAtPoint(long handle, int x, int y) {
        return com.mcefandroid.mcef.nativebridge.McefNative.requestElementsAtPoint(handle, x, y);
    }

    public static int clickDom(long handle, String selector) {
        return com.mcefandroid.mcef.nativebridge.McefNative.clickDom(handle, selector);
    }

    public static int sendInput(long handle, int type, int x, int y, int button,
                                int keyCode, int scanCode, int modifiers,
                                double deltaX, double deltaY, int codepoint) {
        return com.mcefandroid.mcef.nativebridge.McefNative.sendInput(
                handle, type, x, y, button, keyCode, scanCode, modifiers,
                deltaX, deltaY, codepoint);
    }

    public static int[] getFrameInfo(long handle) {
        return com.mcefandroid.mcef.nativebridge.McefNative.getFrameInfo(handle);
    }

    public static int copyFrame(long handle, java.nio.ByteBuffer out) {
        return com.mcefandroid.mcef.nativebridge.McefNative.copyFrame(handle, out);
    }

    public static String getDomJson(long handle) {
        return com.mcefandroid.mcef.nativebridge.McefNative.getDomJson(handle);
    }

    public static String getUrl(long handle) {
        return com.mcefandroid.mcef.nativebridge.McefNative.getUrl(handle);
    }

    public static String getLastError() {
        return com.mcefandroid.mcef.nativebridge.McefNative.getLastError();
    }

    public static int hostSetFrame(long handle, java.nio.ByteBuffer buf, int w, int h, int stride) {
        return com.mcefandroid.mcef.nativebridge.McefNative.hostSetFrame(handle, buf, w, h, stride);
    }

    public static int hostSetDomJson(long handle, String json) {
        return com.mcefandroid.mcef.nativebridge.McefNative.hostSetDomJson(handle, json);
    }
}
