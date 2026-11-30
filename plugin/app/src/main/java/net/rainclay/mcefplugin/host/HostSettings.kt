/*
 * MCEF Engine Plugin —— Minecraft 内置浏览器的引擎侧
 * Copyright (C) 2026 Rain_Clay and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package net.rainclay.mcefplugin.host

import android.content.Context

/**
 * 插件本地设置。
 *
 * <p><b>存文件，不存 SharedPreferences。</b> 设置页在主进程、host 在
 * {@code .cefhost} 进程，两个 JVM 各有一份 SharedPreferences 内存缓存 ——
 * 主进程写入后 host 读不到更新，表现为「界面里打开了开关，host 始终用旧值」。
 * 现在每次读写都走 {@code files/host_settings.json}，跨进程可靠。</p>
 *
 * <p>历史注记 1：host 曾是启动器的一部分，配置取自启动器的 AllSettings；
 * 搬进插件后依赖已完全去掉，全部由本类自管。</p>
 *
 * <p>历史注记 2：最早用 SharedPreferences，升级到文件方案时做了一次单向迁移
 * （见 [migrateFromPrefsIfNeeded]），老安装的配置不会丢。</p>
 */
object HostSettings {

    /**
     * 跨进程设置文件。
     *
     * <p>设置页在插件主进程，host 跑在 {@code .cefhost} 进程 —— 两个 JVM。
     * SharedPreferences 各自有内存缓存，**主进程写入后 host 进程读不到更新**，
     * 表现为「界面里打开了开关，host 那边始终是旧值」。</p>
     *
     * <p>所以真正生效的通道是文件：每次写入都落盘，每次读取都从盘上读。
     * SharedPreferences 仅作为设备上已有安装的旧配置迁移来源保留一次。</p>
     */
    private const val SETTINGS_FILE = "host_settings.json"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var migrated = false

    private const val PREF_NAME = "mcef_host_settings"
    private const val KEY_DESKTOP_UA = "desktop_user_agent"
    private const val KEY_MEDIA_GESTURE = "media_playback_without_gesture"
    private const val KEY_AUTO_START = "auto_start_host"
    private const val KEY_LOG_LEVEL = "log_level"
    private const val KEY_CANVAS_QUALITY = "canvas_quality"
    private const val KEY_FRAME_RATE_LIMIT = "frame_rate_limit"
    private const val KEY_WD_COMPAT = "wd_compatibility"

    fun init(context: Context) {
        appContext = context.applicationContext
        if (!migrated) {
            migrated = true
            migrateFromPrefsIfNeeded()
        }
    }

    private fun settingsFile(): java.io.File? {
        val ctx = appContext ?: return null
        return java.io.File(ctx.filesDir, SETTINGS_FILE)
    }

    /** 读整份配置。文件不存在或损坏都返回空 map（调用方各自有默认值）。 */
    private fun readAll(): Map<String, Any> = runCatching {
        val f = settingsFile() ?: return emptyMap()
        if (!f.isFile) return emptyMap()
        val o = org.json.JSONObject(f.readText())
        val out = HashMap<String, Any>(o.length())
        for (k in o.keys()) out[k] = o.get(k)
        out
    }.getOrDefault(emptyMap())

    /**
     * 改一个键并落盘。
     *
     * <p>读-改-写不是原子的，但写这份配置的只有设置页（单进程、UI 线程），
     * 不存在并发写。host 只读不写，所以也不需要锁。</p>
     */
    private fun put(key: String, value: Any) {
        runCatching {
            val f = settingsFile() ?: return
            val o = if (f.isFile) {
                runCatching { org.json.JSONObject(f.readText()) }
                    .getOrDefault(org.json.JSONObject())
            } else {
                org.json.JSONObject()
            }
            o.put(key, value)
            // 先写临时文件再 rename：host 可能在读，直接覆盖会读到半截 JSON。
            val tmp = java.io.File(f.parentFile, f.name + ".tmp")
            tmp.writeText(o.toString())
            if (!tmp.renameTo(f)) {
                f.writeText(o.toString())
                tmp.delete()
            }
        }
    }

    /**
     * 首次启动时把旧的 SharedPreferences 迁到文件。
     *
     * <p>只做一次：文件已存在就不迁。用户升级后不会丢配置。</p>
     */
    private fun migrateFromPrefsIfNeeded() {
        runCatching {
            val f = settingsFile() ?: return
            if (f.isFile) return
            val ctx = appContext ?: return
            val old = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            if (!old.all.isEmpty()) {
                val o = org.json.JSONObject()
                old.all.forEach { (k, v) -> o.put(k, v) }
                f.writeText(o.toString())
            }
        }
    }

    private fun bool(key: String, def: Boolean): Boolean =
        readAll()[key] as? Boolean ?: def

    private fun str(key: String, def: String): String =
        readAll()[key] as? String ?: def

    /** 桌面化 UA / Client Hints 伪装。默认开。 */
    var desktopUserAgent: Boolean
        get() = bool("desktop_user_agent", true)
        set(value) { put("desktop_user_agent", value) }

    /** 媒体自动播放不要求用户手势。默认开。 */
    var mediaPlaybackWithoutGesture: Boolean
        get() = bool("media_playback_without_gesture", true)
        set(value) { put("media_playback_without_gesture", value) }

    /**
     * 打开 Minecraft 时自动拉起承载进程。默认开。
     *
     * <p>「打开 Minecraft」指的是**插件被拉起**这个时机 —— 启动器的
     * NativeLibPlugin 会把插件的 Application 拉起来读 library 路径，
     * 那一刻起一份前台服务就能常驻，MC 连上来时 host 已经就绪。</p>
     *
     * <p>为什么要这个开关：常驻前台服务会一直显示通知、占内存。
     * 只偶尔玩一次的用户可以关掉，改成手动点「启动承载进程」。</p>
     */
    var autoStartHost: Boolean
        get() = bool("auto_start_host", true)
        set(value) { put("auto_start_host", value) }

    /**
     * 日志级别。
     *
     * <p>默认 [LogLevel.ERRORS]：只写失败与异常。原因很实际 —— host 的心跳
     * 每 2 秒一行、帧诊断每次上传一条，跑半小时日志就上百 MB，
     * 而真出问题时需要的往往只是那几行报错。</p>
     *
     * <p>排查连接问题调 [LogLevel.INFO]（补上握手、生命周期、命令分发），
     * 复现卡死这类才需要 [LogLevel.VERBOSE]（再加心跳与帧诊断）。</p>
     */
    var logLevel: LogLevel
        get() = runCatching {
            LogLevel.valueOf(str("log_level", LogLevel.ERRORS.name))
        }.getOrDefault(LogLevel.ERRORS)
        set(value) { put("log_level", value.name) }

    /**
     * 画质档位：决定浏览器的画布边长。
     *
     * <p>画布尺寸是"画质"最有效的旋钮 —— 它直接决定每帧的像素量。
     * 1920×1080 一帧 8.3 MB，1280×720 只要 3.7 MB，带宽与 GPU 上传开销
     * 都按面积降。WebDisplays 的屏幕实际显示尺寸通常远小于 1080p，
     * 高画质档在手机上是白烧性能。</p>
     *
     * <p>改动需要重建浏览器才生效（画布在 create 时确定）。</p>
     */
    var canvasQuality: CanvasQuality
        get() = runCatching {
            CanvasQuality.valueOf(str("canvas_quality", CanvasQuality.HD.name))
        }.getOrDefault(CanvasQuality.HD)
        set(value) { put("canvas_quality", value.name) }

    enum class CanvasQuality(val width: Int, val height: Int, val label: String) {
        /**
         * 跟随消费方。
         *
         * <p>宽度用 0 表示「不覆盖」，由 handleCreate 读 MC 传来的尺寸。
         * LiquidBounce 这类消费方会按自己的视口算尺寸并期望画布一致，
         * 固定档位会让两边比例不同、鼠标坐标整体偏。</p>
         *
         * <p>WebDisplays 用固定档位更稳 —— 它的屏幕尺寸固定，
         * 而画质档决定清晰度。</p>
         */
        AUTO(0, 0, "自动（由 mod 决定）"),
        SMOOTH(1280, 720, "流畅 720p"),
        BALANCED(1600, 900, "标准 900p"),
        HD(1920, 1080, "高清 1080p"),
        ULTRA(2560, 1440, "超清 1440p"),
    }

    /**
     * 帧率上限。
     *
     * <p>超出的帧直接丢弃，不排队 —— 已有的单槽管道本来就"新帧覆盖旧帧"，
     * 排队只会把延迟越积越大。</p>
     *
     * <p>只影响从 host 发往 MC 的帧；CEF 的 OnPaint 该回调仍回调，
     * 页面自身的动画/脚本不受影响。</p>
     */
    var frameRateLimit: FrameRateLimit
        get() = runCatching {
            FrameRateLimit.valueOf(str("frame_rate_limit", FrameRateLimit.FPS_30.name))
        }.getOrDefault(FrameRateLimit.FPS_30)
        set(value) { put("frame_rate_limit", value.name) }

    /**
     * @property fps 上限帧率，0 表示不限
     */
    enum class FrameRateLimit(val fps: Int, val label: String) {
        FPS_15(15, "省电 15 fps"),
        FPS_30(30, "均衡 30 fps"),
        FPS_60(60, "流畅 60 fps"),
        UNLIMITED(0, "不限"),
    }

    /**
     * WebDisplays 兼容：按屏幕逻辑分辨率换算鼠标坐标。
     *
     * <p>WD 的 {@code ScreenBlock.hit2pixels()} 按
     * {@code 方块尺寸 * 16 - 4 再 * 8} 算出 resolution（1×1 屏幕是 96×96），
     * 交给鼠标方法的坐标范围是 {@code 0..resolution}，不是画布像素。
     * 不换算就是「点了乱跑、激光笔指哪儿哪儿不对」。</p>
     *
     * <p>关掉后坐标原样透传（只夹边界）。给两类场景用：消费方不是
     * WebDisplays 而自己发画布坐标，或 WD 改了坐标语义的版本。</p>
     *
     * <p>默认开。改动即时生效 —— host 在握手后下发，重连会自动重发。</p>
     */
    var wdCompatibility: Boolean
        get() = bool("wd_compatibility", true)
        set(value) { put("wd_compatibility", value) }

    /** 日志级别。序号越大越啰嗦；写日志时用 {@code level <= 当前档} 判断。 */
    enum class LogLevel {
        /** 只写失败、异常、握手拒绝。 */
        ERRORS,
        /** 再加生命周期、命令分发、握手成功。 */
        INFO,
        /** 再加心跳、帧诊断等高频输出。 */
        VERBOSE,
    }
}
