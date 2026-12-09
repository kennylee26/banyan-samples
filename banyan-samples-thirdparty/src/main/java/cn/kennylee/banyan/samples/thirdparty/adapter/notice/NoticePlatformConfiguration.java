package cn.kennylee.banyan.samples.thirdparty.adapter.notice;

import cn.kennylee.banyan.samples.thirdparty.adapter.support.ResponsePayload;

import cn.kennylee.banyan.openapi.sign.client.OpenApiRequestSigner;
import cn.kennylee.banyan.openapi.sign.client.SignedRequest;
import cn.kennylee.banyan.openapi.sign.client.UnsignedRequest;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClientFactory;
import cn.kennylee.banyan.thirdparty.exchange.MutableRequest;
import cn.kennylee.banyan.thirdparty.retry.RetrySettings;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 通知平台的客户端装配：不鉴权、额外请求头、接 {@code banyan-sign} 做防重签名。
 *
 * <p>签名在 {@code requestSigner} 里完成：把待发请求交给 sign 模块，签出来的
 * {@code X-Banyan-*} 头写回请求。每次尝试都会重新签名，时间戳与 nonce 不会重复，
 * 重试天然满足服务端的防重校验。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(NoticePlatformProperties.class)
public class NoticePlatformConfiguration {

    /**
     * 通知平台客户端。
     *
     * @param factory    客户端工厂
     * @param properties 平台配置
     * @return 客户端
     */
    @Bean
    ThirdPartyClient noticePlatformClient(ThirdPartyClientFactory factory,
                                          NoticePlatformProperties properties) {
        OpenApiRequestSigner signer = OpenApiRequestSigner.builder()
                .keyId(properties.getKeyId())
                .secret(properties.getSecret())
                // 只防重签名，不加密报文
                .plainBody()
                .build();
        return factory.builder("notice-platform")
                .baseUrl(properties.getBaseUrl())
                // 该平台不需要鉴权：不配 tokenSupplier / authApplier
                .requestSigner(request -> {
                    request.header("X-Notice", properties.getNotice());
                    SignedRequest signed = signer.sign(unsigned(request));
                    signed.headers().forEach(request::header);
                    if (signed.body() != null) {
                        request.replaceBody(signed.body(), request.contentType());
                    }
                })
                .successWhen(response -> response.json().path("success").asBoolean())
                .errorClassifier(ResponsePayload::classifyBySuccess)
                .responseDecoder(ResponsePayload::decodeData)
                .retry(RetrySettings.defaults().maxAttempts(2))
                .build();
    }

    /**
     * 通知平台适配器。
     *
     * @param client     通知平台客户端
     * @param properties 平台配置
     * @return 适配器
     */
    @Bean
    NoticeAdapter noticeAdapter(@Qualifier("noticePlatformClient") ThirdPartyClient client,
                                NoticePlatformProperties properties) {
        return new NoticeAdapter(client, properties);
    }

    /**
     * 把待发请求转成 sign 模块的签名输入。
     *
     * <p>body 必须是最终发送的原文，所以适配器用 {@code bodyText} 传已序列化的 JSON，
     * 避免签名与发送各序列化一次导致不一致。</p>
     *
     * @param request 待发请求
     * @return 签名输入
     */
    private static UnsignedRequest unsigned(MutableRequest request) {
        Map<String, List<String>> query = new LinkedHashMap<>();
        request.queryParams().forEach((name, value) -> query.put(name, values(value)));
        Object body = request.bodyValue();
        return new UnsignedRequest(request.method(), request.baseUri().getPath(), query,
                body == null ? null : String.valueOf(body));
    }

    /**
     * 查询参数可能同名多值，统一成列表。
     *
     * @param value 参数值
     * @return 值的列表
     */
    private static List<String> values(Object value) {
        if (value instanceof Collection<?> items) {
            return items.stream().map(String::valueOf).toList();
        }
        return List.of(String.valueOf(value));
    }

}
