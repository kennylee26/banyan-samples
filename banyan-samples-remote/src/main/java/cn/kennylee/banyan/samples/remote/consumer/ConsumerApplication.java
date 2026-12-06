package cn.kennylee.banyan.samples.remote.consumer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 调用端应用：只注册远程客户端。
 *
 * <p>启动参数：{@code --spring.profiles.active=consumer}。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
@SpringBootApplication(scanBasePackages = {
        "cn.kennylee.banyan.samples.remote.consumer",
        "cn.kennylee.banyan.samples.remote.api"
})
public class ConsumerApplication {

    /**
     * 启动应用。
     *
     * @param args 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(ConsumerApplication.class, args);
    }
}
