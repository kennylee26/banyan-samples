package cn.kennylee.banyan.samples.remote.consumer;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import cn.kennylee.banyan.remote.RemoteClientConfig;
import cn.kennylee.banyan.remote.ServiceKey;
import cn.kennylee.banyan.remote.feign.autoconfigure.RemoteFeignAutoConfiguration;
import cn.kennylee.banyan.remote.feign.client.RemoteClientRegistrar;
import cn.kennylee.banyan.samples.remote.api.RemoteSampleApi;
import cn.kennylee.banyan.samples.remote.fixtures.autonamed.AutoNamedSampleApi;
import cn.kennylee.banyan.samples.remote.fixtures.configured.ConfiguredSampleApi;
import cn.kennylee.banyan.samples.remote.fixtures.forced.ClientForcedSampleApi;
import cn.kennylee.banyan.samples.remote.fixtures.unnamed.UnnamedSampleApi;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 服务名的两种模式、按服务配置、注解优先级与三态开关。
 *
 * @author kennylee
 * @since 0.1.0
 */
class ConsumerNameModesTest {

    private static final String PREFIX = RemoteClientConfig.PREFIX;

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(RemoteFeignAutoConfiguration.class,
                    FeignAutoConfiguration.class));

    /**
     * 手动模式：未填写 name 时启动失败。
     */
    @Test
    void failsWhenNameMissingInManualMode() {
        runner.withPropertyValues(packages(UnnamedSampleApi.class)).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .hasStackTraceContaining("does not declare a name")
                    .hasStackTraceContaining("auto-name");
        });
    }

    /**
     * 自动模式：按包名截取服务名。
     */
    @Test
    void derivesNameFromPackage() {
        // given
        List<ILoggingEvent> events = new ArrayList<>();
        String expected = ServiceKey.of(AutoNamedSampleApi.class.getPackageName(), 6);

        // when
        runWithLogs(events, packages(AutoNamedSampleApi.class), PREFIX + ".auto-name=true",
                PREFIX + ".service-name-depth=6");

        // then
        assertTrue(hasLog(events, "name=" + expected));
        assertTrue(hasLog(events, "nameSource=PACKAGE"));
    }

    /**
     * 自动模式：按服务配置覆盖名称。
     */
    @Test
    void usesConfiguredServiceName() {
        // given
        List<ILoggingEvent> events = new ArrayList<>();
        String key = ServiceKey.of(ConfiguredSampleApi.class.getPackageName(), 6);

        // when
        runWithLogs(events, packages(ConfiguredSampleApi.class), PREFIX + ".auto-name=true",
                PREFIX + ".service-name-depth=6", PREFIX + ".services." + key + ".name=remote-sample",
                PREFIX + ".services." + key + ".url=http://configured.example:18769");

        // then
        assertTrue(hasLog(events, "name=remote-sample"));
        assertTrue(hasLog(events, "url=http://configured.example:18769"));
        assertTrue(hasLog(events, "nameSource=YAML"));
    }

    /**
     * 自动模式：注解显式填写的 name 优先。
     */
    @Test
    void keepsExplicitNameInAutoMode() {
        // given
        List<ILoggingEvent> events = new ArrayList<>();

        // when
        runWithLogs(events, packages(RemoteSampleApi.class), PREFIX + ".auto-name=true",
                PREFIX + ".service-name-depth=6");

        // then
        assertTrue(hasLog(events, "name=remote-sample"));
        assertTrue(hasLog(events, "nameSource=ANNOTATION"));
    }

    /**
     * 注解 client = ENABLED 优先于 yaml 关闭。
     */
    @Test
    void annotationOverridesClientSwitch() {
        runner.withPropertyValues(packages(ClientForcedSampleApi.class), PREFIX + ".client.enabled=false")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasBean(beanName(ClientForcedSampleApi.class));
                });
    }

    private void runWithLogs(List<ILoggingEvent> events, String... properties) {
        Logger logger = (Logger) LoggerFactory.getLogger(RemoteClientRegistrar.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            runner.withPropertyValues(properties).run(context -> {
                assertThat(context).hasNotFailed();
                events.addAll(appender.list);
            });
        } finally {
            logger.detachAppender(appender);
        }
    }

    private boolean hasLog(List<ILoggingEvent> events, String fragment) {
        return events.stream().anyMatch(event -> event.getFormattedMessage().contains(fragment));
    }

    private String packages(Class<?>... types) {
        Set<String> packages = new java.util.LinkedHashSet<>();
        for (Class<?> type : types) {
            packages.add(type.getPackageName());
        }
        return PREFIX + ".client.base-packages=" + String.join(",", packages);
    }

    private static String beanName(Class<?> type) {
        return type.getName();
    }
}
