package cn.kennylee.banyan.samples.configencryption;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 失败场景：出现密文而取不到密钥、密钥错误、密文被篡改、算法标识未知，一律启动失败。
 *
 * <p>失败必须是启动失败——应用带着解不开的密文正常启动是最危险的降级。
 * 每个场景都用独立的配置文件名启动，互不干扰。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
class FailureScenariosTest {

    /** 密钥系统属性名。 */
    private static final String PASSWORD_PROPERTY = "banyan.encrypt.password";

    /** 一个与任何密文都不匹配的密钥。 */
    private static final String WRONG_SECRET = "sample-wrong-key-not-matching-any-ciphertext-7d1c";

    /** 出现密文而取不到密钥：启动失败。 */
    @Test
    void failsWithoutKey() {
        // given
        SpringApplication application = application("failure-wrong-key");

        // when
        IllegalStateException error = assertThrows(IllegalStateException.class, application::run);

        // then
        assertTrue(error.getMessage().contains("BANYAN_ENCRYPT_PASSWORD"),
                "错误信息应指明密钥来源，实际：" + error.getMessage());
    }

    /** 密钥错误：启动失败，不降级为密文原值。 */
    @Test
    void failsOnWrongKey() {
        // given
        System.setProperty(PASSWORD_PROPERTY, WRONG_SECRET);
        SpringApplication application = application("failure-wrong-key");

        // when
        assertThrows(IllegalArgumentException.class, application::run);

        // then
        System.clearProperty(PASSWORD_PROPERTY);
    }

    /** 密文被篡改：启动失败。 */
    @Test
    void failsOnTamperedCiphertext() {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application("failure-tampered");

        // when
        assertThrows(IllegalArgumentException.class, application::run);

        // then
        System.clearProperty(PASSWORD_PROPERTY);
    }

    /** 算法标识未知：启动失败。 */
    @Test
    void failsOnUnknownAlgorithm() {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application("failure-unknown-algorithm");

        // when
        assertThrows(IllegalArgumentException.class, application::run);

        // then
        System.clearProperty(PASSWORD_PROPERTY);
    }

    /** 失败信息不泄漏密钥与明文。 */
    @Test
    void failureMessageOmitsSecretAndPlaintext() {
        // given
        System.setProperty(PASSWORD_PROPERTY, WRONG_SECRET);
        SpringApplication application = application("failure-wrong-key");

        // when
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, application::run);

        // then
        assertTrue(!error.getMessage().contains(WRONG_SECRET), "错误信息不应包含密钥");
        assertTrue(!error.getMessage().contains("rotated-secret-value"), "错误信息不应包含明文");
        System.clearProperty(PASSWORD_PROPERTY);
    }

    /** 构造一个非 Web 的最小应用，用指定配置文件名。 */
    private static SpringApplication application(String configName) {
        return new SpringApplicationBuilder(ConfigEncryptionSampleApplication.class)
                .web(WebApplicationType.NONE)
                .properties("spring.config.name=" + configName,
                        "spring.cloud.nacos.config.import-check.enabled=false")
                .build();
    }
}
