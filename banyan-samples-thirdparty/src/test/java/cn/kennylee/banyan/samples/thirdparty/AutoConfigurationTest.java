package cn.kennylee.banyan.samples.thirdparty;

import cn.kennylee.banyan.thirdparty.autoconfigure.ThirdPartyAutoConfiguration;
import cn.kennylee.banyan.thirdparty.autoconfigure.ThirdPartyMissingClassAutoConfiguration;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClientFactory;
import cn.kennylee.banyan.thirdparty.exchange.ExchangeResult;
import cn.kennylee.banyan.thirdparty.exchange.HttpRequestSpec;
import cn.kennylee.banyan.thirdparty.json.ThirdPartyJsonCodec;
import cn.kennylee.banyan.thirdparty.log.ExchangeLogger;
import cn.kennylee.banyan.thirdparty.retry.RetryOperation;
import cn.kennylee.banyan.thirdparty.retry.RetryStrategy;
import cn.kennylee.banyan.thirdparty.transport.ExchangeHttpClient;
import cn.kennylee.banyan.thirdparty.transport.JdkExchangeHttpClient;
import cn.kennylee.banyan.thirdparty.transport.RawResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 自动装配端到端：总开关关闭、自定义 bean 覆盖默认、缺类跳过告警。
 *
 * @author kennylee
 * @since 0.1.0
 */
class AutoConfigurationTest {

    /** 上下文运行器。 */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ThirdPartyAutoConfiguration.class,
                    ThirdPartyMissingClassAutoConfiguration.class));

    /** 正常加载：五个默认 bean 可用。 */
    @Test
    void normalLoadRegistersDefaultBeans() {
        // when
        runner.run(context -> {
            // then
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(ExchangeHttpClient.class);
            assertThat(context).hasSingleBean(RetryStrategy.class);
            assertThat(context).hasSingleBean(ThirdPartyJsonCodec.class);
            assertThat(context).hasSingleBean(ExchangeLogger.class);
            assertThat(context).hasSingleBean(ThirdPartyClientFactory.class);
        });
    }

    /** 默认 bean 是核心模块的实现。 */
    @Test
    void defaultBeansAreCoreImplementations() {
        // when
        runner.run(context -> {
            // then
            assertThat(context.getBean(ExchangeHttpClient.class))
                    .isInstanceOf(JdkExchangeHttpClient.class);
            assertThat(context.getBean(ExchangeLogger.class))
                    .isInstanceOf(cn.kennylee.banyan.thirdparty.log.Slf4jExchangeLogger.class);
        });
    }

    /** 总开关关闭：本模块 bean 不存在，应用正常启动。 */
    @Test
    void disabledSwitchRegistersNoBeans() {
        // when
        runner.withPropertyValues("banyan.thirdparty.enabled=false")
                .run(context -> {
                    // then
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(ExchangeHttpClient.class);
                    assertThat(context).doesNotHaveBean(RetryStrategy.class);
                    assertThat(context).doesNotHaveBean(ThirdPartyJsonCodec.class);
                    assertThat(context).doesNotHaveBean(ExchangeLogger.class);
                    assertThat(context).doesNotHaveBean(ThirdPartyClientFactory.class);
                });
    }

    /** 自定义传输 bean 覆盖默认。 */
    @Test
    void customTransportBeanWins() {
        // when
        runner.withUserConfiguration(CustomTransportConfig.class).run(context -> {
            // then
            assertThat(context).hasSingleBean(ExchangeHttpClient.class);
            assertThat(context.getBean(ExchangeHttpClient.class))
                    .isSameAs(CustomTransportConfig.TRANSPORT);
        });
    }

    /** 自定义重试策略 bean 覆盖默认。 */
    @Test
    void customRetryStrategyBeanWins() {
        // when
        runner.withUserConfiguration(CustomRetryStrategyConfig.class).run(context -> {
            // then
            assertThat(context).hasSingleBean(RetryStrategy.class);
            assertThat(context.getBean(RetryStrategy.class))
                    .isSameAs(CustomRetryStrategyConfig.STRATEGY);
        });
    }

    /** 自定义 JSON 编解码 bean 覆盖默认。 */
    @Test
    void customJsonCodecBeanWins() {
        // when
        runner.withUserConfiguration(CustomJsonCodecConfig.class).run(context -> {
            // then
            assertThat(context).hasSingleBean(ThirdPartyJsonCodec.class);
            assertThat(context.getBean(ThirdPartyJsonCodec.class)).isSameAs(CustomJsonCodecConfig.CODEC);
        });
    }

    /** 自定义日志输出 bean 覆盖默认。 */
    @Test
    void customLoggerBeanWins() {
        // when
        runner.withUserConfiguration(CustomLoggerConfig.class).run(context -> {
            // then
            assertThat(context).hasSingleBean(ExchangeLogger.class);
            assertThat(context.getBean(ExchangeLogger.class)).isSameAs(CustomLoggerConfig.LOGGER);
        });
    }

    /** 缺 Jackson 时跳过装配并告警，应用正常启动。 */
    @Test
    void missingJacksonSkipsAssembly() {
        // when
        runner.withClassLoader(new FilteredClassLoader("com.fasterxml.jackson.databind.ObjectMapper"))
                .run(context -> {
                    // then
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(ThirdPartyJsonCodec.class);
                    assertThat(context).doesNotHaveBean(ThirdPartyClientFactory.class);
                    assertThat(context.getStartupFailure()).isNull();
                });
    }

    /** 配置非法时启动失败。 */
    @Test
    void invalidConfigurationFailsStartup() {
        // when
        runner.withPropertyValues("banyan.thirdparty.read-timeout=-1s")
                .run(context -> {
                    // then
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseInstanceOf(IllegalArgumentException.class);
                });
    }

    /** 配置项默认值生效：客户端未设超时取默认值。 */
    @Test
    void clientUsesConfiguredDefaults() {
        // given
        java.util.concurrent.atomic.AtomicReference<java.time.Duration> seenTimeout =
                new java.util.concurrent.atomic.AtomicReference<>();
        runner.withPropertyValues("banyan.thirdparty.read-timeout=7s")
                .withUserConfiguration(InspectingTransportConfig.class)
                .run(context -> {
                    ThirdPartyClientFactory factory = context.getBean(ThirdPartyClientFactory.class);
                    ThirdPartyClient client = factory.builder("fake")
                            .baseUrl("http://127.0.0.1:1")
                            .transport(request -> {
                                seenTimeout.set(request.getReadTimeout());
                                return RawResponse.builder().status(200)
                                        .body("{}".getBytes(StandardCharsets.UTF_8)).build();
                            })
                            .build();

                    // when
                    client.execute(HttpRequestSpec.get("/a"), String.class);

                    // then
                    assertThat(seenTimeout.get()).isEqualTo(java.time.Duration.ofSeconds(7));
                });
    }

    /** 客户端显式设置覆盖配置默认值。 */
    @Test
    void clientSettingOverridesDefault() {
        // given
        java.util.concurrent.atomic.AtomicReference<java.time.Duration> seenTimeout =
                new java.util.concurrent.atomic.AtomicReference<>();
        runner.withPropertyValues("banyan.thirdparty.read-timeout=7s")
                .run(context -> {
                    ThirdPartyClientFactory factory = context.getBean(ThirdPartyClientFactory.class);
                    ThirdPartyClient client = factory.builder("fake")
                            .baseUrl("http://127.0.0.1:1")
                            .readTimeout(java.time.Duration.ofSeconds(2))
                            .transport(request -> {
                                seenTimeout.set(request.getReadTimeout());
                                return RawResponse.builder().status(200)
                                        .body("{}".getBytes(StandardCharsets.UTF_8)).build();
                            })
                            .build();

                    // when
                    client.execute(HttpRequestSpec.get("/a"), String.class);

                    // then
                    assertThat(seenTimeout.get()).isEqualTo(java.time.Duration.ofSeconds(2));
                });
    }

    /** 工厂构造的客户端用默认 JSON 编解码。 */
    @Test
    void factoryBuildsClientWithDefaultCodec() {
        // given
        runner.run(context -> {
            ThirdPartyClientFactory factory = context.getBean(ThirdPartyClientFactory.class);
            ThirdPartyClient client = factory.builder("fake")
                    .baseUrl("http://127.0.0.1:1")
                    .transport(request -> RawResponse.builder()
                            .status(200)
                            .headers(Map.of("Content-Type", java.util.List.of("application/json")))
                            .body("{\"orderNo\":\"X1\"}".getBytes(StandardCharsets.UTF_8))
                            .build())
                    .build();

            // when
            ExchangeResult<Map> result = client.execute(HttpRequestSpec.get("/a"), Map.class);

            // then
            assertThat(result.getData()).containsEntry("orderNo", "X1");
        });
    }

    /** 自定义传输配置。 */
    @Configuration(proxyBeanMethods = false)
    static class CustomTransportConfig {

        /** 自定义传输实例。 */
        static final ExchangeHttpClient TRANSPORT = request -> RawResponse.builder()
                .status(200)
                .body("{}".getBytes(StandardCharsets.UTF_8))
                .build();

        /**
         * 注册自定义传输。
         *
         * @return 自定义传输
         */
        @Bean
        ExchangeHttpClient customTransport() {
            return TRANSPORT;
        }
    }

    /** 自定义重试策略配置。 */
    @Configuration(proxyBeanMethods = false)
    static class CustomRetryStrategyConfig {

        /** 自定义策略实例。 */
        static final RetryStrategy<Object> STRATEGY = RetryOperation::attempt;

        /**
         * 注册自定义重试策略。
         *
         * @return 自定义策略
         */
        @Bean
        RetryStrategy<Object> customRetryStrategy() {
            return STRATEGY;
        }
    }

    /** 自定义 JSON 编解码配置。 */
    @Configuration(proxyBeanMethods = false)
    static class CustomJsonCodecConfig {

        /** 自定义编解码实例。 */
        static final ThirdPartyJsonCodec CODEC = new ThirdPartyJsonCodec() {
            @Override
            public String toJson(Object value) {
                return "{}";
            }

            @Override
            public <T> T fromJson(String json, Class<T> type) {
                return null;
            }

            @Override
            public <T> T fromJson(String json,
                                  cn.kennylee.banyan.thirdparty.json.TypeReference<T> type) {
                return null;
            }
        };

        /**
         * 注册自定义编解码。
         *
         * @return 自定义编解码
         */
        @Bean
        ThirdPartyJsonCodec customJsonCodec() {
            return CODEC;
        }
    }

    /** 自定义日志输出配置。 */
    @Configuration(proxyBeanMethods = false)
    static class CustomLoggerConfig {

        /** 自定义日志输出实例。 */
        static final ExchangeLogger LOGGER = (level, category, message) -> {
        };

        /**
         * 注册自定义日志输出。
         *
         * @return 自定义日志输出
         */
        @Bean
        ExchangeLogger customLogger() {
            return LOGGER;
        }
    }

    /** 观察用传输配置。 */
    @Configuration(proxyBeanMethods = false)
    static class InspectingTransportConfig {

        /**
         * 注册观察用传输。
         *
         * @return 传输实现
         */
        @Bean
        ExchangeHttpClient inspectingTransport() {
            return request -> RawResponse.builder()
                    .status(200)
                    .body("{}".getBytes(StandardCharsets.UTF_8))
                    .build();
        }
    }
}
