package cn.kennylee.banyan.samples.configencryption;

import cn.kennylee.banyan.commons.crypto.AesGcmConfigCipher;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 真实 Nacos 远程配置：用 Testcontainers 起官方 Nacos 服务端，写入密文后由应用拉取并解密。
 *
 * <p><b>默认不执行。</b>需要显式开启：</p>
 * <pre>
 * mvn -pl banyan-samples-config-encryption test -Dtest=NacosRemoteConfigTest \
 *     -Dbanyan.samples.nacos.enabled=true
 * </pre>
 *
 * <p>两道门：系统属性 opt-in（默认关闭，CI 与没有 Docker 的环境不会跑），
 * 以及 {@code disabledWithoutDocker}（显式开启但没有 Docker 时自动跳过）。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
@Testcontainers(disabledWithoutDocker = true)
@EnabledIfSystemProperty(named = "banyan.samples.nacos.enabled", matches = "true")
class NacosRemoteConfigTest {

    /** 密钥系统属性名。 */
    private static final String PASSWORD_PROPERTY = "banyan.encrypt.password";

    /** 期望解出的明文。 */
    private static final String PLAINTEXT = "nacos-secret-value";

    /** Nacos 容器。 */
    private static final NacosContainer NACOS = new NacosContainer();

    /** 本次运行用的 dataId：随机，避免读到上一次成功拉取的本地快照。 */
    private static final String DATA_ID = "sample-nacos-" + UUID.randomUUID() + ".yaml";

    @BeforeAll
    static void startNacos() throws Exception {
        NACOS.start();
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        NACOS.publish(DATA_ID, nacosConfig());
    }

    @AfterAll
    static void stopNacos() {
        System.clearProperty(PASSWORD_PROPERTY);
        NACOS.stop();
    }

    /** Nacos 远程配置里的密文被解密。 */
    @Test
    void decryptsCiphertextFromNacos() {
        // given
        SpringApplication application = application(DATA_ID);

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            assertEquals(PLAINTEXT, context.getEnvironment().getProperty("sample.nacos.secret"),
                    "Nacos 里的密文必须被解密；服务端不可达时配置会静默为空，所以断言明文而非启动成功");
        }
    }

    /** Nacos 里的明文原样透传。 */
    @Test
    void passesThroughPlaintextFromNacos() {
        // given
        SpringApplication application = application(DATA_ID);

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            assertEquals("nacos-plain-value", context.getEnvironment().getProperty("sample.nacos.plain"));
        }
    }

    /** Nacos 里的密文解密失败时启动失败，不降级为密文原值。 */
    @Test
    void failsWhenNacosCiphertextCannotBeDecrypted() throws Exception {
        // given
        String brokenDataId = "sample-nacos-broken-" + UUID.randomUUID() + ".yaml";
        NACOS.publish(brokenDataId, "sample:\n  nacos:\n    secret: BE(aes-gcm:AAAA)\n");

        // when
        SpringApplication application = application(brokenDataId);

        // then
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, application::run);
        assertTrue(error.getMessage().contains("sample.nacos.secret"),
                "错误信息应点名配置项，实际：" + error.getMessage());
    }

    /** 构造一个从 Nacos 拉指定 dataId 的非 Web 应用。 */
    private static SpringApplication application(String dataId) {
        return new SpringApplicationBuilder(ConfigEncryptionSampleApplication.class)
                .web(WebApplicationType.NONE)
                .properties(
                        "spring.config.name=nacos-host",
                        "spring.cloud.nacos.config.server-addr=127.0.0.1:" + NacosContainer.HTTP_PORT,
                        "spring.config.import=nacos:" + dataId)
                .build();
    }

    /** 写进 Nacos 的配置内容：密文与明文共存。 */
    private static String nacosConfig() {
        String ciphertext = new AesGcmConfigCipher().encrypt(PLAINTEXT, SampleKeys.CURRENT);
        return "sample:\n"
                + "  nacos:\n"
                + "    secret: BE(aes-gcm:" + ciphertext + ")\n"
                + "    plain: nacos-plain-value\n";
    }
}
