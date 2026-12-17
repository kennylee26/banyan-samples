package cn.kennylee.banyan.samples.configencryption;

import cn.kennylee.banyan.commons.crypto.AesGcmConfigCipher;
import cn.kennylee.banyan.commons.crypto.ConfigCipher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.reactive.context.ReactiveWebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Reactive 启动兼容：模拟 Spring Cloud Gateway 的 classpath 与配置条件。
 *
 * <p>样例已有 {@code spring-boot-starter-web}（servlet），测试再引入 webflux：
 * classpath 上 MVC 与 WebFlux 共存时，默认推导为 servlet，必须靠
 * {@code spring.main.web-application-type=reactive} 才能强制响应式——这正是 gateway 的场景。</p>
 *
 * <p>本模块只替换 Environment 里的配置源，不删除、不改名、不改顺序，也不注册 Spring Cloud
 * bootstrap 配置；因此该属性应照常生效；即便属性值本身是密文，也会在 web 类型绑定前解密。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
class ReactiveStartupTest {

    /** 密钥系统属性名。 */
    private static final String PASSWORD_PROPERTY = "banyan.encrypt.password";

    /** Web 应用类型配置键。 */
    private static final String WEB_APPLICATION_TYPE = "spring.main.web-application-type";

    /** 强制响应式 Web 类型。 */
    private static final String REACTIVE = "reactive";

    /** 默认密文信封前缀。 */
    private static final String CIPHER_PREFIX = "BE(";

    @AfterEach
    void clearKey() {
        System.clearProperty(PASSWORD_PROPERTY);
    }

    /** MVC 与 WebFlux 共存时，配置 spring.main.web-application-type=reactive 能启动响应式容器，密文照常解密。 */
    @Test
    void reactivePropertyStartsReactiveContext() {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        SpringApplication application = application(WEB_APPLICATION_TYPE + "=" + REACTIVE);

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            assertReactiveStarted(context);
            assertEquals("local-secret-value", context.getEnvironment().getProperty("sample.local.secret"));
            assertEquals("imported-secret-value", context.getEnvironment().getProperty("sample.imported.secret"));
        }
    }

    /** spring.main.web-application-type 自身写成密文时，解密发生在 web 类型绑定之前。 */
    @Test
    void encryptedWebApplicationTypeIsDecryptedBeforeBinding() {
        // given
        System.setProperty(PASSWORD_PROPERTY, SampleKeys.CURRENT);
        String ciphertext = encrypt(REACTIVE);
        SpringApplication application = application(WEB_APPLICATION_TYPE + "=" + ciphertext);

        // when
        try (ConfigurableApplicationContext context = application.run()) {
            // then
            assertReactiveStarted(context);
            assertEquals("local-secret-value", context.getEnvironment().getProperty("sample.local.secret"));
        }
    }

    /** 用当前密钥把明文加密成默认前缀的信封。 */
    private static String encrypt(String plaintext) {
        ConfigCipher cipher = new AesGcmConfigCipher();
        return CIPHER_PREFIX + cipher.name() + ":" + cipher.encrypt(plaintext, SampleKeys.CURRENT) + ")";
    }

    /** 断言上下文是已启动并监听端口的响应式容器。 */
    private static void assertReactiveStarted(ConfigurableApplicationContext context) {
        ReactiveWebServerApplicationContext reactive =
                assertInstanceOf(ReactiveWebServerApplicationContext.class, context);
        assertTrue(reactive.getWebServer().getPort() > 0, "响应式 Web 服务器应已启动并监听端口");
    }

    /** 构造样例应用，额外禁用 Nacos 导入检查（本用例不拉远程配置）。 */
    private static SpringApplication application(String... properties) {
        String[] all = new String[properties.length + 1];
        all[0] = "spring.cloud.nacos.config.import-check.enabled=false";
        System.arraycopy(properties, 0, all, 1, properties.length);
        return new SpringApplicationBuilder(ConfigEncryptionSampleApplication.class)
                .properties(all)
                .build();
    }
}
