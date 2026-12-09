package cn.kennylee.banyan.samples.thirdparty;

import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.exchange.ExchangeResult;
import cn.kennylee.banyan.thirdparty.exchange.HttpRequestSpec;
import cn.kennylee.banyan.thirdparty.failure.FailureCategory;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyException;
import cn.kennylee.banyan.thirdparty.fallback.Fallbacks;
import cn.kennylee.banyan.thirdparty.json.JsonNode;
import cn.kennylee.banyan.thirdparty.retry.RetrySettings;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 降级端到端：三层优先级、显式禁用、业务失败不降级、降级值类型不符、降级自身失败。
 *
 * @author kennylee
 * @since 0.1.0
 */
class FallbackTest extends AbstractEndToEndTest {

    /** 接口级降级整体覆盖客户端级，不叠加。 */
    @Test
    void callLevelOverridesClientLevelWithoutStacking() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .fallback(ctx -> "client-level")
                .build();

        // when
        // 客户端级对全部失败降级；接口级只对读取超时降级 → HTTP 500 不降级
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail")
                                .fallback(Fallbacks.on(Set.of(FailureCategory.TIMEOUT),
                                        ctx -> "call-level")),
                        String.class))
                .isInstanceOf(ThirdPartyException.class);
    }

    /** 接口级降级值优先于客户端级。 */
    @Test
    void callLevelValueWins() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .fallback(ctx -> "client-level")
                .build();

        // when
        ExchangeResult<String> result = client.execute(
                HttpRequestSpec.get("/fake/server-fail").fallback(ctx -> "call-level"),
                String.class);

        // then
        assertThat(result.isDegraded()).isTrue();
        assertThat(result.getData()).isEqualTo("call-level");
        assertThat(result.getFailure().getCategory()).isEqualTo(FailureCategory.HTTP_STATUS);
    }

    /** 客户端级降级覆盖应用级。 */
    @Test
    void clientLevelOverridesApplicationLevel() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .applicationFallback(ctx -> "app-level")
                .applicationFallbackEnabled(true)
                .fallback(ctx -> "client-level")
                .build();

        // when
        ExchangeResult<String> result = client.execute(
                HttpRequestSpec.get("/fake/server-fail"), String.class);

        // then
        assertThat(result.getData()).isEqualTo("client-level");
    }

    /** 只配应用级：满足条件时按应用级降级。 */
    @Test
    void onlyApplicationLevel() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .applicationFallback(ctx -> "app-level")
                .applicationFallbackEnabled(true)
                .build();

        // when
        ExchangeResult<String> result = client.execute(
                HttpRequestSpec.get("/fake/server-fail"), String.class);

        // then
        assertThat(result.isDegraded()).isTrue();
        assertThat(result.getData()).isEqualTo("app-level");
    }

    /** 应用级降级开关默认关闭。 */
    @Test
    void applicationFallbackDisabledByDefault() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .applicationFallback(ctx -> "app-level")
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail"), String.class))
                .isInstanceOf(ThirdPartyException.class);
    }

    /** 显式禁用降级不回落到客户端级。 */
    @Test
    void explicitDisableDoesNotFallBack() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .fallback(ctx -> "client-level")
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail").noFallback(), String.class))
                .isInstanceOf(ThirdPartyException.class);
    }

    /** 业务失败默认不降级。 */
    @Test
    void businessFailureDoesNotDegrade() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .fallback(Fallbacks.on(Fallbacks.defaultCategories(), ctx -> "degraded"))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/biz-fail"), String.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> assertThat(((ThirdPartyException) e).getFailure().getCategory())
                        .isEqualTo(FailureCategory.BUSINESS));
    }

    /** 显式允许业务失败降级后生效。 */
    @Test
    void businessFailureDegradesWhenExplicitlyAllowed() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .fallback(Fallbacks.on(Set.of(FailureCategory.BUSINESS), ctx -> "degraded"))
                .build();

        // when
        ExchangeResult<String> result = client.execute(
                HttpRequestSpec.get("/fake/biz-fail"), String.class);

        // then
        assertThat(result.isDegraded()).isTrue();
        assertThat(result.getData()).isEqualTo("degraded");
        assertThat(result.getFailure().getVendorCode()).isEqualTo("1001");
    }

    /** 降级值类型不符时抛异常，不做静默转换。 */
    @Test
    void mismatchedFallbackTypeThrows() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .fallback(ctx -> 42)
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail"), String.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    assertThat(exception.getFailure().getCategory())
                            .isEqualTo(FailureCategory.CUSTOM);
                    assertThat(exception.getFailure().getCustomTag())
                            .isEqualTo("FALLBACK_TYPE_MISMATCH");
                });
    }

    /** 降级自身失败时继续抛原始失败，降级异常挂为被抑制的异常。 */
    @Test
    void fallbackFailureKeepsOriginalFailure() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .fallback(ctx -> {
                    throw new IllegalStateException("降级失败");
                })
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail"), String.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    // 抛的是原始失败
                    assertThat(exception.getFailure().getCategory())
                            .isEqualTo(FailureCategory.HTTP_STATUS);
                    // 降级异常作为被抑制的异常
                    assertThat(exception.getSuppressed()).hasSize(1);
                    assertThat(exception.getSuppressed()[0])
                            .isInstanceOf(IllegalStateException.class);
                });
    }

    /** 降级策略返回 null 时继续抛原始失败。 */
    @Test
    void fallbackReturningNullKeepsOriginalFailure() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .fallback(ctx -> null)
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail"), String.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> assertThat(((ThirdPartyException) e).getFailure().getCategory())
                        .isEqualTo(FailureCategory.HTTP_STATUS));
    }

    /** 降级只在重试用尽后执行。 */
    @Test
    void fallbackOnlyAfterRetriesExhausted() {
        // given
        // HTTP 状态码异常默认不重试；这里显式加入可重试类别
        ThirdPartyClient client = successByCodeBuilder("fake")
                .retry(RetrySettings.defaults().maxAttempts(3)
                        .initialBackoff(Duration.ofMillis(10))
                        .retryOn(Set.of(FailureCategory.HTTP_STATUS)))
                .fallback(ctx -> "degraded")
                .build();

        // when
        ExchangeResult<String> result = client.execute(
                HttpRequestSpec.get("/fake/server-fail"), String.class);

        // then
        assertThat(result.isDegraded()).isTrue();
        assertThat(result.getSnapshot().getAttempts()).isEqualTo(3);
        assertThat(result.getSnapshot().getAttemptRecords()).hasSize(3);
    }

    /** 降级结果保留原始失败与快照（用必然失败的端点）。 */
    @Test
    void degradedResultIsTraceable() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .fallback(ctx -> "degraded")
                .build();

        // when
        ExchangeResult<String> result = client.execute(
                HttpRequestSpec.get("/fake/server-fail").query("q", "1"), String.class);

        // then
        assertThat(result.isDegraded()).isTrue();
        assertThat(result.getData()).isEqualTo("degraded");
        assertThat(result.getFailure()).isNotNull();
        assertThat(result.getFailure().getCategory()).isEqualTo(FailureCategory.HTTP_STATUS);
        assertThat(result.getSnapshot()).isNotNull();
        assertThat(result.getSnapshot().getStatus()).isEqualTo(500);
        assertThat(result.getSnapshot().getResponseBody()).contains("internal");
        assertThat(result.getSnapshot().getUrl()).contains("q=1");
        assertThat(result.getSnapshot().isDegraded()).isTrue();
    }

    /** 成功路径不受降级影响。 */
    @Test
    void fallbackDoesNotAffectSuccess() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .fallback(ctx -> "degraded")
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/orders").query("orderNo", "X1"), JsonNode.class);

        // then
        assertThat(result.isDegraded()).isFalse();
        assertThat(result.getFailure()).isNull();
        assertThat(result.getData().path("orderNo").asText()).isEqualTo("X1");
    }

    /** 降级不影响成功的调用：结果未标记降级。 */
    @Test
    void retrySuccessDoesNotDegrade() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .retry(RetrySettings.defaults().maxAttempts(2))
                .fallback(ctx -> "degraded")
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(result.isDegraded()).isFalse();
        assertThat(result.getSnapshot().getAttempts()).isEqualTo(1);
    }
}
