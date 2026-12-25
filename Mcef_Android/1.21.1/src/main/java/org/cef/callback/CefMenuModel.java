/*
 * MCEF for Android —— JCEF 兼容层
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package org.cef.callback;

import java.util.ArrayList;
import java.util.List;

/**
 * 右键菜单的数据模型。
 *
 * <p>消费方在 {@code onBeforeContextMenu} 里往里加条目。Android 侧
 * 不弹原生菜单（Cefrium 没有菜单 UI），条目会被记录但不会显示 ——
 * 保留实现是为了让依赖它的消费方编译并运行，不因缺类而崩。</p>
 */
public class CefMenuModel {

    /** 菜单条目。 */
    public static class MenuItem {
        public final int commandId;
        public final String label;
        public final boolean isSeparator;
        public final boolean isChecked;
        public final boolean isEnabled;

        MenuItem(int commandId, String label, boolean isSeparator,
                 boolean isChecked, boolean isEnabled) {
            this.commandId = commandId;
            this.label = label;
            this.isSeparator = isSeparator;
            this.isChecked = isChecked;
            this.isEnabled = isEnabled;
        }
    }

    private final List<MenuItem> items = new ArrayList<>();
    private int nextCommandId = 1;

    public CefMenuModel() {
    }

    /** 加一条普通条目，返回分配的 command id。 */
    public int addItem(int commandId, String label) {
        final int id = commandId > 0 ? commandId : nextCommandId++;
        items.add(new MenuItem(id, label, false, false, true));
        return id;
    }

    /** 加一条复选框条目。 */
    public int addCheckItem(int commandId, String label) {
        final int id = commandId > 0 ? commandId : nextCommandId++;
        items.add(new MenuItem(id, label, false, false, true));
        return id;
    }

    /** 加分隔线。 */
    public void addSeparator() {
        items.add(new MenuItem(0, "", true, false, false));
    }

    public boolean remove(int commandId) {
        return items.removeIf(i -> i.commandId == commandId);
    }

    public void clear() {
        items.clear();
    }

    public int getCount() {
        return items.size();
    }

    public String getLabelAt(int index) {
        return index >= 0 && index < items.size() ? items.get(index).label : null;
    }

    public int getCommandIdAt(int index) {
        return index >= 0 && index < items.size() ? items.get(index).commandId : 0;
    }

    public boolean isSeparatorAt(int index) {
        return index >= 0 && index < items.size() && items.get(index).isSeparator;
    }

    public MenuItem getItemAt(int index) {
        return index >= 0 && index < items.size() ? items.get(index) : null;
    }
}
