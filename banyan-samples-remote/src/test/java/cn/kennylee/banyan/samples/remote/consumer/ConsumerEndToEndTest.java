package cn.kennylee.banyan.samples.remote.consumer;

import cn.kennylee.banyan.remote.RemoteClientConfig;
import cn.kennylee.banyan.remote.ServiceKey;
import cn.kennylee.banyan.remote.feign.autoconfigure.RemoteFeignAutoConfiguration;
import cn.kennylee.banyan.samples.remote.api.EchoReq;
import cn.kennylee.banyan.samples.remote.api.RemoteSampleApi;
import cn.kennylee.banyan.samples.remote.fixtures.autonamed.AutoNamedSampleApi;
import cn.kennylee.banyan.samples.remote.fixtures.configured.ConfiguredSampleApi;
import cn.kennylee.banyan.samples.remote.provider.ProviderApplication;
import feign.FeignException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 调用端到端：真实启动服务端应用，Feign 客户端通过 HTTP 调用自动生成的 controller。
 *
 * @author kennylee
 * @since 0.1.0
 */
class ConsumerEndToEndTest {

    private static final String PREFIX = RemoteClientConfig.PREFIX;

    private static final String API_PACKAGE = "cn.kennylee.banyan.samples.remote.api";

    private static ConfigurableApplicationContext provider;

    private static int port;

    @BeforeAll
    static void startProvider() {
        provider = new SpringApplicationBuilder(ProviderApplication.class)
                .run("--spring.profiles.active=server", "--server.port=0");
        port = Integer.parseInt(provider.getEnvironment().getProperty("local.server.port"));
    }

    @AfterAll
    static void stopProvider() {
        if (provider != null) {
            provider.close();
        }
    }

    /**
     * 调用端调用自动生成的服务端入口。
     */
    @Test
    void callsGeneratedController() {
        consumer().run(context -> {
            RemoteSampleApi api = context.getBean(RemoteSampleApi.class);
            assertThat(api.echo(new EchoReq("hello")).message()).isEqualTo("impl:hello");
        });
    }

    /**
     * 校验通过时正常返回。
     */
    @Test
    void passesValidation() {
        consumer().run(context -> {
            RemoteSampleApi api = context.getBean(RemoteSampleApi.class);
            assertThat(api.validated(new EchoReq("hello"))).isEqualTo("ok:hello");
        });
    }

    /**
     * 校验不通过时服务端返回 400，客户端收到 FeignException。
     */
    @Test
    void rejectsInvalidBody() {
        consumer().run(context -> {
            RemoteSampleApi api = context.getBean(RemoteSampleApi.class);
            assertThatThrownBy(() -> api.validated(new EchoReq("")))
                    .isInstanceOf(FeignException.class)
                    .satisfies(exception -> assertThat(((FeignException) exception).status()).isEqualTo(400));
        });
    }

    /**
     * 场景 3：自动命名按包名截取服务名后调用成功。
     */
    @Test
    void callsWithDerivedServiceName() {
        consumer(AutoNamedSampleApi.class.getPackageName(), PREFIX + ".auto-name=true",
                PREFIX + ".service-name-depth=6")
                .run(context -> {
                    AutoNamedSampleApi api = context.getBean(AutoNamedSampleApi.class);
                    assertThat(api.echo(new EchoReq("derived")).message()).isEqualTo("impl:derived");
                });
    }

    /**
     * 场景 4：按服务配置改写服务名与地址后调用成功。
     */
    @Test
    void callsWithConfiguredService() {
        String key = ServiceKey.of(ConfiguredSampleApi.class.getPackageName(), 6);
        consumer(ConfiguredSampleApi.class.getPackageName(), PREFIX + ".auto-name=true",
                PREFIX + ".service-name-depth=6", PREFIX + ".services." + key + ".name=remote-sample",
                PREFIX + ".services." + key + ".url=http://localhost:" + port)
                .run(context -> {
                    ConfiguredSampleApi api = context.getBean(ConfiguredSampleApi.class);
                    assertThat(api.echo(new EchoReq("configured")).message()).isEqualTo("impl:configured");
                });
    }

    private ApplicationContextRunner consumer() {
        return consumer(API_PACKAGE);
    }

    private ApplicationContextRunner consumer(String packages, String... extra) {
        List<String> properties = new ArrayList<>(List.of(
                PREFIX + ".client.base-packages=" + packages,
                "sample.remote.url=http://localhost:" + port));
        properties.addAll(List.of(extra));
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(RemoteFeignAutoConfiguration.class,
                        HttpMessageConvertersAutoConfiguration.class,
                        FeignAutoConfiguration.class))
                .withPropertyValues(properties.toArray(String[]::new));
    }
}
