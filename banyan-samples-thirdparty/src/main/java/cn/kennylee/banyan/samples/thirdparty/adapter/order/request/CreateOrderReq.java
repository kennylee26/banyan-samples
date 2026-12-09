package cn.kennylee.banyan.samples.thirdparty.adapter.order.request;

/**
 * 订单创建入参：按第三方文档定义的请求体。
 *
 * <p>该平台要求下划线命名（{@code sku_id}），由客户端 definition 的 JSON 约定统一转换，
 * 入参类保持 Java 驼峰。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
public class CreateOrderReq {

    /** 商品编码。 */
    private String skuId;

    /** 数量。 */
    private int quantity;

    /** 备注。 */
    private String remark;

    /**
     * 构造入参。
     *
     * @param skuId    商品编码
     * @param quantity 数量
     */
    public CreateOrderReq(String skuId, int quantity) {
        this.skuId = skuId;
        this.quantity = quantity;
    }

    /**
     * 获取商品编码。
     *
     * @return 商品编码
     */
    public String getSkuId() {
        return skuId;
    }

    /**
     * 设置商品编码。
     *
     * @param skuId 商品编码
     */
    public void setSkuId(String skuId) {
        this.skuId = skuId;
    }

    /**
     * 获取数量。
     *
     * @return 数量
     */
    public int getQuantity() {
        return quantity;
    }

    /**
     * 设置数量。
     *
     * @param quantity 数量
     */
    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    /**
     * 获取备注。
     *
     * @return 备注
     */
    public String getRemark() {
        return remark;
    }

    /**
     * 设置备注。
     *
     * @param remark 备注
     */
    public void setRemark(String remark) {
        this.remark = remark;
    }
}
