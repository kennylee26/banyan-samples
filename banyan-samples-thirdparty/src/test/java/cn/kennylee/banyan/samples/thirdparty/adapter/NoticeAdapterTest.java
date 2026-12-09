package cn.kennylee.banyan.samples.thirdparty.adapter;

import cn.kennylee.banyan.samples.thirdparty.adapter.notice.NoticeAdapter;
import cn.kennylee.banyan.samples.thirdparty.adapter.notice.NoticePlatformConfiguration;

import cn.kennylee.banyan.samples.thirdparty.adapter.support.AdapterCallException;
import cn.kennylee.banyan.samples.thirdparty.adapter.notice.response.NoticeReceipt;
import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.thirdparty.autoconfigure.ThirdPartyAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 通知平台适配器：不鉴权、额外请求头、sign 模块防重签名与服务端真实校验。
 *
 * @author kennylee
 * @since 0.1.0
 */
class NoticeAdapterTest extends AbstractEndToEndTest {

    /** 样例报文。 */
    private static final String PAYLOAD = "{\"event\":\"order.paid\",\"orderNo\":\"X1\"}";

    /**
     * 装配通知平台配置。
     *
     * @param secret 签名密钥，便于验证错误密钥被服务端拒绝
     * @return 上下文运行器
     */
    private static ApplicationContextRunner runner(String secret) {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ThirdPartyAutoConfiguration.class))
                .withUserConfiguration(NoticePlatformConfiguration.class)
                .withPropertyValues(
                        "notice.platform.base-url=" + baseUrl(),
                        "notice.platform.key-id=notice-app",
                        "notice.platform.secret=" + secret,
                        "notice.platform.notice=push",
                        "notice.platform.paths.notify=/fake/notice");
    }

    /** 通知成功：服务端验签通过，回执带回请求头与报文。 */
    @Test
    void notifyIsSignedAndAccepted() {
        runner("notice-secret").run(context -> {
            // given
            NoticeAdapter adapter = context.getBean(NoticeAdapter.class);

            // when
            NoticeReceipt receipt = adapter.notify(PAYLOAD);

            // then
            assertThat(receipt.getReceived()).isEqualTo(PAYLOAD);
            assertThat(receipt.getNotice()).isEqualTo("push");
            assertThat(receipt.getNonce()).isNotBlank();
        });
    }

    /** 每次调用重新签名：nonce 不同，满足服务端防重。 */
    @Test
    void nonceDiffersBetweenCalls() {
        runner("notice-secret").run(context -> {
            // given
            NoticeAdapter adapter = context.getBean(NoticeAdapter.class);

            // when
            NoticeReceipt first = adapter.notify(PAYLOAD);
            NoticeReceipt second = adapter.notify(PAYLOAD);

            // then
            assertThat(first.getNonce()).isNotEqualTo(second.getNonce());
        });
    }

    /** 密钥不对时服务端验签失败，适配器抛异常而不是当成成功。 */
    @Test
    void wrongSecretIsRejected() {
        runner("wrong-secret").run(context -> {
            // given
            NoticeAdapter adapter = context.getBean(NoticeAdapter.class);

            // when
            assertThatThrownBy(() -> adapter.notify(PAYLOAD))
                    .isInstanceOf(AdapterCallException.class);
        });
    }
}
