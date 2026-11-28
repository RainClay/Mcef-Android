/*
 * MCEF for Android —— 上游 CinemaMod 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package com.cinemamod.mcef.listeners;

/**
 * {@code com.mcefandroid.mcef.listeners.MCEFInitListener} 的包名适配。
 *
 * <p><b>必须保持 {@code @FunctionalInterface} 且方法签名逐字一致</b>：
 * WebDisplays 的 {@code scheduleForInit((cef) -> onCefInit())} 编译期会生成
 * lambda 类，签名不符就是运行期 {@code AbstractMethodError}。</p>
 */
@FunctionalInterface
public interface MCEFInitListener extends com.mcefandroid.mcef.listeners.MCEFInitListener {
}
