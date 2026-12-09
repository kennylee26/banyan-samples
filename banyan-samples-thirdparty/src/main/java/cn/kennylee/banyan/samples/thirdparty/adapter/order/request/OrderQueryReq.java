package cn.kennylee.banyan.samples.thirdparty.adapter.order.request;

/**
 * 订单查询入参：按第三方文档定义的请求体。
 *
 * @author kennylee
 * @since 0.1.0
 */
public class OrderQueryReq {

    /** 订单号。 */
    private String orderNo;

    /**
     * 构造入参。
     *
     * @param orderNo 订单号
     */
    public OrderQueryReq(String orderNo) {
        this.orderNo = orderNo;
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
}
