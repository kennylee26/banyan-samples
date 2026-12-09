package cn.kennylee.banyan.samples.thirdparty.adapter.order;

import cn.kennylee.banyan.thirdparty.exchange.ExchangeSnapshot;
import cn.kennylee.banyan.thirdparty.failure.FailureCategory;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyServerException;

/**
 * 订单平台的调用结果未知。
 *
 * <p>连接失败、读取超时、HTTP 状态码异常、响应无法解析都归到这里：第三方可能已经处理了请求，
 * 调用方不能当作「没发生」直接重发，需要先查单确认。</p>
 *
 * <p>原始请求与响应报文通过 {@link #getSnapshot()} 取得。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
public class OrderResultUnknownException extends RuntimeException {

    /** 失败分类。 */
    private final FailureCategory category;

    /** 交换快照。 */
    private final transient ExchangeSnapshot snapshot;

    /**
     * 由库的服务器类异常翻译而来。
     *
     * @param cause 库抛出的服务器类异常
     */
    public OrderResultUnknownException(ThirdPartyServerException cause) {
        super("订单平台调用结果未知，请先查单确认再决定是否重发（" + cause.getFailure().getCategory() + "）",
                cause);
        this.category = cause.getFailure().getCategory();
        this.snapshot = cause.getSnapshot();
    }

    /**
     * 获取失败分类。
     *
     * @return 失败分类
     */
    public FailureCategory getCategory() {
        return category;
    }

    /**
     * 获取原始请求与响应报文。
     *
     * @return 交换快照
     */
    public ExchangeSnapshot getSnapshot() {
        return snapshot;
    }
}
