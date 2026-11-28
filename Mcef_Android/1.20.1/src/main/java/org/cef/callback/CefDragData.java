/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef.callback;

/**
 * 拖拽数据。
 *
 * <p>Android 侧不支持页面拖拽（Cefrium 没有 drag 回调），
 * 这个类提供完整的数据容器与查询接口，供消费方读取 —— 实际不会被创建。</p>
 */
public class CefDragData {

    public static final int DRAG_OPERATION_NONE = 0;
    public static final int DRAG_OPERATION_COPY = 1;
    public static final int DRAG_OPERATION_LINK = 2;
    public static final int DRAG_OPERATION_GENERIC = 4;
    public static final int DRAG_OPERATION_PRIVATE = 8;
    public static final int DRAG_OPERATION_MOVE = 16;
    public static final int DRAG_OPERATION_DELETE = 32;
    public static final int DRAG_OPERATION_EVERY = -1;

    private String linkUrl = "";
    private String linkTitle = "";
    private String fragmentText = "";
    private String fragmentHtml = "";
    private String fragmentBaseUrl = "";
    private boolean isFile = false;
    private boolean isFragment = false;

    public CefDragData() {
    }

    public String getLinkUrl() {
        return linkUrl;
    }

    public void setLinkUrl(String linkUrl) {
        this.linkUrl = linkUrl == null ? "" : linkUrl;
    }

    public String getLinkTitle() {
        return linkTitle;
    }

    public void setLinkTitle(String linkTitle) {
        this.linkTitle = linkTitle == null ? "" : linkTitle;
    }

    public String getFragmentText() {
        return fragmentText;
    }

    public void setFragmentText(String text) {
        this.fragmentText = text == null ? "" : text;
    }

    public String getFragmentHtml() {
        return fragmentHtml;
    }

    public void setFragmentHtml(String html) {
        this.fragmentHtml = html == null ? "" : html;
    }

    public String getFragmentBaseUrl() {
        return fragmentBaseUrl;
    }

    public void setFragmentBaseUrl(String url) {
        this.fragmentBaseUrl = url == null ? "" : url;
    }

    public boolean isFile() {
        return isFile;
    }

    public void setIsFile(boolean file) {
        this.isFile = file;
    }

    public boolean isFragment() {
        return isFragment;
    }

    public void setIsFragment(boolean fragment) {
        this.isFragment = fragment;
    }

    /** 释放资源。上游是 native 句柄，这里无需操作，保留方法供调用。 */
    public void dispose() {
        // 纯 Java 实现，无 native 资源。
    }
}
