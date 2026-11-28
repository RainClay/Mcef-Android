/*
 * MCEF for Android —— 上游 CinemaMod 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package com.cinemamod.mcef;

/**
 * {@code com.mcefandroid.mcef.MCEFRenderer} 的包名适配。
 *
 * <p>消费方只调 {@code getTextureID()}，这里直接继承本体即可。</p>
 */
public class MCEFRenderer extends com.mcefandroid.mcef.MCEFRenderer {

    public MCEFRenderer(boolean transparent) {
        super(transparent);
    }
}
