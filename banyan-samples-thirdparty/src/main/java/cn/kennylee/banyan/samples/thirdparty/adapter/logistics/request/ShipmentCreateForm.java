package cn.kennylee.banyan.samples.thirdparty.adapter.logistics.request;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 创建运单入参：该接口要求 {@code application/x-www-form-urlencoded}，不是 JSON。
 *
 * <p>表单键按平台文档写死，顺序按插入顺序编码。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
public class ShipmentCreateForm {

    /** 订单号。 */
    private String orderNo;

    /** 收件人。 */
    private String receiver;

    /** 收件地址。 */
    private String address;

    /**
     * 构造入参。
     *
     * @param orderNo  订单号
     * @param receiver 收件人
     * @param address  收件地址
     */
    public ShipmentCreateForm(String orderNo, String receiver, String address) {
        this.orderNo = orderNo;
        this.receiver = receiver;
        this.address = address;
    }

    /**
     * 转为表单键值对，键按平台文档命名。
     *
     * @return 有序表单参数
     */
    public Map<String, Object> toForm() {
        Map<String, Object> form = new LinkedHashMap<>();
        form.put("order_no", orderNo);
        form.put("receiver", receiver);
        form.put("address", address);
        return form;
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
     * 获取收件人。
     *
     * @return 收件人
     */
    public String getReceiver() {
        return receiver;
    }

    /**
     * 设置收件人。
     *
     * @param receiver 收件人
     */
    public void setReceiver(String receiver) {
        this.receiver = receiver;
    }

    /**
     * 获取收件地址。
     *
     * @return 收件地址
     */
    public String getAddress() {
        return address;
    }

    /**
     * 设置收件地址。
     *
     * @param address 收件地址
     */
    public void setAddress(String address) {
        this.address = address;
    }
}
