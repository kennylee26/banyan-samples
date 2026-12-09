package cn.kennylee.banyan.samples.thirdparty.adapter.logistics;

import cn.kennylee.banyan.samples.thirdparty.adapter.support.AdapterCall;

import cn.kennylee.banyan.samples.thirdparty.adapter.support.AdapterCallException;
import cn.kennylee.banyan.samples.thirdparty.adapter.logistics.request.ShipmentCreateForm;
import cn.kennylee.banyan.samples.thirdparty.adapter.logistics.response.ShipmentView;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.exchange.HttpRequestSpec;
import cn.kennylee.banyan.thirdparty.json.TypeReference;

import java.time.Duration;
import java.util.Map;

/**
 * 物流平台的适配器：展示表单 POST、DELETE 与 GET 三种请求形态。
 *
 * <p>与订单平台的差异都在客户端 definition 里，本类只负责拼请求和翻译失败。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
public class LogisticsAdapter {

    /** 该平台的客户端。 */
    private final ThirdPartyClient client;

    /** 平台配置，取各接口路径。 */
    private final LogisticsPlatformProperties properties;

    /**
     * 构造适配器。
     *
     * @param client     该平台的客户端
     * @param properties 平台配置
     */
    public LogisticsAdapter(ThirdPartyClient client, LogisticsPlatformProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    /**
     * 创建运单：POST 表单（{@code application/x-www-form-urlencoded}），不是 JSON。
     *
     * @param form 创建表单
     * @return 运单视图
     * @throws AdapterCallException 业务失败或结果未知
     */
    public ShipmentView createShipment(ShipmentCreateForm form) {
        return AdapterCall.translate(() -> client.execute(
                HttpRequestSpec.post(properties.getPaths().getCreate())
                        .form(form.toForm())
                        .logCoordinate("创建运单"),
                ShipmentView.class)).getData();
    }

    /**
     * 删除运单：DELETE。
     *
     * @param shipmentNo 运单号
     * @return 平台回执
     * @throws AdapterCallException 业务失败或结果未知
     */
    public Map<String, Object> deleteShipment(String shipmentNo) {
        return AdapterCall.translate(() -> client.execute(
                HttpRequestSpec.delete(properties.getPaths().getDelete())
                        .query("shipmentNo", shipmentNo),
                new TypeReference<Map<String, Object>>() {
                })).getData();
    }

    /**
     * 查询运单：GET + 查询参数。
     *
     * @param shipmentNo 运单号
     * @return 运单视图
     * @throws AdapterCallException 业务失败或结果未知
     */
    public ShipmentView queryShipment(String shipmentNo) {
        return AdapterCall.translate(() -> client.execute(
                HttpRequestSpec.get(properties.getPaths().getQuery())
                        .query("shipmentNo", shipmentNo),
                ShipmentView.class)).getData();
    }

    /**
     * 查询运单，接口级覆盖读取超时。
     *
     * <p>连接超时只能在客户端实例上设；读取超时可以按接口单独指定。</p>
     *
     * @param shipmentNo  运单号
     * @param readTimeout 本次调用的读取超时
     * @return 运单视图
     * @throws AdapterCallException 业务失败或结果未知
     */
    public ShipmentView queryShipmentWithTimeout(String shipmentNo, Duration readTimeout) {
        return AdapterCall.translate(() -> client.execute(
                HttpRequestSpec.get(properties.getPaths().getQuery())
                        .query("shipmentNo", shipmentNo)
                        .timeout(readTimeout),
                ShipmentView.class)).getData();
    }

}
