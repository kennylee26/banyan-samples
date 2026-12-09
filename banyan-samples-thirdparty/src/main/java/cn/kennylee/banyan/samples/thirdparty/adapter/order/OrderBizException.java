package cn.kennylee.banyan.samples.thirdparty.adapter.order;

import cn.kennylee.banyan.thirdparty.exchange.ExchangeSnapshot;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyBusinessException;

/**
 * 订单平台的业务失败。
 *
 * <p>第三方给出了明确的失败业务码：请求已被处理并拒绝，重试同一请求不会改变结果。</p>
 *
 * <p>原始请求与响应报文通过 {@link #getSnapshot()} 取得，异常消息只带第三方码与消息。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
public class OrderBizException extends RuntimeException {

    /** 第三方业务码。 */
    private final String vendorCode;

    /** 第三方业务消息。 */
    private final String vendorMessage;

    /** 交换快照。 */
    private final transient ExchangeSnapshot snapshot;

    /**
     * 由库的业务异常翻译而来。
     *
     * @param cause 库抛出的业务异常
     */
    public OrderBizException(ThirdPartyBusinessException cause) {
        super("订单平台业务失败：" + cause.getFailure().getVendorMessage()
                + "（第三方码 " + cause.getFailure().getVendorCode() + "）", cause);
        this.vendorCode = cause.getFailure().getVendorCode();
        this.vendorMessage = cause.getFailure().getVendorMessage();
        this.snapshot = cause.getSnapshot();
    }

    /**
     * 获取第三方业务码。
     *
     * @return 第三方业务码
     */
    public String getVendorCode() {
        return vendorCode;
    }

    /**
     * 获取第三方业务消息。
     *
     * @return 第三方业务消息
     */
    public String getVendorMessage() {
        return vendorMessage;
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
