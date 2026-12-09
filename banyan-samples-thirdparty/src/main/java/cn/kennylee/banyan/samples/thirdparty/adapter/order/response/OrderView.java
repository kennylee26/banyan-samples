package cn.kennylee.banyan.samples.thirdparty.adapter.order.response;

/**
 * 订单平台给应用侧的业务返回对象。
 *
 * <p>适配器把第三方响应收敛成这个类型，应用侧不接触第三方的报文结构与库的结果对象。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
public class OrderView {

    /** 订单号。 */
    private String orderNo;

    /** 金额（分）。 */
    private int amount;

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
     * 获取金额（分）。
     *
     * @return 金额
     */
    public int getAmount() {
        return amount;
    }

    /**
     * 设置金额（分）。
     *
     * @param amount 金额
     */
    public void setAmount(int amount) {
        this.amount = amount;
    }
}
