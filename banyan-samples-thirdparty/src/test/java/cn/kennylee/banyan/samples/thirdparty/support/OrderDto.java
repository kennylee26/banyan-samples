package cn.kennylee.banyan.samples.thirdparty.support;

/**
 * 假第三方返回的订单对象。
 *
 * @author kennylee
 * @since 0.1.0
 */
public class OrderDto {

    /** 订单号。 */
    private String orderNo;

    /** 金额。 */
    private Integer amount;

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
     * 获取金额。
     *
     * @return 金额
     */
    public Integer getAmount() {
        return amount;
    }

    /**
     * 设置金额。
     *
     * @param amount 金额
     */
    public void setAmount(Integer amount) {
        this.amount = amount;
    }
}
