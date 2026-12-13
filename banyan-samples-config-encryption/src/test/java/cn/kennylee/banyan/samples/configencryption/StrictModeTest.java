package cn.kennylee.banyan.samples.configencryption;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 严格模式：默认关闭；开启后必须能取到密钥，敏感键明文只告警。
 *
 * <p>用于生产等需要提醒的环境——它不阻断启动，只让「配置里还有明文凭证」这件事
 * 在日志里看得见。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
@ExtendWith(OutputCaptureExtension.class)
class StrictModeTest {

    /** 密钥系统属性名。 */
    private static final String PASSWORD_PROPERTY = "banyan.encrypt.password";

    /** 严格模式开关。 */
    private static final String STRICT = "banyan.spring.config-encryption.strict";

    @AfterEach
    void clearKey() {
        System.clearProperty(PASSWORD_PROPERTY);
    }

    /** 开启后缺密钥：启动失败。 */
    @Test
    void failsWithoutKeyWhenStrict() {
        // given
        SpringApplication application = application("strict-plain", STRICT + "=true");

        // when
        IllegalStateException error = assertThrows(IllegalStateException.class, application::run);

        // then
        assertTrue(error.getMessage().contains("BANYAN_ENCRYPT_PASSWORD"),
                "错误信息应指明密钥来源，实际：" + error.getMessage());
    }

    /** 敏感键是明文：告警但不失败。 */
    @Test
    void warnsOnPlaintextSensitiveKey(CapturedOutput output) {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application("strict-plain", STRICT + "=true");

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            assertEquals("plain-password", context.getEnvironment().getProperty("spring.datasource.password"));
            assertTrue(output.getAll().contains("spring.datasource.password"),
                    "明文敏感键应告警，实际输出：" + output.getAll());
        }
    }

    /** 敏感键已加密：不告警。 */
    @Test
    void doesNotWarnOnEncryptedSensitiveKey(CapturedOutput output) {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application("strict-encrypted", STRICT + "=true");

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            assertEquals("strict-encrypted-value",
                    context.getEnvironment().getProperty("spring.datasource.password"));
            assertFalse(output.getAll().contains("spring.datasource.password"),
                    "已加密的敏感键不应告警，实际输出：" + output.getAll());
        }
    }

    /** 非敏感键：不告警（按点分段精确匹配末段）。 */
    @Test
    void doesNotWarnOnNonSensitiveKey(CapturedOutput output) {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application("strict-non-sensitive", STRICT + "=true");

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            assertEquals("12", context.getEnvironment().getProperty("app.password-policy.min-length"));
            assertFalse(output.getAll().contains("app.password-policy.min-length"),
                    "非敏感键不应告警，实际输出：" + output.getAll());
        }
    }

    /** 默认关闭：明文敏感键不告警。 */
    @Test
    void doesNotWarnWhenStrictDisabled(CapturedOutput output) {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application("strict-plain");

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            assertEquals("plain-password", context.getEnvironment().getProperty("spring.datasource.password"));
            assertFalse(output.getAll().contains("spring.datasource.password"),
                    "严格模式关闭时不应告警，实际输出：" + output.getAll());
        }
    }

    /** 告警不打印明文值。 */
    @Test
    void warningOmitsPlaintextValue(CapturedOutput output) {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application("strict-plain", STRICT + "=true");

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            assertFalse(output.getAll().contains("plain-password"), "告警不应打印明文值");
        }
    }

    /** 构造一个非 Web 的最小应用。 */
    private static SpringApplication application(String configName, String... properties) {
        String[] all = new String[properties.length + 2];
        all[0] = "spring.config.name=" + configName;
        all[1] = "spring.cloud.nacos.config.import-check.enabled=false";
        System.arraycopy(properties, 0, all, 2, properties.length);
        return new SpringApplicationBuilder(ConfigEncryptionSampleApplication.class)
                .web(WebApplicationType.NONE)
                .properties(all)
                .build();
    }
}
