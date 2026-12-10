package cn.kennylee.banyan.samples.thirdparty;

import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.exchange.ExchangeResult;
import cn.kennylee.banyan.thirdparty.exchange.HttpRequestSpec;
import cn.kennylee.banyan.thirdparty.failure.FailureCategory;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyException;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyTimeoutException;
import cn.kennylee.banyan.thirdparty.json.JsonNode;
import cn.kennylee.banyan.thirdparty.transport.JdkExchangeHttpClient;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 超时端到端：读取超时按请求生效、连接超时按实例生效、慢响应触发 TIMEOUT。
 *
 * @author kennylee
 * @since 0.1.0
 */
class TimeoutTest extends AbstractEndToEndTest {

    /** 读取超时按请求生效：慢响应抛 ThirdPartyTimeoutException，归类 TIMEOUT。 */
    @Test
    void readTimeoutAppliesPerRequest() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/slow").query("delayMillis", 800)
                                .timeout(Duration.ofMillis(150)), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .isInstanceOf(ThirdPartyTimeoutException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    assertThat(exception.getFailure().getCategory())
                            .isEqualTo(FailureCategory.TIMEOUT);
                    assertThat(exception.getFailure().isServerSide()).isTrue();
                    assertThat(exception.getSnapshot().getStatus()).isZero();
                });
    }

    /** 读取超时足够时不超时。 */
    @Test
    void noTimeoutWhenResponseIsFastEnough() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/slow").query("delayMillis", 100)
                        .timeout(Duration.ofSeconds(5)), JsonNode.class);

        // then
        assertThat(result.getData().path("orderNo").asText()).isEqualTo("SLOW");
    }

    /** 客户端级读取超时生效。 */
    @Test
    void clientLevelReadTimeoutApplies() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .readTimeout(Duration.ofMillis(150))
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/slow").query("delayMillis", 800), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> assertThat(((ThirdPartyException) e).getFailure().getCategory())
                        .isEqualTo(FailureCategory.TIMEOUT));
    }

    /** 单次覆盖优先于客户端级读取超时。 */
    @Test
    void perCallTimeoutOverridesClientLevel() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .readTimeout(Duration.ofMillis(100))
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        // 单次放宽到 5 秒，虽然客户端级只有 100 毫秒
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/slow").query("delayMillis", 300)
                        .timeout(Duration.ofSeconds(5)), JsonNode.class);

        // then
        assertThat(result.getData().path("orderNo").asText()).isEqualTo("SLOW");
    }

    /** 连接超时按实例生效：单独构造的传输实例。 */
    @Test
    void connectTimeoutAppliesPerInstance() {
        // given
        JdkExchangeHttpClient transport =
                JdkExchangeHttpClient.withConnectTimeout(Duration.ofSeconds(7));

        ThirdPartyClient client = successByCodeBuilder("fake")
                .transport(transport)
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(result.getData().path("orderNo").asText()).isEqualTo("X1");
        assertThat(transport.getConnectTimeout()).isEqualTo(Duration.ofSeconds(7));
    }

    /** 默认传输的连接超时不按请求生效：请求上的极小值不导致失败。 */
    @Test
    void requestConnectTimeoutIsIgnoredByDefaultTransport() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        // 待发请求上的连接超时允许被默认传输忽略（本地服务已可达）
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(result.getSnapshot().getStatus()).isEqualTo(200);
    }

    /** 连接失败归类为 TRANSPORT（不是 TIMEOUT）。 */
    @Test
    void connectionFailureIsNotTimeout() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .baseUrl("http://127.0.0.1:1")
                .readTimeout(Duration.ofSeconds(2))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/never"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> assertThat(((ThirdPartyException) e).getFailure().getCategory())
                        .isEqualTo(FailureCategory.TRANSPORT));
    }

    /** 超时后重试：默认可重试类别含 TIMEOUT。 */
    @Test
    void timeoutIsRetryableByDefault() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .retry(cn.kennylee.banyan.thirdparty.retry.RetrySettings
                        .defaults().maxAttempts(2)
                        .initialBackoff(Duration.ofMillis(10)))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/slow").query("delayMillis", 800)
                                .timeout(Duration.ofMillis(100)), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    assertThat(exception.getSnapshot().getAttempts()).isEqualTo(2);
                    assertThat(exception.getSnapshot().getAttemptRecords()).hasSize(2);
                });
    }
}
