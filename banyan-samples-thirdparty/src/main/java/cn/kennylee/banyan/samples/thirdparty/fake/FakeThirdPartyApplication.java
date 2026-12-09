package cn.kennylee.banyan.samples.thirdparty.fake;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 假第三方服务端：提供可控端点，供客户端样例验证完整链路。
 *
 * <p>端点清单见 {@link FakeThirdPartyController}。随机端口启动，
 * 由测试用 {@code SpringApplicationBuilder} 拉起。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
@SpringBootApplication(scanBasePackages = "cn.kennylee.banyan.samples.thirdparty.fake")
public class FakeThirdPartyApplication {

    /**
     * 启动应用。
     *
     * @param args 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(FakeThirdPartyApplication.class, args);
    }
}
