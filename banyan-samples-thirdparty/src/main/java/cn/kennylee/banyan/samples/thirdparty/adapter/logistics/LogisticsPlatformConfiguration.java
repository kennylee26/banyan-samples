package cn.kennylee.banyan.samples.thirdparty.adapter.logistics;

import cn.kennylee.banyan.samples.thirdparty.adapter.support.ResponsePayload;

import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClientFactory;
import cn.kennylee.banyan.thirdparty.retry.RetrySettings;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 物流平台的客户端装配：与订单平台并列的第二个第三方。
 *
 * <p>差异点：鉴权用静态令牌而不是签名；JSON 保持驼峰；成功标志是 {@code success} 布尔字段；
 * 创建接口用表单提交，删除接口用 DELETE。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(LogisticsPlatformProperties.class)
public class LogisticsPlatformConfiguration {

    /**
     * 物流平台客户端。
     *
     * @param factory    客户端工厂
     * @param properties 平台配置
     * @return 客户端
     */
    @Bean
    ThirdPartyClient logisticsPlatformClient(ThirdPartyClientFactory factory,
                                             LogisticsPlatformProperties properties) {
        return factory.builder("logistics-platform")
                .baseUrl(properties.getBaseUrl())
                // 静态令牌走鉴权扩展点，不放 URL；令牌失效时流程会失效并重新获取
                .tokenSupplier(() -> properties.getApiToken(), () -> {
                })
                .authApplier((request, token) -> request.header("X-Api-Token", token))
                // 该平台用 success 布尔字段表示成败
                .successWhen(response -> response.json().path("success").asBoolean())
                .errorClassifier(ResponsePayload::classifyBySuccess)
                .responseDecoder(ResponsePayload::decodeData)
                .retry(RetrySettings.defaults().maxAttempts(2))
                .build();
    }

    /**
     * 物流平台适配器。
     *
     * @param client     物流平台客户端
     * @param properties 平台配置
     * @return 适配器
     */
    @Bean
    LogisticsAdapter logisticsAdapter(@Qualifier("logisticsPlatformClient") ThirdPartyClient client,
                                      LogisticsPlatformProperties properties) {
        return new LogisticsAdapter(client, properties);
    }

}
