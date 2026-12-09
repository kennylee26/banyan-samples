package cn.kennylee.banyan.samples.thirdparty.adapter.logistics;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 物流平台的第三方配置：域名、接口令牌与各接口路径。
 *
 * <p>与订单平台的区别：只有静态令牌、没有签名；JSON 保持驼峰；成功标志是 {@code success} 字段。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
@ConfigurationProperties(prefix = "logistics.platform")
public class LogisticsPlatformProperties {

    /** 平台域名。 */
    private String baseUrl;

    /** 平台分配的接口令牌。 */
    private String apiToken;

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
     * 获取接口令牌。
     *
     * @return 接口令牌
     */
    public String getApiToken() {
        return apiToken;
    }

    /**
     * 设置接口令牌。
     *
     * @param apiToken 接口令牌
     */
    public void setApiToken(String apiToken) {
        this.apiToken = apiToken;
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

        /** 创建运单路径。 */
        private String create = "/shipment";

        /** 删除运单路径。 */
        private String delete = "/shipment";

        /** 查询运单路径。 */
        private String query = "/shipment";

        /**
         * 获取创建路径。
         *
         * @return 路径
         */
        public String getCreate() {
            return create;
        }

        /**
         * 设置创建路径。
         *
         * @param create 路径
         */
        public void setCreate(String create) {
            this.create = create;
        }

        /**
         * 获取删除路径。
         *
         * @return 路径
         */
        public String getDelete() {
            return delete;
        }

        /**
         * 设置删除路径。
         *
         * @param delete 路径
         */
        public void setDelete(String delete) {
            this.delete = delete;
        }

        /**
         * 获取查询路径。
         *
         * @return 路径
         */
        public String getQuery() {
            return query;
        }

        /**
         * 设置查询路径。
         *
         * @param query 路径
         */
        public void setQuery(String query) {
            this.query = query;
        }
    }
}
