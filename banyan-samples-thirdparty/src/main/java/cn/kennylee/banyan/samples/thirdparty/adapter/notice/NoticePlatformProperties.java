package cn.kennylee.banyan.samples.thirdparty.adapter.notice;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 通知平台的第三方配置：域名、签名密钥、额外请求头与接口路径。
 *
 * <p>与另两个平台的区别：不需要鉴权；额外带一个 {@code X-Notice} 头；
 * 用 `banyan-sign` 模块做防重签名。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
@ConfigurationProperties(prefix = "notice.platform")
public class NoticePlatformProperties {

    /** 平台域名。 */
    private String baseUrl;

    /** 签名密钥标识。 */
    private String keyId;

    /** 签名密钥明文，只用于本地签名，不发送。 */
    private String secret;

    /** 额外请求头 {@code X-Notice} 的值。 */
    private String notice;

    /** 各接口路径。 */
    private Paths paths = new Paths();

    /**
     * 获取平台域名。
     *
     * @return 平台域名
     */
    public String getBaseUrl() {
        return baseUrl;
    }

    /**
     * 设置平台域名。
     *
     * @param baseUrl 平台域名
     */
    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    /**
     * 获取签名密钥标识。
     *
     * @return 密钥标识
     */
    public String getKeyId() {
        return keyId;
    }

    /**
     * 设置签名密钥标识。
     *
     * @param keyId 密钥标识
     */
    public void setKeyId(String keyId) {
        this.keyId = keyId;
    }

    /**
     * 获取签名密钥明文。
     *
     * @return 密钥明文
     */
    public String getSecret() {
        return secret;
    }

    /**
     * 设置签名密钥明文。
     *
     * @param secret 密钥明文
     */
    public void setSecret(String secret) {
        this.secret = secret;
    }

    /**
     * 获取额外请求头的值。
     *
     * @return 额外请求头的值
     */
    public String getNotice() {
        return notice;
    }

    /**
     * 设置额外请求头的值。
     *
     * @param notice 额外请求头的值
     */
    public void setNotice(String notice) {
        this.notice = notice;
    }

    /**
     * 获取各接口路径。
     *
     * @return 接口路径
     */
    public Paths getPaths() {
        return paths;
    }

    /**
     * 设置各接口路径。
     *
     * @param paths 接口路径
     */
    public void setPaths(Paths paths) {
        this.paths = paths;
    }

    /**
     * 接口路径。
     */
    public static class Paths {

        /** 通知推送路径。 */
        private String notify = "/notice";

        /**
         * 获取通知推送路径。
         *
         * @return 路径
         */
        public String getNotify() {
            return notify;
        }

        /**
         * 设置通知推送路径。
         *
         * @param notify 路径
         */
        public void setNotify(String notify) {
            this.notify = notify;
        }
    }
}
