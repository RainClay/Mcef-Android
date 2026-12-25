/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef.listeners;

/**
 * 资源下载进度回调。
 *
 * <p>LB 的 {@code MCEFProgressForwarder} 实现它，把进度转发到自己的 Task 系统。
 * 本库的资源管理不走这条路径（Cefrium 没有下载器），保留接口是为了让实现类
 * 能编译并注册。</p>
 */
public interface MCEFProgressListener {

    /** 进度更新。{@code task} 是任务名，{@code progress} 是 0..1。 */
    void onProgressUpdate(String task, float progress);

    /** 全部完成。 */
    void onComplete();

    /** 某个下载或解压开始。 */
    void onTaskStart(String taskName);

    /** 某个下载或解压完成。 */
    void onTaskComplete(String taskName);

    /** 出错。 */
    default void onError(String taskName, Throwable error) {
    }
}
