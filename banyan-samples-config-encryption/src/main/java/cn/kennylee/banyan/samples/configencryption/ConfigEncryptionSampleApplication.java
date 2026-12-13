package cn.kennylee.banyan.samples.configencryption;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 配置项加密样例应用。
 *
 * <p>同一个进程里验证三条路径：本地配置文件、{@code spring.config.import} 导入的配置源、
 * 真实 Nacos 远程配置。解密由 {@code banyan-spring-config-encryption} 在
 * Environment 装配阶段完成，应用代码只看到明文。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
@SpringBootApplication
public class ConfigEncryptionSampleApplication {

    /**
     * 启动应用。
     *
     * @param args 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(ConfigEncryptionSampleApplication.class, args);
    }
}
