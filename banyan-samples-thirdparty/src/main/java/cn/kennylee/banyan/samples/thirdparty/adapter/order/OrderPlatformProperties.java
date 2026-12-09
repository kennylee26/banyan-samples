package cn.kennylee.banyan.samples.thirdparty.adapter.order;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 订单平台的第三方配置：域名与密钥、各接口路径。
 *
 * <p>密钥只在这里声明一次；{@link OrderPlatformConfiguration} 用它们组装客户端，
 * 适配器只从 {@link #getPaths()} 取路径。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
@ConfigurationProperties(prefix = "order.platform")
public class OrderPlatformProperties {

    /** 平台域名。 */
    private String baseUrl;

    /** 平台分配的 appKey。 */
    private String appKey;

    /** 平台分配的 appSecret，只用于本地签名，不发送。 */
    private String appSecret;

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
     * 获取 appKey。
     *
     * @return appKey
     */
    public String getAppKey() {
        return appKey;
    }

    /**
     * 设置 appKey。
     *
     * @param appKey appKey
     */
    public void setAppKey(String appKey) {
        this.appKey = appKey;
    }

    /**
     * 获取 appSecret。
     *
     * @return appSecret
     */
    public String getAppSecret() {
        return appSecret;
    }

    /**
     * 设置 appSecret。
     *
     * @param appSecret appSecret
     */
    public void setAppSecret(String appSecret) {
        this.appSecret = appSecret;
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
     * 接口路径：按平台文档登记，新增接口只加一个字段。
     */
    public static class Paths {

        /** 订单查询路径。 */
        private String query = "/order/query";

        /** 订单创建路径。 */
        private String create = "/order/create";

        /** 订单提交路径。 */
        private String submit = "/order/submit";

        /** 订单取消路径。 */
        private String cancel = "/order/cancel";

        /** 订单列表路径。 */
        private String list = "/order/list";

        /**
         * 获取订单查询路径。
         *
         * @return 路径
         */
        public String getQuery() {
            return query;
        }

        /**
         * 设置订单查询路径。
         *
         * @param query 路径
         */
        public void setQuery(String query) {
            this.query = query;
        }

        /**
         * 获取订单创建路径。
         *
         * @return 路径
         */
        public String getCreate() {
            return create;
        }

        /**
         * 设置订单创建路径。
         *
         * @param create 路径
         */
        public void setCreate(String create) {
            this.create = create;
        }

        /**
         * 获取订单提交路径。
         *
         * @return 路径
         */
        public String getSubmit() {
            return submit;
        }

        /**
         * 设置订单提交路径。
         *
         * @param submit 路径
         */
        public void setSubmit(String submit) {
            this.submit = submit;
        }

        /**
         * 获取订单取消路径。
         *
         * @return 路径
         */
        public String getCancel() {
            return cancel;
        }

        /**
         * 设置订单取消路径。
         *
         * @param cancel 路径
         */
        public void setCancel(String cancel) {
            this.cancel = cancel;
        }

        /**
         * 获取订单列表路径。
         *
         * @return 路径
         */
        public String getList() {
            return list;
        }

        /**
         * 设置订单列表路径。
         *
         * @param list 路径
         */
        public void setList(String list) {
            this.list = list;
        }
    }
}
