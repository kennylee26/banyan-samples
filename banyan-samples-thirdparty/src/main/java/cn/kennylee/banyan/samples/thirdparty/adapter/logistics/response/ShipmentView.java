package cn.kennylee.banyan.samples.thirdparty.adapter.logistics.response;

/**
 * 物流平台给应用侧的业务返回对象。
 *
 * @author kennylee
 * @since 0.1.0
 */
public class ShipmentView {

    /** 运单号。 */
    private String shipmentNo;

    /** 运单状态。 */
    private String status;

    /**
     * 获取运单号。
     *
     * @return 运单号
     */
    public String getShipmentNo() {
        return shipmentNo;
    }

    /**
     * 设置运单号。
     *
     * @param shipmentNo 运单号
     */
    public void setShipmentNo(String shipmentNo) {
        this.shipmentNo = shipmentNo;
    }

    /**
     * 获取运单状态。
     *
     * @return 运单状态
     */
    public String getStatus() {
        return status;
    }

    /**
     * 设置运单状态。
     *
     * @param status 运单状态
     */
    public void setStatus(String status) {
        this.status = status;
    }
}
