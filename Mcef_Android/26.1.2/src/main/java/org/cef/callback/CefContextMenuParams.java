/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef.callback;

/**
 * 右键菜单触发时的上下文。
 *
 * <p>Android 侧只作为回调参数传递 —— Cefrium 不提供这些查询接口，
 * 所以取值都是保守默认值。消费方通常只用来判断「点的是链接还是空白」，
 * 拿不到精确值也不影响菜单能否弹出。</p>
 */
public class CefContextMenuParams {

    public static final int CM_TYPEFLAG_NONE = 0;
    public static final int CM_TYPEFLAG_PAGE = 1;
    public static final int CM_TYPEFLAG_FRAME = 2;
    public static final int CM_TYPEFLAG_LINK = 4;
    public static final int CM_TYPEFLAG_MEDIA = 8;
    public static final int CM_TYPEFLAG_SELECTION = 16;
    public static final int CM_TYPEFLAG_EDITABLE = 32;

    private final int typeFlags;
    private final int xCoord;
    private final int yCoord;
    private final String linkUrl;
    private final String sourceUrl;
    private final String selectionText;

    public CefContextMenuParams(int typeFlags, int xCoord, int yCoord,
                                String linkUrl, String sourceUrl, String selectionText) {
        this.typeFlags = typeFlags;
        this.xCoord = xCoord;
        this.yCoord = yCoord;
        this.linkUrl = linkUrl == null ? "" : linkUrl;
        this.sourceUrl = sourceUrl == null ? "" : sourceUrl;
        this.selectionText = selectionText == null ? "" : selectionText;
    }

    public int getTypeFlags() {
        return typeFlags;
    }

    public int getXCoord() {
        return xCoord;
    }

    public int getYCoord() {
        return yCoord;
    }

    public String getLinkUrl() {
        return linkUrl;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public String getSelectionText() {
        return selectionText;
    }
}
