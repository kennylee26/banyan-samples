package cn.kennylee.banyan.samples.thirdparty.adapter.order.request;

/**
 * 订单取消入参：按第三方文档定义的请求体。
 *
 * @author kennylee
 * @since 0.1.0
 */
public class CancelOrderReq {

    /** 订单号。 */
    private String orderNo;

    /** 取消原因。 */
    private String reason;

    /**
     * 构造入参。
     *
     * @param orderNo 订单号
     * @param reason  取消原因
     */
    public CancelOrderReq(String orderNo, String reason) {
        this.orderNo = orderNo;
        this.reason = reason;
    }

    /**
     * 获取订单号。
     *
     * @return 订单号
     */
    public String getOrderNo() {
        return orderNo;
    }

    /**
     * 设置订单号。
     *
     * @param orderNo 订单号
     */
    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    /**
     * 获取取消原因。
     *
     * @return 取消原因
     */
    public String getReason() {
        return reason;
    }

    /**
     * 设置取消原因。
     *
     * @param reason 取消原因
     */
    public void setReason(String reason) {
        this.reason = reason;
    }
}
