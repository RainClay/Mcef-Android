/*
 * MCEF for Android —— LiquidBounce 包名适配
 * Copyright (C) 2026 Rain_Clay and contributors
 * GPL-3.0-or-later；详见项目根目录 LICENSE。
 */

package net.ccbluex.liquidbounce.mcef.listeners;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.Response;
import okio.Buffer;
import okio.BufferedSource;
import okio.ForwardingSource;
import okio.Okio;
import okio.Source;

/**
 * OkHttp 进度拦截器。
 *
 * <p>LB 的网络下载用它报进度。它<b>不是</b> MCEF 的一部分（放在这个包里是
 * 因为 LB 的 import 路径如此），实现是标准的 ForcingSource 包装：
 * 每读一段就回调一次，读完后回调 done。</p>
 *
 * <p>注意 OkHttp 在这台设备上必须存在 —— LB 自己的依赖里带了，
 * 我们只编译不打包它。</p>
 */
public class OkHttpProgressInterceptor implements Interceptor {

    /** 进度回调。 */
    @FunctionalInterface
    public interface ProgressListener {
        /**
         * @param bytesRead     已读字节数
         * @param contentLength 总长度，-1 表示未知
         * @param done          是否读完
         */
        void update(long bytesRead, long contentLength, boolean done);
    }

    private final ProgressListener listener;

    public OkHttpProgressInterceptor(ProgressListener listener) {
        this.listener = listener;
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        final Response original = chain.proceed(chain.request());
        return original.newBuilder()
                .body(new ProgressResponseBody(original, listener))
                .build();
    }

    /** 包装响应体，在读取过程中报进度。 */
    private static final class ProgressResponseBody extends okhttp3.ResponseBody {
        private final Response response;
        private final ProgressListener listener;
        private BufferedSource bufferedSource;

        ProgressResponseBody(Response response, ProgressListener listener) {
            this.response = response;
            this.listener = listener;
        }

        @Override
        public okhttp3.MediaType contentType() {
            return response.body() == null ? null : response.body().contentType();
        }

        @Override
        public long contentLength() {
            return response.body() == null ? -1 : response.body().contentLength();
        }

        @Override
        public BufferedSource source() {
            if (bufferedSource == null) {
                bufferedSource = Okio.buffer(wrap(response.body().source()));
            }
            return bufferedSource;
        }

        private Source wrap(Source source) {
            return new ForwardingSource(source) {
                long totalBytesRead = 0L;

                @Override
                public long read(Buffer sink, long byteCount) throws IOException {
                    final long bytesRead = super.read(sink, byteCount);
                    totalBytesRead += bytesRead != -1 ? bytesRead : 0;
                    if (listener != null) {
                        listener.update(totalBytesRead, contentLength(), bytesRead == -1);
                    }
                    return bytesRead;
                }
            };
        }
    }
}
