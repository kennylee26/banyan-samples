package cn.kennylee.banyan.samples.thirdparty.adapter;

import cn.kennylee.banyan.samples.thirdparty.adapter.logistics.LogisticsAdapter;
import cn.kennylee.banyan.samples.thirdparty.adapter.logistics.LogisticsPlatformConfiguration;

import cn.kennylee.banyan.samples.thirdparty.adapter.support.AdapterCallException;
import cn.kennylee.banyan.samples.thirdparty.adapter.logistics.request.ShipmentCreateForm;
import cn.kennylee.banyan.samples.thirdparty.adapter.logistics.response.ShipmentView;
import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.thirdparty.autoconfigure.ThirdPartyAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 物流平台适配器：表单 POST、DELETE、GET 三种请求形态与失败翻译。
 *
 * @author kennylee
 * @since 0.1.0
 */
class LogisticsAdapterTest extends AbstractEndToEndTest {

    /**
     * 装配物流平台配置。
     *
     * @param createPath 创建运单路径，便于切换正常与失败端点
     * @return 上下文运行器
     */
    private static ApplicationContextRunner runner(String createPath) {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ThirdPartyAutoConfiguration.class))
                .withUserConfiguration(LogisticsPlatformConfiguration.class)
                .withPropertyValues(
                        "logistics.platform.base-url=" + baseUrl(),
                        "logistics.platform.api-token=token-demo",
                        "logistics.platform.paths.create=" + createPath,
                        "logistics.platform.paths.delete=/fake/logistics/shipment",
                        "logistics.platform.paths.query=/fake/logistics/shipment");
    }

    /** 创建运单：POST 表单，返回运单视图。 */
    @Test
    void createShipmentPostsForm() {
        runner("/fake/logistics/shipment").run(context -> {
            // given
            LogisticsAdapter adapter = context.getBean(LogisticsAdapter.class);
            ShipmentCreateForm form = new ShipmentCreateForm("O-1", "kenny", "SH");

            // when
            ShipmentView shipment = adapter.createShipment(form);

            // then
            assertThat(shipment.getShipmentNo()).isEqualTo("S1");
            assertThat(shipment.getStatus()).isEqualTo("CREATED");
        });
    }

    /** 查询运单：GET + 查询参数。 */
    @Test
    void queryShipmentUsesGet() {
        runner("/fake/logistics/shipment").run(context -> {
            // given
            LogisticsAdapter adapter = context.getBean(LogisticsAdapter.class);

            // when
            ShipmentView shipment = adapter.queryShipment("S9");

            // then
            assertThat(shipment.getShipmentNo()).isEqualTo("S9");
            assertThat(shipment.getStatus()).isEqualTo("IN_TRANSIT");
        });
    }

    /** 删除运单：DELETE。 */
    @Test
    void deleteShipmentSendsDelete() {
        runner("/fake/logistics/shipment").run(context -> {
            // given
            LogisticsAdapter adapter = context.getBean(LogisticsAdapter.class);

            // when
            Map<String, Object> receipt = adapter.deleteShipment("S1");

            // then
            assertThat(receipt).containsEntry("deleted", true);
        });
    }

    /** 接口级读取超时：慢接口按本次指定的超时失败，翻译成结果未知。 */
    @Test
    void interfaceTimeoutOverridesClientReadTimeout() {
        runner("/fake/logistics/shipment")
                .withPropertyValues("logistics.platform.paths.query=/fake/logistics/slow")
                .run(context -> {
                    // given
                    LogisticsAdapter adapter = context.getBean(LogisticsAdapter.class);

                    // when
                    assertThatThrownBy(() -> adapter.queryShipmentWithTimeout("S1", Duration.ofMillis(100)))
                            .isInstanceOf(AdapterCallException.class)
                            .satisfies(e -> assertThat(((AdapterCallException) e).isResultUnknown()).isTrue());
                });
    }

    /** 业务失败：success=false 翻译成业务异常，第三方码保留。 */
    @Test
    void businessFailureBecomesAdapterException() {
        runner("/fake/logistics/fail").run(context -> {
            // given
            LogisticsAdapter adapter = context.getBean(LogisticsAdapter.class);

            // when
            assertThatThrownBy(() -> adapter.createShipment(new ShipmentCreateForm("O-1", "kenny", "SH")))
                    .isInstanceOf(AdapterCallException.class)
                    .satisfies(e -> {
                        AdapterCallException exception = (AdapterCallException) e;
                        assertThat(exception.isResultUnknown()).isFalse();
                        assertThat(exception.getVendorCode()).isEqualTo("L001");
                        assertThat(exception.getVendorMessage()).isEqualTo("运单不存在");
                    });
        });
    }

    /** 服务器失败：翻译成结果未知，调用方不能直接重发。 */
    @Test
    void serverFailureBecomesResultUnknown() {
        runner("/fake/server-fail").run(context -> {
            // given
            LogisticsAdapter adapter = context.getBean(LogisticsAdapter.class);

            // when
            assertThatThrownBy(() -> adapter.createShipment(new ShipmentCreateForm("O-1", "kenny", "SH")))
                    .isInstanceOf(AdapterCallException.class)
                    .satisfies(e -> {
                        AdapterCallException exception = (AdapterCallException) e;
                        assertThat(exception.isResultUnknown()).isTrue();
                        assertThat(exception.getSnapshot().getStatus()).isEqualTo(500);
                    });
        });
    }

    /** 连接失败也是结果未知：快照状态码为 0。 */
    @Test
    void transportFailureBecomesResultUnknown() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ThirdPartyAutoConfiguration.class))
                .withUserConfiguration(LogisticsPlatformConfiguration.class)
                .withPropertyValues(
                        "logistics.platform.base-url=http://127.0.0.1:1",
                        "logistics.platform.api-token=token-demo",
                        "logistics.platform.paths.create=/never")
                .run(context -> {
                    // given
                    LogisticsAdapter adapter = context.getBean(LogisticsAdapter.class);

                    // when
                    assertThatThrownBy(() -> adapter.createShipment(
                            new ShipmentCreateForm("O-1", "kenny", "SH")))
                            .isInstanceOf(AdapterCallException.class)
                            .satisfies(e -> {
                                AdapterCallException exception = (AdapterCallException) e;
                                assertThat(exception.isResultUnknown()).isTrue();
                                assertThat(exception.getSnapshot().getStatus()).isZero();
                            });
                });
    }
}
