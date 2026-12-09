package cn.kennylee.banyan.samples.thirdparty;

import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.thirdparty.transport.ExchangeHttpClient;
import cn.kennylee.banyan.thirdparty.transport.RawRequest;
import cn.kennylee.banyan.thirdparty.transport.RawResponse;
import cn.kennylee.banyan.thirdparty.transport.TransportException;
import cn.kennylee.banyan.thirdparty.transport.TransportFailure;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 自定义传输实现：用 JDK 自带的 {@code HttpURLConnection} 手写，不引入任何第三方 HTTP 客户端库。
 *
 * <p>证明 core 的传输扩展点确实可用：使用者能换成自己的 HTTP 客户端工具，
 * 且鉴权、签名、重试、降级、日志与计时仍由流程提供。</p>
 *
 * <p>传输只负责三件事：按待发请求发出请求；把响应状态码、响应头、响应体字节填入原始响应；
 * 失败时抛出 {@link TransportException} 并保留原始异常。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
public class UrlConnectionTransport implements ExchangeHttpClient {

    /** 收到的待发请求，供测试断言。 */
    private final List<RawRequest> requests = new ArrayList<>();

    @Override
    public RawResponse send(RawRequest request) {
        requests.add(request);
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(request.getUri().toString()).openConnection();
            connection.setRequestMethod(request.getMethod());
            connection.setInstanceFollowRedirects(request.isFollowRedirects());
            if (request.getConnectTimeout() != null) {
                connection.setConnectTimeout((int) request.getConnectTimeout().toMillis());
            }
            if (request.getReadTimeout() != null) {
                connection.setReadTimeout((int) request.getReadTimeout().toMillis());
            }
            for (Map.Entry<String, List<String>> entry : request.getHeaders().entrySet()) {
                for (String value : entry.getValue()) {
                    connection.addRequestProperty(entry.getKey(), value);
                }
            }

            byte[] body = request.getBody();
            if (body != null && body.length > 0) {
                connection.setDoOutput(true);
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(body);
                }
            }

            int status = connection.getResponseCode();
            HttpURLConnection conn = connection;
            Map<String, List<String>> headers = new LinkedHashMap<>();
            conn.getHeaderFields().forEach((name, values) -> {
                if (name != null) {
                    headers.put(name, new ArrayList<>(values));
                }
            });

            byte[] responseBody = readBody(connection, status);
            return RawResponse.builder()
                    .status(status)
                    .headers(headers)
                    .body(responseBody)
                    .build();
        } catch (IOException e) {
            // 归类由 TransportException.of 按异常类型判定；原始异常保留为异常链
            throw TransportException.of(e);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /**
     * 获取收到的待发请求。
     *
     * @return 待发请求列表，按调用顺序
     */
    public List<RawRequest> requests() {
        return List.copyOf(requests);
    }

    /**
     * 已收到的调用次数。
     *
     * @return 调用次数
     */
    public int callCount() {
        return requests.size();
    }

    /** 读响应体：非 2xx 时读错误流。 */
    private static byte[] readBody(HttpURLConnection connection, int status) throws IOException {
        try (InputStream in = status >= 400 ? connection.getErrorStream() : connection.getInputStream()) {
            if (in == null) {
                return new byte[0];
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        }
    }

    /** 该传输实现不引入第三方库；本方法仅供测试确认依赖。 */
    public static String implementationNote() {
        return "JDK HttpURLConnection, no third-party HTTP client";
    }

    /** 供测试断言失败归类的辅助。 */
    public static TransportFailure classify(Throwable cause) {
        return TransportException.of(cause).getFailure();
    }

    /** 供测试断言字节契约的辅助。 */
    public static String utf8(byte[] bytes) {
        return bytes == null ? null : new String(bytes, StandardCharsets.UTF_8);
    }
}
