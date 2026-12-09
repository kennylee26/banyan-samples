package cn.kennylee.banyan.samples.thirdparty.adapter.notice;

import cn.kennylee.banyan.samples.thirdparty.adapter.support.AdapterCall;

import cn.kennylee.banyan.samples.thirdparty.adapter.support.AdapterCallException;
import cn.kennylee.banyan.samples.thirdparty.adapter.notice.response.NoticeReceipt;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.exchange.HttpRequestSpec;

/**
 * 通知平台的适配器：不鉴权、带额外请求头、由 sign 模块防重签名。
 *
 * <p>报文以字符串传入而不是 bean：签名要对最终发送的原文计算，
 * 调用方（或上层）先完成序列化，签名与发送使用同一份字节。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
public class NoticeAdapter {

    /** 该平台的客户端。 */
    private final ThirdPartyClient client;

    /** 平台配置，取接口路径。 */
    private final NoticePlatformProperties properties;

    /**
     * 构造适配器。
     *
     * @param client     该平台的客户端
     * @param properties 平台配置
     */
    public NoticeAdapter(ThirdPartyClient client, NoticePlatformProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    /**
     * 推送通知。
     *
     * @param payload 已序列化的 JSON 报文
     * @return 平台回执
     * @throws AdapterCallException 业务失败或结果未知
     */
    public NoticeReceipt notify(String payload) {
        return AdapterCall.translate(() -> client.execute(
                HttpRequestSpec.post(properties.getPaths().getNotify())
                        .bodyText(payload, "application/json")
                        .logCoordinate("通知推送"),
                NoticeReceipt.class)).getData();
    }

}
