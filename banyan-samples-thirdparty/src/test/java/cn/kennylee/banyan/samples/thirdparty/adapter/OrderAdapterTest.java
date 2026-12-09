package cn.kennylee.banyan.samples.thirdparty.adapter;

import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.exchange.ExchangeResult;
import cn.kennylee.banyan.thirdparty.failure.FailureCategory;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 适配器样例：持有第三方客户端，对外暴露业务方法，把库的两类失败翻译成应用自己的异常。
 *
 * @author kennylee
 * @since 0.1.0
 */
class OrderAdapterTest extends AbstractEndToEndTest {

    /**
     * 按业务码判成功的客户端：code 为 0 才成功，响应解包取 data 字段。
     *
     * @return 客户端
     */
    private static ThirdPartyClient orderPlatformClient() {
        return successByCodeBuilder("order-platform")
                .responseDecoder((view, shape, codec) ->
                        codec.fromJson(view.json().path("data").toJson(), OrderView.class))
                .build();
    }

    /** 成功调用：适配器返回业务视图。 */
    @Test
    void queryOrderReturnsBusinessView() {
        // given
        OrderAdapter adapter = new OrderAdapter(orderPlatformClient(), "/fake/orders");

        // when
        OrderView order = adapter.queryOrder("X1");

        // then
        assertThat(order.getOrderNo()).isEqualTo("X1");
        assertThat(order.getAmount()).isEqualTo(100);
    }

    /** 成功调用也能取到原始报文：业务代码用 queryOrder，排查时用 queryOrderWithSnapshot。 */
    @Test
    void snapshotAvailableOnSuccess() {
        // given
        OrderAdapter adapter = new OrderAdapter(orderPlatformClient(), "/fake/orders");

        // when
        ExchangeResult<OrderView> result = adapter.queryOrderWithSnapshot("X2");

        // then
        assertThat(result.getData().getOrderNo()).isEqualTo("X2");
        assertThat(result.getSnapshot().getStatus()).isEqualTo(200);
        assertThat(result.getSnapshot().getResponseBody()).contains("\"orderNo\":\"X2\"");
        assertThat(result.getSnapshot().getUrl()).contains("/fake/orders?orderNo=X2");
        assertThat(result.getSnapshot().getDurationMillis()).isGreaterThanOrEqualTo(0L);
    }

    /** 业务失败：翻译成应用自己的业务异常，第三方码原样保留。 */
    @Test
    void businessFailureBecomesAdapterException() {
        // given
        OrderAdapter adapter = new OrderAdapter(orderPlatformClient(), "/fake/biz-fail");

        // when
        assertThatThrownBy(() -> adapter.queryOrder("X1"))
                .isInstanceOf(OrderBizException.class)
                .satisfies(e -> {
                    OrderBizException exception = (OrderBizException) e;
                    assertThat(exception.getVendorCode()).isEqualTo("1001");
                    assertThat(exception.getVendorMessage()).isEqualTo("余额不足");
                    assertThat(exception.getSnapshot().getStatus()).isEqualTo(200);
                    assertThat(exception.getSnapshot().getResponseBody()).contains("\"code\":\"1001\"");
                });
    }

    /** 服务器失败：翻译成「结果未知」，调用方不能当作没发生直接重发。 */
    @Test
    void serverFailureBecomesResultUnknown() {
        // given
        OrderAdapter adapter = new OrderAdapter(orderPlatformClient(), "/fake/server-fail");

        // when
        assertThatThrownBy(() -> adapter.queryOrder("X1"))
                .isInstanceOf(OrderResultUnknownException.class)
                .satisfies(e -> {
                    OrderResultUnknownException exception = (OrderResultUnknownException) e;
                    assertThat(exception.getCategory()).isEqualTo(FailureCategory.HTTP_STATUS);
                    assertThat(exception.getSnapshot().getStatus()).isEqualTo(500);
                });
    }

    /** 连接失败也是结果未知：快照状态码为 0，可据此区分「没发出去」与「发出去没回应」。 */
    @Test
    void transportFailureBecomesResultUnknown() {
        // given
        ThirdPartyClient unreachable = successByCodeBuilder("order-platform")
                .baseUrl("http://127.0.0.1:1")
                .build();
        OrderAdapter adapter = new OrderAdapter(unreachable, "/never");

        // when
        assertThatThrownBy(() -> adapter.queryOrder("X1"))
                .isInstanceOf(OrderResultUnknownException.class)
                .satisfies(e -> {
                    OrderResultUnknownException exception = (OrderResultUnknownException) e;
                    assertThat(exception.getCategory()).isEqualTo(FailureCategory.TRANSPORT);
                    assertThat(exception.getSnapshot().getStatus()).isZero();
                });
    }
}
