package cn.kennylee.banyan.samples.remote.provider;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 服务端应用：对外提供接口实现，不写 controller。
 *
 * <p>启动参数：{@code --spring.profiles.active=server}。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
@SpringBootApplication(scanBasePackages = {
        "cn.kennylee.banyan.samples.remote.provider",
        "cn.kennylee.banyan.samples.remote.api"
})
public class ProviderApplication {

    /**
     * 启动应用。
     *
     * @param args 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(ProviderApplication.class, args);
    }
}
