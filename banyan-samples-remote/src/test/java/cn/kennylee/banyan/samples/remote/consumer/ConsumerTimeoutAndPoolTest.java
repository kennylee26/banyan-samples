package cn.kennylee.banyan.samples.remote.consumer;

import cn.kennylee.banyan.remote.RemoteClientConfig;
import cn.kennylee.banyan.remote.feign.autoconfigure.RemoteConnectionPoolRegistry;
import cn.kennylee.banyan.remote.feign.autoconfigure.RemoteFeignAutoConfiguration;
import cn.kennylee.banyan.samples.remote.fixtures.error.mismatch.MismatchPoolApi;
import cn.kennylee.banyan.samples.remote.fixtures.error.undefined.MissingPoolApi;
import cn.kennylee.banyan.samples.remote.fixtures.pool.HttpPoolApi;
import cn.kennylee.banyan.samples.remote.fixtures.pool.NoPoolApi;
import cn.kennylee.banyan.samples.remote.fixtures.pool.OkHttpPoolApi;
import cn.kennylee.banyan.samples.remote.fixtures.pool.SharedLongApi;
import cn.kennylee.banyan.samples.remote.fixtures.pool.SharedShortApi;
import cn.kennylee.banyan.samples.remote.fixtures.timeout.DefaultTimeoutApi;
import cn.kennylee.banyan.samples.remote.fixtures.timeout.LongTimeoutApi;
import cn.kennylee.banyan.samples.remote.fixtures.timeout.ShortTimeoutApi;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 超时与连接池的真实调用样例。
 *
 * @author kennylee
 * @since 0.1.0
 */
class ConsumerTimeoutAndPoolTest {

    private static final String PREFIX = RemoteClientConfig.PREFIX;

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(RemoteFeignAutoConfiguration.class,
                    FeignAutoConfiguration.class, HttpMessageConvertersAutoConfiguration.class));

    private HttpServer server;

    private int port;

    /**
     * 启动服务端：/slow 延迟 300 毫秒，/port 返回来源端口。
     *
     * @throws IOException 启动失败
     */
    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/slow", exchange -> respond(exchange, "ok"));
        server.createContext("/port", exchange ->
                respond(exchange, String.valueOf(exchange.getRemoteAddress().getPort())));
        server.start();
        port = server.getAddress().getPort();
    }

    /**
     * 关闭服务端。
     */
    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    /**
     * 场景 1：注解的超时覆盖全局配置，两个接口互不影响。
     */
    @Test
    void annotationTimeoutOverridesGlobal() {
        runner.withPropertyValues(properties(ShortTimeoutApi.class.getPackageName())).run(context -> {
            assertThat(context).hasNotFailed();
            assertEquals("ok", context.getBean(LongTimeoutApi.class).slow());
            assertThrows(Exception.class, () -> context.getBean(ShortTimeoutApi.class).slow());
        });
    }

    /**
     * 场景 2：未填写注解的接口使用全局超时。
     */
    @Test
    void appliesGlobalTimeout() {
        runner.withPropertyValues(properties(DefaultTimeoutApi.class.getPackageName(),
                PREFIX + ".read-timeout=100")).run(context -> {
            assertThat(context).hasNotFailed();
            assertThrows(Exception.class, () -> context.getBean(DefaultTimeoutApi.class).slow());
        });
    }

    /**
     * 场景 3：默认配置下调用成功，且没有注册任何连接池。
     */
    @Test
    void callsWithoutConnectionPoolByDefault() {
        runner.withPropertyValues(properties(DefaultTimeoutApi.class.getPackageName())).run(context -> {
            assertThat(context).hasNotFailed();
            assertEquals("ok", context.getBean(DefaultTimeoutApi.class).slow());
            RemoteConnectionPoolRegistry registry = context.getBean(RemoteConnectionPoolRegistry.class);
            assertNull(registry.get(DefaultTimeoutApi.class.getName().replace('.', '-')));
        });
    }

    /**
     * 场景 4：HttpClient 5 连接池下连续两次调用复用连接。
     */
    @Test
    void reusesConnectionWithHttpClient5() {
        runner.withPropertyValues(poolProperties()).run(context -> {
            assertThat(context).hasNotFailed();
            HttpPoolApi api = context.getBean(HttpPoolApi.class);
            assertEquals(api.port(), api.port());
        });
    }

    /**
     * 场景 5：OkHttp 连接池下连续两次调用复用连接。
     */
    @Test
    void reusesConnectionWithOkHttp() {
        runner.withPropertyValues(poolProperties()).run(context -> {
            assertThat(context).hasNotFailed();
            OkHttpPoolApi api = context.getBean(OkHttpPoolApi.class);
            assertEquals(api.port(), api.port());
        });
    }

    /**
     * 场景 6：不同名的池各自独立，同名池共用。
     */
    @Test
    void isolatesAndSharesPools() {
        runner.withPropertyValues(poolProperties()).run(context -> {
            assertThat(context).hasNotFailed();
            String httpPort = context.getBean(HttpPoolApi.class).port();
            String okHttpPort = context.getBean(OkHttpPoolApi.class).port();
            assertNotEquals(httpPort, okHttpPort);
            assertEquals(httpPort, context.getBean(HttpPoolApi.class).port());
            assertEquals(okHttpPort, context.getBean(OkHttpPoolApi.class).port());
            assertEquals(context.getBean(SharedShortApi.class).port(),
                    context.getBean(SharedLongApi.class).port());
        });
    }

    /**
     * 场景 7：全局开启连接池时，单个接口可显式关闭。
     */
    @Test
    void disablesPoolForSingleClient() {
        runner.withPropertyValues(properties(NoPoolApi.class.getPackageName(),
                PREFIX + ".connection-pool=okhttp",
                PREFIX + ".pools.http-pool.type=http-client5",
                PREFIX + ".pools.okhttp-pool.type=okhttp",
                PREFIX + ".pools.shared-pool.type=okhttp")).run(context -> {
            assertThat(context).hasNotFailed();
            assertEquals("ok", context.getBean(NoPoolApi.class).slow());
            RemoteConnectionPoolRegistry registry = context.getBean(RemoteConnectionPoolRegistry.class);
            assertNull(registry.get(NoPoolApi.class.getName().replace('.', '-')));
        });
    }

    /**
     * 场景 8：共用连接池的两个接口各自遵循自己的超时。
     */
    @Test
    void sharedPoolKeepsEachTimeout() {
        runner.withPropertyValues(poolProperties()).run(context -> {
            assertThat(context).hasNotFailed();
            assertEquals("ok", context.getBean(SharedLongApi.class).slow());
            assertThrows(Exception.class, () -> context.getBean(SharedShortApi.class).slow());
        });
    }

    /**
     * 场景 9：池名未定义时启动失败。
     */
    @Test
    void failsWhenPoolUndefined() {
        runner.withPropertyValues(properties(MissingPoolApi.class.getPackageName())).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("missing-pool");
        });
    }

    /**
     * 场景 9：属性与连接池实现不匹配时启动失败。
     */
    @Test
    void failsWhenAttributeMismatchesImplementation() {
        runner.withPropertyValues(properties(MismatchPoolApi.class.getPackageName(),
                PREFIX + ".pools.okhttp-pool.type=okhttp",
                PREFIX + ".pools.okhttp-pool.pool-reuse-policy=lifo")).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("pool-reuse-policy");
        });
    }

    private String[] poolProperties() {
        return properties(HttpPoolApi.class.getPackageName(),
                PREFIX + ".pools.http-pool.type=http-client5",
                PREFIX + ".pools.okhttp-pool.type=okhttp",
                PREFIX + ".pools.shared-pool.type=okhttp");
    }

    private String[] properties(String basePackage, String... extra) {
        String[] base = {
                PREFIX + ".client.base-packages=" + basePackage,
                "sample.remote.timeoutpool.url=http://localhost:" + port
        };
        String[] all = new String[base.length + extra.length];
        System.arraycopy(base, 0, all, 0, base.length);
        System.arraycopy(extra, 0, all, base.length, extra.length);
        return all;
    }

    private void respond(com.sun.net.httpserver.HttpExchange exchange, String content) throws IOException {
        if ("/slow".equals(exchange.getRequestURI().getPath())) {
            try {
                Thread.sleep(300);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }
        byte[] body = content.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }
}
