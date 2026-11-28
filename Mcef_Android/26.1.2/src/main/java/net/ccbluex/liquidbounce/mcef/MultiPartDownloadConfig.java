/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef;

/**
 * 分片下载配置。
 *
 * <p>官方 MCEF 用它控制资源下载的并发与重试。本实现没有下载器
 * （Cefrium 不提供），类型保留是为了让 {@code MCEFSettings} 的
 * getter/setter 签名与官方一致 —— LB 会读它。</p>
 */
public class MultiPartDownloadConfig {

    public static final long DEFAULT_MIN_PART_SIZE_BYTES = 8L * 1024L * 1024L;
    public static final int DEFAULT_MAX_CONCURRENCY = 8;
    public static final int DEFAULT_MAX_PART_RETRIES = 3;
    public static final long DEFAULT_RETRY_BACKOFF_MILLIS = 500L;

    public static final MultiPartDownloadConfig DEFAULT = new MultiPartDownloadConfig(
            true, DEFAULT_MAX_CONCURRENCY, DEFAULT_MIN_PART_SIZE_BYTES,
            DEFAULT_MAX_PART_RETRIES, DEFAULT_RETRY_BACKOFF_MILLIS);

    public static final MultiPartDownloadConfig DISABLED = new MultiPartDownloadConfig(
            false, 1, DEFAULT_MIN_PART_SIZE_BYTES,
            DEFAULT_MAX_PART_RETRIES, DEFAULT_RETRY_BACKOFF_MILLIS);

    public final boolean enabled;
    public final int maxConcurrency;
    public final long minPartSizeBytes;
    public final int maxPartRetries;
    public final long retryBackoffMillis;

    public MultiPartDownloadConfig(boolean enabled, int maxConcurrency, long minPartSizeBytes) {
        this(enabled, maxConcurrency, minPartSizeBytes,
                DEFAULT_MAX_PART_RETRIES, DEFAULT_RETRY_BACKOFF_MILLIS);
    }

    public MultiPartDownloadConfig(boolean enabled, int maxConcurrency, long minPartSizeBytes,
                                   int maxPartRetries, long retryBackoffMillis) {
        if (maxConcurrency < 1) {
            throw new IllegalArgumentException("maxConcurrency must be at least 1");
        }
        if (minPartSizeBytes < 1L) {
            throw new IllegalArgumentException("minPartSizeBytes must be at least 1");
        }
        if (maxPartRetries < 0) {
            throw new IllegalArgumentException("maxPartRetries must be non-negative");
        }
        if (retryBackoffMillis < 0L) {
            throw new IllegalArgumentException("retryBackoffMillis must be non-negative");
        }
        this.enabled = enabled;
        this.maxConcurrency = maxConcurrency;
        this.minPartSizeBytes = minPartSizeBytes;
        this.maxPartRetries = maxPartRetries;
        this.retryBackoffMillis = retryBackoffMillis;
    }
}
