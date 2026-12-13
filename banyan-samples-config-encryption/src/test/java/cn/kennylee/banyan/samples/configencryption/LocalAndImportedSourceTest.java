package cn.kennylee.banyan.samples.configencryption;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 不依赖 Docker 的两条路径：本地配置文件与 spring.config.import 导入的配置源。
 *
 * <p>密钥通过系统属性注入——按设计密钥绝不从 Environment 读，
 * 所以不能用 {@code @SpringBootTest(properties = ...)} 传密钥。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.cloud.nacos.config.import-check.enabled=false")
class LocalAndImportedSourceTest {

    /** 样例密钥：只用于演示，随仓库公开，不用于任何真实环境。 */
    private static final String SAMPLE_SECRET = "sample-only-key-not-for-production-9f3a7c";

    /** 密钥系统属性名。 */
    private static final String PASSWORD_PROPERTY = "banyan.encrypt.password";

    @BeforeAll
    static void setKey() {
        System.setProperty(PASSWORD_PROPERTY, SAMPLE_SECRET);
    }

    @AfterAll
    static void clearKey() {
        System.clearProperty(PASSWORD_PROPERTY);
    }

    /** 本地配置文件里的密文。 */
    @Value("${sample.local.secret}")
    private String localSecret;

    /** 本地配置文件里的明文。 */
    @Value("${sample.local.plain}")
    private String localPlain;

    /** 导入配置源里的密文。 */
    @Value("${sample.imported.secret}")
    private String importedSecret;

    /** 本地配置文件里的密文被解密。 */
    @Test
    void decryptsLocalConfigurationFile() {
        // when
        String value = localSecret;

        // then
        assertEquals("local-secret-value", value);
    }

    /** 明文原样透传。 */
    @Test
    void passesThroughPlaintext() {
        // when
        String value = localPlain;

        // then
        assertEquals("plain-value", value);
    }

    /** spring.config.import 导入的配置源里的密文被解密。 */
    @Test
    void decryptsImportedConfigurationSource() {
        // when
        String value = importedSecret;

        // then
        assertEquals("imported-secret-value", value);
    }
}
