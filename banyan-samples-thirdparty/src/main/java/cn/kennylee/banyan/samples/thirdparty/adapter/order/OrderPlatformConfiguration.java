package cn.kennylee.banyan.samples.thirdparty.adapter.order;

import cn.kennylee.banyan.samples.thirdparty.adapter.support.ResponsePayload;

import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClientFactory;
import cn.kennylee.banyan.thirdparty.exchange.RawResponseView;
import cn.kennylee.banyan.thirdparty.failure.Failure;
import cn.kennylee.banyan.thirdparty.failure.FailureCategory;
import cn.kennylee.banyan.thirdparty.json.JsonOptions;
import cn.kennylee.banyan.thirdparty.json.PropertyNaming;
import cn.kennylee.banyan.thirdparty.retry.RetrySettings;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 订单平台的客户端装配：把配置、密钥、签名、JSON 约定、成功判定集中声明一次，
 * 适配器与业务代码都不再接触这些细节。
 *
 * <p>新增第三方时照这个类再写一份：注入 {@link ThirdPartyClientFactory} 与自己的配置，
 * 用 {@code builder} 声明差异即可。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(OrderPlatformProperties.class)
public class OrderPlatformConfiguration {

    /**
     * 订单平台客户端。
     *
     * @param factory    客户端工厂，提供默认传输、重试策略、日志与 JSON 编解码
     * @param properties 平台配置
     * @return 客户端
     */
    @Bean
    ThirdPartyClient orderPlatformClient(ThirdPartyClientFactory factory, OrderPlatformProperties properties) {
        return factory.builder("order-platform")
                .baseUrl(properties.getBaseUrl())
                // 该平台要求下划线命名的 JSON；入参保持 Java 驼峰，由这里统一转换
                .jsonOptions(JsonOptions.defaults().naming(PropertyNaming.underline()))
                // appKey 与签名每次尝试重新生成，重试时时间戳不会过期
                .requestSigner(request -> {
                    String timestamp = String.valueOf(System.currentTimeMillis());
                    request.header("X-App-Key", properties.getAppKey());
                    request.header("X-Timestamp", timestamp);
                    request.header("X-Sign", sign(properties.getAppSecret(), request.method(),
                            request.baseUri().getPath(), timestamp));
                })
                // code 为 0 才算成功；其余业务码交给下面的错误分类
                .successWhen(response -> "0".equals(response.json().path("code").asText()))
                .errorClassifier(OrderPlatformConfiguration::classify)
                // 统一解包：data 字段才是业务数据
                .responseDecoder(ResponsePayload::decodeData)
                // 普通预算 2 次；令牌失效预算 1 次（写接口可用 maxAttempts(1) 单独关掉普通重试）
                .retry(RetrySettings.defaults().maxAttempts(2).maxAuthRetries(1))
                .build();
    }

    /**
     * 订单平台适配器：业务代码只注入这个 bean。
     *
     * @param client     订单平台客户端
     * @param properties 平台配置，适配器从这里取各接口路径
     * @return 适配器
     */
    @Bean
    OrderAdapter orderAdapter(@Qualifier("orderPlatformClient") ThirdPartyClient client,
                              OrderPlatformProperties properties) {
        return new OrderAdapter(client, properties);
    }

    /**
     * 把第三方业务码翻译成失败类别。
     *
     * @param response 原始响应
     * @return 失败分类；成功返回 null
     */
    private static Failure classify(RawResponseView response) {
        String code = response.json().path("code").asText();
        if (code == null || code.isBlank()) {
            // 没有业务码（例如 5xx 错误页）时交回流程按 HTTP 状态判定
            return null;
        }
        String message = response.json().path("msg").asText();
        return switch (code) {
            case "0" -> null;
            case "400001" -> Failure.of(FailureCategory.AUTH, code, message);
            case "429" -> Failure.of(FailureCategory.RATE_LIMITED, code, message);
            default -> Failure.of(FailureCategory.BUSINESS, code, message);
        };
    }

    /**
     * 计算签名：appSecret + 方法 + 路径 + 时间戳的 SHA-256。
     *
     * <p>真实平台的签名规则以自己的文档为准；这里只演示签名值放在请求头、
     * 且每次尝试重新计算。</p>
     *
     * @param appSecret 平台密钥
     * @param method    请求方法
     * @param path      请求路径
     * @param timestamp 时间戳
     * @return 十六进制签名
     */
    private static String sign(String appSecret, String method, String path, String timestamp) {
        String raw = appSecret + method + path + timestamp;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("当前 JDK 不支持 SHA-256", e);
        }
    }
}
