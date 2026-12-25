/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef;

/**
 * 浏览器级设置。
 *
 * <p>字段名与 JCEF 上游一致。Android 侧只有一部分真正生效 ——
 * 走的是 Cefrium 的 {@code setJavaScriptEnabled} 与
 * {@code setBackgroundColor}，其余字段接受但忽略。</p>
 */
public class CefBrowserSettings {

    public int windowless_frame_rate = 30;

    public int standard_font_family = 0;
    public int fixed_font_family = 0;
    public int serif_font_family = 0;
    public int sans_serif_font_family = 0;
    public int cursive_font_family = 0;
    public int fantasy_font_family = 0;

    public int default_font_size = 16;
    public int default_fixed_font_size = 13;
    public int minimum_font_size = 0;
    public int minimum_logical_font_size = 6;

    public String default_encoding = "UTF-8";

    public boolean remote_fonts = true;
    public boolean javascript = true;
    public boolean javascript_open_windows = true;
    public boolean javascript_close_windows = true;
    public boolean javascript_access_clipboard = true;
    public boolean javascript_dom_paste = true;
    public boolean caret_browsing = false;
    public boolean plugins = false;
    public boolean universal_access_from_file_urls = false;
    public boolean file_access_from_file_urls = false;
    public boolean web_security = true;
    public boolean image_loading = true;
    public boolean image_shrink_standalone_to_fit = false;
    public boolean text_area_resize = true;
    public boolean tab_to_links = true;
    public boolean local_storage = true;
    public boolean databases = true;
    public boolean application_cache = true;
    public boolean webgl = true;
    public boolean background_color = false;

    public CefBrowserSettings() {
    }
}
