package cn.kennylee.banyan.samples.thirdparty.adapter;

import cn.kennylee.banyan.samples.thirdparty.adapter.order.OrderAdapter;
import cn.kennylee.banyan.samples.thirdparty.adapter.order.OrderPlatformConfiguration;

import cn.kennylee.banyan.samples.thirdparty.adapter.order.request.CreateOrderReq;
import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.thirdparty.autoconfigure.ThirdPartyAutoConfiguration;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.exchange.ExchangeResult;
import cn.kennylee.banyan.thirdparty.exchange.HttpRequestSpec;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 客户端装配样例：域名、密钥、签名与 JSON 约定都在配置类里声明一次，
 * 由 Spring 装配后注入适配器。
 *
 * @author kennylee
 * @since 0.1.0
 */
class OrderPlatformConfigurationTest extends AbstractEndToEndTest {

    /**
     * 装配自动配置与订单平台配置。
     *
     * @return 上下文运行器
     */
    private static ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ThirdPartyAutoConfiguration.class))
                .withUserConfiguration(OrderPlatformConfiguration.class)
                .withPropertyValues(
                        "order.platform.base-url=" + baseUrl(),
                        "order.platform.app-key=ak-demo",
                        "order.platform.app-secret=sk-demo");
    }

    /** 客户端与适配器都由配置类注册为 bean。 */
    @Test
    void beansAreRegisteredFromConfiguration() {
        runner().run(context -> {
            // when
            ThirdPartyClient client = context.getBean(ThirdPartyClient.class);
            OrderAdapter adapter = context.getBean(OrderAdapter.class);

            // then
            assertThat(client.name()).isEqualTo("order-platform");
            assertThat(adapter).isNotNull();
        });
    }

    /** 请求带上 appKey、时间戳与签名。 */
    @Test
    void sendsAppKeyTimestampAndSignature() {
        runner().run(context -> {
            // given
            ThirdPartyClient client = context.getBean(ThirdPartyClient.class);

            // when
            ExchangeResult<String> result = client.executeForText(
                    HttpRequestSpec.post("/fake/echo").body(new CreateOrderReq("SKU-1", 2)));

            // then
            String text = result.getData().toLowerCase();
            assertThat(text).contains("\"x-app-key\":\"ak-demo\"");
            assertThat(text).containsPattern("\"x-sign\":\"[0-9a-f]{64}\"");
            assertThat(text).containsPattern("\"x-timestamp\":\"\\d{13}\"");
        });
    }

    /** 入参用 Java 驼峰，JSON 报文按该平台要求转下划线。 */
    @Test
    void jsonBodyUsesUnderlineNaming() {
        runner().run(context -> {
            // given
            ThirdPartyClient client = context.getBean(ThirdPartyClient.class);

            // when
            ExchangeResult<String> result = client.executeForText(
                    HttpRequestSpec.post("/fake/echo").body(new CreateOrderReq("SKU-1", 2)));

            // then
            assertThat(result.getData()).contains("sku_id", "SKU-1", "quantity");
            assertThat(result.getData()).doesNotContain("skuId");
        });
    }

    /** appSecret 只用于本地签名，绝不出现在请求里。 */
    @Test
    void secretIsNeverSent() {
        runner().run(context -> {
            // given
            ThirdPartyClient client = context.getBean(ThirdPartyClient.class);

            // when
            ExchangeResult<String> result = client.executeForText(
                    HttpRequestSpec.post("/fake/echo").body(new CreateOrderReq("SKU-1", 2)));

            // then
            assertThat(result.getData()).doesNotContain("sk-demo");
        });
    }
}
