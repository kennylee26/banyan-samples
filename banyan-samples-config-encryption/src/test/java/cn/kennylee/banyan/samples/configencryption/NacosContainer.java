package cn.kennylee.banyan.samples.configencryption;

import org.testcontainers.containers.FixedHostPortGenericContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * 本样例自带的 Nacos 服务端容器：standalone + 内嵌 Derby，鉴权关闭。
 *
 * <p>端口必须固定到宿主端口：Nacos 客户端把 gRPC 端口写死为「HTTP 端口 + 1000」
 * （{@code SDK_GRPC_PORT_DEFAULT_OFFSET}），Testcontainers 的随机映射会让客户端连错端口。</p>
 *
 * <p>就绪判断用日志行而不是 HTTP 探活：Nacos 的健康检查端点在 2.x 上不稳定，
 * 而 {@code Nacos started successfully in stand alone mode} 是启动完成的可靠信号。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
final class NacosContainer {

    /** 官方镜像，与 SCA 2023.0.3.2 带的 nacos-client 2.4.2 同 minor。 */
    private static final String IMAGE = "nacos/nacos-server:v2.4.3";

    /** HTTP 端口：配置拉取与管理接口。 */
    static final int HTTP_PORT = 8848;

    /** gRPC 端口：客户端写死为 HTTP 端口 + 1000。 */
    static final int GRPC_PORT = HTTP_PORT + 1000;

    /** 启动完成日志行。 */
    private static final String READY_LOG = ".*Nacos started successfully in stand alone mode.*";

    /** 单机模式。 */
    private static final String MODE_STANDALONE = "standalone";

    /** 发布配置的接口路径。 */
    private static final String PUBLISH_PATH = "/nacos/v1/cs/configs";

    /** 容器。 */
    private final GenericContainer<?> container = new FixedHostPortGenericContainer<>(IMAGE)
            .withEnv("MODE", MODE_STANDALONE)
            .withFixedExposedPort(HTTP_PORT, HTTP_PORT)
            .withFixedExposedPort(GRPC_PORT, GRPC_PORT)
            .waitingFor(Wait.forLogMessage(READY_LOG, 1)
                    .withStartupTimeout(Duration.ofMinutes(3)));

    /** HTTP 客户端，用于往 Nacos 写配置。 */
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /** 启动容器。 */
    void start() {
        container.start();
    }

    /** 停止容器。 */
    void stop() {
        container.stop();
    }

    /**
     * 往 Nacos 写一份配置。
     *
     * @param dataId  配置 ID，必须带扩展名（如 {@code app.yaml}），否则客户端拉到的是空配置
     * @param content 配置内容
     * @throws IOException          请求失败
     * @throws InterruptedException 等待响应被中断
     */
    void publish(String dataId, String content) throws IOException, InterruptedException {
        String body = "dataId=" + encode(dataId) + "&group=DEFAULT_GROUP&type=yaml&content=" + encode(content);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + HTTP_PORT + PUBLISH_PATH))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .timeout(Duration.ofSeconds(30))
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200 || !"true".equals(response.body().trim())) {
            throw new IllegalStateException("往 Nacos 写配置失败：dataId=" + dataId
                    + " 状态码=" + response.statusCode() + " 响应=" + response.body());
        }
    }

    /** URL 编码。 */
    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
