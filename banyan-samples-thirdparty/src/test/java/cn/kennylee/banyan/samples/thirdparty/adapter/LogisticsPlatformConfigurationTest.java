package cn.kennylee.banyan.samples.thirdparty.adapter;

import cn.kennylee.banyan.samples.thirdparty.adapter.logistics.LogisticsAdapter;
import cn.kennylee.banyan.samples.thirdparty.adapter.logistics.LogisticsPlatformConfiguration;

import cn.kennylee.banyan.samples.thirdparty.adapter.logistics.request.ShipmentCreateForm;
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
 * 物流平台客户端装配：令牌鉴权、表单编码与 success 判定。
 *
 * @author kennylee
 * @since 0.1.0
 */
class LogisticsPlatformConfigurationTest extends AbstractEndToEndTest {

    /**
     * 装配自动配置与物流平台配置。
     *
     * @return 上下文运行器
     */
    private static ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ThirdPartyAutoConfiguration.class))
                .withUserConfiguration(LogisticsPlatformConfiguration.class)
                .withPropertyValues(
                        "logistics.platform.base-url=" + baseUrl(),
                        "logistics.platform.api-token=token-demo");
    }

    /** 客户端与适配器都由配置类注册为 bean。 */
    @Test
    void beansAreRegisteredFromConfiguration() {
        runner().run(context -> {
            // when
            ThirdPartyClient client = context.getBean(ThirdPartyClient.class);
            LogisticsAdapter adapter = context.getBean(LogisticsAdapter.class);

            // then
            assertThat(client.name()).isEqualTo("logistics-platform");
            assertThat(adapter).isNotNull();
        });
    }

    /** 请求带上静态令牌。 */
    @Test
    void sendsApiTokenHeader() {
        runner().run(context -> {
            // given
            ThirdPartyClient client = context.getBean(ThirdPartyClient.class);

            // when
            ExchangeResult<String> result = client.executeForText(
                    HttpRequestSpec.post("/fake/logistics/echo").form(
                            new ShipmentCreateForm("O-1", "kenny", "SH").toForm()));

            // then
            assertThat(result.getData().toLowerCase()).contains("\"x-api-token\":\"token-demo\"");
        });
    }

    /** 表单请求体是 urlencoded 键值对，按插入顺序编码。 */
    @Test
    void formBodyIsUrlEncoded() {
        runner().run(context -> {
            // given
            ThirdPartyClient client = context.getBean(ThirdPartyClient.class);

            // when
            ExchangeResult<String> result = client.executeForText(
                    HttpRequestSpec.post("/fake/logistics/echo").form(
                            new ShipmentCreateForm("O-1", "kenny", "SH").toForm()));

            // then
            assertThat(result.getData()).contains("order_no=O-1&receiver=kenny&address=SH");
            assertThat(result.getSnapshot().getRequestHeaders().get("Content-Type"))
                    .containsExactly("application/x-www-form-urlencoded;charset=UTF-8");
        });
    }
}
