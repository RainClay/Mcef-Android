/*
 * MCEF for Android —— 上游 CinemaMod 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package com.cinemamod.mcef;

import org.cef.CefClient;

/** {@code com.mcefandroid.mcef.MCEFClient} 的包名适配（直接继承）。 */
public class MCEFClient extends com.mcefandroid.mcef.MCEFClient {

    public MCEFClient(CefClient delegate) {
        super(delegate);
    }
}
