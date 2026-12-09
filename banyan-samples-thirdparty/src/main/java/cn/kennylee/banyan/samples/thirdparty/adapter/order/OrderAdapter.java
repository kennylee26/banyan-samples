package cn.kennylee.banyan.samples.thirdparty.adapter.order;

import cn.kennylee.banyan.samples.thirdparty.adapter.order.OrderBizException;
import cn.kennylee.banyan.samples.thirdparty.adapter.order.OrderResultUnknownException;
import cn.kennylee.banyan.samples.thirdparty.adapter.order.request.CancelOrderReq;
import cn.kennylee.banyan.samples.thirdparty.adapter.order.request.CreateOrderReq;
import cn.kennylee.banyan.samples.thirdparty.adapter.order.request.OrderListQuery;
import cn.kennylee.banyan.samples.thirdparty.adapter.order.request.OrderQueryReq;
import cn.kennylee.banyan.samples.thirdparty.adapter.order.response.OrderView;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.exchange.ExchangeResult;
import cn.kennylee.banyan.thirdparty.exchange.HttpRequestSpec;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyBusinessException;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyServerException;
import cn.kennylee.banyan.thirdparty.json.TypeReference;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 订单平台的适配器：应用侧唯一直接面向该平台契约的类。
 *
 * <p>职责只有三件事：</p>
 * <ol>
 *     <li>把每个业务动作拼成该平台的请求（路径从配置取，入参用该接口的请求对象）</li>
 *     <li>把库抛出的业务失败与服务器失败翻译成应用自己的异常</li>
 *     <li>把成功结果收敛为业务对象</li>
 * </ol>
 *
 * <p>域名、appKey / appSecret、签名、JSON 约定、成功判定、错误分类、响应解包、重试、降级、
 * 日志与快照都由 {@link OrderPlatformConfiguration} 里的客户端 definition 声明一次，
 * 本类不重复实现。</p>
 *
 * <p>由 {@link OrderPlatformConfiguration} 注册为 bean，业务代码直接注入使用。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
public class OrderAdapter {

    /** 该平台的客户端。 */
    private final ThirdPartyClient client;

    /** 平台配置，取各接口路径。 */
    private final OrderPlatformProperties properties;

    /**
     * 构造适配器。
     *
     * @param client     该平台的客户端
     * @param properties 平台配置
     */
    public OrderAdapter(ThirdPartyClient client, OrderPlatformProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    /**
     * 查询订单：POST + JSON 请求体，入参是请求对象。
     *
     * @param request 查询请求
     * @return 订单视图
     * @throws OrderBizException           第三方明确返回业务失败
     * @throws OrderResultUnknownException 调用结果未知，需先查单
     */
    public OrderView queryOrder(OrderQueryReq request) {
        return queryOrderWithSnapshot(request).getData();
    }

    /**
     * 查询订单，同时返回原始请求与响应报文。
     *
     * @param request 查询请求
     * @return 结果对象，含业务数据与交换快照
     * @throws OrderBizException           第三方明确返回业务失败
     * @throws OrderResultUnknownException 调用结果未知，需先查单
     */
    public ExchangeResult<OrderView> queryOrderWithSnapshot(OrderQueryReq request) {
        return translate(() -> client.execute(
                HttpRequestSpec.post(properties.getPaths().getQuery()).body(request),
                OrderView.class));
    }

    /**
     * 创建订单：POST + JSON 请求体。
     *
     * @param request 创建请求
     * @return 订单视图
     * @throws OrderBizException           第三方明确返回业务失败
     * @throws OrderResultUnknownException 调用结果未知，需先查单
     */
    public OrderView createOrder(CreateOrderReq request) {
        return translate(() -> client.execute(
                HttpRequestSpec.post(properties.getPaths().getCreate())
                        .body(request)
                        .logCoordinate("订单创建"),
                OrderView.class)).getData();
    }

    /**
     * 提交订单：写操作，普通失败不重复尝试，避免重复下单。
     *
     * <p>接口级 {@code maxAttempts(1)} 只压普通预算；令牌失效重试仍按客户端的
     * {@code maxAuthRetries} 生效——换令牌重试是安全的，重复提交不是。</p>
     *
     * @param request 下单请求
     * @return 订单视图
     * @throws OrderBizException           第三方明确返回业务失败
     * @throws OrderResultUnknownException 调用结果未知，需先查询确认
     */
    public OrderView submitOrder(CreateOrderReq request) {
        return translate(() -> client.execute(
                HttpRequestSpec.post(properties.getPaths().getSubmit())
                        .body(request)
                        .maxAttempts(1)
                        .logCoordinate("提交订单"),
                OrderView.class)).getData();
    }

    /**
     * 查询订单列表：GET + 查询参数，返回带泛型参数的类型。
     *
     * @param query 查询条件
     * @return 订单列表
     * @throws OrderBizException           第三方明确返回业务失败
     * @throws OrderResultUnknownException 调用结果未知，需先查单
     */
    public List<OrderView> listOrders(OrderListQuery query) {
        return translate(() -> client.execute(
                HttpRequestSpec.get(properties.getPaths().getList())
                        .query("status", query.getStatus())
                        .query("pageNo", query.getPageNo())
                        .query("pageSize", query.getPageSize()),
                new TypeReference<List<OrderView>>() {
                })).getData();
    }

    /**
     * 取消订单：不可降级——取消是写操作，降级会掩盖第三方是否真的处理了。
     *
     * @param request 取消请求
     * @return 平台回执
     * @throws OrderBizException           第三方明确返回业务失败
     * @throws OrderResultUnknownException 调用结果未知，需先查单
     */
    public Map<String, Object> cancelOrder(CancelOrderReq request) {
        return translate(() -> client.execute(
                HttpRequestSpec.post(properties.getPaths().getCancel())
                        .body(request)
                        .noFallback(),
                new TypeReference<Map<String, Object>>() {
                })).getData();
    }

    /**
     * 调用并把库的两类失败翻译成应用自己的异常。
     *
     * @param call 实际调用
     * @param <T>  业务数据类型
     * @return 结果对象
     */
    private <T> ExchangeResult<T> translate(Supplier<ExchangeResult<T>> call) {
        try {
            return call.get();
        } catch (ThirdPartyBusinessException e) {
            throw new OrderBizException(e);
        } catch (ThirdPartyServerException e) {
            throw new OrderResultUnknownException(e);
        }
    }
}
