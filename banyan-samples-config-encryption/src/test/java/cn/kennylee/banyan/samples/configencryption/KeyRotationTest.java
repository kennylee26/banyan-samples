package cn.kennylee.banyan.samples.configencryption;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 换密钥：三步流程，全程不用停机，密文格式不变。
 *
 * <ol>
 *   <li>加入新密钥，把旧密钥移入 {@code previous-password-envs}；</li>
 *   <li>重新生成密文并更新配置；</li>
 *   <li>从 {@code previous-password-envs} 移除旧密钥。</li>
 * </ol>
 *
 * <p>旧密钥列表里只写环境变量名，密钥值从不经过配置文件。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
class KeyRotationTest {

    /** 密钥系统属性名。 */
    private static final String PASSWORD_PROPERTY = "banyan.encrypt.password";

    /** 旧密钥的环境变量名。 */
    private static final String OLD_ENV_NAME = "BANYAN_ENCRYPT_PASSWORD_OLD";

    /** 旧密钥环境变量名列表的配置键。 */
    private static final String PREVIOUS_ENVS = "banyan.spring.config-encryption.previous-password-envs[0]";

    /** 解密后的明文。 */
    private static final String PLAINTEXT = "rotated-secret-value";

    @AfterEach
    void clearKeys() {
        System.clearProperty(PASSWORD_PROPERTY);
    }

    /** 第一步：旧密钥在列表里，旧密文仍能解出。 */
    @Test
    void previousKeyDecryptsOldCiphertext() {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application("rotation-old-ciphertext", PREVIOUS_ENVS + "=" + OLD_ENV_NAME);

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            assertEquals(PLAINTEXT, context.getEnvironment().getProperty("sample.rotated.secret"));
        }
    }

    /** 第二步：用新密钥重新生成密文后，当前密钥一次解出。 */
    @Test
    void currentKeyDecryptsNewCiphertext() {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application("rotation-new-ciphertext");

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            assertEquals(PLAINTEXT, context.getEnvironment().getProperty("sample.rotated.secret"));
        }
    }

    /** 第三步：旧密钥已从列表移除，旧密文启动失败。 */
    @Test
    void oldCiphertextFailsAfterPreviousKeyRemoved() {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application("rotation-old-ciphertext");

        // when
        assertThrows(IllegalArgumentException.class, application::run);
    }

    /** 旧密钥列表里写的是环境变量名，不是密钥值。 */
    @Test
    void previousListHoldsNamesOnly() {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application("rotation-old-ciphertext", PREVIOUS_ENVS + "=" + OLD_ENV_NAME);

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            String configured = context.getEnvironment()
                    .getProperty("banyan.spring.config-encryption.previous-password-envs[0]");
            assertEquals(OLD_ENV_NAME, configured);
            assertFalse(configured.contains(SampleKeys.OLD), "配置里不应出现密钥值");
        }
    }

    /** 旧密钥环境变量未设置时被忽略，不影响当前密钥解密。 */
    @Test
    void missingPreviousKeyIsIgnored() {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application("rotation-new-ciphertext", PREVIOUS_ENVS + "=NOT_SET_ENV");

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            assertEquals(PLAINTEXT, context.getEnvironment().getProperty("sample.rotated.secret"));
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
