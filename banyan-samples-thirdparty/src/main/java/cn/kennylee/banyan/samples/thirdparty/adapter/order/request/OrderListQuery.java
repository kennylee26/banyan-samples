package cn.kennylee.banyan.samples.thirdparty.adapter.order.request;

/**
 * 订单列表查询条件：该接口用查询参数，不用请求体。
 *
 * @author kennylee
 * @since 0.1.0
 */
public class OrderListQuery {

    /** 订单状态。 */
    private String status;

    /** 页码，从 1 开始。 */
    private int pageNo;

    /** 每页条数。 */
    private int pageSize;

    /**
     * 构造查询条件。
     *
     * @param status   订单状态
     * @param pageNo   页码
     * @param pageSize 每页条数
     */
    public OrderListQuery(String status, int pageNo, int pageSize) {
        this.status = status;
        this.pageNo = pageNo;
        this.pageSize = pageSize;
    }

    /**
     * 获取订单状态。
     *
     * @return 订单状态
     */
    public String getStatus() {
        return status;
    }

    /**
     * 设置订单状态。
     *
     * @param status 订单状态
     */
    public void setStatus(String status) {
        this.status = status;
    }

    /**
     * 获取页码。
     *
     * @return 页码
     */
    public int getPageNo() {
        return pageNo;
    }

    /**
     * 设置页码。
     *
     * @param pageNo 页码
     */
    public void setPageNo(int pageNo) {
        this.pageNo = pageNo;
    }

    /**
     * 获取每页条数。
     *
     * @return 每页条数
     */
    public int getPageSize() {
        return pageSize;
    }

    /**
     * 设置每页条数。
     *
     * @param pageSize 每页条数
     */
    public void setPageSize(int pageSize) {
        this.pageSize = pageSize;
    }
}
