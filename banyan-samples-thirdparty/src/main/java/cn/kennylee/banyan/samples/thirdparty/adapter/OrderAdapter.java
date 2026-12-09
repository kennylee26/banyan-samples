package cn.kennylee.banyan.samples.thirdparty.adapter;

import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.exchange.ExchangeResult;
import cn.kennylee.banyan.thirdparty.exchange.HttpRequestSpec;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyBusinessException;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyServerException;

/**
 * 订单平台的适配器：应用侧唯一直接面向该平台契约的类。
 *
 * <p>职责只有三件事：</p>
 * <ol>
 *     <li>把每个业务动作拼成该平台的请求（路径、查询参数、请求体）</li>
 *     <li>把库抛出的业务失败与服务器失败翻译成应用自己的异常</li>
 *     <li>把成功结果收敛为 {@link OrderView}</li>
 * </ol>
 *
 * <p>鉴权、签名、成功判定、错误分类、响应解包、重试与令牌失效刷新、降级、日志与快照，
 * 都由构造时传入的 {@link ThirdPartyClient} 的 definition 统一声明，本类不重复实现。</p>
 *
 * <p>每个第三方写一个适配器，持有该第三方自己的客户端实例。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
public class OrderAdapter {

    /** 该平台的客户端。 */
    private final ThirdPartyClient client;

    /** 订单查询路径。 */
    private final String orderQueryPath;

    /**
     * 构造适配器。
     *
     * @param client         该平台的客户端
     * @param orderQueryPath 订单查询路径
     */
    public OrderAdapter(ThirdPartyClient client, String orderQueryPath) {
        this.client = client;
        this.orderQueryPath = orderQueryPath;
    }

    /**
     * 查询订单，只返回业务数据。
     *
     * @param orderNo 订单号
     * @return 订单视图
     * @throws OrderBizException             第三方明确返回业务失败
     * @throws OrderResultUnknownException   调用结果未知，需先查单
     */
    public OrderView queryOrder(String orderNo) {
        return queryOrderWithSnapshot(orderNo).getData();
    }

    /**
     * 查询订单，同时返回原始请求与响应报文。
     *
     * <p>与第三方排查时用这个方法取快照；业务代码通常只用 {@link #queryOrder(String)}。</p>
     *
     * @param orderNo 订单号
     * @return 结果对象，含业务数据与交换快照
     * @throws OrderBizException             第三方明确返回业务失败
     * @throws OrderResultUnknownException   调用结果未知，需先查单
     */
    public ExchangeResult<OrderView> queryOrderWithSnapshot(String orderNo) {
        try {
            return client.execute(
                    HttpRequestSpec.get(orderQueryPath).query("orderNo", orderNo),
                    OrderView.class);
        } catch (ThirdPartyBusinessException e) {
            throw new OrderBizException(e);
        } catch (ThirdPartyServerException e) {
            throw new OrderResultUnknownException(e);
        }
    }
}
