package cn.kennylee.banyan.samples.configencryption;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 总开关与可配置的名字。
 *
 * <p>关闭总开关后不包装任何配置源，密文原样交给应用——这是回滚手段：
 * 紧急情况下不需要改配置或重新部署，只改一个开关。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
class EnabledSwitchTest {

    /** 密钥系统属性名。 */
    private static final String PASSWORD_PROPERTY = "banyan.encrypt.password";

    /** 总开关。 */
    private static final String ENABLED = "banyan.spring.config-encryption.enabled";

    /** 密文前缀。 */
    private static final String PREFIX = "banyan.spring.config-encryption.prefix";

    @AfterEach
    void clearKey() {
        System.clearProperty(PASSWORD_PROPERTY);
    }

    /** 关闭总开关：密文原样交给应用。 */
    @Test
    void disabledLeavesCiphertextUntouched() {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application("switch-ciphertext", ENABLED + "=false");

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            String value = context.getEnvironment().getProperty("sample.local.secret");
            assertNotNull(value);
            assertTrue(value.startsWith("BE("), "关闭后应拿到密文原值，实际：" + value);
        }
    }

    /** 关闭总开关时不需要密钥。 */
    @Test
    void disabledNeedsNoKey() {
        // given
        SpringApplication application = application("switch-ciphertext", ENABLED + "=false");

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            assertEquals("plain-value", context.getEnvironment().getProperty("sample.local.plain"));
        }
    }

    /** 默认开启：密文被解密。 */
    @Test
    void enabledByDefault() {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application("switch-ciphertext");

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            assertEquals("local-secret-value", context.getEnvironment().getProperty("sample.local.secret"));
        }
    }

    /** 自定义前缀：只有新前缀的密文被识别。 */
    @Test
    void customPrefixIsHonoured() {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application("switch-ciphertext", PREFIX + "=SEC(");

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            String value = context.getEnvironment().getProperty("sample.local.secret");
            assertTrue(value.startsWith("BE("),
                    "默认前缀的密文在自定义前缀下不应被识别，实际：" + value);
        }
    }

    /** 自定义前缀下缺密钥：不因默认前缀的密文而失败。 */
    @Test
    void customPrefixDoesNotRequireKey() {
        // given
        SpringApplication application = application("switch-ciphertext", PREFIX + "=SEC(");

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            assertEquals("plain-value", context.getEnvironment().getProperty("sample.local.plain"));
        }
    }

    /** 构造一个非 Web 的最小应用。
     * <p>用独立的配置文件名：主 {@code application.yml} 自带 {@code spring.config.import}，
     * 那条导入的配置源里也有密文，会干扰开关与前缀的验证。</p>
     */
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
