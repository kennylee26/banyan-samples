package cn.kennylee.banyan.samples.thirdparty.adapter;

import cn.kennylee.banyan.samples.thirdparty.adapter.order.OrderAdapter;
import cn.kennylee.banyan.samples.thirdparty.adapter.order.OrderPlatformConfiguration;

import cn.kennylee.banyan.samples.thirdparty.adapter.order.OrderBizException;
import cn.kennylee.banyan.samples.thirdparty.adapter.order.OrderResultUnknownException;
import cn.kennylee.banyan.samples.thirdparty.adapter.order.request.CancelOrderReq;
import cn.kennylee.banyan.samples.thirdparty.adapter.order.request.CreateOrderReq;
import cn.kennylee.banyan.samples.thirdparty.adapter.order.request.OrderListQuery;
import cn.kennylee.banyan.samples.thirdparty.adapter.order.request.OrderQueryReq;
import cn.kennylee.banyan.samples.thirdparty.adapter.order.response.OrderView;
import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.thirdparty.autoconfigure.ThirdPartyAutoConfiguration;
import cn.kennylee.banyan.thirdparty.exchange.ExchangeResult;
import cn.kennylee.banyan.thirdparty.failure.FailureCategory;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 适配器样例：配置类装配客户端与适配器，业务方法覆盖 POST JSON、GET 查询参数与失败翻译。
 *
 * @author kennylee
 * @since 0.1.0
 */
class OrderAdapterTest extends AbstractEndToEndTest {

    /**
     * 用假第三方地址与演示密钥装配配置类。
     *
     * @param queryPath 订单查询路径，便于切换正常与失败端点
     * @return 上下文运行器
     */
    private static ApplicationContextRunner runner(String queryPath) {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ThirdPartyAutoConfiguration.class))
                .withUserConfiguration(OrderPlatformConfiguration.class)
                .withPropertyValues(
                        "order.platform.base-url=" + baseUrl(),
                        "order.platform.app-key=ak-demo",
                        "order.platform.app-secret=sk-demo",
                        "order.platform.paths.query=" + queryPath,
                        "order.platform.paths.create=/fake/order/create",
                        "order.platform.paths.submit=/fake/order/submit",
                        "order.platform.paths.cancel=/fake/order/cancel",
                        "order.platform.paths.list=/fake/order/list");
    }

    /** 查询订单：入参是请求对象，返回业务视图。 */
    @Test
    void queryOrderReturnsBusinessView() {
        runner("/fake/order/query").run(context -> {
            // given
            OrderAdapter adapter = context.getBean(OrderAdapter.class);

            // when
            OrderView order = adapter.queryOrder(new OrderQueryReq("X1"));

            // then
            assertThat(order.getOrderNo()).isEqualTo("X1");
            assertThat(order.getAmount()).isEqualTo(100);
        });
    }

    /** 查询订单时也能取到原始报文。 */
    @Test
    void snapshotAvailableOnSuccess() {
        runner("/fake/order/query").run(context -> {
            // given
            OrderAdapter adapter = context.getBean(OrderAdapter.class);

            // when
            ExchangeResult<OrderView> result = adapter.queryOrderWithSnapshot(new OrderQueryReq("X2"));

            // then
            assertThat(result.getSnapshot().getMethod()).isEqualTo("POST");
            assertThat(result.getSnapshot().getRequestBody()).contains("\"order_no\":\"X2\"");
            assertThat(result.getSnapshot().getResponseBody()).contains("\"order_no\":\"X1\"");
            assertThat(result.getSnapshot().getDurationMillis()).isGreaterThanOrEqualTo(0L);
        });
    }

    /** 创建订单：POST JSON 请求体。 */
    @Test
    void createOrderPostsJsonBody() {
        runner("/fake/order/query").run(context -> {
            // given
            OrderAdapter adapter = context.getBean(OrderAdapter.class);
            CreateOrderReq request = new CreateOrderReq("SKU-1", 2);
            request.setRemark("测试下单");

            // when
            OrderView order = adapter.createOrder(request);

            // then
            assertThat(order.getOrderNo()).isEqualTo("NEW-1");
            assertThat(order.getAmount()).isEqualTo(200);
        });
    }

    /** 提交订单：写接口关闭普通重试，调用正常完成。 */
    @Test
    void submitOrderSendsRequest() {
        runner("/fake/order/query").run(context -> {
            // given
            OrderAdapter adapter = context.getBean(OrderAdapter.class);

            // when
            OrderView order = adapter.submitOrder(new CreateOrderReq("SKU-2", 1));

            // then
            assertThat(order.getOrderNo()).isEqualTo("SUB-1");
            assertThat(order.getAmount()).isEqualTo(300);
        });
    }

    /** 查询列表：GET 查询参数，返回带泛型参数的列表。 */
    @Test
    void listOrdersUsesQueryParams() {
        runner("/fake/order/query").run(context -> {
            // given
            OrderAdapter adapter = context.getBean(OrderAdapter.class);

            // when
            List<OrderView> orders = adapter.listOrders(new OrderListQuery("PAID", 1, 10));

            // then
            assertThat(orders).extracting(OrderView::getOrderNo).containsExactly("X1", "X2");
            assertThat(orders.get(1).getAmount()).isEqualTo(120);
        });
    }

    /** 取消订单：写操作不可降级，调用成功即可。 */
    @Test
    void cancelOrderSendsRequest() {
        runner("/fake/order/query").run(context -> {
            // given
            OrderAdapter adapter = context.getBean(OrderAdapter.class);

            // when
            Map<String, Object> receipt = adapter.cancelOrder(new CancelOrderReq("X1", "用户取消"));

            // then
            assertThat(receipt).containsEntry("cancelled", true);
        });
    }

    /** 业务失败：翻译成应用自己的业务异常，第三方码原样保留。 */
    @Test
    void businessFailureBecomesAdapterException() {
        runner("/fake/biz-fail").run(context -> {
            // given
            OrderAdapter adapter = context.getBean(OrderAdapter.class);

            // when
            assertThatThrownBy(() -> adapter.queryOrder(new OrderQueryReq("X1")))
                    .isInstanceOf(OrderBizException.class)
                    .satisfies(e -> {
                        OrderBizException exception = (OrderBizException) e;
                        assertThat(exception.getVendorCode()).isEqualTo("1001");
                        assertThat(exception.getVendorMessage()).isEqualTo("余额不足");
                        assertThat(exception.getSnapshot().getStatus()).isEqualTo(200);
                    });
        });
    }

    /** 服务器失败：翻译成「结果未知」，调用方不能当作没发生直接重发。 */
    @Test
    void serverFailureBecomesResultUnknown() {
        runner("/fake/server-fail").run(context -> {
            // given
            OrderAdapter adapter = context.getBean(OrderAdapter.class);

            // when
            assertThatThrownBy(() -> adapter.queryOrder(new OrderQueryReq("X1")))
                    .isInstanceOf(OrderResultUnknownException.class)
                    .satisfies(e -> {
                        OrderResultUnknownException exception = (OrderResultUnknownException) e;
                        assertThat(exception.getCategory()).isEqualTo(FailureCategory.HTTP_STATUS);
                        assertThat(exception.getSnapshot().getStatus()).isEqualTo(500);
                    });
        });
    }

    /** 连接失败也是结果未知：快照状态码为 0，可据此区分「没发出去」与「发出去没回应」。 */
    @Test
    void transportFailureBecomesResultUnknown() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ThirdPartyAutoConfiguration.class))
                .withUserConfiguration(OrderPlatformConfiguration.class)
                .withPropertyValues(
                        "order.platform.base-url=http://127.0.0.1:1",
                        "order.platform.app-key=ak-demo",
                        "order.platform.app-secret=sk-demo",
                        "order.platform.paths.query=/never")
                .run(context -> {
                    // given
                    OrderAdapter adapter = context.getBean(OrderAdapter.class);

                    // when
                    assertThatThrownBy(() -> adapter.queryOrder(new OrderQueryReq("X1")))
                            .isInstanceOf(OrderResultUnknownException.class)
                            .satisfies(e -> {
                                OrderResultUnknownException exception = (OrderResultUnknownException) e;
                                assertThat(exception.getCategory()).isEqualTo(FailureCategory.TRANSPORT);
                                assertThat(exception.getSnapshot().getStatus()).isZero();
                            });
                });
    }
}
