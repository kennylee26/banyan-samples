package cn.kennylee.banyan.samples.thirdparty.adapter.notice.response;

/**
 * 通知平台回执：样例服务端回显收到的报文、额外请求头与防重随机串。
 *
 * @author kennylee
 * @since 0.1.0
 */
public class NoticeReceipt {

    /** 收到的请求体。 */
    private String received;

    /** 收到的额外请求头。 */
    private String notice;

    /** 收到的防重随机串。 */
    private String nonce;

    /**
     * 获取收到的请求体。
     *
     * @return 请求体
     */
    public String getReceived() {
        return received;
    }

    /**
     * 设置收到的请求体。
     *
     * @param received 请求体
     */
    public void setReceived(String received) {
        this.received = received;
    }

    /**
     * 获取收到的额外请求头。
     *
     * @return 额外请求头的值
     */
    public String getNotice() {
        return notice;
    }

    /**
     * 设置收到的额外请求头。
     *
     * @param notice 额外请求头的值
     */
    public void setNotice(String notice) {
        this.notice = notice;
    }

    /**
     * 获取收到的防重随机串。
     *
     * @return 防重随机串
     */
    public String getNonce() {
        return nonce;
    }

    /**
     * 设置收到的防重随机串。
     *
     * @param nonce 防重随机串
     */
    public void setNonce(String nonce) {
        this.nonce = nonce;
    }
}
