package cn.kennylee.banyan.samples.thirdparty.adapter.support;

import cn.kennylee.banyan.thirdparty.exchange.ExchangeSnapshot;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyBusinessException;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyServerException;

/**
 * 通用的适配器异常：需求简单的第三方可以复用，不必每家各写一套。
 *
 * <p>用 {@link #isResultUnknown()} 区分两类：业务失败说明第三方明确拒绝；
 * 结果未知说明请求可能已被处理，调用方要先查询确认。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
public class AdapterCallException extends RuntimeException {

    /** 结果是否未知。 */
    private final boolean resultUnknown;

    /** 第三方业务码，结果未知时为 null。 */
    private final String vendorCode;

    /** 第三方业务消息，结果未知时为 null。 */
    private final String vendorMessage;

    /** 交换快照。 */
    private final transient ExchangeSnapshot snapshot;

    /**
     * 构造异常。
     *
     * @param message       异常消息
     * @param resultUnknown 结果是否未知
     * @param vendorCode    第三方业务码
     * @param vendorMessage 第三方业务消息
     * @param snapshot      交换快照
     * @param cause         原始异常
     */
    private AdapterCallException(String message, boolean resultUnknown, String vendorCode,
                                 String vendorMessage, ExchangeSnapshot snapshot, Throwable cause) {
        super(message, cause);
        this.resultUnknown = resultUnknown;
        this.vendorCode = vendorCode;
        this.vendorMessage = vendorMessage;
        this.snapshot = snapshot;
    }

    /**
     * 由业务失败翻译而来：第三方明确拒绝，重试同一请求不会改变结果。
     *
     * @param cause 库抛出的业务异常
     * @return 适配器异常
     */
    public static AdapterCallException business(ThirdPartyBusinessException cause) {
        return new AdapterCallException(
                "第三方业务失败：" + cause.getFailure().getVendorMessage()
                        + "（第三方码 " + cause.getFailure().getVendorCode() + "）",
                false, cause.getFailure().getVendorCode(), cause.getFailure().getVendorMessage(),
                cause.getSnapshot(), cause);
    }

    /**
     * 由服务器类失败翻译而来：结果未知，调用方要先查询确认。
     *
     * @param cause 库抛出的服务器类异常
     * @return 适配器异常
     */
    public static AdapterCallException unknownResult(ThirdPartyServerException cause) {
        return new AdapterCallException(
                "第三方调用结果未知，请先查询确认（" + cause.getFailure().getCategory() + "）",
                true, null, null, cause.getSnapshot(), cause);
    }

    /**
     * 结果是否未知。
     *
     * @return true 表示请求可能已被处理
     */
    public boolean isResultUnknown() {
        return resultUnknown;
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
