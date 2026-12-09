package cn.kennylee.banyan.samples.thirdparty.adapter;

import cn.kennylee.banyan.samples.thirdparty.adapter.order.OrderPlatformConfiguration;
import cn.kennylee.banyan.samples.thirdparty.adapter.logistics.LogisticsPlatformConfiguration;

import cn.kennylee.banyan.samples.thirdparty.adapter.order.OrderAdapter;
import cn.kennylee.banyan.samples.thirdparty.adapter.logistics.LogisticsAdapter;

import cn.kennylee.banyan.samples.thirdparty.adapter.order.request.OrderQueryReq;
import cn.kennylee.banyan.samples.thirdparty.adapter.order.response.OrderView;
import cn.kennylee.banyan.samples.thirdparty.adapter.logistics.response.ShipmentView;
import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.thirdparty.autoconfigure.ThirdPartyAutoConfiguration;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 两个第三方客户端同时存在时的装配：按 bean 名注入，不能按类型猜。
 *
 * @author kennylee
 * @since 0.1.0
 */
class AdapterWiringTest extends AbstractEndToEndTest {

    /** 两个客户端与两个适配器同时装配，各自调用各自的端点。 */
    @Test
    void twoClientsCoexistWithoutAmbiguity() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ThirdPartyAutoConfiguration.class))
                .withUserConfiguration(OrderPlatformConfiguration.class, LogisticsPlatformConfiguration.class)
                .withPropertyValues(
                        "order.platform.base-url=" + baseUrl(),
                        "order.platform.app-key=ak-demo",
                        "order.platform.app-secret=sk-demo",
                        "order.platform.paths.query=/fake/order/query",
                        "order.platform.paths.create=/fake/order/create",
                        "order.platform.paths.cancel=/fake/order/cancel",
                        "order.platform.paths.list=/fake/order/list",
                        "logistics.platform.base-url=" + baseUrl(),
                        "logistics.platform.api-token=token-demo",
                        "logistics.platform.paths.create=/fake/logistics/shipment",
                        "logistics.platform.paths.delete=/fake/logistics/shipment",
                        "logistics.platform.paths.query=/fake/logistics/shipment")
                .run(context -> {
                    // given
                    OrderAdapter orderAdapter = context.getBean(OrderAdapter.class);
                    LogisticsAdapter logisticsAdapter = context.getBean(LogisticsAdapter.class);

                    // when
                    OrderView order = orderAdapter.queryOrder(new OrderQueryReq("X1"));
                    ShipmentView shipment = logisticsAdapter.queryShipment("S2");

                    // then
                    assertThat(context).hasBean("orderPlatformClient");
                    assertThat(context).hasBean("logisticsPlatformClient");
                    assertThat(context.getBeansOfType(ThirdPartyClient.class)).hasSize(2);
                    assertThat(order.getOrderNo()).isEqualTo("X1");
                    assertThat(shipment.getShipmentNo()).isEqualTo("S2");
                    assertThat(shipment.getStatus()).isEqualTo("IN_TRANSIT");
                });
    }
}
